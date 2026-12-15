package dev.moonmark.launcher.domain

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

data class LunarDialHandAngles(
    val hourDeg: Float,
    val minuteDeg: Float,
    val secondDeg: Float
)

data class LunarDialOrbitAngles(
    val hourOrbitDeg: Float,
    val minuteOrbitDeg: Float,
    val dayOrbitDeg: Float
)

/**
 * Pure-Kotlin geometry & telemetry calculations for the Moonmark Lunar Orbital Watch HUD.
 * 100% JVM unit-testable.
 */
object LunarDialMath {

    private val UT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    /**
     * Computes analog hand angles where 0 deg = 12 o'clock and clockwise is positive.
     */
    fun computeHandAngles(hour24: Int, minute: Int, second: Int): LunarDialHandAngles {
        val h12 = ((hour24 % 12) + 12) % 12
        val m = minute.coerceIn(0, 59)
        val s = second.coerceIn(0, 59)
        val hourDeg = (h12 + m / 60f) * 30f
        val minuteDeg = (m + s / 60f) * 6f
        val secondDeg = s * 6f
        return LunarDialHandAngles(
            hourDeg = hourDeg,
            minuteDeg = minuteDeg,
            secondDeg = secondDeg
        )
    }

    fun computeOrbitAngles(hour24: Int, minute: Int, dayProgress: Float): LunarDialOrbitAngles {
        val h = ((hour24 % 24) + 24) % 24
        val m = minute.coerceIn(0, 59)
        return LunarDialOrbitAngles(
            hourOrbitDeg = ((h + m / 60f) / 24f) * 360f,
            minuteOrbitDeg = (m / 60f) * 360f,
            dayOrbitDeg = dayProgress.coerceIn(0f, 1f) * 360f
        )
    }

    fun formatUniversalTime(instant: Instant = Instant.now()): String {
        return "${instant.atZone(ZoneOffset.UTC).format(UT_FORMATTER)} UT"
    }

    /**
     * Maps a normalized gauge ratio [0..1] to an O2/CO2 side-arc sweep (0..104 degrees).
     */
    fun gaugeArcSweepDeg(fraction: Float, maxSweepDeg: Float = 104f): Float {
        return fraction.coerceIn(0f, 1f) * maxSweepDeg
    }
}
