package dev.weatherapp.data.remote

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

@Serializable
data class WeatherMapsDto(val host: String, val radar: RadarDto)

@Serializable
data class RadarDto(val past: List<RadarFrameDto> = emptyList(), val nowcast: List<RadarFrameDto> = emptyList())

@Serializable
data class RadarFrameDto(val time: Long, val path: String)

/** One radar picture: when it was taken and the URL template of its map tiles. */
data class RadarFrame(val time: Instant, val tileUrl: String)

/**
 * RainViewer's public Weather Maps API (no key). Frames cover the past two hours in 10-minute
 * steps; tiles exist up to zoom 7, the map stretches them beyond that.
 */
class RainViewerClient(engine: HttpClientEngine = OkHttp.create(), userAgent: String = "WeatherApp") {
    private val http = HttpClient(engine) {
        install(ContentNegotiation) { json(OpenMeteoClient.JSON) }
        install(HttpTimeout) { requestTimeoutMillis = 15_000 }
        defaultRequest { headers.append(HttpHeaders.UserAgent, userAgent) }
        expectSuccess = false
    }

    suspend fun frames(): List<RadarFrame> {
        val response = http.get("https://api.rainviewer.com/public/weather-maps.json")
        if (!response.status.isSuccess()) throw ApiException(response.status.value)
        return framesOf(response.body())
    }

    companion object {
        const val MAX_ZOOM = 7

        /** Colour scheme 2 ("Universal Blue": light blue → blue → yellow → red), smoothed, snow drawn like rain. */
        fun tileUrl(host: String, path: String) = "$host$path/256/{z}/{x}/{y}/2/1_0.png"

        fun framesOf(dto: WeatherMapsDto): List<RadarFrame> =
            (dto.radar.past + dto.radar.nowcast).sortedBy { it.time }.map { RadarFrame(Instant.ofEpochSecond(it.time), tileUrl(dto.host, it.path)) }
    }
}
