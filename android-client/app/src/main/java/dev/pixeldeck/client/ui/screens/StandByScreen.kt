package dev.pixeldeck.client.ui.screens

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pixeldeck.client.data.HourlyWeatherPoint
import dev.pixeldeck.client.data.WeatherUiState
import dev.pixeldeck.client.model.DeckButton
import dev.pixeldeck.client.model.DeckConfigPayload
import dev.pixeldeck.client.model.DeckIconType
import dev.pixeldeck.client.model.MacNotificationPayload
import dev.pixeldeck.client.model.MediaCommandType
import dev.pixeldeck.client.model.MediaStatePayload
import dev.pixeldeck.client.model.SystemMetricsPayload
import dev.pixeldeck.client.ui.theme.OledColors
import dev.pixeldeck.client.ui.theme.parseHexColor
import dev.pixeldeck.client.ui.theme.rememberDecodedBase64Bitmap
import dev.pixeldeck.client.ui.theme.sfSymbolToVectorFallback
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val HairlineColor = Color.White.copy(alpha = 0.07f)
private const val POMODORO_DEFAULT_SECONDS = 25 * 60

@Composable
fun StandByScreen(
    metrics: SystemMetricsPayload,
    mediaState: MediaStatePayload,
    notifications: List<MacNotificationPayload>,
    weatherState: WeatherUiState,
    deckConfig: DeckConfigPayload,
    isPortrait: Boolean,
    onMediaCommand: (MediaCommandType) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAllNotifications: () -> Unit,
    onTriggerQuickButton: (DeckButton) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickButtons = remember(deckConfig) {
        deckConfig.pages.firstOrNull()?.buttons
            ?.sortedBy { it.slotIndex }
            ?.take(4)
            .orEmpty()
    }

    if (isPortrait) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(start = 22.dp, end = 22.dp, top = 52.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            FramelessClockWeatherHero(
                weather = weatherState,
                isPortrait = true,
                showHourly = true
            )

            HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BatteryStatusRow(metrics = metrics)
                MinimalTelemetryStrip(metrics = metrics)
            }

            if (quickButtons.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)
                QuickDeckActionsRow(
                    buttons = quickButtons,
                    onTrigger = onTriggerQuickButton
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

            MinimalPomodoroRow()

            HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

            MinimalMediaSection(
                mediaState = mediaState,
                outputVolume = metrics.outputVolume,
                isMicMuted = metrics.isMicMuted,
                isPortrait = true,
                onMediaCommand = onMediaCommand
            )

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
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                FramelessClockWeatherHero(
                    weather = weatherState,
                    isPortrait = false,
                    showHourly = false
                )

                HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

                MinimalMediaSection(
                    mediaState = mediaState,
                    outputVolume = metrics.outputVolume,
                    isMicMuted = metrics.isMicMuted,
                    isPortrait = false,
                    onMediaCommand = onMediaCommand
                )
            }

            VerticalDivider(
                thickness = 0.5.dp,
                color = HairlineColor,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                BatteryStatusRow(metrics = metrics)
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
 * Scaled-up frameless OLED hero clock with date, current weather, and optional 4-hour forecast strip.
 */
@Composable
private fun FramelessClockWeatherHero(
    weather: WeatherUiState,
    isPortrait: Boolean,
    showHourly: Boolean,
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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = timeStr,
                color = OledColors.TextPrimary,
                fontSize = if (isPortrait) 86.sp else 80.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = (-3.5).sp,
                maxLines = 1
            )

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = weatherIcon,
                        contentDescription = weather.conditionText,
                        tint = OledColors.TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = weather.temperatureC?.let { "${it.roundToInt()}°" } ?: "--°",
                        color = OledColors.TextPrimary,
                        fontSize = 26.sp,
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

        if (showHourly && weather.hourly.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            HourlyForecastStrip(points = weather.hourly)
        }
    }
}

@Composable
private fun HourlyForecastStrip(points: List<HourlyWeatherPoint>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        points.forEach { pt ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = pt.hourLabel,
                    color = OledColors.TextTertiary,
                    fontSize = 11.sp
                )
                Icon(
                    imageVector = weatherCodeToIcon(pt.weatherCode, isDay = true),
                    contentDescription = null,
                    tint = OledColors.TextSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${pt.tempC.roundToInt()}°",
                    color = OledColors.TextPrimary.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Light
                )
            }
        }
    }
}

/**
 * Live MacBook + Pixel battery status row.
 */
