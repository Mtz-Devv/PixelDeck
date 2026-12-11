package dev.pixeldeck.client.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class MarketTickerItem(
    val symbol: String,
    val priceUsd: Double,
    val change24hPercent: Double
)

@Serializable
private data class CoinGeckoQuote(
    val usd: Double = 0.0,
    @SerialName("usd_24h_change") val usd24hChange: Double = 0.0
)

/**
 * Fetches live BTC, ETH, SOL, BNB, XRP, and DOGE quotes from CoinGecko's free public HTTPS API (no key required).
 */
class MarketTickerRepository {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    private val coinOrder = listOf(
        "bitcoin" to "BTC",
        "ethereum" to "ETH",
        "solana" to "SOL",
        "binancecoin" to "BNB",
        "ripple" to "XRP",
        "dogecoin" to "DOGE"
    )

    suspend fun fetchQuotes(): List<MarketTickerItem>? = withContext(Dispatchers.IO) {
        try {
            val ids = coinOrder.joinToString(",") { it.first }
            val url = "https://api.coingecko.com/api/v3/simple/price" +
                "?ids=$ids&vs_currencies=usd&include_24hr_change=true"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string().orEmpty()
                val parsed = json.decodeFromString<Map<String, CoinGeckoQuote>>(body)
                val items = coinOrder.mapNotNull { (id, symbol) ->
                    val quote = parsed[id] ?: return@mapNotNull null
                    if (quote.usd <= 0.0) return@mapNotNull null
                    MarketTickerItem(
                        symbol = symbol,
                        priceUsd = quote.usd,
                        change24hPercent = quote.usd24hChange
                    )
                }
                items.takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            null
        }
    }
}
