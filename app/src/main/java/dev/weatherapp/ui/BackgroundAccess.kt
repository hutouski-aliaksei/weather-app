package dev.weatherapp.ui

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.weatherapp.alerts.Notifier
import dev.weatherapp.container
import dev.weatherapp.widget.CleanWidget
import dev.weatherapp.widget.GlassWidget

/**
 * "Battery: unrestricted" for this app. Without it Android puts an app that hasn't been opened for a
 * while into a rarely-used group and defers its background work for hours (stage 4, finding 10):
 * the widget and the notifications would be late.
 */
object BackgroundAccess {
    private const val PREFS = "prompts"
    private const val DISMISSED = "background_hint_dismissed"

    fun allowed(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

    /**
     * The system's one-tap question "Let the app always run in the background?". Google Play limits
     * this to certain kinds of apps; the app is distributed as an APK, so it may ask.
     */
    @SuppressLint("BatteryLife")
    fun request(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))
        } catch (e: ActivityNotFoundException) {
            openSettings(context)
        }
    }

    /** The system list of apps and their battery optimization (to switch it back on). */
    fun openSettings(context: Context) = context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))

    fun hasWidgets(context: Context): Boolean {
        val m = AppWidgetManager.getInstance(context)
        return listOf(CleanWidget::class.java, GlassWidget::class.java).any { m.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
    }

    fun dismissed(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(DISMISSED, false)

    fun dismiss(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(DISMISSED, true) }
}

/** The home screen hint: shown while it is needed and the user hasn't said "Not now". */
class BackgroundHint(val visible: Boolean, val allow: () -> Unit, val later: () -> Unit)

/**
 * The hint is needed when something works in the background — a widget on the home screen or a
 * notification that is switched on and allowed — and battery optimization still applies.
 * Re-checked on every return to the app (e.g. from the system dialog).
 */
@Composable
fun rememberBackgroundHint(): BackgroundHint {
    val context = LocalContext.current
    val settings by context.container.settings.settings.collectAsStateWithLifecycle(null)
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    val n = settings?.notify
    val visible = remember(tick, n) {
        n != null && !BackgroundAccess.allowed(context) && !BackgroundAccess.dismissed(context) &&
            (BackgroundAccess.hasWidgets(context) || (Notifier.canPost(context) && (n.rainSoon || n.change || n.warnings || n.morning || n.walk)))
    }
    return BackgroundHint(
        visible,
        allow = { BackgroundAccess.request(context) },
        later = { BackgroundAccess.dismiss(context); tick++ },
    )
}
