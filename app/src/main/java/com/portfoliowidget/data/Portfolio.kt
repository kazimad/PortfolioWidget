package com.portfoliowidget.data

/**
 * What the widget and the app track. [symbol] is the Yahoo Finance symbol.
 */
data class Asset(
    val symbol: String,
    val ticker: String,
    val name: String,
    val currency: String,
)

object Portfolio {
    val assets = listOf(
        Asset("BTC-USD", "BTC", "Bitcoin", "USD"),
        Asset("CSPX.L", "CSPX", "iShares Core S&P 500", "USD"),
        Asset("EUNA.DE", "EUNA", "iShares Global Aggregate Bond EUR-H", "EUR"),
        Asset("IUAA.L", "IUAA", "iShares US Aggregate Bond", "USD"),
        Asset("VWCE.DE", "VWCE", "Vanguard FTSE All-World (Xetra)", "EUR"),
        Asset("VWRA.L", "VWRA", "Vanguard FTSE All-World (LSE)", "USD"),
    )

    fun bySymbol(symbol: String): Asset? = assets.firstOrNull { it.symbol == symbol }

}
