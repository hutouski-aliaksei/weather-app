package dev.weatherapp.ui.home

import dev.weatherapp.ui.rememberBackgroundHint
import dev.weatherapp.ui.BackgroundHint
import dev.weatherapp.container
import android.net.Uri
import android.content.Intent
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import android.location.LocationManager
import android.content.IntentFilter
import android.content.Context
import android.content.BroadcastReceiver
import android.provider.Settings
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.style.TextOverflow
import dev.weatherapp.core.model.Place
import dev.weatherapp.ui.AppViewModel
import dev.weatherapp.alerts.Notifier
import dev.weatherapp.data.remote.WeatherWarning
import dev.weatherapp.ui.CurrentLocation
import dev.weatherapp.ui.ForecastState
import dev.weatherapp.ui.Page
import android.text.format.DateFormat
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.weatherapp.R
import dev.weatherapp.core.astro.MoonInfo
import dev.weatherapp.core.astro.MoonPhaseName
import dev.weatherapp.core.model.AirQuality
import dev.weatherapp.core.model.AqiLevel
import dev.weatherapp.core.model.Forecast
import dev.weatherapp.core.model.WeatherCondition
import dev.weatherapp.core.units.TemperatureUnit
import dev.weatherapp.core.units.Units
import dev.weatherapp.ui.icons.WeatherIcon
import dev.weatherapp.core.units.PrecipitationUnit
import dev.weatherapp.core.units.PressureUnit
import dev.weatherapp.core.units.WindUnit
import dev.weatherapp.ui.theme.LocalUnits
import dev.weatherapp.ui.theme.LocalHome
import dev.weatherapp.ui.theme.Onest
import dev.weatherapp.core.model.Pollen
import dev.weatherapp.ui.theme.wc
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

// The settings screen (stage 3.5) makes units configurable; until then the agreed defaults.
@Composable
internal fun temp(c: Double) = Units.formatTemperature(c, LocalUnits.current.temperature)

/** A temperature difference in the user's scale, whole degrees. */
@Composable
private fun tempDelta(dC: Int): Int =
    if (LocalUnits.current.temperature == TemperatureUnit.FAHRENHEIT) (dC * 9.0 / 5.0).roundToInt() else dC

@Composable
private fun wind(kmh: Double): String {
    val u = LocalUnits.current.wind
    val label = stringResource(when (u) { WindUnit.KMH -> R.string.unit_kmh; WindUnit.MS -> R.string.unit_ms; WindUnit.MPH -> R.string.unit_mph })
    return "${Units.wind(kmh, u).roundToInt()} $label"
}

@Composable
private fun gust(kmh: Double): String = Units.wind(kmh, LocalUnits.current.wind).roundToInt().toString()

@Composable
private fun pressure(hpa: Double): String {
    val u = LocalUnits.current.pressure
    val label = stringResource(if (u == PressureUnit.HPA) R.string.unit_hpa else R.string.unit_mmhg)
    return "${Units.pressure(hpa, u).roundToInt()} $label"
}

@Composable
private fun precipitation(mm: Double): String {
    val u = LocalUnits.current.precipitation
    val loc = locale()
    return if (u == PrecipitationUnit.MM) "${mmText(mm, loc)} ${stringResource(R.string.unit_mm)}"
    else {
        val inch = Units.precipitation(mm, u)
        "${if (inch < 0.005) "0" else String.format(loc, "%.2f", inch)} ${stringResource(R.string.unit_inch)}"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: AppViewModel,
    onLocations: () -> Unit,
    onSearch: () -> Unit,
    onRadar: () -> Unit,
    onSettings: () -> Unit,
    requestLocation: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.onResume()
        onPauseOrDispose { }
    }
    val pagerState = rememberPagerState(initialPage = state.selected) { state.pages.size }
    // Pager → model: the page the user swiped to.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { vm.select(it) }
    }
    // Model → pager: a place chosen in the list or in search.
    LaunchedEffect(state.selected) {
        if (state.selected != pagerState.currentPage && state.selected < pagerState.pageCount) pagerState.scrollToPage(state.selected)
    }
    val page = state.pages.getOrNull(pagerState.currentPage)
    Column(Modifier.fillMaxSize().background(wc.bg).windowInsetsPadding(WindowInsets.statusBars)) {
        Header(
            title = page?.place?.name ?: if (page is Page.Current) stringResource(R.string.my_location) else "",
            isCurrent = page is Page.Current,
            count = state.pages.size,
            selected = pagerState.currentPage,
            onLocations = onLocations,
            onSettings = onSettings,
        )
        when {
            !state.ready -> Unit
            state.pages.isEmpty() -> NoPlaces(onSearch = onSearch, onUseLocation = { vm.setUseLocation(true); requestLocation() })
            else -> HorizontalPager(pagerState, Modifier.fillMaxSize(), key = { state.pages[it].key }, beyondViewportPageCount = 1) { i ->
                when (val p = state.pages[i]) {
                    is Page.Current -> CurrentLocationPage(p.state, state.forecasts, vm, onSearch, onRadar, requestLocation)
                    is Page.Saved -> ForecastPage(p.place, state.forecasts[p.place.id], vm, preview = false, onRadar = onRadar)
                    is Page.Preview -> ForecastPage(p.place, state.forecasts[p.place.id], vm, preview = true, onRadar = onRadar)
                }
            }
        }
    }
}

