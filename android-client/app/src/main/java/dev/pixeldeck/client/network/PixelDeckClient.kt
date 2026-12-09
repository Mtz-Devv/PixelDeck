package dev.pixeldeck.client.network

import dev.pixeldeck.client.data.TokenStore
import dev.pixeldeck.client.model.ActionAckPayload
import dev.pixeldeck.client.model.AuthRequestPayload
import dev.pixeldeck.client.model.AuthResultPayload
import dev.pixeldeck.client.model.DeckConfigPayload
import dev.pixeldeck.client.model.DismissNotificationPayload
import dev.pixeldeck.client.model.EmptyPayload
import dev.pixeldeck.client.model.EncryptedEnvelopePayload
import dev.pixeldeck.client.model.ExecuteActionPayload
import dev.pixeldeck.client.model.MacNotificationPayload
import dev.pixeldeck.client.model.MediaCommandPayload
import dev.pixeldeck.client.model.MediaCommandType
import dev.pixeldeck.client.model.MediaStatePayload
import dev.pixeldeck.client.model.MessageType
import dev.pixeldeck.client.model.RawEnvelope
import dev.pixeldeck.client.model.ServerHelloPayload
import dev.pixeldeck.client.model.SystemMetricsPayload
import dev.pixeldeck.client.model.WireEnvelope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

sealed interface ConnectionUiState {
    data object Searching : ConnectionUiState
    data class Connecting(val host: String, val port: Int) : ConnectionUiState
    data class PairingRequired(
        val host: String,
        val port: Int,
        val errorMessage: String? = null,
        val serverFingerprint: String? = null
    ) : ConnectionUiState

    data class Connected(
        val serverName: String,
        val host: String,
        val port: Int,
        val serverFingerprint: String
    ) : ConnectionUiState

    data class Disconnected(val reason: String? = null) : ConnectionUiState
}

