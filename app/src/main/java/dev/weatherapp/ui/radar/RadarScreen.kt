package dev.weatherapp.ui.radar

import android.os.Bundle
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.weatherapp.R
import dev.weatherapp.core.model.Place
import dev.weatherapp.data.remote.RadarFrame
import dev.weatherapp.data.remote.RainViewerClient
import dev.weatherapp.ui.home.LineIcon
import dev.weatherapp.ui.theme.wc
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.geojson.Point
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val BACK = "M15 5l-7 7 7 7"
private const val TARGET = "M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8zM12 2v3M12 19v3M2 12h3M19 12h3"
private const val PLAY = "M8 5v14l11-7z"
private const val PAUSE = "M7 5h3v14H7zM14 5h3v14h-3z"

private const val LIGHT_STYLE = "https://tiles.openfreemap.org/styles/positron"
private const val DARK_STYLE = "https://tiles.openfreemap.org/styles/dark"

/** Opacity of the visible radar frame: the map stays readable under heavy rain. */
private const val RAIN_OPACITY = 0.75f

/**
 * Precipitation radar: OpenFreeMap base map with RainViewer frames of the last two hours on top.
 * All frames are added as layers at once (hidden ones at opacity 0) so their tiles load in advance
 * and the animation does not flicker, as RainViewer recommends.
 */
@Composable
fun RadarScreen(center: Place?, myLocation: Place?, onBack: () -> Unit, vm: RadarViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val dark = wc.dark
    val language = LocalConfiguration.current.locales[0].language
    LaunchedEffect(Unit) { vm.load() }

    // Animation: 0.6 s per frame, a longer pause on the latest one.
    LaunchedEffect(state.playing, state.frames) {
        while (state.playing && state.frames.size > 1) {
            delay(if (state.index == state.frames.lastIndex) 1500 else 600)
            vm.step()
        }
    }

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(Bundle()) }
    }
    MapLifecycle(mapView)

    LaunchedEffect(mapView, dark) {
        style = null
        mapView.getMapAsync { m ->
            map = m
            m.uiSettings.apply {
                isLogoEnabled = false
                isAttributionEnabled = false // shown in the panel instead
                isRotateGesturesEnabled = false
                isTiltGesturesEnabled = false
            }
            m.setMinZoomPreference(3.0)
            m.setMaxZoomPreference(10.0) // radar tiles stop at zoom 7; beyond 10 they are just big pixels
            val target = center ?: myLocation
            m.cameraPosition = CameraPosition.Builder()
                .target(LatLng(target?.latitude ?: 55.2, target?.longitude ?: 23.9))
                .zoom(if (target != null) 7.0 else 5.6)
                .build()
            m.setStyle(Style.Builder().fromUri(if (dark) DARK_STYLE else LIGHT_STYLE)) { s ->
                localizeLabels(s, language)
                style = s
            }
        }
    }

    // Radar frames as raster layers; replaced when a newer frame list arrives.
    LaunchedEffect(style, state.frames) {
        val s = style ?: return@LaunchedEffect
        s.layers.filter { it.id.startsWith("radar-") }.forEach { s.removeLayer(it) }
        s.sources.filter { it.id.startsWith("radar-") }.forEach { s.removeSource(it) }
        state.frames.forEachIndexed { i, frame -> addFrame(s, i, frame) }
        center?.let { addMarker(s, it, accentFor(dark)) }
    }
    LaunchedEffect(style, state.frames, state.index) {
        val s = style ?: return@LaunchedEffect
        state.frames.indices.forEach { i ->
            (s.getLayer("radar-$i") as? RasterLayer)?.setProperties(PropertyFactory.rasterOpacity(if (i == state.index) RAIN_OPACITY else 0f))
        }
    }

    Box(Modifier.fillMaxSize().background(wc.bg)) {
        AndroidView({ mapView }, Modifier.fillMaxSize())

        Column(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FloatingButton(BACK, stringResource(R.string.cd_back), onClick = onBack)
                Box(
                    Modifier.weight(1f).height(44.dp).shadow(2.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp))
                        .background(wc.card).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { Text(stringResource(R.string.radar_link), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = wc.ink) }
                val goTo = myLocation ?: center
                if (goTo != null) {
                    FloatingButton(TARGET, stringResource(R.string.cd_to_my_location), tint = wc.accent) {
                        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(goTo.latitude, goTo.longitude), 7.5))
                    }
                }
            }
            Column(Modifier.align(Alignment.End), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ZoomButton("+", stringResource(R.string.cd_zoom_in)) { map?.animateCamera(CameraUpdateFactory.zoomIn()) }
                ZoomButton("−", stringResource(R.string.cd_zoom_out)) { map?.animateCamera(CameraUpdateFactory.zoomOut()) }
            }
        }

        BottomPanel(
            state = state,
            onToggle = vm::togglePlay,
            onSeek = vm::show,
            onRetry = { vm.load(force = true) },
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars).padding(12.dp),
        )
    }
}

private fun accentFor(dark: Boolean) = if (dark) Color(0xFF6FA0FF) else Color(0xFF2F6FD6)

