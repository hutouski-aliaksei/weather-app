package dev.weatherapp.alerts

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.weatherapp.container
import dev.weatherapp.core.alerts.AlertRules
import dev.weatherapp.core.alerts.WeatherChange
import dev.weatherapp.core.model.Place
import dev.weatherapp.core.settings.NotifySettings
import dev.weatherapp.data.ForecastResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime

/** The place notifications are about: "current" (my location) or a bookmark id. */
internal suspend fun notifyPlace(context: Context, key: String): Place? {
    val places = context.container.places
    if (key != NotifySettings().placeKey) places.places.first().firstOrNull { it.id == key }?.let { return it }
    return places.lastCurrentPlace.first() ?: places.places.first().firstOrNull()
}

/**
 * Checks run after every background refresh: rain soon, sharp changes, official warnings.
 * Each event is announced once (remembered in SharedPreferences).
 */
object AlertChecker {
    private fun prefs(context: Context) = context.getSharedPreferences("alerts", Context.MODE_PRIVATE)

    suspend fun check(context: Context) {
        val c = context.container
        val settings = c.settings.settings.first()
        val n = settings.notify
        if (!(n.rainSoon || n.change || n.warnings) || !Notifier.canPost(context)) return
        val place = notifyPlace(context, n.placeKey) ?: return
        val f = c.weather.cached(place) ?: return
        val p = prefs(context)
        val zone = f.zone

        if (n.rainSoon) AlertRules.rainSoon(f)?.let { r ->
            val startMs = r.start.atZone(zone).toInstant().toEpochMilli()
            // One "rain soon" per wet spell: not again within three hours of the last announced start.
            if (kotlin.math.abs(startMs - p.getLong("rain_start", 0)) > Duration.ofHours(3).toMillis()) {
                Notifier.rainSoon(context, place, n.placeKey, r)
                p.edit { putLong("rain_start", startMs) }
            }
        }
        if (n.change) AlertRules.changes(f).forEach { ch ->
            val today = LocalDate.now(zone)
            val key = when (ch) {
                is WeatherChange.ColdSnap -> "cold:$today"
                is WeatherChange.StrongWind -> "wind:$today"
                // Snow: once per spell (not again within a week), so it is really "the first snow".
                is WeatherChange.Snow -> "snow:" + (p.getLong("snow_day", 0).takeIf { today.toEpochDay() - it < 7 } ?: today.toEpochDay())
            }
            if (!p.getBoolean(key, false)) {
                Notifier.change(context, place, n.placeKey, ch, settings.units)
                p.edit {
                    putBoolean(key, true)
                    if (ch is WeatherChange.Snow) putLong("snow_day", today.toEpochDay())
                }
            }
        }
        if (n.warnings) {
            val seen = p.getStringSet("warnings", emptySet()).orEmpty()
            val active = c.warnings.forPlace(place)
            active.filter { it.id !in seen }.forEach { Notifier.warning(context, place, n.placeKey, it) }
            // All active ones are announced now; keeping only them stops the set from growing forever.
            p.edit { putStringSet("warnings", active.map { it.id }.toSet()) }
        }
    }
}

enum class Daily { MORNING, WALK }

/**
 * The morning forecast and the walk advice at the user's times. AlarmManager with a 10-minute
 * window (no exact-alarm permission needed); the work itself runs in an expedited worker.
 */
object DailyAlarms {
    private const val EXTRA_KIND = "kind"
    private const val EXTRA_AT = "at"

    fun schedule(context: Context, n: NotifySettings) {
        set(context, Daily.MORNING, n.morning, n.morningAt)
        set(context, Daily.WALK, n.walk, n.walkAt)
    }

    private fun set(context: Context, kind: Daily, on: Boolean, minutes: Int) {
        val am = context.getSystemService(AlarmManager::class.java)
        val now = ZonedDateTime.now()
        var at = now.toLocalDate().atTime(minutes / 60, minutes % 60).atZone(now.zone)
        if (!at.isAfter(now)) at = at.plusDays(1)
        val pi = PendingIntent.getBroadcast(
            context, kind.ordinal,
            Intent(context, DailyReceiver::class.java).putExtra(EXTRA_KIND, kind.name).putExtra(EXTRA_AT, at.toInstant().toEpochMilli()),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        am.cancel(pi)
        if (on) am.setWindow(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), 10 * 60_000L, pi)
    }

    class DailyReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val kind = intent.getStringExtra(EXTRA_KIND) ?: return
            val at = intent.getLongExtra(EXTRA_AT, System.currentTimeMillis())
            WorkManager.getInstance(context).enqueueUniqueWork(
                "daily-$kind", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<DailyWorker>()
                    .setInputData(workDataOf(EXTRA_KIND to kind, EXTRA_AT to at))
                    .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    .build(),
            )
            // Tomorrow's alarm right away, whatever happens to today's notification.
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                try { schedule(context, context.container.settings.settings.first().notify) } finally { pending.finish() }
            }
        }
    }

    class DailyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val kind = runCatching { Daily.valueOf(inputData.getString(EXTRA_KIND).orEmpty()) }.getOrNull() ?: return Result.success()
            val at = inputData.getLong(EXTRA_AT, System.currentTimeMillis())
            // The phone was off or asleep for long: yesterday's advice is no use now.
            if (System.currentTimeMillis() - at > Duration.ofMinutes(30).toMillis()) return Result.success()
            val c = applicationContext.container
            val settings = c.settings.settings.first()
            val place = notifyPlace(applicationContext, settings.notify.placeKey) ?: return Result.success()
            // Fresh data first; without network a forecast up to 3 hours old will do.
            val f = when (val r = c.weather.load(place, maxAge = Duration.ofMinutes(20))) {
                is ForecastResult.Ready -> r.forecast
                is ForecastResult.Stale -> r.forecast.takeIf { Duration.between(it.fetchedAt, java.time.Instant.now()) < Duration.ofHours(3) }
                is ForecastResult.Failed -> null
            } ?: return Result.success()
            when (kind) {
                Daily.MORNING -> Notifier.morning(applicationContext, place, settings.notify.placeKey, f, settings.units)
                Daily.WALK -> {
                    val now = LocalDateTime.now(f.zone)
                    val index = f.hourly.indexOfFirst { it.time.toLocalDate() == now.toLocalDate() && it.time.hour == now.hour }
                    AlertRules.walk(f.hourly, index.coerceAtLeast(0), f.air)?.let {
                        Notifier.walk(applicationContext, place, settings.notify.placeKey, it, settings.units)
                    }
                }
            }
            return Result.success()
        }
    }

    /** Alarms are lost on reboot and must follow clock and time zone changes. */
    class RescheduleReceiver : BroadcastReceiver() {
        private val actions = setOf(
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED,
        )

        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action !in actions) return
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                try { schedule(context, context.container.settings.settings.first().notify) } finally { pending.finish() }
            }
        }
    }
}
