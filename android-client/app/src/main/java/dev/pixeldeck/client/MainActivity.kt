package dev.pixeldeck.client

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.pixeldeck.client.network.ConnectionUiState
import dev.pixeldeck.client.ui.components.BottomNavBar
import dev.pixeldeck.client.ui.components.DeckTab
import dev.pixeldeck.client.ui.components.PairingOverlay
import dev.pixeldeck.client.ui.components.SidebarRail
import dev.pixeldeck.client.ui.screens.MediaNotifScreen
import dev.pixeldeck.client.ui.screens.NightModeScreen
import dev.pixeldeck.client.ui.screens.StandByScreen
import dev.pixeldeck.client.ui.screens.StreamDeckScreen
import dev.pixeldeck.client.ui.theme.OledColors
import dev.pixeldeck.client.ui.theme.PixelDeckTheme
import dev.pixeldeck.client.ui.theme.rememberOledPixelShift

class MainActivity : ComponentActivity() {
    private val viewModel: PixelDeckViewModel by viewModels()

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.refreshWeatherNow()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveFullscreen()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        setContent {
            PixelDeckTheme {
                PixelDeckRootScreen(
                    viewModel = viewModel,
                    onNightModeBrightness = { isNight -> setScreenBrightness(isNight) }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveFullscreen()
        }
    }

    private fun applyImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun setScreenBrightness(nightMode: Boolean) {
        val params = window.attributes
        params.screenBrightness = if (nightMode) 0.03f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = params
    }
}

@Composable
private fun PixelDeckRootScreen(
    viewModel: PixelDeckViewModel,
    onNightModeBrightness: (Boolean) -> Unit
) {
    val discoveredMacs by viewModel.discoveryManager.discoveredMacs.collectAsState()
    val connectionState by viewModel.deckClient.connectionState.collectAsState()
    val deckConfig by viewModel.deckClient.deckConfig.collectAsState()
    val systemMetrics by viewModel.deckClient.systemMetrics.collectAsState()
    val mediaState by viewModel.deckClient.mediaState.collectAsState()
    val notifications by viewModel.deckClient.notifications.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val showConnectionOverlay by viewModel.showConnectionOverlay.collectAsState()
    val weatherState by viewModel.weatherState.collectAsState()
    val tickerItems by viewModel.tickerItems.collectAsState()
    val cpuHistory by viewModel.cpuHistory.collectAsState()
    val ramHistory by viewModel.ramHistory.collectAsState()
    val netHistory by viewModel.netHistory.collectAsState()

    var dismissedPairingPrompt by remember { mutableStateOf(false) }

    LaunchedEffect(connectionState) {
        if (connectionState is ConnectionUiState.PairingRequired) {
            dismissedPairingPrompt = false
        }
    }

    LaunchedEffect(selectedTab) {
        onNightModeBrightness(selectedTab == DeckTab.NIGHT_MODE)
    }

    val mustShowPairing = connectionState is ConnectionUiState.PairingRequired && !dismissedPairingPrompt
    val maxShift = if (selectedTab == DeckTab.NIGHT_MODE) 8.dp else 4.dp
    val connectedServerName = (connectionState as? ConnectionUiState.Connected)?.serverName ?: "MACBOOK"

    val (shiftX, shiftY) = rememberOledPixelShift(
        maxShiftDp = maxShift,
        intervalMs = 45_000L
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OledColors.PureBlack)
    ) {
        val isPortrait = maxHeight > maxWidth

        val activeContent: @Composable (Modifier) -> Unit = { contentModifier ->
            Box(modifier = contentModifier) {
                when (selectedTab) {
                    DeckTab.STANDBY -> StandByScreen(
                        serverName = connectedServerName,
                        metrics = systemMetrics,
                        mediaState = mediaState,
                        notificationsCount = notifications.size,
                        weatherState = weatherState,
                        tickerItems = tickerItems,
                        cpuHistory = cpuHistory,
                        ramHistory = ramHistory,
                        netHistory = netHistory,
                        isPortrait = isPortrait,
                        onMediaCommand = { viewModel.deckClient.sendMediaCommand(it) },
                        onClearAllNotifications = { viewModel.deckClient.dismissAllNotifications() }
                    )

                    DeckTab.STREAM_DECK -> StreamDeckScreen(
                        deckConfig = deckConfig,
                        actionAcks = viewModel.deckClient.actionAcks,
                        isPortrait = isPortrait,
                        onTriggerButton = { viewModel.deckClient.executeDeckButton(it.id) }
                    )

                    DeckTab.MEDIA_NOTIF -> MediaNotifScreen(
                        metrics = systemMetrics,
                        mediaState = mediaState,
                        notifications = notifications,
                        isPortrait = isPortrait,
                        onMediaCommand = { viewModel.deckClient.sendMediaCommand(it) },
                        onDismissNotification = { viewModel.deckClient.dismissNotification(it) },
                        onClearAllNotifications = { viewModel.deckClient.dismissAllNotifications() }
                    )

                    DeckTab.NIGHT_MODE -> NightModeScreen(
                        isPortrait = isPortrait,
                        onExitNightMode = { viewModel.selectTab(DeckTab.STANDBY, fromUser = true) }
                    )
                }
            }
        }

        if (isPortrait) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .offset(x = shiftX, y = shiftY)
            ) {
                activeContent(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                BottomNavBar(
                    selectedTab = selectedTab,
                    connectionState = connectionState,
                    unreadNotificationsCount = notifications.size,
                    onSelectTab = { viewModel.selectTab(it, fromUser = true) },
                    onConnectionIndicatorClick = { viewModel.setConnectionOverlayVisible(true) }
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .offset(x = shiftX, y = shiftY)
            ) {
                SidebarRail(
                    selectedTab = selectedTab,
                    connectionState = connectionState,
                    unreadNotificationsCount = notifications.size,
                    onSelectTab = { viewModel.selectTab(it, fromUser = true) },
                    onConnectionIndicatorClick = { viewModel.setConnectionOverlayVisible(true) }
                )
                activeContent(Modifier.weight(1f))
            }
        }

        if (showConnectionOverlay || mustShowPairing) {
            PairingOverlay(
                connectionState = connectionState,
                discoveredMacs = discoveredMacs,
                lastHost = viewModel.tokenStore.lastHost,
                lastPort = viewModel.tokenStore.lastPort,
                isPortrait = isPortrait,
                onSelectMac = { host, port ->
                    viewModel.deckClient.connect(host, port)
                },
                onSubmitPin = { pin ->
                    viewModel.deckClient.submitPairingPin(pin)
                },
                onForgetToken = {
                    viewModel.deckClient.forgetTokenAndReconnect()
                },
                onDismiss = {
                    viewModel.setConnectionOverlayVisible(false)
                    dismissedPairingPrompt = true
                }
            )
        }
    }
}