@Composable
private fun CurrentLocationPage(
    s: CurrentLocation,
    forecasts: Map<String, ForecastState>,
    vm: AppViewModel,
    onSearch: () -> Unit,
    onRadar: () -> Unit,
    requestLocation: () -> Unit,
) {
    val context = LocalContext.current
    when (s) {
        is CurrentLocation.Ready -> {
            val locationOn = rememberLocationOn()
            // Turned back on while the app is open: look for the position again.
            LaunchedEffect(locationOn) { if (locationOn) vm.refreshLocation(force = true) }
            ForecastPage(
                s.place, forecasts[s.place.id], vm, preview = false, onRadar = onRadar,
                onLocationSettings = if (locationOn) null else ({ context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }),
            )
        }
        CurrentLocation.Locating, CurrentLocation.Disabled -> Message(
            title = stringResource(R.string.locating), text = null, busy = true,
        )
        CurrentLocation.NoPermission -> Message(
            title = stringResource(R.string.no_permission_title),
            text = stringResource(R.string.no_permission_text),
            primary = stringResource(R.string.allow_location) to requestLocation,
            secondary = stringResource(R.string.find_city) to onSearch,
            tertiary = stringResource(R.string.hide_my_location) to { vm.setUseLocation(false) },
        )
        CurrentLocation.Unavailable -> Message(
            title = stringResource(R.string.location_off_title),
            text = stringResource(R.string.location_off_text),
            primary = stringResource(R.string.open_location_settings) to {
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            },
            secondary = stringResource(R.string.retry) to { vm.refreshLocation(force = true) },
            tertiary = stringResource(R.string.find_city) to onSearch,
        )
    }
}

@Composable
private fun NoPlaces(onSearch: () -> Unit, onUseLocation: () -> Unit) = Message(
    title = stringResource(R.string.no_places_title),
    text = stringResource(R.string.no_places_text),
    primary = stringResource(R.string.find_city) to onSearch,
    secondary = stringResource(R.string.use_my_location) to onUseLocation,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForecastPage(
    place: Place, fs: ForecastState?, vm: AppViewModel, preview: Boolean, onRadar: () -> Unit,
    onLocationSettings: (() -> Unit)? = null,
) {
    LaunchedEffect(place.id) { vm.ensureForecast(place) }
    val forecast = fs?.forecast
    when {
        forecast != null -> PullToRefreshBox(isRefreshing = fs.refreshing, onRefresh = { vm.refresh(place) }) {
            HomeContent(fs, forecast, if (preview) ({ vm.toggleBookmark(place) }) else null, onRadar, onLocationSettings)
        }
        fs?.failed == true -> Message(
            title = stringResource(R.string.load_failed_title), text = stringResource(R.string.load_failed_text),
            primary = stringResource(R.string.retry) to { vm.refresh(place) },
        )
        else -> Message(title = null, text = null, busy = true)
    }
}

@Composable
private fun HomeContent(fs: ForecastState, f: Forecast, onBookmark: (() -> Unit)?, onRadar: () -> Unit, onLocationSettings: (() -> Unit)?) {
    val context = LocalContext.current
    val update by context.container.updates.available.collectAsStateWithLifecycle()
    val background = rememberBackgroundHint()
    val home = LocalHome.current
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottom + 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onBookmark != null) item { PreviewBar(onBookmark) }
        update?.let { u ->
            item { NoticeBar(stringResource(R.string.update_available, u.version), stringResource(R.string.update_download)) { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u.url))) } }
        }
        if (background.visible) item { BackgroundBar(background) }
        if (onLocationSettings != null) item { NoticeBar(stringResource(R.string.location_off_bar), stringResource(R.string.location_turn_on), onLocationSettings) }
        fs.warnings.forEach { w -> item { WarningBanner(w) } }
        item { CurrentCard(fs, f) }
        item { if (home.charts) HourlyChartCard(f) else HourlyCard(f) }
        item { DailyCard(f) }
        item { DetailTiles(f) }
        item { SunMoonCard(f, fs.moon) }
        f.air?.let { air ->
            if (home.pollen && air.pollen.hasAny) item { PollenCard(air.pollen) }
            item { AirCard(air, pollenNote = home.pollen && !air.pollen.hasAny) }
        }
        item { RadarLink(onRadar) }
        item {
            Text(
                stringResource(R.string.attribution), Modifier.fillMaxWidth(),
                fontSize = 11.sp, color = wc.mute, textAlign = TextAlign.Center,
            )
        }
    }
}

/** Official MeteoAlarm warning, as in the dark home mockup: yellow, orange or red. */
@Composable
private fun WarningBanner(w: WeatherWarning) {
    val context = LocalContext.current
    val (bg, ink) = when (w.level) {
        4 -> if (wc.dark) Color(0xFF4A1A1A) to Color(0xFFFFB3B3) else Color(0xFFFFD9D9) to Color(0xFF8F1D1D)
        3 -> if (wc.dark) Color(0xFF45291A) to Color(0xFFFFC08A) else Color(0xFFFFE2CC) to Color(0xFF8A3B00)
        else -> if (wc.dark) Color(0xFF3B3214) to Color(0xFFFFE08A) else Color(0xFFFFF3C4) to Color(0xFF5C4300)
    }
    val until = java.time.LocalDateTime.ofInstant(w.expires, java.time.ZoneId.systemDefault())
    val title = stringResource(R.string.n_warning_title, Notifier.warningLevel(context, w.level), Notifier.warningType(context, w.type))
    val sub = listOfNotNull(
        stringResource(R.string.home_warning_until, until.format(DateTimeFormatter.ofPattern("d MMM HH:mm", locale())).replace(".", "")),
        // MeteoAlarm has no Russian text for Lithuania: its English line only in the English UI.
        w.eventEnglish?.takeIf { locale().language == "en" }, "MeteoAlarm",
    ).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().background(bg, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LineIcon(WARNING, Modifier.size(22.dp), ink, strokeWidth = 2f)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ink)
            Text(sub, fontSize = 14.sp, lineHeight = 19.sp, color = ink)
        }
    }
}

