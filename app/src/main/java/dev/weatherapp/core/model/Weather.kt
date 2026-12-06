package dev.weatherapp.core.model

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** A place the forecast is for: the GPS position or a saved bookmark. */
@Serializable
data class Place(
    val id: String,
    val name: String,
    val region: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    val isCurrentLocation: Boolean = false,
    /** UI language the name was looked up in; "my location" is renamed when the language changes. */
    val language: String? = null,
)

/** Everything one location screen shows. Times are local to the place's time zone. */
data class Forecast(
    val place: Place,
    val zone: ZoneId,
    val fetchedAt: Instant,
    val current: CurrentWeather,
    /** Starts at the current hour; at least 24 entries. */
    val hourly: List<HourWeather>,
    /** Starts today; up to 14 entries. */
    val daily: List<DayWeather>,
    val yesterday: DayWeather?,
    /** Next two hours in 15-minute steps, for the "rain soon" hint. */
    val nextQuarters: List<QuarterWeather>,
    val air: AirQuality?,
)

data class CurrentWeather(
    val time: LocalDateTime,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPct: Int,
    val dewPointC: Double,
    val pressureHpa: Double,
    val cloudCoverPct: Int,
    val visibilityM: Double,
    val windKmh: Double,
    val gustKmh: Double,
    val windDirectionDeg: Int,
    val precipitationMm: Double,
    val uvIndex: Double,
    val isDay: Boolean,
    val weatherCode: Int,
    val condition: WeatherCondition,
)

data class HourWeather(
    val time: LocalDateTime,
    val temperatureC: Double,
    val weatherCode: Int,
    val condition: WeatherCondition,
    val precipitationProbabilityPct: Int,
    val precipitationMm: Double,
    val windKmh: Double,
    val gustKmh: Double,
    val windDirectionDeg: Int,
    val humidityPct: Int,
    val uvIndex: Double,
    val isDay: Boolean,
    /** "Feels like"; the air temperature when the source has none. */
    val feelsLikeC: Double = temperatureC,
)

data class DayWeather(
    val date: LocalDate,
    val minC: Double,
    val maxC: Double,
    val weatherCode: Int,
    val condition: WeatherCondition,
    val precipitationProbabilityPct: Int,
    val precipitationSumMm: Double,
    val uvIndexMax: Double,
    val sunrise: LocalDateTime?,
    val sunset: LocalDateTime?,
    val daylightSeconds: Double,
    val windMaxKmh: Double,
    val gustMaxKmh: Double,
    val windDirectionDeg: Int,
)

data class QuarterWeather(
    val time: LocalDateTime,
    val precipitationMm: Double,
    val weatherCode: Int,
)

data class AirQuality(
    val time: LocalDateTime,
    val europeanAqi: Int?,
    val pm25: Double?,
    val pm10: Double?,
    val no2: Double?,
    val o3: Double?,
    val so2: Double?,
    val co: Double?,
    val pollen: Pollen,
) {
    val level: AqiLevel? get() = europeanAqi?.let(AqiLevel::of)
}

/** Grains per m³; all null outside the pollen season or the CAMS Europe area. */
data class Pollen(
    val alder: Double?,
    val birch: Double?,
    val grass: Double?,
    val mugwort: Double?,
    val ragweed: Double?,
) {
    val hasAny: Boolean
        get() = listOfNotNull(alder, birch, grass, mugwort, ragweed).any { it >= 1.0 }
}

/** European AQI bands (EEA). */
enum class AqiLevel(val upTo: Int) {
    GOOD(20), FAIR(40), MODERATE(60), POOR(80), VERY_POOR(100), EXTREMELY_POOR(Int.MAX_VALUE);

    companion object {
        fun of(aqi: Int): AqiLevel = entries.first { aqi <= it.upTo }
    }
}