@Composable
private fun BatteryStatusRow(metrics: SystemMetricsPayload) {
    val context = LocalContext.current
    var pixelBatteryPct by remember { mutableIntStateOf(100) }
    var pixelCharging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                if (level >= 0) {
                    pixelBatteryPct = ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
                }
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                pixelCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            }
            delay(30_000L)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LaptopMac,
                contentDescription = "Mac",
                tint = OledColors.TextTertiary,
                modifier = Modifier.size(14.dp)
            )
            val macText = metrics.batteryPercent?.let { "$it%" } ?: "AC"
            val macCharging = metrics.isCharging == true
            Text(
                text = "Mac $macText",
                color = OledColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal
            )
            if (macCharging) {
                Icon(
                    imageVector = Icons.Rounded.BatteryChargingFull,
                    contentDescription = "Cargando",
                    tint = OledColors.IosGreen,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Smartphone,
                contentDescription = "Pixel",
                tint = OledColors.TextTertiary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "Pixel $pixelBatteryPct%",
                color = OledColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal
            )
            Icon(
                imageVector = if (pixelCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                contentDescription = null,
                tint = if (pixelCharging) OledColors.IosGreen else OledColors.TextTertiary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * Razor-thin minimalist telemetry strip (CPU, RAM used/total, Temp).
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
            label = "RAM ${metrics.ramTotalGb.roundToInt()}G",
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
                letterSpacing = 0.8.sp
            )
            Text(
                text = value,
                color = OledColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Light
            )
        }
        LinearProgressIndicator(
            progress = { animated.coerceAtLeast(0.02f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(CircleShape),
            color = accentColor.copy(alpha = 0.85f),
            trackColor = Color.White.copy(alpha = 0.07f)
        )
    }
}

/**
 * 4 favorite Stream Deck quick actions right inside StandBy for 1-tap desktop control.
 */
@Composable
private fun QuickDeckActionsRow(
    buttons: List<DeckButton>,
    onTrigger: (DeckButton) -> Unit
) {
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        buttons.forEach { btn ->
            val accent = remember(btn.accentColor) { parseHexColor(btn.accentColor) }
            val decodedIcon by rememberDecodedBase64Bitmap(btn.iconBase64)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(82.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF070709))
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTrigger(btn)
                    }
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when (btn.iconType) {
                    DeckIconType.APP_ICON -> {
                        if (decodedIcon != null) {
                            Image(
                                bitmap = decodedIcon!!,
                                contentDescription = btn.label,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        } else {
                            Icon(
                                imageVector = sfSymbolToVectorFallback(btn.iconName),
                                contentDescription = btn.label,
                                tint = accent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    DeckIconType.SF_SYMBOL -> {
                        if (decodedIcon != null) {
                            Image(
                                bitmap = decodedIcon!!,
                                contentDescription = btn.label,
                                colorFilter = ColorFilter.tint(accent),
                                modifier = Modifier.size(26.dp)
                            )
                        } else {
                            Icon(
                                imageVector = sfSymbolToVectorFallback(btn.iconName),
                                contentDescription = btn.label,
                                tint = accent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = btn.label,
                    color = OledColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Ultra-minimalist 25:00 Pomodoro desk focus timer with 1-tap Play/Pause and Reset.
 */
@Composable
private fun MinimalPomodoroRow() {
    val haptic = LocalHapticFeedback.current
    var remainingSec by remember { mutableIntStateOf(POMODORO_DEFAULT_SECONDS) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning) {
        while (isRunning && remainingSec > 0) {
            delay(1_000L)
            remainingSec -= 1
            if (remainingSec == 0) {
                isRunning = false
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    val mins = remainingSec / 60
    val secs = remainingSec % 60
    val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)
    val progress = 1f - (remainingSec.toFloat() / POMODORO_DEFAULT_SECONDS.toFloat())

    Column(
        modifier = Modifier.fillMaxWidth(),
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
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = "Pomodoro",
                    tint = if (isRunning) OledColors.IosOrange else OledColors.TextTertiary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isRunning) "Enfoque activo" else "Pomodoro",
                    color = OledColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = formatted,
                    color = if (isRunning) OledColors.TextPrimary else OledColors.TextSecondary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Light
                )
                BorderlessIconAction(
                    icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    description = if (isRunning) "Pausar Pomodoro" else "Iniciar Pomodoro",
                    tint = if (isRunning) OledColors.IosOrange else OledColors.TextPrimary,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (remainingSec == 0) remainingSec = POMODORO_DEFAULT_SECONDS
                        isRunning = !isRunning
                    }
                )
                BorderlessIconAction(
                    icon = Icons.Rounded.Refresh,
                    description = "Reiniciar Pomodoro",
                    tint = OledColors.TextTertiary,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isRunning = false
                        remainingSec = POMODORO_DEFAULT_SECONDS
                    }
                )
            }
        }

        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .clip(CircleShape),
            color = if (isRunning) OledColors.IosOrange else OledColors.TextTertiary,
            trackColor = Color.White.copy(alpha = 0.06f)
        )
    }
}

/**
 * Minimalist media & audio control section with track elapsed/total duration.
 */
@Composable
private fun MinimalMediaSection(
    mediaState: MediaStatePayload,
    outputVolume: Int,
    isMicMuted: Boolean,
    isPortrait: Boolean,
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
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(if (isPortrait) 54.dp else 46.dp)
                    .clip(RoundedCornerShape(12.dp))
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
                        modifier = Modifier.size(20.dp)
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

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(CircleShape),
                color = if (hasTrack) OledColors.TextPrimary.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.12f),
                trackColor = Color.White.copy(alpha = 0.06f)
            )
            if (hasTrack && mediaState.durationMs > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDurationMs(localProgressMs),
                        color = OledColors.TextTertiary,
                        fontSize = 10.sp
                    )
                    Text(
                        text = formatDurationMs(mediaState.durationMs),
                        color = OledColors.TextTertiary,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        .size(48.dp)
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
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        .size(52.dp)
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
                        modifier = Modifier.size(26.dp)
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
            .size(48.dp)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(24.dp)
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
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(OledColors.GlassSurface)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClearAll()
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Borrar todas las notificaciones",
                        tint = OledColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Borrar todo",
                        color = OledColors.TextSecondary,
                        fontSize = 12.sp,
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
                .size(44.dp)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Descartar",
                tint = OledColors.TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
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
