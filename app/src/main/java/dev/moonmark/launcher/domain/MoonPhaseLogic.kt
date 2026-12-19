package dev.moonmark.launcher.domain

import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Immutable
data class MoonPhaseSnapshot(
    val ageDays: Double,
    val cycleFraction: Float,
    val illuminationFraction: Float,
    val illuminationPercent: Int,
    val isWaxing: Boolean,
    val phaseName: String,
    val shortCode: String,
    val daysToFull: Double,
    val daysToNew: Double
)

/**
 * Pure-Kotlin offline astronomical Moon Phase engine.
 * Computes lunar synodic cycle position, illumination percentage, phase telemetry,
 * and normalized dot-matrix terminator shading with zero network access.
 */
object MoonPhaseLogic {

    // Known astronomical New Moon reference: 2000-01-06 18:14:00 UTC
    private const val REFERENCE_NEW_MOON_EPOCH_SEC = 947_182_440L
    const val SYNODIC_MONTH_DAYS = 29.530588853
    private const val SYNODIC_MONTH_SECONDS = SYNODIC_MONTH_DAYS * 86_400.0

    fun compute(epochMillis: Long = System.currentTimeMillis()): MoonPhaseSnapshot {
        val elapsedSec = (epochMillis / 1000.0) - REFERENCE_NEW_MOON_EPOCH_SEC.toDouble()
        val rawCycles = elapsedSec / SYNODIC_MONTH_SECONDS
        val cycle = (rawCycles - floor(rawCycles)).coerceIn(0.0, 0.9999999)
        val ageDays = cycle * SYNODIC_MONTH_DAYS
        val illumination = ((1.0 - cos(2.0 * PI * cycle)) * 0.5).coerceIn(0.0, 1.0)
        val pct = (illumination * 100.0).roundToInt().coerceIn(0, 100)
        val isWaxing = cycle < 0.5

        val (phaseName, shortCode) = classifyPhase(cycle)
        val halfMonth = SYNODIC_MONTH_DAYS * 0.5
        val daysToFull = if (ageDays <= halfMonth) {
            halfMonth - ageDays
        } else {
            (SYNODIC_MONTH_DAYS - ageDays) + halfMonth
        }
        val daysToNew = (SYNODIC_MONTH_DAYS - ageDays).coerceAtLeast(0.0)

        return MoonPhaseSnapshot(
            ageDays = ageDays,
            cycleFraction = cycle.toFloat(),
            illuminationFraction = illumination.toFloat(),
            illuminationPercent = pct,
            isWaxing = isWaxing,
            phaseName = phaseName,
            shortCode = shortCode,
            daysToFull = daysToFull,
            daysToNew = daysToNew
        )
    }

    private fun classifyPhase(cycle: Double): Pair<String, String> = when {
        cycle < 0.03 || cycle >= 0.97 -> "NEW MOON" to "NEW"
        cycle < 0.22 -> "WAXING CRESCENT" to "WXC"
        cycle < 0.28 -> "FIRST QUARTER" to "1QT"
        cycle < 0.47 -> "WAXING GIBBOUS" to "WXG"
        cycle < 0.53 -> "FULL MOON" to "FUL"
        cycle < 0.72 -> "WANING GIBBOUS" to "WNG"
        cycle < 0.78 -> "LAST QUARTER" to "3QT"
        else -> "WANING CRESCENT" to "WNC"
    }

    /**
     * Evaluates whether a point [(nx, ny)] inside the unit lunar disk (nx^2 + ny^2 <= 1,
     * with +nx to the right and +ny downward) lies on the sunlit side for [cycleFraction].
     */
    fun isLitAtNormalized(nx: Float, ny: Float, cycleFraction: Float): Boolean {
        val r2 = nx * nx + ny * ny
        if (r2 > 1.0f) return false
        val cycle = ((cycleFraction % 1f) + 1f) % 1f
        val halfChord = sqrt((1f - ny * ny).coerceAtLeast(0f))
        val terminatorX = cos(2.0 * PI * cycle).toFloat() * halfChord
        return if (cycle < 0.5f) {
            nx >= terminatorX
        } else {
            nx <= -terminatorX
        }
    }

    /**
     * Returns continuous signed brightness in [0f..1f] for smooth Bayer dithering along
     * the lunar terminator while keeping the limb razor-sharp.
     */
    fun surfaceBrightnessAtNormalized(nx: Float, ny: Float, cycleFraction: Float): Float {
        val r2 = nx * nx + ny * ny
        if (r2 > 1.0f) return 0f
        val cycle = ((cycleFraction % 1f) + 1f) % 1f
        val nz = sqrt((1f - r2).coerceAtLeast(0f))
        // Sun direction in lunar observer coordinates:
        // cycle 0 = behind moon (-z), 0.25 = right (+x), 0.5 = front (+z), 0.75 = left (-x)
        val phaseAngle = 2.0 * PI * cycle
        val sunX = kotlin.math.sin(phaseAngle).toFloat()
        val sunZ = -cos(phaseAngle).toFloat()
        val dot = nx * sunX + nz * sunZ
        return dot.coerceIn(0f, 1f)
    }
}
