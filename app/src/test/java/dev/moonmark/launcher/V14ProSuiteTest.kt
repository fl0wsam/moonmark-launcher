package dev.moonmark.launcher

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.data.LocalCrashHandler
import dev.moonmark.launcher.data.SettingsRepository
import dev.moonmark.launcher.domain.DetoxStatsLogic
import dev.moonmark.launcher.domain.FrictionGateLogic
import dev.moonmark.launcher.domain.HomeAppsOrderLogic
import dev.moonmark.launcher.domain.PersianCalendarLogic
import dev.moonmark.launcher.domain.SpotlightCommandId
import dev.moonmark.launcher.domain.SpotlightSearchEngine
import dev.moonmark.launcher.keyboard.KeyboardSuggestionEngine
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.AppIntMapCodec
import dev.moonmark.launcher.model.AppLanguageMode
import dev.moonmark.launcher.model.ChecklistItem
import dev.moonmark.launcher.model.DetoxDayRecord
import dev.moonmark.launcher.model.DetoxHistoryCodec
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.HabitItem
import dev.moonmark.launcher.model.HomeAppsSortMode
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.PinnedShortcutEntry
import dev.moonmark.launcher.theme.resolveIsPersian
import dev.moonmark.launcher.theme.stringsFor
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class V14ProSuiteTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun app(pkg: String, label: String): AppEntry = AppEntry(
        packageName = pkg,
        activityName = "$pkg.MainActivity",
        label = label
    )

    // --- 1. Top Anchors + Smart Frecency ---

    @Test
    fun topAnchorsStayLockedFirstAcrossRecentFrecencyAndAllRecentModes() {
        val phone = app("com.phone", "Phone")
        val cam = app("com.cam", "Camera")
        val chat = app("com.chat", "Chat")
        val maps = app("com.maps", "Maps")
        val notes = app("com.notes", "Notes")
        val all = listOf(phone, cam, chat, maps, notes)
        val pinned = listOf(phone.componentKey, cam.componentKey, chat.componentKey, maps.componentKey)
        val now = 10_000_000_000L

        val lastUsed = mapOf(
            phone.componentKey to now - 72L * 3_600_000L, // old
            cam.componentKey to now - 10_000L,            // freshest
            chat.componentKey to now - 600_000L,
            maps.componentKey to now - 3_600_000L,
            notes.componentKey to now - 1_000L            // super fresh unpinned
        )

        // Lock Phone at slot 1 in RECENT_USAGE
        val recOrdered = HomeAppsOrderLogic.orderHomeApps(
            allApps = all,
            pinnedKeys = pinned,
            hiddenKeys = emptySet(),
            vaultedKeys = emptySet(),
            sortMode = HomeAppsSortMode.RECENT_USAGE,
            appLastUsedMs = lastUsed,
            anchoredKeys = listOf(phone.componentKey),
            nowMs = now
        )
        assertEquals(listOf("Phone", "Camera", "Chat", "Maps"), recOrdered.map { it.label })

        // Lock Phone at slot 1 in ALL_RECENT (unpinned Notes becomes #2 right after Phone)
        val allRecOrdered = HomeAppsOrderLogic.orderHomeApps(
            allApps = all,
            pinnedKeys = pinned,
            hiddenKeys = emptySet(),
            vaultedKeys = emptySet(),
            sortMode = HomeAppsSortMode.ALL_RECENT,
            appLastUsedMs = lastUsed,
            anchoredKeys = listOf(phone.componentKey),
            nowMs = now
        )
        assertEquals("Phone", allRecOrdered[0].label)
        assertEquals("Notes", allRecOrdered[1].label)
        assertEquals("Camera", allRecOrdered[2].label)
    }

    @Test
    fun frecencyBalancesHeavyHabitualUseAgainstOneTimeRecentLaunch() {
        val habitual = app("com.habitual", "Telegram")
        val oneOff = app("com.oneoff", "Calculator")
        val now = 20_000_000_000L

        // Habitual opened 120 times, last used 2 hours ago; oneOff opened 1 time, 10 minutes ago
        val lastUsed = mapOf(
            habitual.componentKey to now - 2L * 3_600_000L,
            oneOff.componentKey to now - 10L * 60_000L
        )
        val counts = mapOf(
            habitual.componentKey to 120,
            oneOff.componentKey to 1
        )

        val frecencyOrdered = HomeAppsOrderLogic.orderHomeApps(
            allApps = listOf(oneOff, habitual),
            pinnedKeys = listOf(oneOff.componentKey, habitual.componentKey),
            hiddenKeys = emptySet(),
            vaultedKeys = emptySet(),
            sortMode = HomeAppsSortMode.FRECENCY,
            appLastUsedMs = lastUsed,
            appLaunchCounts = counts,
            nowMs = now
        )
        assertEquals(listOf("Telegram", "Calculator"), frecencyOrdered.map { it.label })
    }

    // --- 2. Per-App Daily Limits & 7-Day Detox History ---

    @Test
    fun dailyAppLimitTriggersEscalatedFrictionEvenWhenBaseFrictionIsOff() {
        val insta = app("com.instagram.android", "Instagram")
        val settings = LauncherSettings(
            frictionMode = FrictionMode.OFF,
            frictionCodeLength = 4,
            frictionCooldownSeconds = 0,
            appDailyLimitsMinutes = mapOf(insta.componentKey to 30)
        )

        // Under limit -> no friction
        assertFalse(
            FrictionGateLogic.shouldRequireFriction(
                componentKey = insta.componentKey,
                settings = settings,
                packageUsageMinutesToday = mapOf("com.instagram.android" to 25L)
            )
        )

        // At/over limit -> friction forced & escalated to >=6 digits and >=5s pause
        assertTrue(
            FrictionGateLogic.shouldRequireFriction(
                componentKey = insta.componentKey,
                settings = settings,
                packageUsageMinutesToday = mapOf("com.instagram.android" to 30L)
            )
        )
        val (len, cooldown) = FrictionGateLogic.effectiveChallengeParams(4, 0, limitExceeded = true)
        assertEquals(6, len)
        assertEquals(5, cooldown)
    }

    @Test
    fun detoxHistoryCodecAndSevenDayWindowPersistAndPruneOldEntries() {
        val today = LocalDate.of(2026, 12, 22)
        var history = emptyMap<String, DetoxDayRecord>()
        history = DetoxStatsLogic.upsertDayHistory(history, today.minusDays(20), resistedDelta = 9)
        history = DetoxStatsLogic.upsertDayHistory(history, today.minusDays(2), resistedDelta = 3, screenMinutesOverride = 95)
        history = DetoxStatsLogic.upsertDayHistory(history, today, resistedDelta = 4, unlocksDelta = 1, screenMinutesOverride = 42)

        val encoded = DetoxHistoryCodec.encode(history)
        val decoded = DetoxHistoryCodec.decode(encoded)
        val seven = DetoxStatsLogic.lastSevenDays(decoded, today = today)

        assertEquals(7, seven.size)
        assertEquals(today.minusDays(6).toString(), seven.first().dateIso)
        assertEquals(today.toString(), seven.last().dateIso)
        assertEquals(4, seven.last().resisted)
        assertEquals(1, seven.last().unlocks)
        assertEquals(42L, seven.last().screenMinutes)
        assertEquals(3, seven[4].resisted)
        assertEquals(95L, seven[4].screenMinutes)
    }

    // --- 3. Offline EN/FA Keyboard Suggestions & Personal Dictionary ---

    @Test
    fun keyboardSuggestionsSupportEnglishPrefixTypoRescueAndCapitalization() {
        val prefixHits = KeyboardSuggestionEngine.suggest(
            rawPrefix = "tomor",
            language = KeyboardLanguage.EN
        )
        assertTrue("Expected tomorrow in $prefixHits", "tomorrow" in prefixHits)

        val capHits = KeyboardSuggestionEngine.suggest(
            rawPrefix = "Tomor",
            language = KeyboardLanguage.EN
        )
        assertTrue("Expected Tomorrow capitalized in $capHits", "Tomorrow" in capHits)

        val typoHits = KeyboardSuggestionEngine.suggest(
            rawPrefix = "teh",
            language = KeyboardLanguage.EN
        )
        assertTrue("Expected 'the' typo rescue in $typoHits", "the" in typoHits)
    }

    @Test
    fun keyboardSuggestionsSupportPersianPrefixZwnjRescueAndPersonalDictionary() {
        // ZWNJ rescue: typing "میخوام" suggests proper "می‌خوام"
        val zwnjHits = KeyboardSuggestionEngine.suggest(
            rawPrefix = "میخوام",
            language = KeyboardLanguage.FA
        )
        assertEquals("می\u200Cخوام", zwnjHits.firstOrNull())

        // User-learned word gets boosted to top
        val learnedHits = KeyboardSuggestionEngine.suggest(
            rawPrefix = "مون",
            language = KeyboardLanguage.FA,
            userWords = mapOf("مون\u200Cمارک" to 25)
        )
        assertEquals("مون\u200Cمارک", learnedHits.firstOrNull())

        // Word extraction before cursor
        assertEquals("می‌خوام", KeyboardSuggestionEngine.extractCurrentWord("سلام می‌خوام", KeyboardLanguage.FA))
        assertEquals("", KeyboardSuggestionEngine.extractCurrentWord("hello ", KeyboardLanguage.EN))
    }

    // --- 4. Monthly Shamsi & Gregorian Calendar Grid ---

    @Test
    fun persianMonthlyCalendarComputesLeapEsfandAnd42CellGridAccurately() {
        // 1403 is a Jalali leap year (Esfand = 30 days); 1404 is common (Esfand = 29 days)
        assertEquals(30, PersianCalendarLogic.shamsiMonthLength(1403, 12))
        assertEquals(29, PersianCalendarLogic.shamsiMonthLength(1404, 12))
        assertEquals(31, PersianCalendarLogic.shamsiMonthLength(1405, 1))
        assertEquals(30, PersianCalendarLogic.shamsiMonthLength(1405, 7))

        val (y2, m2) = PersianCalendarLogic.addShamsiMonths(1405, 12, 1)
        assertEquals(1406, y2)
        assertEquals(1, m2)

        val today = LocalDate.of(2026, 3, 21) // 1405/01/01 Nowruz (Saturday)
        val shamsiGrid = PersianCalendarLogic.buildShamsiMonthGrid(
            year = 1405,
            month = 1,
            today = today,
            persianScript = true
        )
        assertEquals(31, shamsiGrid.cells.size)
        assertEquals(0, shamsiGrid.leadingBlanks) // Saturday = index 0 in Persian week
        val firstCell = shamsiGrid.cells.first()
        assertEquals(1, firstCell.dayNumber)
        assertEquals(today, firstCell.gregorianDate)
        assertTrue(firstCell.isToday)
        assertTrue(shamsiGrid.titlePrimary.contains("فروردین"))

        val gregGrid = PersianCalendarLogic.buildGregorianMonthGrid(
            year = 2026,
            month = 12,
            today = LocalDate.of(2026, 12, 22)
        )
        assertEquals(31, gregGrid.cells.size)
        assertTrue(gregGrid.cells.any { it.dayNumber == 22 && it.isToday })
    }

    // --- 5. Spotlight 3.0 Slash Commands & Internal Search ---

    @Test
    fun spotlight3MatchesNewSlashCommandsAndInternalTasksHabitsShortcuts() {
        assertEquals(SpotlightCommandId.UPDATE, SpotlightSearchEngine.matchCommands("/update").first().id)
        assertEquals(SpotlightCommandId.WIFI, SpotlightSearchEngine.matchCommands("/wifi").first().id)
        assertEquals(SpotlightCommandId.BLUETOOTH, SpotlightSearchEngine.matchCommands("/bt").first().id)
        val timer = SpotlightSearchEngine.matchCommands("/timer 15").first()
        assertEquals(SpotlightCommandId.TIMER, timer.id)
        assertEquals("15", timer.argument)

        val tasks = listOf(
            ChecklistItem("1", "Buy coffee beans", completed = false),
            ChecklistItem("2", "Pay rent", completed = true)
        )
        val habits = listOf(
            HabitItem("h1", "Read 20 pages", emptySet()),
            HabitItem("h2", "Walk 8k steps", emptySet())
        )
        val shortcuts = listOf(
            PinnedShortcutEntry("s1", "com.chrome", "sc1", "GitHub Dashboard")
        )

        assertEquals(listOf("1"), SpotlightSearchEngine.matchChecklistItems(tasks, "cof").map { it.id })
        assertEquals(listOf("h1"), SpotlightSearchEngine.matchHabits(habits, "read").map { it.id })
        assertEquals(listOf("s1"), SpotlightSearchEngine.matchPinnedShortcuts(shortcuts, "gd").map { it.id })
        // Slash commands should NOT trigger internal task matches
        assertTrue(SpotlightSearchEngine.matchChecklistItems(tasks, "/coffee").isEmpty())
    }

    // --- 6. Localization & RTL Resolution ---

    @Test
    fun localizationResolvesEnglishPersianAndSystemModes() {
        assertTrue(resolveIsPersian(AppLanguageMode.PERSIAN, "en"))
        assertFalse(resolveIsPersian(AppLanguageMode.ENGLISH, "fa"))
        assertTrue(resolveIsPersian(AppLanguageMode.SYSTEM, "fa-IR"))
        assertFalse(resolveIsPersian(AppLanguageMode.SYSTEM, "en-US"))

        val fa = stringsFor(true)
        val en = stringsFor(false)
        assertTrue(fa.isPersian)
        assertFalse(en.isPersian)
        assertTrue(fa.settingsHeader.contains("تنظیمات"))
        assertTrue(en.settingsHeader.contains("CONFIG"))
    }

    // --- 7. Offline Crash Report Formatting ---

    @Test
    fun crashReportFormatterIncludesMetadataSanitizesAndBoundsLength() {
        val deepMessage = "X".repeat(25_000)
        val report = LocalCrashHandler.formatCrashReport(
            threadName = "main\ninjected",
            throwable = IllegalStateException(deepMessage),
            versionName = "1.4.0",
            versionCode = 5,
            apiLevel = 36,
            deviceModel = "Pixel 9\u0000<script>",
            timestampIso = "2026-12-22T17:00:00Z"
        )
        assertTrue(report.length <= LocalCrashHandler.MAX_REPORT_CHARS)
        assertTrue(report.contains("VERSION: 1.4.0 (5)"))
        assertTrue(report.contains("ANDROID API: 36"))
        assertTrue(report.endsWith("... [TRUNCATED]"))
        assertFalse(report.contains("<script>"))
    }

    // --- 8. Backup Codec & SettingsRepository Persistence ---

    @Test
    fun backupAndDataStorePersistAllV14SettingsCleanly() = runTest {
        val codecMap = AppIntMapCodec.decode(AppIntMapCodec.encode(mapOf("a/b" to 30, "c/d" to 60)))
        assertEquals(mapOf("a/b" to 30, "c/d" to 60), codecMap)

        val original = LauncherSettings(
            homeAppsSortMode = HomeAppsSortMode.FRECENCY,
            anchoredHomeKeys = listOf("com.a/.Main", "com.b/.Main"),
            appDailyLimitsMinutes = mapOf("com.social/.Main" to 30),
            mutedDigestPackages = setOf("com.noisy.app"),
            keyboardSuggestionsEnabled = false,
            appLanguageMode = AppLanguageMode.PERSIAN
        )
        val json = LauncherBackupCodec.exportToJson(original)
        val restored = LauncherBackupCodec.importFromJson(json).getOrThrow()
        assertEquals(HomeAppsSortMode.FRECENCY, restored.homeAppsSortMode)
        assertEquals(listOf("com.a/.Main", "com.b/.Main"), restored.anchoredHomeKeys)
        assertEquals(mapOf("com.social/.Main" to 30), restored.appDailyLimitsMinutes)
        assertEquals(setOf("com.noisy.app"), restored.mutedDigestPackages)
        assertFalse(restored.keyboardSuggestionsEnabled)
        assertEquals(AppLanguageMode.PERSIAN, restored.appLanguageMode)

        val dir = tempFolder.newFolder("ds_v14_test")
        val repo = SettingsRepository(
            configStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "cfg.preferences_pb") },
            runtimeStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "rt.preferences_pb") },
            imeStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "ime.preferences_pb") },
            legacyStore = null,
            defaultLiteMode = false
        )

        assertTrue(repo.toggleAnchoredHomeApp("com.a/.Main"))
        repo.setAppDailyLimitMinutes("com.social/.Main", 45)
        repo.setDigestPackageMuted("com.noisy", true)
        repo.setAppLanguageMode(AppLanguageMode.PERSIAN)
        repo.setKeyboardSuggestionsEnabled(false)
        repo.recordKeyboardLearnedWord("سلامت")
        repo.recordRecentAppLaunch("com.a/.Main", timestampMs = 5_000L)
        repo.recordRecentAppLaunch("com.a/.Main", timestampMs = 6_000L)
        repo.recordImpulseResisted(today = LocalDate.of(2026, 12, 22))
        repo.recordTodayScreenMinutes(77L, today = LocalDate.of(2026, 12, 22))

        val loaded = repo.settingsFlow.first()
        assertEquals(listOf("com.a/.Main"), loaded.anchoredHomeKeys)
        assertTrue("com.a/.Main" in loaded.pinnedComponents)
        assertEquals(45, loaded.appDailyLimitsMinutes["com.social/.Main"])
        assertTrue("com.noisy" in loaded.mutedDigestPackages)
        assertEquals(AppLanguageMode.PERSIAN, loaded.appLanguageMode)
        assertFalse(loaded.keyboardSuggestionsEnabled)
        assertEquals(1, loaded.keyboardUserWords["سلامت"])
        assertEquals(2, loaded.appLaunchCounts["com.a/.Main"])
        assertEquals(1, loaded.detoxHistory7d["2026-12-22"]?.resisted)
        assertEquals(77L, loaded.detoxHistory7d["2026-12-22"]?.screenMinutes)

        // Clearing personal dictionary & unpinning cleans anchor
        repo.clearKeyboardUserWords()
        repo.togglePinned("com.a/.Main")
        repo.clearAllAppDailyLimits()
        val cleaned = repo.settingsFlow.first()
        assertTrue(cleaned.keyboardUserWords.isEmpty())
        assertTrue(cleaned.anchoredHomeKeys.isEmpty())
        assertTrue(cleaned.appDailyLimitsMinutes.isEmpty())
    }
}
