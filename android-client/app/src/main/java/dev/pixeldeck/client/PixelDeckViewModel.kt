package dev.pixeldeck.client

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.pixeldeck.client.data.MarketTickerItem
import dev.pixeldeck.client.data.MarketTickerRepository
import dev.pixeldeck.client.data.TokenStore
import dev.pixeldeck.client.data.WeatherRepository
import dev.pixeldeck.client.data.WeatherUiState
import dev.pixeldeck.client.network.ConnectionUiState
import dev.pixeldeck.client.network.NsdDiscoveryManager
import dev.pixeldeck.client.network.PixelDeckClient
import dev.pixeldeck.client.ui.components.DeckTab
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lifecycle-aware ViewModel retaining the WebSocket connection, mDNS discovery lifecycle,
 * Open-Meteo weather polling, and ambient light automatic Night Mode across Activity changes.
 */
class PixelDeckViewModel(application: Application) : AndroidViewModel(application), SensorEventListener {
    val tokenStore = TokenStore(application.applicationContext)
    val discoveryManager = NsdDiscoveryManager(application.applicationContext)
    val deckClient = PixelDeckClient(tokenStore)
    private val weatherRepository = WeatherRepository(application.applicationContext)
    private val marketTickerRepository = MarketTickerRepository()

    private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    private val _selectedTab = MutableStateFlow(DeckTab.STANDBY)
    val selectedTab: StateFlow<DeckTab> = _selectedTab.asStateFlow()

    private val _showConnectionOverlay = MutableStateFlow(false)
    val showConnectionOverlay: StateFlow<Boolean> = _showConnectionOverlay.asStateFlow()

    private val _weatherState = MutableStateFlow(WeatherUiState())
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _tickerItems = MutableStateFlow<List<MarketTickerItem>>(emptyList())
    val tickerItems: StateFlow<List<MarketTickerItem>> = _tickerItems.asStateFlow()

    private val _cpuHistory = MutableStateFlow(List(20) { 0f })
    val cpuHistory: StateFlow<List<Float>> = _cpuHistory.asStateFlow()

    private val _ramHistory = MutableStateFlow(List(20) { 0f })
    val ramHistory: StateFlow<List<Float>> = _ramHistory.asStateFlow()

    private val _netHistory = MutableStateFlow(List(20) { 0f })
    val netHistory: StateFlow<List<Float>> = _netHistory.asStateFlow()

    // Tracks whether Night Mode was entered automatically via dark ambient light (so room brightening exits cleanly)
    private var autoEnteredNightMode = false
    private var manualNightOverrideUntilBright = false
    private var pendingAutoNightJob: Job? = null

