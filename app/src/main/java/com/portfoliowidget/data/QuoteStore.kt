package com.portfoliowidget.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class Quote(val symbol: String, val price: Double, val previousClose: Double?) {
    val dayChangePct: Double?
        get() = previousClose?.takeIf { it != 0.0 }?.let { (price - it) / it * 100 }
}

data class Snapshot(val updatedAtMillis: Long, val quotes: List<Quote>) {
    fun toJson(): String = JSONObject()
        .put("updatedAt", updatedAtMillis)
        .put("quotes", JSONArray().apply {
            quotes.forEach { q ->
                put(JSONObject().put("s", q.symbol).put("p", q.price).apply {
                    q.previousClose?.let { put("pc", it) }
                })
            }
        })
        .toString()

    companion object {
        fun fromJson(json: String?): Snapshot? {
            if (json.isNullOrBlank()) return null
            return runCatching {
                val o = JSONObject(json)
                val arr = o.getJSONArray("quotes")
                Snapshot(
                    updatedAtMillis = o.getLong("updatedAt"),
                    quotes = (0 until arr.length()).map { i ->
                        val q = arr.getJSONObject(i)
                        Quote(
                            symbol = q.getString("s"),
                            price = q.getDouble("p"),
                            previousClose = if (q.has("pc")) q.getDouble("pc") else null,
                        )
                    },
                )
            }.getOrNull()
        }
    }
}

/** Last fetched quotes and the user's chosen comparison date. */
class QuoteStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("quotes", Context.MODE_PRIVATE)

    fun snapshotJson(): String? = prefs.getString(KEY_SNAPSHOT, null)
    fun snapshot(): Snapshot? = Snapshot.fromJson(snapshotJson())
    fun saveSnapshot(s: Snapshot) = prefs.edit().putString(KEY_SNAPSHOT, s.toJson()).apply()

    fun baseDate(): LocalDate =
        prefs.getString(KEY_BASE_DATE, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: LocalDate.now().withDayOfYear(1)

    fun saveBaseDate(date: LocalDate) = prefs.edit().putString(KEY_BASE_DATE, date.toString()).apply()

    private companion object {
        const val KEY_SNAPSHOT = "snapshot"
        const val KEY_BASE_DATE = "base_date"
    }
}
