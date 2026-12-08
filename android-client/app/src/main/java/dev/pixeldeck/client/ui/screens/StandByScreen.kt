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
    onMediaCommand: (MediaCommandType) -> Unit,
    onDismissNotification: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp, bottom = 12.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // LEFT COLUMN: Large Clock + Local Weather + Media & Audio Card
        Column(
            modifier = Modifier
                .weight(1.05f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.95f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClockHeroCard(modifier = Modifier.weight(1.25f).fillMaxHeight())
                WeatherCard(weather = weatherState, modifier = Modifier.weight(0.85f).fillMaxHeight())
            }

            SpotifyCard(
                mediaState = mediaState,
                outputVolume = metrics.outputVolume,
                isMicMuted = metrics.isMicMuted,
                onMediaCommand = onMediaCommand,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.95f)
            )
        }

        // RIGHT COLUMN: Activity Rings (CPU/RAM/Temp) + Scrollable macOS Notifications Feed
        Column(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TelemetryRingsCard(
                metrics = metrics,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.82f)
            )

            NotificationsFeedCard(
                notifications = notifications,
                onDismiss = onDismissNotification,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.08f)
            )
        }
    }
}

@Composable
private fun ClockHeroCard(modifier: Modifier = Modifier) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val date = remember(nowMs / 1000L) { Date(nowMs) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFormatter = remember { SimpleDateFormat("EEE, d MMM", Locale("es", "ES")) }

    val timeStr = timeFormatter.format(date)
    val dateStr = dateFormatter.format(date).uppercase(Locale("es", "ES"))

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(OledColors.GlassSurface)
            .border(1.dp, OledColors.SubtleBorder, RoundedCornerShape(26.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Column(verticalArrangement = Arrangement.Center) {
            Text(
                text = dateStr,
                color = OledColors.IosRed,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = timeStr,
                color = OledColors.TextPrimary,
                fontSize = 66.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-2).sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WeatherCard(
    weather: WeatherUiState,
    modifier: Modifier = Modifier
) {
    val icon = remember(weather.weatherCode, weather.isDay) {
        weatherCodeToIcon(weather.weatherCode, weather.isDay)
    }

    val accentTint = when {
        weather.weatherCode == 0 && weather.isDay -> OledColors.IosOrange
        weather.weatherCode in 51..82 -> OledColors.IosCyan
        weather.weatherCode >= 95 -> OledColors.IosPurple
        else -> OledColors.IosBlue
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(OledColors.GlassSurface)
            .border(1.dp, OledColors.SubtleBorder, RoundedCornerShape(26.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = weather.locationLabel,
                color = OledColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = icon,
                contentDescription = weather.conditionText,
                tint = accentTint,
                modifier = Modifier.size(22.dp)
            )
        }

        Text(
            text = weather.temperatureC?.let { "${it.roundToInt()}°" } ?: "--°",
            color = OledColors.TextPrimary,
            fontSize = 40.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-1).sp
        )

        Column {
            Text(
                text = weather.conditionText,
                color = OledColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (weather.highC != null && weather.lowC != null) {
                Text(
                    text = "Máx ${weather.highC.roundToInt()}° · Mín ${weather.lowC.roundToInt()}°",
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
    onMediaCommand: (MediaCommandType) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val artworkBitmap by rememberDecodedBase64Bitmap(mediaState.artworkBase64)
    val hasTrack = mediaState.track.isNotBlank()

    // Smooth local progress interpolation so macOS doesn't need to push heavy snapshots every second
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
            .clip(RoundedCornerShape(26.dp))
            .background(OledColors.GlassSurface)
            .border(1.dp, OledColors.SubtleBorder, RoundedCornerShape(26.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(OledColors.GlassElevated)
                    .border(1.dp, OledColors.GlassBorder, RoundedCornerShape(16.dp)),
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
                        tint = OledColors.IosGreen,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = if (hasTrack) mediaState.track else "Multimedia en reposo",
                    color = OledColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (hasTrack) mediaState.artist else "Spotify o Apple Music en tu Mac",
                    color = OledColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (mediaState.album.isNotBlank()) mediaState.album else "Volumen Mac: $outputVolume%",
                    color = OledColors.TextTertiary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = OledColors.IosGreen,
            trackColor = Color.White.copy(alpha = 0.12f)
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
                    description = "Bajar volumen ($outputVolume%)",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMediaCommand(MediaCommandType.VOL_DOWN)
                    }
                )
                MediaIconButton(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    description = "Subir volumen ($outputVolume%)",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMediaCommand(MediaCommandType.VOL_UP)
                    }
                )
                MediaIconButton(
                    icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    description = if (isMicMuted) "Activar micrófono" else "Silenciar micrófono",
                    tint = if (isMicMuted) Color.White else OledColors.TextPrimary,
                    containerColor = if (isMicMuted) OledColors.IosRed else OledColors.GlassElevated,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onMediaCommand(MediaCommandType.MUTE_MIC)
                    }
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(OledColors.IosGreen)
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
                        modifier = Modifier.size(26.dp)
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
    tint: Color = OledColors.TextPrimary,
    containerColor: Color = OledColors.GlassElevated,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun TelemetryRingsCard(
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
        else -> OledColors.IosPink
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(OledColors.GlassSurface)
            .border(1.dp, OledColors.SubtleBorder, RoundedCornerShape(26.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "APPLE SILICON TELEMETRY",
                color = OledColors.TextTertiary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Text(
                text = if (metrics.isMicMuted) "MIC SILENCIADO · VOL ${metrics.outputVolume}%" else "VOL ${metrics.outputVolume}%",
                color = if (metrics.isMicMuted) OledColors.IosRed else OledColors.TextTertiary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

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
                subLabel = "Carga"
            )
            ActivityRingGauge(
                progress = ramFraction,
                ringColor = OledColors.IosGreen,
                centerValue = String.format(Locale.US, "%.1f", metrics.ramUsedGb),
                label = "RAM GB",
                subLabel = "de ${metrics.ramTotalGb.roundToInt()} GB"
            )
            ActivityRingGauge(
                progress = tempFraction,
                ringColor = tempColor,
                centerValue = "${metrics.tempCelsius.roundToInt()}°",
                label = "TEMP",
                subLabel = "SoC °C"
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
    subLabel: String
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
            modifier = Modifier.size(76.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = ringColor.copy(alpha = 0.18f),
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
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = ringColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(subLabel, color = OledColors.TextTertiary, fontSize = 10.sp)
        }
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
            .clip(RoundedCornerShape(26.dp))
            .background(OledColors.GlassSurface)
            .border(1.dp, OledColors.SubtleBorder, RoundedCornerShape(26.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "NOTIFICACIONES MACOS",
                color = OledColors.TextTertiary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            if (notifications.isNotEmpty()) {
                Text(
                    text = "${notifications.size}",
                    color = OledColors.IosBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = OledColors.TextTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Sin notificaciones recientes",
                        color = OledColors.TextTertiary,
                        fontSize = 13.sp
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
            .clip(RoundedCornerShape(16.dp))
            .background(OledColors.GlassElevated)
            .border(1.dp, OledColors.SubtleBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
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
                    tint = OledColors.IosBlue,
                    modifier = Modifier.size(18.dp)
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
                    color = OledColors.IosCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = notification.title,
                    color = OledColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (notification.body.isNotBlank()) {
                Text(
                    text = notification.body,
                    color = OledColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Descartar",
                tint = OledColors.TextSecondary,
                modifier = Modifier.size(15.dp)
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
