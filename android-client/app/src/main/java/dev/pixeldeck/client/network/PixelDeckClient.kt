package dev.pixeldeck.client.network

import dev.pixeldeck.client.data.TokenStore
import dev.pixeldeck.client.model.ActionAckPayload
import dev.pixeldeck.client.model.AuthRequestPayload
import dev.pixeldeck.client.model.AuthResultPayload
import dev.pixeldeck.client.model.DeckConfigPayload
import dev.pixeldeck.client.model.DismissNotificationPayload
import dev.pixeldeck.client.model.EmptyPayload
import dev.pixeldeck.client.model.ExecuteActionPayload
import dev.pixeldeck.client.model.MacNotificationPayload
import dev.pixeldeck.client.model.MediaCommandPayload
import dev.pixeldeck.client.model.MediaCommandType
import dev.pixeldeck.client.model.MediaStatePayload
import dev.pixeldeck.client.model.MessageType
import dev.pixeldeck.client.model.RawEnvelope
import dev.pixeldeck.client.model.SystemMetricsPayload
import dev.pixeldeck.client.model.WireEnvelope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
    data class PairingRequired(val host: String, val port: Int, val errorMessage: String? = null) : ConnectionUiState
    data class Connected(val serverName: String, val host: String, val port: Int) : ConnectionUiState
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
        .readTimeout(0, TimeUnit.MILLISECONDS) // Required for persistent WebSockets
        .retryOnConnectionFailure(true)
        .build()

    private var activeSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var targetHost: String? = null
    private var targetPort: Int = 8765
    private var reconnectAttempt: Int = 0
    private var isStoppedManually: Boolean = false
    private val lastPongEpochMs = AtomicLong(0L)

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

    private val _actionAcks = MutableSharedFlow<ActionAckPayload>(extraBufferCapacity = 16)
    val actionAcks: SharedFlow<ActionAckPayload> = _actionAcks.asSharedFlow()

    fun connect(host: String, port: Int) {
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
        val socket = activeSocket
        if (socket == null) {
            val host = targetHost ?: return
            openSocket(host, targetPort, pendingPin = pin)
            return
        }
        sendEnvelope(
            socket,
            MessageType.AUTH_REQUEST,
            AuthRequestPayload(
                pin = pin.trim(),
                token = null,
                deviceName = tokenStore.deviceDisplayName
            )
        )
    }

    fun executeDeckButton(buttonId: String) {
        val socket = activeSocket ?: return
        sendEnvelope(socket, MessageType.EXECUTE_ACTION, ExecuteActionPayload(buttonId = buttonId))
    }

    fun sendMediaCommand(command: MediaCommandType) {
        val socket = activeSocket ?: return
        sendEnvelope(socket, MessageType.MEDIA_COMMAND, MediaCommandPayload(command = command))
    }

    fun dismissNotification(notificationId: String) {
        _notifications.update { list -> list.filterNot { it.id == notificationId } }
        val socket = activeSocket ?: return
        sendEnvelope(
            socket,
            MessageType.DISMISS_NOTIFICATION,
            DismissNotificationPayload(notificationId = notificationId)
        )
    }

    fun forgetTokenAndReconnect() {
        tokenStore.authToken = null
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
        _connectionState.value = ConnectionUiState.Disconnected("Detenido")
    }

    // MARK: - Internal WebSocket Lifecycle

    private fun openSocket(host: String, port: Int, pendingPin: String? = null) {
        reconnectJob?.cancel()
        heartbeatJob?.cancel()
        activeSocket?.cancel()
        activeSocket = null

        _connectionState.value = ConnectionUiState.Connecting(host, port)

        val request = Request.Builder()
            .url("ws://$host:$port/")
            .build()

        activeSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempt = 0
                lastPongEpochMs.set(System.currentTimeMillis())

                val savedToken = tokenStore.authToken
                when {
                    !pendingPin.isNullOrBlank() -> {
                        sendEnvelope(
                            webSocket,
                            MessageType.AUTH_REQUEST,
                            AuthRequestPayload(
                                pin = pendingPin,
                                token = null,
                                deviceName = tokenStore.deviceDisplayName
                            )
                        )
                    }
                    !savedToken.isNullOrBlank() -> {
                        sendEnvelope(
                            webSocket,
                            MessageType.AUTH_REQUEST,
                            AuthRequestPayload(
                                pin = null,
                                token = savedToken,
                                deviceName = tokenStore.deviceDisplayName
                            )
                        )
                    }
                    else -> {
                        _connectionState.value = ConnectionUiState.PairingRequired(host, port, null)
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingMessage(webSocket, text, host, port)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (activeSocket === webSocket) {
                    activeSocket = null
                    heartbeatJob?.cancel()
                    scheduleReconnect("Conexión cerrada")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (activeSocket === webSocket) {
                    activeSocket = null
                    heartbeatJob?.cancel()
                    scheduleReconnect(t.localizedMessage ?: "Error de red")
                }
            }
        })
    }

    private fun handleIncomingMessage(webSocket: WebSocket, text: String, host: String, port: Int) {
        val raw = runCatching { json.decodeFromString<RawEnvelope>(text) }.getOrNull() ?: return
        lastPongEpochMs.set(System.currentTimeMillis())

        when (raw.type) {
            "PONG" -> Unit

            "AUTH_RESULT" -> {
                val payload = runCatching {
                    json.decodeFromJsonElement<AuthResultPayload>(raw.payload)
                }.getOrNull() ?: return

                if (payload.success) {
                    payload.token?.let { tokenStore.authToken = it }
                    _connectionState.value = ConnectionUiState.Connected(
                        serverName = payload.serverName,
                        host = host,
                        port = port
                    )
                    startHeartbeat(webSocket)
                } else {
                    // Saved token was revoked or PIN was wrong
                    tokenStore.authToken = null
                    _connectionState.value = ConnectionUiState.PairingRequired(
                        host = host,
                        port = port,
                        errorMessage = payload.reason ?: "PIN incorrecto"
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
                val payload = runCatching {
                    json.decodeFromJsonElement<MediaStatePayload>(raw.payload)
                }.getOrNull() ?: return
                _mediaState.value = payload
            }

            "MAC_NOTIFICATION" -> {
                val payload = runCatching {
                    json.decodeFromJsonElement<MacNotificationPayload>(raw.payload)
                }.getOrNull() ?: return
                _notifications.update { current ->
                    val withoutDup = current.filterNot { it.id == payload.id }
                    (listOf(payload) + withoutDup).take(30)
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

    private fun startHeartbeat(socket: WebSocket) {
        heartbeatJob?.cancel()
        lastPongEpochMs.set(System.currentTimeMillis())
        heartbeatJob = scope.launch {
            while (isActive && activeSocket === socket) {
                delay(5_000L)
                val silenceMs = System.currentTimeMillis() - lastPongEpochMs.get()
                if (silenceMs > 15_000L) {
                    socket.cancel()
                    break
                }
                sendEnvelope(socket, MessageType.PING, EmptyPayload)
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

    private inline fun <reified T> sendEnvelope(socket: WebSocket, type: MessageType, payload: T) {
        val text = json.encodeToString(WireEnvelope(type = type, payload = payload))
        socket.send(text)
    }
}