private const val WARNING = "M12 3l10 18H2z M12 10v5 M12 18v0.01"

/** On a search result that is not bookmarked yet. */
@Composable
private fun PreviewBar(onBookmark: () -> Unit) =
    NoticeBar(stringResource(R.string.preview_hint), stringResource(R.string.add_bookmark), onBookmark)

/** A note above the forecast with one action: "not in bookmarks · Add", "location is off · Turn on". */
@Composable
private fun NoticeBar(text: String, action: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(wc.accentSoft, RoundedCornerShape(16.dp)).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), fontSize = 14.sp, color = wc.accentInk)
        Button(onClick = onAction) { Text(action) }
    }
}

/** "Let the app run in the background" with two answers; see [rememberBackgroundHint]. */
@Composable
private fun BackgroundBar(hint: BackgroundHint) {
    Column(
        Modifier.fillMaxWidth().background(wc.accentSoft, RoundedCornerShape(16.dp)).padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
    ) {
        Text(stringResource(R.string.bg_hint), Modifier.padding(end = 8.dp), fontSize = 14.sp, lineHeight = 19.sp, color = wc.accentInk)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = hint.later) { Text(stringResource(R.string.bg_later), color = wc.accentInk) }
            Button(onClick = hint.allow) { Text(stringResource(R.string.bg_allow)) }
        }
    }
}

/** Whether location is on in the system, followed live (the quick settings toggle works while the app is open). */
@Composable
private fun rememberLocationOn(): Boolean {
    val context = LocalContext.current
    val lm = remember { context.getSystemService(LocationManager::class.java) }
    var on by remember { mutableStateOf(lm?.isLocationEnabled != false) }
    DisposableEffect(lm) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { on = lm?.isLocationEnabled != false }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(LocationManager.MODE_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
        on = lm?.isLocationEnabled != false
        onDispose { context.unregisterReceiver(receiver) }
    }
    return on
}

/** A centered state: loading, no permission, location off, nothing saved, failed download. */
@Composable
internal fun Message(
    title: String?,
    text: String?,
    busy: Boolean = false,
    primary: Pair<String, () -> Unit>? = null,
    secondary: Pair<String, () -> Unit>? = null,
    tertiary: Pair<String, () -> Unit>? = null,
) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (busy) CircularProgressIndicator(color = wc.accent)
        title?.let { Text(it, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = wc.ink, textAlign = TextAlign.Center) }
        text?.let { Text(it, fontSize = 15.sp, color = wc.mute, textAlign = TextAlign.Center) }
        if (primary != null) {
            Spacer(Modifier.height(4.dp))
            Button(onClick = primary.second) { Text(primary.first) }
        }
        secondary?.let { (label, action) -> OutlinedButton(onClick = action) { Text(label) } }
        tertiary?.let { (label, action) -> TextButton(onClick = action) { Text(label, color = wc.mute) } }
    }
}

// ---------------------------------------------------------------- header

@Composable
private fun Header(title: String, isCurrent: Boolean, count: Int, selected: Int, onLocations: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(MENU, stringResource(R.string.cd_locations), onLocations)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isCurrent) {
                    val cd = stringResource(R.string.cd_current_location)
                    LineIcon(ARROW, Modifier.size(14.dp).semantics { contentDescription = cd }, wc.accent, fill = true)
                }
                Text(title, fontSize = if (title.length > 14) 17.sp else 20.sp, fontWeight = FontWeight.Bold, color = wc.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (count > 1) PlaceDots(count = count, selected = selected)
        }
        RoundButton(GEAR, stringResource(R.string.cd_settings), onSettings)
    }
}

@Composable
private fun PlaceDots(count: Int, selected: Int) {
    val label = stringResource(R.string.cd_place_dots, selected + 1, count)
    Row(Modifier.semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            Box(
                Modifier.size(width = if (i == selected) 16.dp else 6.dp, height = 6.dp)
                    .background(if (i == selected) wc.ink else wc.dot, RoundedCornerShape(3.dp)),
            )
        }
    }
}

@Composable
internal fun RoundButton(icon: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(wc.card).clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { LineIcon(icon, Modifier.size(20.dp), wc.ink) }
}

// ---------------------------------------------------------------- current weather

@Composable
private fun CurrentCard(state: ForecastState, f: Forecast) {
    val c = f.current
    val today = f.daily.firstOrNull()
    Card(padding = PaddingValues(20.dp), gap = 14.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column {
                Text(temp(c.temperatureC), fontSize = 88.sp, lineHeight = 84.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-3).sp, color = wc.ink)
                Text(stringResource(c.condition.labelRes()), Modifier.padding(top = 8.dp), fontSize = 18.sp, fontWeight = FontWeight.Medium, color = wc.ink)
            }
            WeatherIcon(c.condition, size = 104.dp, animated = true, moonPhase = state.moon?.phase ?: 0.25)
        }
        FlowLine {
            Text(stringResource(R.string.home_feels_like, temp(c.feelsLikeC)), fontSize = 14.sp, color = wc.ink2)
            if (today != null) Text(stringResource(R.string.home_hi_lo, temp(today.maxC), temp(today.minC)), fontSize = 14.sp, color = wc.ink2)
            HomeLogic.warmerThanYesterday(today, f.yesterday)?.takeIf { LocalHome.current.yesterday }?.let { d ->
                val text = when {
                    d == 0 -> stringResource(R.string.home_same_as_yesterday)
                    d > 0 -> stringResource(R.string.home_warmer, "${tempDelta(d)}°")
                    else -> stringResource(R.string.home_colder, "${tempDelta(-d)}°")
                }
                Text(text, fontSize = 14.sp, color = wc.ink2)
            }
        }
        PrecipLine(f)
        Text(updatedText(state, f), fontSize = 12.sp, color = wc.mute)
    }
}

