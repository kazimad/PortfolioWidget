package com.portfoliowidget.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.portfoliowidget.widget.PortfolioWidget
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.concurrent.TimeUnit

/** Fetches all quotes, stores them and redraws the widget. */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val store = QuoteStore(applicationContext)
        val old = store.snapshot()?.quotes.orEmpty().associateBy { it.symbol }

        val symbols = Portfolio.assets.map { it.symbol } + Portfolio.EURUSD
        val fetched = coroutineScope {
            symbols.map { symbol ->
                async {
                    runCatching { YahooApi.quote(symbol) }
                        .map { Quote(symbol, it.price, it.previousClose) }
                        .getOrNull()
                }
            }.awaitAll()
        }
        if (fetched.all { it == null }) {
            return if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
        // Keep the previous value for any symbol that failed this time.
        val quotes = symbols.mapIndexedNotNull { i, s -> fetched[i] ?: old[s] }
        val snapshot = Snapshot(System.currentTimeMillis(), quotes)
        store.saveSnapshot(snapshot)
        PortfolioWidget.push(applicationContext, snapshot)
        return Result.success()
    }
}

object RefreshScheduler {
    private const val PERIODIC = "quotes-hourly"
    private const val ONE_SHOT = "quotes-now"

    private val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(1, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun refreshNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<RefreshWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(ONE_SHOT, ExistingWorkPolicy.REPLACE, request)
    }
}
