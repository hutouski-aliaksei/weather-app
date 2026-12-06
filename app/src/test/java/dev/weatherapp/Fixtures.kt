package dev.weatherapp

import dev.weatherapp.core.model.Place
import dev.weatherapp.data.remote.AirQualityDto
import dev.weatherapp.data.remote.ForecastDto
import dev.weatherapp.data.remote.GeocodingDto
import dev.weatherapp.data.remote.OpenMeteoClient

/** Real Open-Meteo responses saved in stage 1 (docs/samples, Vilnius, 2026-12-06 ~12:30 local). */
object Fixtures {
    fun text(name: String): String =
        requireNotNull(javaClass.classLoader!!.getResource(name)) { "missing fixture $name" }.readText()

    val forecastJson get() = text("open-meteo-forecast-vilnius.json")
    val airJson get() = text("open-meteo-air-quality-vilnius.json")

    fun forecast(): ForecastDto = OpenMeteoClient.JSON.decodeFromString(forecastJson)
    fun air(): AirQualityDto = OpenMeteoClient.JSON.decodeFromString(airJson)
    fun geocoding(): GeocodingDto = OpenMeteoClient.JSON.decodeFromString(text("open-meteo-geocoding-vilni-ru.json"))

    val vilnius = Place("test:vilnius", "Вильнюс", "Вильнюсский уезд", "Литва", 54.6872, 25.2797)
}
