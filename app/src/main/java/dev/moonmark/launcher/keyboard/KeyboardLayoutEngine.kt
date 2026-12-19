package dev.moonmark.launcher.keyboard

import dev.moonmark.launcher.model.KeyboardLanguage

/**
 * Pure-Kotlin layout generator for MOONMARK Bilingual Keyboard (English QWERTY + Iranian Standard Persian,
 * persistent number row, ZWNJ نیم‌فاصله, symbols, hardware numpad, and pixel/emoji drawer).
 * 100% JVM unit-testable with zero Android framework dependencies.
 */
object KeyboardLayoutEngine {

    const val ZWNJ_CHAR = "\u200C"

    private val EN_DIGITS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    private val FA_DIGITS = listOf("۱", "۲", "۳", "۴", "۵", "۶", "۷", "۸", "۹", "۰")

    fun buildRows(
        state: KeyboardRuntimeState,
        glyphSupported: (String) -> Boolean = { true }
    ): List<List<KeySpec>> {
        return when (state.page) {
            KeyboardPage.NUMERIC -> buildNumericRows(state)
            KeyboardPage.SYMBOLS_1 -> buildSymbols1Rows(state)
            KeyboardPage.SYMBOLS_2 -> buildSymbols2Rows(state)
            KeyboardPage.PIXEL_SYMBOLS -> buildPixelSymbolsRows(state, glyphSupported)
            KeyboardPage.CLIPBOARD -> buildClipboardRows(state)
            KeyboardPage.ALPHA -> when (state.language) {
                KeyboardLanguage.EN -> buildEnglishAlphaRows(state)
                KeyboardLanguage.FA -> buildPersianAlphaRows(state)
            }
        }
    }

    private fun buildNumberRow(language: KeyboardLanguage, persianDigits: Boolean): List<KeySpec> {
        val usePersian = language == KeyboardLanguage.FA && persianDigits
        val primary = if (usePersian) FA_DIGITS else EN_DIGITS
        val alt = if (usePersian) EN_DIGITS else FA_DIGITS
        return primary.mapIndexed { idx, digit ->
            KeySpec(
                label = digit,
                output = digit,
                hint = if (language == KeyboardLanguage.FA) alt[idx] else "",
                alternates = listOf(alt[idx]),
                isPersianScript = usePersian
            )
        }
    }

    private fun buildEnglishAlphaRows(state: KeyboardRuntimeState): List<List<KeySpec>> {
        val upper = state.shiftState != ShiftState.OFF
        fun ch(lower: String, hint: String = "", alts: List<String> = emptyList()): KeySpec {
            val shown = if (upper) lower.uppercase() else lower
            val mappedAlts = if (upper) alts.map { it.uppercase() } else alts
            return KeySpec(
                label = shown,
                output = shown,
                hint = if (!state.showNumberRow) hint else "",
                alternates = if (!state.showNumberRow && hint.isNotEmpty()) listOf(hint) + mappedAlts else mappedAlts
            )
        }

        val rows = mutableListOf<List<KeySpec>>()
        if (state.showNumberRow) {
            rows += buildNumberRow(KeyboardLanguage.EN, persianDigits = false)
        }

        rows += listOf(
            ch("q", "1"),
            ch("w", "2"),
            ch("e", "3", listOf("é", "è", "ê", "ë")),
            ch("r", "4"),
            ch("t", "5"),
            ch("y", "6"),
            ch("u", "7", listOf("ú", "ù", "û", "ü")),
            ch("i", "8", listOf("í", "ì", "î", "ï")),
            ch("o", "9", listOf("ó", "ò", "ô", "ö", "ø")),
            ch("p", "0")
        )

        rows += listOf(
            ch("a", "", listOf("á", "à", "â", "ä", "æ", "@")),
            ch("s", "", listOf("ß", "$")),
            ch("d"),
            ch("f"),
            ch("g"),
            ch("h"),
            ch("j"),
            ch("k"),
            ch("l")
        )

        val shiftLabel = when (state.shiftState) {
            ShiftState.OFF -> "⇧"
            ShiftState.ONCE -> "⬆"
            ShiftState.CAPS_LOCK -> "⇪"
        }
        rows += listOf(
            KeySpec(
                label = shiftLabel,
                output = "",
                action = KeyAction.SHIFT,
                weight = 1.45f,
                isModifier = true,
                isActive = state.shiftState != ShiftState.OFF
            ),
            ch("z"),
            ch("x"),
            ch("c", "", listOf("ç")),
            ch("v"),
            ch("b"),
            ch("n", "", listOf("ñ")),
            ch("m"),
            KeySpec(
                label = "⌫",
                output = "",
                action = KeyAction.BACKSPACE,
                weight = 1.45f,
                isModifier = true
            )
        )

        rows += listOf(
            KeySpec(
                label = "?123",
                output = "",
                action = KeyAction.SWITCH_PAGE_SYMBOLS_1,
                weight = 1.4f,
                isModifier = true
            ),
            KeySpec(
                label = "فا",
                output = "",
                action = KeyAction.SWITCH_LANGUAGE,
                weight = 1.15f,
                isModifier = true,
                isPersianScript = true
            ),
            KeySpec(
                label = ",",
                output = ",",
                weight = 0.95f,
                hint = ";",
                alternates = listOf(";", ":", "-", "_", "/")
            ),
            KeySpec(
                label = "MOONMARK // EN",
                output = " ",
                action = KeyAction.SPACE,
                weight = 3.7f
            ),
            KeySpec(
                label = ".",
                output = ".",
                weight = 0.95f,
                hint = "?",
                alternates = listOf("?", "!", ",", ":", ";", "/", "@", ".com")
            ),
            KeySpec(
                label = state.enterLabel,
                output = "\n",
                action = KeyAction.ENTER,
                weight = 1.6f,
                isAccent = true
            )
        )

        return rows
    }

