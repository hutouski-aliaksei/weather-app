package dev.weatherapp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.text.format.DateFormat
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import dev.weatherapp.MainActivity
import dev.weatherapp.R
import dev.weatherapp.container
import dev.weatherapp.core.astro.MoonCalculator
import dev.weatherapp.core.model.Forecast
import dev.weatherapp.core.model.Place
import dev.weatherapp.core.model.WeatherCondition
import dev.weatherapp.core.settings.AppSettings
import dev.weatherapp.core.settings.ThemeMode
import dev.weatherapp.core.units.Units
import dev.weatherapp.ui.home.HomeLogic
import dev.weatherapp.ui.home.PrecipOutlook
import dev.weatherapp.ui.home.labelRes
import kotlinx.coroutines.flow.first
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Builds the RemoteViews of one widget: three sizes, the launcher shows the one that fits. */
object WidgetRenderer {

    private enum class Look(val small: Int, val wide: Int, val strip: Int, val compact: Int) {
        CLEAN(R.layout.widget_clean_2x2, R.layout.widget_clean_4x2, R.layout.widget_clean_4x1, R.layout.widget_clean_2x1),
        CLEAN_WALL(R.layout.widget_cleanwall_2x2, R.layout.widget_cleanwall_4x2, R.layout.widget_cleanwall_4x1, R.layout.widget_cleanwall_2x1),
        GLASS(R.layout.widget_glass_2x2, R.layout.widget_glass_4x2, R.layout.widget_glass_4x1, R.layout.widget_glass_2x1),
    }

    private class Palette(val card: Int, val ink: Int, val mute: Int, val bar: Int, val chipBg: Int, val chipInk: Int)

    private val LIGHT = Palette(0xFFFFFFFF.toInt(), 0xFF16181B.toInt(), 0xFF4A5158.toInt(), 0xFF2F6FD6.toInt(), 0xFFEAF1FC.toInt(), 0xFF1D4FA3.toInt())
    private val DARK = Palette(0xFF1A1D23.toInt(), 0xFFECEEF1.toInt(), 0xFFC4C9D0.toInt(), 0xFF8FB5FF.toInt(), 0xFF1C2A44.toInt(), 0xFFCFE0FF.toInt())
    private val WALL = Palette(0, 0xFFFFFFFF.toInt(), 0xFFEEF1F4.toInt(), 0xFFCFE2FF.toInt(), 0x38000000, 0xFFFFFFFF.toInt())
    private val GLASS = Palette(0, 0xFFFFFFFF.toInt(), 0xEBFFFFFF.toInt(), 0xFF9CC4FF.toInt(), 0x33FFFFFF, 0xFFFFFFFF.toInt())

    /** Height of the precipitation bar track in the 4×2 layouts (tools/gen_widget_layouts.py). */
    private const val BAR_DP = 26f

    /** Below this card opacity dark text would vanish on a dark wallpaper (design decision). */
    private const val WALL_BELOW = 45

    suspend fun render(context: Context, manager: AppWidgetManager, id: Int, style: WidgetStyle) {
        val c = context.container
        val config = WidgetPrefs.get(context, id, style)
        val settings = c.settings.settings.first()
        val place = resolvePlace(context, config.placeKey)
        val forecast = place?.let { c.weather.cached(it) }
        val dark = when (settings.theme) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
        val look = when {
            style == WidgetStyle.GLASS -> Look.GLASS
            config.opacity < WALL_BELOW -> Look.CLEAN_WALL
            else -> Look.CLEAN
        }
        val palette = when (look) {
            Look.GLASS -> GLASS
            Look.CLEAN_WALL -> WALL
            Look.CLEAN -> if (dark) DARK else LIGHT
        }
        val iconLook = when {
            look == Look.GLASS -> "glass"
            look == Look.CLEAN && !dark -> "clean_light"
            else -> "clean_dark"
        }
        // The launcher picks the largest of these that fits the widget's current size (2×2, 4×2, 4×1, 2×1).
        val sizes = listOf(
            SizeF(100f, 100f) to look.small, SizeF(240f, 100f) to look.wide,
            SizeF(240f, 40f) to look.strip, SizeF(100f, 40f) to look.compact,
        )
        val views = sizes.associate { (size, layout) ->
            size to RemoteViews(context.packageName, layout).apply {
                fill(context, this, layout, config, place, forecast, settings, palette, look, dark, iconLook, id)
            }
        }
        manager.updateAppWidget(id, RemoteViews(views))
    }

