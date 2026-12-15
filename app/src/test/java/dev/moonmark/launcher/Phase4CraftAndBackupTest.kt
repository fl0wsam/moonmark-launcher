package dev.moonmark.launcher

import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.icon.PixelGlyphId
import dev.moonmark.launcher.icon.PixelGlyphLibrary
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.ChecklistItem
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.FolderGlyph
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HabitItem
import dev.moonmark.launcher.model.HomeFolder
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.PixelFontChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4CraftAndBackupTest {

    @Test
    fun pixelGlyphPackHas32Valid16x16Matrices() {
        assertEquals(32, PixelGlyphId.entries.size)
        for (glyph in PixelGlyphId.entries) {
            val matrix = PixelGlyphLibrary.matrixFor(glyph)
            assertEquals("Glyph ${glyph.name} must have 16 rows", 16, matrix.size)
            var inkCount = 0
            var accentCount = 0
            matrix.forEachIndexed { rowIndex, row ->
                assertEquals(
                    "Glyph ${glyph.name} row $rowIndex must have 16 columns",
                    16,
                    row.length
                )
                row.forEach { ch ->
                    assertTrue(
                        "Unexpected char '$ch' in glyph ${glyph.name} row $rowIndex",
                        ch == '.' || ch == '#' || ch == '!'
                    )
                    if (ch == '#') inkCount++
                    if (ch == '!') accentCount++
                }
            }
            assertTrue("Glyph ${glyph.name} must contain primary ink pixels", inkCount > 0)
            assertTrue("Glyph ${glyph.name} must contain accent dot pixels", accentCount > 0)
        }
    }

    @Test
    fun pixelGlyphAutoMatchMapsCommonAndroidApps() {
        val cases = listOf(
            AppEntry("com.google.android.dialer", ".Dialer", "Phone", true) to PixelGlyphId.PHONE,
            AppEntry("com.google.android.apps.messaging", ".Main", "Messages", true) to PixelGlyphId.MESSAGES,
            AppEntry("com.android.camera2", ".CameraActivity", "Camera", true) to PixelGlyphId.CAMERA,
            AppEntry("com.android.chrome", ".Main", "Chrome", false) to PixelGlyphId.BROWSER,
            AppEntry("com.google.android.gm", ".Gmail", "Gmail", false) to PixelGlyphId.MAIL,
            AppEntry("com.google.android.apps.maps", ".Maps", "Maps", false) to PixelGlyphId.MAPS,
            AppEntry("com.spotify.music", ".Main", "Spotify", false) to PixelGlyphId.MUSIC,
            AppEntry("com.google.android.calendar", ".Cal", "Calendar", true) to PixelGlyphId.CALENDAR,
            AppEntry("com.google.android.deskclock", ".Clock", "Clock", true) to PixelGlyphId.CLOCK,
            AppEntry("com.google.android.calculator", ".Calc", "Calculator", true) to PixelGlyphId.CALC,
            AppEntry("com.android.settings", ".Settings", "Settings", true) to PixelGlyphId.SETTINGS,
            AppEntry("com.google.android.documentsui", ".Files", "Files", true) to PixelGlyphId.FILES,
            AppEntry("com.google.android.youtube", ".Watch", "YouTube", false) to PixelGlyphId.VIDEO,
            AppEntry("com.google.android.apps.photos", ".Photos", "Photos", false) to PixelGlyphId.PHOTO,
            AppEntry("com.github.android", ".Main", "GitHub", false) to PixelGlyphId.CODE,
            AppEntry("com.google.android.apps.bard", ".Gemini", "Gemini", false) to PixelGlyphId.AI,
            AppEntry("com.instagram.android", ".Main", "Instagram", false) to PixelGlyphId.SOCIAL,
            AppEntry("com.android.vending", ".AssetBrowser", "Play Store", false) to PixelGlyphId.SHOP
        )

        for ((app, expected) in cases) {
            assertEquals("Expected ${expected.name} for ${app.label}", expected, PixelGlyphLibrary.autoMatchFor(app))
        }

        val unknown = AppEntry("org.example.obscure", ".Main", "Quasar", false)
        assertNull(PixelGlyphLibrary.autoMatchFor(unknown))
    }

    @Test
    fun backupCodecRoundTripsAllSettingsAndSpecialCharacters() {
        val original = LauncherSettings(
            themeId = LauncherThemeId.AMBER_CRT,
            displayFont = PixelFontChoice.SILKSCREEN,
            bodyFont = PixelFontChoice.VT323,
            iconStyle = LauncherIconStyle.PIXEL_GLYPH,
            pixelIconGridSize = 12,
            essentialsColumns = 5,
            displayContrast = DisplayContrastPreset.CRISP,
            dotGridDensity = DotGridDensity.DENSE,
            homeLayoutMode = HomeLayoutMode.ESSENTIALS_LIST,
            pinnedComponents = listOf("com.a/.Main", "com.b/.Main"),
            guardedComponents = setOf("com.social/.Feed", "com.video/.Watch"),
            hiddenComponents = setOf("com.bloat/.App"),
            folders = listOf(
                HomeFolder(
                    id = "f1",
                    title = "WORK",
                    glyph = FolderGlyph.WORK,
                    componentKeys = listOf("com.a/.Main", "com.c/.Mail"),
                    isEnlarged = true
                )
            ),
            appAliases = mapOf(
                "com.a/.Main" to "Dial \"Direct\" \\ 1",
                "com.b/.Main" to "Inbox"
            ),
            customAppGlyphs = mapOf(
                "com.a/.Main" to PixelGlyphId.TERMINAL.name,
                "com.b/.Main" to PixelGlyphId.SHIELD.name
            ),
            showNotificationDots = false,
            frictionMode = FrictionMode.SELECTED_ONLY,
            frictionCodeLength = 6,
            frictionCooldownSeconds = 5,
            intentBudgetEnabled = false,
            defaultBudgetMinutes = 15,
            workProfileEnabled = true,
            workStartMinute = 8 * 60 + 30,
            workEndMinute = 18 * 60,
            workThemeId = LauncherThemeId.PAPER_EINK,
            nightDetoxEnabled = true,
            nightDetoxStartMinute = 23 * 60,
            nightDetoxEndMinute = 6 * 60 + 30,
            nightDetoxThemeId = LauncherThemeId.TERMINAL,
            use24HourClock = false,
            showClockWidget = false,
            showTelemetryWidget = true,
            showWidgetBay = false,
            enabledWidgets = listOf(
                HomeWidgetType.FOCUS_POMODORO,
                HomeWidgetType.WEATHER_WORLD_CLOCK,
                HomeWidgetType.NATIVE_WIDGET
            ),
            showPixelGridOverlay = false,
            autoFocusSearchInDrawer = false,
            autoLaunchSingleMatch = false,
            swipeDownAction = GestureAction.OPEN_SETTINGS,
            doubleTapAction = GestureAction.LOCK_SCREEN,
            swipeLeftAction = GestureAction.TOGGLE_THEME,
            swipeRightAction = GestureAction.OPEN_DRAWER,
            hapticsEnabled = false,
            retroSoundsEnabled = false,
            weatherCity = "TOKYO",
            weatherLatitude = 35.6762,
            weatherLongitude = 139.6503,
            weatherUseFahrenheit = true,
            worldClockZoneId = "Asia/Tokyo",
            worldClockCode = "TYO",
            habits = listOf(
                HabitItem("h1", "Read 20 pages", setOf("2026-12-13", "2026-12-14"))
            ),
            countdownTitle = "SHIP V2",
            countdownTargetIsoDate = "2027-01-01",
            dailyStepGoal = 12000,
            focusMinutes = 50,
            focusLockEnabled = false,
            checklistItems = listOf(
                ChecklistItem("c1", "Test \"quoted\" note", true, 100L),
                ChecklistItem("c2", "Backup restore check", false, 200L)
            )
        )

        val json = LauncherBackupCodec.exportToJson(original)
        val restored = LauncherBackupCodec.importFromJson(json).getOrThrow()

        assertEquals(original.themeId, restored.themeId)
        assertEquals(original.displayFont, restored.displayFont)
        assertEquals(original.bodyFont, restored.bodyFont)
        assertEquals(original.iconStyle, restored.iconStyle)
        assertEquals(12, restored.pixelIconGridSize)
        assertEquals(5, restored.essentialsColumns)
        assertEquals(DisplayContrastPreset.CRISP, restored.displayContrast)
        assertEquals(DotGridDensity.DENSE, restored.dotGridDensity)
        assertEquals(original.homeLayoutMode, restored.homeLayoutMode)
        assertEquals(original.pinnedComponents, restored.pinnedComponents)
        assertEquals(original.guardedComponents, restored.guardedComponents)
        assertEquals(original.hiddenComponents, restored.hiddenComponents)
        assertEquals(original.folders, restored.folders)
        assertEquals(original.appAliases, restored.appAliases)
        assertEquals(original.customAppGlyphs, restored.customAppGlyphs)
        assertEquals(original.showNotificationDots, restored.showNotificationDots)
        assertEquals(original.frictionMode, restored.frictionMode)
        assertEquals(original.frictionCodeLength, restored.frictionCodeLength)
        assertEquals(original.frictionCooldownSeconds, restored.frictionCooldownSeconds)
        assertEquals(original.intentBudgetEnabled, restored.intentBudgetEnabled)
        assertEquals(original.defaultBudgetMinutes, restored.defaultBudgetMinutes)
        assertEquals(original.workProfileEnabled, restored.workProfileEnabled)
        assertEquals(original.workStartMinute, restored.workStartMinute)
        assertEquals(original.workEndMinute, restored.workEndMinute)
        assertEquals(original.workThemeId, restored.workThemeId)
        assertEquals(original.nightDetoxEnabled, restored.nightDetoxEnabled)
        assertEquals(original.nightDetoxStartMinute, restored.nightDetoxStartMinute)
        assertEquals(original.nightDetoxEndMinute, restored.nightDetoxEndMinute)
        assertEquals(original.nightDetoxThemeId, restored.nightDetoxThemeId)
        assertEquals(original.use24HourClock, restored.use24HourClock)
        assertEquals(original.showClockWidget, restored.showClockWidget)
        assertEquals(original.showTelemetryWidget, restored.showTelemetryWidget)
        assertEquals(original.showWidgetBay, restored.showWidgetBay)
        assertEquals(original.enabledWidgets, restored.enabledWidgets)
        assertEquals(original.showPixelGridOverlay, restored.showPixelGridOverlay)
        assertEquals(original.autoFocusSearchInDrawer, restored.autoFocusSearchInDrawer)
        assertEquals(original.autoLaunchSingleMatch, restored.autoLaunchSingleMatch)
        assertEquals(original.swipeDownAction, restored.swipeDownAction)
        assertEquals(GestureAction.LOCK_SCREEN, restored.doubleTapAction)
        assertEquals(original.swipeLeftAction, restored.swipeLeftAction)
        assertEquals(original.swipeRightAction, restored.swipeRightAction)
        assertEquals(original.hapticsEnabled, restored.hapticsEnabled)
        assertEquals(original.retroSoundsEnabled, restored.retroSoundsEnabled)
        assertEquals(original.weatherCity, restored.weatherCity)
        assertEquals(original.weatherLatitude, restored.weatherLatitude, 0.0001)
        assertEquals(original.weatherLongitude, restored.weatherLongitude, 0.0001)
        assertEquals(original.weatherUseFahrenheit, restored.weatherUseFahrenheit)
        assertEquals(original.worldClockZoneId, restored.worldClockZoneId)
        assertEquals(original.worldClockCode, restored.worldClockCode)
        assertEquals(original.habits, restored.habits)
        assertEquals(original.countdownTitle, restored.countdownTitle)
        assertEquals(original.countdownTargetIsoDate, restored.countdownTargetIsoDate)
        assertEquals(original.dailyStepGoal, restored.dailyStepGoal)
        assertEquals(original.focusMinutes, restored.focusMinutes)
        assertEquals(original.focusLockEnabled, restored.focusLockEnabled)
        assertEquals(original.checklistItems, restored.checklistItems)
        assertTrue(restored.hasSeededDefaults)
    }

    @Test
    fun backupCodecRejectsInvalidSchemaAndClampsBounds() {
        assertFalse(LauncherBackupCodec.importFromJson("not json").isSuccess)
        assertFalse(LauncherBackupCodec.importFromJson("{}").isSuccess)
        assertFalse(LauncherBackupCodec.importFromJson("""{"schemaVersion": 99}""").isSuccess)

        val outOfBounds = LauncherBackupCodec.importFromJson(
            """
            {
              "schemaVersion": 2,
              "pixelIconGridSize": 99,
              "essentialsColumns": 1,
              "frictionCodeLength": 2,
              "dailyStepGoal": 10
            }
            """.trimIndent()
        ).getOrThrow()

        assertEquals(24, outOfBounds.pixelIconGridSize)
        assertEquals(3, outOfBounds.essentialsColumns)
        assertEquals(4, outOfBounds.frictionCodeLength)
        assertEquals(1000, outOfBounds.dailyStepGoal)
    }
}
