package dev.weatherapp.debug

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.weatherapp.R
import dev.weatherapp.container
import dev.weatherapp.core.astro.MoonCalculator
import dev.weatherapp.core.model.Forecast
import dev.weatherapp.core.model.Place
import dev.weatherapp.core.units.TemperatureUnit
import dev.weatherapp.core.units.Units
import dev.weatherapp.data.ForecastResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Stage 3.1 check screen: shows the raw data layer output for Vilnius on the phone.
 * Replaced by the real main screen in stage 3.2.
 */
class DebugViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.container.weather
    private val _lines = MutableStateFlow(listOf("…"))
    val lines = _lines.asStateFlow()

    init { load(force = false) }

    fun load(force: Boolean) = viewModelScope.launch {
        _lines.value = listOf("…")
        _lines.value = when (val r = repo.load(VILNIUS, force = force)) {
            is ForecastResult.Ready -> listOf("STATUS ok") + describe(r.forecast)
            is ForecastResult.Stale -> listOf("STATUS offline, cached: ${r.error.message}") + describe(r.forecast)
            is ForecastResult.Failed -> listOf("STATUS failed: ${r.error.javaClass.simpleName} ${r.error.message}")
        }
    }

    private fun describe(f: Forecast): List<String> {
        val t = { c: Double -> Units.formatTemperature(c, TemperatureUnit.CELSIUS) }
        val hm = DateTimeFormatter.ofPattern("HH:mm")
        val c = f.current
        val moon = MoonCalculator.compute(ZonedDateTime.now(f.zone), f.place.latitude, f.place.longitude)
        val out = mutableListOf(
            "fetched ${f.fetchedAt.atZone(f.zone).format(hm)} · zone ${f.zone.id}",
            "",
            "NOW ${c.time.format(hm)}  ${t(c.temperatureC)} (feels ${t(c.feelsLikeC)})  ${c.condition.iconKey} [wmo ${c.weatherCode}]",
            "humidity ${c.humidityPct}% · dew ${t(c.dewPointC)} · ${c.pressureHpa.toInt()} hPa · clouds ${c.cloudCoverPct}%",
            "wind ${c.windKmh} km/h gust ${c.gustKmh} dir ${c.windDirectionDeg}° · uv ${c.uvIndex} · vis ${(c.visibilityM / 1000).toInt()} km",
            "yesterday ${f.yesterday?.let { "${t(it.minC)}…${t(it.maxC)}" } ?: "—"}",
            "",
            "HOURS (${f.hourly.size})",
        )
        f.hourly.take(24).forEach { h ->
            out += "  ${h.time.format(hm)}  ${t(h.temperatureC).padStart(4)}  ${h.precipitationProbabilityPct.toString().padStart(3)}%  ${h.condition.iconKey}"
        }
        out += ""
        out += "DAYS (${f.daily.size})"
        f.daily.forEach { d ->
            out += "  ${d.date}  ${t(d.minC).padStart(4)}…${t(d.maxC).padEnd(4)} ${d.precipitationProbabilityPct.toString().padStart(3)}%  ${d.condition.iconKey}"
        }
        val today = f.daily.firstOrNull()
        out += ""
        out += "SUN ${today?.sunrise?.format(hm)} – ${today?.sunset?.format(hm)}"
        out += "MOON phase ${"%.3f".format(moon.phase)} · lit ${(moon.illumination * 100).toInt()}% · ${moon.name}"
        out += "     rise ${moon.rise?.format(hm)} set ${moon.set?.format(hm)} · new ${moon.nextNewMoon} · full ${moon.nextFullMoon}"
        out += "AIR aqi ${f.air?.europeanAqi} ${f.air?.level} · pm2.5 ${f.air?.pm25} · pollen ${f.air?.pollen?.hasAny}"
        out += "RAIN SOON ${f.nextQuarters.joinToString(" ") { "%.1f".format(it.precipitationMm) }}"
        return out
    }

    private companion object {
        val VILNIUS = Place("debug:vilnius", "Vilnius", null, "LT", 54.6872, 25.2797)
    }
}

@Composable
fun DebugScreen(modifier: Modifier = Modifier, vm: DebugViewModel = viewModel()) {
    val lines by vm.lines.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            Text(stringResource(R.string.debug_title), style = MaterialTheme.typography.titleLarge)
            Button(onClick = { vm.load(force = true) }) { Text(stringResource(R.string.debug_refresh)) }
        }
        items(lines) { line ->
            Text(line, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
    }
}