    private suspend fun resolvePlace(context: Context, key: String): Place? {
        val places = context.container.places
        if (key != WidgetConfig.CURRENT) places.places.first().firstOrNull { it.id == key }?.let { return it }
        // "My location", or a bookmark that was deleted: the last known position, else the first bookmark.
        return places.lastCurrentPlace.first() ?: places.places.first().firstOrNull()
    }

    private fun fill(
        context: Context, v: RemoteViews, layout: Int, config: WidgetConfig, place: Place?, f: Forecast?,
        settings: AppSettings, p: Palette, look: Look, dark: Boolean, iconLook: String, widgetId: Int,
    ) {
        val units = settings.units
        fun t(c: Double) = Units.formatTemperature(c, units.temperature)

        // Card
        if (look == Look.GLASS) {
            v.setViewVisibility(R.id.card, if (config.bare) View.GONE else View.VISIBLE)
            v.setInt(R.id.card, "setImageAlpha", (255 * (0.3 + 0.7 * config.opacity / 100.0)).roundToInt())
        } else {
            v.setInt(R.id.bg, "setColorFilter", if (dark) DARK.card else LIGHT.card)
            v.setInt(R.id.bg, "setImageAlpha", (255 * config.opacity / 100.0).roundToInt())
        }
        listOf(R.id.place, R.id.temp).forEach { v.setTextColor(it, p.ink) }
        v.setTextColor(R.id.line, p.mute)

        val open = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_PLACE, if (config.placeKey == WidgetConfig.CURRENT) WidgetConfig.CURRENT else place?.id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, widgetId, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))

        if (place == null || f == null) {
            v.setTextViewText(R.id.place, place?.name ?: context.getString(R.string.app_name))
            v.setTextViewText(R.id.temp, "—")
            v.setTextViewText(R.id.line, context.getString(R.string.widget_no_data))
            v.removeAllViews(R.id.icon)
            return
        }

        val c = f.current
        val today = f.daily.firstOrNull()
        val condition = context.getString(c.condition.labelRes())
        val hiLo = context.getString(R.string.widget_hi_lo, t(today?.maxC ?: Double.NaN), t(today?.minC ?: Double.NaN))
        val feels = context.getString(R.string.widget_feels, t(c.feelsLikeC))

        v.setTextViewText(R.id.place, place.name)
        v.setTextViewText(R.id.temp, t(c.temperatureC))
        v.setContentDescription(R.id.root, "${place.name}, ${t(c.temperatureC)}, $condition, $hiLo")

        // Animated icon: a one-ProgressBar layout per icon (RemoteViews cannot swap a ProgressBar's drawable).
        v.removeAllViews(R.id.icon)
        v.addView(R.id.icon, RemoteViews(context.packageName, iconLayout(context, iconLook, c.condition, f, place)))

        val is24 = DateFormat.is24HourFormat(context)
        val clock = DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a")
        val outlook = HomeLogic.precipOutlook(f.hourly, HomeLogic.isPrecipitating(c.condition))

        when (layout) {
            R.layout.widget_clean_2x2, R.layout.widget_cleanwall_2x2, R.layout.widget_glass_2x2 ->
                v.setTextViewText(R.id.line, "$condition · $hiLo")
            // Too narrow for more: glass shows only the icon and temperature, clean adds ↑/↓.
            R.layout.widget_glass_2x1 -> Unit
            R.layout.widget_clean_2x1, R.layout.widget_cleanwall_2x1 -> {
                v.setTextViewText(R.id.hilo, hiLo)
                v.setTextColor(R.id.hilo, p.mute)
            }
            R.layout.widget_clean_4x1, R.layout.widget_cleanwall_4x1, R.layout.widget_glass_4x1 -> {
                v.setTextViewText(R.id.line, shortLine(context, condition, outlook, clock))
                v.setTextViewText(R.id.hilo, hiLo)
                v.setTextColor(R.id.hilo, p.mute)
            }
            else -> {
                v.setTextViewText(R.id.line, "$hiLo · $feels")
                val hourFmt = DateTimeFormatter.ofPattern(if (is24) "HH" else "ha")
                SLOT_IDS.forEachIndexed { i, ids ->
                    val h = f.hourly.getOrNull(i * 3)
                    if (h == null) {
                        ids.forEach { id -> v.setViewVisibility(id, View.INVISIBLE) }
                        return@forEachIndexed
                    }
                    v.setTextViewText(ids[0], h.time.format(hourFmt))
                    v.setTextColor(ids[0], p.mute)
                    v.setTextViewText(ids[1], t(h.temperatureC))
                    v.setTextColor(ids[1], p.ink)
                    val pct = h.precipitationProbabilityPct
                    v.setViewLayoutHeight(ids[2], if (pct < 5) 0f else BAR_DP * pct / 100, TypedValue.COMPLEX_UNIT_DIP)
                    v.setInt(ids[2], "setColorFilter", p.bar)
                    v.setInt(ids[3], "setColorFilter", p.ink)
                }
                v.setInt(R.id.divider, "setColorFilter", p.ink)
                v.setTextViewText(R.id.chip, chipText(context, outlook))
                v.setTextColor(R.id.chip, p.chipInk)
                v.setColorStateList(R.id.chip, "setBackgroundTintList", ColorStateList.valueOf(p.chipBg))
            }
        }
    }

    /** slot: time, temperature, bar, track */
    private val SLOT_IDS = listOf(
        intArrayOf(R.id.slot0_time, R.id.slot0_temp, R.id.slot0_bar, R.id.slot0_track),
        intArrayOf(R.id.slot1_time, R.id.slot1_temp, R.id.slot1_bar, R.id.slot1_track),
        intArrayOf(R.id.slot2_time, R.id.slot2_temp, R.id.slot2_bar, R.id.slot2_track),
        intArrayOf(R.id.slot3_time, R.id.slot3_temp, R.id.slot3_bar, R.id.slot3_track),
        intArrayOf(R.id.slot4_time, R.id.slot4_temp, R.id.slot4_bar, R.id.slot4_track),
    )

    private fun iconLayout(context: Context, look: String, condition: WeatherCondition, f: Forecast, place: Place): Int {
        var key = condition.iconKey.replace('-', '_')
        if (condition == WeatherCondition.CLEAR_NIGHT || condition == WeatherCondition.PARTLY_NIGHT) {
            val phase = MoonCalculator.compute(ZonedDateTime.now(f.zone), place.latitude, place.longitude).phase
            key += "_p${(phase * 8).roundToInt() % 8}"
        }
        return context.resources.getIdentifier("wi_${look}_$key", "layout", context.packageName)
    }

    private fun chipText(context: Context, o: PrecipOutlook): String = when (o) {
        PrecipOutlook.None -> context.getString(R.string.widget_precip_none)
        is PrecipOutlook.Ongoing -> {
            val what = context.getString(o.condition.labelRes())
            o.until?.let { context.getString(R.string.widget_precip_until, what, it.hour, o.maxProbability) }
                ?: context.getString(R.string.precip_now_long, what, o.maxProbability)
        }
        is PrecipOutlook.Later -> {
            val what = context.getString(o.condition.labelRes())
            o.until?.let { context.getString(R.string.widget_precip_span, what, o.from.hour, it.hour, o.maxProbability) }
                ?: context.getString(R.string.widget_precip_from, what, o.from.hour, o.maxProbability)
        }
    }

    private fun shortLine(context: Context, condition: String, o: PrecipOutlook, clock: DateTimeFormatter): String = when (o) {
        PrecipOutlook.None -> condition
        is PrecipOutlook.Ongoing -> o.until?.let { context.getString(R.string.widget_line_until, condition, it.format(clock)) } ?: condition
        is PrecipOutlook.Later -> context.getString(
            R.string.widget_line_later, condition, context.getString(o.condition.labelRes()).lowercase(), o.from.format(clock),
        )
    }
}
