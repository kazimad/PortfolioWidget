package com.portfoliowidget.data

import java.util.Locale
import kotlin.math.abs

object Format {
    fun currencySymbol(currency: String) = when (currency) {
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "PLN" -> "zł"
        else -> currency
    }

    fun price(value: Double): String = when {
        abs(value) >= 10_000 -> String.format(Locale.US, "%,.0f", value).replace(',', ' ')
        abs(value) >= 100 -> String.format(Locale.US, "%.2f", value)
        else -> String.format(Locale.US, "%.3f", value)
    }

    fun pct(value: Double): String {
        val sign = if (value > 0) "+" else if (value < 0) "−" else ""
        return sign + String.format(Locale.US, "%.2f%%", abs(value))
    }
}
