package dev.weatherapp.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.weatherapp.R
import dev.weatherapp.container
import dev.weatherapp.core.settings.ThemeMode
import dev.weatherapp.ui.theme.WeatherTheme
import dev.weatherapp.ui.theme.wc
import androidx.compose.foundation.isSystemInDarkTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Widget settings: which place it shows, card density and (glass) no backing. Opens when a widget
 * is placed and from the launcher's "widget settings"; the widget works with defaults without it.
 */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Leaving with "back" keeps the widget with its current (or default) settings.
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val style = WidgetUpdater.styleOf(this, id)
        val initial = WidgetPrefs.get(this, id, style)
        setContent {
            val settings = container.settings.settings.collectAsStateWithLifecycle(null).value ?: return@setContent
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            WeatherTheme(dark = dark) {
                ConfigScreen(style, initial) { config ->
                    WidgetPrefs.set(this, id, config)
                    lifecycleScope.launch {
                        WidgetRenderer.render(this@WidgetConfigActivity, AppWidgetManager.getInstance(this@WidgetConfigActivity), id, style)
                        finish()
                    }
                }
            }
        }
    }

    @Composable
    private fun ConfigScreen(style: WidgetStyle, initial: WidgetConfig, onDone: (WidgetConfig) -> Unit) {
        val bookmarks by container.places.places.collectAsStateWithLifecycle(emptyList())
        val current by container.places.lastCurrentPlace.collectAsStateWithLifecycle(null)
        var placeKey by remember { mutableStateOf(initial.placeKey) }
        var opacity by remember { mutableFloatStateOf(initial.opacity.toFloat()) }
        var bare by remember { mutableStateOf(initial.bare) }

        Column(Modifier.fillMaxSize().background(wc.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(if (style == WidgetStyle.GLASS) R.string.widget_glass_name else R.string.widget_clean_name),
                    Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() }, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = wc.ink,
                )
                Section(R.string.widget_cfg_place) {
                    Column(Modifier.selectableGroup()) {
                        val options = listOf(WidgetConfig.CURRENT to (stringResource(R.string.my_location) + (current?.let { " · ${it.name}" } ?: ""))) +
                            bookmarks.map { it.id to it.name }
                        options.forEach { (key, label) ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(placeKey == key, role = Role.RadioButton) { placeKey = key },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = placeKey == key, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = wc.accent))
                                Text(label, Modifier.padding(start = 12.dp), fontSize = 16.sp, color = wc.ink)
                            }
                        }
                    }
                }
                Section(R.string.widget_cfg_look) {
                    if (style == WidgetStyle.GLASS) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(bare, role = Role.Switch) { bare = it },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.widget_cfg_bare), fontSize = 16.sp, color = wc.ink)
                                Text(stringResource(R.string.widget_cfg_bare_sub), fontSize = 13.sp, color = wc.mute)
                            }
                            Switch(bare, null, colors = SwitchDefaults.colors(checkedTrackColor = wc.accent, checkedThumbColor = Color.White))
                        }
                    }
                    if (!(style == WidgetStyle.GLASS && bare)) {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.widget_cfg_opacity), fontSize = 16.sp, color = wc.ink)
                            Text("${opacity.roundToInt()}%", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = wc.ink)
                        }
                        val slider = remember { SliderState(opacity, 19, 0f..100f) } // 5 % steps
                        Slider(
                            state = slider,
                            onValueChange = { slider.value = it; opacity = it },
                            colors = SliderDefaults.colors(thumbColor = wc.accent, activeTrackColor = wc.accent, inactiveTrackColor = wc.track),
                        )
                        Text(
                            stringResource(if (style == WidgetStyle.GLASS) R.string.widget_cfg_opacity_glass else R.string.widget_cfg_opacity_hint),
                            fontSize = 13.sp, lineHeight = 18.sp, color = wc.mute,
                        )
                    }
                }
            }
            Button(
                onClick = { onDone(WidgetConfig(placeKey, opacity.roundToInt(), bare)) },
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
            ) { Text(stringResource(R.string.done), fontSize = 16.sp) }
        }
    }

    @Composable
    private fun Section(title: Int, content: @Composable () -> Unit) {
        Text(stringResource(title), Modifier.padding(start = 4.dp, top = 8.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = wc.ink2)
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(wc.card).padding(16.dp)) {
            Column { content() }
        }
    }
}
