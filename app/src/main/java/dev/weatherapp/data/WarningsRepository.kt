package dev.weatherapp.data

import dev.weatherapp.core.model.Place
import dev.weatherapp.data.remote.MeteoAlarmClient
import dev.weatherapp.data.remote.MeteoAlarmFeedDto
import dev.weatherapp.data.remote.WeatherWarning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant

/** Official warnings for a place. The feed is fetched at most every 30 minutes (MeteoAlarm asks to cache). */
class WarningsRepository(private val client: MeteoAlarmClient, private val now: () -> Instant = Instant::now) {
    private val mutex = Mutex()
    private var feed: MeteoAlarmFeedDto? = null
    private var fetchedAt: Instant = Instant.EPOCH

    suspend fun forPlace(place: Place): List<WeatherWarning> {
        val county = MeteoAlarmClient.lithuanianCounty(place.latitude, place.longitude) ?: return emptyList()
        val f = mutex.withLock {
            if (feed == null || Duration.between(fetchedAt, now()) > Duration.ofMinutes(30)) {
                try {
                    feed = client.lithuania()
                    fetchedAt = now()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Keep the previous feed; expired warnings drop out by their own end time.
                }
            }
            feed
        } ?: return emptyList()
        return MeteoAlarmClient.warningsFor(f, county, now())
    }
}
