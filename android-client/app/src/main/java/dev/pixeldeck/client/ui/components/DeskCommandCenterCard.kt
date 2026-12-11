package dev.pixeldeck.client.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pixeldeck.client.model.DeckButton
import dev.pixeldeck.client.model.DeckIconType
import dev.pixeldeck.client.model.MediaCommandType
import dev.pixeldeck.client.model.MediaStatePayload
import dev.pixeldeck.client.model.SystemMetricsPayload
import dev.pixeldeck.client.ui.theme.OledColors
import dev.pixeldeck.client.ui.theme.parseHexColor
import dev.pixeldeck.client.ui.theme.rememberDecodedBase64Bitmap
import dev.pixeldeck.client.ui.theme.sfSymbolToVectorFallback
import kotlinx.coroutines.delay

private val CenterCardBorder = Color.White.copy(alpha = 0.08f)

/**
 * Functional center dashboard column:
 * - Top: Live Spotify / Apple Music player with artwork, progress bar, transport & audio controls.
 * - Bottom: 4 quick-launch Stream Deck shortcuts (2×2 grid) for instant 1-tap Mac control.
 */
@Composable
fun DeskCommandCenterColumn(
    metrics: SystemMetricsPayload,
    mediaState: MediaStatePayload,
    quickButtons: List<DeckButton>,
    onMediaCommand: (MediaCommandType) -> Unit,
    onTriggerQuickButton: (DeckButton) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NowPlayingCenterCard(
            mediaState = mediaState,
            outputVolume = metrics.outputVolume,
            isMicMuted = metrics.isMicMuted,
            onMediaCommand = onMediaCommand,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.1f)
        )

        QuickShortcutsCenterCard(
            buttons = quickButtons,
            onTrigger = onTriggerQuickButton,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.9f)
        )
    }
}

@Composable
private fun NowPlayingCenterCard(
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
            .clip(RoundedCornerShape(20.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, CenterCardBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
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
                        tint = OledColors.IosCyan,
                        modifier = Modifier.size(22.dp)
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
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (hasTrack) mediaState.artist else "Spotify · Apple Music",
                    color = OledColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "$outputVolume%",
                color = OledColors.IosCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(CircleShape),
            color = if (hasTrack) OledColors.IosCyan else Color.White.copy(alpha = 0.12f),
            trackColor = Color.White.copy(alpha = 0.07f)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CenterTouchButton(Icons.AutoMirrored.Rounded.VolumeDown, "Vol -") {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onMediaCommand(MediaCommandType.VOL_DOWN)
            }
            CenterTouchButton(Icons.Rounded.SkipPrevious, "Anterior") {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onMediaCommand(MediaCommandType.PREVIOUS)
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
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
                    modifier = Modifier.size(24.dp)
                )
            }
            CenterTouchButton(Icons.Rounded.SkipNext, "Siguiente") {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onMediaCommand(MediaCommandType.NEXT)
            }
            CenterTouchButton(Icons.AutoMirrored.Rounded.VolumeUp, "Vol +") {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onMediaCommand(MediaCommandType.VOL_UP)
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (isMicMuted) OledColors.IosRed.copy(alpha = 0.24f) else Color.Transparent)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onMediaCommand(MediaCommandType.MUTE_MIC)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = "Mic",
                    tint = if (isMicMuted) OledColors.IosRed else OledColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickShortcutsCenterCard(
    buttons: List<DeckButton>,
    onTrigger: (DeckButton) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val slots = remember(buttons) { buttons.take(4) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(OledColors.GlassSurface)
            .border(0.75.dp, CenterCardBorder, RoundedCornerShape(20.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (slots.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Conecta tu Mac para accesos rápidos",
                    color = OledColors.TextTertiary,
                    fontSize = 11.sp
                )
            }
        } else {
            for (rowIdx in 0 until 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (colIdx in 0 until 2) {
                        val btn = slots.getOrNull(rowIdx * 2 + colIdx)
                        if (btn != null) {
                            QuickShortcutTile(
                                button = btn,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onTrigger(btn)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickShortcutTile(
    button: DeckButton,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = remember(button.accentColor) { parseHexColor(button.accentColor) }
    val decodedIcon by rememberDecodedBase64Bitmap(button.iconBase64)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E1117))
            .border(0.5.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (button.iconType) {
            DeckIconType.APP_ICON -> {
                if (decodedIcon != null) {
                    Image(
                        bitmap = decodedIcon!!,
                        contentDescription = button.label,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                } else {
                    Icon(
                        imageVector = sfSymbolToVectorFallback(button.iconName),
                        contentDescription = button.label,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            DeckIconType.SF_SYMBOL -> {
                if (decodedIcon != null) {
                    Image(
                        bitmap = decodedIcon!!,
                        contentDescription = button.label,
                        colorFilter = ColorFilter.tint(accent),
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = sfSymbolToVectorFallback(button.iconName),
                        contentDescription = button.label,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Text(
            text = button.label,
            color = OledColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CenterTouchButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = OledColors.TextSecondary,
            modifier = Modifier.size(22.dp)
        )
    }
}
