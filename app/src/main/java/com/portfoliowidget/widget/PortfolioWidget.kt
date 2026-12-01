package com.portfoliowidget.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ColorFilter
import androidx.glance.Image
import androidx.glance.LocalSize
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.portfoliowidget.R
import com.portfoliowidget.data.Format
import com.portfoliowidget.data.Portfolio
import com.portfoliowidget.data.QuoteStore
import com.portfoliowidget.data.RefreshScheduler
import com.portfoliowidget.data.Snapshot
import com.portfoliowidget.data.ThemeMode
import com.portfoliowidget.data.ThemeSettings
import com.portfoliowidget.ui.Palette
import com.portfoliowidget.ui.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Widget colors; for "system" mode each one switches with the launcher's day/night setting. */
private class WidgetColors(
    val bg: ColorProvider,
    val text: ColorProvider,
    val muted: ColorProvider,
    val up: ColorProvider,
    val down: ColorProvider,
) {
    companion object {
        private fun pick(mode: ThemeMode, light: Color, dark: Color): ColorProvider = when (mode) {
            ThemeMode.SYSTEM -> DayNightColorProvider(day = light, night = dark)
            ThemeMode.LIGHT -> ColorProvider(light)
            ThemeMode.DARK -> ColorProvider(dark)
        }

        fun of(mode: ThemeMode) = WidgetColors(
            bg = pick(mode, Palette.Light.surface, Palette.Dark.surface),
            text = pick(mode, Palette.Light.text, Palette.Dark.text),
            muted = pick(mode, Palette.Light.muted, Palette.Dark.muted),
            up = pick(mode, Palette.Light.up, Palette.Dark.up),
            down = pick(mode, Palette.Light.down, Palette.Dark.down),
        )
    }
}

class PortfolioWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val stored = QuoteStore(context).snapshotJson()
        val storedTheme = ThemeSettings.get(context).name
        provideContent {
            val prefs = currentState<Preferences>()
            val snapshot = Snapshot.fromJson(prefs[SNAPSHOT_KEY] ?: stored)
            val mode = ThemeMode.entries.firstOrNull { it.name == (prefs[THEME_KEY] ?: storedTheme) }
                ?: ThemeMode.SYSTEM
            Content(snapshot, WidgetColors.of(mode))
        }
    }

    @Composable
    private fun Content(snapshot: Snapshot?, c: WidgetColors) {
        // Scale text to the widget's actual size so rows fill it with no empty space.
        val size = LocalSize.current
        val rows = Portfolio.assets.size
        val rowHeight = (size.height.value - 44f) / rows
        val font = (rowHeight * 0.62f).coerceIn(11f, 15f)
        val pctWidth = (font * 4.4f).dp

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .cornerRadius(18.dp)
                .background(c.bg)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Портфель",
                    style = TextStyle(color = c.text, fontSize = (font + 0.5f).sp, fontWeight = FontWeight.Bold),
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = snapshot?.let { updatedLabel(it.updatedAtMillis) } ?: "—",
                    style = TextStyle(color = c.muted, fontSize = 10.sp),
                )
                Spacer(GlanceModifier.width(4.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_refresh),
                    contentDescription = "Обновить",
                    colorFilter = ColorFilter.tint(c.muted),
                    modifier = GlanceModifier.size(18.dp).clickable(actionRunCallback<RefreshAction>()),
                )
            }
            Spacer(GlanceModifier.height(2.dp))

            if (snapshot == null) {
                Text(
                    text = "Загрузка котировок…",
                    style = TextStyle(color = c.muted, fontSize = 13.sp),
                )
                return@Column
            }

            val quotes = snapshot.quotes.associateBy { it.symbol }
            Portfolio.assets.forEach { asset ->
                val q = quotes[asset.symbol] ?: return@forEach
                val pct = q.dayChangePct
                val color = when {
                    pct == null -> c.muted
                    pct >= 0 -> c.up
                    else -> c.down
                }
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = asset.ticker,
                        style = TextStyle(color = c.text, fontSize = font.sp, fontWeight = FontWeight.Medium),
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Text(
                        text = Format.price(q.price) + " " + Format.currencySymbol(asset.currency),
                        style = TextStyle(color = c.text, fontSize = font.sp, textAlign = TextAlign.End),
                    )
                    Text(
                        text = pct?.let { Format.pct(it) } ?: "—",
                        style = TextStyle(color = color, fontSize = (font - 1f).sp, textAlign = TextAlign.End),
                        modifier = GlanceModifier.width(pctWidth),
                    )
                }
            }
        }
    }

    private fun updatedLabel(millis: Long): String {
        val today = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        val sameDay = today.format(Date(millis)) == today.format(Date())
        return if (sameDay) clockFormat.format(Date(millis)) else timeFormat.format(Date(millis))
    }

    companion object {
        val SNAPSHOT_KEY = stringPreferencesKey("snapshot")
        val THEME_KEY = stringPreferencesKey("theme")
        private val timeFormat = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())
        private val clockFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        /** Writes the new snapshot and current theme into every placed widget and redraws them. */
        suspend fun push(context: Context, snapshot: Snapshot?) {
            val widget = PortfolioWidget()
            val json = snapshot?.toJson()
            val theme = ThemeSettings.get(context).name
            GlanceAppWidgetManager(context).getGlanceIds(PortfolioWidget::class.java).forEach { id ->
                updateAppWidgetState(context, id) {
                    if (json != null) it[SNAPSHOT_KEY] = json
                    it[THEME_KEY] = theme
                }
                widget.update(context, id)
            }
        }

        /** Redraws placed widgets with the stored quotes, e.g. after the theme changed. */
        suspend fun redraw(context: Context) = push(context, QuoteStore(context).snapshot())
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        RefreshScheduler.refreshNow(context)
    }
}

class PortfolioWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PortfolioWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        RefreshScheduler.schedulePeriodic(context)
        RefreshScheduler.refreshNow(context)
    }
}
