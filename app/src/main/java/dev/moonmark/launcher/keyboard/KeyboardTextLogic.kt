package dev.moonmark.launcher.keyboard

import dev.moonmark.launcher.model.KeyboardLanguage

/**
 * Pure-Kotlin typing heuristics, shift state machine, word-boundary deletion,
 * Persian script detection, and IME action label formatting (100% JVM unit-testable).
 */
object KeyboardTextLogic {

    private const val DOUBLE_TAP_SHIFT_WINDOW_MS = 380L
    private const val DOUBLE_SPACE_PERIOD_WINDOW_MS = 380L

    fun isPersianOrArabic(text: String): Boolean {
        for (ch in text) {
            val code = ch.code
            if (code in 0x0600..0x06FF || code in 0x0750..0x077F || code in 0xFB50..0xFDFF || code in 0xFE70..0xFEFF) {
                return true
            }
        }
        return false
    }

    fun nextShiftState(current: ShiftState, lastTapMs: Long, nowMs: Long): ShiftState {
        return when (current) {
            ShiftState.OFF -> ShiftState.ONCE
            ShiftState.ONCE -> {
                if (lastTapMs > 0L && (nowMs - lastTapMs) in 0L..DOUBLE_TAP_SHIFT_WINDOW_MS) {
                    ShiftState.CAPS_LOCK
                } else {
                    ShiftState.OFF
                }
            }
            ShiftState.CAPS_LOCK -> ShiftState.OFF
        }
    }

    fun shiftAfterCharacterCommitted(current: ShiftState): ShiftState {
        return if (current == ShiftState.ONCE) ShiftState.OFF else current
    }

    fun shouldAutoCapitalize(
        textBeforeCursor: String,
        language: KeyboardLanguage,
        autoCapEnabled: Boolean,
        fieldSupportsCap: Boolean
    ): Boolean {
        if (!autoCapEnabled || !fieldSupportsCap || language != KeyboardLanguage.EN) return false
        if (textBeforeCursor.isEmpty()) return true
        val trimmedEnd = textBeforeCursor.trimEnd { it == ' ' || it == '\t' }
        if (trimmedEnd.isEmpty()) return true
        if (textBeforeCursor.endsWith("\n")) return true
        val lastNonSpace = trimmedEnd.last()
        val hasTrailingSpace = textBeforeCursor.length > trimmedEnd.length
        return hasTrailingSpace && (lastNonSpace == '.' || lastNonSpace == '!' || lastNonSpace == '?')
    }

    fun shouldConvertDoubleSpaceToPeriod(
        textBeforeCursor: String,
        language: KeyboardLanguage,
        lastSpaceTapMs: Long,
        nowMs: Long
    ): Boolean {
        if (nowMs - lastSpaceTapMs !in 1L..DOUBLE_SPACE_PERIOD_WINDOW_MS) return false
        if (textBeforeCursor.length < 2) return false
        if (!textBeforeCursor.endsWith(" ")) return false
        val beforeSpace = textBeforeCursor[textBeforeCursor.length - 2]
        return beforeSpace.isLetterOrDigit()
    }

    /**
     * Computes how many UTF-16 chars to delete when swiping left on Backspace (delete previous word).
     * Handles both English and Persian words including ZWNJ (نیم‌فاصله).
     */
    fun computeWordDeleteLength(textBeforeCursor: String): Int {
        if (textBeforeCursor.isEmpty()) return 0
        var i = textBeforeCursor.length
        // Skip trailing whitespace first
        while (i > 0 && textBeforeCursor[i - 1].isWhitespace()) {
            i--
        }
        if (i == 0) return textBeforeCursor.length
        // Delete word characters (letters, digits, Persian marks, ZWNJ) or single punctuation block
        val isWordChar: (Char) -> Boolean = { c ->
            c.isLetterOrDigit() || c == '\u200C' || c == '\u200D' || c == '_' || c == '\'' ||
                c == '\u0670' || (c.code in 0x064B..0x065F) // Arabic/Persian harakat & superscript alef
        }
        val targetWord = isWordChar(textBeforeCursor[i - 1])
        while (i > 0 && !textBeforeCursor[i - 1].isWhitespace() && isWordChar(textBeforeCursor[i - 1]) == targetWord) {
            i--
        }
        return (textBeforeCursor.length - i).coerceAtLeast(1)
    }

    // Mirrors EditorInfo.IME_ACTION_* constants cleanly without needing Android runtime
    const val ACTION_GO = 2
    const val ACTION_SEARCH = 3
    const val ACTION_SEND = 4
    const val ACTION_NEXT = 5
    const val ACTION_DONE = 6
    const val ACTION_PREVIOUS = 7

    fun formatEnterLabel(imeAction: Int, language: KeyboardLanguage): String {
        val isFa = language == KeyboardLanguage.FA
        return when (imeAction) {
            ACTION_SEND -> if (isFa) "ارسال" else "SEND"
            ACTION_SEARCH -> if (isFa) "جستجو" else "SRCH"
            ACTION_GO -> if (isFa) "برو" else "GO"
            ACTION_NEXT -> if (isFa) "بعدی" else "NEXT"
            ACTION_DONE -> if (isFa) "تایید" else "DONE"
            ACTION_PREVIOUS -> if (isFa) "قبلی" else "PREV"
            else -> "↵"
        }
    }

    /**
     * Responsive max keyboard container width (in dp) so 8-inch tablets in landscape keep
     * crisp, ergonomic thumb reach instead of stretching keys across 1280px.
     */
    fun computeKeyboardContentWidthDp(screenWidthDp: Float): Float {
        return when {
            screenWidthDp >= 780f -> 740f
            screenWidthDp >= 600f -> screenWidthDp - 32f
            else -> screenWidthDp
        }
    }
}
