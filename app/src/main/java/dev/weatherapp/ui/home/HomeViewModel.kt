package dev.weatherapp.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.weatherapp.R
import dev.weatherapp.container
import dev.weatherapp.core.astro.MoonCalculator
import dev.weatherapp.core.astro.MoonInfo
import dev.weatherapp.core.model.Forecast
import dev.weatherapp.core.model.Place
import dev.weatherapp.data.ForecastResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

data class HomeUiState(
    val place: Place? = null,
    val placeCount: Int = 1,
    val forecast: Forecast? = null,
    val moon: MoonInfo? = null,
    /** A network refresh is running (pull-to-refresh indicator). */
    val refreshing: Boolean = false,
    /** The last refresh failed; [forecast] is the saved one. */
    val offline: Boolean = false,
    /** Nothing to show: no saved forecast and the download failed. */
    val failed: Boolean = false,
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val weather = app.container.weather
    private val places = app.container.places

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch {
            val saved = places.places.first()
            // GPS and bookmarks arrive in stage 3.3; until then the first bookmark or Vilnius.
            val place = saved.firstOrNull() ?: defaultPlace()
            _state.update { it.copy(place = place, placeCount = saved.size.coerceAtLeast(1)) }
            weather.cached(place)?.let { show(it) }
            load(force = false)
        }
    }

    /** Pull-to-refresh: always goes to the network. */
    fun refresh() = load(force = true)

    /** Back in the foreground: refresh only if the data is older than the cache limit. */
    fun onResume() {
        if (_state.value.place != null && job?.isActive != true) load(force = false)
    }

    private fun load(force: Boolean) {
        val place = _state.value.place ?: return
        job?.cancel()
        job = viewModelScope.launch {
            _state.update { it.copy(refreshing = true) }
            val result = withContext(Dispatchers.Default) { weather.load(place, force = force) }
            when (result) {
                is ForecastResult.Ready -> { show(result.forecast); _state.update { it.copy(offline = false, failed = false) } }
                is ForecastResult.Stale -> { show(result.forecast); _state.update { it.copy(offline = true, failed = false) } }
                is ForecastResult.Failed -> _state.update { it.copy(offline = true, failed = it.forecast == null) }
            }
            _state.update { it.copy(refreshing = false) }
        }
    }

    private suspend fun show(forecast: Forecast) {
        val moon = withContext(Dispatchers.Default) {
            MoonCalculator.compute(ZonedDateTime.now(forecast.zone), forecast.place.latitude, forecast.place.longitude)
        }
        _state.update { it.copy(forecast = forecast, moon = moon) }
    }

    private fun defaultPlace() = Place(
        "default:vilnius", getApplication<Application>().getString(R.string.default_place_name), null, "LT", 54.6872, 25.2797,
    )
}