class PixelDeckClient(
    private val tokenStore: TokenStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile private var activeSocket: WebSocket? = null
    @Volatile private var activeCryptoSession: ClientCryptoSession? = null
    @Volatile private var pendingPinForHandshake: String? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var targetHost: String? = null
    private var targetPort: Int = 8765
    private var reconnectAttempt: Int = 0
    private var isStoppedManually: Boolean = false
    private val lastInboundEpochMs = AtomicLong(0L)

    private val _connectionState = MutableStateFlow<ConnectionUiState>(ConnectionUiState.Searching)
    val connectionState: StateFlow<ConnectionUiState> = _connectionState.asStateFlow()

    private val _deckConfig = MutableStateFlow(DeckConfigPayload())
    val deckConfig: StateFlow<DeckConfigPayload> = _deckConfig.asStateFlow()

    private val _systemMetrics = MutableStateFlow(SystemMetricsPayload())
    val systemMetrics: StateFlow<SystemMetricsPayload> = _systemMetrics.asStateFlow()

    private val _mediaState = MutableStateFlow(MediaStatePayload())
    val mediaState: StateFlow<MediaStatePayload> = _mediaState.asStateFlow()

    private val _notifications = MutableStateFlow<List<MacNotificationPayload>>(emptyList())
    val notifications: StateFlow<List<MacNotificationPayload>> = _notifications.asStateFlow()

    private val _actionAcks = MutableSharedFlow<ActionAckPayload>(extraBufferCapacity = 32)
    val actionAcks: SharedFlow<ActionAckPayload> = _actionAcks.asSharedFlow()

    fun connect(rawHost: String, port: Int) {
        val host = NsdDiscoveryManager.normalizeManualHost(rawHost)
        if (host.isBlank() || port !in 1..65535) return

        if (targetHost == host && targetPort == port && activeSocket != null) {
            val current = _connectionState.value
            if (current is ConnectionUiState.Connected || current is ConnectionUiState.Connecting) {
                return
            }
        }

        isStoppedManually = false
        targetHost = host
        targetPort = port
        tokenStore.lastHost = host
        tokenStore.lastPort = port
        reconnectAttempt = 0
        openSocket(host, port)
    }

    fun submitPairingPin(pin: String) {
        val cleanPin = pin.trim()
        val socket = activeSocket
        val crypto = activeCryptoSession
        if (socket == null || crypto == null) {
            val host = targetHost ?: return
            openSocket(host, targetPort, pendingPin = cleanPin)
            return
        }
        sendEncryptedEnvelope(
            socket,
            crypto,
            MessageType.AUTH_REQUEST,
            AuthRequestPayload(
                pin = cleanPin,
                token = null,
                deviceName = tokenStore.deviceDisplayName
            )
        )
    }

    fun executeDeckButton(buttonId: String) {
        val socket = activeSocket ?: return
        val crypto = activeCryptoSession ?: return
        sendEncryptedEnvelope(socket, crypto, MessageType.EXECUTE_ACTION, ExecuteActionPayload(buttonId = buttonId))
    }

    fun sendMediaCommand(command: MediaCommandType) {
        val socket = activeSocket ?: return
        val crypto = activeCryptoSession ?: return
        sendEncryptedEnvelope(socket, crypto, MessageType.MEDIA_COMMAND, MediaCommandPayload(command = command))
    }

    fun dismissNotification(notificationId: String) {
        _notifications.update { list -> list.filterNot { it.id == notificationId } }
        val socket = activeSocket ?: return
        val crypto = activeCryptoSession ?: return
        sendEncryptedEnvelope(
            socket,
            crypto,
            MessageType.DISMISS_NOTIFICATION,
            DismissNotificationPayload(notificationId = notificationId)
        )
    }

    fun dismissAllNotifications() {
        val ids = _notifications.value.map { it.id }
        if (ids.isEmpty()) return
        _notifications.value = emptyList()
        val socket = activeSocket ?: return
        val crypto = activeCryptoSession ?: return
        for (id in ids) {
            sendEncryptedEnvelope(
                socket,
                crypto,
                MessageType.DISMISS_NOTIFICATION,
                DismissNotificationPayload(notificationId = id)
            )
        }
    }

    fun forgetTokenAndReconnect() {
        tokenStore.clearPairing()
        val host = targetHost
        if (host != null) {
            openSocket(host, targetPort)
        }
    }

    fun shutdown() {
        isStoppedManually = true
        reconnectJob?.cancel()
        heartbeatJob?.cancel()
        activeSocket?.close(1000, "Client shutdown")
        activeSocket = null
        activeCryptoSession = null
        scope.cancel()
        runCatching {
            okHttpClient.dispatcher.executorService.shutdown()
            okHttpClient.connectionPool.evictAll()
        }
        _connectionState.value = ConnectionUiState.Disconnected("Detenido")
    }

    // MARK: - Internal WebSocket & E2EE Lifecycle

    private fun openSocket(host: String, port: Int, pendingPin: String? = null) {
        reconnectJob?.cancel()
        heartbeatJob?.cancel()
        activeSocket?.cancel()
        activeSocket = null
        activeCryptoSession = null
        pendingPinForHandshake = pendingPin

        _connectionState.value = ConnectionUiState.Connecting(host, port)

        val request = runCatching {
            Request.Builder()
                .url("ws://$host:$port/")
                .build()
        }.getOrElse { err ->
            _connectionState.value = ConnectionUiState.Disconnected("Dirección inválida: ${err.localizedMessage}")
            return
        }

        activeSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempt = 0
                lastInboundEpochMs.set(System.currentTimeMillis())
                // Wait for SERVER_HELLO before transmitting any credentials or application frames
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleOuterMessage(webSocket, text, host, port)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (activeSocket === webSocket) {
                    activeSocket = null
                    activeCryptoSession = null
                    heartbeatJob?.cancel()
                    if (_connectionState.value !is ConnectionUiState.PairingRequired) {
                        scheduleReconnect("Conexión cerrada")
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (activeSocket === webSocket) {
                    activeSocket = null
                    activeCryptoSession = null
                    heartbeatJob?.cancel()
                    scheduleReconnect(t.localizedMessage ?: "Error de red")
                }
            }
        })
    }

    private fun handleOuterMessage(webSocket: WebSocket, text: String, host: String, port: Int) {
        val raw = runCatching { json.decodeFromString<RawEnvelope>(text) }.getOrNull() ?: return
        lastInboundEpochMs.set(System.currentTimeMillis())

        when (raw.type) {
            "SERVER_HELLO" -> {
                val serverHello = runCatching {
                    json.decodeFromJsonElement<ServerHelloPayload>(raw.payload)
                }.getOrNull() ?: run {
                    webSocket.close(1002, "Malformed SERVER_HELLO")
                    return
                }

                try {
                    val handshake = ClientCryptoSession.establishFromServerHello(
                        serverHello = serverHello,
                        pinnedFingerprint = tokenStore.pinnedServerFingerprint
                    )
                    activeCryptoSession = handshake.session

                    // Send cleartext CLIENT_HELLO to complete ECDH key agreement
                    val helloText = json.encodeToString(
                        WireEnvelope(type = MessageType.CLIENT_HELLO, payload = handshake.clientHello)
                    )
                    webSocket.send(helloText)

                    // Immediately authenticate inside AES-256-GCM encrypted channel
                    val pinToTry = pendingPinForHandshake
                    pendingPinForHandshake = null
                    val savedToken = tokenStore.authToken

                    when {
                        !pinToTry.isNullOrBlank() -> {
                            sendEncryptedEnvelope(
                                webSocket,
                                handshake.session,
                                MessageType.AUTH_REQUEST,
                                AuthRequestPayload(
                                    pin = pinToTry,
                                    token = null,
                                    deviceName = tokenStore.deviceDisplayName
                                )
                            )
                        }
                        !savedToken.isNullOrBlank() -> {
                            sendEncryptedEnvelope(
                                webSocket,
                                handshake.session,
                                MessageType.AUTH_REQUEST,
                                AuthRequestPayload(
                                    pin = null,
                                    token = savedToken,
                                    deviceName = tokenStore.deviceDisplayName
                                )
                            )
                        }
                        else -> {
                            _connectionState.value = ConnectionUiState.PairingRequired(
                                host = host,
                                port = port,
                                errorMessage = null,
                                serverFingerprint = handshake.session.serverFingerprint
                            )
                        }
                    }
                } catch (mismatch: ServerIdentityMismatchException) {
                    isStoppedManually = true
                    webSocket.close(1008, "Identity mismatch")
                    _connectionState.value = ConnectionUiState.PairingRequired(
                        host = host,
                        port = port,
                        errorMessage = mismatch.message,
                        serverFingerprint = mismatch.actualFingerprint
                    )
                } catch (sec: Exception) {
                    webSocket.close(1002, "Handshake failed")
                    scheduleReconnect("Fallo criptográfico: ${sec.localizedMessage}")
                }
            }

            "ENCRYPTED" -> {
                val crypto = activeCryptoSession ?: return
                val encPayload = runCatching {
                    json.decodeFromJsonElement<EncryptedEnvelopePayload>(raw.payload)
                }.getOrNull() ?: return
                val decryptedJson = runCatching { crypto.open(encPayload) }.getOrNull() ?: run {
                    webSocket.close(1002, "GCM decryption error")
                    return
                }
                handleDecryptedMessage(webSocket, crypto, decryptedJson, host, port)
            }
        }
    }

    private fun handleDecryptedMessage(
        webSocket: WebSocket,
        crypto: ClientCryptoSession,
        decryptedText: String,
        host: String,
        port: Int
    ) {
        val raw = runCatching { json.decodeFromString<RawEnvelope>(decryptedText) }.getOrNull() ?: return

        when (raw.type) {
            "PONG" -> Unit

            "AUTH_RESULT" -> {
                val payload = runCatching {
                    json.decodeFromJsonElement<AuthResultPayload>(raw.payload)
                }.getOrNull() ?: return

                if (payload.success) {
                    payload.token?.let { tokenStore.authToken = it }
                    tokenStore.pinnedServerFingerprint = crypto.serverFingerprint
                    _connectionState.value = ConnectionUiState.Connected(
                        serverName = payload.serverName,
                        host = host,
                        port = port,
                        serverFingerprint = crypto.serverFingerprint
                    )
                    startHeartbeat(webSocket, crypto)
                } else {
                    tokenStore.authToken = null
                    _connectionState.value = ConnectionUiState.PairingRequired(
                        host = host,
                        port = port,
                        errorMessage = payload.reason ?: "PIN incorrecto",
                        serverFingerprint = crypto.serverFingerprint
                    )
                }
            }

            "DECK_CONFIG" -> {
                val payload = runCatching {
                    json.decodeFromJsonElement<DeckConfigPayload>(raw.payload)
                }.getOrNull() ?: return
                _deckConfig.value = payload
            }

            "SYSTEM_METRICS" -> {
                val payload = runCatching {
                    json.decodeFromJsonElement<SystemMetricsPayload>(raw.payload)
                }.getOrNull() ?: return
                _systemMetrics.value = payload
            }

            "MEDIA_STATE" -> {
                val incoming = runCatching {
                    json.decodeFromJsonElement<MediaStatePayload>(raw.payload)
                }.getOrNull() ?: return
                // Retain cached Base64 album artwork when artworkId matches and server omitted redundant bytes
                _mediaState.update { prev ->
                    if (incoming.artworkBase64 == null &&
                        !incoming.artworkId.isNullOrBlank() &&
                        incoming.artworkId == prev.artworkId
                    ) {
                        incoming.copy(artworkBase64 = prev.artworkBase64)
                    } else {
                        incoming
                    }
                }
            }

            "MAC_NOTIFICATION" -> {
                val payload = runCatching {
                    json.decodeFromJsonElement<MacNotificationPayload>(raw.payload)
                }.getOrNull() ?: return
                _notifications.update { current ->
                    val withoutDup = current.filterNot { it.id == payload.id }
                    (listOf(payload) + withoutDup).take(25)
                }
            }

            "NOTIFICATION_DISMISSED" -> {
                val payload = runCatching {
                    json.decodeFromJsonElement<DismissNotificationPayload>(raw.payload)
                }.getOrNull() ?: return
                _notifications.update { current ->
                    current.filterNot { it.id == payload.notificationId }
                }
            }

            "ACTION_ACK" -> {
                val payload = runCatching {
                    json.decodeFromJsonElement<ActionAckPayload>(raw.payload)
                }.getOrNull() ?: return
                _actionAcks.tryEmit(payload)
            }
        }
    }

    private fun startHeartbeat(socket: WebSocket, crypto: ClientCryptoSession) {
        heartbeatJob?.cancel()
        lastInboundEpochMs.set(System.currentTimeMillis())
        heartbeatJob = scope.launch {
            while (isActive && activeSocket === socket) {
                delay(5_000L)
                val silenceMs = System.currentTimeMillis() - lastInboundEpochMs.get()
                if (silenceMs > 15_000L) {
                    socket.cancel()
                    break
                }
                sendEncryptedEnvelope(socket, crypto, MessageType.PING, EmptyPayload)
            }
        }
    }

    private fun scheduleReconnect(reason: String) {
        if (isStoppedManually) return
        val host = targetHost ?: run {
            _connectionState.value = ConnectionUiState.Searching
            return
        }

        _connectionState.value = ConnectionUiState.Disconnected(reason)
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val backoffSec = (1L shl reconnectAttempt.coerceAtMost(3)).coerceAtMost(10L)
            reconnectAttempt++
            delay(backoffSec * 1_000L)
            if (!isStoppedManually && targetHost == host) {
                openSocket(host, targetPort)
            }
        }
    }

    private inline fun <reified T> sendEncryptedEnvelope(
        socket: WebSocket,
        crypto: ClientCryptoSession,
        type: MessageType,
        payload: T
    ) {
        val innerJson = json.encodeToString(WireEnvelope(type = type, payload = payload))
        val encrypted = crypto.seal(innerJson)
        val outerJson = json.encodeToString(WireEnvelope(type = MessageType.ENCRYPTED, payload = encrypted))
        socket.send(outerJson)
    }
}