    init {
        discoveryManager.startDiscovery()
        registerAmbientLightSensor()

        // Automatically pause Bonjour MulticastLock once connected to save Wi-Fi battery/heat;
        // resume discovery if disconnected or when user opens connection overlay.
        viewModelScope.launch {
            deckClient.connectionState.collect { state ->
                when (state) {
                    is ConnectionUiState.Connected -> {
                        _showConnectionOverlay.value = false
                        if (!_showConnectionOverlay.value) {
                            discoveryManager.stopDiscovery()
                        }
                    }
                    is ConnectionUiState.Searching,
                    is ConnectionUiState.Disconnected -> {
                        discoveryManager.startDiscovery()
                    }
                    else -> Unit
                }
            }
        }

        // Auto-connect to the first discovered Mac on LAN
        viewModelScope.launch {
            discoveryManager.discoveredMacs.collect { macs ->
                val first = macs.firstOrNull()
                if (first != null && deckClient.connectionState.value !is ConnectionUiState.Connected) {
                    deckClient.connect(first.hostAddress, first.port)
                }
            }
        }

        // Fallback to last known Mac IP if mDNS hasn't resolved after 2.5s
        viewModelScope.launch {
            delay(2_500L)
            if (deckClient.connectionState.value is ConnectionUiState.Searching) {
                val savedHost = tokenStore.lastHost
                if (!savedHost.isNullOrBlank()) {
                    deckClient.connect(savedHost, tokenStore.lastPort)
                }
            }
        }

        // Periodic weather refresh every 15 minutes
        viewModelScope.launch {
            while (isActive) {
                _weatherState.value = weatherRepository.fetchCurrentWeather()
                delay(15 * 60 * 1_000L)
            }
        }

        // Periodic live crypto market ticker every 60 seconds
        viewModelScope.launch {
            while (isActive) {
                marketTickerRepository.fetchQuotes()?.let { quotes ->
                    _tickerItems.value = quotes
                }
                delay(60_000L)
            }
        }

        // Collect rolling sparkline histories for CPU, RAM %, and Network throughput
        viewModelScope.launch {
            deckClient.systemMetrics.collect { m ->
                val cpuVal = m.cpuPercent.toFloat().coerceIn(0f, 100f)
                val ramPct = if (m.ramTotalGb > 0) ((m.ramUsedGb / m.ramTotalGb) * 100.0).toFloat().coerceIn(0f, 100f) else 0f
                val netKB = (m.netRxKBps + m.netTxKBps).toFloat().coerceAtLeast(0f)

                _cpuHistory.value = (_cpuHistory.value.drop(1) + cpuVal)
                _ramHistory.value = (_ramHistory.value.drop(1) + ramPct)
                _netHistory.value = (_netHistory.value.drop(1) + netKB)
            }
        }
    }

    fun selectTab(tab: DeckTab, fromUser: Boolean = true) {
        if (fromUser) {
            autoEnteredNightMode = false
            // If user manually exited Night Mode while the room is dark, don't force them back until room gets bright again
            if (_selectedTab.value == DeckTab.NIGHT_MODE && tab != DeckTab.NIGHT_MODE) {
                manualNightOverrideUntilBright = true
            } else if (tab == DeckTab.NIGHT_MODE) {
                manualNightOverrideUntilBright = false
            }
        }
        _selectedTab.value = tab
    }

    fun setConnectionOverlayVisible(visible: Boolean) {
        _showConnectionOverlay.value = visible
        if (visible) {
            discoveryManager.startDiscovery()
        } else if (deckClient.connectionState.value is ConnectionUiState.Connected) {
            discoveryManager.stopDiscovery()
        }
    }

    fun refreshWeatherNow() {
        viewModelScope.launch {
            _weatherState.value = weatherRepository.fetchCurrentWeather()
        }
    }

    // MARK: - Ambient Light Auto Night Mode (< 3 lux dark room -> Night Mode, > 12 lux -> StandBy)

    private fun registerAmbientLightSensor() {
        val sensor = lightSensor ?: return
        runCatching {
            sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val lux = event?.values?.firstOrNull() ?: return
        when {
            lux < 3.0f -> {
                if (!manualNightOverrideUntilBright &&
                    _selectedTab.value != DeckTab.NIGHT_MODE &&
                    pendingAutoNightJob == null
                ) {
                    pendingAutoNightJob = viewModelScope.launch {
                        delay(4_000L) // Debounce brief shadows passing over the phone
                        if (_selectedTab.value != DeckTab.NIGHT_MODE && !manualNightOverrideUntilBright) {
                            autoEnteredNightMode = true
                            _selectedTab.value = DeckTab.NIGHT_MODE
                        }
                        pendingAutoNightJob = null
                    }
                }
            }
            lux > 12.0f -> {
                pendingAutoNightJob?.cancel()
                pendingAutoNightJob = null
                manualNightOverrideUntilBright = false
                if (autoEnteredNightMode && _selectedTab.value == DeckTab.NIGHT_MODE) {
                    autoEnteredNightMode = false
                    _selectedTab.value = DeckTab.STANDBY
                }
            }
            else -> {
                pendingAutoNightJob?.cancel()
                pendingAutoNightJob = null
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onCleared() {
        super.onCleared()
        runCatching { sensorManager?.unregisterListener(this) }
        discoveryManager.shutdown()
        deckClient.shutdown()
    }
}
