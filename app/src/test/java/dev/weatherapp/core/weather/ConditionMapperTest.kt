package dev.weatherapp.core.weather

import dev.weatherapp.core.model.WeatherCondition.*
import org.junit.Assert.assertEquals
import org.junit.Test

class ConditionMapperTest {
    private fun map(code: Int, day: Boolean = true, t: Double? = 10.0, gust: Double? = 10.0, cloud: Int? = null) =
        ConditionMapper.map(code, day, t, gust, cloud)

    @Test
    fun `clear and partly cloudy follow day and night`() {
        assertEquals(CLEAR_DAY, map(0))
        assertEquals(CLEAR_NIGHT, map(0, day = false))
        assertEquals(PARTLY_DAY, map(2))
        assertEquals(PARTLY_NIGHT, map(1, day = false))
    }

    @Test
    fun `code 3 splits by cloud cover`() {
        assertEquals(OVERCAST, map(3, cloud = 100))
        assertEquals(OVERCAST, map(3, cloud = null))
        assertEquals(CLOUDY, map(3, cloud = 70))
    }

    @Test
    fun `every documented WMO code has a state`() {
        val expected = mapOf(
            45 to FOG, 48 to RIME_FOG, 51 to DRIZZLE, 55 to DRIZZLE, 56 to FREEZING_DRIZZLE, 57 to FREEZING_DRIZZLE,
            61 to RAIN, 63 to RAIN, 80 to RAIN, 81 to RAIN, 65 to HEAVY_RAIN, 82 to HEAVY_RAIN,
            66 to FREEZING_RAIN, 67 to FREEZING_RAIN, 71 to SNOW, 73 to SNOW, 85 to SNOW, 75 to HEAVY_SNOW,
            86 to HEAVY_SNOW, 77 to SNOW_GRAINS, 95 to THUNDER, 96 to THUNDER_HAIL, 99 to THUNDER_HAIL,
        )
        expected.forEach { (code, state) -> assertEquals("code $code", state, map(code, t = -5.0)) }
    }

    @Test
    fun `rain or snow near zero is sleet`() {
        assertEquals(SLEET, map(61, t = 1.0))
        assertEquals(SLEET, map(73, t = -1.0))
        assertEquals(SLEET, map(65, t = 2.0))
        assertEquals(RAIN, map(61, t = 2.1))
        assertEquals(SNOW, map(71, t = -1.1))
        assertEquals(DRIZZLE, map(51, t = 1.0)) // drizzle stays drizzle
        assertEquals(FREEZING_RAIN, map(66, t = 0.0))
    }

    @Test
    fun `snow with strong gusts is a blizzard even near zero`() {
        assertEquals(BLIZZARD, map(73, t = -6.0, gust = 40.0))
        assertEquals(BLIZZARD, map(75, t = 0.0, gust = 55.0))
        assertEquals(SNOW, map(71, t = -6.0, gust = 39.9))
    }

    @Test
    fun `dry weather with strong gusts is wind`() {
        assertEquals(WIND, map(3, gust = 50.0, cloud = 100))
        assertEquals(WIND, map(0, day = false, gust = 70.0))
        assertEquals(RAIN, map(63, gust = 80.0)) // precipitation wins over wind
    }

    @Test
    fun `unknown code falls back to partly cloudy`() {
        assertEquals(PARTLY_DAY, map(42))
    }

    @Test
    fun `a day is a blizzard or windy only with three such hours`() {
        val d = ConditionMapper::dayCondition
        assertEquals(SNOW, d(SNOW, listOf(SNOW, BLIZZARD, BLIZZARD, SNOW)))
        assertEquals(BLIZZARD, d(SNOW, listOf(BLIZZARD, BLIZZARD, SNOW, BLIZZARD)))
        assertEquals(BLIZZARD, d(SLEET, listOf(BLIZZARD, BLIZZARD, BLIZZARD)))
        assertEquals(OVERCAST, d(OVERCAST, listOf(WIND, WIND, OVERCAST)))
        assertEquals(WIND, d(CLOUDY, listOf(WIND, WIND, WIND)))
        assertEquals(RAIN, d(RAIN, listOf(WIND, WIND, WIND, WIND))) // precipitation wins
    }
}
