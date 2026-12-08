package dev.pixeldeck.client

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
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
import dev.pixeldeck.client.data.TokenStore
import dev.pixeldeck.client.data.WeatherRepository
import dev.pixeldeck.client.data.WeatherUiState
import dev.pixeldeck.client.network.ConnectionUiState
import dev.pixeldeck.client.network.NsdDiscoveryManager
import dev.pixeldeck.client.network.PixelDeckClient
import dev.pixeldeck.client.ui.components.DeckTab
import dev.pixeldeck.client.ui.components.PairingOverlay
import dev.pixeldeck.client.ui.components.SidebarRail
import dev.pixeldeck.client.ui.screens.NightModeScreen
import dev.pixeldeck.client.ui.screens.StandByScreen
import dev.pixeldeck.client.ui.screens.StreamDeckScreen
import dev.pixeldeck.client.ui.theme.OledColors
import dev.pixeldeck.client.ui.theme.PixelDeckTheme
import dev.pixeldeck.client.ui.theme.rememberOledPixelShift
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private lateinit var tokenStore: TokenStore
    private lateinit var discoveryManager: NsdDiscoveryManager
    private lateinit var deckClient: PixelDeckClient
    private lateinit var weatherRepository: WeatherRepository

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* WeatherRepository automatically uses location if granted, else IP fallback */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep screen permanently on and enable true fullscreen immersive mode
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveFullscreen()

        tokenStore = TokenStore(applicationContext)
        discoveryManager = NsdDiscoveryManager(applicationContext)
        deckClient = PixelDeckClient(tokenStore)
        weatherRepository = WeatherRepository(applicationContext)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        discoveryManager.startDiscovery()

        setContent {
            PixelDeckTheme {
                PixelDeckRootScreen(
                    tokenStore = tokenStore,
                    discoveryManager = discoveryManager,
                    deckClient = deckClient,
                    weatherRepository = weatherRepository,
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

    override fun onDestroy() {
        super.onDestroy()
        discoveryManager.stopDiscovery()
        deckClient.shutdown()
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
    tokenStore: TokenStore,
    discoveryManager: NsdDiscoveryManager,
    deckClient: PixelDeckClient,
    weatherRepository: WeatherRepository,
    onNightModeBrightness: (Boolean) -> Unit
) {
    val discoveredMacs by discoveryManager.discoveredMacs.collectAsState()
    val connectionState by deckClient.connectionState.collectAsState()
    val deckConfig by deckClient.deckConfig.collectAsState()
    val systemMetrics by deckClient.systemMetrics.collectAsState()
    val mediaState by deckClient.mediaState.collectAsState()
    val notifications by deckClient.notifications.collectAsState()

    var selectedTab by remember { mutableStateOf(DeckTab.STANDBY) }
    var showConnectionOverlay by remember { mutableStateOf(false) }
    var dismissedPairingPrompt by remember { mutableStateOf(false) }
    var weatherState by remember { mutableStateOf(WeatherUiState()) }

    LaunchedEffect(connectionState) {
        if (connectionState is ConnectionUiState.PairingRequired) {
            dismissedPairingPrompt = false
        } else if (connectionState is ConnectionUiState.Connected) {
            showConnectionOverlay = false
        }
    }

    // Adjust screen brightness in Night Mode
    LaunchedEffect(selectedTab) {
        onNightModeBrightness(selectedTab == DeckTab.NIGHT_MODE)
    }

    // Auto-connect to the first discovered Bonjour Mac (or saved host if available)
    LaunchedEffect(discoveredMacs) {
        val firstMac = discoveredMacs.firstOrNull()
        if (firstMac != null && connectionState !is ConnectionUiState.Connected) {
            deckClient.connect(firstMac.hostAddress, firstMac.port)
        }
    }

    // Fallback: try last known Mac IP shortly after launch if mDNS hasn't resolved yet
    LaunchedEffect(Unit) {
        delay(2_500L)
        if (connectionState is ConnectionUiState.Searching) {
            val savedHost = tokenStore.lastHost
            if (!savedHost.isNullOrBlank()) {
                deckClient.connect(savedHost, tokenStore.lastPort)
            }
        }
    }

    // Periodically refresh local Open-Meteo weather every 15 minutes
    LaunchedEffect(Unit) {
        while (true) {
            weatherState = weatherRepository.fetchCurrentWeather()
            delay(15 * 60 * 1_000L)
        }
    }

    // Automatically open pairing overlay if PIN authentication is required
    val mustShowPairing = connectionState is ConnectionUiState.PairingRequired && !dismissedPairingPrompt

    // Subtle OLED pixel-shifting to prevent burn-in on static widgets & clock
    val (shiftX, shiftY) = rememberOledPixelShift(
        maxShiftDp = if (selectedTab == DeckTab.NIGHT_MODE) 8.dp else 4.dp,
        intervalMs = 45_000L
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledColors.PureBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = shiftX, y = shiftY)
        ) {
            SidebarRail(
                selectedTab = selectedTab,
                connectionState = connectionState,
                onSelectTab = { selectedTab = it },
                onConnectionIndicatorClick = { showConnectionOverlay = true }
            )

            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    DeckTab.STANDBY -> StandByScreen(
                        metrics = systemMetrics,
                        mediaState = mediaState,
                        notifications = notifications,
                        weatherState = weatherState,
                        onMediaCommand = { deckClient.sendMediaCommand(it) },
                        onDismissNotification = { deckClient.dismissNotification(it) }
                    )

                    DeckTab.STREAM_DECK -> StreamDeckScreen(
                        deckConfig = deckConfig,
                        actionAcks = deckClient.actionAcks,
                        onTriggerButton = { deckClient.executeDeckButton(it.id) }
                    )

                    DeckTab.NIGHT_MODE -> NightModeScreen(
                        onExitNightMode = { selectedTab = DeckTab.STANDBY }
                    )
                }
            }
        }

        if (showConnectionOverlay || mustShowPairing) {
            PairingOverlay(
                connectionState = connectionState,
                discoveredMacs = discoveredMacs,
                lastHost = tokenStore.lastHost,
                lastPort = tokenStore.lastPort,
                onSelectMac = { host, port ->
                    deckClient.connect(host, port)
                },
                onSubmitPin = { pin ->
                    deckClient.submitPairingPin(pin)
                },
                onForgetToken = {
                    deckClient.forgetTokenAndReconnect()
                },
                onDismiss = {
                    showConnectionOverlay = false
                    dismissedPairingPrompt = true
                }
            )
        }
    }
}
