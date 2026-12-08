package dev.weatherapp.ui.settings

import dev.weatherapp.ui.BackgroundAccess
import androidx.compose.runtime.rememberCoroutineScope
import dev.weatherapp.data.UpdateCheck
import android.net.Uri
import android.app.Application
import android.app.LocaleManager
import android.content.Intent
import android.os.LocaleList
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.weatherapp.BuildConfig
import dev.weatherapp.R
import dev.weatherapp.container
import dev.weatherapp.core.settings.AppSettings
import dev.weatherapp.core.settings.RefreshInterval
import dev.weatherapp.core.settings.ThemeMode
import dev.weatherapp.core.units.PrecipitationUnit
import dev.weatherapp.core.units.PressureUnit
import dev.weatherapp.core.units.TemperatureUnit
import dev.weatherapp.core.units.WindUnit
import dev.weatherapp.ui.home.LineIcon
import dev.weatherapp.ui.home.RoundButton
import dev.weatherapp.ui.theme.wc
import dev.weatherapp.tile.WeatherTileService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val store = app.container.settings
    val settings = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    fun update(change: (AppSettings) -> AppSettings) = viewModelScope.launch { store.update(change) }
}

/** UI language choices; empty tag = follow the system. Android stores the per-app language itself. */
enum class Language(val tag: String) { SYSTEM(""), RU("ru"), BE("be"), EN("en") }

private const val BACK = "M15 5l-7 7 7 7"
private const val CHEVRON = "M9 5l7 7-7 7"

@Composable
fun SettingsScreen(onBack: () -> Unit, onAbout: () -> Unit, vm: SettingsViewModel = viewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val localeManager = remember { context.getSystemService(LocaleManager::class.java) }
    val language = localeManager.applicationLocales.get(0)?.language.let { tag -> Language.entries.firstOrNull { it.tag == tag } ?: Language.SYSTEM }
    val power = remember { context.getSystemService(PowerManager::class.java) }
    var unrestricted by remember { mutableStateOf(power.isIgnoringBatteryOptimizations(context.packageName)) }
    LifecycleResumeEffect(Unit) {
        unrestricted = power.isIgnoringBatteryOptimizations(context.packageName)
        onPauseOrDispose { }
    }

    Column(Modifier.fillMaxSize().background(wc.bg).windowInsetsPadding(WindowInsets.statusBars)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoundButton(BACK, stringResource(R.string.cd_back), onBack)
            Text(stringResource(R.string.settings_title), Modifier.semantics { heading() }, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = wc.ink)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
                .windowInsetsPadding(WindowInsets.navigationBars).padding(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Group(R.string.settings_group_refresh) {
                Choice(
                    R.string.settings_refresh, RefreshInterval.entries, s.refresh,
                    label = { stringResource(it.labelRes()) },
                    hint = stringResource(R.string.settings_refresh_hint),
                ) { v -> vm.update { it.copy(refresh = v) } }
                Toggle(R.string.settings_wifi_only, R.string.settings_wifi_only_sub, s.wifiOnly) { v -> vm.update { it.copy(wifiOnly = v) } }
                Link(
                    stringResource(R.string.settings_battery),
                    stringResource(if (unrestricted) R.string.settings_battery_off else R.string.settings_battery_on),
                    last = true,
                ) { if (unrestricted) BackgroundAccess.openSettings(context) else BackgroundAccess.request(context) }
            }
            Group(R.string.settings_group_units) {
                Choice(R.string.settings_temperature, TemperatureUnit.entries, s.units.temperature, label = { if (it == TemperatureUnit.CELSIUS) "°C" else "°F" }) { v ->
                    vm.update { it.copy(units = it.units.copy(temperature = v)) }
                }
                Choice(R.string.settings_wind, WindUnit.entries, s.units.wind, label = {
                    stringResource(when (it) { WindUnit.KMH -> R.string.unit_kmh; WindUnit.MS -> R.string.unit_ms; WindUnit.MPH -> R.string.unit_mph })
                }) { v -> vm.update { it.copy(units = it.units.copy(wind = v)) } }
                Choice(R.string.settings_pressure, PressureUnit.entries, s.units.pressure, label = {
                    stringResource(if (it == PressureUnit.HPA) R.string.unit_hpa else R.string.unit_mmhg)
                }) { v -> vm.update { it.copy(units = it.units.copy(pressure = v)) } }
                Choice(R.string.settings_precipitation, PrecipitationUnit.entries, s.units.precipitation, label = {
                    stringResource(if (it == PrecipitationUnit.MM) R.string.unit_mm else R.string.settings_inches)
                }, last = true) { v -> vm.update { it.copy(units = it.units.copy(precipitation = v)) } }
            }
            Group(R.string.settings_group_look) {
                Choice(R.string.settings_theme, ThemeMode.entries, s.theme, label = {
                    stringResource(when (it) { ThemeMode.SYSTEM -> R.string.settings_theme_system; ThemeMode.LIGHT -> R.string.settings_theme_light; ThemeMode.DARK -> R.string.settings_theme_dark })
                }) { v -> vm.update { it.copy(theme = v) } }
                Choice(R.string.settings_language, Language.entries, language, label = {
                    when (it) { Language.SYSTEM -> stringResource(R.string.settings_language_system); Language.RU -> "Русский"; Language.BE -> "Беларуская"; Language.EN -> "English" }
                }, last = true) { v ->
                    // Android restarts the activity in the new language.
                    localeManager.applicationLocales = if (v == Language.SYSTEM) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(v.tag)
                }
            }
            NotificationsGroup(s.notify) { change -> vm.update { it.copy(notify = change(it.notify)) } }
            Group(R.string.settings_group_home) {
                Toggle(R.string.home_charts, R.string.home_charts_sub, s.home.charts) { v -> vm.update { it.copy(home = it.home.copy(charts = v)) } }
                Toggle(R.string.home_yesterday, R.string.home_yesterday_sub, s.home.yesterday) { v -> vm.update { it.copy(home = it.home.copy(yesterday = v)) } }
                Toggle(R.string.home_pollen, R.string.home_pollen_sub, s.home.pollen) { v -> vm.update { it.copy(home = it.home.copy(pollen = v)) } }
                Toggle(R.string.home_tile, R.string.home_tile_sub, s.home.tile, last = !s.home.tile) { v -> vm.update { it.copy(home = it.home.copy(tile = v)) } }
                if (s.home.tile) Link(stringResource(R.string.home_tile_add), null, last = true) { WeatherTileService.askToAdd(context) }
            }
            Group(R.string.settings_group_about) {
                UpdatesRow()
                Link(stringResource(R.string.about_title), stringResource(R.string.about_sub), last = true, onClick = onAbout)
            }
            Text(
                stringResource(R.string.settings_footer, BuildConfig.VERSION_NAME),
                Modifier.fillMaxWidth().padding(top = 8.dp), fontSize = 12.sp, lineHeight = 19.sp, color = wc.mute, textAlign = TextAlign.Center,
            )
        }
    }
}

