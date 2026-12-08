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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

data class DiscoveredMac(
    val serviceName: String,
    val hostAddress: String,
    val port: Int,
    val displayHost: String
)

class NsdDiscoveryManager(context: Context) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val resolveExecutor = Executors.newSingleThreadExecutor()

    private var multicastLock: WifiManager.MulticastLock? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var isDiscovering = false

    private val discoveredMap = ConcurrentHashMap<String, DiscoveredMac>()
    private val _discoveredMacs = MutableStateFlow<List<DiscoveredMac>>(emptyList())
    val discoveredMacs: StateFlow<List<DiscoveredMac>> = _discoveredMacs.asStateFlow()

    fun startDiscovery() {
        if (isDiscovering) return
        isDiscovering = true

        runCatching {
            multicastLock = wifiManager?.createMulticastLock("pixeldeck_mdns_lock")?.apply {
                setReferenceCounted(false)
                acquire()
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
                isDiscovering = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                isDiscovering = false
                runCatching { nsdManager.stopServiceDiscovery(this) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                isDiscovering = false
            }
        }

        discoveryListener = listener
        runCatching {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            isDiscovering = false
        }
    }

    fun stopDiscovery() {
        val listener = discoveryListener
        discoveryListener = null
        isDiscovering = false
        if (listener != null) {
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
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
                            val ipv4 = updated.hostAddresses.firstOrNull { it is Inet4Address }
                                ?: updated.hostAddresses.firstOrNull()
                            val hostAddr = ipv4?.hostAddress ?: return
                            if (updated.port <= 0) return

                            val hostAttr = updated.attributes["host"]?.decodeToString()
                                ?.takeIf { it.isNotBlank() }
                                ?: updated.serviceName.removePrefix("PixelDeck-")

                            discoveredMap[updated.serviceName] = DiscoveredMac(
                                serviceName = updated.serviceName,
                                hostAddress = hostAddr,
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
            @Suppress("DEPRECATION")
            resolveExecutor.execute {
                runCatching {
                    nsdManager.resolveService(
                        serviceInfo,
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit

                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                val hostAddr = resolved.host?.hostAddress ?: return
                                if (resolved.port <= 0) return
                                val hostAttr = resolved.attributes["host"]?.decodeToString()
                                    ?.takeIf { it.isNotBlank() }
                                    ?: resolved.serviceName.removePrefix("PixelDeck-")

                                discoveredMap[resolved.serviceName] = DiscoveredMac(
                                    serviceName = resolved.serviceName,
                                    hostAddress = hostAddr,
                                    port = resolved.port,
                                    displayHost = hostAttr
                                )
                                emitDiscoveredList()
                            }
                        }
                    )
                }
            }
        }
    }

    private fun emitDiscoveredList() {
        _discoveredMacs.value = discoveredMap.values.sortedBy { it.displayHost }
    }

    companion object {
        const val SERVICE_TYPE = "_pixeldeck._tcp."
    }
}
