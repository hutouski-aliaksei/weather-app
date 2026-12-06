package dev.weatherapp.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.weatherapp.MainActivity
import dev.weatherapp.R
import dev.weatherapp.core.alerts.RainSoon
import dev.weatherapp.core.alerts.WalkLevel
import dev.weatherapp.core.alerts.WalkReason
import dev.weatherapp.core.alerts.WalkVerdict
import dev.weatherapp.core.alerts.WeatherChange
import dev.weatherapp.core.model.Forecast
import dev.weatherapp.core.model.HourWeather
import dev.weatherapp.core.model.Place
import dev.weatherapp.core.units.UnitSettings
import dev.weatherapp.core.units.Units
import dev.weatherapp.core.units.WindUnit
import dev.weatherapp.data.remote.WeatherWarning
import dev.weatherapp.ui.home.labelRes
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Notification channels and texts. Every text follows the user's units and the UI language. */
object Notifier {
    const val CH_RAIN = "rain_soon"
    const val CH_CHANGE = "weather_change"
    const val CH_WARNINGS = "warnings"
    const val CH_DAILY = "daily"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_RAIN, context.getString(R.string.ch_rain), NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(CH_CHANGE, context.getString(R.string.ch_change), NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(CH_WARNINGS, context.getString(R.string.ch_warnings), NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CH_DAILY, context.getString(R.string.ch_daily), NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    fun canPost(context: Context) =
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun post(context: Context, id: Int, channel: String, placeKey: String, title: String, text: String) {
        if (!canPost(context)) return
        val open = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_PLACE, placeKey)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(0xFF2F6FD6.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, n)
        } catch (_: SecurityException) {
            // Permission withdrawn between the check and the post.
        }
    }

    private fun clock(context: Context): DateTimeFormatter =
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a")

    private fun t(c: Double, u: UnitSettings) = Units.formatTemperature(c, u.temperature)

    private fun wind(context: Context, kmh: Double, u: UnitSettings): String {
        val label = context.getString(when (u.wind) { WindUnit.KMH -> R.string.unit_kmh; WindUnit.MS -> R.string.unit_ms; WindUnit.MPH -> R.string.unit_mph })
        return "${Units.wind(kmh, u.wind).roundToInt()} $label"
    }

    fun rainSoon(context: Context, place: Place, key: String, r: RainSoon) = post(
        context, 101, CH_RAIN, key,
        context.getString(R.string.n_rain_title, context.getString(r.condition.labelRes()), r.start.format(clock(context))),
        context.getString(R.string.n_rain_text, place.name),
    )

    fun change(context: Context, place: Place, key: String, c: WeatherChange, u: UnitSettings) {
        val (id, title, text) = when (c) {
            is WeatherChange.ColdSnap -> Triple(
                102, context.getString(R.string.n_cold_title),
                context.getString(R.string.n_cold_text, t(c.tomorrowMaxC, u), t(c.todayMaxC, u), place.name),
            )
            is WeatherChange.StrongWind -> Triple(
                103, context.getString(R.string.n_wind_title),
                context.getString(R.string.n_wind_text, wind(context, c.gustKmh, u), c.from.format(clock(context)), place.name),
            )
            is WeatherChange.Snow -> Triple(
                104, context.getString(R.string.n_snow_title),
                context.getString(R.string.n_snow_text, c.from.format(clock(context)), place.name),
            )
        }
        post(context, id, CH_CHANGE, key, title, text)
    }

    fun warning(context: Context, place: Place, key: String, w: WeatherWarning) {
        val until = LocalDateTime.ofInstant(w.expires, ZoneId.systemDefault())
        val title = context.getString(R.string.n_warning_title, warningLevel(context, w.level), warningType(context, w.type))
        val text = listOfNotNull(
            context.getString(R.string.n_warning_until, until.format(DateTimeFormatter.ofPattern("d MMM HH:mm"))),
            place.name, w.eventEnglish?.takeIf { context.resources.configuration.locales[0].language == "en" },
        ).joinToString(" · ")
        post(context, 200 + (w.id.hashCode() and 0xFFF), CH_WARNINGS, key, title, text)
    }

    fun warningLevel(context: Context, level: Int) = context.getString(
        when (level) { 4 -> R.string.warn_red; 3 -> R.string.warn_orange; else -> R.string.warn_yellow },
    )

    fun warningType(context: Context, type: Int) = context.getString(
        when (type) {
            1 -> R.string.warn_t_wind; 2 -> R.string.warn_t_snow_ice; 3 -> R.string.warn_t_thunder; 4 -> R.string.warn_t_fog
            5 -> R.string.warn_t_heat; 6 -> R.string.warn_t_cold; 7 -> R.string.warn_t_coastal; 8 -> R.string.warn_t_fire
            9 -> R.string.warn_t_avalanche; 10 -> R.string.warn_t_rain; 12, 13 -> R.string.warn_t_flood
            else -> R.string.warn_t_other
        },
    )

    fun morning(context: Context, place: Place, key: String, f: Forecast, u: UnitSettings) {
        val d = f.daily.firstOrNull() ?: return
        val title = context.getString(R.string.n_morning_title, place.name, t(d.minC, u), t(d.maxC, u))
        val text = context.getString(
            R.string.n_morning_text, context.getString(d.condition.labelRes()), d.precipitationProbabilityPct, wind(context, d.gustMaxKmh, u),
        )
        post(context, 301, CH_DAILY, key, title, text)
    }

    fun walk(context: Context, place: Place, key: String, v: WalkVerdict, u: UnitSettings) {
        val h = v.hour
        val span = context.getString(R.string.n_walk_span, h.time.hour, (h.time.hour + 1) % 24)
        val title = when (v.level) {
            WalkLevel.GOOD -> context.getString(R.string.n_walk_good, span)
            WalkLevel.OK -> context.getString(R.string.n_walk_ok, hint(context, v.reasons.first()), span)
            WalkLevel.BAD -> context.getString(R.string.n_walk_bad, span)
        }
        var text = describe(context, h, u)
        v.betterHour?.let { b ->
            text += " " + context.getString(R.string.n_walk_better, b.time.format(clock(context)), describe(context, b, u))
        }
        post(context, 302, CH_DAILY, key, title, text)
    }

    private fun describe(context: Context, h: HourWeather, u: UnitSettings): String {
        val precip = if (h.precipitationProbabilityPct < 20) context.getString(R.string.n_dry)
        else context.getString(R.string.n_precip, h.precipitationProbabilityPct)
        return context.getString(R.string.n_hour_text, t(h.temperatureC, u), t(h.feelsLikeC, u), precip, wind(context, h.windKmh, u))
    }

    private fun hint(context: Context, r: WalkReason) = context.getString(
        when (r) {
            WalkReason.RAIN -> R.string.walk_hint_rain; WalkReason.COLD -> R.string.walk_hint_cold
            WalkReason.HEAT -> R.string.walk_hint_heat; WalkReason.WIND -> R.string.walk_hint_wind
            WalkReason.UV -> R.string.walk_hint_uv; WalkReason.AIR -> R.string.walk_hint_air
            WalkReason.STORM -> R.string.walk_hint_storm; WalkReason.ICE -> R.string.walk_hint_ice
        },
    )
}
