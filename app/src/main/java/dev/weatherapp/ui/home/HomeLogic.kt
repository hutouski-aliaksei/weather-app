package dev.weatherapp.ui.home

import dev.weatherapp.core.model.DayWeather
import dev.weatherapp.core.model.HourWeather
import dev.weatherapp.core.model.WeatherCondition
import dev.weatherapp.core.model.WeatherCondition.*
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.roundToInt

/** What the "precipitation" line under the current weather says. Pure, unit-tested. */
sealed interface PrecipOutlook {
    data object None : PrecipOutlook

    /** Falling now; [until] is when it stops (null: not within the next 24 hours). */
    data class Ongoing(val condition: WeatherCondition, val until: LocalDateTime?, val maxProbability: Int) : PrecipOutlook

    data class Later(val condition: WeatherCondition, val from: LocalDateTime, val until: LocalDateTime?, val maxProbability: Int) : PrecipOutlook
}

enum class PollenKind { ALDER, BIRCH, GRASS, MUGWORT, RAGWEED }
enum class PollenLevel { LOW, MODERATE, HIGH, VERY_HIGH }

enum class UvLevel { LOW, MODERATE, HIGH, VERY_HIGH, EXTREME }
enum class PressureLevel { LOW, NORMAL, HIGH }
enum class VisibilityLevel { VERY_POOR, POOR, MODERATE, GOOD, EXCELLENT }

object HomeLogic {
    /** An hour counts as wet from this chance of precipitation… */
    const val WET_PROBABILITY = 30

    /** …or from this much precipitation in it. */
    const val WET_MM = 0.2

    private val PRECIPITATION = setOf(
        DRIZZLE, FREEZING_DRIZZLE, RAIN, HEAVY_RAIN, FREEZING_RAIN, SLEET, SNOW, HEAVY_SNOW,
        SNOW_GRAINS, HAIL, THUNDER, THUNDER_HAIL, BLIZZARD,
    )

    /** Most severe first: the line names the worst thing in the wet spell. */
    private val SEVERITY = listOf(
        THUNDER_HAIL, THUNDER, HAIL, FREEZING_RAIN, BLIZZARD, HEAVY_SNOW, HEAVY_RAIN,
        FREEZING_DRIZZLE, SLEET, SNOW, SNOW_GRAINS, RAIN, DRIZZLE,
    )

    private fun HourWeather.isWet() = precipitationProbabilityPct >= WET_PROBABILITY || precipitationMm >= WET_MM

    /**
     * The first wet spell within the next 24 [hours] (which start at the current hour).
     * [nowPrecipitating]: the current conditions show precipitation, so the spell is "now".
     */
    fun precipOutlook(hours: List<HourWeather>, nowPrecipitating: Boolean): PrecipOutlook {
        val day = hours.take(24)
        val start = if (nowPrecipitating) 0 else day.indexOfFirst { it.isWet() }
        if (start < 0) return PrecipOutlook.None
        var end = start
        while (end + 1 < day.size && day[end + 1].isWet()) end++
        val spell = day.subList(start, end + 1)
        val until = if (end + 1 < day.size) day[end + 1].time else null
        val condition = SEVERITY.firstOrNull { c -> spell.any { it.condition == c } } ?: RAIN
        val maxP = spell.maxOf { it.precipitationProbabilityPct }
        return if (start == 0) PrecipOutlook.Ongoing(condition, until, maxP)
        else PrecipOutlook.Later(condition, spell.first().time, until, maxP)
    }

    fun isPrecipitating(c: WeatherCondition) = c in PRECIPITATION

    /** Today's maximum minus yesterday's, whole degrees Celsius; null without yesterday. */
    fun warmerThanYesterday(today: DayWeather?, yesterday: DayWeather?): Int? {
        if (today == null || yesterday == null || today.maxC.isNaN() || yesterday.maxC.isNaN()) return null
        return (today.maxC - yesterday.maxC).roundToInt()
    }

    /** Where the sun is between [sunrise] and [sunset], 0..1; null at night or without sun times. */
    fun dayProgress(now: LocalDateTime, sunrise: LocalDateTime?, sunset: LocalDateTime?): Float? {
        if (sunrise == null || sunset == null || now < sunrise || now > sunset) return null
        return Duration.between(sunrise, now).seconds.toFloat() / Duration.between(sunrise, sunset).seconds
    }

    /**
     * Pollen grains/m³ to a level. Approximate allergy bands used by European pollen services:
     * trees (alder, birch) 10 / 100 / 1000, grass 5 / 30 / 100, weeds (mugwort, ragweed) 5 / 20 / 50.
     * Null below 1 grain/m³ (nothing in the air).
     */
    fun pollenLevel(kind: PollenKind, grains: Double?): PollenLevel? {
        if (grains == null || grains < 1) return null
        val (a, b, c) = when (kind) {
            PollenKind.ALDER, PollenKind.BIRCH -> Triple(10.0, 100.0, 1000.0)
            PollenKind.GRASS -> Triple(5.0, 30.0, 100.0)
            PollenKind.MUGWORT, PollenKind.RAGWEED -> Triple(5.0, 20.0, 50.0)
        }
        return when {
            grains < a -> PollenLevel.LOW
            grains < b -> PollenLevel.MODERATE
            grains < c -> PollenLevel.HIGH
            else -> PollenLevel.VERY_HIGH
        }
    }

    fun uvLevel(uv: Double) = when {
        uv < 3 -> UvLevel.LOW
        uv < 6 -> UvLevel.MODERATE
        uv < 8 -> UvLevel.HIGH
        uv < 11 -> UvLevel.VERY_HIGH
        else -> UvLevel.EXTREME
    }

    /** Sea-level pressure: below 1005 hPa is low, above 1022 high. */
    fun pressureLevel(hpa: Double) = when {
        hpa < 1005 -> PressureLevel.LOW
        hpa > 1022 -> PressureLevel.HIGH
        else -> PressureLevel.NORMAL
    }

    fun visibilityLevel(m: Double) = when {
        m < 1_000 -> VisibilityLevel.VERY_POOR
        m < 4_000 -> VisibilityLevel.POOR
        m < 10_000 -> VisibilityLevel.MODERATE
        m < 20_000 -> VisibilityLevel.GOOD
        else -> VisibilityLevel.EXCELLENT
    }
}
