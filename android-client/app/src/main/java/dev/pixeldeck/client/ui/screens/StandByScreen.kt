package dev.pixeldeck.client.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pixeldeck.client.data.WeatherUiState
import dev.pixeldeck.client.model.MacNotificationPayload
import dev.pixeldeck.client.model.MediaCommandType
import dev.pixeldeck.client.model.MediaStatePayload
import dev.pixeldeck.client.model.SystemMetricsPayload
import dev.pixeldeck.client.ui.theme.OledColors
import dev.pixeldeck.client.ui.theme.rememberDecodedBase64Bitmap
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val HairlineColor = Color.White.copy(alpha = 0.07f)

@Composable
fun StandByScreen(
    metrics: SystemMetricsPayload,
    mediaState: MediaStatePayload,
    notifications: List<MacNotificationPayload>,
    weatherState: WeatherUiState,
    isPortrait: Boolean,
    onMediaCommand: (MediaCommandType) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAllNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isPortrait) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Spacer(modifier = Modifier.weight(0.35f))

            FramelessClockWeatherHero(
                weather = weatherState,
                isPortrait = true
            )

            HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

            MinimalTelemetryStrip(metrics = metrics)

            HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

            MinimalMediaSection(
                mediaState = mediaState,
                outputVolume = metrics.outputVolume,
                isMicMuted = metrics.isMicMuted,
                onMediaCommand = onMediaCommand
            )

            Spacer(modifier = Modifier.weight(0.65f))

            HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

            MinimalNotificationsSection(
                notifications = notifications,
                compact = true,
                onDismiss = onDismissNotification,
                onClearAll = onClearAllNotifications,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
            )
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Left Column: Frameless Clock + Weather & Minimal Media
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                FramelessClockWeatherHero(
                    weather = weatherState,
                    isPortrait = false
                )

                HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

                MinimalMediaSection(
                    mediaState = mediaState,
                    outputVolume = metrics.outputVolume,
                    isMicMuted = metrics.isMicMuted,
                    onMediaCommand = onMediaCommand
                )
            }

            VerticalDivider(
                thickness = 0.5.dp,
                color = HairlineColor,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // Right Column: Minimal Telemetry Strip & Clean Notifications Feed
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MinimalTelemetryStrip(metrics = metrics)

                HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

                MinimalNotificationsSection(
                    notifications = notifications,
                    compact = false,
                    onDismiss = onDismissNotification,
                    onClearAll = onClearAllNotifications,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

/**
 * Pure black frameless hero clock with quiet inline date & weather — zero boxes, zero borders.
 */
@Composable
private fun FramelessClockWeatherHero(
    weather: WeatherUiState,
    isPortrait: Boolean,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val date = remember(nowMs / 1000L) { Date(nowMs) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFormatter = remember { SimpleDateFormat("EEEE, d MMM", Locale("es", "ES")) }

    val timeStr = timeFormatter.format(date)
    val dateStr = dateFormatter.format(date).replaceFirstChar { it.uppercase() }
    val weatherIcon = remember(weather.weatherCode, weather.isDay) {
        weatherCodeToIcon(weather.weatherCode, weather.isDay)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = timeStr,
                color = OledColors.TextPrimary,
                fontSize = if (isPortrait) 74.sp else 78.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = (-3).sp,
                maxLines = 1
            )

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = weatherIcon,
                        contentDescription = weather.conditionText,
                        tint = OledColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = weather.temperatureC?.let { "${it.roundToInt()}°" } ?: "--°",
                        color = OledColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Light
                    )
                }
                Text(
                    text = weather.conditionText,
                    color = OledColors.TextTertiary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateStr,
                color = OledColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal
            )
            if (weather.highC != null && weather.lowC != null) {
                Text(
                    text = "${weather.lowC.roundToInt()}° / ${weather.highC.roundToInt()}°",
                    color = OledColors.TextTertiary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

/**
 * Razor-thin minimalist telemetry strip (CPU, RAM, Temp) with hairline progress indicators.
 */
@Composable
private fun MinimalTelemetryStrip(
    metrics: SystemMetricsPayload,
    modifier: Modifier = Modifier
) {
    val cpuFraction = (metrics.cpuPercent / 100.0).toFloat().coerceIn(0f, 1f)
    val ramFraction = if (metrics.ramTotalGb > 0) {
        (metrics.ramUsedGb / metrics.ramTotalGb).toFloat().coerceIn(0f, 1f)
    } else 0f
    val tempFraction = ((metrics.tempCelsius - 20.0) / 80.0).toFloat().coerceIn(0f, 1f)

    val tempColor = when {
        metrics.tempCelsius >= 80.0 -> OledColors.IosRed
        metrics.tempCelsius >= 65.0 -> OledColors.IosOrange
        else -> OledColors.TextPrimary
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MinimalMetricColumn(
            label = "CPU",
            value = "${metrics.cpuPercent.roundToInt()}%",
            progress = cpuFraction,
            accentColor = OledColors.IosCyan,
            modifier = Modifier.weight(1f)
        )
        MinimalMetricColumn(
            label = "RAM",
            value = String.format(Locale.US, "%.1fG", metrics.ramUsedGb),
            progress = ramFraction,
            accentColor = OledColors.IosGreen,
            modifier = Modifier.weight(1f)
        )
        MinimalMetricColumn(
            label = "TEMP",
            value = "${metrics.tempCelsius.roundToInt()}°",
            progress = tempFraction,
            accentColor = tempColor,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MinimalMetricColumn(
    label: String,
    value: String,
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 550),
        label = "metric_$label"
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = label,
                color = OledColors.TextTertiary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp
            )
            Text(
                text = value,
                color = OledColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Light
            )
        }
        LinearProgressIndicator(
            progress = { animated.coerceAtLeast(0.02f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(CircleShape),
            color = accentColor.copy(alpha = 0.85f),
            trackColor = Color.White.copy(alpha = 0.07f)
        )
    }
}

/**
 * Frameless media & audio control section with borderless icons.
 */
@Composable
private fun MinimalMediaSection(
    mediaState: MediaStatePayload,
    outputVolume: Int,
    isMicMuted: Boolean,
    onMediaCommand: (MediaCommandType) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val artworkBitmap by rememberDecodedBase64Bitmap(mediaState.artworkBase64)
    val hasTrack = mediaState.track.isNotBlank()

    var localProgressMs by remember(mediaState.track, mediaState.progressMs, mediaState.isPlaying) {
        mutableLongStateOf(mediaState.progressMs)
    }

    LaunchedEffect(mediaState.isPlaying, mediaState.progressMs, mediaState.durationMs, mediaState.track) {
        localProgressMs = mediaState.progressMs
        if (mediaState.isPlaying && mediaState.durationMs > 0L) {
            while (localProgressMs < mediaState.durationMs) {
                delay(1_000L)
                localProgressMs = (localProgressMs + 1_000L).coerceAtMost(mediaState.durationMs)
            }
        }
    }

    val progress = if (mediaState.durationMs > 0L) {
        (localProgressMs.toFloat() / mediaState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(OledColors.GlassSurface),
                contentAlignment = Alignment.Center
            ) {
                if (artworkBitmap != null) {
                    Image(
                        bitmap = artworkBitmap!!,
                        contentDescription = mediaState.album,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = OledColors.TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = if (hasTrack) mediaState.track else "En reposo",
                    color = OledColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (hasTrack) mediaState.artist else "Spotify · Apple Music",
                    color = OledColors.TextTertiary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "$outputVolume%",
                color = OledColors.TextTertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Light
            )
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .clip(CircleShape),
            color = if (hasTrack) OledColors.TextPrimary.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.12f),
            trackColor = Color.White.copy(alpha = 0.06f)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BorderlessIconAction(
                    icon = Icons.AutoMirrored.Rounded.VolumeDown,
                    description = "Bajar volumen",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMediaCommand(MediaCommandType.VOL_DOWN)
                    }
                )
                BorderlessIconAction(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    description = "Subir volumen",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMediaCommand(MediaCommandType.VOL_UP)
                    }
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isMicMuted) OledColors.IosRed.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onMediaCommand(MediaCommandType.MUTE_MIC)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (isMicMuted) "Activar micrófono" else "Silenciar micrófono",
                        tint = if (isMicMuted) OledColors.IosRed else OledColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BorderlessIconAction(
                    icon = Icons.Rounded.SkipPrevious,
                    description = "Anterior",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMediaCommand(MediaCommandType.PREVIOUS)
                    }
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(OledColors.TextPrimary)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onMediaCommand(MediaCommandType.PLAY_PAUSE)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                }
                BorderlessIconAction(
                    icon = Icons.Rounded.SkipNext,
                    description = "Siguiente",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMediaCommand(MediaCommandType.NEXT)
                    }
                )
            }
        }
    }
}