    private fun buildPersianAlphaRows(state: KeyboardRuntimeState): List<List<KeySpec>> {
        val shifted = state.shiftState != ShiftState.OFF
        fun fa(
            glyph: String,
            hint: String = "",
            alts: List<String> = emptyList()
        ): KeySpec = KeySpec(
            label = glyph,
            output = glyph,
            hint = hint,
            alternates = alts,
            isPersianScript = true
        )

        val rows = mutableListOf<List<KeySpec>>()
        if (state.showNumberRow) {
            rows += buildNumberRow(KeyboardLanguage.FA, state.persianDigitsEnabled)
        }

        if (!shifted) {
            // Standard 12-key or Compact 11-key Iranian mobile layout (moves چ to long-press ج for wider keys)
            val topRow = mutableListOf(
                fa("ض", alts = listOf("ً")),
                fa("ص", alts = listOf("ٌ")),
                fa("ث", alts = listOf("ٍ")),
                fa("ق"),
                fa("ف"),
                fa("غ"),
                fa("ع"),
                fa("ه", hint = "ۀ", alts = listOf("ۀ", "ة", "هٔ")),
                fa("خ"),
                fa("ح")
            )
            if (state.compactPersianRow) {
                topRow += fa("ج", hint = "چ", alts = listOf("چ"))
            } else {
                topRow += fa("ج", alts = listOf("چ"))
                topRow += fa("چ")
            }
            rows += topRow

            rows += listOf(
                fa("ش"),
                fa("س"),
                fa("ی", hint = "ئ", alts = listOf("ئ", "ي", "ى")),
                fa("ب"),
                fa("ل", alts = listOf("لا")),
                fa("ا", hint = "آ", alts = listOf("آ", "أ", "إ", "ء")),
                fa("ت", alts = listOf("ة")),
                fa("ن"),
                fa("م"),
                fa("ک", alts = listOf("ك", "«", "»")),
                fa("گ")
            )

            rows += listOf(
                KeySpec(
                    label = "⇧",
                    output = "",
                    action = KeyAction.SHIFT,
                    weight = 1.35f,
                    isModifier = true,
                    isActive = false
                ),
                fa("ظ"),
                fa("ط"),
                fa("ز", hint = "ژ", alts = listOf("ژ")),
                fa("ر"),
                fa("ذ"),
                fa("د"),
                fa("پ"),
                fa("و", hint = "ؤ", alts = listOf("ؤ")),
                KeySpec(
                    label = "⌫",
                    output = "",
                    action = KeyAction.BACKSPACE,
                    weight = 1.35f,
                    isModifier = true
                )
            )
        } else {
            // Persian shifted layer: ژ, آ, hamza forms, harakat (اعراب) with dotted-circle carrier label, guillemets
            fun harakat(mark: String): KeySpec = KeySpec(
                label = "\u25CC$mark",
                output = mark,
                isPersianScript = true
            )
            rows += listOf(
                harakat("ً"),
                harakat("ٌ"),
                harakat("ٍ"),
                harakat("َ"),
                harakat("ُ"),
                harakat("ِ"),
                harakat("ّ"),
                fa("ۀ"),
                fa("ة"),
                fa("ء"),
                KeySpec(label = "«", output = "«"),
                KeySpec(label = "»", output = "»")
            )

            rows += listOf(
                harakat("ْ"),
                fa("ـ"),
                fa("ئ"),
                fa("أ"),
                fa("إ"),
                fa("آ"),
                fa("؛"),
                fa("،"),
                fa("؟"),
                fa("ك"),
                fa("ي")
            )

            rows += listOf(
                KeySpec(
                    label = if (state.shiftState == ShiftState.CAPS_LOCK) "⇪" else "⬆",
                    output = "",
                    action = KeyAction.SHIFT,
                    weight = 1.35f,
                    isModifier = true,
                    isActive = true
                ),
                fa("٬"),
                fa("٫"),
                fa("ژ"),
                fa("﷼"),
                fa("٪"),
                KeySpec(label = "×", output = "×"),
                KeySpec(label = "÷", output = "÷"),
                fa("ؤ"),
                KeySpec(
                    label = "⌫",
                    output = "",
                    action = KeyAction.BACKSPACE,
                    weight = 1.35f,
                    isModifier = true
                )
            )
        }

        // Row 4 with dedicated 1-tap ZWNJ (نیم‌فاصله) right beside Spacebar
        rows += listOf(
            KeySpec(
                label = if (state.persianDigitsEnabled) "۱۲۳" else "123",
                output = "",
                action = KeyAction.SWITCH_PAGE_SYMBOLS_1,
                weight = 1.4f,
                isModifier = true,
                isPersianScript = state.persianDigitsEnabled
            ),
            KeySpec(
                label = "EN",
                output = "",
                action = KeyAction.SWITCH_LANGUAGE,
                weight = 1.15f,
                isModifier = true
            ),
            KeySpec(
                label = "نیم",
                output = ZWNJ_CHAR,
                action = KeyAction.ZWNJ,
                weight = 1.15f,
                hint = "،",
                alternates = listOf("،", "؛", "ـ"),
                isModifier = true,
                isPersianScript = true
            ),
            KeySpec(
                label = "MOONMARK // FA",
                output = " ",
                action = KeyAction.SPACE,
                weight = 3.55f
            ),
            KeySpec(
                label = ".",
                output = ".",
                weight = 1.0f,
                hint = "؟",
                alternates = listOf("؟", "،", "!", "؛", ":", "/", "«", "»")
            ),
            KeySpec(
                label = state.enterLabel,
                output = "\n",
                action = KeyAction.ENTER,
                weight = 1.55f,
                isAccent = true,
                isPersianScript = KeyboardTextLogic.isPersianOrArabic(state.enterLabel)
            )
        )

        return rows
    }

