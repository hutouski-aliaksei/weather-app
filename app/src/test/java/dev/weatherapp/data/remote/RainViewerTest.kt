package dev.weatherapp.data.remote

import dev.weatherapp.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class RainViewerTest {
    private val dto: WeatherMapsDto = OpenMeteoClient.JSON.decodeFromString(Fixtures.text("rainviewer-weather-maps.json"))

    @Test
    fun `frames are the past two hours in time order with tile templates`() {
        val frames = RainViewerClient.framesOf(dto)
        assertEquals(13, frames.size)
        assertEquals(Duration.ofHours(2), Duration.between(frames.first().time, frames.last().time))
        assertTrue(frames.zipWithNext().all { (a, b) -> a.time < b.time })
        assertEquals("https://tilecache.rainviewer.com/v2/radar/108ee537b3bc/256/{z}/{x}/{y}/2/1_0.png", frames.first().tileUrl)
    }
}
