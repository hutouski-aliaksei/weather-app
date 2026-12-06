package dev.weatherapp.ui.search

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.weatherapp.R
import dev.weatherapp.core.model.Place
import dev.weatherapp.ui.AppViewModel
import dev.weatherapp.ui.Pages
import dev.weatherapp.ui.home.LineIcon
import dev.weatherapp.ui.home.RoundButton
import dev.weatherapp.ui.theme.Onest
import dev.weatherapp.ui.theme.wc

private const val BACK = "M15 5l-7 7 7 7"
private const val CLEAR = "M6 6l12 12M18 6L6 18"
private const val TARGET = "M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8zM12 2v3M12 19v3M2 12h3M19 12h3"
private const val BOOKMARK = "M6 3h12v18l-6-4-6 4z"

@Composable
fun SearchScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpened: () -> Unit,
    onUseLocation: () -> Unit,
) {
    val search by vm.search.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val field = rememberTextFieldState(search.query)
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(vm::setQuery) }

    Column(
        Modifier.fillMaxSize().background(wc.bg)
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars).union(WindowInsets.ime))
            .padding(horizontal = 16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundButton(BACK, stringResource(R.string.cd_back), onBack)
            val label = stringResource(R.string.search_label)
            Row(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp)).background(wc.card).padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (search.query.isEmpty()) Text(stringResource(R.string.search_hint), fontSize = 17.sp, color = wc.mute, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicTextField(
                        state = field,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = TextStyle(fontFamily = Onest, fontSize = 17.sp, color = wc.ink),
                        cursorBrush = SolidColor(wc.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = label },
                    )
                }
                if (search.query.isNotEmpty()) {
                    val clear = stringResource(R.string.cd_clear)
                    Box(
                        Modifier.size(44.dp).clickable(onClickLabel = clear) { field.clearText() }.semantics { contentDescription = clear },
                        contentAlignment = Alignment.Center,
                    ) { LineIcon(CLEAR, Modifier.size(18.dp), wc.mute, strokeWidth = 2f) }
                }
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(wc.accentSoft).clickable(onClick = onUseLocation).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LineIcon(TARGET, Modifier.size(20.dp), wc.accentInk, strokeWidth = 2f)
                Text(stringResource(R.string.detect_location), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = wc.accentInk)
            }

            val q = search.query.trim()
            if (q.length >= 2) {
                Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.results_title), Modifier.semantics { heading() }, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = wc.ink2)
                    if (search.searching) CircularProgressIndicator(Modifier.size(16.dp), color = wc.accent, strokeWidth = 2.dp)
                }
                when {
                    search.failed -> Text(stringResource(R.string.search_failed), Modifier.padding(horizontal = 4.dp), fontSize = 14.sp, color = wc.mute)
                    search.results.isEmpty() && !search.searching -> Text(stringResource(R.string.search_nothing), Modifier.padding(horizontal = 4.dp), fontSize = 14.sp, color = wc.mute)
                    search.results.isNotEmpty() -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(wc.card).padding(horizontal = 16.dp)) {
                        search.results.forEachIndexed { i, place ->
                            ResultRow(
                                place = place,
                                saved = state.bookmarks.any { it.id == place.id },
                                onOpen = { vm.open(place); onOpened() },
                                onBookmark = { vm.toggleBookmark(place) },
                            )
                            if (i < search.results.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(wc.line))
                        }
                    }
                }
            }
            Text(stringResource(R.string.search_tip), Modifier.padding(horizontal = 4.dp), fontSize = 13.sp, lineHeight = 19.sp, color = wc.mute)
        }
    }
}

@Composable
private fun ResultRow(place: Place, saved: Boolean, onOpen: () -> Unit, onBookmark: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(place.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = wc.ink)
            Pages.subtitle(place).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 13.sp, color = wc.mute) }
        }
        val label = stringResource(if (saved) R.string.cd_bookmark_remove else R.string.cd_bookmark_add, place.name)
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(wc.bg).clickable(onClickLabel = label, onClick = onBookmark)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) { LineIcon(BOOKMARK, Modifier.size(20.dp), wc.accent, fill = saved, strokeWidth = 2f) }
    }
}
