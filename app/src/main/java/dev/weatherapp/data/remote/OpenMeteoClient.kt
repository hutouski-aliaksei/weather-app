package dev.weatherapp.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.isSuccess
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** Thin client for the three Open-Meteo APIs the app uses. No key needed (non-commercial use). */
class OpenMeteoClient(engine: HttpClientEngine = OkHttp.create(), userAgent: String = "WeatherApp") {

    private val http = HttpClient(engine) {
        install(ContentNegotiation) { json(JSON) }
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
        }
        defaultRequest { headers.append(HttpHeaders.UserAgent, userAgent) }
        expectSuccess = false
    }

    suspend fun forecast(latitude: Double, longitude: Double): ForecastDto =
        http.get("https://api.open-meteo.com/v1/forecast") {
            coords(latitude, longitude)
            parameter("timezone", "auto")
            parameter("forecast_days", 14)
            parameter("past_days", 1)
            parameter("forecast_minutely_15", 8)
            parameter("current", CURRENT)
            parameter("hourly", HOURLY)
            parameter("daily", DAILY)
            parameter("minutely_15", "precipitation,weather_code")
        }.checked().body()

    suspend fun airQuality(latitude: Double, longitude: Double): AirQualityDto =
        http.get("https://air-quality-api.open-meteo.com/v1/air-quality") {
            coords(latitude, longitude)
            parameter("timezone", "auto")
            parameter("current", AIR)
        }.checked().body()

    /** Searches places by name; names come back in [language]. See [searchLanguages] for which to ask. */
    suspend fun search(query: String, language: String, count: Int = 10): List<GeoResultDto> =
        http.get("https://geocoding-api.open-meteo.com/v1/search") {
            parameter("name", query.trim())
            parameter("count", count)
            parameter("language", language)
            parameter("format", "json")
        }.checked().body<GeocodingDto>().results

    /**
     * Languages to search in, in order, until one finds something. Open-Meteo matches a Cyrillic
     * query only against names in the language asked for: «Вильнюс» with `ru`, «Магілёў» with `be`
     * (checked in stages 1 and 4). Belarusian UI tries Belarusian first, then Russian (people often
     * type the Russian name); any other UI the other way round. Latin script: the UI language.
     */
    fun searchLanguages(query: String, uiLanguage: String): List<String> = when {
        query.none { it in 'Ѐ'..'ӿ' } -> listOf(uiLanguage)
        uiLanguage == "be" -> listOf("be", "ru")
        else -> listOf("ru", "be")
    }

    /** One geocoding entry by its id, with names in [language]. */
    suspend fun place(id: Long, language: String): GeoResultDto =
        http.get("https://geocoding-api.open-meteo.com/v1/get") {
            parameter("id", id)
            parameter("language", language)
            parameter("format", "json")
        }.checked().body()

    private fun io.ktor.client.request.HttpRequestBuilder.coords(lat: Double, lon: Double) {
        parameter("latitude", "%.4f".format(java.util.Locale.ROOT, lat))
        parameter("longitude", "%.4f".format(java.util.Locale.ROOT, lon))
    }

    private fun HttpResponse.checked(): HttpResponse {
        if (!status.isSuccess()) throw ApiException(status.value)
        return this
    }

    companion object {
        val JSON = Json { ignoreUnknownKeys = true; explicitNulls = false }

        private const val CURRENT = "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation," +
            "weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m,visibility,dew_point_2m,uv_index"
        private const val HOURLY = "temperature_2m,apparent_temperature,weather_code,precipitation_probability,precipitation,wind_speed_10m," +
            "wind_direction_10m,wind_gusts_10m,relative_humidity_2m,uv_index,is_day"
        private const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max," +
            "precipitation_sum,uv_index_max,sunrise,sunset,daylight_duration,wind_speed_10m_max,wind_gusts_10m_max," +
            "wind_direction_10m_dominant"
        private const val AIR = "european_aqi,pm2_5,pm10,nitrogen_dioxide,ozone,sulphur_dioxide,carbon_monoxide," +
            "alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,ragweed_pollen"
    }
}

class ApiException(val httpStatus: Int) : Exception("HTTP $httpStatus")
