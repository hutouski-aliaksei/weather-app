package dev.weatherapp.data

import dev.weatherapp.core.location.Geo
import dev.weatherapp.core.model.Forecast
import dev.weatherapp.core.model.Place
import dev.weatherapp.data.local.CachedForecast
import dev.weatherapp.data.local.ForecastCache
import dev.weatherapp.data.remote.ForecastMapper
import dev.weatherapp.data.remote.OpenMeteoClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Duration
import java.time.Instant

sealed interface ForecastResult {
    /** Fresh data, or cached data still young enough to show without a network call. */
    data class Ready(val forecast: Forecast) : ForecastResult

    /** The network failed; showing the last saved forecast. */
    data class Stale(val forecast: Forecast, val error: Throwable) : ForecastResult

    /** The network failed and nothing is saved for this place yet. */
    data class Failed(val error: Throwable) : ForecastResult
}

class WeatherRepository(
    private val client: OpenMeteoClient,
    private val cache: ForecastCache,
    private val now: () -> Instant = Instant::now,
) {
    /**
     * Returns the forecast for [place]. Uses the cache when it is younger than [maxAge]
     * (unless [force]), otherwise downloads; on failure falls back to the cache.
     * Air quality is optional: its failure never fails the forecast.
     */
    suspend fun load(place: Place, maxAge: Duration = Duration.ofMinutes(15), force: Boolean = false): ForecastResult {
        val cached = cache.read(place.id)
        if (!force && cached != null && age(cached) < maxAge) {
            return ForecastResult.Ready(cached.toForecast(place))
        }
        return try {
            val entry = coroutineScope {
                val forecast = async { client.forecast(place.latitude, place.longitude) }
                val air = async { runCatchingNonCancel { client.airQuality(place.latitude, place.longitude) } }
                CachedForecast(place.id, now().toEpochMilli(), forecast.await(), air.await() ?: cached?.air)
            }
            cache.write(entry)
            ForecastResult.Ready(entry.toForecast(place))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            cached?.let { ForecastResult.Stale(it.toForecast(place), e) } ?: ForecastResult.Failed(e)
        }
    }

    /** The last saved forecast for [place], whatever its age; no network. For an instant first screen. */
    suspend fun cached(place: Place): Forecast? = cache.read(place.id)?.toForecast(place)

    /**
     * Search results in Open-Meteo's order. Entries that would read the same in the list
     * (a city and its municipality: same name, region and country) are shown once.
     */
    suspend fun search(query: String, uiLanguage: String): List<Place> {
        for (language in client.searchLanguages(query, uiLanguage)) {
            val found = client.search(query, language)
            if (found.isNotEmpty()) return found.map { ForecastMapper.toPlace(it).copy(language = language) }
                .distinctBy { Triple(it.name, it.region, it.country) }
        }
        return emptyList()
    }

    /**
     * [place] with its names in [language] (a bookmark saved under another UI language).
     * Search results carry their Open-Meteo id ("geo:<id>"), so they are looked up directly.
     */
    suspend fun localize(place: Place, language: String): Place {
        val id = place.id.removePrefix("geo:").toLongOrNull()
        val found = if (place.id.startsWith("geo:") && id != null) ForecastMapper.toPlace(client.place(id, language))
        else townNear(place.name, place.latitude, place.longitude, language)
        return found?.let { place.copy(name = it.name, region = it.region, country = it.country, language = language) }
            ?: place.copy(language = language)
    }

    /**
     * The town or city called [name] near ([lat], [lon]), named in [language]: the largest
     * populated place within [radiusKm], so "Vilnius" does not become Vilnius airport.
     */
    suspend fun townNear(name: String, lat: Double, lon: Double, language: String, radiusKm: Double = 30.0): Place? =
        client.search(name, client.searchLanguages(name, language).first(), count = 20)
            .filter { it.featureCode?.startsWith("PPL") == true }
            .filter { Geo.distanceKm(it.latitude, it.longitude, lat, lon) <= radiusKm }
            .maxByOrNull { it.population ?: 0 }
            ?.let(ForecastMapper::toPlace)

    private fun age(c: CachedForecast): Duration = Duration.between(Instant.ofEpochMilli(c.fetchedAtEpochMs), now())

    private fun CachedForecast.toForecast(place: Place) =
        ForecastMapper.map(place, forecast, air, Instant.ofEpochMilli(fetchedAtEpochMs), now())

    private suspend fun <T> runCatchingNonCancel(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
