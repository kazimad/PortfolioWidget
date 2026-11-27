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
import androidx.glance.Image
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
import com.portfoliowidget.ui.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BG = Color(0xFF1C1F24)
private val TEXT = Color(0xFFECEFF4)
private val MUTED = Color(0xFF8A919C)
private val UP = Color(0xFF4CAF50)
private val DOWN = Color(0xFFEF5350)

class PortfolioWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val stored = QuoteStore(context).snapshotJson()
        provideContent {
            val prefs = currentState<Preferences>()
            val snapshot = Snapshot.fromJson(prefs[SNAPSHOT_KEY] ?: stored)
            Content(snapshot)
        }
    }

    @Composable
    private fun Content(snapshot: Snapshot?) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .cornerRadius(20.dp)
                .background(BG)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Портфель",
                    style = TextStyle(color = ColorProvider(TEXT), fontSize = 15.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = snapshot?.let { timeFormat.format(Date(it.updatedAtMillis)) } ?: "—",
                    style = TextStyle(color = ColorProvider(MUTED), fontSize = 11.sp),
                )
                Spacer(GlanceModifier.width(6.dp))
                Image(
                    provider = ImageProvider(R.drawable.ic_refresh),
                    contentDescription = "Обновить",
                    modifier = GlanceModifier.size(20.dp).clickable(actionRunCallback<RefreshAction>()),
                )
            }
            Spacer(GlanceModifier.height(6.dp))

            if (snapshot == null) {
                Text(
                    text = "Загрузка котировок…",
                    style = TextStyle(color = ColorProvider(MUTED), fontSize = 13.sp),
                )
                return@Column
            }

            val quotes = snapshot.quotes.associateBy { it.symbol }
            Portfolio.assets.forEach { asset ->
                val q = quotes[asset.symbol] ?: return@forEach
                val pct = q.dayChangePct
                val color = when {
                    pct == null -> MUTED
                    pct >= 0 -> UP
                    else -> DOWN
                }
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = asset.ticker,
                        style = TextStyle(color = ColorProvider(TEXT), fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Text(
                        text = Format.price(q.price) + " " + Format.currencySymbol(asset.currency),
                        style = TextStyle(color = ColorProvider(TEXT), fontSize = 14.sp, textAlign = TextAlign.End),
                        modifier = GlanceModifier.width(110.dp),
                    )
                    Text(
                        text = pct?.let { Format.pct(it) } ?: "—",
                        style = TextStyle(color = ColorProvider(color), fontSize = 13.sp, textAlign = TextAlign.End),
                        modifier = GlanceModifier.width(72.dp),
                    )
                }
            }
        }
    }

    companion object {
        val SNAPSHOT_KEY = stringPreferencesKey("snapshot")
        private val timeFormat = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())

        /** Writes the new snapshot into every placed widget and redraws them. */
        suspend fun push(context: Context, snapshot: Snapshot) {
            val widget = PortfolioWidget()
            val json = snapshot.toJson()
            GlanceAppWidgetManager(context).getGlanceIds(PortfolioWidget::class.java).forEach { id ->
                updateAppWidgetState(context, id) { it[SNAPSHOT_KEY] = json }
                widget.update(context, id)
            }
        }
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
