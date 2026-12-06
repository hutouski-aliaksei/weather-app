package dev.weatherapp.core.alerts

import dev.weatherapp.Fixtures
import dev.weatherapp.core.model.AirQuality
import dev.weatherapp.core.model.HourWeather
import dev.weatherapp.core.model.Pollen
import dev.weatherapp.core.model.QuarterWeather
import dev.weatherapp.core.model.WeatherCondition
import dev.weatherapp.core.model.WeatherCondition.*
import dev.weatherapp.data.remote.ForecastMapper
import dev.weatherapp.data.remote.MeteoAlarmClient
import dev.weatherapp.data.remote.MeteoAlarmFeedDto
import dev.weatherapp.data.remote.OpenMeteoClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

class AlertRulesTest {
    private val t0 = LocalDateTime.of(2026, 12, 6, 18, 0)

    private fun hour(i: Int, p: Int = 0, c: WeatherCondition = OVERCAST, t: Double = 5.0, feels: Double = t, gust: Double = 15.0, uv: Double = 0.0, mm: Double = 0.0) =
        HourWeather(t0.plusHours(i.toLong()), t, 3, c, p, mm, 10.0, gust, 240, 80, uv, false, feels)

    private fun air(aqi: Int) = AirQuality(t0, aqi, null, null, null, null, null, null, Pollen(null, null, null, null, null))

    @Test
    fun `walk thresholds`() {
        assertEquals(WalkLevel.GOOD, AlertRules.judge(hour(0, p = 10, feels = 2.0), air(25)).first)
        assertEquals(WalkLevel.OK to listOf(WalkReason.RAIN), AlertRules.judge(hour(0, p = 45), null))
        assertEquals(WalkLevel.OK to listOf(WalkReason.COLD), AlertRules.judge(hour(0, feels = -8.0), null))
        assertEquals(WalkLevel.OK to listOf(WalkReason.AIR), AlertRules.judge(hour(0), air(55)))
        assertEquals(WalkLevel.BAD, AlertRules.judge(hour(0, p = 90, c = RAIN), null).first)
        assertEquals(WalkLevel.BAD, AlertRules.judge(hour(0, c = THUNDER), null).first)
        assertEquals(WalkLevel.BAD, AlertRules.judge(hour(0, gust = 58.0), null).first)
        assertEquals(WalkLevel.BAD, AlertRules.judge(hour(0, feels = -16.0), null).first)
        assertEquals(WalkLevel.BAD, AlertRules.judge(hour(0, uv = 8.5), null).first)
    }

    @Test
    fun `a bad hour suggests the first good one the same day`() {
        val hours = listOf(hour(0, p = 90, c = RAIN), hour(1, p = 70, c = RAIN), hour(2, p = 10), hour(3, p = 5))
        val v = AlertRules.walk(hours, 0, null)!!
        assertEquals(WalkLevel.BAD, v.level)
        assertEquals(t0.plusHours(2), v.betterHour?.time)
        // Nothing good before midnight: no suggestion.
        val late = (0..6).map { hour(it, p = 90, c = RAIN) }
        assertNull(AlertRules.walk(late, 0, null)!!.betterHour)
    }

    @Test
    fun `rain soon only when it is dry now and wet within two hours`() {
        val f = ForecastMapper.map(Fixtures.vilnius, Fixtures.forecast(), null, Instant.parse("2026-12-06T10:30:00Z"))
        val dry = f.copy(
            current = f.current.copy(time = t0, condition = OVERCAST, precipitationMm = 0.0),
            hourly = listOf(hour(0), hour(1), hour(2, p = 80, c = RAIN)),
            nextQuarters = listOf(QuarterWeather(t0.plusMinutes(15), 0.0, 3), QuarterWeather(t0.plusMinutes(45), 0.3, 61)),
        )
        assertEquals(RainSoon(OVERCAST.let { RAIN }, t0.plusMinutes(45)), AlertRules.rainSoon(dry))
        assertNull(AlertRules.rainSoon(dry.copy(current = dry.current.copy(condition = RAIN))))
        assertNull(AlertRules.rainSoon(dry.copy(hourly = listOf(hour(0), hour(1), hour(2)), nextQuarters = emptyList())))
    }

    @Test
    fun `changes in the next day`() {
        val f = ForecastMapper.map(Fixtures.vilnius, Fixtures.forecast(), null, Instant.parse("2026-12-06T10:30:00Z"))
        val today = f.daily[0].copy(maxC = 6.0)
        val tomorrow = f.daily[1].copy(maxC = -2.0)
        val g = f.copy(daily = listOf(today, tomorrow), hourly = listOf(hour(0), hour(5, gust = 64.0), hour(8, c = SNOW)))
        val changes = AlertRules.changes(g)
        assertTrue(changes.any { it is WeatherChange.ColdSnap })
        assertTrue(changes.any { it is WeatherChange.StrongWind && it.gustKmh == 64.0 })
        assertTrue(changes.any { it is WeatherChange.Snow && it.from == t0.plusHours(8) })
    }

    @Test
    fun `meteoalarm sample - county by position and active yellow warnings`() {
        assertEquals("LT010", MeteoAlarmClient.lithuanianCounty(54.69, 25.28)) // Vilnius
        assertEquals("LT003", MeteoAlarmClient.lithuanianCounty(55.71, 21.13)) // Klaipėda
        assertNull(MeteoAlarmClient.lithuanianCounty(56.95, 24.1)) // Riga
        val feed: MeteoAlarmFeedDto = OpenMeteoClient.JSON.decodeFromString(Fixtures.text("meteoalarm-lithuania.json"))
        val w = MeteoAlarmClient.warningsFor(feed, "LT010", Instant.parse("2026-12-02T12:00:00Z"))
        assertTrue(w.isNotEmpty())
        assertTrue(w.all { it.level >= 2 && it.expires > Instant.parse("2026-12-02T12:00:00Z") })
        assertEquals(w.size, w.map { it.type }.distinct().size) // one per kind of weather
        assertTrue(MeteoAlarmClient.warningsFor(feed, "LT010", Instant.parse("2027-01-01T00:00:00Z")).isEmpty())
    }
}
