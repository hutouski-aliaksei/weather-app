package dev.weatherapp.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.weatherapp.R
import dev.weatherapp.container
import dev.weatherapp.core.astro.MoonCalculator
import dev.weatherapp.core.astro.MoonInfo
import dev.weatherapp.core.location.LocationProvider
import dev.weatherapp.core.model.Forecast
import dev.weatherapp.core.model.Place
import dev.weatherapp.data.ForecastResult
import dev.weatherapp.data.remote.WeatherWarning
import dev.weatherapp.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import java.util.Locale

/** One place's forecast on screen. */
data class ForecastState(
    val forecast: Forecast? = null,
    val moon: MoonInfo? = null,
    val refreshing: Boolean = false,
    /** The last refresh failed; [forecast] is the saved one. */
    val offline: Boolean = false,
    /** Nothing to show: nothing saved and the download failed. */
    val failed: Boolean = false,
    /** Official warnings in force for the place (MeteoAlarm, Lithuania). */
    val warnings: List<WeatherWarning> = emptyList(),
)

data class AppUiState(
    /** False until the saved places have been read; avoids flashing the empty state. */
    val ready: Boolean = false,
    val useLocation: Boolean = true,
    val locationAsked: Boolean = false,
    val current: CurrentLocation = CurrentLocation.Locating,
    val bookmarks: List<Place> = emptyList(),
    val preview: Place? = null,
    val pages: List<Page> = emptyList(),
    val selected: Int = 0,
    val forecasts: Map<String, ForecastState> = emptyMap(),
)

data class SearchState(
    val query: String = "",
    val results: List<Place> = emptyList(),
    val searching: Boolean = false,
    val failed: Boolean = false,
)

