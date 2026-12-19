package dev.moonmark.launcher.domain

data class BreakUpdate(
    val lastBreakMinutes: Long,
    val longestBreakMinutes: Long,
    val statsDateIso: String = ""
)

/**
 * Mindful phone-break duration tracker.
 * Tracks true screen-off intervals (ACTION_SCREEN_OFF -> ACTION_USER_PRESENT) of >= 2 minutes
 * and rolls over the longest uninterrupted break daily.
 */
object BreakTrackerLogic {
    private const val MIN_BREAK_MS = 2 * 60_000L
    private const val MAX_REASONABLE_BREAK_MS = 16 * 60 * 60_000L

    fun recordReturn(
        previousTimestampMs: Long,
        nowMs: Long,
        previousLongestMinutes: Long,
        previousLastMinutes: Long,
        storedDateIso: String = "",
        todayIso: String = ""
    ): BreakUpdate {
        val rolledOver = todayIso.isNotBlank() && storedDateIso.isNotBlank() && storedDateIso != todayIso
        val baseLongest = if (rolledOver) 0L else previousLongestMinutes
        val baseLast = if (rolledOver) 0L else previousLastMinutes
        val dateOut = todayIso.ifBlank { storedDateIso }

        if (previousTimestampMs <= 0L || nowMs <= previousTimestampMs) {
            return BreakUpdate(
                lastBreakMinutes = baseLast,
                longestBreakMinutes = baseLongest,
                statsDateIso = dateOut
            )
        }
        val elapsedMs = nowMs - previousTimestampMs
        if (elapsedMs < MIN_BREAK_MS || elapsedMs > MAX_REASONABLE_BREAK_MS) {
            return BreakUpdate(
                lastBreakMinutes = baseLast,
                longestBreakMinutes = baseLongest,
                statsDateIso = dateOut
            )
        }
        val elapsedMin = elapsedMs / 60_000L
        return BreakUpdate(
            lastBreakMinutes = elapsedMin,
            longestBreakMinutes = maxOf(baseLongest, elapsedMin),
            statsDateIso = dateOut
        )
    }

    fun effectiveTodayMinutes(storedDateIso: String, minutes: Long, todayIso: String): Long {
        if (storedDateIso.isNotBlank() && storedDateIso != todayIso) return 0L
        return minutes.coerceAtLeast(0L)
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
