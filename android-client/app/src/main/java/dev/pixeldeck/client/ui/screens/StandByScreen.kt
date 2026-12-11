package dev.pixeldeck.client.ui.screens

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pixeldeck.client.data.MarketTickerItem
import dev.pixeldeck.client.data.WeatherUiState
import dev.pixeldeck.client.model.MediaCommandType
import dev.pixeldeck.client.model.MediaStatePayload
import dev.pixeldeck.client.model.SystemMetricsPayload
import dev.pixeldeck.client.ui.components.MascotCompanionCard
import dev.pixeldeck.client.ui.theme.OledColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val CardBorder = Color.White.copy(alpha = 0.08f)

@Composable
fun StandByScreen(
    serverName: String,
    metrics: SystemMetricsPayload,
    mediaState: MediaStatePayload,
    notificationsCount: Int,
    weatherState: WeatherUiState,
    tickerItems: List<MarketTickerItem>,
    cpuHistory: List<Float>,
    ramHistory: List<Float>,
    netHistory: List<Float>,
    isPortrait: Boolean,
    onMediaCommand: (MediaCommandType) -> Unit,
    onClearAllNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isPortrait) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 14.dp, top = 46.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClockDateCard(
                        metrics = metrics,
                        modifier = Modifier
                            .weight(1.15f)
                            .height(148.dp)
                    )
                    WeatherCompactCard(
                        weather = weatherState,
                        modifier = Modifier
                            .weight(0.95f)
                            .height(148.dp)
                    )
                }

                MascotCompanionCard(
                    metrics = metrics,
                    mediaState = mediaState,
                    notificationsCount = notificationsCount,
                    onMediaCommand = onMediaCommand,
                    onClearAllNotifications = onClearAllNotifications,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                )

                HardwareTelemetryPanel(
                    serverName = serverName,
                    metrics = metrics,
                    mediaState = mediaState,
                    cpuHistory = cpuHistory,
                    ramHistory = ramHistory,
                    netHistory = netHistory,
                    onMediaCommand = onMediaCommand,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            MarketTickerStrip(items = tickerItems)
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 3-Column Dashboard matching the reference layout on pure OLED black
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Column 1: Clock + Weather
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClockDateCard(
                        metrics = metrics,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.05f)
                    )
                    WeatherCompactCard(
                        weather = weatherState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.95f)
                    )
                }

                // Column 2: Animated Royal Bear Mascot + Speech Bubble + "Dile algo..."
                MascotCompanionCard(
                    metrics = metrics,
                    mediaState = mediaState,
                    notificationsCount = notificationsCount,
                    onMediaCommand = onMediaCommand,
                    onClearAllNotifications = onClearAllNotifications,
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                )

                // Column 3: Hardware Telemetry (2 Circular Gauges + 2x2 Sparkline Grid)
                HardwareTelemetryPanel(
                    serverName = serverName,
                    metrics = metrics,
                    mediaState = mediaState,
                    cpuHistory = cpuHistory,
                    ramHistory = ramHistory,
                    netHistory = netHistory,
                    onMediaCommand = onMediaCommand,
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                )
            }

            // Bottom Live Crypto Marquee Ticker
            MarketTickerStrip(items = tickerItems)
        }
    }
}

