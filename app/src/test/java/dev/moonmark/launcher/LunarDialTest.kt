package dev.moonmark.launcher

import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.domain.LunarDialMath
import dev.moonmark.launcher.model.LunarDialFaceMode
import dev.moonmark.launcher.model.HomeClockStyle
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.theme.OrbitalStripeColors
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.paletteFor
import dev.moonmark.launcher.wallpaper.WallpaperMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class LunarDialTest {

    @Test
    fun lunarDarkAndChalkPalettesAreOrbitalFlagged() {
        val dark = paletteFor(LauncherThemeId.LUNAR_DARK)
        val light = paletteFor(LauncherThemeId.LUNAR_CHALK)
        val classic = paletteFor(LauncherThemeId.OBSIDIAN_DOT)

        assertTrue(dark.isDark)
        assertTrue(dark.isLunarFlight)
        assertFalse(light.isDark)
        assertTrue(light.isLunarFlight)
        assertFalse(classic.isLunarFlight)
        assertEquals(4, OrbitalStripeColors.Stripe.size)
    }

    @Test
    fun lunarDialHandAndOrbitAnglesAreExact() {
        val threeOClock = LunarDialMath.computeHandAngles(hour24 = 15, minute = 0, second = 30)
        assertEquals(90f, threeOClock.hourDeg, 0.01f)
        assertEquals(3f, threeOClock.minuteDeg, 0.01f)
        assertEquals(180f, threeOClock.secondDeg, 0.01f)

        val halfPastSix = LunarDialMath.computeHandAngles(hour24 = 6, minute = 30, second = 0)
        assertEquals(195f, halfPastSix.hourDeg, 0.01f)
        assertEquals(180f, halfPastSix.minuteDeg, 0.01f)

        val orbitNoon = LunarDialMath.computeOrbitAngles(hour24 = 12, minute = 0, dayProgress = 0.5f)
        assertEquals(180f, orbitNoon.hourOrbitDeg, 0.01f)
        assertEquals(0f, orbitNoon.minuteOrbitDeg, 0.01f)
        assertEquals(180f, orbitNoon.dayOrbitDeg, 0.01f)

        assertEquals("00:00 UT", LunarDialMath.formatUniversalTime(Instant.EPOCH))
        assertEquals(52f, LunarDialMath.gaugeArcSweepDeg(0.5f, 104f), 0.01f)
    }

    @Test
    fun lunarOrbitWallpaperAndBackupRoundTripWork() {
        assertTrue(
            WallpaperMath.recommendedFrameIntervalMs(WallpaperStyle.LUNAR_ORBIT, liteMode = false, hasActiveRipples = false) > 0L
        )
        assertTrue(
            WallpaperMath.recommendedFrameIntervalMs(WallpaperStyle.LUNAR_ORBIT, liteMode = true, hasActiveRipples = false) >= 100L
        )

        val settings = LauncherSettings(
            themeId = LauncherThemeId.LUNAR_DARK,
            wallpaperStyle = WallpaperStyle.LUNAR_ORBIT,
            homeClockStyle = HomeClockStyle.LUNAR_DIAL,
            lunarDialFaceMode = LunarDialFaceMode.ORBITAL
        )
        val json = LauncherBackupCodec.exportToJson(settings)
        val restored = LauncherBackupCodec.importFromJson(json).getOrThrow()

        assertEquals(LauncherThemeId.LUNAR_DARK, restored.themeId)
        assertEquals(WallpaperStyle.LUNAR_ORBIT, restored.wallpaperStyle)
        assertEquals(HomeClockStyle.LUNAR_DIAL, restored.homeClockStyle)
        assertEquals(LunarDialFaceMode.ORBITAL, restored.lunarDialFaceMode)
    }
}
