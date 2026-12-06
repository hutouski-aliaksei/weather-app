package dev.weatherapp.ui.locations

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.weatherapp.R
import dev.weatherapp.core.model.Place
import dev.weatherapp.ui.AppViewModel
import dev.weatherapp.ui.CurrentLocation
import dev.weatherapp.ui.ForecastState
import dev.weatherapp.ui.Pages
import dev.weatherapp.ui.home.ARROW
import dev.weatherapp.ui.home.LineIcon
import dev.weatherapp.ui.home.RoundButton
import dev.weatherapp.ui.home.labelRes
import dev.weatherapp.ui.home.temp
import dev.weatherapp.ui.icons.WeatherIcon
import dev.weatherapp.ui.theme.wc
import kotlin.math.roundToInt

private const val BACK = "M15 5l-7 7 7 7"
internal const val SEARCH = "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14zM20 20l-4-4"
private const val PLUS = "M12 5v14M5 12h14"
private const val HANDLE_ROW_DP = 76

@Composable
fun LocationsScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpen: () -> Unit,
    requestLocation: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.bookmarks) { state.bookmarks.forEach(vm::ensureForecast) }
    (state.current as? CurrentLocation.Ready)?.place?.let { p -> LaunchedEffect(p.id) { vm.ensureForecast(p) } }

    Column(
        Modifier.fillMaxSize().background(wc.bg).windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundButton(BACK, stringResource(R.string.cd_back), onBack)
            Text(stringResource(R.string.locations_title), Modifier.weight(1f).semantics { heading() }, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = wc.ink)
            if (state.bookmarks.isNotEmpty()) {
                Box(
                    Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(wc.card).clickable { editing = !editing }.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(if (editing) R.string.done else R.string.edit), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = wc.accentInk)
                }
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SearchField(onSearch)
            CurrentCard(state.useLocation, state.current, state.forecasts, onOpen = { vm.select(0); onOpen() },
                onEnable = { vm.setUseLocation(true); requestLocation() }, requestLocation = requestLocation)
            Text(stringResource(R.string.bookmarks_title), Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() }, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = wc.ink2)
            if (state.bookmarks.isEmpty()) {
                Text(stringResource(R.string.bookmarks_empty), Modifier.padding(horizontal = 4.dp), fontSize = 14.sp, color = wc.mute)
            } else {
                BookmarkList(
                    places = state.bookmarks,
                    forecasts = state.forecasts,
                    editing = editing,
                    onOpen = { vm.selectPlace(it.id); onOpen() },
                    onMove = vm::moveBookmark,
                    onDelete = { vm.removeBookmark(it.id) },
                )
                Text(stringResource(R.string.bookmarks_hint), Modifier.padding(horizontal = 4.dp), fontSize = 13.sp, lineHeight = 19.sp, color = wc.mute)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp))
                .background(wc.accent).clickable(onClick = onSearch),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineIcon(PLUS, Modifier.size(20.dp), Color.White, strokeWidth = 2.2f)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.add_location), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
    }
}