@Composable
private fun BorderlessIconAction(
    icon: ImageVector,
    description: String,
    tint: Color = OledColors.TextSecondary,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(36.dp)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * Clean hairline-separated notifications list with a one-tap "Borrar todo" action button.
 */
@Composable
private fun MinimalNotificationsSection(
    notifications: List<MacNotificationPayload>,
    compact: Boolean,
    onDismiss: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Notificaciones",
                    color = OledColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                if (notifications.isNotEmpty()) {
                    Text(
                        text = "${notifications.size}",
                        color = OledColors.TextTertiary,
                        fontSize = 11.sp
                    )
                }
            }

            if (notifications.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClearAll()
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Borrar todas las notificaciones",
                        tint = OledColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Borrar todo",
                        color = OledColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (notifications.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Sin notificaciones",
                    color = OledColors.TextTertiary.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Light
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(notifications, key = { _, item -> item.id }) { index, item ->
                    MinimalNotificationRow(
                        notification = item,
                        compact = compact,
                        onDismiss = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismiss(item.id)
                        }
                    )
                    if (index < notifications.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = HairlineColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalNotificationRow(
    notification: MacNotificationPayload,
    compact: Boolean,
    onDismiss: () -> Unit
) {
    val iconBitmap by rememberDecodedBase64Bitmap(notification.appIconBase64)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (compact) 7.dp else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(OledColors.GlassSurface),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap!!,
                    contentDescription = notification.appName,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.NotificationsNone,
                    contentDescription = null,
                    tint = OledColors.TextTertiary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = notification.appName,
                    color = OledColors.TextTertiary,
                    fontSize = 11.sp,
                    maxLines = 1
                )
                Text(
                    text = notification.title,
                    color = OledColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (notification.body.isNotBlank()) {
                Text(
                    text = notification.body,
                    color = OledColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Light,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Descartar",
                tint = OledColors.TextTertiary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

private fun weatherCodeToIcon(code: Int, isDay: Boolean): ImageVector = when (code) {
    0 -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    1, 2 -> Icons.Rounded.WbCloudy
    3, 45, 48 -> Icons.Rounded.Cloud
    51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Rounded.WaterDrop
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.WbCloudy
}