private fun addFrame(style: Style, i: Int, frame: RadarFrame) {
    val tiles = TileSet("2.2.0", frame.tileUrl).apply {
        minZoom = 0f
        maxZoom = RainViewerClient.MAX_ZOOM.toFloat()
    }
    style.addSource(RasterSource("radar-src-$i", tiles, 256))
    val layer = RasterLayer("radar-$i", "radar-src-$i").withProperties(
        PropertyFactory.rasterOpacity(0f),
        PropertyFactory.rasterFadeDuration(0f),
        PropertyFactory.rasterResampling("linear"),
    )
    // Under the place names, so towns stay readable through the rain.
    val firstLabel = style.layers.firstOrNull { it is SymbolLayer }?.id
    if (firstLabel != null) style.addLayerBelow(layer, firstLabel) else style.addLayer(layer)
}

private fun addMarker(style: Style, place: Place, color: Color) {
    style.getLayer("radar-marker")?.let { style.removeLayer(it) }
    style.getSource("radar-marker-src")?.let { style.removeSource(it) }
    style.addSource(GeoJsonSource("radar-marker-src", Point.fromLngLat(place.longitude, place.latitude)))
    style.addLayer(
        CircleLayer("radar-marker", "radar-marker-src").withProperties(
            PropertyFactory.circleRadius(6f),
            PropertyFactory.circleColor(color.toArgb()),
            PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE),
            PropertyFactory.circleStrokeWidth(2.5f),
        ),
    )
}

/** Place names in the UI language where OpenStreetMap has them ("name:ru"), otherwise the local name. */
private fun localizeLabels(style: Style, language: String) {
    val localized = Expression.coalesce(Expression.get("name:$language"), Expression.get("name"))
    style.layers.filterIsInstance<SymbolLayer>().forEach { layer ->
        if (layer.textField.expression?.toString()?.contains("name") == true) {
            layer.setProperties(PropertyFactory.textField(localized))
        }
    }
}

/** MapView needs the activity lifecycle forwarded to it. */
@Composable
private fun MapLifecycle(mapView: MapView) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStart()
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            owner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }
}

@Composable
private fun FloatingButton(icon: String, label: String, tint: Color = wc.ink, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(wc.card)
            .clickable(onClickLabel = label, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { LineIcon(icon, Modifier.size(20.dp), tint, strokeWidth = 2f) }
}

@Composable
private fun ZoomButton(text: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).shadow(2.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).background(wc.card)
            .clickable(onClickLabel = label, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 22.sp, color = wc.ink) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BottomPanel(state: RadarState, onToggle: () -> Unit, onSeek: (Int) -> Unit, onRetry: () -> Unit, modifier: Modifier) {
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val fmt = remember(is24) { DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a").withZone(ZoneId.systemDefault()) }
    Column(
        modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(wc.card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            state.failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.radar_failed), Modifier.weight(1f), fontSize = 14.sp, color = wc.ink)
                TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
            state.frames.isEmpty() -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), color = wc.accent, strokeWidth = 2.dp)
                Text(stringResource(R.string.radar_loading), fontSize = 14.sp, color = wc.mute)
            }
            else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val label = stringResource(if (state.playing) R.string.cd_pause else R.string.cd_play)
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(wc.accent).clickable(onClickLabel = label, onClick = onToggle)
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) { LineIcon(if (state.playing) PAUSE else PLAY, Modifier.size(18.dp), Color.White, fill = true) }
                Column(Modifier.weight(1f)) {
                    val frame = state.frames[state.index]
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Text(fmt.format(frame.time), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = wc.ink)
                        Text(agoText(frame.time), fontSize = 13.sp, color = wc.mute)
                    }
                    val slider = remember(state.frames.size) {
                        SliderState(
                            state.index.toFloat(),
                            (state.frames.size - 2).coerceAtLeast(0),
                            0f..state.frames.lastIndex.toFloat().coerceAtLeast(1f),
                        )
                    }
                    LaunchedEffect(state.index) { slider.value = state.index.toFloat() }
                    Slider(
                        state = slider,
                        onValueChange = { v -> slider.value = v; onSeek(Math.round(v)) },
                        colors = SliderDefaults.colors(
                            thumbColor = wc.accent, activeTrackColor = wc.accent, inactiveTrackColor = wc.track,
                            activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
                        ),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val last = state.frames.lastIndex
                        listOf(0, last / 3, last * 2 / 3, last).distinct().forEach { i ->
                            Text(fmt.format(state.frames[i].time), fontSize = 11.sp, color = wc.mute)
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.radar_light), fontSize = 12.sp, color = wc.mute)
            Box(
                Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(
                    Brush.horizontalGradient(
                        // RainViewer "Universal Blue" (rainviewer.com/files/rainviewer_api_colors_table.csv):
                        // drizzle is sand, then light blue, blue, yellow, orange, red and pink for hail-level echoes.
                        listOf(
                            Color(0xFFDED097), Color(0xFF88DDEE), Color(0xFF00A3E0), Color(0xFF005588),
                            Color(0xFFFFEE00), Color(0xFFFF8100), Color(0xFFC10000), Color(0xFFFF77FF),
                        ),
                    ),
                ),
            )
            Text(stringResource(R.string.radar_heavy), fontSize = 12.sp, color = wc.mute)
        }
        Text(stringResource(R.string.radar_attribution), fontSize = 11.sp, color = wc.mute)
    }
}

@Composable
private fun agoText(time: Instant): String {
    val minutes = Duration.between(time, Instant.now()).toMinutes().coerceAtLeast(0)
    return if (minutes < 5) stringResource(R.string.radar_just_now) else stringResource(R.string.radar_minutes_ago, minutes)
}
