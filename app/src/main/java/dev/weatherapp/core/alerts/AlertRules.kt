package dev.weatherapp.core.alerts

import dev.weatherapp.core.model.AirQuality
import dev.weatherapp.core.model.AqiLevel
import dev.weatherapp.core.model.Forecast
import dev.weatherapp.core.model.HourWeather
import dev.weatherapp.core.model.WeatherCondition
import dev.weatherapp.core.model.WeatherCondition.*
import java.time.Duration
import java.time.LocalDateTime

/** Precipitation is about to start where it is dry now. */
data class RainSoon(val condition: WeatherCondition, val start: LocalDateTime)

sealed interface WeatherChange {
    /** Tomorrow's maximum is much lower than today's. Degrees Celsius. */
    data class ColdSnap(val todayMaxC: Double, val tomorrowMaxC: Double) : WeatherChange

    data class StrongWind(val gustKmh: Double, val from: LocalDateTime) : WeatherChange

    data class Snow(val from: LocalDateTime) : WeatherChange
}

enum class WalkLevel { GOOD, OK, BAD }

/** Why a walk is not ideal; each maps to a short hint ("take an umbrella"). */
enum class WalkReason { RAIN, STORM, ICE, COLD, HEAT, WIND, UV, AIR }

data class WalkVerdict(val level: WalkLevel, val reasons: List<WalkReason>, val hour: HourWeather, val betterHour: HourWeather?)

/** The rules behind the notifications (plan 3.8). Pure, so they are unit-tested. */
object AlertRules {
    private val WET = setOf(DRIZZLE, FREEZING_DRIZZLE, RAIN, HEAVY_RAIN, FREEZING_RAIN, SLEET, SNOW, HEAVY_SNOW, SNOW_GRAINS, HAIL, THUNDER, THUNDER_HAIL, BLIZZARD)
    private val SNOWY = setOf(SNOW, HEAVY_SNOW, BLIZZARD, SNOW_GRAINS)

    /** "Rain soon": dry now, precipitation within two hours (15-minute data first, then hourly chances from 60 %). */
    fun rainSoon(f: Forecast): RainSoon? {
        val now = f.current.time
        if (f.current.condition in WET || f.current.precipitationMm >= 0.1) return null
        val start = f.nextQuarters.firstOrNull { it.time > now && it.precipitationMm >= 0.1 }?.time
            ?: f.hourly.drop(1).take(2).firstOrNull { it.precipitationProbabilityPct >= 60 }?.time
            ?: return null
        if (Duration.between(now, start) > Duration.ofHours(2)) return null
        val hour = f.hourly.firstOrNull { it.time.toLocalDate() == start.toLocalDate() && it.time.hour == start.hour }
        return RainSoon(hour?.condition?.takeIf { it in WET } ?: RAIN, start)
    }

    /** Sharp changes in the next day: a cold snap (−7° and more), gusts from 60 km/h, snow. */
    fun changes(f: Forecast): List<WeatherChange> = buildList {
        val today = f.daily.getOrNull(0)
        val tomorrow = f.daily.getOrNull(1)
        if (today != null && tomorrow != null && tomorrow.maxC <= today.maxC - 7) add(WeatherChange.ColdSnap(today.maxC, tomorrow.maxC))
        val day = f.hourly.take(24)
        day.firstOrNull { it.gustKmh >= 60 }?.let { first -> add(WeatherChange.StrongWind(day.maxOf { it.gustKmh }, first.time)) }
        day.firstOrNull { it.condition in SNOWY }?.let { add(WeatherChange.Snow(it.time)) }
    }

    /**
     * Is [hour] good for a walk? Thresholds approved in the design (docs/design, «Прогулка»):
     * BAD — precipitation from 60 % or 0.5 mm, thunder, freezing rain, blizzard, feels below −15° or above 30°,
     * gusts from 55 km/h, UV from 8, air "poor" or worse;
     * OK — precipitation 30–59 % or drizzle, feels −15…−5° or 26…30°, gusts 40–54, UV 6–7, air "moderate".
     * For a BAD hour, the first later hour of the same day that is GOOD is suggested.
     */
    fun walk(hours: List<HourWeather>, startIndex: Int, air: AirQuality?): WalkVerdict? {
        val hour = hours.getOrNull(startIndex) ?: return null
        val (level, reasons) = judge(hour, air)
        val better = if (level != WalkLevel.BAD) null else hours.drop(startIndex + 1)
            .takeWhile { it.time.toLocalDate() == hour.time.toLocalDate() }
            .firstOrNull { judge(it, air).first == WalkLevel.GOOD }
        return WalkVerdict(level, reasons, hour, better)
    }

    fun judge(h: HourWeather, air: AirQuality?): Pair<WalkLevel, List<WalkReason>> {
        val bad = mutableListOf<WalkReason>()
        val ok = mutableListOf<WalkReason>()
        val feels = if (h.feelsLikeC.isNaN()) h.temperatureC else h.feelsLikeC
        when {
            h.condition == THUNDER || h.condition == THUNDER_HAIL -> bad += WalkReason.STORM
            h.condition == FREEZING_RAIN || h.condition == FREEZING_DRIZZLE || h.condition == BLIZZARD -> bad += WalkReason.ICE
        }
        when {
            h.precipitationProbabilityPct >= 60 || h.precipitationMm >= 0.5 -> bad += WalkReason.RAIN
            h.precipitationProbabilityPct >= 30 || h.condition == DRIZZLE -> ok += WalkReason.RAIN
        }
        when {
            feels < -15 -> bad += WalkReason.COLD
            feels > 30 -> bad += WalkReason.HEAT
            feels <= -5 -> ok += WalkReason.COLD
            feels >= 26 -> ok += WalkReason.HEAT
        }
        when {
            h.gustKmh >= 55 -> bad += WalkReason.WIND
            h.gustKmh >= 40 -> ok += WalkReason.WIND
        }
        when {
            h.uvIndex >= 8 -> bad += WalkReason.UV
            h.uvIndex >= 6 -> ok += WalkReason.UV
        }
        when (air?.level) {
            AqiLevel.POOR, AqiLevel.VERY_POOR, AqiLevel.EXTREMELY_POOR -> bad += WalkReason.AIR
            AqiLevel.MODERATE -> ok += WalkReason.AIR
            else -> Unit
        }
        return when {
            bad.isNotEmpty() -> WalkLevel.BAD to (bad + ok).distinct()
            ok.isNotEmpty() -> WalkLevel.OK to ok.distinct()
            else -> WalkLevel.GOOD to emptyList()
        }
    }
}