@Composable
private fun PrecipLine(f: Forecast) {
    val outlook = remember(f) { HomeLogic.precipOutlook(f.hourly, HomeLogic.isPrecipitating(f.current.condition)) }
    val fmt = timeFormatter()
    val (icon, text) = when (outlook) {
        PrecipOutlook.None -> f.current.condition to stringResource(R.string.precip_none)
        is PrecipOutlook.Ongoing -> {
            val what = stringResource(outlook.condition.labelRes())
            outlook.condition to (
                outlook.until?.let { stringResource(R.string.precip_now_until, what, it.format(fmt), outlook.maxProbability) }
                    ?: stringResource(R.string.precip_now_long, what, outlook.maxProbability)
                )
        }
        is PrecipOutlook.Later -> {
            val what = stringResource(outlook.condition.labelRes())
            outlook.condition to (
                outlook.until?.let { stringResource(R.string.precip_later, what, outlook.from.format(fmt), it.format(fmt), outlook.maxProbability) }
                    ?: stringResource(R.string.precip_later_long, what, outlook.from.format(fmt), outlook.maxProbability)
                )
        }
    }
    Row(
        Modifier.fillMaxWidth().background(wc.accentSoft, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WeatherIcon(icon, size = 22.dp, animated = outlook != PrecipOutlook.None)
        Text(text, fontSize = 14.sp, color = wc.accentInk)
    }
}

@Composable
private fun updatedText(state: ForecastState, f: Forecast): String {
    val fetched = f.fetchedAt.atZone(java.time.ZoneId.systemDefault())
    val time = fetched.format(timeFormatter())
    return if (state.offline) {
        val sameDay = fetched.toLocalDate() == LocalDate.now()
        val whenText = if (sameDay) time else "${fetched.format(DateTimeFormatter.ofPattern("d MMM", locale())).trimEnd('.')} $time"
        stringResource(R.string.offline_since, whenText)
    } else {
        stringResource(R.string.updated_at, time)
    }
}

// ---------------------------------------------------------------- 24 hours

@Composable
private fun HourlyCard(f: Forecast) {
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val hourFmt = if (is24) DateTimeFormatter.ofPattern("HH") else DateTimeFormatter.ofPattern("ha", locale())
    // The first column is the current hour: label it with the clock time at the place, kept up to date.
    val clockFmt = DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm")
    val now by produceState(ZonedDateTime.now(f.zone).format(clockFmt), f.zone, is24) {
        while (true) {
            value = ZonedDateTime.now(f.zone).format(clockFmt)
            delay(15_000)
        }
    }
    Card(padding = PaddingValues(top = 16.dp, bottom = 12.dp), gap = 12.dp) {
        HeaderWithHint(R.string.hourly_title, stringResource(R.string.hourly_hint), Modifier.padding(horizontal = 16.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) {
            items(f.hourly.take(24).withIndex().toList(), key = { it.value.time.toString() }) { (i, h) ->
                val p = h.precipitationProbabilityPct
                val label = if (i == 0) now else h.time.format(hourFmt)
                val spoken = stringResource(R.string.a11y_hour, label, temp(h.temperatureC), p)
                // One phrase per hour for screen readers; at large font sizes the column widens instead of clipping.
                Column(Modifier.widthIn(min = 44.dp).padding(horizontal = 2.dp).clearAndSetSemantics { contentDescription = spoken }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(temp(h.temperatureC), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = wc.ink)
                    Box(Modifier.size(width = 14.dp, height = 56.dp).clip(RoundedCornerShape(7.dp)).background(wc.track), contentAlignment = Alignment.BottomCenter) {
                        // Tiny chances would draw a sliver cut by the rounded track; show at least a round dot.
                        if (p >= 5) Box(Modifier.fillMaxWidth().height((p * 0.56f).coerceAtLeast(14f).dp).background(wc.accent, RoundedCornerShape(7.dp)))
                    }
                    // No fixed height: Onest has taller line metrics than the system font and would be clipped.
                    Text(if (p >= 20) "$p%" else "", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = wc.accentInk)
                    Text(label, fontSize = 12.sp, color = if (i == 0) wc.ink2 else wc.mute, fontWeight = if (i == 0) FontWeight.SemiBold else null)
                }
            }
        }
    }
}

/**
 * A card title with a short note on the right. With a large system font the note wraps
 * on its own side instead of running into the title.
 */
@Composable
internal fun HeaderWithHint(@StringRes title: Int, hint: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(title)
        Text(hint, Modifier.weight(1f), fontSize = 13.sp, color = wc.mute, textAlign = TextAlign.End)
    }
}

// ---------------------------------------------------------------- 14 days

@Composable
private fun DailyCard(f: Forecast) {
    val days = f.daily
    val lo = days.minOfOrNull { it.minC } ?: 0.0
    val hi = days.maxOfOrNull { it.maxC } ?: 1.0
    val span = (hi - lo).coerceAtLeast(1.0)
    val loc = locale()
    val dateFmt = remember(loc) { DateTimeFormatter.ofPattern("d MMM", loc) }
    val today = days.firstOrNull()?.date ?: f.current.time.toLocalDate()
    // Column widths grow with the system font size (so "Сегодня", "100%" and "-13°" stay on one line)
    // and stay equal in every row, so the columns line up.
    val k = with(LocalDensity.current) { 15.sp.toDp() / 15.dp }.coerceIn(1f, 1.6f)
    val gap = if (k > 1.2f) 4.dp else 6.dp
    val icon = if (k > 1.2f) 26.dp else 30.dp
    val nameW = 70.dp * k
    val precipW = 34.dp * k
    val tempW = 34.dp * k
    Card(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp), gap = 0.dp) {
        SectionTitle(R.string.daily_title, Modifier.padding(bottom = 6.dp))
        BoxWithConstraints {
            // The range bar only where it has room: with a very large font the numbers matter more.
            val showBar = maxWidth - (nameW + icon + precipW + tempW * 2 + gap * 5) >= 40.dp
            Column {
                days.forEach { d ->
                    Box(Modifier.fillMaxWidth().height(1.dp).background(wc.line))
                    val name = if (d.date == today) stringResource(R.string.daily_today)
                    else d.date.dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, loc).trimEnd('.').replaceFirstChar { it.titlecase(loc) }
                    val spoken = stringResource(
                        R.string.a11y_day, name, d.date.format(DateTimeFormatter.ofPattern("d MMMM", loc)),
                        stringResource(d.condition.labelRes()), temp(d.minC), temp(d.maxC), d.precipitationProbabilityPct,
                    )
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 46.dp).clearAndSetSemantics { contentDescription = spoken },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        Column(Modifier.width(nameW)) {
                            Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp, color = wc.ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            Text(d.date.format(dateFmt).trimEnd('.'), fontSize = 11.sp, color = wc.mute, maxLines = 1, softWrap = false)
                        }
                        WeatherIcon(d.condition, size = icon)
                        val p = d.precipitationProbabilityPct
                        Text(if (p >= 20) "$p%" else "", Modifier.width(precipW), fontSize = 12.sp, softWrap = false, fontWeight = FontWeight.SemiBold, color = wc.accentInk)
                        Text(temp(d.minC), Modifier.width(tempW), fontSize = 15.sp, softWrap = false, color = wc.mute, textAlign = TextAlign.End)
                        if (showBar) RangeBar(
                            from = ((d.minC - lo) / span).toFloat(), to = ((d.maxC - lo) / span).toFloat(),
                            color = if (d.maxC <= 0) wc.cold else wc.warm, modifier = Modifier.weight(1f),
                        ) else Box(Modifier.weight(1f))
                        Text(temp(d.maxC), Modifier.width(tempW), fontSize = 15.sp, softWrap = false, fontWeight = FontWeight.SemiBold, color = wc.ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeBar(from: Float, to: Float, color: Color, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.height(6.dp).clip(RoundedCornerShape(3.dp)).background(wc.track)) {
        val start = maxWidth * from.coerceIn(0f, 1f)
        val width = (maxWidth * (to - from).coerceIn(0f, 1f)).coerceAtLeast(6.dp)
        Box(Modifier.offset(x = start.coerceAtMost(maxWidth - width)).width(width).fillMaxHeight().background(color, RoundedCornerShape(3.dp)))
    }
}

// ---------------------------------------------------------------- detail tiles

private data class Tile(@StringRes val key: Int, val value: String, val sub: String)

@Composable
private fun DetailTiles(f: Forecast) {
    val c = f.current
    val today = f.daily.firstOrNull()
    val loc = locale()
    val compass = stringArrayResource(R.array.compass_points)
    val km = stringResource(R.string.unit_km)
    val uvMax = today?.uvIndexMax ?: c.uvIndex
    val tiles = listOf(
        Tile(R.string.tile_wind, wind(c.windKmh), stringResource(R.string.tile_wind_sub, compass[Units.compassIndex(c.windDirectionDeg)], gust(c.gustKmh))),
        Tile(R.string.tile_humidity, "${c.humidityPct}%", stringResource(R.string.tile_dew_point, temp(c.dewPointC))),
        Tile(R.string.tile_pressure, pressure(c.pressureHpa), stringResource(HomeLogic.pressureLevel(c.pressureHpa).labelRes())),
        Tile(R.string.tile_uv_today, uvMax.roundToInt().toString(), stringResource(HomeLogic.uvLevel(uvMax).labelRes())),
        Tile(
            R.string.tile_visibility,
            if (c.visibilityM < 1000) "${String.format(loc, "%.1f", c.visibilityM / 1000)} $km" else "${(c.visibilityM / 1000).roundToInt()} $km",
            stringResource(HomeLogic.visibilityLevel(c.visibilityM).labelRes()),
        ),
        Tile(R.string.tile_precipitation, precipitation(c.precipitationMm), stringResource(R.string.tile_precip_today, precipitation(today?.precipitationSumMm ?: 0.0))),
    )
    Card(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), gap = 0.dp) {
        tiles.chunked(2).forEachIndexed { i, row ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(wc.line))
            Row(Modifier.fillMaxWidth()) {
                row.forEach { t ->
                    Column(Modifier.weight(1f).padding(vertical = 14.dp).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(t.key), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = wc.ink2)
                        // "775 мм рт. ст.": the number large, the unit smaller so long units fit half the width.
                        val number = t.value.substringBefore(' ')
                        val unit = t.value.substringAfter(' ', "")
                        Text(
                            buildAnnotatedString {
                                append(number)
                                if (unit.isNotEmpty()) withStyle(SpanStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium)) { append(" $unit") }
                            },
                            fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = wc.ink,
                        )
                        Text(t.sub, fontSize = 13.sp, color = wc.mute)
                    }
                }
            }
        }
    }
}

