package dev.moonmark.launcher

import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.domain.AppFilterLogic
import dev.moonmark.launcher.domain.FocusScheduleLogic
import dev.moonmark.launcher.domain.PersianCalendarLogic
import dev.moonmark.launcher.domain.SpotlightSearchEngine
import dev.moonmark.launcher.icon.AppFilterXmlParser
import dev.moonmark.launcher.icon.DynamicIconKind
import dev.moonmark.launcher.icon.DynamicIconLogic
import dev.moonmark.launcher.icon.PixelIconKernel
import dev.moonmark.launcher.model.AppCategory
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HostedWidgetSlot
import dev.moonmark.launcher.model.HostedWidgetSlotCodec
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.PinnedShortcutCodec
import dev.moonmark.launcher.model.PinnedShortcutEntry
import dev.moonmark.launcher.model.WidgetHeightSize
import dev.moonmark.launcher.theme.LauncherThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class V24ProFeaturesTest {

    @Test
    fun persianShamsiCalendarConvertsKnownDatesAccurately() {
        val nowruz1403 = PersianCalendarLogic.fromGregorian(LocalDate.of(2024, 3, 20))
        assertEquals(1403, nowruz1403.year)
        assertEquals(1, nowruz1403.month)
        assertEquals(1, nowruz1403.day)

        val nowruz1405 = PersianCalendarLogic.fromGregorian(LocalDate.of(2026, 3, 21))
        assertEquals(1405, nowruz1405.year)
        assertEquals(1, nowruz1405.month)
        assertEquals(1, nowruz1405.day)

        val azar23 = PersianCalendarLogic.fromGregorian(LocalDate.of(2026, 12, 14))
        assertEquals(1405, azar23.year)
        assertEquals(9, azar23.month)
        assertEquals(23, azar23.day)
        assertEquals("23 AZR 1405", PersianCalendarLogic.formatCompactLatin(LocalDate.of(2026, 12, 14)))
        assertEquals("۲۳ آذر ۱۴۰۵", PersianCalendarLogic.formatPersian(LocalDate.of(2026, 12, 14)))
    }

    @Test
    fun spotlightMathCalculatorEvaluatesExpressionsAndPersianDigits() {
        assertEquals("517.5", SpotlightSearchEngine.evaluateMathExpression("450 * 1.15")?.formattedValue)
        assertEquals("750", SpotlightSearchEngine.evaluateMathExpression("(2400 + 600) / 4")?.formattedValue)
        assertEquals("120", SpotlightSearchEngine.evaluateMathExpression("15% of 800")?.formattedValue)
        assertEquals("1024", SpotlightSearchEngine.evaluateMathExpression("2^10")?.formattedValue)
        assertEquals("900", SpotlightSearchEngine.evaluateMathExpression("۴۵۰ * ۲")?.formattedValue)
        assertNull(SpotlightSearchEngine.evaluateMathExpression("2026"))
        assertNull(SpotlightSearchEngine.evaluateMathExpression("10 / 0"))
        assertNull(SpotlightSearchEngine.evaluateMathExpression("whatsapp"))
    }

    @Test
    fun spotlightSearchSupportsFuzzyAcronymAndPersianTypoRescue() {
        val apps = listOf(
            AppEntry("com.whatsapp", ".Main", "WhatsApp", false, category = AppCategory.SOCIAL),
            AppEntry("com.google.android.gms", ".Settings", "Google Settings", true, category = AppCategory.TOOLS),
            AppEntry("com.google.android.googlequicksearchbox", ".Search", "Google", true, category = AppCategory.TOOLS),
            AppEntry("com.slack", ".Main", "Slack", false, userSerial = 10L, isWorkProfile = true, category = AppCategory.SOCIAL, firstInstallTimeMs = 10_000L)
        )

        // Fuzzy subsequence: "whtsp" -> WhatsApp
        val fuzzy = AppFilterLogic.filterAndRank(apps, "whtsp", emptySet())
        assertEquals("WhatsApp", fuzzy.firstOrNull()?.label)

        // Word-initial acronym: "gs" -> Google Settings
        val acronym = AppFilterLogic.filterAndRank(apps, "gs", emptySet())
        assertEquals("Google Settings", acronym.firstOrNull()?.label)

        // Wrong Persian keyboard layout: "لخخلث" -> "google" -> Google
        val rescued = AppFilterLogic.filterAndRank(apps, "لخخلث", emptySet())
        assertTrue("Expected Google from Persian layout typo", rescued.any { it.label == "Google" })

        // Work Profile & NEW category filters
        assertEquals(1, AppFilterLogic.filterByCategory(apps, AppCategory.WORK, emptyList(), 20_000L).size)
        assertEquals(1, AppFilterLogic.filterByCategory(apps, AppCategory.NEW, emptyList(), 20_000L).size)
        assertTrue(apps.last().componentKey.endsWith("#u10"))
    }

    @Test
    fun nativeMonochromeAlphaMaskAndDynamicIconDetectionWork() {
        val ink = 0xFF112233.toInt()
        val mask = intArrayOf(0x00FFFFFF, 0xFF000000.toInt(), 0x80AABBCC.toInt())
        val tinted = PixelIconKernel.tintAlphaMaskToInk(mask, ink)
        assertEquals(0, tinted[0])
        assertEquals(ink, tinted[1])
        assertEquals(0x80112233.toInt(), tinted[2])

        val bits = PixelIconKernel.thresholdAlphaMaskTo1Bit(mask, ink)
        assertEquals(0, bits[0])
        assertEquals(ink, bits[1])
        assertEquals(ink, bits[2])

        val calApp = AppEntry("com.google.android.calendar", ".AllInOne", "Calendar")
        val clkApp = AppEntry("com.google.android.deskclock", ".DeskClock", "Clock")
        val chatApp = AppEntry("com.whatsapp", ".Main", "WhatsApp")
        assertEquals(DynamicIconKind.CALENDAR, DynamicIconLogic.detect(calApp))
        assertEquals(DynamicIconKind.CLOCK, DynamicIconLogic.detect(clkApp))
        assertEquals(DynamicIconKind.NONE, DynamicIconLogic.detect(chatApp))
    }

    @Test
    fun externalIconPackAppFilterXmlParserHandlesStandardAndReversedAttrs() {
        val xml = """
            <resources>
                <item component="ComponentInfo{com.whatsapp/com.whatsapp.Main}" drawable="whatsapp_mono" />
                <item drawable="chrome_mono" component="ComponentInfo{com.android.chrome/.Main}" />
            </resources>
        """.trimIndent()
        val parsed = AppFilterXmlParser.parse(xml)
        assertEquals("whatsapp_mono", parsed["com.whatsapp/com.whatsapp.Main"])
        assertEquals("chrome_mono", parsed["com.android.chrome/com.android.chrome.Main"])
        assertEquals("chrome_mono", parsed["com.android.chrome"])
    }

    @Test
    fun systemDarkLightThemeSyncRespectsSchedulePrecedence() {
        val settings = LauncherSettings(
            themeId = LauncherThemeId.LCD_94,
            systemThemeSyncEnabled = true,
            systemDayThemeId = LauncherThemeId.PAPER_EINK,
            systemNightThemeId = LauncherThemeId.AMBER_CRT,
            workProfileEnabled = true,
            workStartMinute = 9 * 60,
            workEndMinute = 17 * 60,
            workThemeId = LauncherThemeId.CHALK_DOT
        )

        // Outside Work window: follows System Dark/Light
        assertEquals(
            LauncherThemeId.PAPER_EINK,
            FocusScheduleLogic.resolveEffectivePolicy(settings, 20 * 60, isSystemDarkMode = false).effectiveThemeId
        )
        assertEquals(
            LauncherThemeId.AMBER_CRT,
            FocusScheduleLogic.resolveEffectivePolicy(settings, 20 * 60, isSystemDarkMode = true).effectiveThemeId
        )
        // Inside Work window: Work Profile takes precedence over System Sync
        assertEquals(
            LauncherThemeId.CHALK_DOT,
            FocusScheduleLogic.resolveEffectivePolicy(settings, 12 * 60, isSystemDarkMode = true).effectiveThemeId
        )
    }

    @Test
    fun multiWidgetPinnedShortcutsAndV24BackupRoundTrip() {
        val widgets = listOf(
            HostedWidgetSlot(101, "Spotify", WidgetHeightSize.COMPACT),
            HostedWidgetSlot(202, "Calendar", WidgetHeightSize.TALL)
        )
        assertEquals(widgets, HostedWidgetSlotCodec.decode(HostedWidgetSlotCodec.encode(widgets)))

        val shortcuts = listOf(
            PinnedShortcutEntry("id-1", "com.android.chrome", "sc-web", "MOONMARK DOCS", 0L),
            PinnedShortcutEntry("id-2", "org.telegram.messenger", "sc-chat", "SAVED MESSAGES", 0L)
        )
        assertEquals(shortcuts, PinnedShortcutCodec.decode(PinnedShortcutCodec.encode(shortcuts)))

        val original = LauncherSettings(
            calendarDisplayMode = CalendarDisplayMode.DUAL,
            systemThemeSyncEnabled = true,
            systemDayThemeId = LauncherThemeId.CHALK_DOT,
            systemNightThemeId = LauncherThemeId.TERMINAL,
            preferNativeMonochromeIcons = false,
            dynamicIconsEnabled = false,
            selectedIconPackPackage = "com.example.iconpack",
            bottomDockMode = BottomDockMode.QUICK_APPS,
            homePressAction = GestureAction.OPEN_SEARCH,
            pinnedShortcuts = shortcuts
        )
        val json = LauncherBackupCodec.exportToJson(original)
        val restored = LauncherBackupCodec.importFromJson(json).getOrThrow()

        assertEquals(original.calendarDisplayMode, restored.calendarDisplayMode)
        assertEquals(original.systemThemeSyncEnabled, restored.systemThemeSyncEnabled)
        assertEquals(original.systemDayThemeId, restored.systemDayThemeId)
        assertEquals(original.systemNightThemeId, restored.systemNightThemeId)
        assertEquals(original.preferNativeMonochromeIcons, restored.preferNativeMonochromeIcons)
        assertEquals(original.dynamicIconsEnabled, restored.dynamicIconsEnabled)
        assertEquals(original.selectedIconPackPackage, restored.selectedIconPackPackage)
        assertEquals(original.bottomDockMode, restored.bottomDockMode)
        assertEquals(original.homePressAction, restored.homePressAction)
        assertEquals(original.pinnedShortcuts, restored.pinnedShortcuts)
    }
}
