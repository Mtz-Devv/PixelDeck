package dev.pixeldeck.client.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pixeldeck.client.model.MacNotificationPayload
import dev.pixeldeck.client.model.MediaCommandType
import dev.pixeldeck.client.model.MediaStatePayload
import dev.pixeldeck.client.model.SystemMetricsPayload
import dev.pixeldeck.client.ui.theme.OledColors
import dev.pixeldeck.client.ui.theme.rememberDecodedBase64Bitmap
import kotlinx.coroutines.delay
import java.util.Locale

private const val POMODORO_DEFAULT_SECONDS = 25 * 60

/**
 * Dedicated OLED Media, Pomodoro Focus Timer, and macOS Notifications screen (with "Borrar todo").
 */
@Composable
fun MediaNotifScreen(
    metrics: SystemMetricsPayload,
    mediaState: MediaStatePayload,
    notifications: List<MacNotificationPayload>,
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
                .padding(start = 16.dp, end = 16.dp, top = 48.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MediaControlCard(
                mediaState = mediaState,
                outputVolume = metrics.outputVolume,
                isMicMuted = metrics.isMicMuted,
                onMediaCommand = onMediaCommand
            )

            PomodoroFocusCard()

            NotificationsCard(
                notifications = notifications,
                onDismiss = onDismissNotification,
                onClearAll = onClearAllNotifications,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MediaControlCard(
                    mediaState = mediaState,
                    outputVolume = metrics.outputVolume,
                    isMicMuted = metrics.isMicMuted,
                    onMediaCommand = onMediaCommand,
                    modifier = Modifier.weight(1f)
                )
                PomodoroFocusCard()
            }

            NotificationsCard(
                notifications = notifications,
                onDismiss = onDismissNotification,
                onClearAll = onClearAllNotifications,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun MediaControlCard(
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
    } else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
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
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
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
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = OledColors.TextTertiary, modifier = Modifier.size(24.dp))
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                color = OledColors.IosCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(CircleShape),
                color = if (hasTrack) OledColors.IosCyan else Color.White.copy(alpha = 0.12f),
                trackColor = Color.White.copy(alpha = 0.07f)
            )
            if (hasTrack && mediaState.durationMs > 0L) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatMs(localProgressMs), color = OledColors.TextTertiary, fontSize = 10.sp)
                    Text(formatMs(mediaState.durationMs), color = OledColors.TextTertiary, fontSize = 10.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                LargeTouchIconButton(Icons.AutoMirrored.Rounded.VolumeDown, "Bajar volumen") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMediaCommand(MediaCommandType.VOL_DOWN)
                }
                LargeTouchIconButton(Icons.AutoMirrored.Rounded.VolumeUp, "Subir volumen") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMediaCommand(MediaCommandType.VOL_UP)
                }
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
                        contentDescription = "Micrófono",
                        tint = if (isMicMuted) OledColors.IosRed else OledColors.TextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                LargeTouchIconButton(Icons.Rounded.SkipPrevious, "Anterior") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMediaCommand(MediaCommandType.PREVIOUS)
                }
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
                LargeTouchIconButton(Icons.Rounded.SkipNext, "Siguiente") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMediaCommand(MediaCommandType.NEXT)
                }
            }
        }
    }
}

@Composable
private fun PomodoroFocusCard() {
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

    val formatted = String.format(Locale.US, "%02d:%02d", remainingSec / 60, remainingSec % 60)
    val progress = 1f - (remainingSec.toFloat() / POMODORO_DEFAULT_SECONDS.toFloat())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = "Pomodoro",
                    tint = if (isRunning) OledColors.IosOrange else OledColors.TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isRunning) "Enfoque" else "Pomodoro",
                    color = OledColors.TextSecondary,
                    fontSize = 13.sp
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = formatted,
                    color = OledColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Light
                )
                LargeTouchIconButton(
                    icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    description = "Iniciar/Pausar",
                    tint = if (isRunning) OledColors.IosOrange else OledColors.TextPrimary
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (remainingSec == 0) remainingSec = POMODORO_DEFAULT_SECONDS
                    isRunning = !isRunning
                }
                LargeTouchIconButton(Icons.Rounded.Refresh, "Reiniciar", tint = OledColors.TextTertiary) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isRunning = false
                    remainingSec = POMODORO_DEFAULT_SECONDS
                }
            }
        }

        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(CircleShape),
            color = if (isRunning) OledColors.IosOrange else OledColors.TextTertiary,
            trackColor = Color.White.copy(alpha = 0.06f)
        )
    }
}

@Composable
private fun NotificationsCard(
    notifications: List<MacNotificationPayload>,
    onDismiss: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Notificaciones", color = OledColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                if (notifications.isNotEmpty()) {
                    Text("${notifications.size}", color = OledColors.IosCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (notifications.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(OledColors.GlassElevated)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClearAll()
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Borrar todo", tint = OledColors.TextSecondary, modifier = Modifier.size(16.dp))
                    Text("Borrar todo", color = OledColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        if (notifications.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sin notificaciones recientes", color = OledColors.TextTertiary, fontSize = 13.sp, fontWeight = FontWeight.Light)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(notifications, key = { _, it -> it.id }) { idx, item ->
                    NotificationListRow(
                        notification = item,
                        onDismiss = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismiss(item.id)
                        }
                    )
                    if (idx < notifications.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.06f))
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationListRow(
    notification: MacNotificationPayload,
    onDismiss: () -> Unit
) {
    val iconBitmap by rememberDecodedBase64Bitmap(notification.appIconBase64)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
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
                Image(bitmap = iconBitmap!!, contentDescription = notification.appName, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Rounded.NotificationsNone, contentDescription = null, tint = OledColors.TextTertiary, modifier = Modifier.size(16.dp))
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(notification.appName, color = OledColors.IosCyan, fontSize = 11.sp, maxLines = 1)
                Text(notification.title, color = OledColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (notification.body.isNotBlank()) {
                Text(notification.body, color = OledColors.TextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }

        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Descartar", tint = OledColors.TextTertiary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun LargeTouchIconButton(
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
        Icon(imageVector = icon, contentDescription = description, tint = tint, modifier = Modifier.size(24.dp))
    }
}

private fun formatMs(ms: Long): String {
    val sec = (ms / 1_000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", sec / 60L, sec % 60L)
}
