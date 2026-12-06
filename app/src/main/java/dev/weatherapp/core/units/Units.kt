package dev.weatherapp.core.units

import kotlin.math.roundToInt

enum class TemperatureUnit { CELSIUS, FAHRENHEIT }
enum class WindUnit { KMH, MS, MPH }
enum class PressureUnit { HPA, MMHG }
enum class PrecipitationUnit { MM, INCH }

/** Defaults agreed in the plan: °C, km/h, hPa, mm. */
data class UnitSettings(
    val temperature: TemperatureUnit = TemperatureUnit.CELSIUS,
    val wind: WindUnit = WindUnit.KMH,
    val pressure: PressureUnit = PressureUnit.HPA,
    val precipitation: PrecipitationUnit = PrecipitationUnit.MM,
)

/** Converts API values (°C, km/h, hPa, mm) into the user's units. Rounding is left to formatting. */
object Units {
    fun temperature(c: Double, unit: TemperatureUnit): Double = when (unit) {
        TemperatureUnit.CELSIUS -> c
        TemperatureUnit.FAHRENHEIT -> c * 9.0 / 5.0 + 32.0
    }

    fun wind(kmh: Double, unit: WindUnit): Double = when (unit) {
        WindUnit.KMH -> kmh
        WindUnit.MS -> kmh / 3.6
        WindUnit.MPH -> kmh / 1.609344
    }

    fun pressure(hpa: Double, unit: PressureUnit): Double = when (unit) {
        PressureUnit.HPA -> hpa
        PressureUnit.MMHG -> hpa * 0.750062
    }

    fun precipitation(mm: Double, unit: PrecipitationUnit): Double = when (unit) {
        PrecipitationUnit.MM -> mm
        PrecipitationUnit.INCH -> mm / 25.4
    }

    /** Whole degrees with a true minus sign; avoids showing "−0°". */
    fun formatTemperature(c: Double, unit: TemperatureUnit): String {
        if (c.isNaN()) return "—"
        val v = temperature(c, unit).roundToInt()
        return if (v < 0) "−${-v}°" else "$v°"
    }

    /** 16 compass points, 0 = N; index into localized labels. */
    fun compassIndex(degrees: Int): Int = (((degrees % 360 + 360) % 360 + 11.25) / 22.5).toInt() % 16
}
