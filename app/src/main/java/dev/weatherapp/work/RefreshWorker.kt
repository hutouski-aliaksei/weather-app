package dev.weatherapp.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.weatherapp.container
import dev.weatherapp.core.settings.AppSettings
import dev.weatherapp.data.ForecastResult
import dev.weatherapp.widget.WidgetUpdater
import dev.weatherapp.alerts.AlertChecker
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.util.concurrent.TimeUnit

/**
 * Background refresh of every saved place and the last "my location" place, so the app (and,
 * from stage 3.6, the widgets) open with fresh data. No location lookup here: the app has no
 * background location permission and does not need one.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        val places = buildList {
            if (c.places.useLocation.first()) c.places.lastCurrentPlace.first()?.let(::add)
            addAll(c.places.places.first())
        }
        c.updates.check() // at most once a day; never fails the refresh
        if (places.isEmpty()) return Result.success()
        // A forecast fetched a few minutes ago (e.g. the app was just open) is fresh enough.
        val results = places.map { c.weather.load(it, maxAge = Duration.ofMinutes(10)) }
        WidgetUpdater.updateAll(applicationContext)
        AlertChecker.check(applicationContext)
        return if (results.all { it !is ForecastResult.Ready }) Result.retry() else Result.success()
    }

    companion object {
        private const val NAME = "forecast-refresh"

        /** Schedules, reschedules or cancels the periodic refresh to match [settings]. */
        fun apply(context: Context, settings: AppSettings) {
            val wm = WorkManager.getInstance(context)
            val minutes = settings.refresh.minutes
            if (minutes == null) {
                wm.cancelUniqueWork(NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(minutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
