package dev.weatherapp.ui.radar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.weatherapp.container
import dev.weatherapp.data.remote.RadarFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RadarState(
    val frames: List<RadarFrame> = emptyList(),
    /** Frame on the map; starts at the latest. */
    val index: Int = 0,
    val playing: Boolean = true,
    val loading: Boolean = true,
    val failed: Boolean = false,
    /** When the frame list was fetched, ms; RainViewer adds a frame every 10 minutes. */
    val fetchedAt: Long = 0,
)

class RadarViewModel(app: Application) : AndroidViewModel(app) {
    private val radar = app.container.radar
    private val _state = MutableStateFlow(RadarState())
    val state: StateFlow<RadarState> = _state.asStateFlow()
    private var job: Job? = null

    /** Fetches the frame list unless it is younger than 5 minutes. */
    fun load(force: Boolean = false) {
        val s = _state.value
        if (job?.isActive == true) return
        if (!force && s.frames.isNotEmpty() && System.currentTimeMillis() - s.fetchedAt < 5 * 60_000) return
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            try {
                val frames = radar.frames()
                _state.update {
                    it.copy(frames = frames, index = frames.lastIndex.coerceAtLeast(0), loading = false, fetchedAt = System.currentTimeMillis())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, failed = it.frames.isEmpty()) }
            }
        }
    }

    fun show(index: Int) = _state.update { it.copy(index = index.coerceIn(0, (it.frames.size - 1).coerceAtLeast(0)), playing = false) }

    fun togglePlay() = _state.update { it.copy(playing = !it.playing) }

    /** Next frame of the animation, wrapping to the oldest after the latest. */
    fun step() = _state.update { if (it.frames.isEmpty()) it else it.copy(index = (it.index + 1) % it.frames.size) }
}
