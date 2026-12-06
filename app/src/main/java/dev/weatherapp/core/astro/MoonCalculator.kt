package dev.weatherapp.core.astro

import org.shredzone.commons.suncalc.MoonIllumination
import org.shredzone.commons.suncalc.MoonPhase
import org.shredzone.commons.suncalc.MoonTimes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class MoonPhaseName {
    NEW, WAXING_CRESCENT, FIRST_QUARTER, WAXING_GIBBOUS, FULL, WANING_GIBBOUS, LAST_QUARTER, WANING_CRESCENT
}

data class MoonInfo(
    /** Position in the synodic cycle: 0 new, 0.25 first quarter, 0.5 full, 0.75 last quarter. Drives the icon. */
    val phase: Double,
    /** Lit fraction of the disc, 0..1. */
    val illumination: Double,
    val name: MoonPhaseName,
    val rise: LocalDateTime?,
    val set: LocalDateTime?,
    val nextNewMoon: LocalDate,
    val nextFullMoon: LocalDate,
)

/** Offline moon data (commons-suncalc), so the app and the widget need no network for it. */
object MoonCalculator {
    /** About one day either side of an exact phase counts as that phase. */
    private const val EXACT = 1.0 / 29.53

    fun compute(at: ZonedDateTime, latitude: Double, longitude: Double): MoonInfo {
        val illum = MoonIllumination.compute().on(at).execute()
        // suncalc: −180° new (waxing) → 0° full → +180° new (waning).
        val phase = ((illum.phase + 180.0) / 360.0).mod(1.0)
        val zone: ZoneId = at.zone
        val startOfDay = at.toLocalDate().atStartOfDay(zone)
        val times = MoonTimes.compute().on(startOfDay).at(latitude, longitude).oneDay().execute()
        return MoonInfo(
            phase = phase,
            illumination = illum.fraction,
            name = nameOf(phase),
            rise = times.rise?.withZoneSameInstant(zone)?.toLocalDateTime(),
            set = times.set?.withZoneSameInstant(zone)?.toLocalDateTime(),
            nextNewMoon = next(MoonPhase.Phase.NEW_MOON, at),
            nextFullMoon = next(MoonPhase.Phase.FULL_MOON, at),
        )
    }

    fun nameOf(phase: Double): MoonPhaseName {
        fun near(target: Double) = kotlin.math.abs(phase - target) <= EXACT
        return when {
            phase <= EXACT || phase >= 1 - EXACT -> MoonPhaseName.NEW
            near(0.25) -> MoonPhaseName.FIRST_QUARTER
            near(0.5) -> MoonPhaseName.FULL
            near(0.75) -> MoonPhaseName.LAST_QUARTER
            phase < 0.25 -> MoonPhaseName.WAXING_CRESCENT
            phase < 0.5 -> MoonPhaseName.WAXING_GIBBOUS
            phase < 0.75 -> MoonPhaseName.WANING_GIBBOUS
            else -> MoonPhaseName.WANING_CRESCENT
        }
    }

    private fun next(p: MoonPhase.Phase, at: ZonedDateTime): LocalDate =
        MoonPhase.compute().phase(p).on(at).execute().time.withZoneSameInstant(at.zone).toLocalDate()
}
