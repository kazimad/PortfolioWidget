package com.portfoliowidget.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.portfoliowidget.data.Asset
import com.portfoliowidget.data.ChartPoint
import com.portfoliowidget.data.Portfolio
import com.portfoliowidget.data.QuoteStore
import com.portfoliowidget.data.RefreshScheduler
import com.portfoliowidget.data.YahooApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneOffset

data class AssetHistory(
    val asset: Asset,
    val points: List<ChartPoint>,
    val currentPrice: Double,
) {
    val basePoint: ChartPoint get() = points.first()
    val basePrice: Double get() = basePoint.close
    val changeAbs: Double get() = currentPrice - basePrice
    val changePct: Double get() = if (basePrice == 0.0) 0.0 else changeAbs / basePrice * 100
    val positionDelta: Double get() = asset.quantity * changeAbs
    val positionValue: Double get() = asset.quantity * currentPrice
}

data class UiState(
    val baseDate: LocalDate,
    val loading: Boolean = false,
    val items: List<AssetHistory> = emptyList(),
    val failed: List<Asset> = emptyList(),
    val eurUsd: Double? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = QuoteStore(app)
    private val _state = MutableStateFlow(UiState(baseDate = store.baseDate()))
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        load()
    }

    fun setBaseDate(date: LocalDate) {
        store.saveBaseDate(date)
        _state.update { it.copy(baseDate = date) }
        load()
    }

    fun refresh() {
        RefreshScheduler.refreshNow(getApplication())
        load()
    }

    private fun load() {
        loadJob?.cancel()
        val date = _state.value.baseDate
        _state.update { it.copy(loading = true) }
        loadJob = viewModelScope.launch {
            val from = date.atStartOfDay().toEpochSecond(ZoneOffset.UTC)
            val to = System.currentTimeMillis() / 1000
            val fx = async { runCatching { YahooApi.quote(Portfolio.EURUSD).price }.getOrNull() }
            val results = Portfolio.assets.map { asset ->
                async {
                    asset to runCatching {
                        val chart = YahooApi.history(asset.symbol, from, to)
                        val points = chart.points.filter { it.epochSec >= from - 86_400 }
                        if (points.isEmpty()) null else AssetHistory(asset, points, chart.price)
                    }.getOrNull()
                }
            }.awaitAll()
            _state.update {
                it.copy(
                    loading = false,
                    items = results.mapNotNull { r -> r.second },
                    failed = results.filter { r -> r.second == null }.map { r -> r.first },
                    eurUsd = fx.await() ?: it.eurUsd,
                )
            }
        }
    }
}
