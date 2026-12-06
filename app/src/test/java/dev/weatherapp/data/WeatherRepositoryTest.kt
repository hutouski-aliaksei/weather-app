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

    @Test
    fun `town near a position is the largest populated place, not an airport`() = runTest {
        val geo = Fixtures.text("open-meteo-geocoding-vilni-ru.json")
        val engine = MockEngine { respond(geo, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
        val repo = WeatherRepository(OpenMeteoClient(engine), ForecastCache(tmp.root), now = { now })
        val town = repo.townNear("Vilni", 54.636, 25.288, "ru") // a fix near the airport
        assertEquals("Вильнюс", town?.name)
        assertEquals(null, repo.townNear("Vilni", 56.95, 24.1, "ru")) // nothing within 30 km of Riga
    }

    @Test
    fun `search shows look-alike results once`() = runTest {
        val body = """{"results":[
            {"id":1,"name":"Каунас","latitude":54.90,"longitude":23.90,"country":"Литва","admin1":"Каунасский уезд","feature_code":"PPLA"},
            {"id":2,"name":"Каунас","latitude":54.89,"longitude":23.92,"country":"Литва","admin1":"Каунасский уезд","feature_code":"ADM2"},
            {"id":3,"name":"Каунас","latitude":56.0,"longitude":27.0,"country":"Латвия","admin1":"Лудза","feature_code":"PPL"}]}"""
        val engine = MockEngine { respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
        val found = WeatherRepository(OpenMeteoClient(engine), ForecastCache(tmp.root), now = { now }).search("Каунас", "ru")
        assertEquals(listOf("geo:1", "geo:3"), found.map { it.id })
    }

    @Test
    fun `Belarusian UI searches in Belarusian first, then in Russian`() = runTest {
        val asked = mutableListOf<String?>()
        val engine = MockEngine { request ->
            val lang = request.url.parameters["language"]
            asked += lang
            // Like Open-Meteo: the Russian name is only matched in Russian.
            val body = if (lang == "ru") """{"results":[{"id":1,"name":"Вильнюс","latitude":54.69,"longitude":25.28,"country":"Литва","admin1":"Вильнюсский уезд","feature_code":"PPLC"}]}""" else "{}"
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val found = WeatherRepository(OpenMeteoClient(engine), ForecastCache(tmp.root), now = { now }).search("Вильнюс", "be")
        assertEquals(listOf("be", "ru"), asked)
        assertEquals("ru", found.single().language) // re-localized to Belarusian later, like a bookmark
    }

    @Test
    fun `search languages follow the script and the UI`() {
        val client = OpenMeteoClient(engine)
        assertEquals(listOf("be", "ru"), client.searchLanguages("Магілёў", "be"))
        assertEquals(listOf("ru", "be"), client.searchLanguages("Магілёў", "ru"))
        assertEquals(listOf("ru", "be"), client.searchLanguages("Каунас", "en"))
        assertEquals(listOf("be"), client.searchLanguages("Kaunas", "be"))
    }
}
