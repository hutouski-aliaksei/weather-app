package dev.weatherapp.core.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.weatherapp.core.units.PressureUnit
import dev.weatherapp.core.units.TemperatureUnit
import dev.weatherapp.core.units.WindUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun TestScope.dataStore() = PreferenceDataStoreFactory.create(scope = backgroundScope) { java.io.File(tmp.root, "settings.preferences_pb") }

    @Test
    fun `defaults are the agreed ones`() = runTest {
        val s = SettingsStore(dataStore()).settings.first()
        assertEquals(AppSettings(), s)
        assertEquals(RefreshInterval.H1, s.refresh)
        assertEquals(TemperatureUnit.CELSIUS, s.units.temperature)
        assertEquals(WindUnit.KMH, s.units.wind)
        assertEquals(PressureUnit.HPA, s.units.pressure)
    }

    @Test
    fun `changes are saved and read back`() = runTest {
        val store = SettingsStore(dataStore())
        store.update { it.copy(refresh = RefreshInterval.M30, wifiOnly = true, theme = ThemeMode.DARK, units = it.units.copy(wind = WindUnit.MS)) }
        val s = store.settings.first()
        assertEquals(RefreshInterval.M30, s.refresh)
        assertEquals(true, s.wifiOnly)
        assertEquals(ThemeMode.DARK, s.theme)
        assertEquals(WindUnit.MS, s.units.wind)
        assertEquals(PressureUnit.HPA, s.units.pressure)
    }

    // One write per test: on Windows (where the tests run) DataStore cannot replace its file twice.
    @Test
    fun `main screen and notification switches are saved`() = runTest {
        val store = SettingsStore(dataStore())
        store.update { it.copy(home = it.home.copy(charts = true, tile = false), notify = it.notify.copy(walk = true, walkAt = 19 * 60)) }
        val t = store.settings.first()
        assertEquals(true, t.home.charts)
        assertEquals(false, t.home.tile)
        assertEquals(true, t.notify.walk)
        assertEquals(19 * 60, t.notify.walkAt)
    }

    @Test
    fun `an unknown saved value falls back to the default`() = runTest {
        val ds = dataStore()
        ds.edit { it[stringPreferencesKey("refresh_interval")] = "EVERY_SECOND" }
        assertEquals(RefreshInterval.H1, SettingsStore(ds).settings.first().refresh)
    }
}
