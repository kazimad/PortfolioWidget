package com.portfoliowidget.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ChartPoint(val epochSec: Long, val close: Double)

data class Chart(
    val symbol: String,
    val currency: String,
    val price: Double,
    val previousClose: Double?,
    val points: List<ChartPoint>,
)

/** Thin client for Yahoo Finance's public chart endpoint (no API key needed). */
object YahooApi {
    private const val BASE = "https://query1.finance.yahoo.com/v8/finance/chart/"
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) PortfolioWidget/0.1"

    /** Current price and previous close (for the daily change shown on the widget). */
    suspend fun quote(symbol: String): Chart = chart(symbol, "range=1d&interval=15m")

    /** Daily (or weekly, for long spans) closes from [fromEpochSec] until now. */
    suspend fun history(symbol: String, fromEpochSec: Long, toEpochSec: Long): Chart {
        val spanDays = (toEpochSec - fromEpochSec) / 86_400
        val interval = if (spanDays > 730) "1wk" else "1d"
        return chart(symbol, "period1=$fromEpochSec&period2=$toEpochSec&interval=$interval")
    }

    private suspend fun chart(symbol: String, query: String): Chart = withContext(Dispatchers.IO) {
        val url = URL(BASE + URLEncoder.encode(symbol, "UTF-8") + "?" + query)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("HTTP $code for $symbol")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parse(symbol, body)
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(symbol: String, body: String): Chart {
        val result = JSONObject(body).getJSONObject("chart").getJSONArray("result").getJSONObject(0)
        val meta = result.getJSONObject("meta")
        val timestamps = result.optJSONArray("timestamp")
        val closes = result.optJSONObject("indicators")
            ?.optJSONArray("quote")?.optJSONObject(0)?.optJSONArray("close")

        val points = buildList {
            if (timestamps != null && closes != null) {
                for (i in 0 until minOf(timestamps.length(), closes.length())) {
                    if (closes.isNull(i)) continue
                    val c = closes.getDouble(i)
                    if (!c.isNaN()) add(ChartPoint(timestamps.getLong(i), c))
                }
            }
        }
        val price = meta.optDouble("regularMarketPrice").takeUnless { it.isNaN() }
            ?: points.lastOrNull()?.close
            ?: throw IOException("No price for $symbol")
        val prev = meta.optDouble("chartPreviousClose").takeUnless { it.isNaN() }
            ?: meta.optDouble("previousClose").takeUnless { it.isNaN() }

        return Chart(
            symbol = symbol,
            currency = meta.optString("currency", ""),
            price = price,
            previousClose = prev,
            points = points,
        )
    }
}
