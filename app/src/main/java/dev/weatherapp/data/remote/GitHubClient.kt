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
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ReleaseDto(
    @SerialName("tag_name") val tag: String,
    @SerialName("html_url") val page: String,
    val assets: List<AssetDto> = emptyList(),
    val draft: Boolean = false,
    val prerelease: Boolean = false,
)

@Serializable
data class AssetDto(val name: String, @SerialName("browser_download_url") val url: String)

/** Reads the latest release of a public GitHub repository. No token: 60 requests an hour per phone is plenty. */
class GitHubClient(engine: HttpClientEngine = OkHttp.create(), userAgent: String = "WeatherApp") {
    private val http = HttpClient(engine) {
        install(ContentNegotiation) { json(OpenMeteoClient.JSON) }
        install(HttpTimeout) { requestTimeoutMillis = 20_000 }
        defaultRequest {
            headers.append(HttpHeaders.UserAgent, userAgent)
            headers.append(HttpHeaders.Accept, "application/vnd.github+json")
        }
        expectSuccess = false
    }

    /** The latest published release of [repo] ("owner/name"); null when there is none yet. */
    suspend fun latestRelease(repo: String): ReleaseDto? {
        val r = http.get("https://api.github.com/repos/$repo/releases/latest")
        if (r.status == HttpStatusCode.NotFound) return null
        if (!r.status.isSuccess()) throw ApiException(r.status.value)
        return r.body()
    }
}
