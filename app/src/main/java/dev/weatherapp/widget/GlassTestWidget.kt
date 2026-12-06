package dev.weatherapp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.weatherapp.MainActivity
import dev.weatherapp.R

/**
 * Stage 2.4 prototype: checks on a real phone that an animated vector icon runs inside a
 * home-screen widget (via an indeterminate ProgressBar) and how the glass card looks on the wallpaper.
 * Static sample data; removed or replaced by the real widgets in stage 3.6.
 */
class GlassTestWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_glass_test)
            views.setOnClickPendingIntent(R.id.root, open)
            manager.updateAppWidget(id, views)
        }
    }
}
