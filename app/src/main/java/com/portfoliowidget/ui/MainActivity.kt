package com.portfoliowidget.ui

import android.os.Bundle
import com.portfoliowidget.widget.PortfolioWidget
import com.portfoliowidget.data.ThemeSettings
import com.portfoliowidget.data.ThemeMode
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.RadioButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.MoreVert
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.portfoliowidget.data.Format
import com.portfoliowidget.data.Portfolio
import com.portfoliowidget.widget.PortfolioWidgetReceiver
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val seriesColors = listOf(
    Color(0xFFF7931A), Color(0xFF3B82F6), Color(0xFFA855F7),
    Color(0xFF14B8A6), Color(0xFFEF4444), Color(0xFFEAB308),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val stored by ThemeSettings.flow(this).collectAsStateWithLifecycle()
            val mode = stored ?: ThemeMode.SYSTEM
            val dark = isDark(mode)
            LaunchedEffect(dark) {
                val bars = if (dark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            AppTheme(dark) { PortfolioScreen(themeMode = mode) }
        }
    }
}

private enum class Preset(val label: String, val date: (LocalDate) -> LocalDate) {
    W1("1Н", { it.minusWeeks(1) }),
    M1("1М", { it.minusMonths(1) }),
    M3("3М", { it.minusMonths(3) }),
    YTD("С нач. года", { it.withDayOfYear(1) }),
    Y1("1Г", { it.minusYears(1) }),
    Y3("3Г", { it.minusYears(3) }),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortfolioScreen(themeMode: ThemeMode, vm: MainViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var pickDate by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Портфель") },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            GlanceAppWidgetManager(context)
                                .requestPinGlanceAppWidget(PortfolioWidgetReceiver::class.java)
                        }
                    }) { Icon(Icons.Filled.Add, "Добавить виджет") }
                    IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, "Обновить") }
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, "Тема") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            Text(
                                "Тема",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            ThemeMode.entries.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.label) },
                                    leadingIcon = { RadioButton(selected = m == themeMode, onClick = null) },
                                    onClick = {
                                        menuOpen = false
                                        ThemeSettings.set(context, m)
                                        scope.launch { PortfolioWidget.redraw(context) }
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Column {
                    AssistChip(
                        onClick = { pickDate = true },
                        label = { Text("Изменение с ${dayFormat.format(state.baseDate)}") },
                        leadingIcon = { Icon(Icons.Filled.DateRange, null) },
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(Preset.entries) { p ->
                            val d = p.date(today)
                            FilterChip(
                                selected = d == state.baseDate,
                                onClick = { vm.setBaseDate(d) },
                                label = { Text(p.label) },
                            )
                        }
                    }
                    if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }

            if (state.items.isNotEmpty()) {
                item { SummaryCard(state.items, state.eurUsd) }
                item { ComparisonCard(state.items) }
            }
            items(state.items, key = { it.asset.symbol }) { AssetCard(it) }
            if (state.failed.isNotEmpty() && !state.loading) {
                item {
                    Text(
                        "Не удалось загрузить: ${state.failed.joinToString { it.ticker }}",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    if (pickDate) {
        val nowMillis = System.currentTimeMillis()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.baseDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= nowMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        vm.setBaseDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Отмена") } },
        ) { DatePicker(pickerState) }
    }
}

@Composable
private fun SummaryCard(items: List<AssetHistory>, eurUsd: Double?) {
    val held = items.filter { it.asset.quantity > 0 }
    val byCurrency = held.groupBy { it.asset.currency }
    if (byCurrency.isEmpty()) return
    val rates = held.map { Portfolio.toUsd(it.asset.currency, eurUsd) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (rates.none { it == null }) {
                val total = held.indices.sumOf { held[it].positionValue * rates[it]!! }
                val delta = held.indices.sumOf { held[it].positionDelta * rates[it]!! }
                val base = total - delta
                val pct = if (base != 0.0) delta / base * 100 else 0.0
                Text("Итого в долларах", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "≈ " + Format.money(total, "USD"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${Format.money(delta, "USD", signed = true)}  (${Format.pct(pct)})",
                        color = if (delta >= 0) LocalMarketColors.current.up else LocalMarketColors.current.down,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    "EUR/USD ${String.format(java.util.Locale.US, "%.4f", eurUsd ?: 1.0)} · евро-позиции пересчитаны по текущему курсу",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
            }
            Text("По валютам", style = MaterialTheme.typography.titleSmall)
            byCurrency.forEach { (cur, list) ->
                val value = list.sumOf { it.positionValue }
                val delta = list.sumOf { it.positionDelta }
                val base = value - delta
                val pct = if (base != 0.0) delta / base * 100 else 0.0
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(Format.money(value, cur), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text(
                        "${Format.money(delta, cur, signed = true)}  (${Format.pct(pct)})",
                        color = if (delta >= 0) LocalMarketColors.current.up else LocalMarketColors.current.down,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComparisonCard(items: List<AssetHistory>) {
    val series = items.mapIndexed { i, h -> Series(h.asset.ticker, seriesColors[i % seriesColors.size], h.points) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Сравнение, %", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            ComparisonChart(series)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                series.zip(items).forEach { (s, h) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(s.color, CircleShape))
                        Spacer(Modifier.width(4.dp))
                        Text("${s.name} ${Format.pct(h.changePct)}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetCard(h: AssetHistory) {
    val color = if (h.changeAbs >= 0) LocalMarketColors.current.up else LocalMarketColors.current.down
    val cur = h.asset.currency
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(h.asset.ticker, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(h.asset.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Format.price(h.currentPrice) + " " + Format.currencySymbol(cur), style = MaterialTheme.typography.titleMedium)
                    Text("${Format.pct(h.changePct)}", color = color, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "${h.basePoint.date()}: ${Format.price(h.basePrice)} → сейчас ${Format.price(h.currentPrice)} " +
                    "(${if (h.changeAbs >= 0) "+" else "−"}${Format.price(kotlin.math.abs(h.changeAbs))})",
                style = MaterialTheme.typography.bodySmall,
            )
            if (h.asset.quantity > 0) {
                val qty = if (h.asset.quantity % 1.0 == 0.0) h.asset.quantity.toLong().toString() else h.asset.quantity.toString()
                Text(
                    "Позиция $qty шт: ${Format.money(h.positionValue, cur)}, " +
                        "изменение ${Format.money(h.positionDelta, cur, signed = true)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = color,
                )
            }
            Spacer(Modifier.height(8.dp))
            PriceChart(
                points = h.points,
                color = color,
                label = { "${it.date()}  ${Format.price(it.close)} ${Format.currencySymbol(cur)}" },
            )
        }
    }
}
