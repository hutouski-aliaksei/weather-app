package dev.weatherapp.data.remote

import dev.weatherapp.core.model.AirQuality
import dev.weatherapp.core.model.CurrentWeather
import dev.weatherapp.core.model.DayWeather
import dev.weatherapp.core.model.Forecast
import dev.weatherapp.core.model.HourWeather
import dev.weatherapp.core.model.Place
import dev.weatherapp.core.model.Pollen
import dev.weatherapp.core.model.QuarterWeather
import dev.weatherapp.core.weather.ConditionMapper
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Converts Open-Meteo responses into the app's model. Pure, so it is unit-tested on saved samples. */
object ForecastMapper {

    /**
     * [now]: when the forecast is shown. A saved forecast read later (no network) starts at
     * the hour and the day of [now], not of the download, so passed hours are not shown.
     */
    fun map(place: Place, dto: ForecastDto, air: AirQualityDto?, fetchedAt: Instant, now: Instant = fetchedAt): Forecast {
        val zone = runCatching { ZoneId.of(dto.timezone) }.getOrDefault(ZoneId.of("UTC"))
        val current = mapCurrent(dto.current)
        val currentHour = maxOf(current.time, LocalDateTime.ofInstant(now, zone)).truncatedTo(ChronoUnit.HOURS)

        val hours = dto.hourly.time.indices.map { i -> mapHour(dto.hourly, i) }
        val hourly = hours.filter { !it.time.isBefore(currentHour) }

        val today = currentHour.toLocalDate()
        val hoursByDate = hours.groupBy { it.time.toLocalDate() }
        val days = dto.daily.time.indices.map { i ->
            val day = mapDay(dto.daily, i)
            day.copy(condition = ConditionMapper.dayCondition(day.condition, hoursByDate[day.date].orEmpty().map { it.condition }))
        }

        val quarters = dto.minutely15?.let { m ->
            m.time.indices.map { i ->
                QuarterWeather(LocalDateTime.parse(m.time[i]), m.precipitation[i] ?: 0.0, m.weatherCode[i] ?: 0)
            }
        }.orEmpty()

        return Forecast(
            place = place,
            zone = zone,
            fetchedAt = fetchedAt,
            current = current,
            hourly = hourly,
            daily = days.filter { !it.date.isBefore(today) }.take(14),
            yesterday = days.firstOrNull { it.date == today.minusDays(1) },
            nextQuarters = quarters,
            air = air?.current?.let(::mapAir),
        )
    }

    private fun mapCurrent(c: CurrentDto): CurrentWeather {
        val isDay = (c.isDay ?: 1) == 1
        val code = c.weatherCode ?: 0
        return CurrentWeather(
            time = LocalDateTime.parse(c.time),
            temperatureC = c.temperature ?: Double.NaN,
            feelsLikeC = c.apparentTemperature ?: c.temperature ?: Double.NaN,
            humidityPct = c.humidity ?: 0,
            dewPointC = c.dewPoint ?: Double.NaN,
            pressureHpa = c.pressureMsl ?: Double.NaN,
            cloudCoverPct = c.cloudCover ?: 0,
            visibilityM = c.visibility ?: Double.NaN,
            windKmh = c.windSpeed ?: 0.0,
            gustKmh = c.windGusts ?: 0.0,
            windDirectionDeg = c.windDirection ?: 0,
            precipitationMm = c.precipitation ?: 0.0,
            uvIndex = c.uvIndex ?: 0.0,
            isDay = isDay,
            weatherCode = code,
            condition = ConditionMapper.map(code, isDay, c.temperature, c.windGusts, c.cloudCover),
        )
    }

    private fun mapHour(h: HourlyDto, i: Int): HourWeather {
        val isDay = (h.isDay.getOrNull(i) ?: 1) == 1
        val code = h.weatherCode.getOrNull(i) ?: 0
        val temp = h.temperature.getOrNull(i)
        val gust = h.windGusts.getOrNull(i)
        return HourWeather(
            time = LocalDateTime.parse(h.time[i]),
            temperatureC = temp ?: Double.NaN,
            weatherCode = code,
            condition = ConditionMapper.map(code, isDay, temp, gust),
            precipitationProbabilityPct = h.precipitationProbability.getOrNull(i) ?: 0,
            precipitationMm = h.precipitation.getOrNull(i) ?: 0.0,
            windKmh = h.windSpeed.getOrNull(i) ?: 0.0,
            gustKmh = gust ?: 0.0,
            windDirectionDeg = h.windDirection.getOrNull(i) ?: 0,
            humidityPct = h.humidity.getOrNull(i) ?: 0,
            uvIndex = h.uvIndex.getOrNull(i) ?: 0.0,
            isDay = isDay,
            feelsLikeC = h.apparentTemperature.getOrNull(i) ?: temp ?: Double.NaN,
        )
    }

    private fun mapDay(d: DailyDto, i: Int): DayWeather {
        val code = d.weatherCode.getOrNull(i) ?: 0
        val max = d.temperatureMax.getOrNull(i) ?: Double.NaN
        val min = d.temperatureMin.getOrNull(i) ?: Double.NaN
        // Day icons use daytime variants; sleet is judged by the day's mean temperature.
        // No gust here: the day's maximum gust may come hours away from the snow, so blizzard
        // and strong wind for a day are decided from its hours in ConditionMapper.dayCondition.
        val mean = if (max.isNaN() || min.isNaN()) null else (max + min) / 2
        return DayWeather(
            date = LocalDate.parse(d.time[i]),
            minC = min,
            maxC = max,
            weatherCode = code,
            condition = ConditionMapper.map(code, true, mean, gustKmh = null),
            precipitationProbabilityPct = d.precipitationProbabilityMax.getOrNull(i) ?: 0,
            precipitationSumMm = d.precipitationSum.getOrNull(i) ?: 0.0,
            uvIndexMax = d.uvIndexMax.getOrNull(i) ?: 0.0,
            sunrise = d.sunrise.getOrNull(i)?.let(LocalDateTime::parse),
            sunset = d.sunset.getOrNull(i)?.let(LocalDateTime::parse),
            daylightSeconds = d.daylightDuration.getOrNull(i) ?: 0.0,
            windMaxKmh = d.windSpeedMax.getOrNull(i) ?: 0.0,
            gustMaxKmh = d.windGustsMax.getOrNull(i) ?: 0.0,
            windDirectionDeg = d.windDirectionDominant.getOrNull(i) ?: 0,
        )
    }

    private fun mapAir(a: AirCurrentDto) = AirQuality(
        time = LocalDateTime.parse(a.time),
        europeanAqi = a.europeanAqi,
        pm25 = a.pm25,
        pm10 = a.pm10,
        no2 = a.no2,
        o3 = a.ozone,
        so2 = a.so2,
        co = a.co,
        pollen = Pollen(a.alderPollen, a.birchPollen, a.grassPollen, a.mugwortPollen, a.ragweedPollen),
    )

    fun toPlace(r: GeoResultDto) = Place(
        id = "geo:${r.id}",
        name = r.name,
        region = r.admin1,
        country = r.country,
        latitude = r.latitude,
        longitude = r.longitude,
    )
}
