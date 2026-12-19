package dev.moonmark.launcher

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.data.SettingsRepository
import dev.moonmark.launcher.domain.MoonPhaseLogic
import dev.moonmark.launcher.domain.PersianCalendarLogic
import dev.moonmark.launcher.domain.SpotlightCommandId
import dev.moonmark.launcher.domain.SpotlightSearchEngine
import dev.moonmark.launcher.keyboard.ClipboardHistoryLogic
import dev.moonmark.launcher.keyboard.KeyboardLayoutEngine
import dev.moonmark.launcher.keyboard.KeyboardPage
import dev.moonmark.launcher.keyboard.KeyboardRuntimeState
import dev.moonmark.launcher.keyboard.PixelSymbolCategory
import dev.moonmark.launcher.model.KeyboardHapticStrength
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.LunarDialComplication
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.model.WeatherSnapshot
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.PersianTextSupport
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class V12FeaturesAndMigrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun moonPhaseLogicMatchesAstronomicalQuartersAndTerminatorGeometry() {
        val refNewMs = 947_182_440L * 1000L
        val synodicMs = (MoonPhaseLogic.SYNODIC_MONTH_DAYS * 86_400_000.0).toLong()

        val newMoon = MoonPhaseLogic.compute(refNewMs)
        assertEquals("NEW", newMoon.shortCode)
        assertEquals(0, newMoon.illuminationPercent)
        assertFalse(MoonPhaseLogic.isLitAtNormalized(0f, 0f, 0f))

        val firstQtr = MoonPhaseLogic.compute(refNewMs + synodicMs / 4L)
        assertEquals("1QT", firstQtr.shortCode)
        assertTrue(firstQtr.illuminationPercent in 48..52)
        assertTrue(MoonPhaseLogic.isLitAtNormalized(0.5f, 0f, 0.25f))
        assertFalse(MoonPhaseLogic.isLitAtNormalized(-0.5f, 0f, 0.25f))

        val fullMoon = MoonPhaseLogic.compute(refNewMs + synodicMs / 2L)
        assertEquals("FUL", fullMoon.shortCode)
        assertEquals(100, fullMoon.illuminationPercent)
        assertTrue(MoonPhaseLogic.isLitAtNormalized(0f, 0f, 0.5f))

        val lastQtr = MoonPhaseLogic.compute(refNewMs + (synodicMs * 3L) / 4L)
        assertEquals("3QT", lastQtr.shortCode)
        assertTrue(lastQtr.illuminationPercent in 48..52)
        assertTrue(MoonPhaseLogic.isLitAtNormalized(-0.5f, 0f, 0.75f))
        assertFalse(MoonPhaseLogic.isLitAtNormalized(0.5f, 0f, 0.75f))
    }

    @Test
    fun persianCalendarInverseRoundTripsAcrossLeapAndNormalYears() {
        assertEquals(LocalDate.of(2026, 3, 21), PersianCalendarLogic.toGregorian(1405, 1, 1))
        assertEquals(LocalDate.of(2026, 12, 19), PersianCalendarLogic.toGregorian(1405, 9, 28))
        assertEquals(LocalDate.of(2025, 3, 20), PersianCalendarLogic.toGregorian(1403, 12, 30))
        assertNull(PersianCalendarLogic.toGregorian(1404, 12, 30)) // Non-leap year rejects Esfand 30

        var cursor = LocalDate.of(2024, 1, 1)
        repeat(1000) {
            val shamsi = PersianCalendarLogic.fromGregorian(cursor)
            val back = PersianCalendarLogic.toGregorian(shamsi.year, shamsi.month, shamsi.day)
            assertEquals("Round-trip failed for $cursor -> $shamsi", cursor, back)
            cursor = cursor.plusDays(1)
        }
    }

    @Test
    fun spotlight2UnitDateAndSlashCommandsWorkOffline() {
        val miles = SpotlightSearchEngine.evaluateUnitConversion("100 km to mi")
        assertNotNull(miles)
        assertEquals("mi", miles!!.outputUnit)
        assertEquals(62.137119, miles.numericValue, 0.001)

        val tempC = SpotlightSearchEngine.evaluateUnitConversion("72 f to c")
        assertNotNull(tempC)
        assertEquals(22.222222, tempC!!.numericValue, 0.001)

        val dataMb = SpotlightSearchEngine.evaluateUnitConversion("۲.۵ gb in mb")
        assertNotNull(dataMb)
        assertEquals(2560.0, dataMb!!.numericValue, 0.001)

        assertNull(SpotlightSearchEngine.evaluateUnitConversion("10 km to kg"))

        val toGreg = SpotlightSearchEngine.evaluateDateConversion("1405/01/01")
        assertNotNull(toGreg)
        assertTrue(toGreg!!.primaryOutput.startsWith("2026-03-21"))

        val toShamsi = SpotlightSearchEngine.evaluateDateConversion("2026-12-19")
        assertNotNull(toShamsi)
        assertTrue(toShamsi!!.primaryOutput.startsWith("1405/09/28"))

        val allCmds = SpotlightSearchEngine.matchCommands("/")
        assertEquals(SpotlightCommandId.entries.size, allCmds.size)

        val focusCmd = SpotlightSearchEngine.matchCommands("/focus 45")
        assertEquals(1, focusCmd.size)
        assertEquals(SpotlightCommandId.FOCUS, focusCmd.first().id)
        assertEquals("45", focusCmd.first().argument)
    }

    @Test
    fun keyboardCompactPersianRowClipboardHistoryAndPagedEmojiWork() {
        val standardFa = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(language = KeyboardLanguage.FA, showNumberRow = false, compactPersianRow = false)
        )
        val compactFa = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(language = KeyboardLanguage.FA, showNumberRow = false, compactPersianRow = true)
        )
        assertEquals(12, standardFa.first().size)
        assertEquals(11, compactFa.first().size)
        assertEquals("ج", compactFa.first().last().label)
        assertTrue("چ" in compactFa.first().last().alternates)

        var history = emptyList<String>()
        listOf("one", "two", "three", "four", "five", "six", "two", "   ").forEach {
            history = ClipboardHistoryLogic.record(history, it)
        }
        assertEquals(listOf("two", "six", "five", "four", "three"), history)

        val clipRows = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(page = KeyboardPage.CLIPBOARD, clipboardHistory = history)
        )
        assertEquals(4, clipRows.size)

        val smileyPages = KeyboardLayoutEngine.pixelPageCount(PixelSymbolCategory.SMILEYS)
        assertTrue(smileyPages >= 2)
        val filteredRows = KeyboardLayoutEngine.buildRows(
            state = KeyboardRuntimeState(page = KeyboardPage.PIXEL_SYMBOLS, pixelCategory = PixelSymbolCategory.SMILEYS),
            glyphSupported = { it != "😀" }
        )
        assertEquals(4, filteredRows.size)
        assertFalse(filteredRows.flatten().any { it.output == "😀" })
    }

    @Test
    fun persianTextSupportDetectsArabicScriptAndBackupRoundTripsV12Fields() {
        assertTrue(PersianTextSupport.containsPersianOrArabic("سلام MOONMARK"))
        assertTrue(PersianTextSupport.containsPersianOrArabic("۱۴۰۵"))
        assertFalse(PersianTextSupport.containsPersianOrArabic("MOONMARK // OS 2026"))

        val original = LauncherSettings(
            wallpaperStyle = WallpaperStyle.LUNAR_PHASE,
            homeWallpaperDimPercent = 45,
            lunarDialComplication = LunarDialComplication.MOON_PHASE,
            keyboardCompactPersianRow = true,
            keyboardHapticStrength = KeyboardHapticStrength.STRONG,
            keyboardLongPressDelayMs = 250
        )
        val json = LauncherBackupCodec.exportToJson(original)
        val restored = LauncherBackupCodec.importFromJson(json).getOrThrow()
        assertEquals(WallpaperStyle.LUNAR_PHASE, restored.wallpaperStyle)
        assertEquals(45, restored.homeWallpaperDimPercent)
        assertEquals(LunarDialComplication.MOON_PHASE, restored.lunarDialComplication)
        assertTrue(restored.keyboardCompactPersianRow)
        assertEquals(KeyboardHapticStrength.STRONG, restored.keyboardHapticStrength)
        assertEquals(250, restored.keyboardLongPressDelayMs)
    }

    @Test
    fun settingsRepositoryMigratesLegacyStoreIntoThreePartitionedStoresAndIsolatesStreams() = runTest {
        val dir = tempFolder.newFolder("ds_migration")
        val legacyStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(dir, "legacy.preferences_pb")
        }
        val configStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(dir, "config.preferences_pb")
        }
        val runtimeStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(dir, "runtime.preferences_pb")
        }
        val imeStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(dir, "ime.preferences_pb")
        }

        // Populate legacy monolithic store as v1.1.0 did
        legacyStore.edit { p ->
            p[SettingsRepository.Keys.THEME_ID] = LauncherThemeId.LUNAR_DARK.name
            p[SettingsRepository.Keys.WEATHER_CITY] = "TEHRAN"
            p[SettingsRepository.Keys.RECENT_APPS_RAW] = "com.a/Main\ncom.b/Main"
            p[SettingsRepository.Keys.KB_DEFAULT_LANG] = KeyboardLanguage.FA.name
            p[SettingsRepository.Keys.KB_SHOW_NUMBER_ROW] = false
            p[SettingsRepository.Keys.TOTAL_RESISTED] = 17
        }

        val repo = SettingsRepository(
            configStore = configStore,
            runtimeStore = runtimeStore,
            imeStore = imeStore,
            legacyStore = legacyStore,
            defaultLiteMode = false
        )

        val migrated = repo.settingsFlow.first()
        assertEquals(LauncherThemeId.LUNAR_DARK, migrated.themeId)
        assertEquals("TEHRAN", migrated.weatherCity)
        assertEquals(listOf("com.a/Main", "com.b/Main"), migrated.recentAppKeys)
        assertEquals(KeyboardLanguage.FA, migrated.keyboardDefaultLanguage)
        assertFalse(migrated.keyboardShowNumberRow)
        assertEquals(17, migrated.totalImpulsesResisted)

        // Verify IME store mirrors theme changes while runtime writes stay strictly in runtimeStore
        repo.setTheme(LauncherThemeId.AMBER_CRT)
        assertEquals(LauncherThemeId.AMBER_CRT, repo.imeSettingsFlow.first().themeId)
        assertEquals(LauncherThemeId.AMBER_CRT, repo.wallpaperSettingsFlow.first().themeId)

        repo.recordRecentAppLaunch("com.c/Main")
        repo.saveCachedWeather(WeatherSnapshot(cityName = "TEHRAN", tempCelsius = 21.5, updatedAtMs = 12345L, isLoaded = true))
        val cached = repo.readCachedWeather()
        assertNotNull(cached)
        assertEquals(21.5, cached!!.tempCelsius, 0.01)

        // Verify Habit delete + undo restore
        repo.addHabit("READ 10 PAGES")
        val added = repo.settingsFlow.first().habits.first { it.title == "READ 10 PAGES" }
        val removed = repo.removeHabit(added.id)
        assertNotNull(removed)
        assertFalse(repo.settingsFlow.first().habits.any { it.id == added.id })
        repo.restoreHabit(removed!!)
        assertTrue(repo.settingsFlow.first().habits.any { it.id == added.id })

        // Verify recent emoji persistence
        repo.recordRecentEmoji("🌙")
        repo.recordRecentEmoji("🚀")
        repo.recordRecentEmoji("🌙")
        assertEquals(listOf("🌙", "🚀"), repo.imeSettingsFlow.first().keyboardRecentEmojis)
    }
}
