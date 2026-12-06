package dev.weatherapp.data.remote

import dev.weatherapp.Fixtures
import dev.weatherapp.core.model.AqiLevel
import dev.weatherapp.core.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class ForecastMapperTest {
    private val fetchedAt = Instant.parse("2026-12-06T10:30:00Z")

    @Test
    fun `maps current weather from the saved Vilnius response`() {
        val f = ForecastMapper.map(Fixtures.vilnius, Fixtures.forecast(), null, fetchedAt)

        assertEquals("Europe/Vilnius", f.zone.id)
        assertEquals(LocalDateTime.of(2026, 12, 6, 12, 30), f.current.time)
        assertEquals(2.8, f.current.temperatureC, 0.001)
        assertEquals(-0.8, f.current.feelsLikeC, 0.001)
        assertEquals(89, f.current.humidityPct)
        assertEquals(1034.0, f.current.pressureHpa, 0.001)
        assertEquals(3, f.current.weatherCode)
        assertEquals(WeatherCondition.OVERCAST, f.current.condition) // code 3 at 100 % cloud
        assertTrue(f.current.isDay)
        assertNull(f.air)
    }

    @Test
    fun `hourly starts at the current hour and covers a day`() {
        val f = ForecastMapper.map(Fixtures.vilnius, Fixtures.forecast(), null, fetchedAt)

        assertEquals(LocalDateTime.of(2026, 12, 6, 12, 0), f.hourly.first().time)
        assertTrue(f.hourly.size >= 24)
        val eight = f.hourly.first { it.time.hour == 20 }
        assertEquals(92, eight.precipitationProbabilityPct)
        assertEquals(WeatherCondition.DRIZZLE, eight.condition)
    }

    @Test
    fun `a saved forecast read later starts at the hour and day it is shown`() {
        // Downloaded at 12:30 Vilnius time, shown offline at 00:10 the next night.
        val f = ForecastMapper.map(Fixtures.vilnius, Fixtures.forecast(), null, fetchedAt, Instant.parse("2026-12-06T22:10:00Z"))

        assertEquals(LocalDateTime.of(2026, 12, 7, 0, 0), f.hourly.first().time)
        assertEquals(LocalDate.of(2026, 12, 7), f.daily.first().date)
        assertEquals(LocalDate.of(2026, 12, 6), f.yesterday?.date)
    }

    @Test
    fun `daily covers 14 days from today and keeps yesterday separately`() {
        val f = ForecastMapper.map(Fixtures.vilnius, Fixtures.forecast(), null, fetchedAt)

        assertEquals(14, f.daily.size)
        assertEquals(LocalDate.of(2026, 12, 6), f.daily.first().date)
        assertEquals(LocalDate.of(2026, 12, 19), f.daily.last().date)
        assertEquals(LocalDate.of(2026, 12, 5), f.yesterday?.date)
        assertEquals(LocalDateTime.of(2026, 12, 6, 8, 25), f.daily.first().sunrise)
        assertEquals(LocalDateTime.of(2026, 12, 6, 15, 54), f.daily.first().sunset)
        assertEquals(8, f.nextQuarters.size)
    }

    @Test
    fun `maps air quality and pollen`() {
        val f = ForecastMapper.map(Fixtures.vilnius, Fixtures.forecast(), Fixtures.air(), fetchedAt)

        val air = assertNotNull(f.air).let { f.air!! }
        assertEquals(24, air.europeanAqi)
        assertEquals(AqiLevel.FAIR, air.level)
        assertEquals(6.8, air.pm25!!, 0.001)
        assertFalse(air.pollen.hasAny) // December
    }

    @Test
    fun `geocoding result becomes a place`() {
        val first = Fixtures.geocoding().results.first()
        val place = ForecastMapper.toPlace(first)

        assertEquals("Вильнюс", place.name)
        assertEquals("Литва", place.country)
        assertTrue(place.id.startsWith("geo:"))
        assertEquals(54.68, place.latitude, 0.01)
    }
}
