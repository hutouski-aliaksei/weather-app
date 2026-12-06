package dev.weatherapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.weatherapp.R
import dev.weatherapp.core.units.UnitSettings
import dev.weatherapp.core.settings.HomeSettings

/** Style B «Чистый» palette, taken from the approved mockup (docs/design/canvas/screens/Home.dc.html). */
@Immutable
data class WeatherColors(
    val dark: Boolean,
    val bg: Color,
    val card: Color,
    val ink: Color,
    val ink2: Color,
    val mute: Color,
    val line: Color,
    val track: Color,
    val dot: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentInk: Color,
    val warm: Color = Color(0xFFF2B33D),
    val cold: Color = Color(0xFF6D8FC7),
)

val LightWeatherColors = WeatherColors(
    dark = false,
    bg = Color(0xFFF1F2EF), card = Color(0xFFFFFFFF), ink = Color(0xFF16181B), ink2 = Color(0xFF3D434A),
    mute = Color(0xFF5C636B), line = Color(0xFFECEEEA), track = Color(0xFFECEEEA), dot = Color(0xFFC3C7CC),
    accent = Color(0xFF2F6FD6), accentSoft = Color(0xFFEAF1FC), accentInk = Color(0xFF1D4FA3),
)

val DarkWeatherColors = WeatherColors(
    dark = true,
    bg = Color(0xFF0F1115), card = Color(0xFF1A1D23), ink = Color(0xFFECEEF1), ink2 = Color(0xFFC4C9D0),
    mute = Color(0xFF9AA1AB), line = Color(0xFF272B33), track = Color(0xFF272B33), dot = Color(0xFF4A505A),
    accent = Color(0xFF6FA0FF), accentSoft = Color(0xFF1C2A44), accentInk = Color(0xFFA9C5FF),
)

/**
 * Onest (SIL OFL 1.1, docs/licenses/Onest-OFL.txt), the typeface of the approved mockups.
 * One variable font file; each weight the design uses is an instance of its wght axis.
 */
@OptIn(ExperimentalTextApi::class)
val Onest = FontFamily(
    listOf(400, 500, 600, 700).map { w ->
        Font(R.font.onest, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private fun TextStyle.onest() = copy(fontFamily = Onest)

private val OnestTypography = Typography().run {
    copy(
        displayLarge = displayLarge.onest(), displayMedium = displayMedium.onest(), displaySmall = displaySmall.onest(),
        headlineLarge = headlineLarge.onest(), headlineMedium = headlineMedium.onest(), headlineSmall = headlineSmall.onest(),
        titleLarge = titleLarge.onest(), titleMedium = titleMedium.onest(), titleSmall = titleSmall.onest(),
        bodyLarge = bodyLarge.onest(), bodyMedium = bodyMedium.onest(), bodySmall = bodySmall.onest(),
        labelLarge = labelLarge.onest(), labelMedium = labelMedium.onest(), labelSmall = labelSmall.onest(),
    )
}

val LocalWeatherColors = staticCompositionLocalOf { LightWeatherColors }

/** The user's units (settings); every number on screen goes through it. */
val LocalUnits = staticCompositionLocalOf { UnitSettings() }

/** «Главный экран» switches from the settings. */
val LocalHome = staticCompositionLocalOf { HomeSettings() }

/** Shortcut for the current palette inside composables. */
val wc: WeatherColors
    @Composable get() = LocalWeatherColors.current

@Composable
fun WeatherTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkWeatherColors else LightWeatherColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.bg, background = c.bg, onBackground = c.ink,
            surface = c.card, onSurface = c.ink, onSurfaceVariant = c.mute, outline = c.line,
            surfaceContainer = c.card, primaryContainer = c.accentSoft, onPrimaryContainer = c.accentInk,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = Color.White, background = c.bg, onBackground = c.ink,
            surface = c.card, onSurface = c.ink, onSurfaceVariant = c.mute, outline = c.line,
            surfaceContainer = c.card, primaryContainer = c.accentSoft, onPrimaryContainer = c.accentInk,
        )
    }
    CompositionLocalProvider(LocalWeatherColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = OnestTypography, content = content)
    }
}
