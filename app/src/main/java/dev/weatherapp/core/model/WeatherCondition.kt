package dev.weatherapp.core.model

/**
 * The 22 icon states approved in stage 2.3 (docs/design, WeatherIcon component).
 * [iconKey] matches the `kind` used by the design canvas and the icon set.
 */
enum class WeatherCondition(val iconKey: String) {
    CLEAR_DAY("clear-day"),
    CLEAR_NIGHT("clear-night"),
    PARTLY_DAY("partly-day"),
    PARTLY_NIGHT("partly-night"),
    CLOUDY("cloudy"),
    OVERCAST("overcast"),
    FOG("fog"),
    RIME_FOG("rime-fog"),
    DRIZZLE("drizzle"),
    FREEZING_DRIZZLE("freezing-drizzle"),
    RAIN("rain"),
    HEAVY_RAIN("heavy-rain"),
    FREEZING_RAIN("freezing-rain"),
    SLEET("sleet"),
    SNOW("snow"),
    HEAVY_SNOW("heavy-snow"),
    SNOW_GRAINS("snow-grains"),
    HAIL("hail"),
    THUNDER("thunder"),
    THUNDER_HAIL("thunder-hail"),
    WIND("wind"),
    BLIZZARD("blizzard"),
}
