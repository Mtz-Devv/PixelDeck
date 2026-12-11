package dev.pixeldeck.client.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
enum class MessageType {
    // Handshake & Encrypted Transport
    @SerialName("SERVER_HELLO") SERVER_HELLO,
    @SerialName("CLIENT_HELLO") CLIENT_HELLO,
    @SerialName("ENCRYPTED") ENCRYPTED,

    // Pixel -> Mac
    @SerialName("AUTH_REQUEST") AUTH_REQUEST,
    @SerialName("EXECUTE_ACTION") EXECUTE_ACTION,
    @SerialName("MEDIA_COMMAND") MEDIA_COMMAND,
    @SerialName("DISMISS_NOTIFICATION") DISMISS_NOTIFICATION,
    @SerialName("PING") PING,

    // Mac -> Pixel
    @SerialName("AUTH_RESULT") AUTH_RESULT,
    @SerialName("PONG") PONG,
    @SerialName("DECK_CONFIG") DECK_CONFIG,
    @SerialName("SYSTEM_METRICS") SYSTEM_METRICS,
    @SerialName("MEDIA_STATE") MEDIA_STATE,
    @SerialName("MAC_NOTIFICATION") MAC_NOTIFICATION,
    @SerialName("NOTIFICATION_DISMISSED") NOTIFICATION_DISMISSED,
    @SerialName("ACTION_ACK") ACTION_ACK
}

@Serializable
data class WireEnvelope<T>(
    val type: MessageType,
    val timestamp: Long = System.currentTimeMillis(),
    val payload: T
)

@Serializable
data class RawEnvelope(
    val type: String,
    val timestamp: Long = 0L,
    val payload: JsonObject = JsonObject(emptyMap())
)

@Serializable
object EmptyPayload

// MARK: - Handshake & Encryption Payloads

@Serializable
data class ServerHelloPayload(
    val ephemeralPublicKey: String,
    val identityPublicKey: String,
    val serverNonce: String,
    val signature: String
)

@Serializable
data class ClientHelloPayload(
    val ephemeralPublicKey: String,
    val clientNonce: String
)

@Serializable
data class EncryptedEnvelopePayload(
    val iv: String,
    val ct: String
)

// MARK: - Pixel -> Mac Payloads

@Serializable
data class AuthRequestPayload(
    val pin: String? = null,
    val token: String? = null,
    val deviceName: String
)

@Serializable
data class ExecuteActionPayload(
    val buttonId: String
)

@Serializable
enum class MediaCommandType {
    @SerialName("PLAY_PAUSE") PLAY_PAUSE,
    @SerialName("NEXT") NEXT,
    @SerialName("PREVIOUS") PREVIOUS,
    @SerialName("VOL_UP") VOL_UP,
    @SerialName("VOL_DOWN") VOL_DOWN,
    @SerialName("MUTE_MIC") MUTE_MIC
}

@Serializable
data class MediaCommandPayload(
    val command: MediaCommandType
)

@Serializable
data class DismissNotificationPayload(
    val notificationId: String
)

// MARK: - Mac -> Pixel Payloads

@Serializable
data class AuthResultPayload(
    val success: Boolean,
    val token: String? = null,
    val serverName: String = "Mac",
    val reason: String? = null
)

@Serializable
data class SystemMetricsPayload(
    val cpuPercent: Double = 0.0,
    val ramUsedGb: Double = 0.0,
    val ramTotalGb: Double = 16.0,
    val tempCelsius: Double = 0.0,
    val outputVolume: Int = 50,
    val isMicMuted: Boolean = false,
    val batteryPercent: Int? = null,
    val isCharging: Boolean? = null,
    val netRxKBps: Double = 0.0,
    val netTxKBps: Double = 0.0
)

@Serializable
data class MediaStatePayload(
    val isPlaying: Boolean = false,
    val track: String = "",
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val progressMs: Long = 0L,
    val artworkId: String? = null,
    val artworkBase64: String? = null
)

@Serializable
data class MacNotificationPayload(
    val id: String,
    val appName: String,
    val bundleId: String = "",
    val title: String,
    val body: String = "",
    val appIconBase64: String? = null
)

@Serializable
data class ActionAckPayload(
    val buttonId: String,
    val success: Boolean,
    val message: String? = null
)

// MARK: - Deck Configuration

@Serializable
enum class DeckIconType {
    @SerialName("SF_SYMBOL") SF_SYMBOL,
    @SerialName("APP_ICON") APP_ICON
}

@Serializable
enum class DeckActionType {
    @SerialName("LAUNCH_APP") LAUNCH_APP,
    @SerialName("RUN_SCRIPT") RUN_SCRIPT,
    @SerialName("MEDIA_COMMAND") MEDIA_COMMAND
}

@Serializable
data class DeckAction(
    val type: DeckActionType,
    val appPath: String? = null,
    val workingDirectory: String? = null,
    val command: String? = null,
    val mediaCommand: MediaCommandType? = null
)

@Serializable
data class DeckButton(
    val id: String,
    val slotIndex: Int,
    val label: String,
    val accentColor: String = "#0A84FF",
    val iconType: DeckIconType = DeckIconType.SF_SYMBOL,
    val iconName: String? = null,
    val iconBase64: String? = null,
    val iconSourcePath: String? = null,
    val action: DeckAction
)

@Serializable
data class DeckPage(
    val id: String,
    val name: String,
    val buttons: List<DeckButton> = emptyList()
)

@Serializable
data class DeckConfigPayload(
    val pages: List<DeckPage> = emptyList()
)
