package dev.weatherapp.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.weatherapp.core.units.PrecipitationUnit
import dev.weatherapp.core.units.PressureUnit
import dev.weatherapp.core.units.TemperatureUnit
import dev.weatherapp.core.units.UnitSettings
import dev.weatherapp.core.units.WindUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** How often forecasts are refreshed in the background. Android allows 15 minutes at the most often. */
enum class RefreshInterval(val minutes: Long?) { M15(15), M30(30), H1(60), H3(180), MANUAL(null) }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Notifications (stage 3.8). Times are minutes after midnight, local time. */
data class NotifySettings(
    val rainSoon: Boolean = true,
    val change: Boolean = true,
    val warnings: Boolean = true,
    val morning: Boolean = false,
    val morningAt: Int = 7 * 60 + 30,
    val walk: Boolean = false,
    val walkAt: Int = 18 * 60,
    /** "current" for my location, else a bookmark id. */
    val placeKey: String = "current",
) {
    val any get() = rainSoon || change || warnings || morning || walk
}

/** «Главный экран» switches (stage 3.8). */
data class HomeSettings(
    val charts: Boolean = false,
    val yesterday: Boolean = true,
    val pollen: Boolean = true,
    val tile: Boolean = true,
)

data class AppSettings(
    val home: HomeSettings = HomeSettings(),
    val notify: NotifySettings = NotifySettings(),
    val refresh: RefreshInterval = RefreshInterval.H1,
    /** Background refresh only on Wi-Fi; on mobile data the app refreshes when opened. */
    val wifiOnly: Boolean = false,
    val units: UnitSettings = UnitSettings(),
    val theme: ThemeMode = ThemeMode.SYSTEM,
)

/** User settings in the app's DataStore. The UI language is kept by Android itself (per-app language). */
class SettingsStore(private val store: DataStore<Preferences>) {

    val settings: Flow<AppSettings> = store.data.map(::read).distinctUntilChanged()

    suspend fun update(change: (AppSettings) -> AppSettings) {
        store.edit { p ->
            val s = change(read(p))
            p[REFRESH] = s.refresh.name
            p[WIFI_ONLY] = s.wifiOnly
            p[TEMPERATURE] = s.units.temperature.name
            p[WIND] = s.units.wind.name
            p[PRESSURE] = s.units.pressure.name
            p[PRECIPITATION] = s.units.precipitation.name
            p[THEME] = s.theme.name
            p[N_RAIN] = s.notify.rainSoon
            p[N_CHANGE] = s.notify.change
            p[N_WARN] = s.notify.warnings
            p[N_MORNING] = s.notify.morning
            p[N_MORNING_AT] = s.notify.morningAt
            p[N_WALK] = s.notify.walk
            p[N_WALK_AT] = s.notify.walkAt
            p[N_PLACE] = s.notify.placeKey
            p[H_CHARTS] = s.home.charts
            p[H_YESTERDAY] = s.home.yesterday
            p[H_POLLEN] = s.home.pollen
            p[H_TILE] = s.home.tile
        }
    }

    private fun read(p: Preferences) = AppSettings(
        refresh = p[REFRESH].toEnum(RefreshInterval.H1),
        wifiOnly = p[WIFI_ONLY] ?: false,
        units = UnitSettings(
            temperature = p[TEMPERATURE].toEnum(TemperatureUnit.CELSIUS),
            wind = p[WIND].toEnum(WindUnit.KMH),
            pressure = p[PRESSURE].toEnum(PressureUnit.HPA),
            precipitation = p[PRECIPITATION].toEnum(PrecipitationUnit.MM),
        ),
        theme = p[THEME].toEnum(ThemeMode.SYSTEM),
        home = HomeSettings().let { d ->
            HomeSettings(p[H_CHARTS] ?: d.charts, p[H_YESTERDAY] ?: d.yesterday, p[H_POLLEN] ?: d.pollen, p[H_TILE] ?: d.tile)
        },
        notify = NotifySettings().let { d ->
            NotifySettings(
                rainSoon = p[N_RAIN] ?: d.rainSoon, change = p[N_CHANGE] ?: d.change, warnings = p[N_WARN] ?: d.warnings,
                morning = p[N_MORNING] ?: d.morning, morningAt = p[N_MORNING_AT] ?: d.morningAt,
                walk = p[N_WALK] ?: d.walk, walkAt = p[N_WALK_AT] ?: d.walkAt, placeKey = p[N_PLACE] ?: d.placeKey,
            )
        },
    )

    private companion object {
        val REFRESH = stringPreferencesKey("refresh_interval")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val TEMPERATURE = stringPreferencesKey("unit_temperature")
        val WIND = stringPreferencesKey("unit_wind")
        val PRESSURE = stringPreferencesKey("unit_pressure")
        val PRECIPITATION = stringPreferencesKey("unit_precipitation")
        val THEME = stringPreferencesKey("theme")
        val N_RAIN = booleanPreferencesKey("notify_rain_soon")
        val N_CHANGE = booleanPreferencesKey("notify_change")
        val N_WARN = booleanPreferencesKey("notify_warnings")
        val N_MORNING = booleanPreferencesKey("notify_morning")
        val N_MORNING_AT = intPreferencesKey("notify_morning_at")
        val N_WALK = booleanPreferencesKey("notify_walk")
        val N_WALK_AT = intPreferencesKey("notify_walk_at")
        val N_PLACE = stringPreferencesKey("notify_place")
        val H_CHARTS = booleanPreferencesKey("home_charts")
        val H_YESTERDAY = booleanPreferencesKey("home_yesterday")
        val H_POLLEN = booleanPreferencesKey("home_pollen")
        val H_TILE = booleanPreferencesKey("home_tile")
    }
}

/** Unknown or missing values (e.g. after an update renamed an option) fall back to the default. */
inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
