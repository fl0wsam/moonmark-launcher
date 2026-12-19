package dev.moonmark.launcher

import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.keyboard.KeyAction
import dev.moonmark.launcher.keyboard.KeyboardLayoutEngine
import dev.moonmark.launcher.keyboard.KeyboardPage
import dev.moonmark.launcher.keyboard.KeyboardRuntimeState
import dev.moonmark.launcher.keyboard.KeyboardTextLogic
import dev.moonmark.launcher.keyboard.PixelSymbolCategory
import dev.moonmark.launcher.keyboard.ShiftState
import dev.moonmark.launcher.model.HomeBackdropMode
import dev.moonmark.launcher.model.KeyboardHeightPreset
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.wallpaper.WallpaperMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperAndKeyboardTest {

    @Test
    fun persianLayoutContainsAll32LettersPlusAlefMaddaAndZwnj() {
        val baseRows = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(
                language = KeyboardLanguage.FA,
                page = KeyboardPage.ALPHA,
                shiftState = ShiftState.OFF,
                showNumberRow = true,
                persianDigitsEnabled = true
            )
        )
        val shiftedRows = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(
                language = KeyboardLanguage.FA,
                page = KeyboardPage.ALPHA,
                shiftState = ShiftState.ONCE,
                showNumberRow = true,
                persianDigitsEnabled = true
            )
        )

        // 5 rows when persistent number row is enabled
        assertEquals(5, baseRows.size)
        // Number row starts with Persian ۱..۰
        assertEquals(listOf("۱", "۲", "۳", "۴", "۵", "۶", "۷", "۸", "۹", "۰"), baseRows[0].map { it.output })

        val allOutputs = (baseRows + shiftedRows).flatten().flatMap { key ->
            listOf(key.output) + key.alternates
        }.toSet()

        val all32PersianLetters = listOf(
            "ا", "ب", "پ", "ت", "ث", "ج", "چ", "ح", "خ", "د", "ذ", "ر", "ز", "ژ",
            "س", "ش", "ص", "ض", "ط", "ظ", "ع", "غ", "ف", "ق", "ک", "گ", "ل", "م",
            "ن", "و", "ه", "ی"
        )
        all32PersianLetters.forEach { letter ->
            assertTrue("Missing Persian letter: $letter", letter in allOutputs)
        }
        assertTrue("Missing آ (Alef Madda)", "آ" in allOutputs)
        assertTrue("Missing ZWNJ نیم‌فاصله", KeyboardLayoutEngine.ZWNJ_CHAR in allOutputs)

        val zwnjKey = baseRows.last().firstOrNull { it.action == KeyAction.ZWNJ }
        assertTrue("Dedicated 1-tap ZWNJ key should exist on Persian bottom row", zwnjKey != null)
        assertEquals(KeyboardLayoutEngine.ZWNJ_CHAR, zwnjKey?.output)
    }

    @Test
    fun englishLayoutRespectsNumberRowAndShiftCase() {
        val compactEn = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(
                language = KeyboardLanguage.EN,
                page = KeyboardPage.ALPHA,
                shiftState = ShiftState.OFF,
                showNumberRow = false
            )
        )
        assertEquals(4, compactEn.size)
        assertEquals("q", compactEn[0][0].label)
        assertEquals("1", compactEn[0][0].hint)

        val shiftedEn = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(
                language = KeyboardLanguage.EN,
                page = KeyboardPage.ALPHA,
                shiftState = ShiftState.ONCE,
                showNumberRow = true
            )
        )
        assertEquals(5, shiftedEn.size)
        assertEquals("1", shiftedEn[0][0].output)
        assertEquals("Q", shiftedEn[1][0].label)
    }

    @Test
    fun symbolsNumericAndPixelPanelsBuildCleanly() {
        val sym1 = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(language = KeyboardLanguage.EN, page = KeyboardPage.SYMBOLS_1)
        )
        val sym2 = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(language = KeyboardLanguage.FA, page = KeyboardPage.SYMBOLS_2)
        )
        val numPad = KeyboardLayoutEngine.buildRows(
            KeyboardRuntimeState(language = KeyboardLanguage.EN, page = KeyboardPage.NUMERIC)
        )
        assertEquals(4, sym1.size)
        assertEquals(4, sym2.size)
        assertEquals(4, numPad.size)

        PixelSymbolCategory.entries.forEach { category ->
            val rows = KeyboardLayoutEngine.buildRows(
                KeyboardRuntimeState(page = KeyboardPage.PIXEL_SYMBOLS, pixelCategory = category)
            )
            assertEquals("Category $category should have 4 rows", 4, rows.size)
        }
    }

    @Test
    fun shiftStateMachineAndTypingHeuristicsWorkAccurately() {
        assertEquals(ShiftState.ONCE, KeyboardTextLogic.nextShiftState(ShiftState.OFF, 0L, 1000L))
        assertEquals(ShiftState.CAPS_LOCK, KeyboardTextLogic.nextShiftState(ShiftState.ONCE, 1000L, 1220L))
        assertEquals(ShiftState.OFF, KeyboardTextLogic.nextShiftState(ShiftState.ONCE, 1000L, 2000L))
        assertEquals(ShiftState.OFF, KeyboardTextLogic.nextShiftState(ShiftState.CAPS_LOCK, 1220L, 1400L))

        assertEquals(ShiftState.OFF, KeyboardTextLogic.shiftAfterCharacterCommitted(ShiftState.ONCE))
        assertEquals(ShiftState.CAPS_LOCK, KeyboardTextLogic.shiftAfterCharacterCommitted(ShiftState.CAPS_LOCK))

        assertTrue(KeyboardTextLogic.shouldAutoCapitalize("", KeyboardLanguage.EN, true, true))
        assertTrue(KeyboardTextLogic.shouldAutoCapitalize("Hello. ", KeyboardLanguage.EN, true, true))
        assertFalse(KeyboardTextLogic.shouldAutoCapitalize("Hello ", KeyboardLanguage.EN, true, true))
        assertFalse(KeyboardTextLogic.shouldAutoCapitalize("", KeyboardLanguage.FA, true, true))
        assertFalse(KeyboardTextLogic.shouldAutoCapitalize("", KeyboardLanguage.EN, true, false))

        assertTrue(
            KeyboardTextLogic.shouldConvertDoubleSpaceToPeriod("hello ", KeyboardLanguage.EN, 1000L, 1200L)
        )
        assertTrue(
            KeyboardTextLogic.shouldConvertDoubleSpaceToPeriod("سلام ", KeyboardLanguage.FA, 1000L, 1200L)
        )
        assertFalse(
            KeyboardTextLogic.shouldConvertDoubleSpaceToPeriod("hello. ", KeyboardLanguage.EN, 1000L, 1200L)
        )
        assertFalse(
            KeyboardTextLogic.shouldConvertDoubleSpaceToPeriod("hello ", KeyboardLanguage.EN, 1000L, 1800L)
        )
    }

    @Test
    fun wordDeleteHandlesEnglishAndPersianZwnjWords() {
        assertEquals(5, KeyboardTextLogic.computeWordDeleteLength("hello world"))
        assertEquals(7, KeyboardTextLogic.computeWordDeleteLength("hello world  "))
        val persianWord = "می${KeyboardLayoutEngine.ZWNJ_CHAR}خواهم"
        assertEquals(persianWord.length, KeyboardTextLogic.computeWordDeleteLength("سلام $persianWord"))
        assertEquals(0, KeyboardTextLogic.computeWordDeleteLength(""))
    }

    @Test
    fun enterActionLabelsAndTabletWidthAreErgonomic() {
        assertEquals("SEND", KeyboardTextLogic.formatEnterLabel(KeyboardTextLogic.ACTION_SEND, KeyboardLanguage.EN))
        assertEquals("ارسال", KeyboardTextLogic.formatEnterLabel(KeyboardTextLogic.ACTION_SEND, KeyboardLanguage.FA))
        assertEquals("جستجو", KeyboardTextLogic.formatEnterLabel(KeyboardTextLogic.ACTION_SEARCH, KeyboardLanguage.FA))

        assertEquals(390f, KeyboardTextLogic.computeKeyboardContentWidthDp(390f), 0.01f)
        assertEquals(740f, KeyboardTextLogic.computeKeyboardContentWidthDp(960f), 0.01f)
    }

    @Test
    fun wallpaperMathAndLiteModeExportDimensionsAreSafe() {
        val seen = mutableSetOf<Float>()
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                val t = WallpaperMath.bayerThreshold(x, y)
                assertTrue(t in 0f..1f)
                seen += t
            }
        }
        assertEquals(16, seen.size)

        val liteDims = WallpaperMath.computeExportDimensions(1600, 2560, liteMode = true)
        assertEquals(1440, maxOf(liteDims.width, liteDims.height))
        assertEquals(900, minOf(liteDims.width, liteDims.height))

        val stdDims = WallpaperMath.computeExportDimensions(800, 1280, liteMode = false)
        assertEquals(800, stdDims.width)
        assertEquals(1280, stdDims.height)

        assertEquals(0L, WallpaperMath.recommendedFrameIntervalMs(WallpaperStyle.DOT_MATRIX, liteMode = true, hasActiveRipples = false))
        assertTrue(WallpaperMath.recommendedFrameIntervalMs(WallpaperStyle.DOT_MATRIX, liteMode = true, hasActiveRipples = true) > 0L)
        assertEquals(1f, WallpaperMath.rippleAlpha(0f), 0.001f)
        assertEquals(0f, WallpaperMath.rippleAlpha(1f), 0.001f)
    }

    @Test
    fun backupCodecRoundTripsWallpaperAndKeyboardSettings() {
        val original = LauncherSettings(
            wallpaperStyle = WallpaperStyle.PIXEL_HORIZON,
            homeBackdropMode = HomeBackdropMode.MOONMARK_WALLPAPER,
            wallpaperShowFrameMarks = false,
            wallpaperInteractiveRipples = false,
            wallpaperAutoSyncStatic = true,
            keyboardDefaultLanguage = KeyboardLanguage.FA,
            keyboardShowNumberRow = false,
            keyboardPersianDigits = false,
            keyboardHeightPreset = KeyboardHeightPreset.TALL,
            keyboardSoundEnabled = false,
            keyboardHapticsEnabled = false,
            keyboardShowDotBackdrop = false,
            keyboardAutoCapitalize = false
        )

        val json = LauncherBackupCodec.exportToJson(original)
        val restored = LauncherBackupCodec.importFromJson(json).getOrThrow()

        assertEquals(original.wallpaperStyle, restored.wallpaperStyle)
        assertEquals(original.homeBackdropMode, restored.homeBackdropMode)
        assertEquals(original.wallpaperShowFrameMarks, restored.wallpaperShowFrameMarks)
        assertEquals(original.wallpaperInteractiveRipples, restored.wallpaperInteractiveRipples)
        assertEquals(original.wallpaperAutoSyncStatic, restored.wallpaperAutoSyncStatic)
        assertEquals(original.keyboardDefaultLanguage, restored.keyboardDefaultLanguage)
        assertEquals(original.keyboardShowNumberRow, restored.keyboardShowNumberRow)
        assertEquals(original.keyboardPersianDigits, restored.keyboardPersianDigits)
        assertEquals(original.keyboardHeightPreset, restored.keyboardHeightPreset)
        assertEquals(original.keyboardSoundEnabled, restored.keyboardSoundEnabled)
        assertEquals(original.keyboardHapticsEnabled, restored.keyboardHapticsEnabled)
        assertEquals(original.keyboardShowDotBackdrop, restored.keyboardShowDotBackdrop)
        assertEquals(original.keyboardAutoCapitalize, restored.keyboardAutoCapitalize)
    }
}
