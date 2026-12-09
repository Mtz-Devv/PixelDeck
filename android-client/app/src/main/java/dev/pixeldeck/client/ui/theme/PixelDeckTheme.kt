package dev.pixeldeck.client.ui.theme

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.security.MessageDigest

object OledColors {
    val PureBlack = Color(0xFF000000)
    val GlassSurface = Color(0xFF0B0B0E)
    val GlassElevated = Color(0xFF141418)
    val GlassBorder = Color(0x1CFFFFFF)
    val SubtleBorder = Color(0x12FFFFFF)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF8E8E93)
    val TextTertiary = Color(0xFF525257)

    val IosBlue = Color(0xFF0A84FF)
    val IosCyan = Color(0xFF5AC8FA)
    val IosGreen = Color(0xFF30D158)
    val IosOrange = Color(0xFFFF9F0A)
    val IosRed = Color(0xFFFF453A)
    val IosPink = Color(0xFFFF375F)
    val IosPurple = Color(0xFFBF5AF2)
    val NightRed = Color(0xFF9E1F1B)
}

private val OledDarkColorScheme = darkColorScheme(
    primary = OledColors.IosBlue,
    secondary = OledColors.IosGreen,
    tertiary = OledColors.IosOrange,
    background = OledColors.PureBlack,
    surface = OledColors.GlassSurface,
    surfaceVariant = OledColors.GlassElevated,
    onPrimary = Color.White,
    onBackground = OledColors.TextPrimary,
    onSurface = OledColors.TextPrimary,
    onSurfaceVariant = OledColors.TextSecondary,
    error = OledColors.IosRed
)

@Composable
fun PixelDeckTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OledDarkColorScheme,
        typography = Typography().let { base ->
            base.copy(
                displayLarge = base.displayLarge.copy(fontFamily = FontFamily.SansSerif),
                headlineLarge = base.headlineLarge.copy(fontFamily = FontFamily.SansSerif),
                titleMedium = base.titleMedium.copy(fontFamily = FontFamily.SansSerif),
                bodyMedium = base.bodyMedium.copy(fontFamily = FontFamily.SansSerif),
                labelMedium = base.labelMedium.copy(fontFamily = FontFamily.SansSerif)
            )
        },
        content = content
    )
}

fun parseHexColor(hex: String?, fallback: Color = OledColors.IosBlue): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        val cleaned = hex.trim().removePrefix("#")
        val value = cleaned.toLong(16)
        when (cleaned.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> fallback
        }
    }.getOrDefault(fallback)
}

/**
 * Subtle OLED burn-in protection: smoothly drifts UI content by a few dp every 45 seconds.
 */
@Composable
fun rememberOledPixelShift(maxShiftDp: Dp = 4.dp, intervalMs: Long = 45_000L): Pair<Dp, Dp> {
    val pattern = remember {
        listOf(
            0f to 0f,
            1f to 0f,
            1f to 1f,
            0f to 1f,
            -1f to 1f,
            -1f to 0f,
            -1f to -1f,
            0f to -1f,
            1f to -1f
        )
    }
    var step by remember { mutableIntStateOf(0) }

    LaunchedEffect(intervalMs) {
        while (true) {
            delay(intervalMs)
            step = (step + 1) % pattern.size
        }
    }

    val (xFactor, yFactor) = pattern[step]
    val xDp by animateDpAsState(
        targetValue = maxShiftDp * xFactor,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "oledShiftX"
    )
    val yDp by animateDpAsState(
        targetValue = maxShiftDp * yFactor,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "oledShiftY"
    )
    return xDp to yDp
}

/**
 * Memory-bounded (16 MB) bitmap cache keyed by collision-free SHA-256 digests instead of 32-bit `String.hashCode()`.
 */
object Base64BitmapCache {
    private const val MAX_CACHE_KB = 16 * 1024 // 16 MB

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return maxOf(1, (value.width * value.height * 4) / 1024)
        }
    }

    suspend fun decode(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return withContext(Dispatchers.Default) {
            val key = sha256Hex(base64)
            cache.get(key)?.let { return@withContext it }
            runCatching {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                if (bmp != null) {
                    cache.put(key, bmp)
                }
                bmp
            }.getOrNull()
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.encodeToByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}

@Composable
fun rememberDecodedBase64Bitmap(base64: String?): State<ImageBitmap?> {
    return produceState<ImageBitmap?>(initialValue = null, key1 = base64) {
        value = Base64BitmapCache.decode(base64)
    }
}

fun sfSymbolToVectorFallback(symbolName: String?): ImageVector = when (symbolName?.lowercase()) {
    "terminal.fill", "terminal" -> Icons.Rounded.Terminal
    "safari.fill", "safari" -> Icons.Rounded.Explore
    "music.note" -> Icons.Rounded.MusicNote
    "playpause.fill", "play.fill" -> Icons.Rounded.PlayArrow
    "forward.end.fill" -> Icons.Rounded.SkipNext
    "backward.end.fill" -> Icons.Rounded.SkipPrevious
    "speaker.wave.3.fill" -> Icons.AutoMirrored.Rounded.VolumeUp
    "speaker.wave.1.fill" -> Icons.AutoMirrored.Rounded.VolumeDown
    "mic.slash.fill" -> Icons.Rounded.MicOff
    "mic.fill" -> Icons.Rounded.Mic
    "cpu.fill" -> Icons.Rounded.Memory
    "bolt.fill" -> Icons.Rounded.Bolt
    "flame.fill" -> Icons.Rounded.LocalFireDepartment
    "hammer.fill", "wrench.and.screwdriver.fill" -> Icons.Rounded.Build
    "chevron.left.forwardslash.chevron.right" -> Icons.Rounded.Code
    "shippingbox.fill" -> Icons.Rounded.Inventory2
    "folder.fill" -> Icons.Rounded.Folder
    "doc.text.fill" -> Icons.Rounded.Description
    "globe" -> Icons.Rounded.Public
    "message.fill" -> Icons.AutoMirrored.Rounded.Message
    "envelope.fill" -> Icons.Rounded.Mail
    "calendar" -> Icons.Rounded.CalendarMonth
    "video.fill" -> Icons.Rounded.Videocam
    "moon.stars.fill" -> Icons.Rounded.NightsStay
    "sun.max.fill" -> Icons.Rounded.WbSunny
    "lock.fill" -> Icons.Rounded.Lock
    "power" -> Icons.Rounded.PowerSettingsNew
    else -> Icons.Rounded.Star
}
