package dev.pixeldeck.client.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import dev.pixeldeck.client.network.ConnectionUiState
import dev.pixeldeck.client.ui.theme.OledColors

enum class DeckTab {
    STANDBY,
    STREAM_DECK,
    NIGHT_MODE
}

/**
 * Minimalist left navigation rail for landscape orientation.
 */
@Composable
fun SidebarRail(
    selectedTab: DeckTab,
    connectionState: ConnectionUiState,
    onSelectTab: (DeckTab) -> Unit,
    onConnectionIndicatorClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isNightMode = selectedTab == DeckTab.NIGHT_MODE

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(60.dp)
            .background(OledColors.PureBlack)
            .padding(vertical = 18.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        ConnectionStatusPill(
            connectionState = connectionState,
            isNightMode = isNightMode,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConnectionIndicatorClick()
            }
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MinimalNavButton(
                icon = Icons.Rounded.Dashboard,
                contentDescription = "StandBy",
                selected = selectedTab == DeckTab.STANDBY,
                dimmedForNight = isNightMode,
                accentColor = OledColors.IosBlue,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectTab(DeckTab.STANDBY)
                }
            )
            MinimalNavButton(
                icon = Icons.Rounded.GridView,
                contentDescription = "Stream Deck",
                selected = selectedTab == DeckTab.STREAM_DECK,
                dimmedForNight = isNightMode,
                accentColor = OledColors.IosCyan,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectTab(DeckTab.STREAM_DECK)
                }
            )
            MinimalNavButton(
                icon = Icons.Rounded.Bedtime,
                contentDescription = "Modo Noche",
                selected = selectedTab == DeckTab.NIGHT_MODE,
                dimmedForNight = isNightMode,
                accentColor = OledColors.NightRed,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectTab(DeckTab.NIGHT_MODE)
                }
            )
        }

        Spacer(modifier = Modifier.size(20.dp))
    }
}

/**
 * Minimalist bottom navigation bar for portrait orientation.
 */
@Composable
fun BottomNavBar(
    selectedTab: DeckTab,
    connectionState: ConnectionUiState,
    onSelectTab: (DeckTab) -> Unit,
    onConnectionIndicatorClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isNightMode = selectedTab == DeckTab.NIGHT_MODE

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OledColors.PureBlack)
    ) {
        HorizontalDivider(
            thickness = 0.75.dp,
            color = if (isNightMode) OledColors.NightRed.copy(alpha = 0.14f) else OledColors.SubtleBorder
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ConnectionStatusPill(
                connectionState = connectionState,
                isNightMode = isNightMode,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onConnectionIndicatorClick()
                }
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MinimalNavButton(
                    icon = Icons.Rounded.Dashboard,
                    contentDescription = "StandBy",
                    selected = selectedTab == DeckTab.STANDBY,
                    dimmedForNight = isNightMode,
                    accentColor = OledColors.IosBlue,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(DeckTab.STANDBY)
                    }
                )
                MinimalNavButton(
                    icon = Icons.Rounded.GridView,
                    contentDescription = "Stream Deck",
                    selected = selectedTab == DeckTab.STREAM_DECK,
                    dimmedForNight = isNightMode,
                    accentColor = OledColors.IosCyan,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(DeckTab.STREAM_DECK)
                    }
                )
                MinimalNavButton(
                    icon = Icons.Rounded.Bedtime,
                    contentDescription = "Modo Noche",
                    selected = selectedTab == DeckTab.NIGHT_MODE,
                    dimmedForNight = isNightMode,
                    accentColor = OledColors.NightRed,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(DeckTab.NIGHT_MODE)
                    }
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusPill(
    connectionState: ConnectionUiState,
    isNightMode: Boolean,
    onClick: () -> Unit
) {
    val isConnected = connectionState is ConnectionUiState.Connected

    val wifiColor by animateColorAsState(
        targetValue = when (connectionState) {
            is ConnectionUiState.Connected -> OledColors.IosGreen
            is ConnectionUiState.Connecting, is ConnectionUiState.PairingRequired, is ConnectionUiState.Searching -> OledColors.IosOrange
            is ConnectionUiState.Disconnected -> OledColors.IosRed
        },
        label = "wifiColor"
    )

    val pulseAlpha = if (!isConnected && !isNightMode) {
        val pulseTransition = rememberInfiniteTransition(label = "wifiPulse")
        val animated by pulseTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        )
        animated
    } else {
        1.0f
    }

    val wifiIcon = when (connectionState) {
        is ConnectionUiState.Connected -> Icons.Rounded.Wifi
        is ConnectionUiState.Disconnected -> Icons.Rounded.WifiOff
        else -> Icons.Rounded.WifiFind
    }

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (isNightMode) Color.Transparent else OledColors.GlassSurface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = wifiIcon,
            contentDescription = "Estado Wi-Fi",
            tint = when {
                isNightMode -> wifiColor.copy(alpha = 0.25f)
                isConnected -> OledColors.IosGreen
                else -> wifiColor.copy(alpha = pulseAlpha)
            },
            modifier = Modifier.size(20.dp)
        )
        if (!isNightMode && isConnected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(OledColors.IosGreen)
            )
        }
    }
}

@Composable
private fun MinimalNavButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    dimmedForNight: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val bgColor = when {
        dimmedForNight && selected -> OledColors.NightRed.copy(alpha = 0.14f)
        dimmedForNight -> Color.Transparent
        selected -> accentColor.copy(alpha = 0.16f)
        else -> Color.Transparent
    }

    val iconTint = when {
        dimmedForNight && selected -> OledColors.NightRed.copy(alpha = 0.72f)
        dimmedForNight -> OledColors.NightRed.copy(alpha = 0.22f)
        selected -> accentColor
        else -> OledColors.TextTertiary
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
    }
}
