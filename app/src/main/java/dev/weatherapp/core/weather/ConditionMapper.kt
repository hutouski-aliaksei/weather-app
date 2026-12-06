package dev.weatherapp.core.weather

import dev.weatherapp.core.model.WeatherCondition
import dev.weatherapp.core.model.WeatherCondition.*

/**
 * Turns an Open-Meteo WMO weather code plus a few measurements into one of the 22 icon states.
 *
 * Open-Meteo has no codes for sleet, strong wind or blizzard, so the app derives them
 * (rules approved in stage 2.3):
 *  - rain or snow at −1…+2 °C → [SLEET];
 *  - snow with gusts from 40 km/h → [BLIZZARD] (for a whole day: at least three such hours);
 *  - no precipitation with gusts from 50 km/h → [WIND] (same three-hour rule for a day);
 *  - code 3 is [OVERCAST] from 90 % cloud cover, [CLOUDY] below.
 */
object ConditionMapper {
    const val SLEET_MIN_C = -1.0
    const val SLEET_MAX_C = 2.0
    const val BLIZZARD_GUST_KMH = 40.0
    const val WIND_GUST_KMH = 50.0
    const val OVERCAST_CLOUD_PCT = 90

    fun map(
        code: Int,
        isDay: Boolean,
        temperatureC: Double? = null,
        gustKmh: Double? = null,
        cloudCoverPct: Int? = null,
    ): WeatherCondition {
        val base = fromCode(code, isDay, cloudCoverPct)
        val gust = gustKmh ?: 0.0
        val nearZero = temperatureC != null && temperatureC in SLEET_MIN_C..SLEET_MAX_C
        return when {
            base in SNOWY && gust >= BLIZZARD_GUST_KMH -> BLIZZARD
            base in SLEETABLE && nearZero -> SLEET
            base in DRY && gust >= WIND_GUST_KMH -> WIND
            else -> base
        }
    }

    /** Hours of blizzard or strong wind a day needs before its icon shows them. */
    const val DAY_MIN_HOURS = 3

    /**
     * Upgrades a day's icon (mapped without gusts) to [BLIZZARD] or [WIND] when at least
     * [DAY_MIN_HOURS] of its hours have that state: one strong gust during light snow is not a blizzard day.
     */
    fun dayCondition(base: WeatherCondition, hours: List<WeatherCondition>): WeatherCondition = when {
        base in SNOWY + SLEET && hours.count { it == BLIZZARD } >= DAY_MIN_HOURS -> BLIZZARD
        base in DRY && hours.count { it == WIND } >= DAY_MIN_HOURS -> WIND
        else -> base
    }

    fun fromCode(code: Int, isDay: Boolean, cloudCoverPct: Int? = null): WeatherCondition = when (code) {
        0 -> if (isDay) CLEAR_DAY else CLEAR_NIGHT
        1, 2 -> if (isDay) PARTLY_DAY else PARTLY_NIGHT
        3 -> if ((cloudCoverPct ?: 100) >= OVERCAST_CLOUD_PCT) OVERCAST else CLOUDY
        45 -> FOG
        48 -> RIME_FOG
        51, 53, 55 -> DRIZZLE
        56, 57 -> FREEZING_DRIZZLE
        61, 63, 80, 81 -> RAIN
        65, 82 -> HEAVY_RAIN
        66, 67 -> FREEZING_RAIN
        71, 73, 85 -> SNOW
        75, 86 -> HEAVY_SNOW
        77 -> SNOW_GRAINS
        95 -> THUNDER
        96, 99 -> THUNDER_HAIL
        else -> if (isDay) PARTLY_DAY else PARTLY_NIGHT
    }

    private val SNOWY = setOf(SNOW, HEAVY_SNOW)
    private val SLEETABLE = setOf(RAIN, HEAVY_RAIN, SNOW, HEAVY_SNOW)
    private val DRY = setOf(CLEAR_DAY, CLEAR_NIGHT, PARTLY_DAY, PARTLY_NIGHT, CLOUDY, OVERCAST)
}
