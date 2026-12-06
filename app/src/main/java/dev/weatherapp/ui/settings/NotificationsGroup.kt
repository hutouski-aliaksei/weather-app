package dev.weatherapp.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.weatherapp.R
import dev.weatherapp.container
import dev.weatherapp.core.settings.NotifySettings
import dev.weatherapp.ui.theme.wc
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private enum class Picker { MORNING, WALK, PLACE }

/** «Уведомления» in the settings (stage 3.8): five switches, their times and the place they follow. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotificationsGroup(n: NotifySettings, update: ((NotifySettings) -> NotifySettings) -> Unit) {
    val context = LocalContext.current
    fun granted() = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var allowed by remember { mutableStateOf(granted()) }
    LifecycleResumeEffect(Unit) {
        allowed = granted()
        onPauseOrDispose { }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    // Turning a notification on asks for the permission if the app does not have it yet.
    fun set(change: (NotifySettings) -> NotifySettings, on: Boolean) {
        update(change)
        if (on && !allowed) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    var picker by remember { mutableStateOf<Picker?>(null) }
    val is24 = DateFormat.is24HourFormat(context)
    val fmt = DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a")
    fun time(min: Int) = LocalTime.of(min / 60, min % 60).format(fmt)

    val bookmarks by context.container.places.places.collectAsStateWithLifecycle(emptyList())
    val current by context.container.places.lastCurrentPlace.collectAsStateWithLifecycle(null)
    val placeName = if (n.placeKey == NotifySettings().placeKey) {
        stringResource(R.string.my_location) + (current?.let { " · ${it.name}" } ?: "")
    } else bookmarks.firstOrNull { it.id == n.placeKey }?.name ?: stringResource(R.string.my_location)

    Group(R.string.settings_group_notify) {
        if (n.any && !allowed) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(12.dp)).background(wc.accentSoft)
                    .clickable {
                        // After two refusals Android stops asking: open the app's notification settings instead.
                        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    }
                    .padding(12.dp),
            ) {
                Column {
                    Text(stringResource(R.string.notify_blocked), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = wc.accentInk)
                    Text(stringResource(R.string.notify_blocked_sub), fontSize = 13.sp, color = wc.accentInk)
                }
            }
        }
        Toggle(stringResource(R.string.notify_rain), stringResource(R.string.notify_rain_sub), n.rainSoon) { v -> set({ it.copy(rainSoon = v) }, v) }
        Toggle(stringResource(R.string.notify_change), stringResource(R.string.notify_change_sub), n.change) { v -> set({ it.copy(change = v) }, v) }
        Toggle(stringResource(R.string.notify_warnings), stringResource(R.string.notify_warnings_sub), n.warnings) { v -> set({ it.copy(warnings = v) }, v) }
        Toggle(stringResource(R.string.notify_morning), stringResource(R.string.notify_daily_at, time(n.morningAt)), n.morning) { v -> set({ it.copy(morning = v) }, v) }
        if (n.morning) Link(stringResource(R.string.notify_morning_time), time(n.morningAt)) { picker = Picker.MORNING }
        Toggle(stringResource(R.string.notify_walk), stringResource(R.string.notify_walk_sub, time(n.walkAt)), n.walk) { v -> set({ it.copy(walk = v) }, v) }
        if (n.walk) Link(stringResource(R.string.notify_walk_time), time(n.walkAt)) { picker = Picker.WALK }
        Link(stringResource(R.string.notify_place), placeName, last = true) { picker = Picker.PLACE }
    }

    when (val p = picker) {
        Picker.MORNING, Picker.WALK -> {
            val start = if (p == Picker.MORNING) n.morningAt else n.walkAt
            val state = rememberTimePickerState(start / 60, start % 60, is24Hour = is24)
            AlertDialog(
                onDismissRequest = { picker = null },
                confirmButton = {
                    TextButton(onClick = {
                        val m = state.hour * 60 + state.minute
                        update { if (p == Picker.MORNING) it.copy(morningAt = m) else it.copy(walkAt = m) }
                        picker = null
                    }) { Text(stringResource(R.string.ok)) }
                },
                dismissButton = { TextButton(onClick = { picker = null }) { Text(stringResource(R.string.cancel)) } },
                title = { Text(stringResource(if (p == Picker.MORNING) R.string.notify_morning_time else R.string.notify_walk_time)) },
                text = { TimePicker(state) },
            )
        }
        Picker.PLACE -> {
            val options = listOf(NotifySettings().placeKey to (stringResource(R.string.my_location) + (current?.let { " · ${it.name}" } ?: ""))) +
                bookmarks.map { it.id to it.name }
            AlertDialog(
                onDismissRequest = { picker = null },
                confirmButton = { TextButton(onClick = { picker = null }) { Text(stringResource(R.string.cancel)) } },
                title = { Text(stringResource(R.string.notify_place)) },
                text = {
                    Column(Modifier.selectableGroup()) {
                        options.forEach { (key, label) ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(n.placeKey == key, role = Role.RadioButton) {
                                    update { it.copy(placeKey = key) }
                                    picker = null
                                },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(n.placeKey == key, null, colors = RadioButtonDefaults.colors(selectedColor = wc.accent))
                                Text(label, Modifier.padding(start = 12.dp), fontSize = 16.sp)
                            }
                        }
                    }
                },
            )
        }
        null -> Unit
    }
}
