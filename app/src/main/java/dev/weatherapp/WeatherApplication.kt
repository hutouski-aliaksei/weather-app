package dev.weatherapp

import dev.weatherapp.data.remote.GitHubClient
import dev.weatherapp.data.Updates
import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import dev.weatherapp.core.location.LocationProvider
import dev.weatherapp.core.settings.SettingsStore
import dev.weatherapp.work.RefreshWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import dev.weatherapp.widget.WidgetUpdater
import dev.weatherapp.alerts.DailyAlarms
import dev.weatherapp.alerts.Notifier
import dev.weatherapp.tile.WeatherTileService
import kotlinx.coroutines.launch
import dev.weatherapp.data.WeatherRepository
import dev.weatherapp.data.local.ForecastCache
import dev.weatherapp.data.local.PlacesStore
import dev.weatherapp.data.remote.OpenMeteoClient
import dev.weatherapp.data.remote.RainViewerClient
import dev.weatherapp.data.remote.MeteoAlarmClient
import dev.weatherapp.data.WarningsRepository
import java.io.File

private val Context.settingsStore by preferencesDataStore(name = "settings")

/** Manual dependency wiring: the app is small, a DI framework would be overkill. */
class AppContainer(context: Context) {
    private val userAgent = "WeatherApp/${BuildConfig.VERSION_NAME} (Android)"
    private val client = OpenMeteoClient(userAgent = userAgent)
    val radar = RainViewerClient(userAgent = userAgent)
    val warnings = WarningsRepository(MeteoAlarmClient(userAgent = userAgent))

    // filesDir, not cacheDir: the system may purge the cache, and offline display relies on it.
    private val cache = ForecastCache(File(context.filesDir, "forecast"))

    val weather = WeatherRepository(client, cache)
    val places = PlacesStore(context.settingsStore)
    val location = LocationProvider(context)
    val settings = SettingsStore(context.settingsStore)
    val updates = Updates(
        GitHubClient(userAgent = userAgent), context.getSharedPreferences("updates", Context.MODE_PRIVATE),
        BuildConfig.UPDATE_REPO, BuildConfig.VERSION_NAME,
    )
}

class WeatherApplication : Application() {
    lateinit var container: AppContainer
        private set

    /** Lives as long as the process; for work that follows settings changes. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifier.createChannels(this)
        // Morning forecast and walk alarms follow their settings.
        appScope.launch {
            container.settings.settings.distinctUntilChangedBy { it.notify }.collect { DailyAlarms.schedule(this@WeatherApplication, it.notify) }
        }
        // Keep the background refresh in step with the refresh settings.
        appScope.launch {
            container.settings.settings
                .distinctUntilChangedBy { it.refresh to it.wifiOnly }
                .collect { RefreshWorker.apply(this@WeatherApplication, it) }
        }
        // The quick settings tile is offered only while its switch is on.
        appScope.launch {
            container.settings.settings.distinctUntilChangedBy { it.home.tile }.collect { WeatherTileService.setEnabled(this@WeatherApplication, it.home.tile) }
        }
        // Widgets follow units, theme, bookmarks and the "my location" place.
        appScope.launch {
            combine(
                container.settings.settings.distinctUntilChangedBy { it.units to it.theme },
                container.places.places,
                container.places.lastCurrentPlace,
            ) { _, _, _ -> }.collect { WidgetUpdater.updateAll(this@WeatherApplication) }
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as WeatherApplication).container
