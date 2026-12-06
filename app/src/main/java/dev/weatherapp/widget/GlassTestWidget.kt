package dev.weatherapp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.edit
import dev.weatherapp.R

/**
 * Stage 2.4 prototype: checks on a real phone that an animated vector icon runs inside a
 * home-screen widget (via an indeterminate ProgressBar) and how the glass card looks on the wallpaper.
 * A tap switches between the glass card and the "no backing" variant, so both can be judged on the
 * same wallpaper. Static sample data; replaced by the real widgets in stage 3.6.
 */
class GlassTestWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val bare = prefs(context).getBoolean(KEY_BARE, false)
        val toggle = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, GlassTestWidget::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_IMMUTABLE,
        )
        ids.forEach { id ->
            val layout = if (bare) R.layout.widget_glass_bare_test else R.layout.widget_glass_test
            val views = RemoteViews(context.packageName, layout)
            views.setOnClickPendingIntent(R.id.root, toggle)
            manager.updateAppWidget(id, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE) {
            val p = prefs(context)
            p.edit { putBoolean(KEY_BARE, !p.getBoolean(KEY_BARE, false)) }
            val manager = AppWidgetManager.getInstance(context)
            onUpdate(context, manager, manager.getAppWidgetIds(ComponentName(context, GlassTestWidget::class.java)))
        } else {
            super.onReceive(context, intent)
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences("glass_test", Context.MODE_PRIVATE)

    private companion object {
        const val ACTION_TOGGLE = "dev.weatherapp.widget.GLASS_TEST_TOGGLE"
        const val KEY_BARE = "bare"
    }
}
