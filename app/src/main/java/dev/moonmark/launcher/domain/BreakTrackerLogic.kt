package dev.moonmark.launcher.domain

data class BreakUpdate(
    val lastBreakMinutes: Long,
    val longestBreakMinutes: Long
)

/**
 * Mindful phone-break duration tracker.
 * Whenever the user returns to the launcher after leaving the screen off / away for >= 2 minutes,
 * updates the recorded break and longest uninterrupted break of the day.
 */
object BreakTrackerLogic {
    private const val MIN_BREAK_MS = 2 * 60_000L
    private const val MAX_REASONABLE_BREAK_MS = 16 * 60 * 60_000L

    fun recordReturn(
        previousTimestampMs: Long,
        nowMs: Long,
        previousLongestMinutes: Long,
        previousLastMinutes: Long
    ): BreakUpdate {
        if (previousTimestampMs <= 0L || nowMs <= previousTimestampMs) {
            return BreakUpdate(
                lastBreakMinutes = previousLastMinutes,
                longestBreakMinutes = previousLongestMinutes
            )
        }
        val elapsedMs = nowMs - previousTimestampMs
        if (elapsedMs < MIN_BREAK_MS || elapsedMs > MAX_REASONABLE_BREAK_MS) {
            return BreakUpdate(
                lastBreakMinutes = previousLastMinutes,
                longestBreakMinutes = previousLongestMinutes
            )
        }
        val elapsedMin = elapsedMs / 60_000L
        return BreakUpdate(
            lastBreakMinutes = elapsedMin,
            longestBreakMinutes = maxOf(previousLongestMinutes, elapsedMin)
        )
    }

    fun formatDuration(minutes: Long): String {
        if (minutes <= 0L) return "--"
        val hrs = minutes / 60
        val mins = minutes % 60
        return when {
            hrs > 0 && mins > 0 -> "${hrs}H ${mins}M"
            hrs > 0 -> "${hrs}H"
            else -> "${mins}M"
        }
    }
}