@Composable
private fun SearchField(onSearch: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(wc.card).clickable(onClick = onSearch).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LineIcon(SEARCH, Modifier.size(20.dp), wc.mute, strokeWidth = 2f)
        Text(stringResource(R.string.search_hint), fontSize = 16.sp, color = wc.mute, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The dark "my location" card from the mockup. */
@Composable
private fun CurrentCard(
    useLocation: Boolean,
    current: CurrentLocation,
    forecasts: Map<String, ForecastState>,
    onOpen: () -> Unit,
    onEnable: () -> Unit,
    requestLocation: () -> Unit,
) {
    val ink = if (wc.dark) wc.ink else Color.White
    val sub = if (wc.dark) wc.mute else Color(0xFFB9C0C8)
    val bg = if (wc.dark) wc.card else Color(0xFF16181B)
    val place = (current as? CurrentLocation.Ready)?.place
    val action: () -> Unit = when {
        !useLocation -> onEnable
        current is CurrentLocation.NoPermission -> requestLocation
        else -> onOpen
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg).clickable(onClick = action).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LineIcon(ARROW, Modifier.size(12.dp), Color(0xFF6FA0FF), fill = true)
                Text(stringResource(R.string.my_location), fontSize = 13.sp, color = sub)
            }
            val f = place?.let { forecasts[it.id]?.forecast }
            when {
                !useLocation -> {
                    Text(stringResource(R.string.current_off_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ink)
                    Text(stringResource(R.string.turn_on), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF6FA0FF))
                }
                current is CurrentLocation.NoPermission -> {
                    Text(stringResource(R.string.no_permission_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ink)
                    Text(stringResource(R.string.allow_location), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF6FA0FF))
                }
                current is CurrentLocation.Unavailable -> Text(stringResource(R.string.location_off_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ink)
                place == null -> Text(stringResource(R.string.locating), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ink)
                else -> {
                    Text(place.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    f?.let {
                        val d = it.daily.firstOrNull()
                        Text(
                            stringResource(R.string.summary_line, stringResource(it.current.condition.labelRes()), temp(d?.maxC ?: Double.NaN), temp(d?.minC ?: Double.NaN)),
                            fontSize = 13.sp, color = sub,
                        )
                    }
                }
            }
        }
        place?.let { forecasts[it.id]?.forecast }?.let {
            Text(temp(it.current.temperatureC), fontSize = 44.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp, color = ink)
        }
    }
}

/**
 * Bookmarks with drag-to-reorder by the ⋮⋮ handle, swipe-left to delete, and in edit mode a delete
 * button. Screen readers get "move up / move down / delete" actions instead of gestures.
 */
@Composable
private fun BookmarkList(
    places: List<Place>,
    forecasts: Map<String, ForecastState>,
    editing: Boolean,
    onOpen: (Place) -> Unit,
    onMove: (Int, Int) -> Unit,
    onDelete: (Place) -> Unit,
) {
    val rowPx = with(LocalDensity.current) { HANDLE_ROW_DP.dp.toPx() }
    var dragging by remember { mutableIntStateOf(-1) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val target = if (dragging >= 0) Pages.dropIndex(dragging, (dragY / rowPx).roundToInt(), places.size) else -1
    val moveNow by rememberUpdatedState(onMove)
    val up = stringResource(R.string.action_move_up)
    val down = stringResource(R.string.action_move_down)

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(wc.card).padding(horizontal = 4.dp)) {
        places.forEachIndexed { i, place ->
            // While dragging, rows between the start and the drop point make room for the dragged one.
            val shift = when {
                dragging < 0 || i == dragging -> 0f
                i in (dragging + 1)..target -> -rowPx
                i in target until dragging -> rowPx
                else -> 0f
            }
            val deleteLabel = stringResource(R.string.cd_delete, place.name)
            key(place.id) {
                val swipe = rememberSwipeToDismissBoxState()
                LaunchedEffect(swipe.currentValue) {
                    if (swipe.currentValue == SwipeToDismissBoxValue.EndToStart) onDelete(place)
                }
                SwipeToDismissBox(
                    state = swipe,
                    enableDismissFromStartToEnd = false,
                    gesturesEnabled = dragging < 0,
                    modifier = Modifier
                        .zIndex(if (i == dragging) 1f else 0f)
                        .graphicsLayer { translationY = if (i == dragging) dragY else shift }
                        .semantics {
                            customActions = buildList {
                                if (i > 0) add(CustomAccessibilityAction(up) { onMove(i, i - 1); true })
                                if (i < places.lastIndex) add(CustomAccessibilityAction(down) { onMove(i, i + 1); true })
                                add(CustomAccessibilityAction(deleteLabel) { onDelete(place); true })
                            }
                        },
                    backgroundContent = {
                        Box(Modifier.fillMaxSize().background(Color(0xFFD0473C)).padding(end = 20.dp), contentAlignment = Alignment.CenterEnd) {
                            Text(stringResource(R.string.action_delete), color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    },
                ) {
                    BookmarkRow(
                        place = place,
                        forecast = forecasts[place.id],
                        editing = editing,
                        lifted = i == dragging,
                        showDivider = i < places.lastIndex,
                        onOpen = { onOpen(place) },
                        onDelete = { onDelete(place) },
                        handle = Modifier.pointerInput(place.id, places.size) {
                            detectDragGestures(
                                onDragStart = { dragging = places.indexOfFirst { it.id == place.id }; dragY = 0f },
                                onDragEnd = {
                                    if (dragging >= 0) moveNow(dragging, Pages.dropIndex(dragging, (dragY / rowPx).roundToInt(), places.size))
                                    dragging = -1; dragY = 0f
                                },
                                onDragCancel = { dragging = -1; dragY = 0f },
                                onDrag = { change, amount -> change.consume(); dragY += amount.y },
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BookmarkRow(
    place: Place,
    forecast: ForecastState?,
    editing: Boolean,
    lifted: Boolean,
    showDivider: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    handle: Modifier,
) {
    val f = forecast?.forecast
    Column(Modifier.fillMaxWidth().background(if (lifted) wc.accentSoft else wc.card)) {
        Row(Modifier.fillMaxWidth().height((HANDLE_ROW_DP - 1).dp), verticalAlignment = Alignment.CenterVertically) {
            val dragLabel = stringResource(R.string.cd_drag)
            Box(handle.size(width = 40.dp, height = 44.dp).semantics { contentDescription = dragLabel }, contentAlignment = Alignment.Center) {
                DragDots()
            }
            Row(
                Modifier.weight(1f).fillMaxSize().clickable(onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(place.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = wc.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = f?.let {
                        val d = it.daily.firstOrNull()
                        stringResource(R.string.summary_line, stringResource(it.current.condition.labelRes()), temp(d?.maxC ?: Double.NaN), temp(d?.minC ?: Double.NaN))
                    } ?: Pages.subtitle(place)
                    Text(sub, fontSize = 13.sp, color = wc.mute, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (editing) {
                    val label = stringResource(R.string.cd_delete, place.name)
                    Box(
                        Modifier.padding(end = 8.dp).size(36.dp).clip(CircleShape).background(Color(0xFFD0473C)).clickable(onClickLabel = label, onClick = onDelete)
                            .semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) { Box(Modifier.size(width = 14.dp, height = 2.dp).background(Color.White)) }
                } else if (f != null) {
                    WeatherIcon(f.current.condition, size = 30.dp)
                    Text(temp(f.current.temperatureC), Modifier.width(52.dp).padding(end = 12.dp), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = wc.ink, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
        }
        if (showDivider) Box(Modifier.fillMaxWidth().height(1.dp).background(wc.line))
    }
}

@Composable
private fun DragDots() {
    val c = wc.mute
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(2) { Box(Modifier.size(3.5.dp).clip(CircleShape).background(c)) }
            }
        }
    }
}
