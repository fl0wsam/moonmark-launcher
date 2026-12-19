package dev.moonmark.launcher

import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.data.SafeHttp
import dev.moonmark.launcher.data.UsageEventsAggregator
import dev.moonmark.launcher.data.WeatherJsonParser
import dev.moonmark.launcher.domain.BreakTrackerLogic
import dev.moonmark.launcher.domain.EffectiveDetoxPolicy
import dev.moonmark.launcher.domain.SpotlightSearchEngine
import dev.moonmark.launcher.domain.VaultPinSecurity
import dev.moonmark.launcher.icon.PixelGlyphId
import dev.moonmark.launcher.icon.PixelGlyphLibrary
import dev.moonmark.launcher.icon.PixelIconKernel
import dev.moonmark.launcher.keyboard.KeyboardLayoutEngine
import dev.moonmark.launcher.keyboard.KeyboardPage
import dev.moonmark.launcher.keyboard.KeyboardRuntimeState
import dev.moonmark.launcher.keyboard.KeyboardTextLogic
import dev.moonmark.launcher.keyboard.ShiftState
import dev.moonmark.launcher.model.AiProviderId
import dev.moonmark.launcher.model.AiQuotaLogic
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.HomeFolder
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.PinnedShortcutCodec
import dev.moonmark.launcher.model.PinnedShortcutEntry
import dev.moonmark.launcher.model.SimpleJson
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.service.NotificationDigestAggregator
import dev.moonmark.launcher.service.RawNotificationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndHardeningTest {

    @Test
    fun vaultPinHashingVerificationAndBackoff() {
        val hash1 = VaultPinSecurity.hashPin("4829")
        val hash2 = VaultPinSecurity.hashPin("4829")
        assertTrue(VaultPinSecurity.isHashed(hash1))
        assertTrue(hash1 != hash2) // Salted uniquely each time
        assertTrue(VaultPinSecurity.verifyPin("4829", hash1))
        assertFalse(VaultPinSecurity.verifyPin("4820", hash1))
        assertTrue(VaultPinSecurity.isLegacyPlaintext("1234"))
        assertTrue(VaultPinSecurity.verifyPin("1234", "1234"))
        assertEquals(0, VaultPinSecurity.lockoutDurationSeconds(4))
        assertEquals(30, VaultPinSecurity.lockoutDurationSeconds(5))
        assertEquals(60, VaultPinSecurity.lockoutDurationSeconds(6))
        assertEquals(300, VaultPinSecurity.lockoutDurationSeconds(10))
    }

    @Test
    fun notificationDigestExcludesVaultedPackages() {
        val records = listOf(
            RawNotificationRecord("com.secret.app", "Secret", "Hi", "msg", false, false, 200L),
            RawNotificationRecord("com.public.app", "Public", "Hello", "world", false, false, 100L)
        )
        val snap = NotificationDigestAggregator.aggregate(
            records = records,
            excludedPackage = "dev.moonmark.launcher",
            excludedPackages = setOf("com.secret.app")
        )
        assertEquals(1, snap.totalUnread)
        assertEquals(listOf("com.public.app"), snap.summaries.map { it.packageName })
    }

    @Test
    fun pinnedShortcutCodecEscapesInjectionDelimiters() {
        val evil = PinnedShortcutEntry(
            id = "pkg/id\tinjected\nnewline",
            packageName = "com.example\tapp",
            shortcutId = "sc\nFAKE\tcom.evil\tsc\tFake\t0",
            label = "Chat\tOne\r\nLine2",
            userSerial = 10L
        )
        val encoded = PinnedShortcutCodec.encode(listOf(evil))
        val decoded = PinnedShortcutCodec.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals(evil.id, decoded.first().id)
        assertEquals(evil.packageName, decoded.first().packageName)
        assertEquals(evil.shortcutId, decoded.first().shortcutId)
        assertEquals("Chat\tOne\nLine2", decoded.first().label)
    }

    @Test
    fun simpleJsonAndBackupPreservePartialFieldsAndRejectHttpSyncUrl() {
        val obj = SimpleJson.parseObject("\uFEFF{\"a\":\"hi\\u0020\\b\\f\\n\",\"b\":null,\"c\":{\"nested\":1.5}}")
        assertEquals("hi \b\u000C\n", obj["a"])
        assertNull(obj["b"])
        assertTrue(obj["c"] is Map<*, *>)

        val base = LauncherSettings(
            folders = listOf(HomeFolder("f1", "WORK", componentKeys = listOf("a/b"))),
            weatherCity = "BERLIN"
        )
        val partial = """{"schemaVersion":2,"aiQuotaSyncUrl":"http://evil.example/q.json","weatherLatitude":999,"defaultBudgetMinutes":9999}"""
        val restored = LauncherBackupCodec.importFromJson(partial, base).getOrThrow()
        assertEquals(1, restored.folders.size) // Not wiped!
        assertEquals("BERLIN", restored.weatherCity)
        assertEquals("", restored.aiQuotaSyncUrl) // Cleartext HTTP stripped
        assertEquals(90.0, restored.weatherLatitude, 0.001)
        assertEquals(180, restored.defaultBudgetMinutes)
        assertFalse(SafeHttp.isValidHttpsUrl("http://192.168.1.2/quota.json"))
        assertTrue(SafeHttp.isValidHttpsUrl("https://api.example.com/quota.json"))
    }

    @Test
    fun aiQuotaAndWeatherJsonParsersHandleFloatsAndNestedData() {
        val aiRaw = """{"claude":{"remaining":74.8,"meta":{"tier":"x"},"plan":"pro"}}"""
        val hints = AiQuotaLogic.parseSyncJson(aiRaw, 1000L)
        assertEquals(74, hints[AiProviderId.CLAUDE]?.remainingPercent)
        assertEquals("PRO", hints[AiProviderId.CLAUDE]?.planLabel)

        val geoRaw = """{"results":[{"name":"Z\u00fcrich","latitude":47.3769,"longitude":8.5417}]}"""
        val city = WeatherJsonParser.parseFirstCity(geoRaw)
        assertNotNull(city)
        assertEquals("ZÜRICH", city!!.name)
    }

    @Test
    fun spotlightMathBoundsRecursionAndFixesUnaryPowerPrecedence() {
        assertNull(SpotlightSearchEngine.evaluateMathExpression("(".repeat(80) + "1" + ")".repeat(80)))
        assertNull(SpotlightSearchEngine.evaluateMathExpression("-".repeat(80) + "1"))
        val negPow = SpotlightSearchEngine.evaluateMathExpression("-2^2")
        assertNotNull(negPow)
        assertEquals(-4.0, negPow!!.numericValue, 0.0001)
    }

    @Test
    fun keyboardShiftDoubleTapEnterPreviousAndNumericAscii() {
        assertEquals(ShiftState.CAPS_LOCK, KeyboardTextLogic.nextShiftState(ShiftState.ONCE, 1000L, 1200L))
        assertEquals(ShiftState.OFF, KeyboardTextLogic.nextShiftState(ShiftState.ONCE, 0L, 1200L))
        assertEquals("PREV", KeyboardTextLogic.formatEnterLabel(KeyboardTextLogic.ACTION_PREVIOUS, KeyboardLanguage.EN))
        assertEquals("قبلی", KeyboardTextLogic.formatEnterLabel(KeyboardTextLogic.ACTION_PREVIOUS, KeyboardLanguage.FA))

        val faAsciiPad = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(
                language = KeyboardLanguage.FA,
                page = KeyboardPage.NUMERIC,
                persianDigitsEnabled = true,
                forceAsciiNumeric = true
            )
        )
        assertEquals("1", faAsciiPad.first().first().output)
    }

    @Test
    fun pixelGlyphLibraryMatchesThreadsToSocialNotBooks() {
        val threads = AppEntry("com.instagram.barcelona", "Main", "Threads")
        assertEquals(PixelGlyphId.SOCIAL, PixelGlyphLibrary.autoMatchFor(threads))
    }

    @Test
    fun pixelGlyphLibraryMatchesCommonPluralAndCompoundApps() {
        assertEquals(PixelGlyphId.NOTES, PixelGlyphLibrary.autoMatchFor(AppEntry("com.samsung.android.app.notes", "M", "Samsung Notes")))
        assertEquals(PixelGlyphId.BOOKS, PixelGlyphLibrary.autoMatchFor(AppEntry("com.google.android.apps.books", "M", "Play Books")))
        assertEquals(PixelGlyphId.GAME, PixelGlyphLibrary.autoMatchFor(AppEntry("com.google.android.play.games", "M", "Play Games")))
        assertEquals(PixelGlyphId.MAIL, PixelGlyphLibrary.autoMatchFor(AppEntry("com.fastmail.app", "M", "Fastmail")))
        assertEquals(PixelGlyphId.SHIELD, PixelGlyphLibrary.autoMatchFor(AppEntry("ch.protonvpn.android", "M", "ProtonVPN")))
        assertEquals(PixelGlyphId.SHIELD, PixelGlyphLibrary.autoMatchFor(AppEntry("com.wireguard.android", "M", "WireGuard")))
        assertEquals(PixelGlyphId.CALC, PixelGlyphLibrary.autoMatchFor(AppEntry("uk.co.nickfines.RealCalc", "M", "RealCalc")))
        assertEquals(PixelGlyphId.BANK, PixelGlyphLibrary.autoMatchFor(AppEntry("com.citi.citimobile", "M", "Citibank")))
        assertEquals(PixelGlyphId.HEALTH, PixelGlyphLibrary.autoMatchFor(AppEntry("com.myfitnesspal.android", "M", "Fitness")))
        assertEquals(PixelGlyphId.TOOLS, PixelGlyphLibrary.autoMatchFor(AppEntry("com.example.tools", "M", "Tools")))
    }

    @Test
    fun vaultPinRejectsNonAsciiDigitsAndCorruptedHashes() {
        assertFalse(VaultPinSecurity.isValidPinFormat("۱۲۳۴"))
        assertFalse(VaultPinSecurity.hasConfiguredPin("corrupted-non-hash"))
        assertFalse(LauncherSettings(vaultPinHash = "garbage").hasVaultPin)
        assertTrue(LauncherSettings(vaultPinHash = VaultPinSecurity.hashPin("9021")).hasVaultPin)
    }

    @Test
    fun simpleJsonRejectsSignedUnicodeEscapesAndBackupDeduplicatesWidgets() {
        assertTrue(runCatching { SimpleJson.parseObject("""{"x":"\u-001"}""") }.isFailure)
        assertTrue(runCatching { SimpleJson.parseObject("""{"x":"\u+001"}""") }.isFailure)
        assertEquals("ا", SimpleJson.parseObject("""{"x":"\u0627"}""")["x"])

        val dupBackup = """{"schemaVersion":2,"enabledWidgets":"AI_QUOTA,AI_QUOTA,MEDIA_DECK,AI_QUOTA"}"""
        val restored = LauncherBackupCodec.importFromJson(dupBackup).getOrThrow()
        assertEquals(listOf(HomeWidgetType.AI_QUOTA, HomeWidgetType.MEDIA_DECK), restored.enabledWidgets)
    }

    @Test
    fun spotlightMathHandlesChainedUnarySignedModuloAndNegativeZero() {
        assertEquals(-2.0, SpotlightSearchEngine.evaluateMathExpression("+-2")!!.numericValue, 1e-6)
        assertEquals(2.0, SpotlightSearchEngine.evaluateMathExpression("++2")!!.numericValue, 1e-6)
        assertEquals(0.125, SpotlightSearchEngine.evaluateMathExpression("2^+-3")!!.numericValue, 1e-6)
        assertEquals(1.0, SpotlightSearchEngine.evaluateMathExpression("10 % -3")!!.numericValue, 1e-6)
        assertEquals(-9.5, SpotlightSearchEngine.evaluateMathExpression("50% - 10")!!.numericValue, 1e-6)
        assertEquals("0", SpotlightSearchEngine.evaluateMathExpression("-0.0000001 * 1")!!.formattedValue)
    }

    @Test
    fun breakTrackerRollsOverDaily() {
        val sameDay = BreakTrackerLogic.recordReturn(
            previousTimestampMs = 1_000_000L,
            nowMs = 1_000_000L + 20 * 60_000L,
            previousLongestMinutes = 45L,
            previousLastMinutes = 10L,
            storedDateIso = "2026-12-19",
            todayIso = "2026-12-19"
        )
        assertEquals(20L, sameDay.lastBreakMinutes)
        assertEquals(45L, sameDay.longestBreakMinutes)

        val nextDay = BreakTrackerLogic.recordReturn(
            previousTimestampMs = 1_000_000L,
            nowMs = 1_000_000L + 15 * 60_000L,
            previousLongestMinutes = 45L,
            previousLastMinutes = 20L,
            storedDateIso = "2026-12-19",
            todayIso = "2026-12-20"
        )
        assertEquals(15L, nextDay.lastBreakMinutes)
        assertEquals(15L, nextDay.longestBreakMinutes)
        assertEquals("2026-12-20", nextDay.statsDateIso)
        assertEquals(0L, BreakTrackerLogic.effectiveTodayMinutes("2026-12-19", 45L, "2026-12-20"))
    }

    @Test
    fun usageEventsAggregatorClampsDayWindowAndExcludesLauncher() {
        val dayStart = 10_000_000L
        val events = listOf(
            UsageEventsAggregator.EventSample("com.app.a", dayStart + 10_000L, UsageEventsAggregator.KIND_RESUMED),
            UsageEventsAggregator.EventSample("com.app.a", dayStart + 130_000L, UsageEventsAggregator.KIND_PAUSED), // 2 min
            UsageEventsAggregator.EventSample("dev.moonmark.launcher", dayStart + 130_000L, UsageEventsAggregator.KIND_RESUMED),
            UsageEventsAggregator.EventSample("dev.moonmark.launcher", dayStart + 310_000L, UsageEventsAggregator.KIND_PAUSED), // excluded
            UsageEventsAggregator.EventSample("com.app.b", dayStart + 310_000L, UsageEventsAggregator.KIND_RESUMED),
            UsageEventsAggregator.EventSample("", dayStart + 490_000L, UsageEventsAggregator.KIND_SCREEN_OFF) // 3 min
        )
        val totals = UsageEventsAggregator.aggregateForegroundMs(
            events = events,
            windowStartMs = dayStart,
            windowEndMs = dayStart + 600_000L,
            excludedPackage = "dev.moonmark.launcher"
        )
        assertEquals(120_000L, totals["com.app.a"])
        assertEquals(180_000L, totals["com.app.b"])
        assertNull(totals["dev.moonmark.launcher"])
    }

    @Test
    fun persianShiftedDiacriticsUseDottedCircleCarrierAndEffectivePolicyDefaultsSelectedOnly() {
        val shiftedFa = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(language = KeyboardLanguage.FA, page = KeyboardPage.ALPHA, shiftState = ShiftState.ONCE)
        )
        val fathatanKey = shiftedFa.flatten().first { it.output == "ً" }
        assertEquals("\u25CCً", fathatanKey.label)

        val pxFa = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(language = KeyboardLanguage.FA, page = KeyboardPage.PIXEL_SYMBOLS)
        )
        assertTrue(pxFa.last().any { it.label == "ابپ" })
        assertEquals(FrictionMode.SELECTED_ONLY, EffectiveDetoxPolicy().effectiveFrictionMode)
    }

    @Test
    fun pixelIconKernelRejectsBlankAndSolidNativeMonochromeMasks() {
        val blank = IntArray(100) { 0x00000000 }
        val solid = IntArray(100) { 0xFF888888.toInt() }
        val coloredPlate = IntArray(100) { idx ->
            when {
                idx < 25 -> 0x00000000
                idx < 75 -> 0xFFFFFFFF.toInt()
                else -> 0xFF101010.toInt()
            }
        }
        val crispGlyph = IntArray(100) { idx -> if (idx < 30) 0xFF000000.toInt() else 0x00000000 }

        assertFalse(PixelIconKernel.hasUsableAlphaMask(blank))
        assertFalse(PixelIconKernel.hasUsableAlphaMask(solid))
        assertFalse(PixelIconKernel.hasUsableAlphaMask(coloredPlate))
        assertTrue(PixelIconKernel.hasUsableAlphaMask(crispGlyph))
    }
}
