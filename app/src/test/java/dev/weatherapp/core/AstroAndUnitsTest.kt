package dev.weatherapp.core

import dev.weatherapp.core.astro.MoonCalculator
import dev.weatherapp.core.astro.MoonPhaseName
import dev.weatherapp.core.units.PressureUnit
import dev.weatherapp.core.units.TemperatureUnit
import dev.weatherapp.core.units.Units
import dev.weatherapp.core.units.WindUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class AstroAndUnitsTest {
    private val vilnius = ZoneId.of("Europe/Vilnius")

    @Test
    fun `moon on 6 December 2026 is a thin waning crescent`() {
        val m = MoonCalculator.compute(ZonedDateTime.of(2026, 12, 6, 12, 30, 0, 0, vilnius), 54.687, 25.280)

        assertEquals(0.90, m.phase, 0.03)
        assertEquals(0.10, m.illumination, 0.04)
        assertEquals(MoonPhaseName.WANING_CRESCENT, m.name)
        assertTrue("new moon ${m.nextNewMoon}", m.nextNewMoon in LocalDate.of(2026, 12, 8)..LocalDate.of(2026, 12, 10))
        assertTrue("full moon ${m.nextFullMoon}", m.nextFullMoon in LocalDate.of(2026, 12, 22)..LocalDate.of(2026, 12, 26))
    }

    @Test
    fun `phase names cover the cycle`() {
        assertEquals(MoonPhaseName.NEW, MoonCalculator.nameOf(0.0))
        assertEquals(MoonPhaseName.NEW, MoonCalculator.nameOf(0.99))
        assertEquals(MoonPhaseName.WAXING_CRESCENT, MoonCalculator.nameOf(0.12))
        assertEquals(MoonPhaseName.FIRST_QUARTER, MoonCalculator.nameOf(0.25))
        assertEquals(MoonPhaseName.WAXING_GIBBOUS, MoonCalculator.nameOf(0.4))
        assertEquals(MoonPhaseName.FULL, MoonCalculator.nameOf(0.5))
        assertEquals(MoonPhaseName.WANING_GIBBOUS, MoonCalculator.nameOf(0.6))
        assertEquals(MoonPhaseName.LAST_QUARTER, MoonCalculator.nameOf(0.75))
        assertEquals(MoonPhaseName.WANING_CRESCENT, MoonCalculator.nameOf(0.9))
    }

    @Test
    fun `unit conversions`() {
        assertEquals(37.4, Units.temperature(3.0, TemperatureUnit.FAHRENHEIT), 0.001)
        assertEquals(3.33, Units.wind(12.0, WindUnit.MS), 0.01)
        assertEquals(7.46, Units.wind(12.0, WindUnit.MPH), 0.01)
        assertEquals(775.6, Units.pressure(1034.0, PressureUnit.MMHG), 0.1)
    }

    @Test
    fun `temperature formatting uses a real minus and never shows minus zero`() {
        assertEquals("3°", Units.formatTemperature(2.8, TemperatureUnit.CELSIUS))
        assertEquals("−1°", Units.formatTemperature(-0.8, TemperatureUnit.CELSIUS))
        assertEquals("0°", Units.formatTemperature(-0.4, TemperatureUnit.CELSIUS))
        assertEquals("—", Units.formatTemperature(Double.NaN, TemperatureUnit.CELSIUS))
    }

    @Test
    fun `compass points`() {
        assertEquals(0, Units.compassIndex(0))
        assertEquals(0, Units.compassIndex(359))
        assertEquals(10, Units.compassIndex(225)) // SW
        assertEquals(11, Units.compassIndex(238)) // WSW: 236.25°..258.75°
        assertEquals(4, Units.compassIndex(90))
    }
}