    private fun buildSymbols1Rows(state: KeyboardRuntimeState): List<List<KeySpec>> {
        val isFa = state.language == KeyboardLanguage.FA
        val digitRow = buildNumberRow(state.language, state.persianDigitsEnabled)
        val row2 = if (isFa) {
            listOf("@", "#", "﷼", "_", "&", "-", "+", "(", ")", "/").map {
                KeySpec(label = it, output = it, isPersianScript = it == "﷼")
            }
        } else {
            listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").map {
                KeySpec(label = it, output = it)
            }
        }
        val row3 = mutableListOf<KeySpec>(
            KeySpec(
                label = "=\\<",
                output = "",
                action = KeyAction.SWITCH_PAGE_SYMBOLS_2,
                weight = 1.45f,
                isModifier = true
            )
        )
        val midPunct = if (isFa) listOf("*", "\"", "'", ":", "؛", "!", "؟") else listOf("*", "\"", "'", ":", ";", "!", "?")
        midPunct.forEach { sym ->
            row3 += KeySpec(
                label = sym,
                output = sym,
                isPersianScript = KeyboardTextLogic.isPersianOrArabic(sym)
            )
        }
        row3 += KeySpec(
            label = "⌫",
            output = "",
            action = KeyAction.BACKSPACE,
            weight = 1.45f,
            isModifier = true
        )

