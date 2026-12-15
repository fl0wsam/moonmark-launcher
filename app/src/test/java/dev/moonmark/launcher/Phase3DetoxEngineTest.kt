package dev.moonmark.launcher

import dev.moonmark.launcher.domain.ActiveScheduleProfile
import dev.moonmark.launcher.domain.DetoxStatsLogic
import dev.moonmark.launcher.domain.FocusScheduleLogic
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.theme.LauncherThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class Phase3DetoxEngineTest {

    @Test
    fun overnightScheduleWindowHandlesMidnightWrapAround() {
        val start = 22 * 60 + 30 // 22:30
        val end = 7 * 60         // 07:00
        assertTrue(FocusScheduleLogic.isMinuteInWindow(23 * 60 + 15, start, end))
        assertTrue(FocusScheduleLogic.isMinuteInWindow(0, start, end))
        assertTrue(FocusScheduleLogic.isMinuteInWindow(6 * 60 + 59, start, end))
        assertFalse(FocusScheduleLogic.isMinuteInWindow(7 * 60, start, end))
        assertFalse(FocusScheduleLogic.isMinuteInWindow(14 * 60, start, end))
    }

    @Test
    fun nightDetoxOverridesThemeAndHardensFriction() {
        val settings = LauncherSettings(
            themeId = LauncherThemeId.OBSIDIAN_DOT,
            frictionMode = FrictionMode.OFF,
            frictionCodeLength = 4,
            frictionCooldownSeconds = 0,
            nightDetoxEnabled = true,
            nightDetoxStartMinute = 22 * 60 + 30,
            nightDetoxEndMinute = 7 * 60,
            nightDetoxThemeId = LauncherThemeId.AMBER_CRT
        )
        val atNight = FocusScheduleLogic.resolveEffectivePolicy(settings, minuteOfDay = 23 * 60)
        assertEquals(ActiveScheduleProfile.NIGHT_DETOX, atNight.activeProfile)
        assertEquals(LauncherThemeId.AMBER_CRT, atNight.effectiveThemeId)
        assertEquals(FrictionMode.NON_ESSENTIALS, atNight.effectiveFrictionMode)
        assertEquals(6, atNight.effectiveCodeLength)
        assertEquals(3, atNight.effectiveCooldownSeconds)

        val atNoon = FocusScheduleLogic.resolveEffectivePolicy(settings, minuteOfDay = 12 * 60)
        assertEquals(ActiveScheduleProfile.NONE, atNoon.activeProfile)
        assertEquals(LauncherThemeId.OBSIDIAN_DOT, atNoon.effectiveThemeId)
        assertEquals(FrictionMode.OFF, atNoon.effectiveFrictionMode)
    }

    @Test
    fun workProfileActivatesDuringDaytimeWindow() {
        val settings = LauncherSettings(
            themeId = LauncherThemeId.OBSIDIAN_DOT,
            workProfileEnabled = true,
            workStartMinute = 9 * 60,
            workEndMinute = 17 * 60,
            workThemeId = LauncherThemeId.PAPER_EINK
        )
        val duringWork = FocusScheduleLogic.resolveEffectivePolicy(settings, minuteOfDay = 14 * 60)
        assertEquals(ActiveScheduleProfile.WORK, duringWork.activeProfile)
        assertEquals(LauncherThemeId.PAPER_EINK, duringWork.effectiveThemeId)
        assertEquals(FrictionMode.NON_ESSENTIALS, duringWork.effectiveFrictionMode)
    }

    @Test
    fun detoxStatsIncrementResistedResetDailyAndComputeRate() {
        val day1 = LocalDate.of(2026, 12, 14)
        val day2 = LocalDate.of(2026, 12, 15)

        val r1 = DetoxStatsLogic.recordResisted("", 0, 0, 0, day1)
        assertEquals(1, r1.resistedToday)
        assertEquals(1, r1.totalResisted)

        val r2 = DetoxStatsLogic.recordResisted(r1.statsDateIso, r1.resistedToday, r1.unlocksToday, r1.totalResisted, day1)
        val u1 = DetoxStatsLogic.recordUnlock(r2.statsDateIso, r2.resistedToday, r2.unlocksToday, r2.totalResisted, day1)
        assertEquals(2, u1.resistedToday)
        assertEquals(1, u1.unlocksToday)
        assertEquals(66, DetoxStatsLogic.resistRatePercent(u1.resistedToday, u1.unlocksToday))

        // Rollover to next day resets daily counts while keeping all-time total
        val nextDay = DetoxStatsLogic.recordResisted(u1.statsDateIso, u1.resistedToday, u1.unlocksToday, u1.totalResisted, day2)
        assertEquals(1, nextDay.resistedToday)
        assertEquals(0, nextDay.unlocksToday)
        assertEquals(3, nextDay.totalResisted)
    }
}
