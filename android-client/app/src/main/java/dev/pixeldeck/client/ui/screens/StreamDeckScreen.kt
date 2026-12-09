package dev.pixeldeck.client.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pixeldeck.client.model.ActionAckPayload
import dev.pixeldeck.client.model.DeckButton
import dev.pixeldeck.client.model.DeckConfigPayload
import dev.pixeldeck.client.model.DeckIconType
import dev.pixeldeck.client.model.DeckPage
import dev.pixeldeck.client.ui.theme.OledColors
import dev.pixeldeck.client.ui.theme.parseHexColor
import dev.pixeldeck.client.ui.theme.rememberDecodedBase64Bitmap
import dev.pixeldeck.client.ui.theme.sfSymbolToVectorFallback
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

@Composable
fun StreamDeckScreen(
    deckConfig: DeckConfigPayload,
    actionAcks: SharedFlow<ActionAckPayload>,
    isPortrait: Boolean,
    onTriggerButton: (DeckButton) -> Unit,
    modifier: Modifier = Modifier
) {
    val flashMap = remember { mutableStateMapOf<String, Boolean>() }
    var lastErrorBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionAcks) {
        val flashJobs = HashMap<String, Job>()
        var errorBannerJob: Job? = null

        actionAcks.collect { ack ->
            flashJobs[ack.buttonId]?.cancel()
            flashJobs[ack.buttonId] = launch {
                flashMap[ack.buttonId] = ack.success
                delay(400L)
                flashMap.remove(ack.buttonId)
            }

            if (!ack.success) {
                errorBannerJob?.cancel()
                errorBannerJob = launch {
                    lastErrorBanner = ack.message?.takeIf { it.isNotBlank() } ?: "Error ejecutando acción"
                    delay(3_200L)
                    lastErrorBanner = null
                }
            }
        }
    }

    val pages = deckConfig.pages
    if (pages.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Sin botones sincronizados",
                    color = OledColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Light
                )
                Text(
                    text = "Conecta tu Mac para sincronizar tu cuadrícula.",
                    color = OledColors.TextTertiary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })

    LaunchedEffect(pages.size) {
        if (pagerState.currentPage >= pages.size) {
            pagerState.scrollToPage((pages.size - 1).coerceAtLeast(0))
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val safeIdx = pagerState.currentPage.coerceIn(0, pages.lastIndex)
                val activePageName = pages.getOrNull(safeIdx)?.name ?: "Deck"
                Text(
                    text = activePageName,
                    color = OledColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.4.sp
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(pages.size) { index ->
                        val isCurrent = index == safeIdx
                        Box(
                            modifier = Modifier
                                .size(width = if (isCurrent) 14.dp else 4.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCurrent) OledColors.TextPrimary
                                    else OledColors.TextTertiary.copy(alpha = 0.45f)
                                )
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                pageSpacing = 14.dp
            ) { pageIndex ->
                val page = pages.getOrNull(pageIndex) ?: return@HorizontalPager
                DeckPageGrid(
                    page = page,
                    isPortrait = isPortrait,
                    flashMap = flashMap,
                    onTriggerButton = onTriggerButton
                )
            }
        }

        AnimatedVisibility(
            visible = lastErrorBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xEE160808))
                    .border(0.5.dp, OledColors.IosRed.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = OledColors.IosRed,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = lastErrorBanner.orEmpty(),
                    color = OledColors.TextPrimary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

/**
 * Adaptive 15-slot grid (5×3 landscape / 3×5 portrait) where empty slots stay pure OLED black.
 */
@Composable
private fun DeckPageGrid(
    page: DeckPage,
    isPortrait: Boolean,
    flashMap: Map<String, Boolean>,
    onTriggerButton: (DeckButton) -> Unit
) {
    val buttonsBySlot = remember(page.buttons) {
        page.buttons.associateBy { it.slotIndex }
    }

    val rowCount = if (isPortrait) 5 else 3
    val colCount = if (isPortrait) 3 else 5

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (row in 0 until rowCount) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (col in 0 until colCount) {
                    val slotIndex = row * colCount + col
                    val button = buttonsBySlot[slotIndex]
                    if (button != null) {
                        StreamDeckTile(
                            button = button,
                            ackFlashState = flashMap[button.id],
                            onClick = { onTriggerButton(button) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    } else {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamDeckTile(
    button: DeckButton,
    ackFlashState: Boolean?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val accent = remember(button.accentColor) { parseHexColor(button.accentColor) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val decodedIcon by rememberDecodedBase64Bitmap(button.iconBase64)

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.94f
            ackFlashState == true -> 1.02f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 100),
        label = "tileScale"
    )

    val containerBg by animateColorAsState(
        targetValue = when {
            ackFlashState == true -> accent.copy(alpha = 0.24f)
            ackFlashState == false -> OledColors.IosRed.copy(alpha = 0.24f)
            isPressed -> accent.copy(alpha = 0.14f)
            else -> Color(0xFF070709)
        },
        animationSpec = tween(durationMillis = 130),
        label = "tileBg"
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            ackFlashState == true -> accent.copy(alpha = 0.9f)
            ackFlashState == false -> OledColors.IosRed
            isPressed -> accent.copy(alpha = 0.65f)
            else -> Color.White.copy(alpha = 0.07f)
        },
        animationSpec = tween(durationMillis = 130),
        label = "tileBorder"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(containerBg)
            .border(if (ackFlashState != null || isPressed) 1.dp else 0.5.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        // Subtle 4dp accent indicator dot in top-right corner
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(4.5.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.75f))
        )

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (button.iconType) {
                DeckIconType.APP_ICON -> {
                    if (decodedIcon != null) {
                        Image(
                            bitmap = decodedIcon!!,
                            contentDescription = button.label,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Icon(
                            imageVector = sfSymbolToVectorFallback(button.iconName),
                            contentDescription = button.label,
                            tint = OledColors.TextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                DeckIconType.SF_SYMBOL -> {
                    val iconTint = if (ackFlashState == true) accent else OledColors.TextPrimary.copy(alpha = 0.9f)
                    if (decodedIcon != null) {
                        Image(
                            bitmap = decodedIcon!!,
                            contentDescription = button.label,
                            colorFilter = ColorFilter.tint(iconTint),
                            modifier = Modifier.size(28.dp)
                        )
                    } else {
                        Icon(
                            imageVector = sfSymbolToVectorFallback(button.iconName),
                            contentDescription = button.label,
                            tint = iconTint,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                text = button.label,
                color = OledColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                lineHeight = 13.sp
            )
        }
    }
}