private fun mmText(v: Double, loc: Locale) = if (v < 0.05) "0" else String.format(loc, "%.1f", v)

// ---------------------------------------------------------------- sun and moon

@Composable
private fun SunMoonCard(f: Forecast, moon: MoonInfo?) {
    val today = f.daily.firstOrNull()
    val fmt = timeFormatter()
    Card(padding = PaddingValues(16.dp), gap = 12.dp) {
        SectionTitle(R.string.sun_moon_title)
        val rise = today?.sunrise
        val set = today?.sunset
        if (rise != null && set != null) {
            val dayFrom = rise.toLocalTime().toSecondOfDay() / 86400f
            val dayTo = set.toLocalTime().toSecondOfDay() / 86400f
            val sunAt = HomeLogic.dayProgress(f.current.time, rise, set)
            Box(Modifier.fillMaxWidth().height(36.dp)) { SunTrack(dayFrom, dayTo, sunAt) }
            val len = Duration.between(rise, set)
            val riseText = stringResource(R.string.sunrise_at, rise.format(fmt))
            val lengthText = stringResource(R.string.day_length, len.toHours().toInt(), len.toMinutesPart())
            val setText = stringResource(R.string.sunset_at, set.format(fmt))
            // The three in one line only if they fit with gaps between them (large font, "8:26 AM",
            // a longer language): otherwise the day length moves under sunrise and sunset.
            val measurer = rememberTextMeasurer()
            val style = LocalTextStyle.current.merge(androidx.compose.ui.text.TextStyle(fontSize = 14.sp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = with(LocalDensity.current) { 16.dp.roundToPx() }
                val oneLine = listOf(riseText, lengthText, setText).sumOf { measurer.measure(it, style).size.width } + gap * 2 <= constraints.maxWidth
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // FlowRow: if even sunrise and sunset don't fit side by side, sunset goes under, whole.
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(riseText, fontSize = 14.sp, color = wc.ink)
                        if (oneLine) Text(lengthText, fontSize = 14.sp, color = wc.mute)
                        Text(setText, fontSize = 14.sp, color = wc.ink)
                    }
                    if (!oneLine) Text(lengthText, Modifier.fillMaxWidth(), fontSize = 14.sp, color = wc.mute, textAlign = TextAlign.Center)
                }
            }
        } else if (today != null) {
            Text(stringResource(if (today.daylightSeconds > 43200) R.string.polar_day else R.string.polar_night), fontSize = 14.sp, color = wc.ink)
        }
        if (moon != null) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(wc.line))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WeatherIcon(WeatherCondition.CLEAR_NIGHT, size = 56.dp, moonPhase = moon.phase)
                Column {
                    Text(
                        stringResource(R.string.moon_line, stringResource(moon.name.labelRes()), (moon.illumination * 100).roundToInt()),
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = wc.ink,
                    )
                    val loc = locale()
                    val dayMonth = DateTimeFormatter.ofPattern("d MMMM", loc)
                    val next = if (moon.nextNewMoon <= moon.nextFullMoon) stringResource(R.string.moon_next_new, moon.nextNewMoon.format(dayMonth))
                    else stringResource(R.string.moon_next_full, moon.nextFullMoon.format(dayMonth))
                    Text(next, fontSize = 14.sp, color = wc.mute)
                }
            }
        }
    }
}