        val row4 = listOf(
            KeySpec(
                label = if (isFa) "ابپ" else "ABC",
                output = "",
                action = KeyAction.SWITCH_PAGE_ALPHA,
                weight = 1.45f,
                isModifier = true,
                isPersianScript = isFa
            ),
            KeySpec(
                label = if (isFa && state.persianDigitsEnabled) "123" else if (isFa) "۱۲۳" else "فا",
                output = "",
                action = if (isFa) KeyAction.TOGGLE_PERSIAN_DIGITS else KeyAction.SWITCH_LANGUAGE,
                weight = 1.2f,
                isModifier = true,
                isPersianScript = (!isFa || !state.persianDigitsEnabled)
            ),
            KeySpec(
                label = if (isFa) "،" else ",",
                output = if (isFa) "،" else ",",
                weight = 0.95f,
                isPersianScript = isFa
            ),
            KeySpec(
                label = "SPACE",
                output = " ",
                action = KeyAction.SPACE,
                weight = 3.55f
            ),
            KeySpec(
                label = ".",
                output = ".",
                weight = 0.95f
            ),
            KeySpec(
                label = state.enterLabel,
                output = "\n",
                action = KeyAction.ENTER,
                weight = 1.6f,
                isAccent = true,
                isPersianScript = KeyboardTextLogic.isPersianOrArabic(state.enterLabel)
            )
        )

