package dev.weatherapp.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.weatherapp.BuildConfig
import dev.weatherapp.R
import dev.weatherapp.ui.home.RoundButton
import dev.weatherapp.ui.theme.wc

private const val BACK = "M15 5l-7 7 7 7"

private data class Credit(val title: String, val sub: Int, val url: String)

/** Data sources and licences: the attributions Open-Meteo (CC BY 4.0), CAMS, RainViewer and OpenStreetMap ask for. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val open = { url: String -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    val data = listOf(
        Credit("Open-Meteo.com", R.string.credit_open_meteo, "https://open-meteo.com/"),
        Credit("Copernicus CAMS", R.string.credit_cams, "https://atmosphere.copernicus.eu/"),
        Credit("RainViewer", R.string.credit_rainviewer, "https://www.rainviewer.com/"),
        Credit("OpenStreetMap", R.string.credit_osm, "https://www.openstreetmap.org/copyright"),
        Credit("OpenFreeMap · OpenMapTiles", R.string.credit_openfreemap, "https://openfreemap.org/"),
    )
    val software = listOf(
        Credit("MapLibre Native", R.string.credit_maplibre, "https://github.com/maplibre/maplibre-native"),
        Credit("Onest", R.string.credit_onest, "https://github.com/googlefonts/onest"),
        Credit("Kotlin · Jetpack · Ktor · commons-suncalc", R.string.credit_libs, "https://www.apache.org/licenses/LICENSE-2.0"),
    )
    Column(Modifier.fillMaxSize().background(wc.bg).windowInsetsPadding(WindowInsets.statusBars)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoundButton(BACK, stringResource(R.string.cd_back), onBack)
            Text(stringResource(R.string.about_title), Modifier.semantics { heading() }, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = wc.ink)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
                .windowInsetsPadding(WindowInsets.navigationBars).padding(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.about_intro, BuildConfig.VERSION_NAME), Modifier.padding(horizontal = 4.dp), fontSize = 14.sp, lineHeight = 20.sp, color = wc.ink2)
            Group(R.string.about_data) {
                data.forEachIndexed { i, c -> Link(c.title, stringResource(c.sub), last = i == data.lastIndex) { open(c.url) } }
            }
            Group(R.string.about_software) {
                software.forEachIndexed { i, c -> Link(c.title, stringResource(c.sub), last = i == software.lastIndex) { open(c.url) } }
            }
            Text(stringResource(R.string.about_disclaimer), Modifier.padding(horizontal = 4.dp), fontSize = 13.sp, lineHeight = 19.sp, color = wc.mute)
        }
    }
}
