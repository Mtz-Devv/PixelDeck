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
import androidx.compose.ui.draw.shadow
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
    onTriggerButton: (DeckButton) -> Unit,
    modifier: Modifier = Modifier
) {
    // Non-blocking concurrent flash map so rapid multi-taps flash immediately without sequential queueing
    val flashMap = remember { mutableStateMapOf<String, Boolean>() }
    var lastErrorBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionAcks) {
        val flashJobs = HashMap<String, Job>()
        var errorBannerJob: Job? = null

        actionAcks.collect { ack ->
            flashJobs[ack.buttonId]?.cancel()
            flashJobs[ack.buttonId] = launch {
                flashMap[ack.buttonId] = ack.success
                delay(460L)
                flashMap.remove(ack.buttonId)
            }

            if (!ack.success) {
                errorBannerJob?.cancel()
                errorBannerJob = launch {
                    lastErrorBanner = ack.message?.takeIf { it.isNotBlank() } ?: "Error ejecutando acción en Mac"
                    delay(3_200L)
                    lastErrorBanner = null
                }
            }
        }
    }

    val pages = deckConfig.pages
    if (pages.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Esperando configuración del Deck",
                    color = OledColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Conecta tu Mac y abre el Editor de Deck para sincronizar tus botones 5×3.",
                    color = OledColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })

    // Safely clamp currentPage if pages are deleted remotely in the macOS Deck Editor
    LaunchedEffect(pages.size) {
        if (pagerState.currentPage >= pages.size) {
            pagerState.scrollToPage((pages.size - 1).coerceAtLeast(0))
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 10.dp, bottom = 10.dp, end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val safeIdx = pagerState.currentPage.coerceIn(0, pages.lastIndex)
                val activePageName = pages.getOrNull(safeIdx)?.name ?: "Deck"
                Text(
                    text = activePageName,
                    color = OledColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(pages.size) { index ->
                        val isCurrent = index == safeIdx
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .size(width = if (isCurrent) 20.dp else 6.dp, height = 6.dp)
                                .clip(CircleShape)
                                .background(if (isCurrent) OledColors.IosBlue else OledColors.TextTertiary.copy(alpha = 0.45f))
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                pageSpacing = 16.dp
            ) { pageIndex ->
                val page = pages.getOrNull(pageIndex) ?: return@HorizontalPager
                DeckPageGrid(
                    page = page,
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xEE220B0B))
                    .border(1.dp, OledColors.IosRed.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = OledColors.IosRed,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = lastErrorBanner.orEmpty(),
                    color = OledColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun DeckPageGrid(
    page: DeckPage,
    flashMap: Map<String, Boolean>,
    onTriggerButton: (DeckButton) -> Unit
) {
    val buttonsBySlot = remember(page.buttons) {
        page.buttons.associateBy { it.slotIndex }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        for (row in 0 until 3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (col in 0 until 5) {
                    val slotIndex = row * 5 + col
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
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF070709))
                                .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(20.dp))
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
            isPressed -> 0.93f
            ackFlashState == true -> 1.03f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 120),
        label = "tileScale"
    )

    val containerBg by animateColorAsState(
        targetValue = when {
            ackFlashState == true -> accent.copy(alpha = 0.42f)
            ackFlashState == false -> OledColors.IosRed.copy(alpha = 0.38f)
            isPressed -> accent.copy(alpha = 0.22f)
            else -> OledColors.GlassSurface
        },
        animationSpec = tween(durationMillis = 160),
        label = "tileBg"
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            ackFlashState == true -> Color.White
            ackFlashState == false -> OledColors.IosRed
            isPressed -> Color.White.copy(alpha = 0.9f)
            else -> accent.copy(alpha = 0.85f)
        },
        animationSpec = tween(durationMillis = 160),
        label = "tileBorder"
    )

    val borderWidth = if (ackFlashState != null || isPressed) 2.5.dp else 1.5.dp

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (ackFlashState == true) 16.dp else 6.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = accent,
                spotColor = accent
            )
            .clip(RoundedCornerShape(20.dp))
            .background(containerBg)
            .border(borderWidth, borderColor, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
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
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Icon(
                            imageVector = sfSymbolToVectorFallback(button.iconName),
                            contentDescription = button.label,
                            tint = accent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                DeckIconType.SF_SYMBOL -> {
                    if (decodedIcon != null) {
                        Image(
                            bitmap = decodedIcon!!,
                            contentDescription = button.label,
                            colorFilter = ColorFilter.tint(if (ackFlashState == true) Color.White else accent),
                            modifier = Modifier.size(34.dp)
                        )
                    } else {
                        Icon(
                            imageVector = sfSymbolToVectorFallback(button.iconName),
                            contentDescription = button.label,
                            tint = if (ackFlashState == true) Color.White else accent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = button.label,
                color = OledColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp
            )
        }
    }
}
