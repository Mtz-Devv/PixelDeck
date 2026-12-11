package dev.pixeldeck.client.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pixeldeck.client.model.MediaCommandType
import dev.pixeldeck.client.model.MediaStatePayload
import dev.pixeldeck.client.model.SystemMetricsPayload
import dev.pixeldeck.client.ui.theme.OledColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class MascotMood {
    HAPPY,
    HOT_BUSY,
    MUSIC_VIBING,
    MUTED
}

/**
 * Interactive OLED desk companion featuring an animated crowned royal bear mascot,
 * reactive speech bubble, and quick chat/command bar ("Dile algo...").
 */
@Composable
fun MascotCompanionCard(
    metrics: SystemMetricsPayload,
    mediaState: MediaStatePayload,
    notificationsCount: Int,
    onMediaCommand: (MediaCommandType) -> Unit,
    onClearAllNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var userInput by remember { mutableStateOf("") }
    var customBubble by remember { mutableStateOf<String?>(null) }
    var tapCount by remember { mutableIntStateOf(0) }
    var isBouncing by remember { mutableStateOf(false) }

    LaunchedEffect(customBubble) {
        if (customBubble != null) {
            delay(5_000L)
            customBubble = null
        }
    }

    LaunchedEffect(isBouncing) {
        if (isBouncing) {
            delay(260L)
            isBouncing = false
        }
    }

    val mood = when {
        metrics.tempCelsius >= 78.0 || metrics.cpuPercent >= 80.0 -> MascotMood.HOT_BUSY
        mediaState.isPlaying && mediaState.track.isNotBlank() -> MascotMood.MUSIC_VIBING
        metrics.isMicMuted -> MascotMood.MUTED
        else -> MascotMood.HAPPY
    }

    val liveBubbleText = customBubble ?: when (mood) {
        MascotMood.HOT_BUSY -> "La Mac está a ${metrics.tempCelsius.roundToInt()}°C 🔥"
        MascotMood.MUSIC_VIBING -> "♪ ${mediaState.track}"
        MascotMood.MUTED -> "Micrófono silenciado 🎙️"
        MascotMood.HAPPY -> when {
            notificationsCount > 0 -> "Tienes $notificationsCount notif. sin leer"
            else -> "Todo volvió a la normalidad 😊"
        }
    }

    fun handleCommand(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        val lower = text.lowercase()
        customBubble = when {
            lower.contains("pausa") || lower.contains("play") || lower.contains("musica") || lower.contains("música") -> {
                onMediaCommand(MediaCommandType.PLAY_PAUSE)
                "¡Listo! Alterné la reproducción 🎵"
            }
            lower.contains("siguiente") || lower.contains("next") -> {
                onMediaCommand(MediaCommandType.NEXT)
                "Siguiente pista ⏭️"
            }
            lower.contains("silencia") || lower.contains("mute") || lower.contains("mic") -> {
                onMediaCommand(MediaCommandType.MUTE_MIC)
                "Cambié el estado del micrófono 🎙️"
            }
            lower.contains("sube") || lower.contains("vol+") -> {
                onMediaCommand(MediaCommandType.VOL_UP)
                "Subiendo volumen 🔊"
            }
            lower.contains("baja") || lower.contains("vol-") -> {
                onMediaCommand(MediaCommandType.VOL_DOWN)
                "Bajando volumen 🔉"
            }
            lower.contains("limpia") || lower.contains("borra") || lower.contains("notif") -> {
                onClearAllNotifications()
                "¡Notificaciones limpias! ✨"
            }
            lower.contains("hola") || lower.contains("hey") -> "¡Hola jefe! Listo para trabajar 👑"
            lower.contains("mac") || lower.contains("cpu") || lower.contains("temp") ->
                "CPU ${metrics.cpuPercent.roundToInt()}% · ${metrics.tempCelsius.roundToInt()}°C ⚡"
            else -> "Entendido: \"$text\" 👑"
        }
        isBouncing = true
        userInput = ""
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Speech Bubble
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF121620))
                .border(0.5.dp, OledColors.IosCyan.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = liveBubbleText,
                color = OledColors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp
            )
        }

        // Animated Royal Bear Mascot
        val tapLines = remember {
            listOf(
                "¡A tus órdenes, jefe! 👑",
                "Todo en orden por aquí ✨",
                "Mac óptima y lista ⚡",
                "¡Buen ritmo hoy! 🚀"
            )
        }
        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(interactionSource = interactionSource, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    tapCount += 1
                    isBouncing = true
                    customBubble = tapLines[tapCount % tapLines.size]
                },
            contentAlignment = Alignment.Center
        ) {
            RoyalBearMascotCanvas(
                mood = mood,
                bouncing = isBouncing,
                modifier = Modifier.size(118.dp)
            )
        }

        // Bottom Interactive "Dile algo..." bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF101218))
                .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (userInput.isEmpty()) {
                    Text(
                        text = "Dile algo...",
                        color = OledColors.TextTertiary,
                        fontSize = 12.sp
                    )
                }
                BasicTextField(
                    value = userInput,
                    onValueChange = { userInput = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = OledColors.TextPrimary,
                        fontSize = 12.sp
                    ),
                    cursorBrush = SolidColor(OledColors.IosCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { handleCommand(userInput) }),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(OledColors.IosCyan.copy(alpha = if (userInput.isNotBlank()) 0.85f else 0.16f))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (userInput.isNotBlank()) {
                            handleCommand(userInput)
                        } else {
                            tapCount += 1
                            isBouncing = true
                            customBubble = tapLines[tapCount % tapLines.size]
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Enviar",
                    tint = if (userInput.isNotBlank()) Color.Black else OledColors.IosCyan,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun RoyalBearMascotCanvas(
    mood: MascotMood,
    bouncing: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "mascotFloat")
    val floatOffset by infinite.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob"
    )

    val scale by animateFloatAsState(
        targetValue = if (bouncing) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "bounce"
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3_400L)
            isBlinking = true
            delay(130L)
            isBlinking = false
        }
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            translationY = floatOffset.dp.toPx()
            scaleX = scale
            scaleY = scale
        }
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        val outlineColor = Color(0xFF1D1E24)
        val bodyColor = Color(0xFFDCEFFF)
        val earColor = Color(0xFF3A2C26)
        val capeRed = Color(0xFFD93025)
        val capeGold = Color(0xFFFFD166)
        val blushColor = Color(0xFFFF8FA3).copy(alpha = 0.65f)

        // 1. Royal Red Cape behind body
        val capePath = Path().apply {
            moveTo(cx - w * 0.24f, h * 0.58f)
            lineTo(cx - w * 0.36f, h * 0.87f)
            quadraticTo(cx, h * 0.94f, cx + w * 0.36f, h * 0.87f)
            lineTo(cx + w * 0.24f, h * 0.58f)
            close()
        }
        drawPath(capePath, color = capeRed)
        drawPath(capePath, color = capeGold, style = Stroke(width = w * 0.022f))

        // 2. Round Ears
        drawCircle(color = earColor, radius = w * 0.095f, center = Offset(cx - w * 0.23f, h * 0.29f))
        drawCircle(color = earColor, radius = w * 0.095f, center = Offset(cx + w * 0.23f, h * 0.29f))

        // 3. Chubby Body
        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(cx - w * 0.22f, h * 0.55f),
            size = Size(w * 0.44f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(cx - w * 0.22f, h * 0.55f),
            size = Size(w * 0.44f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            style = Stroke(width = w * 0.022f)
        )

        // Little Feet
        drawOval(color = bodyColor, topLeft = Offset(cx - w * 0.18f, h * 0.81f), size = Size(w * 0.14f, h * 0.10f))
        drawOval(color = bodyColor, topLeft = Offset(cx + w * 0.04f, h * 0.81f), size = Size(w * 0.14f, h * 0.10f))
        drawOval(color = outlineColor, topLeft = Offset(cx - w * 0.18f, h * 0.81f), size = Size(w * 0.14f, h * 0.10f), style = Stroke(width = w * 0.02f))
        drawOval(color = outlineColor, topLeft = Offset(cx + w * 0.04f, h * 0.81f), size = Size(w * 0.14f, h * 0.10f), style = Stroke(width = w * 0.02f))

        // Cape Collar Clasp
        drawCircle(color = capeGold, radius = w * 0.038f, center = Offset(cx, h * 0.61f))

        // 4. Round Head
        drawOval(
            color = bodyColor,
            topLeft = Offset(cx - w * 0.30f, h * 0.24f),
            size = Size(w * 0.60f, h * 0.40f)
        )
        drawOval(
            color = outlineColor,
            topLeft = Offset(cx - w * 0.30f, h * 0.24f),
            size = Size(w * 0.60f, h * 0.40f),
            style = Stroke(width = w * 0.024f)
        )

        // 5. Golden Crown on top of head
        val crownPath = Path().apply {
            moveTo(cx - w * 0.14f, h * 0.26f)
            lineTo(cx - w * 0.17f, h * 0.12f)
            lineTo(cx - w * 0.06f, h * 0.18f)
            lineTo(cx, h * 0.09f)
            lineTo(cx + w * 0.06f, h * 0.18f)
            lineTo(cx + w * 0.17f, h * 0.12f)
            lineTo(cx + w * 0.14f, h * 0.26f)
            close()
        }
        drawPath(crownPath, color = capeGold)
        drawPath(crownPath, color = Color(0xFFB57C00), style = Stroke(width = w * 0.018f))
        drawCircle(color = capeRed, radius = w * 0.022f, center = Offset(cx, h * 0.21f))

        // 6. Rosy Cheeks
        drawOval(color = blushColor, topLeft = Offset(cx - w * 0.22f, h * 0.46f), size = Size(w * 0.09f, h * 0.055f))
        drawOval(color = blushColor, topLeft = Offset(cx + w * 0.13f, h * 0.46f), size = Size(w * 0.09f, h * 0.055f))

        // 7. Eyes (blinking or expressive)
        val leftEye = Offset(cx - w * 0.11f, h * 0.43f)
        val rightEye = Offset(cx + w * 0.11f, h * 0.43f)
        if (isBlinking) {
            drawLine(outlineColor, Offset(leftEye.x - w * 0.035f, leftEye.y), Offset(leftEye.x + w * 0.035f, leftEye.y), strokeWidth = w * 0.024f, cap = StrokeCap.Round)
            drawLine(outlineColor, Offset(rightEye.x - w * 0.035f, rightEye.y), Offset(rightEye.x + w * 0.035f, rightEye.y), strokeWidth = w * 0.024f, cap = StrokeCap.Round)
        } else {
            drawCircle(color = outlineColor, radius = w * 0.032f, center = leftEye)
            drawCircle(color = outlineColor, radius = w * 0.032f, center = rightEye)
            drawCircle(color = Color.White, radius = w * 0.011f, center = Offset(leftEye.x - w * 0.01f, leftEye.y - w * 0.01f))
            drawCircle(color = Color.White, radius = w * 0.011f, center = Offset(rightEye.x - w * 0.01f, rightEye.y - w * 0.01f))
        }

        // 8. Cute Mouth based on mood
        val mouthY = h * 0.49f
        when (mood) {
            MascotMood.HOT_BUSY -> {
                drawCircle(color = outlineColor, radius = w * 0.025f, center = Offset(cx, mouthY + h * 0.01f))
                // Little blue sweat drop
                drawOval(color = OledColors.IosCyan, topLeft = Offset(cx + w * 0.20f, h * 0.30f), size = Size(w * 0.045f, h * 0.07f))
            }
            MascotMood.MUTED -> {
                drawLine(outlineColor, Offset(cx - w * 0.04f, mouthY + h * 0.01f), Offset(cx + w * 0.04f, mouthY + h * 0.01f), strokeWidth = w * 0.022f, cap = StrokeCap.Round)
            }
            else -> {
                val smilePath = Path().apply {
                    moveTo(cx - w * 0.055f, mouthY)
                    quadraticTo(cx - w * 0.028f, mouthY + h * 0.045f, cx, mouthY + h * 0.01f)
                    quadraticTo(cx + w * 0.028f, mouthY + h * 0.045f, cx + w * 0.055f, mouthY)
                }
                drawPath(smilePath, color = outlineColor, style = Stroke(width = w * 0.02f, cap = StrokeCap.Round))
            }
        }
    }
}
