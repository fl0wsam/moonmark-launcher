package dev.moonmark.launcher.domain

import androidx.compose.runtime.Immutable
import dev.moonmark.launcher.model.DetoxDayRecord
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.theme.LauncherThemeId
import java.time.LocalDate

enum class ActiveScheduleProfile(val badge: String, val displayName: String) {
    NONE("", "STANDARD"),
    WORK("WORK", "WORK PROFILE"),
    NIGHT_DETOX("NIGHT", "NIGHT DETOX")
}

@Immutable
data class EffectiveDetoxPolicy(
    val activeProfile: ActiveScheduleProfile = ActiveScheduleProfile.NONE,
    val effectiveThemeId: LauncherThemeId = LauncherThemeId.OBSIDIAN_DOT,
    val effectiveFrictionMode: FrictionMode = FrictionMode.SELECTED_ONLY,
    val effectiveCodeLength: Int = 4,
    val effectiveCooldownSeconds: Int = 0
)

/**
 * Pure Kotlin time-window evaluator supporting both daytime ranges (e.g. 09:00-17:00)
 * and overnight wrap-around ranges (e.g. 22:30-07:00).
 */
object FocusScheduleLogic {

    fun isMinuteInWindow(
        minuteOfDay: Int,
        startMinute: Int,
        endMinute: Int
    ): Boolean {
        val cur = minuteOfDay.coerceIn(0, 1439)
        val start = startMinute.coerceIn(0, 1439)
        val end = endMinute.coerceIn(0, 1439)
        if (start == end) return false
        return if (start < end) {
            cur in start until end
        } else {
            // Overnight range (e.g. 22:30 .. 07:00)
            cur >= start || cur < end
        }
    }

    fun resolveEffectivePolicy(
        settings: LauncherSettings,
        minuteOfDay: Int,
        isSystemDarkMode: Boolean? = null
    ): EffectiveDetoxPolicy {
        // Night Detox takes precedence over Work if windows overlap
        if (settings.nightDetoxEnabled &&
            isMinuteInWindow(minuteOfDay, settings.nightDetoxStartMinute, settings.nightDetoxEndMinute)
        ) {
            return EffectiveDetoxPolicy(
                activeProfile = ActiveScheduleProfile.NIGHT_DETOX,
                effectiveThemeId = settings.nightDetoxThemeId,
                effectiveFrictionMode = FrictionMode.NON_ESSENTIALS,
                effectiveCodeLength = maxOf(settings.frictionCodeLength, 6),
                effectiveCooldownSeconds = maxOf(settings.frictionCooldownSeconds, 3)
            )
        }

        if (settings.workProfileEnabled &&
            isMinuteInWindow(minuteOfDay, settings.workStartMinute, settings.workEndMinute)
        ) {
            return EffectiveDetoxPolicy(
                activeProfile = ActiveScheduleProfile.WORK,
                effectiveThemeId = settings.workThemeId,
                effectiveFrictionMode = FrictionMode.NON_ESSENTIALS,
                effectiveCodeLength = settings.frictionCodeLength,
                effectiveCooldownSeconds = settings.frictionCooldownSeconds
            )
        }

        val resolvedTheme = if (settings.systemThemeSyncEnabled && isSystemDarkMode != null) {
            if (isSystemDarkMode) settings.systemNightThemeId else settings.systemDayThemeId
        } else {
            settings.themeId
        }

        return EffectiveDetoxPolicy(
            activeProfile = ActiveScheduleProfile.NONE,
            effectiveThemeId = resolvedTheme,
            effectiveFrictionMode = settings.frictionMode,
            effectiveCodeLength = settings.frictionCodeLength,
            effectiveCooldownSeconds = settings.frictionCooldownSeconds
        )
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 1439)
        return String.format(java.util.Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }
}

@Immutable
data class DetoxCountersUpdate(
    val statsDateIso: String,
    val resistedToday: Int,
    val unlocksToday: Int,
    val totalResisted: Int
)

object DetoxStatsLogic {

    fun recordResisted(
        storedDateIso: String,
        resistedToday: Int,
        unlocksToday: Int,
        totalResisted: Int,
        today: LocalDate
    ): DetoxCountersUpdate {
        val todayIso = today.toString()
        val sameDay = storedDateIso == todayIso
        return DetoxCountersUpdate(
            statsDateIso = todayIso,
            resistedToday = (if (sameDay) resistedToday else 0) + 1,
            unlocksToday = if (sameDay) unlocksToday else 0,
            totalResisted = totalResisted + 1
        )
    }

    fun recordUnlock(
        storedDateIso: String,
        resistedToday: Int,
        unlocksToday: Int,
        totalResisted: Int,
        today: LocalDate
    ): DetoxCountersUpdate {
        val todayIso = today.toString()
        val sameDay = storedDateIso == todayIso
        return DetoxCountersUpdate(
            statsDateIso = todayIso,
            resistedToday = if (sameDay) resistedToday else 0,
            unlocksToday = (if (sameDay) unlocksToday else 0) + 1,
            totalResisted = totalResisted
        )
    }

    fun effectiveTodayCount(storedDateIso: String, count: Int, today: LocalDate): Int {
        return if (storedDateIso == today.toString()) count.coerceAtLeast(0) else 0
    }

    fun resistRatePercent(resisted: Int, unlocks: Int): Int {
        val total = resisted + unlocks
        if (total <= 0) return 0
        return ((resisted * 100f) / total.toFloat()).toInt().coerceIn(0, 100)
    }

    fun upsertDayHistory(
        history: Map<String, DetoxDayRecord>,
        today: LocalDate,
        resistedDelta: Int = 0,
        unlocksDelta: Int = 0,
        screenMinutesOverride: Long? = null
    ): Map<String, DetoxDayRecord> {
        val iso = today.toString()
        val prev = history[iso] ?: DetoxDayRecord(dateIso = iso)
        val updated = prev.copy(
            resisted = (prev.resisted + resistedDelta).coerceAtLeast(0),
            unlocks = (prev.unlocks + unlocksDelta).coerceAtLeast(0),
            screenMinutes = screenMinutesOverride?.coerceAtLeast(0L) ?: prev.screenMinutes
        )
        val merged = LinkedHashMap(history)
        merged[iso] = updated
        return merged.entries
            .sortedBy { it.key }
            .takeLast(14)
            .associate { it.key to it.value }
    }

    fun lastSevenDays(
        history: Map<String, DetoxDayRecord>,
        today: LocalDate = LocalDate.now()
    ): List<DetoxDayRecord> {
        return (6 downTo 0).map { offset ->
            val iso = today.minusDays(offset.toLong()).toString()
            history[iso] ?: DetoxDayRecord(dateIso = iso)
        }
    }
}
