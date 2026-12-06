package dev.weatherapp.ui.home

import dev.weatherapp.core.model.DayWeather
import dev.weatherapp.core.model.HourWeather
import dev.weatherapp.core.model.WeatherCondition
import dev.weatherapp.core.model.WeatherCondition.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class HomeLogicTest {
    private val t0 = LocalDateTime.of(2026, 12, 6, 16, 0)

    private fun hour(i: Int, p: Int, c: WeatherCondition = OVERCAST, mm: Double = 0.0) = HourWeather(
        t0.plusHours(i.toLong()), 3.0, 3, c, p, mm, 10.0, 20.0, 240, 90, 0.0, false,
    )

    private fun day(max: Double) = DayWeather(
        LocalDate.of(2026, 12, 6), 0.0, max, 3, OVERCAST, 0, 0.0, 0.0, null, null, 0.0, 0.0, 0.0, 0,
    )

    @Test
    fun `dry day says no precipitation`() {
        assertEquals(PrecipOutlook.None, HomeLogic.precipOutlook(List(24) { hour(it, 5) }, nowPrecipitating = false))
    }

    @Test
    fun `later spell names its worst condition, start, end and peak`() {
        val hours = List(24) { i ->
            when (i) {
                2 -> hour(i, 33, DRIZZLE)
                3 -> hour(i, 77, RAIN)
                4 -> hour(i, 100, DRIZZLE)
                5 -> hour(i, 0, DRIZZLE, mm = 0.3) // wet by amount
                else -> hour(i, 0, if (i < 2) DRIZZLE else OVERCAST) // drizzle code at 0 % does not count
            }
        }
        assertEquals(
            PrecipOutlook.Later(RAIN, t0.plusHours(2), t0.plusHours(6), 100),
            HomeLogic.precipOutlook(hours, nowPrecipitating = false),
        )
    }

    @Test
    fun `precipitation now runs until the first dry hour, or past the day`() {
        val stopping = List(24) { i -> hour(i, if (i < 3) 80 else 0, SNOW) }
        assertEquals(PrecipOutlook.Ongoing(SNOW, t0.plusHours(3), 80), HomeLogic.precipOutlook(stopping, nowPrecipitating = true))
        val endless = List(24) { i -> hour(i, 60, RAIN) }
        assertEquals(PrecipOutlook.Ongoing(RAIN, null, 60), HomeLogic.precipOutlook(endless, nowPrecipitating = true))
    }

    @Test
    fun `yesterday comparison rounds the difference of maxima`() {
        assertEquals(0, HomeLogic.warmerThanYesterday(day(3.0), day(3.4)))
        assertEquals(2, HomeLogic.warmerThanYesterday(day(4.6), day(2.4)))
        assertEquals(-3, HomeLogic.warmerThanYesterday(day(-1.0), day(2.0)))
        assertNull(HomeLogic.warmerThanYesterday(day(1.0), null))
    }

    @Test
    fun `sun position and levels`() {
        val rise = t0.withHour(8)
        val set = t0.withHour(16)
        assertEquals(0.5f, HomeLogic.dayProgress(t0.withHour(12), rise, set)!!, 0.001f)
        assertNull(HomeLogic.dayProgress(t0.withHour(17), rise, set))
        assertEquals(UvLevel.LOW, HomeLogic.uvLevel(2.9))
        assertEquals(UvLevel.VERY_HIGH, HomeLogic.uvLevel(8.0))
        assertEquals(PressureLevel.HIGH, HomeLogic.pressureLevel(1032.0))
        assertEquals(VisibilityLevel.EXCELLENT, HomeLogic.visibilityLevel(38_000.0))
        assertEquals(VisibilityLevel.VERY_POOR, HomeLogic.visibilityLevel(400.0))
    }

    @Test
    fun `pollen levels by kind`() {
        assertNull(HomeLogic.pollenLevel(PollenKind.BIRCH, 0.4))
        assertEquals(PollenLevel.LOW, HomeLogic.pollenLevel(PollenKind.BIRCH, 8.0))
        assertEquals(PollenLevel.HIGH, HomeLogic.pollenLevel(PollenKind.BIRCH, 250.0))
        assertEquals(PollenLevel.HIGH, HomeLogic.pollenLevel(PollenKind.GRASS, 45.0)) // grass bands are lower
        assertEquals(PollenLevel.VERY_HIGH, HomeLogic.pollenLevel(PollenKind.RAGWEED, 60.0))
    }
}