@Composable
private fun SunTrack(from: Float, to: Float, sunAt: Float?) {
    val track = wc.track
    val warm = wc.warm
    val card = wc.card
    Canvas(Modifier.fillMaxSize()) {
        val y = size.height / 2
        val w = 4.dp.toPx()
        drawLine(track, Offset(0f, y), Offset(size.width, y), w, StrokeCap.Round)
        drawLine(warm, Offset(size.width * from, y), Offset(size.width * to, y), w, StrokeCap.Round)
        if (sunAt != null) {
            val x = size.width * (from + (to - from) * sunAt)
            drawCircle(card, 8.dp.toPx(), Offset(x, y))
            drawCircle(warm, 5.dp.toPx(), Offset(x, y))
        }
    }
}

// ---------------------------------------------------------------- air quality

@Composable
private fun AirCard(air: AirQuality, pollenNote: Boolean) {
    val level = air.level ?: return
    val loc = locale()
    Card(padding = PaddingValues(16.dp), gap = 10.dp) {
        HeaderWithHint(R.string.air_title, stringResource(R.string.air_index))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val (bg, ink) = aqiColors(level, wc.dark)
            Text(
                air.europeanAqi.toString(),
                Modifier.background(bg, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink,
            )
            // One line: a long word ("Удовлетворительное") shrinks a little at large font sizes instead of breaking.
            BasicText(
                stringResource(level.labelRes()), maxLines = 1,
                style = androidx.compose.ui.text.TextStyle(fontFamily = Onest, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = wc.ink),
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 16.sp),
            )
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("PM2.5" to air.pm25, "PM10" to air.pm10, "NO₂" to air.no2, "O₃" to air.o3).forEach { (k, v) ->
                Column(Modifier.weight(1f)) {
                    Text(k, fontSize = 13.sp, color = wc.ink2)
                    Text(v?.let { if (it < 10) String.format(loc, "%.1f", it) else it.roundToInt().toString() } ?: "—", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = wc.ink2)
                }
            }
        }
        // In season pollen has its own card; out of season one quiet line says so.
        if (pollenNote) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(wc.line))
            Text(stringResource(R.string.pollen_none), fontSize = 12.sp, color = wc.mute)
        }
    }
}

