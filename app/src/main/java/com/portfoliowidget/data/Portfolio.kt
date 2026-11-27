package com.portfoliowidget.data

/**
 * What the widget and the app track. [symbol] is the Yahoo Finance symbol,
 * [quantity] is the number of units held (0 = just watch the quote).
 */
data class Asset(
    val symbol: String,
    val ticker: String,
    val name: String,
    val currency: String,
    val quantity: Double,
)

object Portfolio {
    val assets = listOf(
        Asset("BTC-USD", "BTC", "Bitcoin", "USD", 0.0),
        Asset("CSPX.L", "CSPX", "iShares Core S&P 500", "USD", 0.0),
        Asset("EUNA.DE", "EUNA", "iShares Global Aggregate Bond EUR-H", "EUR", 0.0),
        Asset("IUAA.L", "IUAA", "iShares US Aggregate Bond", "USD", 0.0),
        Asset("VWCE.DE", "VWCE", "Vanguard FTSE All-World (Xetra)", "EUR", 0.0),
        Asset("VWRA.L", "VWRA", "Vanguard FTSE All-World (LSE)", "USD", 0.0),
    )

    fun bySymbol(symbol: String): Asset? = assets.firstOrNull { it.symbol == symbol }

    /** Yahoo symbol for the EUR→USD rate, used to show the whole portfolio in dollars. */
    const val EURUSD = "EURUSD=X"

    /** Multiplier that turns an amount in [currency] into USD, or null if the rate is unknown. */
    fun toUsd(currency: String, eurUsd: Double?): Double? = when (currency) {
        "USD" -> 1.0
        "EUR" -> eurUsd
        else -> null
    }
}
