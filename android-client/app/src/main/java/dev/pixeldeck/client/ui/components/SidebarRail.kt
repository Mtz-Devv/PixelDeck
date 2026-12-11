package dev.pixeldeck.client.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
    MEDIA_NOTIF,
    NIGHT_MODE
}

@Composable
fun SidebarRail(
    selectedTab: DeckTab,
    connectionState: ConnectionUiState,
    unreadNotificationsCount: Int,
    onSelectTab: (DeckTab) -> Unit,
    onConnectionIndicatorClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isNightMode = selectedTab == DeckTab.NIGHT_MODE

    Row(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(64.dp)
                .background(OledColors.PureBlack)
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            MinimalConnectionDot(
                connectionState = connectionState,
                isNightMode = isNightMode,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onConnectionIndicatorClick()
                }
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MinimalNavItem(
                    icon = Icons.Rounded.Home,
                    contentDescription = "Dashboard",
                    selected = selectedTab == DeckTab.STANDBY,
                    dimmedForNight = isNightMode,
                    showBadge = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(DeckTab.STANDBY)
                    }
                )
                MinimalNavItem(
                    icon = Icons.Rounded.GridView,
                    contentDescription = "Stream Deck",
                    selected = selectedTab == DeckTab.STREAM_DECK,
                    dimmedForNight = isNightMode,
                    showBadge = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(DeckTab.STREAM_DECK)
                    }
                )
                MinimalNavItem(
                    icon = Icons.Rounded.Notifications,
                    contentDescription = "Media y Notificaciones",
                    selected = selectedTab == DeckTab.MEDIA_NOTIF,
                    dimmedForNight = isNightMode,
                    showBadge = unreadNotificationsCount > 0,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(DeckTab.MEDIA_NOTIF)
                    }
                )
                MinimalNavItem(
                    icon = Icons.Rounded.Bedtime,
                    contentDescription = "Modo Noche",
                    selected = selectedTab == DeckTab.NIGHT_MODE,
                    dimmedForNight = isNightMode,
                    showBadge = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(DeckTab.NIGHT_MODE)
                    }
                )
            }

            Spacer(modifier = Modifier.size(12.dp))
        }

        if (!isNightMode) {
            VerticalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.06f))
        }
    }
}

@Composable
fun BottomNavBar(
    selectedTab: DeckTab,
    connectionState: ConnectionUiState,
    unreadNotificationsCount: Int,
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
        if (!isNightMode) {
            HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.06f))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MinimalConnectionDot(
                connectionState = connectionState,
                isNightMode = isNightMode,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onConnectionIndicatorClick()
                }
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MinimalNavItem(
                    icon = Icons.Rounded.Home,
                    contentDescription = "Dashboard",
                    selected = selectedTab == DeckTab.STANDBY,
                    dimmedForNight = isNightMode,
                    showBadge = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(DeckTab.STANDBY)
                    }
                )
                MinimalNavItem(
                    icon = Icons.Rounded.GridView,
                    contentDescription = "Stream Deck",
                    selected = selectedTab == DeckTab.STREAM_DECK,
                    dimmedForNight = isNightMode,
                    showBadge = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(DeckTab.STREAM_DECK)
                    }
                )
                MinimalNavItem(
                    icon = Icons.Rounded.Notifications,
                    contentDescription = "Media y Notificaciones",
                    selected = selectedTab == DeckTab.MEDIA_NOTIF,
                    dimmedForNight = isNightMode,
                    showBadge = unreadNotificationsCount > 0,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(DeckTab.MEDIA_NOTIF)
                    }
                )
                MinimalNavItem(
                    icon = Icons.Rounded.Bedtime,
                    contentDescription = "Modo Noche",
                    selected = selectedTab == DeckTab.NIGHT_MODE,
                    dimmedForNight = isNightMode,
                    showBadge = false,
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
private fun MinimalConnectionDot(
    connectionState: ConnectionUiState,
    isNightMode: Boolean,
    onClick: () -> Unit
) {
    val isConnected = connectionState is ConnectionUiState.Connected
    val dotColor by animateColorAsState(
        targetValue = when (connectionState) {
            is ConnectionUiState.Connected -> OledColors.IosGreen
            is ConnectionUiState.Connecting, is ConnectionUiState.PairingRequired, is ConnectionUiState.Searching -> OledColors.IosOrange
            is ConnectionUiState.Disconnected -> OledColors.IosRed
        },
        label = "statusDotColor"
    )

    val pulseAlpha = if (!isConnected && !isNightMode) {
        val transition = rememberInfiniteTransition(label = "dotPulse")
        val animated by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dotAlpha"
        )
        animated
    } else {
        1.0f
    }

    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (isNightMode) Color.Transparent else OledColors.GlassSurface)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(
                    if (isNightMode) dotColor.copy(alpha = 0.22f)
                    else dotColor.copy(alpha = pulseAlpha)
                )
        )
    }
}

@Composable
private fun MinimalNavItem(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    dimmedForNight: Boolean,
    showBadge: Boolean,
    onClick: () -> Unit
) {
    val tint = when {
        dimmedForNight && selected -> OledColors.NightRed.copy(alpha = 0.72f)
        dimmedForNight -> OledColors.NightRed.copy(alpha = 0.2f)
        selected -> OledColors.IosCyan
        else -> OledColors.TextTertiary.copy(alpha = 0.8f)
    }

    val bg = when {
        dimmedForNight && selected -> OledColors.NightRed.copy(alpha = 0.14f)
        !dimmedForNight && selected -> OledColors.IosCyan.copy(alpha = 0.14f)
        else -> Color.Transparent
    }

    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(25.dp)
        )
        if (showBadge && !dimmedForNight) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(OledColors.IosRed)
            )
        }
    }
}
