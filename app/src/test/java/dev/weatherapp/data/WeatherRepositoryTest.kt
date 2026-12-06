package dev.weatherapp.data

import dev.weatherapp.Fixtures
import dev.weatherapp.data.local.ForecastCache
import dev.weatherapp.data.remote.OpenMeteoClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Duration
import java.time.Instant

class WeatherRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private var online = true
    private var requests = 0
    private var now = Instant.parse("2026-12-06T10:30:00Z")

    private val engine = MockEngine { request ->
        requests++
        if (!online) return@MockEngine respondError(HttpStatusCode.ServiceUnavailable)
        val body = if (request.url.host.startsWith("air-quality")) Fixtures.airJson else Fixtures.forecastJson
        respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    private fun repo() = WeatherRepository(OpenMeteoClient(engine), ForecastCache(tmp.root), now = { now })

    @Test
    fun `downloads forecast and air quality, then serves young cache without network`() = runTest {
        val repo = repo()
        val first = repo.load(Fixtures.vilnius) as ForecastResult.Ready
        assertEquals(2.8, first.forecast.current.temperatureC, 0.001)
        assertEquals(24, first.forecast.air?.europeanAqi)
        assertEquals(2, requests)

        now = now.plus(Duration.ofMinutes(10))
        repo.load(Fixtures.vilnius) as ForecastResult.Ready
        assertEquals(2, requests) // still fresh: no network

        repo.load(Fixtures.vilnius, force = true) as ForecastResult.Ready
        assertEquals(4, requests)
    }

    @Test
    fun `offline with a saved forecast returns it as stale`() = runTest {
        val repo = repo()
        repo.load(Fixtures.vilnius)
        online = false
        now = now.plus(Duration.ofHours(2))

        val result = repo.load(Fixtures.vilnius)
        assertTrue(result is ForecastResult.Stale)
        assertEquals(Instant.parse("2026-12-06T10:30:00Z"), (result as ForecastResult.Stale).forecast.fetchedAt)
    }

    @Test
    fun `offline with nothing saved fails`() = runTest {
        online = false
        assertTrue(repo().load(Fixtures.vilnius) is ForecastResult.Failed)
    }

    @Test
    fun `air quality failure does not fail the forecast`() = runTest {
        val engine = MockEngine { request ->
            if (request.url.host.startsWith("air-quality")) respondError(HttpStatusCode.InternalServerError)
            else respond(Fixtures.forecastJson, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val result = WeatherRepository(OpenMeteoClient(engine), ForecastCache(tmp.root), now = { now }).load(Fixtures.vilnius)
        assertTrue(result is ForecastResult.Ready)
        assertEquals(null, (result as ForecastResult.Ready).forecast.air)
    }
}