/**
 * State shared by the main screen, the locations list and search: which places exist,
 * which page is shown, and the forecasts loaded so far.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val weather = app.container.weather
    private val store = app.container.places
    private val location = app.container.location
    private val warningsRepo = app.container.warnings

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private val loads = mutableMapOf<String, Job>()
    private var locating: Job? = null
    private var lastFixAt = 0L
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            combine(store.places, store.useLocation, store.lastCurrentPlace, store.locationAsked) { places, use, last, asked ->
                Stored(places, use, last, asked)
            }.collect { s ->
                _state.update { st ->
                    val current = when {
                        !s.useLocation -> CurrentLocation.Disabled
                        !location.hasPermission() -> CurrentLocation.NoPermission
                        s.last != null -> CurrentLocation.Ready(s.last, updating = locating?.isActive == true)
                        st.current is CurrentLocation.Unavailable -> CurrentLocation.Unavailable
                        else -> CurrentLocation.Locating
                    }
                    st.copy(ready = true, useLocation = s.useLocation, locationAsked = s.asked, bookmarks = s.places, current = current).rebuilt()
                }
            }
        }
        refreshLocation(force = true)
    }

    /**
     * The UI language is known (first start) or changed: rename bookmarks and "my location".
     * The view model survives the activity restart a language change causes, so the screen calls this.
     */
    fun onLanguage(language: String) {
        localizeBookmarks()
        val current = (_state.value.current as? CurrentLocation.Ready)?.place
        if (current != null && current.language != language) refreshLocation(force = true)
    }

    /** Bookmarks keep the names of the language they were added in; rename them after a language change. */
    private var localizing: Job? = null

    private fun localizeBookmarks() {
        if (localizing?.isActive == true) return
        localizing = viewModelScope.launch {
        val lang = locale().language
        store.places.first().filter { it.language != lang }.forEach { place ->
            runCatching { weather.localize(place, lang) }.getOrNull()?.let { store.replace(it) }
        }
        }
    }

    private data class Stored(val places: List<Place>, val useLocation: Boolean, val last: Place?, val asked: Boolean)

    private fun AppUiState.rebuilt(): AppUiState {
        val pages = Pages.build(useLocation, current, bookmarks, preview)
        var sel = selected
        pendingPlace?.let { key ->
            val i = if (key == "current") pages.indexOfFirst { it is Page.Current } else pages.indexOfFirst { it.place?.id == key }
            if (i >= 0 || ready) pendingPlace = null
            if (i >= 0) sel = i
        }
        return copy(pages = pages, selected = sel.coerceIn(0, (pages.size - 1).coerceAtLeast(0)))
    }

    // ------------------------------------------------------------ location

    /** Looks for the phone's position; without [force] at most every 10 minutes. */
    fun refreshLocation(force: Boolean = false) {
        if (locating?.isActive == true) return
        if (!force && System.currentTimeMillis() - lastFixAt < 10 * 60_000L) return
        locating = viewModelScope.launch {
            val st = _state.value
            if (!st.useLocation && st.ready) return@launch
            if (!location.hasPermission()) {
                setCurrent(CurrentLocation.NoPermission)
                return@launch
            }
            val known = store.lastCurrentPlace.first()
            setCurrent(known?.let { CurrentLocation.Ready(it, updating = true) } ?: CurrentLocation.Locating)
            val fix = if (location.isLocationEnabled()) location.currentFix() else null
            if (fix == null) {
                setCurrent(known?.let { CurrentLocation.Ready(it) } ?: CurrentLocation.Unavailable)
                return@launch
            }
            lastFixAt = System.currentTimeMillis()
            val moved = known == null || Pages.distanceKm(known.latitude, known.longitude, fix.latitude, fix.longitude) > 1.5
            val place = if (!moved && known.language == locale().language) known else {
                location.describe(fix, locale())?.let { localized(it) } ?: LocationProvider.currentPlace(
                    fix.latitude, fix.longitude, getApplication<Application>().getString(R.string.my_location), null, null,
                )
            }
            store.setLastCurrentPlace(place)
            setCurrent(CurrentLocation.Ready(place))
        }
    }

    /**
     * The system geocoder often answers in the local language ("Vilnius" for a Russian UI).
     * Open-Meteo knows the names in other languages: take the same town from its search.
     */
    private suspend fun localized(p: Place): Place {
        val lang = locale().language
        val near = runCatching { weather.townNear(p.name, p.latitude, p.longitude, lang) }.getOrNull()
        return p.copy(
            name = near?.name ?: p.name,
            region = near?.region ?: p.region,
            country = near?.country ?: p.country,
            language = lang,
        )
    }

    private fun setCurrent(c: CurrentLocation) = _state.update { it.copy(current = if (it.useLocation) c else CurrentLocation.Disabled).rebuilt() }

    fun onPermissionResult(granted: Boolean) {
        viewModelScope.launch { store.setLocationAsked() }
        refreshLocation(force = true)
    }

    fun setUseLocation(on: Boolean) {
        viewModelScope.launch {
            store.setUseLocation(on)
            if (on) {
                select(0)
                refreshLocation(force = true)
            }
        }
    }

    // ------------------------------------------------------------ forecasts

    /** Shows the saved forecast at once, then refreshes it if older than 15 minutes. */
    fun ensureForecast(place: Place) {
        if (_state.value.forecasts[place.id]?.forecast != null || loads[place.id]?.isActive == true) {
            load(place, force = false)
            return
        }
        loads[place.id] = viewModelScope.launch {
            weather.cached(place)?.let { put(place, it) }
            fetch(place, force = false)
        }
    }

    fun refresh(place: Place) = load(place, force = true)

    private fun load(place: Place, force: Boolean) {
        if (loads[place.id]?.isActive == true) return
        loads[place.id] = viewModelScope.launch { fetch(place, force) }
    }

    private suspend fun fetch(place: Place, force: Boolean) {
        edit(place.id) { it.copy(refreshing = true) }
        val result = withContext(Dispatchers.Default) { weather.load(place, force = force) }
        when (result) {
            is ForecastResult.Ready -> {
                put(place, result.forecast)
                edit(place.id) { it.copy(offline = false, failed = false) }
                WidgetUpdater.updateAll(getApplication()) // widgets show the same fresh data
            }
            is ForecastResult.Stale -> { put(place, result.forecast); edit(place.id) { it.copy(offline = true, failed = false) } }
            is ForecastResult.Failed -> edit(place.id) { it.copy(offline = true, failed = it.forecast == null) }
        }
        edit(place.id) { it.copy(refreshing = false) }
        val warnings = runCatching { warningsRepo.forPlace(place) }.getOrDefault(emptyList())
        edit(place.id) { it.copy(warnings = warnings) }
    }

    private suspend fun put(place: Place, forecast: Forecast) {
        val moon = withContext(Dispatchers.Default) {
            MoonCalculator.compute(ZonedDateTime.now(forecast.zone), place.latitude, place.longitude)
        }
        edit(place.id) { it.copy(forecast = forecast, moon = moon) }
    }

    private fun edit(id: String, change: (ForecastState) -> ForecastState) = _state.update {
        it.copy(forecasts = it.forecasts + (id to change(it.forecasts[id] ?: ForecastState())))
    }

    /** Back in the foreground: newer position, and fresh data for the page on screen. */
    fun onResume() {
        refreshLocation()
        _state.value.pages.getOrNull(_state.value.selected)?.place?.let { ensureForecast(it) }
    }

    // ------------------------------------------------------------ pages and bookmarks

    /** Place to show once the pages are known (a widget tap can arrive before they are read). */
    private var pendingPlace: String? = null

    /** From a widget: "current" or a bookmark id. */
    fun openFromWidget(key: String) {
        pendingPlace = key
        _state.update { it.rebuilt() }
    }

    fun select(index: Int) = _state.update { it.copy(selected = index.coerceIn(0, (it.pages.size - 1).coerceAtLeast(0))) }

    fun selectPlace(placeId: String) = _state.update { st ->
        val i = st.pages.indexOfFirst { it.place?.id == placeId }
        if (i < 0) st else st.copy(selected = i)
    }

    /** Opens a search result: its bookmark page if saved, otherwise a temporary preview page. */
    fun open(place: Place) {
        _state.update { st ->
            val saved = st.bookmarks.any { it.id == place.id }
            val next = st.copy(preview = if (saved) null else place).rebuilt()
            next.copy(selected = next.pages.indexOfFirst { it.place?.id == place.id }.coerceAtLeast(0))
        }
    }

    fun isBookmarked(placeId: String) = _state.value.bookmarks.any { it.id == placeId }

    fun toggleBookmark(place: Place) {
        viewModelScope.launch {
            if (isBookmarked(place.id)) store.remove(place.id)
            else {
                store.add(place)
                _state.update { if (it.preview?.id == place.id) it.copy(preview = null).rebuilt() else it }
            }
        }
    }

    fun removeBookmark(placeId: String) = viewModelScope.launch { store.remove(placeId) }

    fun moveBookmark(from: Int, to: Int) {
        if (from == to) return
        viewModelScope.launch { store.move(from, to) }
    }

    // ------------------------------------------------------------ search

    fun setQuery(query: String) {
        _search.update { it.copy(query = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _search.update { it.copy(results = emptyList(), searching = false, failed = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350) // wait for the user to stop typing
            _search.update { it.copy(searching = true, failed = false) }
            val found = runCatching { weather.search(query, locale().language) }
            if (found.exceptionOrNull() is CancellationException) return@launch
            _search.update {
                it.copy(searching = false, results = found.getOrDefault(emptyList()), failed = found.isFailure)
            }
        }
    }

    private fun locale(): Locale = getApplication<Application>().resources.configuration.locales[0]
}