/** Pollen in season: each kind in the air with its level. */
@Composable
private fun PollenCard(p: Pollen) {
    val rows = listOf(
        Triple(PollenKind.ALDER, R.string.pollen_alder, p.alder), Triple(PollenKind.BIRCH, R.string.pollen_birch, p.birch),
        Triple(PollenKind.GRASS, R.string.pollen_grass, p.grass), Triple(PollenKind.MUGWORT, R.string.pollen_mugwort, p.mugwort),
        Triple(PollenKind.RAGWEED, R.string.pollen_ragweed, p.ragweed),
    ).mapNotNull { (k, name, v) -> HomeLogic.pollenLevel(k, v)?.let { Triple(name, v!!, it) } }
    Card(padding = PaddingValues(16.dp), gap = 10.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SectionTitle(R.string.pollen_title)
            Text(stringResource(R.string.pollen_unit), fontSize = 13.sp, color = wc.mute)
        }
        rows.forEach { (name, grains, level) ->
            val color = when (level) {
                PollenLevel.LOW -> Color(0xFF3FA66B)
                PollenLevel.MODERATE -> Color(0xFFE0B020)
                PollenLevel.HIGH -> Color(0xFFE5772E)
                PollenLevel.VERY_HIGH -> Color(0xFFD0473C)
            }
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(name).replaceFirstChar { it.titlecase() }, Modifier.width(96.dp), fontSize = 15.sp, color = wc.ink)
                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(wc.track)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((level.ordinal + 1) / 4f).background(color, RoundedCornerShape(4.dp)))
                }
                Text(
                    "${stringResource(level.labelRes())} · ${grains.roundToInt()}",
                    Modifier.widthIn(min = 120.dp), fontSize = 13.sp, color = wc.ink2, textAlign = TextAlign.End,
                )
            }
        }
    }
}

@StringRes
private fun PollenLevel.labelRes(): Int = when (this) {
    PollenLevel.LOW -> R.string.pollen_low
    PollenLevel.MODERATE -> R.string.pollen_moderate
    PollenLevel.HIGH -> R.string.pollen_high
    PollenLevel.VERY_HIGH -> R.string.pollen_very_high
}

private fun aqiColors(level: AqiLevel, dark: Boolean): Pair<Color, Color> = if (!dark) when (level) {
    AqiLevel.GOOD -> Color(0xFFD8F3EA) to Color(0xFF0D6B4F)
    AqiLevel.FAIR -> Color(0xFFE6F4D4) to Color(0xFF3C6B12)
    AqiLevel.MODERATE -> Color(0xFFFFF3C4) to Color(0xFF5C4300)
    AqiLevel.POOR -> Color(0xFFFFE2CC) to Color(0xFF8A3B00)
    AqiLevel.VERY_POOR -> Color(0xFFFFD9D9) to Color(0xFF8F1D1D)
    AqiLevel.EXTREMELY_POOR -> Color(0xFFEEDAF4) to Color(0xFF5D1F73)
} else when (level) {
    AqiLevel.GOOD -> Color(0xFF123D30) to Color(0xFF8FE0C3)
    AqiLevel.FAIR -> Color(0xFF26391A) to Color(0xFFB9E08F)
    AqiLevel.MODERATE -> Color(0xFF3B3214) to Color(0xFFFFE08A)
    AqiLevel.POOR -> Color(0xFF45261A) to Color(0xFFFFB98A)
    AqiLevel.VERY_POOR -> Color(0xFF481E1E) to Color(0xFFFFA3A3)
    AqiLevel.EXTREMELY_POOR -> Color(0xFF3A1F45) to Color(0xFFE0A8F2)
}

// ---------------------------------------------------------------- radar link, failure

@Composable
private fun RadarLink(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(wc.card)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LineIcon(RADAR, Modifier.size(22.dp), wc.accent)
        Text(stringResource(R.string.radar_link), Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = wc.ink)
        LineIcon(CHEVRON, Modifier.size(20.dp), wc.ink, strokeWidth = 2f)
    }
}

// ---------------------------------------------------------------- building blocks

