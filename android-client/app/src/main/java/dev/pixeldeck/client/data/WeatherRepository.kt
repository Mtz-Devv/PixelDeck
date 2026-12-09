package dev.pixeldeck.client.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class HourlyWeatherPoint(
    val hourLabel: String,
    val tempC: Double,
    val weatherCode: Int
)

data class WeatherUiState(
    val temperatureC: Double? = null,
    val highC: Double? = null,
    val lowC: Double? = null,
    val weatherCode: Int = 0,
    val conditionText: String = "Cargando clima...",
    val locationLabel: String = "Local",
    val isDay: Boolean = true,
    val isLoaded: Boolean = false,
    val hourly: List<HourlyWeatherPoint> = emptyList()
)

@Serializable
private data class OpenMeteoResponse(
    val current: OpenMeteoCurrent? = null,
    val daily: OpenMeteoDaily? = null,
    val hourly: OpenMeteoHourly? = null
)

@Serializable
private data class OpenMeteoCurrent(
    @SerialName("temperature_2m") val temperature2m: Double = 0.0,
    @SerialName("weather_code") val weatherCode: Int = 0,
    @SerialName("is_day") val isDay: Int = 1
)

@Serializable
private data class OpenMeteoDaily(
    @SerialName("temperature_2m_max") val maxTemps: List<Double> = emptyList(),
    @SerialName("temperature_2m_min") val minTemps: List<Double> = emptyList()
)

@Serializable
private data class OpenMeteoHourly(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperatures: List<Double> = emptyList(),
    @SerialName("weather_code") val weatherCodes: List<Int> = emptyList()
)

@Serializable
private data class GeoIpResponse(
    val latitude: String? = null,
    val longitude: String? = null,
    val city: String? = null
)

class WeatherRepository(private val context: Context) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchCurrentWeather(): WeatherUiState = withContext(Dispatchers.IO) {
        try {
            val (lat, lon, city) = resolveCoordinates()
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code,is_day" +
                "&daily=temperature_2m_max,temperature_2m_min" +
                "&hourly=temperature_2m,weather_code" +
                "&forecast_hours=5" +
                "&timezone=auto&forecast_days=1"

            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext WeatherUiState(conditionText = "Clima no disponible")
                }
                val body = response.body?.string().orEmpty()
                val parsed = json.decodeFromString<OpenMeteoResponse>(body)
                val current = parsed.current
                val daily = parsed.daily

                if (current == null) {
                    return@withContext WeatherUiState(conditionText = "Sin datos")
                }

                val hourlyPoints = parseHourlyForecast(parsed.hourly)

                WeatherUiState(
                    temperatureC = current.temperature2m,
                    highC = daily?.maxTemps?.firstOrNull(),
                    lowC = daily?.minTemps?.firstOrNull(),
                    weatherCode = current.weatherCode,
                    conditionText = wmoCodeToSpanish(current.weatherCode),
                    locationLabel = city,
                    isDay = current.isDay == 1,
                    isLoaded = true,
                    hourly = hourlyPoints
                )
            }
        } catch (_: Exception) {
            WeatherUiState(conditionText = "Sin conexión al clima")
        }
    }

    private fun parseHourlyForecast(hourly: OpenMeteoHourly?): List<HourlyWeatherPoint> {
        if (hourly == null) return emptyList()
        val count = minOf(hourly.time.size, hourly.temperatures.size, hourly.weatherCodes.size)
        if (count <= 1) return emptyList()

        // Skip index 0 (current hour) and take next 4 upcoming hours
        val result = mutableListOf<HourlyWeatherPoint>()
        for (i in 1 until minOf(count, 5)) {
            val rawTime = hourly.time[i] // e.g. "2026-12-09T16:00"
            val hourPart = rawTime.substringAfter('T', "").take(2)
            if (hourPart.isNotEmpty()) {
                result.add(
                    HourlyWeatherPoint(
                        hourLabel = "${hourPart}h",
                        tempC = hourly.temperatures[i],
                        weatherCode = hourly.weatherCodes[i]
                    )
                )
            }
        }
        return result
    }

    private fun resolveCoordinates(): Triple<Double, Double, String> {
        val deviceLoc = getLastKnownDeviceLocation()
        if (deviceLoc != null) {
            return Triple(deviceLoc.latitude, deviceLoc.longitude, "Ubicación actual")
        }

        try {
            val req = Request.Builder().url("https://get.geojs.io/v1/ip/geo.json").get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val parsed = json.decodeFromString<GeoIpResponse>(resp.body?.string().orEmpty())
                    val lat = parsed.latitude?.toDoubleOrNull()
                    val lon = parsed.longitude?.toDoubleOrNull()
                    if (lat != null && lon != null) {
                        return Triple(lat, lon, parsed.city?.takeIf { it.isNotBlank() } ?: "Local")
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to default coordinates
        }

        return Triple(19.4326, -99.1332, "Local")
    }

    @Suppress("MissingPermission")
    private fun getLastKnownDeviceLocation(): Location? {
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCoarse) return null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        return providers.firstNotNullOfOrNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }
    }

    companion object {
        fun wmoCodeToSpanish(code: Int): String = when (code) {
            0 -> "Despejado"
            1 -> "Mayormente despejado"
            2 -> "Parcialmente nublado"
            3 -> "Nublado"
            45, 48 -> "Niebla"
            51, 53, 55 -> "Llovizna"
            56, 57 -> "Llovizna helada"
            61, 63, 65 -> "Lluvia"
            66, 67 -> "Lluvia helada"
            71, 73, 75, 77 -> "Nieve"
            80, 81, 82 -> "Chubascos"
            85, 86 -> "Chubascos de nieve"
            95 -> "Tormenta"
            96, 99 -> "Tormenta con granizo"
            else -> "Variable"
        }
    }
}
