package dev.weatherapp.data.remote

import dev.weatherapp.core.location.Geo
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.OffsetDateTime

@Serializable
data class MeteoAlarmFeedDto(val warnings: List<MeteoAlarmWarningDto> = emptyList())

@Serializable
data class MeteoAlarmWarningDto(val alert: CapAlertDto, val uuid: String? = null)

@Serializable
data class CapAlertDto(val identifier: String, val info: List<CapInfoDto> = emptyList())

@Serializable
data class CapInfoDto(
    val language: String? = null,
    val event: String? = null,
    val headline: String? = null,
    val description: String? = null,
    val onset: String? = null,
    val expires: String? = null,
    val area: List<CapAreaDto> = emptyList(),
    val parameter: List<CapValueDto> = emptyList(),
)

@Serializable
data class CapAreaDto(val areaDesc: String? = null, val geocode: List<CapValueDto> = emptyList())

@Serializable
data class CapValueDto(val valueName: String? = null, val value: String? = null)

/**
 * One official warning for a region. [level]: 2 yellow, 3 orange, 4 red (1 green = none).
 * [type]: MeteoAlarm awareness type (1 wind, 2 snow-ice, 3 thunderstorm, 4 fog, 5 heat, 6 cold,
 * 7 coastal, 8 forest fire, 9 avalanches, 10 rain, 12 flooding, 13 rain-flood).
 */
data class WeatherWarning(
    val id: String,
    val level: Int,
    val type: Int,
    val onset: Instant,
    val expires: Instant,
    val eventEnglish: String?,
)

/**
 * MeteoAlarm (EUMETNET) country feeds. The app covers Lithuania: its county is found from the
 * place's coordinates (nearest county seat), since the feed has region codes but no shapes.
 */
class MeteoAlarmClient(engine: HttpClientEngine = OkHttp.create(), userAgent: String = "WeatherApp") {
    private val http = HttpClient(engine) {
        install(ContentNegotiation) { json(OpenMeteoClient.JSON) }
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
        defaultRequest { headers.append(HttpHeaders.UserAgent, userAgent) }
        expectSuccess = false
    }

    suspend fun lithuania(): MeteoAlarmFeedDto {
        val r = http.get("https://feeds.meteoalarm.org/api/v1/warnings/feeds-lithuania")
        if (!r.status.isSuccess()) throw ApiException(r.status.value)
        return r.body()
    }

    companion object {
        /** County seats and the feed's EMMA_ID codes. */
        private val COUNTIES = listOf(
            Triple("LT001", 54.396, 24.045), // Alytus
            Triple("LT002", 54.898, 23.904), // Kaunas
            Triple("LT003", 55.703, 21.144), // Klaipėda
            Triple("LT004", 54.559, 23.354), // Marijampolė
            Triple("LT005", 55.735, 24.357), // Panevėžys
            Triple("LT006", 55.934, 23.314), // Šiauliai
            Triple("LT007", 55.252, 22.290), // Tauragė
            Triple("LT008", 55.981, 22.248), // Telšiai
            Triple("LT009", 55.497, 25.600), // Utena
            Triple("LT010", 54.687, 25.280), // Vilnius
        )

        /** The Lithuanian county of a position, or null outside Lithuania (no warnings shown there). */
        fun lithuanianCounty(lat: Double, lon: Double): String? {
            if (lat !in 53.85..56.48 || lon !in 20.9..26.9) return null
            val (code, d) = COUNTIES.map { it.first to Geo.distanceKm(lat, lon, it.second, it.third) }.minBy { it.second }
            return code.takeIf { d < 110 }
        }

        /**
         * Warnings in force or announced for [county] at [now]: yellow and above, not yet expired,
         * the highest level per kind of weather.
         */
        fun warningsFor(feed: MeteoAlarmFeedDto, county: String, now: Instant): List<WeatherWarning> =
            feed.warnings.mapNotNull { w ->
                val info = w.alert.info
                val any = info.firstOrNull() ?: return@mapNotNull null
                val areas = info.flatMap { it.area }.flatMap { it.geocode }.filter { it.valueName == "EMMA_ID" }.mapNotNull { it.value }
                if (county !in areas) return@mapNotNull null
                val params = any.parameter.associate { it.valueName to it.value }
                val level = params["awareness_level"]?.substringBefore(';')?.trim()?.toIntOrNull() ?: return@mapNotNull null
                val type = params["awareness_type"]?.substringBefore(';')?.trim()?.toIntOrNull() ?: return@mapNotNull null
                val expires = any.expires?.let(::instant) ?: return@mapNotNull null
                if (level < 2 || expires <= now) return@mapNotNull null
                WeatherWarning(
                    id = w.alert.identifier, level = level, type = type,
                    onset = any.onset?.let(::instant) ?: now, expires = expires,
                    eventEnglish = info.firstOrNull { it.language?.startsWith("en") == true }?.event,
                )
            }.groupBy { it.type }.map { (_, same) -> same.maxWith(compareBy({ it.level }, { it.expires })) }
                .sortedWith(compareByDescending<WeatherWarning> { it.level }.thenBy { it.onset })

        private fun instant(s: String): Instant? = runCatching { OffsetDateTime.parse(s).toInstant() }.getOrNull()
    }
}