/** Current version; a tap checks for a newer one, or downloads it when one is known. */
@Composable
private fun UpdatesRow() {
    val context = LocalContext.current
    val updates = context.container.updates
    val available by updates.available.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<UpdateCheck?>(null) }
    var checking by remember { mutableStateOf(false) }
    val version = BuildConfig.VERSION_NAME
    val sub = when {
        available != null -> stringResource(R.string.settings_updates_available, available!!.version)
        checking -> stringResource(R.string.settings_updates_checking)
        status == UpdateCheck.Latest -> stringResource(R.string.settings_updates_latest, version)
        status == UpdateCheck.Failed -> stringResource(R.string.settings_updates_failed)
        else -> stringResource(R.string.settings_updates_check, version)
    }
    Link(stringResource(R.string.settings_updates), sub) {
        val u = available
        if (u != null) context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u.url)))
        else if (!checking) scope.launch {
            checking = true
            status = updates.check(force = true)
            checking = false
        }
    }
}

@StringRes
private fun RefreshInterval.labelRes() = when (this) {
    RefreshInterval.M15 -> R.string.refresh_15m
    RefreshInterval.M30 -> R.string.refresh_30m
    RefreshInterval.H1 -> R.string.refresh_1h
    RefreshInterval.H3 -> R.string.refresh_3h
    RefreshInterval.MANUAL -> R.string.refresh_manual
}

// ---------------------------------------------------------------- building blocks (mockup: Settings.dc.html)

@Composable
internal fun Group(@StringRes title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() }, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = wc.ink2)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(wc.card).padding(horizontal = 16.dp, vertical = 4.dp)) { content() }
    }
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(wc.line))

@Composable
private fun <T> Choice(
    @StringRes title: Int,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    hint: String? = null,
    last: Boolean = false,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(title), fontSize = 16.sp, color = wc.ink)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { o ->
                val on = o == selected
                Box(
                    Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (on) wc.ink else wc.card)
                        .then(if (on) Modifier else Modifier.border(1.dp, wc.line, RoundedCornerShape(20.dp)))
                        .selectable(selected = on, role = Role.RadioButton) { onSelect(o) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label(o), fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) wc.card else wc.ink)
                }
            }
        }
        hint?.let { Text(it, fontSize = 13.sp, lineHeight = 19.sp, color = wc.mute) }
    }
    if (!last) Divider()
}

@Composable
private fun Toggle(@StringRes title: Int, @StringRes sub: Int, on: Boolean, last: Boolean = false, onChange: (Boolean) -> Unit) =
    Toggle(stringResource(title), stringResource(sub), on, last, onChange)

@Composable
internal fun Toggle(title: String, sub: String, on: Boolean, last: Boolean = false, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).toggleable(value = on, role = Role.Switch, onValueChange = onChange).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 16.sp, color = wc.ink)
            Text(sub, fontSize = 13.sp, lineHeight = 18.sp, color = wc.mute)
        }
        Switch(
            checked = on, onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = wc.accent, checkedThumbColor = Color.White, uncheckedTrackColor = wc.track, uncheckedThumbColor = wc.mute, uncheckedBorderColor = wc.line),
        )
    }
    if (!last) Divider()
}

@Composable
internal fun Link(title: String, sub: String?, last: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 16.sp, color = wc.ink)
            sub?.let { Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = wc.mute) }
        }
        LineIcon(CHEVRON, Modifier.size(18.dp), wc.mute, strokeWidth = 2f)
    }
    if (!last) Divider()
}
