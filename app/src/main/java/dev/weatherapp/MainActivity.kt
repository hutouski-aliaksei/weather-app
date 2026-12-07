package dev.weatherapp

import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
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
import dev.weatherapp.ui.theme.LocalUnits
import dev.weatherapp.ui.theme.LocalHome
import dev.weatherapp.ui.settings.AboutScreen
import dev.weatherapp.ui.settings.SettingsScreen
import dev.weatherapp.core.settings.ThemeMode
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration

/** [depth]: how far from the main screen, for the direction of the transition. */
private enum class Screen(val depth: Int) { HOME(0), LOCATIONS(1), SEARCH(2), RADAR(1), SETTINGS(1), ABOUT(2) }

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    /** A widget tap: show the widget's place. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFromWidget(intent)
    }

    private fun openFromWidget(intent: Intent?) {
        intent?.getStringExtra(EXTRA_PLACE)?.let { vm.openFromWidget(it) }
        intent?.removeExtra(EXTRA_PLACE)
        widgetOpened = true
    }

    private var widgetOpened by mutableStateOf(false)

    companion object {
        const val EXTRA_PLACE = "dev.weatherapp.PLACE"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openFromWidget(intent)
        lifecycleScope.launch { container.updates.check() } // at most once a day
        enableEdgeToEdge()
        setContent {
            // Nothing is drawn until the settings are read, so a forced theme never flashes the other one.
            val settings = container.settings.settings.collectAsStateWithLifecycle(null).value ?: return@setContent
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Status and navigation bar icons follow the app's theme, not only the system's.
            LaunchedEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            WeatherTheme(dark = dark) { CompositionLocalProvider(LocalUnits provides settings.units, LocalHome provides settings.home) {
                val state by vm.state.collectAsStateWithLifecycle()
                val language = LocalConfiguration.current.locales[0].language
                LaunchedEffect(language) { vm.onLanguage(language) }
                var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
                // Opened from a widget: always land on the main screen.
                LaunchedEffect(widgetOpened) { if (widgetOpened) { screen = Screen.HOME; widgetOpened = false } }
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
                // After the location question: ask once for notifications (rain soon, changes, warnings are on by default).
                val notifyAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
                LaunchedEffect(state.locationAsked, state.current) {
                    val prompts = getSharedPreferences("prompts", MODE_PRIVATE)
                    // Only once the location question is settled (answered, or not needed), so the two dialogs never overlap.
                    val locationSettled = state.ready && (state.locationAsked || state.current != CurrentLocation.NoPermission)
                    if (locationSettled && settings.notify.any &&
                        !prompts.getBoolean("notifications", false) &&
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                        prompts.edit().putBoolean("notifications", true).apply()
                        notifyAsk.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                // First launch: ask once, right away, so "my location" just works.
                LaunchedEffect(state.ready, state.current, state.locationAsked) {
                    if (state.ready && state.current == CurrentLocation.NoPermission && !state.locationAsked) {
                        permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }

                BackHandler(enabled = screen != Screen.HOME) {
                    screen = when (screen) {
                        Screen.SEARCH -> searchFrom
                        Screen.ABOUT -> Screen.SETTINGS
                        else -> Screen.HOME
                    }
                }
                // Deeper screens slide in from the right; going back slides the other way.
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        val forward = targetState.depth > initialState.depth
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(tween(260)) { it * dir / 4 } + fadeIn(tween(260)))
                            .togetherWith(slideOutHorizontally(tween(220)) { -it * dir / 4 } + fadeOut(tween(180)))
                    },
                    label = "screen",
                ) { target ->
                when (target) {
                        Screen.HOME -> HomeScreen(
                            vm = vm,
                            onLocations = { screen = Screen.LOCATIONS },
                            onSearch = { searchFrom = Screen.HOME; screen = Screen.SEARCH },
                            onRadar = { screen = Screen.RADAR },
                            onSettings = { screen = Screen.SETTINGS },
                            requestLocation = requestLocation,
                        )
                        Screen.SETTINGS -> SettingsScreen(onBack = { screen = Screen.HOME }, onAbout = { screen = Screen.ABOUT })
                        Screen.ABOUT -> AboutScreen(onBack = { screen = Screen.SETTINGS })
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
            } }
        }
    }
}
