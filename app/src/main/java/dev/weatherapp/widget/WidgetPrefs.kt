package dev.weatherapp.widget

import android.content.Context
import androidx.core.content.edit

enum class WidgetStyle { CLEAN, GLASS }

/**
 * Settings of one placed widget. [placeKey] is [CURRENT] for "my location" or a bookmark id.
 * [opacity] 0–100 is the card's density; [bare] hides the glass card entirely.
 */
data class WidgetConfig(val placeKey: String = CURRENT, val opacity: Int, val bare: Boolean = false) {
    companion object {
        const val CURRENT = "current"
        fun default(style: WidgetStyle) = WidgetConfig(opacity = if (style == WidgetStyle.GLASS) 45 else 100)
    }
}

/** Plain SharedPreferences: widgets render outside the UI and need quick, simple reads. */
object WidgetPrefs {
    private fun prefs(context: Context) = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    fun get(context: Context, id: Int, style: WidgetStyle): WidgetConfig {
        val p = prefs(context)
        val d = WidgetConfig.default(style)
        return WidgetConfig(
            placeKey = p.getString("$id.place", d.placeKey) ?: d.placeKey,
            opacity = p.getInt("$id.opacity", d.opacity),
            bare = p.getBoolean("$id.bare", d.bare),
        )
    }

    fun set(context: Context, id: Int, config: WidgetConfig) = prefs(context).edit {
        putString("$id.place", config.placeKey)
        putInt("$id.opacity", config.opacity)
        putBoolean("$id.bare", config.bare)
    }

    fun remove(context: Context, ids: IntArray) = prefs(context).edit {
        ids.forEach { id -> listOf("place", "opacity", "bare").forEach { remove("$id.$it") } }
    }
}
