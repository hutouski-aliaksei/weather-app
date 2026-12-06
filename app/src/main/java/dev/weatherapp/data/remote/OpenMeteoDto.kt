package dev.weatherapp.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Wire formats of Open-Meteo responses (docs/DATA_SOURCES.md). Series are parallel arrays;
// any value may be null when a model has no data for that time.

@Serializable
data class ForecastDto(
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    @SerialName("utc_offset_seconds") val utcOffsetSeconds: Int = 0,
    val current: CurrentDto,
    val hourly: HourlyDto,
    val daily: DailyDto,
    @SerialName("minutely_15") val minutely15: Minutely15Dto? = null,
)

@Serializable
data class CurrentDto(
    val time: String,
    @SerialName("temperature_2m") val temperature: Double? = null,
    @SerialName("relative_humidity_2m") val humidity: Int? = null,
    @SerialName("apparent_temperature") val apparentTemperature: Double? = null,
    @SerialName("is_day") val isDay: Int? = null,
    val precipitation: Double? = null,
    @SerialName("weather_code") val weatherCode: Int? = null,
    @SerialName("cloud_cover") val cloudCover: Int? = null,
    @SerialName("pressure_msl") val pressureMsl: Double? = null,
    @SerialName("wind_speed_10m") val windSpeed: Double? = null,
    @SerialName("wind_direction_10m") val windDirection: Int? = null,
    @SerialName("wind_gusts_10m") val windGusts: Double? = null,
    val visibility: Double? = null,
    @SerialName("dew_point_2m") val dewPoint: Double? = null,
    @SerialName("uv_index") val uvIndex: Double? = null,
)

@Serializable
data class HourlyDto(
    val time: List<String>,
    @SerialName("temperature_2m") val temperature: List<Double?>,
    @SerialName("weather_code") val weatherCode: List<Int?>,
    @SerialName("precipitation_probability") val precipitationProbability: List<Int?>,
    val precipitation: List<Double?>,
    @SerialName("wind_speed_10m") val windSpeed: List<Double?>,
    @SerialName("wind_direction_10m") val windDirection: List<Int?>,
    @SerialName("wind_gusts_10m") val windGusts: List<Double?>,
    @SerialName("relative_humidity_2m") val humidity: List<Int?>,
    @SerialName("uv_index") val uvIndex: List<Double?>,
    @SerialName("is_day") val isDay: List<Int?>,
    /** Added in stage 3.8 (walk notification); empty in forecasts saved before. */
    @SerialName("apparent_temperature") val apparentTemperature: List<Double?> = emptyList(),
)

@Serializable
data class DailyDto(
    val time: List<String>,
    @SerialName("weather_code") val weatherCode: List<Int?>,
    @SerialName("temperature_2m_max") val temperatureMax: List<Double?>,
    @SerialName("temperature_2m_min") val temperatureMin: List<Double?>,
    @SerialName("precipitation_probability_max") val precipitationProbabilityMax: List<Int?>,
    @SerialName("precipitation_sum") val precipitationSum: List<Double?>,
    @SerialName("uv_index_max") val uvIndexMax: List<Double?>,
    val sunrise: List<String?>,
    val sunset: List<String?>,
    @SerialName("daylight_duration") val daylightDuration: List<Double?>,
    @SerialName("wind_speed_10m_max") val windSpeedMax: List<Double?>,
    @SerialName("wind_gusts_10m_max") val windGustsMax: List<Double?>,
    @SerialName("wind_direction_10m_dominant") val windDirectionDominant: List<Int?>,
)

@Serializable
data class Minutely15Dto(
    val time: List<String>,
    val precipitation: List<Double?>,
    @SerialName("weather_code") val weatherCode: List<Int?>,
)

@Serializable
data class AirQualityDto(
    val current: AirCurrentDto? = null,
)

@Serializable
data class AirCurrentDto(
    val time: String,
    @SerialName("european_aqi") val europeanAqi: Int? = null,
    @SerialName("pm2_5") val pm25: Double? = null,
    val pm10: Double? = null,
    @SerialName("nitrogen_dioxide") val no2: Double? = null,
    val ozone: Double? = null,
    @SerialName("sulphur_dioxide") val so2: Double? = null,
    @SerialName("carbon_monoxide") val co: Double? = null,
    @SerialName("alder_pollen") val alderPollen: Double? = null,
    @SerialName("birch_pollen") val birchPollen: Double? = null,
    @SerialName("grass_pollen") val grassPollen: Double? = null,
    @SerialName("mugwort_pollen") val mugwortPollen: Double? = null,
    @SerialName("ragweed_pollen") val ragweedPollen: Double? = null,
)

@Serializable
data class GeocodingDto(
    val results: List<GeoResultDto> = emptyList(),
)

@Serializable
data class GeoResultDto(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    @SerialName("country_code") val countryCode: String? = null,
    val admin1: String? = null,
    /** GeoNames class: PPL… for towns and cities, AIRP for airports and so on. */
    @SerialName("feature_code") val featureCode: String? = null,
    val timezone: String? = null,
    val population: Long? = null,
)