@Composable
private fun ClockDateCard(
    metrics: SystemMetricsPayload,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pixelBattery by remember { mutableIntStateOf(100) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
                val lvl = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                if (lvl >= 0) pixelBattery = ((lvl * 100f) / scale).roundToInt().coerceIn(0, 100)
            }
            delay(30_000L)
        }
    }

    val date = remember(nowMs / 1000L) { Date(nowMs) }
    val hmFormatter = remember { SimpleDateFormat("H:mm", Locale.getDefault()) }
    val secFormatter = remember { SimpleDateFormat("ss", Locale.getDefault()) }
    val dateFormatter = remember { SimpleDateFormat("EEEE, d 'de' MMMM 'de' yyyy", Locale("es", "ES")) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, CardBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = hmFormatter.format(date),
                    color = OledColors.TextPrimary,
                    fontSize = 46.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-1.5).sp,
                    maxLines = 1
                )
                Text(
                    text = secFormatter.format(date),
                    color = OledColors.IosCyan,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            Text(
                text = dateFormatter.format(date).replaceFirstChar { it.uppercase() },
                color = OledColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 2,
                lineHeight = 14.sp
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF10131A))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.LaptopMac, contentDescription = null, tint = OledColors.IosCyan, modifier = Modifier.size(12.dp))
                Text(
                    text = metrics.batteryPercent?.let { "$it%" } ?: "AC",
                    color = OledColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
                if (metrics.isCharging == true) {
                    Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = OledColors.IosGreen, modifier = Modifier.size(11.dp))
                }
            }
            Text(
                text = "Pixel $pixelBattery%",
                color = OledColors.TextTertiary,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun WeatherCompactCard(
    weather: WeatherUiState,
    modifier: Modifier = Modifier
) {
    val icon = remember(weather.weatherCode, weather.isDay) {
        weatherCodeToIcon(weather.weatherCode, weather.isDay)
    }
    val tint = when {
        weather.weatherCode == 0 && weather.isDay -> OledColors.IosOrange
        weather.weatherCode in 51..82 -> OledColors.IosCyan
        else -> OledColors.TextPrimary
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, CardBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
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
                Icon(imageVector = icon, contentDescription = weather.conditionText, tint = tint, modifier = Modifier.size(26.dp))
                Column {
                    Text(
                        text = weather.temperatureC?.let { "${it.roundToInt()}°" } ?: "--°",
                        color = OledColors.TextPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-1).sp
                    )
                    Text(
                        text = weather.conditionText,
                        color = OledColors.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = weather.locationLabel,
                    color = OledColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (weather.highC != null && weather.lowC != null) {
                    Text(
                        text = "${weather.lowC.roundToInt()}° / ${weather.highC.roundToInt()}°",
                        color = OledColors.TextTertiary,
                        fontSize = 10.sp
                    )
                }
            }
        }

        if (weather.hourly.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                weather.hourly.take(3).forEach { pt ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(pt.hourLabel, color = OledColors.TextTertiary, fontSize = 10.sp)
                        Text("${pt.tempC.roundToInt()}°", color = OledColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/**
 * Right-hand Hardware Telemetry Dashboard: Status header + 2 Circular Arc Gauges + 2×2 Live Sparkline Grid.
 */
@Composable
private fun HardwareTelemetryPanel(
    serverName: String,
    metrics: SystemMetricsPayload,
    mediaState: MediaStatePayload,
    cpuHistory: List<Float>,
    ramHistory: List<Float>,
    netHistory: List<Float>,
    onMediaCommand: (MediaCommandType) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val ramPct = if (metrics.ramTotalGb > 0) {
        ((metrics.ramUsedGb / metrics.ramTotalGb) * 100.0).coerceIn(0.0, 100.0)
    } else 0.0
    val tempFraction = ((metrics.tempCelsius - 20.0) / 80.0).toFloat().coerceIn(0f, 1f)

    val (healthLabel, healthColor) = when {
        metrics.tempCelsius >= 80.0 || metrics.cpuPercent >= 85.0 -> "Caliente" to OledColors.IosRed
        metrics.tempCelsius >= 65.0 || metrics.cpuPercent >= 60.0 -> "Carga" to OledColors.IosOrange
        else -> "Óptimo" to OledColors.IosGreen
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, CardBorder, RoundedCornerShape(20.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header: Hostname + Health Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = serverName.uppercase(),
                color = OledColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(healthColor.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(healthColor))
                Text(healthLabel, color = healthColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Top Row: 2 Circular Arc Gauges (SoC Temp & RAM Usage)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArcGaugeMetric(
                progress = tempFraction,
                ringColor = if (metrics.tempCelsius >= 75.0) OledColors.IosRed else OledColors.IosCyan,
                centerText = "${metrics.tempCelsius.roundToInt()}°",
                subText = "SoC · CPU ${metrics.cpuPercent.roundToInt()}%",
                gaugeSize = 66.dp
            )
            ArcGaugeMetric(
                progress = (ramPct / 100.0).toFloat(),
                ringColor = OledColors.IosBlue,
                centerText = "${ramPct.roundToInt()}%",
                subText = String.format(Locale.US, "%.1f / %.0f GB", metrics.ramUsedGb, metrics.ramTotalGb),
                gaugeSize = 66.dp
            )
        }

        // Bottom 2×2 Mini Sparkline Cards
        Column(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SparklineMetricTile(
                    title = "CPU",
                    value = "${metrics.cpuPercent.roundToInt()}%",
                    accent = OledColors.IosCyan,
                    history = cpuHistory,
                    maxValue = 100f,
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                )
                SparklineMetricTile(
                    title = "RAM",
                    value = "${ramPct.roundToInt()}%",
                    accent = OledColors.IosPurple,
                    history = ramHistory,
                    maxValue = 100f,
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NetworkMetricTile(
                    rxKBps = metrics.netRxKBps,
                    txKBps = metrics.netTxKBps,
                    history = netHistory,
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                )

                // Quick Media & Mic tile
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0E1117))
                        .border(0.5.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(OledColors.IosCyan.copy(alpha = 0.16f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMediaCommand(MediaCommandType.PLAY_PAUSE)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (mediaState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = OledColors.IosCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (metrics.isMicMuted) OledColors.IosRed.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMediaCommand(MediaCommandType.MUTE_MIC)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (metrics.isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = "Mic",
                            tint = if (metrics.isMicMuted) OledColors.IosRed else OledColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArcGaugeMetric(
    progress: Float,
    ringColor: Color,
    centerText: String,
    subText: String,
    gaugeSize: Dp
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550),
        label = "arc_$subText"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(modifier = Modifier.size(gaugeSize), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = Color.White.copy(alpha = 0.08f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = stroke
                )
                drawArc(
                    color = ringColor,
                    startAngle = 135f,
                    sweepAngle = 270f * animated.coerceAtLeast(0.04f),
                    useCenter = false,
                    style = stroke
                )
            }
            Text(
                text = centerText,
                color = OledColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(text = subText, color = OledColors.TextTertiary, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
private fun SparklineMetricTile(
    title: String,
    value: String,
    accent: Color,
    history: List<Float>,
    maxValue: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E1117))
            .border(0.5.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        SparklineCanvas(
            values = history,
            maxValue = maxValue,
            color = accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .align(Alignment.BottomCenter)
        )
        Column(modifier = Modifier.align(Alignment.TopStart)) {
            Text(title, color = OledColors.TextTertiary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(value, color = OledColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun NetworkMetricTile(
    rxKBps: Double,
    txKBps: Double,
    history: List<Float>,
    modifier: Modifier = Modifier
) {
    val peak = (history.maxOrNull() ?: 100f).coerceAtLeast(100f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E1117))
            .border(0.5.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        SparklineCanvas(
            values = history,
            maxValue = peak,
            color = OledColors.IosGreen,
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .align(Alignment.BottomCenter)
        )
        Column(modifier = Modifier.align(Alignment.TopStart)) {
            Text("RED", color = OledColors.TextTertiary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "↓ ${formatRate(rxKBps)}",
                color = OledColors.IosCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Text(
                text = "↑ ${formatRate(txKBps)}",
                color = OledColors.IosGreen,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SparklineCanvas(
    values: List<Float>,
    maxValue: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.size < 2 || maxValue <= 0f) return@Canvas
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val linePath = Path()
        val fillPath = Path()

        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = (v / maxValue).coerceIn(0f, 1f)
            val y = size.height - (norm * size.height * 0.88f) - 2f
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = color.copy(alpha = 0.85f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Sleek OLED bottom scrolling market ticker (BTC, ETH, SOL, BNB, XRP, DOGE).
 */
@Composable
private fun MarketTickerStrip(
    items: List<MarketTickerItem>,
    modifier: Modifier = Modifier
) {
    val displayItems = items.ifEmpty {
        listOf(
            MarketTickerItem("BTC", 0.0, 0.0),
            MarketTickerItem("ETH", 0.0, 0.0),
            MarketTickerItem("SOL", 0.0, 0.0),
            MarketTickerItem("BNB", 0.0, 0.0),
            MarketTickerItem("XRP", 0.0, 0.0),
            MarketTickerItem("DOGE", 0.0, 0.0)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(OledColors.GlassSurface)
            .border(0.5.dp, CardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .basicMarquee(iterations = Int.MAX_VALUE, velocity = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            displayItems.forEach { quote ->
                val isUp = quote.change24hPercent >= 0.0
                val changeColor = if (isUp) OledColors.IosGreen else OledColors.IosRed
                val priceStr = when {
                    quote.priceUsd <= 0.0 -> "--"
                    quote.priceUsd >= 1000.0 -> String.format(Locale.US, "$%,.0f", quote.priceUsd)
                    quote.priceUsd >= 1.0 -> String.format(Locale.US, "$%.2f", quote.priceUsd)
                    else -> String.format(Locale.US, "$%.4f", quote.priceUsd)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(quote.symbol, color = OledColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(priceStr, color = OledColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    if (quote.priceUsd > 0.0) {
                        Icon(
                            imageVector = if (isUp) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = changeColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f%%", abs(quote.change24hPercent)),
                            color = changeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun formatRate(kbps: Double): String = if (kbps >= 1024.0) {
    String.format(Locale.US, "%.1f MB/s", kbps / 1024.0)
} else {
    String.format(Locale.US, "%.0f KB/s", kbps)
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
