package dev.pixeldeck.client.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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

@Composable
fun StandByScreen(
    metrics: SystemMetricsPayload,
    mediaState: MediaStatePayload,
    notifications: List<MacNotificationPayload>,
    weatherState: WeatherUiState,
    isPortrait: Boolean,
    onMediaCommand: (MediaCommandType) -> Unit,
    onDismissNotification: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isPortrait) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MinimalClockWeatherHeader(weather = weatherState)

            TelemetryRingsCard(
                metrics = metrics,
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )

            SpotifyCard(
                mediaState = mediaState,
                outputVolume = metrics.outputVolume,
                isMicMuted = metrics.isMicMuted,
                compact = true,
                onMediaCommand = onMediaCommand,
                modifier = Modifier.fillMaxWidth()
            )

            NotificationsFeedCard(
                notifications = notifications,
                onDismiss = onDismissNotification,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(top = 12.dp, bottom = 12.dp, end = 16.dp, start = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MinimalClockWeatherHeader(
                    weather = weatherState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.95f)
                )

                SpotifyCard(
                    mediaState = mediaState,
                    outputVolume = metrics.outputVolume,
                    isMicMuted = metrics.isMicMuted,
                    compact = false,
                    onMediaCommand = onMediaCommand,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.95f)
                )
            }

            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TelemetryRingsCard(
                    metrics = metrics,
                    compact = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.84f)
                )

                NotificationsFeedCard(
                    notifications = notifications,
                    onDismiss = onDismissNotification,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.06f)
                )
            }
        }
    }
}

/**
 * Minimalist unified Clock + Weather hero widget with clean typography and open negative space.
 */
@Composable
private fun MinimalClockWeatherHeader(
    weather: WeatherUiState,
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
    val weatherTint = when {
        weather.weatherCode == 0 && weather.isDay -> OledColors.IosOrange
        weather.weatherCode in 51..82 -> OledColors.IosCyan
        weather.weatherCode >= 95 -> OledColors.IosPurple
        else -> OledColors.TextSecondary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, OledColors.SubtleBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.Center) {
            Text(
                text = dateStr,
                color = OledColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = timeStr,
                color = OledColors.TextPrimary,
                fontSize = 64.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-2.5).sp,
                maxLines = 1
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = weatherIcon,
                    contentDescription = weather.conditionText,
                    tint = weatherTint,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = weather.temperatureC?.let { "${it.roundToInt()}°" } ?: "--°",
                    color = OledColors.TextPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Light
                )
            }
            Text(
                text = weather.conditionText,
                color = OledColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (weather.highC != null && weather.lowC != null) {
                Text(
                    text = "${weather.lowC.roundToInt()}° / ${weather.highC.roundToInt()}°",
                    color = OledColors.TextTertiary,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SpotifyCard(
    mediaState: MediaStatePayload,
    outputVolume: Int,
    isMicMuted: Boolean,
    compact: Boolean,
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
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, OledColors.SubtleBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = if (compact) 14.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 52.dp else 60.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(OledColors.GlassElevated),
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
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (hasTrack) mediaState.track else "En reposo",
                    color = OledColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (hasTrack) mediaState.artist else "Spotify · Apple Music",
                    color = OledColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "$outputVolume%",
                color = OledColors.TextTertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(CircleShape),
            color = if (hasTrack) OledColors.TextPrimary else OledColors.TextTertiary,
            trackColor = Color.White.copy(alpha = 0.08f)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaIconButton(
                    icon = Icons.AutoMirrored.Rounded.VolumeDown,
                    description = "Bajar volumen",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMediaCommand(MediaCommandType.VOL_DOWN)
                    }
                )
                MediaIconButton(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    description = "Subir volumen",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMediaCommand(MediaCommandType.VOL_UP)
                    }
                )
                MediaIconButton(
                    icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    description = if (isMicMuted) "Activar micrófono" else "Silenciar micrófono",
                    tint = if (isMicMuted) Color.White else OledColors.TextSecondary,
                    containerColor = if (isMicMuted) OledColors.IosRed else OledColors.GlassElevated,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onMediaCommand(MediaCommandType.MUTE_MIC)
                    }
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaIconButton(
                    icon = Icons.Rounded.SkipPrevious,
                    description = "Anterior",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMediaCommand(MediaCommandType.PREVIOUS)
                    }
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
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
                        modifier = Modifier.size(22.dp)
                    )
                }
                MediaIconButton(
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
private fun MediaIconButton(
    icon: ImageVector,
    description: String,
    tint: Color = OledColors.TextSecondary,
    containerColor: Color = OledColors.GlassElevated,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun TelemetryRingsCard(
    metrics: SystemMetricsPayload,
    compact: Boolean,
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
        else -> OledColors.IosPink
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, OledColors.SubtleBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = if (compact) 14.dp else 16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActivityRingGauge(
                progress = cpuFraction,
                ringColor = OledColors.IosCyan,
                centerValue = "${metrics.cpuPercent.roundToInt()}%",
                label = "CPU",
                ringSize = if (compact) 62.dp else 72.dp
            )
            ActivityRingGauge(
                progress = ramFraction,
                ringColor = OledColors.IosGreen,
                centerValue = String.format(Locale.US, "%.1fG", metrics.ramUsedGb),
                label = "RAM",
                ringSize = if (compact) 62.dp else 72.dp
            )
            ActivityRingGauge(
                progress = tempFraction,
                ringColor = tempColor,
                centerValue = "${metrics.tempCelsius.roundToInt()}°",
                label = "TEMP",
                ringSize = if (compact) 62.dp else 72.dp
            )
        }
    }
}

@Composable
private fun ActivityRingGauge(
    progress: Float,
    ringColor: Color,
    centerValue: String,
    label: String,
    ringSize: androidx.compose.ui.unit.Dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 650),
        label = "ringProgress_$label"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.size(ringSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                val stroke = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = Color.White.copy(alpha = 0.08f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress.coerceAtLeast(0.03f),
                    useCenter = false,
                    style = stroke
                )
            }
            Text(
                text = centerValue,
                color = OledColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Text(
            text = label,
            color = OledColors.TextTertiary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun NotificationsFeedCard(
    notifications: List<MacNotificationPayload>,
    onDismiss: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, OledColors.SubtleBorder, RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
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

        if (notifications.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = OledColors.TextTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Sin notificaciones",
                        color = OledColors.TextTertiary,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(notifications, key = { it.id }) { item ->
                    NotificationRowItem(
                        notification = item,
                        onDismiss = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismiss(item.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationRowItem(
    notification: MacNotificationPayload,
    onDismiss: () -> Unit
) {
    val iconBitmap by rememberDecodedBase64Bitmap(notification.appIconBase64)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OledColors.GlassElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(OledColors.PureBlack),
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
                    tint = OledColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = notification.appName,
                    color = OledColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Text(
                    text = notification.title,
                    color = OledColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (notification.body.isNotBlank()) {
                Text(
                    text = notification.body,
                    color = OledColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss),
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
