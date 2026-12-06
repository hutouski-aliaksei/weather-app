package dev.weatherapp.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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

data class AppSettings(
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
    )

    private companion object {
        val REFRESH = stringPreferencesKey("refresh_interval")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val TEMPERATURE = stringPreferencesKey("unit_temperature")
        val WIND = stringPreferencesKey("unit_wind")
        val PRESSURE = stringPreferencesKey("unit_pressure")
        val PRECIPITATION = stringPreferencesKey("unit_precipitation")
        val THEME = stringPreferencesKey("theme")
    }
}

/** Unknown or missing values (e.g. after an update renamed an option) fall back to the default. */
inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
