package dev.weatherapp.data

import dev.weatherapp.data.remote.GitHubClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test
    fun `newer versions compare by number, not by text`() {
        assertTrue(Versions.isNewer("v1.0.1", "1.0.0"))
        assertTrue(Versions.isNewer("1.10.0", "1.9.3"))
        assertTrue(Versions.isNewer("2.0", "1.9.9"))
        assertFalse(Versions.isNewer("v1.0.0", "1.0.0-debug")) // the debug suffix is ignored
        assertFalse(Versions.isNewer("1.0.0", "1.0.1"))
        assertFalse(Versions.isNewer("1.0", "1.0.0"))
        assertEquals("1.2.0", Versions.clean("v1.2.0"))
    }

    @Test
    fun `reads the latest release and its APK link`() = runTest {
        val body = """{"tag_name":"v1.0.1","html_url":"https://github.com/o/r/releases/tag/v1.0.1","draft":false,"prerelease":false,
            "assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt"},{"name":"weather-1.0.1.apk","browser_download_url":"https://x/weather-1.0.1.apk"}]}"""
        val engine = MockEngine { request ->
            assertEquals("/repos/o/r/releases/latest", request.url.encodedPath)
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val r = GitHubClient(engine).latestRelease("o/r")!!
        assertEquals("v1.0.1", r.tag)
        assertEquals("https://x/weather-1.0.1.apk", r.assets.first { it.name.endsWith(".apk") }.url)
    }

    @Test
    fun `no releases yet is not an error`() = runTest {
        val engine = MockEngine { respond("""{"message":"Not Found"}""", HttpStatusCode.NotFound, headersOf(HttpHeaders.ContentType, "application/json")) }
        assertNull(GitHubClient(engine).latestRelease("o/r"))
    }
}
