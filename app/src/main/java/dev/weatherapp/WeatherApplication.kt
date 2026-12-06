package dev.weatherapp

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import dev.weatherapp.core.location.LocationProvider
import dev.weatherapp.data.WeatherRepository
import dev.weatherapp.data.local.ForecastCache
import dev.weatherapp.data.local.PlacesStore
import dev.weatherapp.data.remote.OpenMeteoClient
import dev.weatherapp.data.remote.RainViewerClient
import java.io.File

private val Context.settingsStore by preferencesDataStore(name = "settings")

/** Manual dependency wiring: the app is small, a DI framework would be overkill. */
class AppContainer(context: Context) {
    private val userAgent = "WeatherApp/${BuildConfig.VERSION_NAME} (Android)"
    private val client = OpenMeteoClient(userAgent = userAgent)
    val radar = RainViewerClient(userAgent = userAgent)

    // filesDir, not cacheDir: the system may purge the cache, and offline display relies on it.
    private val cache = ForecastCache(File(context.filesDir, "forecast"))

    val weather = WeatherRepository(client, cache)
    val places = PlacesStore(context.settingsStore)
    val location = LocationProvider(context)
}

class WeatherApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.container: AppContainer get() = (applicationContext as WeatherApplication).container