/** A white (dark: graphite) rounded section of the main screen. */
@Composable
internal fun Card(padding: PaddingValues, gap: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(wc.card, RoundedCornerShape(20.dp)).padding(padding),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

@Composable
internal fun SectionTitle(@StringRes res: Int, modifier: Modifier = Modifier) {
    Text(stringResource(res), modifier.semantics { heading() }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = wc.ink2)
}

/** A row of short facts that wraps instead of squeezing on narrow phones. */
@Composable
private fun FlowLine(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

internal const val MENU = "M4 7h16M4 12h16M4 17h10"
/** Settings: an 8-tooth gear with a hub hole (24x24, drawn as an outline). */
internal const val GEAR = "M18.69 9.95L21.14 10.31L21.14 13.69L18.69 14.05L18.18 15.29L19.66 17.27L17.27 19.66L15.29 18.18L14.05 18.69L13.69 21.14L10.31 21.14L9.95 18.69L8.71 18.18L6.73 19.66L4.34 17.27L5.82 15.29L5.31 14.05L2.86 13.69L2.86 10.31L5.31 9.95L5.82 8.71L4.34 6.73L6.73 4.34L8.71 5.82L9.95 5.31L10.31 2.86L13.69 2.86L14.05 5.31L15.29 5.82L17.27 4.34L19.66 6.73L18.18 8.71ZM12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z"
internal const val ARROW = "M12 2l7 19-7-4-7 4z"
internal const val RADAR = "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18zM12 7a5 5 0 1 0 0 10a5 5 0 1 0 0-10zM12 12l6-6"
internal const val CHEVRON = "M9 5l7 7-7 7"

/** Small line icons from the mockup, on a 24×24 grid. */
@Composable
internal fun LineIcon(d: String, modifier: Modifier, color: Color, fill: Boolean = false, strokeWidth: Float = 1.8f) {
    val path = remember(d) { PathParser().parsePathString(d).toPath() }
    Canvas(modifier) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            if (fill) drawPath(path, color)
            else drawPath(path, color, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
internal fun locale(): Locale = LocalConfiguration.current.locales[0]

@Composable
internal fun timeFormatter(): DateTimeFormatter {
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val loc = locale()
    return remember(is24, loc) { DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a", loc) }
}

// ---------------------------------------------------------------- labels

@StringRes
fun WeatherCondition.labelRes(): Int = when (this) {
    WeatherCondition.CLEAR_DAY -> R.string.cond_clear_day
    WeatherCondition.CLEAR_NIGHT -> R.string.cond_clear_night
    WeatherCondition.PARTLY_DAY -> R.string.cond_partly_day
    WeatherCondition.PARTLY_NIGHT -> R.string.cond_partly_night
    WeatherCondition.CLOUDY -> R.string.cond_cloudy
    WeatherCondition.OVERCAST -> R.string.cond_overcast
    WeatherCondition.FOG -> R.string.cond_fog
    WeatherCondition.RIME_FOG -> R.string.cond_rime_fog
    WeatherCondition.DRIZZLE -> R.string.cond_drizzle
    WeatherCondition.FREEZING_DRIZZLE -> R.string.cond_freezing_drizzle
    WeatherCondition.RAIN -> R.string.cond_rain
    WeatherCondition.HEAVY_RAIN -> R.string.cond_heavy_rain
    WeatherCondition.FREEZING_RAIN -> R.string.cond_freezing_rain
    WeatherCondition.SLEET -> R.string.cond_sleet
    WeatherCondition.SNOW -> R.string.cond_snow
    WeatherCondition.HEAVY_SNOW -> R.string.cond_heavy_snow
    WeatherCondition.SNOW_GRAINS -> R.string.cond_snow_grains
    WeatherCondition.HAIL -> R.string.cond_hail
    WeatherCondition.THUNDER -> R.string.cond_thunder
    WeatherCondition.THUNDER_HAIL -> R.string.cond_thunder_hail
    WeatherCondition.WIND -> R.string.cond_wind
    WeatherCondition.BLIZZARD -> R.string.cond_blizzard
}

@StringRes
private fun MoonPhaseName.labelRes(): Int = when (this) {
    MoonPhaseName.NEW -> R.string.moon_new
    MoonPhaseName.WAXING_CRESCENT -> R.string.moon_waxing_crescent
    MoonPhaseName.FIRST_QUARTER -> R.string.moon_first_quarter
    MoonPhaseName.WAXING_GIBBOUS -> R.string.moon_waxing_gibbous
    MoonPhaseName.FULL -> R.string.moon_full
    MoonPhaseName.WANING_GIBBOUS -> R.string.moon_waning_gibbous
    MoonPhaseName.LAST_QUARTER -> R.string.moon_last_quarter
    MoonPhaseName.WANING_CRESCENT -> R.string.moon_waning_crescent
}

@StringRes
private fun AqiLevel.labelRes(): Int = when (this) {
    AqiLevel.GOOD -> R.string.aqi_good
    AqiLevel.FAIR -> R.string.aqi_fair
    AqiLevel.MODERATE -> R.string.aqi_moderate
    AqiLevel.POOR -> R.string.aqi_poor
    AqiLevel.VERY_POOR -> R.string.aqi_very_poor
    AqiLevel.EXTREMELY_POOR -> R.string.aqi_extremely_poor
}

@StringRes
private fun UvLevel.labelRes(): Int = when (this) {
    UvLevel.LOW -> R.string.uv_low
    UvLevel.MODERATE -> R.string.uv_moderate
    UvLevel.HIGH -> R.string.uv_high
    UvLevel.VERY_HIGH -> R.string.uv_very_high
    UvLevel.EXTREME -> R.string.uv_extreme
}

@StringRes
private fun PressureLevel.labelRes(): Int = when (this) {
    PressureLevel.LOW -> R.string.pressure_low
    PressureLevel.NORMAL -> R.string.pressure_normal
    PressureLevel.HIGH -> R.string.pressure_high
}

@StringRes
private fun VisibilityLevel.labelRes(): Int = when (this) {
    VisibilityLevel.VERY_POOR -> R.string.vis_very_poor
    VisibilityLevel.POOR -> R.string.vis_poor
    VisibilityLevel.MODERATE -> R.string.vis_moderate
    VisibilityLevel.GOOD -> R.string.vis_good
    VisibilityLevel.EXCELLENT -> R.string.vis_excellent
}
