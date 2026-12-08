package dev.pixeldeck.client.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class DiscoveredMac(
    val serviceName: String,
    val hostAddress: String,
    val port: Int,
    val displayHost: String
)

/**
 * Discovers `_pixeldeck._tcp.` Bonjour services on the LAN.
 * Automatically releases `WifiManager.MulticastLock` when stopped to save battery while connected,
 * formats IPv6 literals safely, and serializes pre-API-34 `resolveService` calls to avoid `FAILURE_ALREADY_ACTIVE`.
 */
class NsdDiscoveryManager(context: Context) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val resolveExecutor = Executors.newSingleThreadExecutor()

    private var multicastLock: WifiManager.MulticastLock? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val isDiscovering = AtomicBoolean(false)

    // Serialized queue for pre-API-34 NsdManager.resolveService (only one active resolve allowed at a time)
    private val legacyResolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val isLegacyResolving = AtomicBoolean(false)

    private val discoveredMap = ConcurrentHashMap<String, DiscoveredMac>()
    private val _discoveredMacs = MutableStateFlow<List<DiscoveredMac>>(emptyList())
    val discoveredMacs: StateFlow<List<DiscoveredMac>> = _discoveredMacs.asStateFlow()

    fun startDiscovery() {
        if (!isDiscovering.compareAndSet(false, true)) return

        runCatching {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("pixeldeck_mdns_lock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld != true) {
                multicastLock?.acquire()
            }
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType.contains("_pixeldeck._tcp")) {
                    resolveService(serviceInfo)
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                discoveredMap.remove(serviceInfo.serviceName)
                emitDiscoveredList()
            }

            override fun onDiscoveryStopped(serviceType: String) {
                isDiscovering.set(false)
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                isDiscovering.set(false)
                runCatching { nsdManager.stopServiceDiscovery(this) }
                releaseMulticastLock()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                isDiscovering.set(false)
            }
        }

        discoveryListener = listener
        runCatching {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            isDiscovering.set(false)
            releaseMulticastLock()
        }
    }

    fun stopDiscovery() {
        val listener = discoveryListener
        discoveryListener = null
        isDiscovering.set(false)
        legacyResolveQueue.clear()
        isLegacyResolving.set(false)
        if (listener != null) {
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
        releaseMulticastLock()
    }

    fun shutdown() {
        stopDiscovery()
        runCatching { resolveExecutor.shutdownNow() }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
    }

    private fun resolveService(serviceInfo: NsdServiceInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                nsdManager.registerServiceInfoCallback(
                    serviceInfo,
                    resolveExecutor,
                    object : NsdManager.ServiceInfoCallback {
                        override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit

                        override fun onServiceUpdated(updated: NsdServiceInfo) {
                            val chosen = updated.hostAddresses.firstOrNull { it is Inet4Address }
                                ?: updated.hostAddresses.firstOrNull { it is Inet6Address && !it.isLinkLocalAddress }
                                ?: return
                            val formattedHost = formatHostForWebSocket(chosen) ?: return
                            if (updated.port <= 0) return

                            val hostAttr = updated.attributes["host"]?.decodeToString()
                                ?.takeIf { it.isNotBlank() }
                                ?: updated.serviceName.removePrefix("PixelDeck-")

                            discoveredMap[updated.serviceName] = DiscoveredMac(
                                serviceName = updated.serviceName,
                                hostAddress = formattedHost,
                                port = updated.port,
                                displayHost = hostAttr
                            )
                            emitDiscoveredList()
                            runCatching { nsdManager.unregisterServiceInfoCallback(this) }
                        }

                        override fun onServiceLost() {
                            discoveredMap.remove(serviceInfo.serviceName)
                            emitDiscoveredList()
                        }

                        override fun onServiceInfoCallbackUnregistered() = Unit
                    }
                )
            }
        } else {
            legacyResolveQueue.offer(serviceInfo)
            drainLegacyResolveQueue()
        }
    }

    @Suppress("DEPRECATION")
    private fun drainLegacyResolveQueue() {
        if (!isLegacyResolving.compareAndSet(false, true)) return
        val next = legacyResolveQueue.poll()
        if (next == null) {
            isLegacyResolving.set(false)
            return
        }

        runCatching {
            nsdManager.resolveService(
                next,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                        isLegacyResolving.set(false)
                        drainLegacyResolveQueue()
                    }

                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        try {
                            val host = resolved.host
                            val formattedHost = host?.let { formatHostForWebSocket(it) }
                            if (formattedHost != null && resolved.port > 0) {
                                val hostAttr = resolved.attributes["host"]?.decodeToString()
                                    ?.takeIf { it.isNotBlank() }
                                    ?: resolved.serviceName.removePrefix("PixelDeck-")

                                discoveredMap[resolved.serviceName] = DiscoveredMac(
                                    serviceName = resolved.serviceName,
                                    hostAddress = formattedHost,
                                    port = resolved.port,
                                    displayHost = hostAttr
                                )
                                emitDiscoveredList()
                            }
                        } finally {
                            isLegacyResolving.set(false)
                            drainLegacyResolveQueue()
                        }
                    }
                }
            )
        }.onFailure {
            isLegacyResolving.set(false)
            drainLegacyResolveQueue()
        }
    }

    private fun emitDiscoveredList() {
        _discoveredMacs.value = discoveredMap.values.sortedBy { it.displayHost }
    }

    companion object {
        const val SERVICE_TYPE = "_pixeldeck._tcp."

        fun formatHostForWebSocket(address: InetAddress): String? {
            if (address is Inet6Address && address.isLinkLocalAddress) {
                // Scope-qualified fe80::%wlan0 literals are rejected by RFC 3986 / OkHttp HttpUrl
                return null
            }
            val raw = address.hostAddress?.substringBefore('%')?.trim().orEmpty()
            if (raw.isEmpty()) return null
            return if (raw.contains(':') && !raw.startsWith('[')) "[$raw]" else raw
        }

        fun normalizeManualHost(rawInput: String): String {
            val trimmed = rawInput.trim().substringBefore('%')
            return if (trimmed.contains(':') && !trimmed.startsWith('[')) "[$trimmed]" else trimmed
        }
    }
}
