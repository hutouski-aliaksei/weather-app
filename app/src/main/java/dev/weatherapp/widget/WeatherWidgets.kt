package dev.weatherapp.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import dev.weatherapp.tile.WeatherTileService

/** Shared code of the two widget kinds; the style is the only difference. */
abstract class WeatherWidget(private val style: WidgetStyle) : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = renderAsync(context, ids)

    /** Resized: nothing to do for the size itself (RemoteViews carry all three), but the system may need fresh views. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) =
        renderAsync(context, intArrayOf(id))

    override fun onDeleted(context: Context, ids: IntArray) = WidgetPrefs.remove(context, ids)

    private fun renderAsync(context: Context, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                val manager = AppWidgetManager.getInstance(context)
                ids.forEach { WidgetRenderer.render(context, manager, it, style) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

class CleanWidget : WeatherWidget(WidgetStyle.CLEAN)

class GlassWidget : WeatherWidget(WidgetStyle.GLASS)

/** Redraws every placed widget: after a refresh, a settings change or a bookmark change. */
object WidgetUpdater {
    suspend fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        for ((cls, style) in listOf(CleanWidget::class.java to WidgetStyle.CLEAN, GlassWidget::class.java to WidgetStyle.GLASS)) {
            manager.getAppWidgetIds(ComponentName(context, cls)).forEach { WidgetRenderer.render(context, manager, it, style) }
        }
        WeatherTileService.refresh(context) // the quick settings tile shows the same data
    }

    fun styleOf(context: Context, id: Int): WidgetStyle {
        val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(id)
        return if (info?.provider?.className == GlassWidget::class.java.name) WidgetStyle.GLASS else WidgetStyle.CLEAN
    }
}
