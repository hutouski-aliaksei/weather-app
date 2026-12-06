package dev.weatherapp.tile

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.weatherapp.MainActivity
import dev.weatherapp.R
import dev.weatherapp.container
import dev.weatherapp.core.units.Units
import dev.weatherapp.core.model.WeatherCondition
import dev.weatherapp.ui.home.labelRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * «Плитка в быстрых настройках»: the temperature where you are (or at the first bookmark) in the
 * notification shade. Shows the saved forecast; the app and the background refresh keep it fresh.
 */
class WeatherTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    override fun onStartListening() {
        job?.cancel()
        job = scope.launch { update() }
    }

    override fun onStopListening() {
        job?.cancel()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivityAndCollapse(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    }

    private suspend fun update() {
        val c = container
        val units = c.settings.settings.first().units
        val place = c.places.lastCurrentPlace.first() ?: c.places.places.first().firstOrNull()
        val f = place?.let { c.weather.cached(it) }
        withContext(Dispatchers.Main) {
            val tile = qsTile ?: return@withContext
            tile.icon = Icon.createWithResource(this@WeatherTileService, f?.current?.condition?.let(::tileIcon) ?: R.drawable.ic_tile_partly_day)
            if (place == null || f == null) {
                tile.label = getString(R.string.app_name)
                tile.subtitle = getString(R.string.widget_no_data)
                tile.state = Tile.STATE_INACTIVE
            } else {
                tile.label = Units.formatTemperature(f.current.temperatureC, units.temperature) + " · " + place.name
                tile.subtitle = getString(f.current.condition.labelRes())
                tile.state = Tile.STATE_ACTIVE
            }
            tile.contentDescription = "${tile.label}, ${tile.subtitle}"
            tile.updateTile()
        }
    }

    companion object {
        /** Simple outline icons: the colourful app icons turn into a blob when the system tints them. */
        fun tileIcon(c: WeatherCondition): Int = when (c) {
            WeatherCondition.CLEAR_DAY -> R.drawable.ic_tile_clear_day
            WeatherCondition.CLEAR_NIGHT -> R.drawable.ic_tile_clear_night
            WeatherCondition.PARTLY_DAY -> R.drawable.ic_tile_partly_day
            WeatherCondition.PARTLY_NIGHT -> R.drawable.ic_tile_partly_night
            WeatherCondition.CLOUDY, WeatherCondition.OVERCAST -> R.drawable.ic_tile_cloudy
            WeatherCondition.FOG, WeatherCondition.RIME_FOG -> R.drawable.ic_tile_fog
            WeatherCondition.DRIZZLE, WeatherCondition.FREEZING_DRIZZLE -> R.drawable.ic_tile_drizzle
            WeatherCondition.RAIN, WeatherCondition.HEAVY_RAIN, WeatherCondition.FREEZING_RAIN -> R.drawable.ic_tile_rain
            WeatherCondition.SLEET -> R.drawable.ic_tile_sleet
            WeatherCondition.SNOW, WeatherCondition.HEAVY_SNOW, WeatherCondition.SNOW_GRAINS -> R.drawable.ic_tile_snow
            WeatherCondition.HAIL -> R.drawable.ic_tile_hail
            WeatherCondition.THUNDER, WeatherCondition.THUNDER_HAIL -> R.drawable.ic_tile_thunder
            WeatherCondition.WIND -> R.drawable.ic_tile_wind
            WeatherCondition.BLIZZARD -> R.drawable.ic_tile_blizzard
        }

        /** After new data: ask the system to refresh the tile if it is in the shade. */
        fun refresh(context: Context) = runCatching {
            requestListeningState(context, ComponentName(context, WeatherTileService::class.java))
        }

        /** Android shows its own "add this tile?" dialog, so no trip to the shade's editor is needed. */
        fun askToAdd(context: Context) {
            val sbm = context.getSystemService(android.app.StatusBarManager::class.java) ?: return
            sbm.requestAddTileService(
                ComponentName(context, WeatherTileService::class.java),
                context.getString(R.string.app_name),
                Icon.createWithResource(context, R.drawable.ic_tile_partly_day),
                context.mainExecutor,
            ) { result ->
                val msg = when (result) {
                    android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.tile_already
                    android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.tile_added
                    else -> null
                }
                msg?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_SHORT).show() }
            }
        }

        /** Settings switch: the tile is offered in the shade's editor only while enabled. */
        fun setEnabled(context: Context, on: Boolean) {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, WeatherTileService::class.java),
                if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
