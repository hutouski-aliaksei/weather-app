package dev.weatherapp

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.weatherapp.ui.AppViewModel
import dev.weatherapp.ui.CurrentLocation
import dev.weatherapp.ui.home.HomeScreen
import dev.weatherapp.ui.locations.LocationsScreen
import dev.weatherapp.ui.radar.RadarScreen
import dev.weatherapp.ui.search.SearchScreen
import dev.weatherapp.ui.theme.WeatherTheme

private enum class Screen { HOME, LOCATIONS, SEARCH, RADAR }

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WeatherTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
                // Search opened from the locations list returns there; from the main screen, home.
                var searchFrom by rememberSaveable { mutableStateOf(Screen.HOME) }

                val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    vm.onPermissionResult(granted)
                }
                val requestLocation: () -> Unit = {
                    val coarse = Manifest.permission.ACCESS_COARSE_LOCATION
                    // After a second refusal Android stops showing the dialog: send the user to app settings.
                    if (!state.locationAsked || shouldShowRequestPermissionRationale(coarse)) permission.launch(coarse)
                    else startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                }
                // First launch: ask once, right away, so "my location" just works.
                LaunchedEffect(state.ready, state.current, state.locationAsked) {
                    if (state.ready && state.current == CurrentLocation.NoPermission && !state.locationAsked) {
                        permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }

                BackHandler(enabled = screen != Screen.HOME) {
                    screen = if (screen == Screen.SEARCH) searchFrom else Screen.HOME
                }
                when (screen) {
                    Screen.HOME -> HomeScreen(
                        vm = vm,
                        onLocations = { screen = Screen.LOCATIONS },
                        onSearch = { searchFrom = Screen.HOME; screen = Screen.SEARCH },
                        onRadar = { screen = Screen.RADAR },
                        requestLocation = requestLocation,
                    )
                    Screen.RADAR -> RadarScreen(
                        center = state.pages.getOrNull(state.selected)?.place,
                        myLocation = (state.current as? CurrentLocation.Ready)?.place,
                        onBack = { screen = Screen.HOME },
                    )
                    Screen.LOCATIONS -> LocationsScreen(
                        vm = vm,
                        onBack = { screen = Screen.HOME },
                        onSearch = { searchFrom = Screen.LOCATIONS; screen = Screen.SEARCH },
                        onOpen = { screen = Screen.HOME },
                        requestLocation = requestLocation,
                    )
                    Screen.SEARCH -> SearchScreen(
                        vm = vm,
                        onBack = { screen = searchFrom },
                        onOpened = { screen = Screen.HOME },
                        onUseLocation = {
                            vm.setUseLocation(true)
                            if (state.current == CurrentLocation.NoPermission || state.current == CurrentLocation.Disabled) requestLocation()
                            screen = Screen.HOME
                        },
                    )
                }
            }
        }
    }
}