        return listOf(digitRow, row2, row3, row4)
    }

    private fun buildSymbols2Rows(state: KeyboardRuntimeState): List<List<KeySpec>> {
        val isFa = state.language == KeyboardLanguage.FA
        val row1 = listOf("~", "`", "|", "•", "√", "π", "÷", "×", "§", "Δ").map { KeySpec(it) }
        val row2 = listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\").map { KeySpec(it) }
        val row3 = mutableListOf(
            KeySpec(
                label = if (isFa) "۱۲۳" else "?123",
                output = "",
                action = KeyAction.SWITCH_PAGE_SYMBOLS_1,
                weight = 1.45f,
                isModifier = true,
                isPersianScript = isFa
            )
        )
        listOf("%", "©", "®", "™", "✓", "[", "]").forEach { row3 += KeySpec(it) }
        row3 += KeySpec(
            label = "⌫",
            output = "",
            action = KeyAction.BACKSPACE,
            weight = 1.45f,
            isModifier = true
        )
        val row4 = listOf(
            KeySpec(
                label = if (isFa) "ابپ" else "ABC",
                output = "",
                action = KeyAction.SWITCH_PAGE_ALPHA,
                weight = 1.45f,
                isModifier = true,
                isPersianScript = isFa
            ),
            KeySpec(label = "«", output = "«", weight = 1.0f),
            KeySpec(label = "<", output = "<", weight = 0.95f),
            KeySpec(label = "SPACE", output = " ", action = KeyAction.SPACE, weight = 3.55f),
            KeySpec(label = ">", output = ">", weight = 0.95f),
            KeySpec(label = "»", output = "»", weight = 1.0f),
            KeySpec(
                label = state.enterLabel,
                output = "\n",
                action = KeyAction.ENTER,
                weight = 1.4f,
                isAccent = true,
                isPersianScript = KeyboardTextLogic.isPersianOrArabic(state.enterLabel)
            )
        )
        return listOf(row1, row2, row3, row4)
    }

    private fun buildNumericRows(state: KeyboardRuntimeState): List<List<KeySpec>> {
        val useFa = state.language == KeyboardLanguage.FA && state.persianDigitsEnabled && !state.forceAsciiNumeric
        fun d(en: String, fa: String): KeySpec = KeySpec(
            label = if (useFa) fa else en,
            output = if (useFa) fa else en,
            weight = 1.2f,
            isPersianScript = useFa
        )
        return listOf(
            listOf(d("1", "۱"), d("2", "۲"), d("3", "۳"), KeySpec("-", "-", weight = 1f, isModifier = true)),
            listOf(d("4", "۴"), d("5", "۵"), d("6", "۶"), KeySpec("␣", " ", action = KeyAction.SPACE, weight = 1f, isModifier = true)),
            listOf(d("7", "۷"), d("8", "۸"), d("9", "۹"), KeySpec("⌫", "", action = KeyAction.BACKSPACE, weight = 1f, isModifier = true)),
            listOf(
                KeySpec("*", "*", weight = 1.2f, alternates = listOf("+", "#")),
                d("0", "۰").copy(hint = "+", alternates = listOf("+")),
                KeySpec(".", ".", weight = 1.2f, alternates = listOf(",", "#")),
                KeySpec(
                    label = state.enterLabel,
                    output = "\n",
                    action = KeyAction.ENTER,
                    weight = 1f,
                    isAccent = true,
                    isPersianScript = KeyboardTextLogic.isPersianOrArabic(state.enterLabel)
                )
            )
        )
    }

    fun pixelPageCount(
        category: PixelSymbolCategory,
        recentEmojis: List<String> = emptyList(),
        glyphSupported: (String) -> Boolean = { true }
    ): Int {
        val items = filteredPixelItemsFor(category, recentEmojis, glyphSupported)
        val pageSize = if (category == PixelSymbolCategory.KAOMOJI) 12 else 24
        return ((items.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    }

    private fun filteredPixelItemsFor(
        category: PixelSymbolCategory,
        recentEmojis: List<String>,
        glyphSupported: (String) -> Boolean
    ): List<String> {
        val raw = if (category == PixelSymbolCategory.RECENTS) {
            (recentEmojis + DEFAULT_RECENTS).distinct().take(24)
        } else {
            pixelItemsFor(category)
        }
        val filtered = raw.filter { token ->
            if (category == PixelSymbolCategory.KAOMOJI || token.all { it.code < 128 }) true
            else glyphSupported(token)
        }
        return filtered.ifEmpty { raw.take(12) }
    }

    private fun buildPixelSymbolsRows(
        state: KeyboardRuntimeState,
        glyphSupported: (String) -> Boolean = { true }
    ): List<List<KeySpec>> {
        val isFa = state.language == KeyboardLanguage.FA
        val allItems = filteredPixelItemsFor(state.pixelCategory, state.recentEmojis, glyphSupported)
        val perRow = when (state.pixelCategory) {
            PixelSymbolCategory.KAOMOJI -> 4
            else -> 8
        }
        val pageSize = perRow * 3
        val totalPages = ((allItems.size + pageSize - 1) / pageSize).coerceAtLeast(1)
        val clampedPage = state.pixelPageIndex.coerceIn(0, totalPages - 1)
        val pageSlice = allItems.drop(clampedPage * pageSize).take(pageSize)
        val isEmojiCategory = state.pixelCategory.isEmojiTab || state.pixelCategory == PixelSymbolCategory.RECENTS

        val rows = mutableListOf<List<KeySpec>>()
        for (rowIdx in 0 until 3) {
            val rowItems = pageSlice.drop(rowIdx * perRow).take(perRow)
            if (rowItems.isNotEmpty()) {
                val keys = rowItems.map { token ->
                    KeySpec(
                        label = token,
                        output = token,
                        isEmoji = isEmojiCategory && token.any { it.code > 0x2000 }
                    )
                }.toMutableList()
                while (keys.size < perRow) {
                    keys += KeySpec(label = "", output = "", action = KeyAction.CHAR, isModifier = true)
                }
                rows += keys
            } else {
                rows += List(perRow) {
                    KeySpec(label = "", output = "", action = KeyAction.CHAR, isModifier = true)
                }
            }
        }

        // Bottom control row with paging controls when multiple pages exist
        val bottomRow = mutableListOf(
            KeySpec(
                label = if (isFa) "ابپ" else "ABC",
                output = "",
                action = KeyAction.SWITCH_PAGE_ALPHA,
                weight = 1.45f,
                isModifier = true,
                isPersianScript = isFa
            )
        )
        if (totalPages > 1) {
            bottomRow += KeySpec(
                label = "◄",
                output = "",
                action = KeyAction.PIXEL_PAGE_PREV,
                weight = 0.9f,
                isModifier = true
            )
            bottomRow += KeySpec(
                label = "${clampedPage + 1}/$totalPages",
                output = " ",
                action = KeyAction.SPACE,
                weight = 2.1f
            )
            bottomRow += KeySpec(
                label = "►",
                output = "",
                action = KeyAction.PIXEL_PAGE_NEXT,
                weight = 0.9f,
                isModifier = true
            )
        } else {
            bottomRow += KeySpec(
                label = if (isFa) "فاصله" else "SPACE",
                output = " ",
                action = KeyAction.SPACE,
                weight = 3.9f,
                isPersianScript = isFa
            )
        }
        bottomRow += KeySpec(
            label = "⌫",
            output = "",
            action = KeyAction.BACKSPACE,
            weight = 1.35f,
            isModifier = true
        )
        bottomRow += KeySpec(
            label = state.enterLabel,
            output = "\n",
            action = KeyAction.ENTER,
            weight = 1.45f,
            isAccent = true,
            isPersianScript = KeyboardTextLogic.isPersianOrArabic(state.enterLabel)
        )
        rows += bottomRow
        return rows
    }

    private fun buildClipboardRows(state: KeyboardRuntimeState): List<List<KeySpec>> {
        val isFa = state.language == KeyboardLanguage.FA
        val items = state.clipboardHistory.take(ClipboardHistoryLogic.MAX_ITEMS)
        val rows = mutableListOf<List<KeySpec>>()
        if (items.isEmpty()) {
            rows += listOf(
                KeySpec(
                    label = if (isFa) "حافظه کلیپ‌بورد خالی است" else "CLIPBOARD EMPTY // COPY ANY TEXT",
                    output = "",
                    action = KeyAction.CHAR,
                    isModifier = true,
                    isPersianScript = isFa
                )
            )
            rows += listOf(
                KeySpec(
                    label = if (isFa) "کلیپ‌های محرمانه ذخیره نمی‌شوند" else "SENSITIVE & PASSWORD CLIPS ARE NEVER SAVED",
                    output = "",
                    action = KeyAction.CHAR,
                    isModifier = true,
                    isPersianScript = isFa
                )
            )
            rows += listOf(KeySpec(label = "", output = "", action = KeyAction.CHAR, isModifier = true))
        } else {
            val padded = items.take(3)
            for (i in 0 until 3) {
                val clip = padded.getOrNull(i)
                val second = items.getOrNull(i + 3)
                val rowKeys = mutableListOf<KeySpec>()
                if (clip != null) {
                    val preview = ClipboardHistoryLogic.formatPreview(clip, maxChars = if (second != null) 20 else 36)
                    rowKeys += KeySpec(
                        label = "${i + 1}. $preview",
                        output = clip,
                        action = KeyAction.CHAR,
                        weight = 1f,
                        isPersianScript = KeyboardTextLogic.isPersianOrArabic(preview)
                    )
                }
                if (second != null) {
                    val preview2 = ClipboardHistoryLogic.formatPreview(second, maxChars = 20)
                    rowKeys += KeySpec(
                        label = "${i + 4}. $preview2",
                        output = second,
                        action = KeyAction.CHAR,
                        weight = 1f,
                        isPersianScript = KeyboardTextLogic.isPersianOrArabic(preview2)
                    )
                }
                if (rowKeys.isEmpty()) {
                    rowKeys += KeySpec(label = "", output = "", action = KeyAction.CHAR, isModifier = true)
                }
                rows += rowKeys
            }
        }
        rows += listOf(
            KeySpec(
                label = if (isFa) "ابپ" else "ABC",
                output = "",
                action = KeyAction.SWITCH_PAGE_ALPHA,
                weight = 1.55f,
                isModifier = true,
                isPersianScript = isFa
            ),
            KeySpec(
                label = if (isFa) "پاک کردن" else "CLEAR ALL",
                output = "",
                action = KeyAction.CLEAR_CLIPBOARD_HISTORY,
                weight = 2.6f,
                isModifier = true,
                isPersianScript = isFa
            ),
            KeySpec(
                label = "⌫",
                output = "",
                action = KeyAction.BACKSPACE,
                weight = 1.4f,
                isModifier = true
            ),
            KeySpec(
                label = state.enterLabel,
                output = "\n",
                action = KeyAction.ENTER,
                weight = 1.55f,
                isAccent = true,
                isPersianScript = KeyboardTextLogic.isPersianOrArabic(state.enterLabel)
            )
        )
        return rows
    }

    private val DEFAULT_RECENTS = listOf(
        "😀", "😂", "❤️", "👍", "🙏", "🔥", "✨", "🌙",
        "🎉", "💯", "🚀", "⚡", "☕", "💻", "✅", "🇮🇷",
        "■", "●", "◆", "★", "→", "←", "✓", "//"
    )

    fun pixelItemsFor(category: PixelSymbolCategory): List<String> = when (category) {
        PixelSymbolCategory.RECENTS -> DEFAULT_RECENTS
        PixelSymbolCategory.GLYPH -> listOf(
            "■", "□", "▪", "▫", "●", "○", "◆", "◇",
            "▲", "▼", "◀", "▶", "★", "☆", "✓", "✕",
            "░", "▒", "▓", "━", "┃", "⌘", "✦", "//",
            "┌", "┐", "└", "┘", "├", "┤", "┬", "┴",
            "┼", "═", "║", "╔", "╗", "╚", "╝", "╬",
            "◉", "◎", "◈", "◊", "△", "▽", "⊕", "⊗"
        )
        PixelSymbolCategory.ARROW -> listOf(
            "←", "→", "↑", "↓", "↔", "↕", "↖", "↗",
            "↘", "↙", "⇐", "⇒", "⇔", "↵", "↩", "↪",
            "➔", "➤", "▸", "▹", "↺", "↻", "⇄", "⇅"
        )
        PixelSymbolCategory.KAOMOJI -> listOf(
            "(•_•)", "(⌐■_■)", "¯\\_(ツ)_/¯", "^_^",
            ">_<", "o_O", "(╯°□°)╯", "[OK]",
            "ʕ•ᴥ•ʔ", "<3", "[//]", "(づ｡◕‿◕｡)づ",
            "(¬_¬)", "(T_T)", "(^o^)", "(•̀ᴗ•́)و",
            "(*_*)", "(>_>)", "(=^･ω･^=)", "＼(^o^)／",
            "(☞ﾟヮﾟ)☞", "(｡•̀ᴗ-)✧", "(ノಠ益ಠ)ノ", "[MOON]"
        )
        PixelSymbolCategory.SMILEYS -> listOf(
            "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣",
            "😊", "😇", "🙂", "😉", "😌", "😍", "🥰", "😘",
            "😋", "😛", "😜", "🤪", "😎", "🤓", "🧐", "🥳",
            "😏", "😒", "😞", "😔", "😟", "😕", "🙁", "😣",
            "😢", "😭", "😤", "😠", "😡", "🤯", "😳", "🥵",
            "🥶", "😱", "😨", "🤔", "🤫", "🤭", "😴", "🤮"
        )
        PixelSymbolCategory.HANDS -> listOf(
            "👋", "🤚", "✋", "🖖", "👌", "🤌", "🤏", "✌️",
            "🤞", "🤟", "🤘", "🤙", "👈", "👉", "👆", "👇",
            "👍", "👎", "✊", "👊", "👏", "🙌", "🤝", "🙏"
        )
        PixelSymbolCategory.HEARTS -> listOf(
            "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍",
            "💔", "❣️", "💕", "💞", "💓", "💗", "💖", "💘",
            "✨", "🌟", "⭐", "💫", "🔥", "💥", "💯", "🎉"
        )
        PixelSymbolCategory.OBJECTS -> listOf(
            "🌙", "🌑", "🌒", "🌓", "🌔", "🌕", "🌖", "🌗",
            "🚀", "🛸", "🛰️", "🪐", "🌍", "🌌", "☄️", "⚡",
            "☕", "🍵", "🍕", "🍔", "🎧", "🎮", "📷", "🎬",
            "💻", "📱", "⌨️", "🖥️", "🔋", "💡", "🔧", "⚙️",
            "🔒", "🔑", "📌", "📎", "📝", "📅", "⏰", "🧭",
            "🏆", "🎯", "🎵", "📚", "💰", "✈️", "✅", "❌"
        )
        PixelSymbolCategory.FLAGS -> listOf(
            "🇮🇷", "🇺🇸", "🇬🇧", "🇨🇦", "🇩🇪", "🇫🇷", "🇮🇹", "🇪🇸",
            "🇳🇱", "🇸🇪", "🇨🇭", "🇹🇷", "🇦🇪", "🇯🇵", "🇰🇷", "🇨🇳",
            "🇮🇳", "🇦🇺", "🇧🇷", "🇲🇽", "🇺🇦", "🇵🇱", "🏁", "🏳️"
        )
    }
}
