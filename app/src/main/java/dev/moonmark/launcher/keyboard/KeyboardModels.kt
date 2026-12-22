package dev.moonmark.launcher.keyboard

import dev.moonmark.launcher.model.KeyboardLanguage

enum class KeyboardPage {
    ALPHA,
    SYMBOLS_1,
    SYMBOLS_2,
    NUMERIC,
    PIXEL_SYMBOLS,
    CLIPBOARD
}

enum class ShiftState {
    OFF,
    ONCE,
    CAPS_LOCK
}

enum class PixelSymbolCategory(
    val label: String,
    val labelFa: String,
    val spokenName: String,
    val isEmojiTab: Boolean = false
) {
    RECENTS("★", "★", "Recent symbols and emojis", isEmojiTab = false),
    GLYPH("■", "■", "Pixel glyphs", isEmojiTab = false),
    ARROW("→", "→", "Arrows", isEmojiTab = false),
    KAOMOJI("^_^", "^_^", "Kaomoji", isEmojiTab = false),
    SMILEYS("😀", "😀", "Smileys", isEmojiTab = true),
    HANDS("👍", "👍", "Hands and gestures", isEmojiTab = true),
    HEARTS("❤", "❤", "Hearts and symbols", isEmojiTab = true),
    OBJECTS("🌙", "🌙", "Objects and space", isEmojiTab = true),
    FLAGS("🏁", "🏁", "Flags", isEmojiTab = true)
}

enum class KeyAction {
    CHAR,
    SHIFT,
    BACKSPACE,
    ENTER,
    SPACE,
    SWITCH_LANGUAGE,
    SWITCH_PAGE_ALPHA,
    SWITCH_PAGE_SYMBOLS_1,
    SWITCH_PAGE_SYMBOLS_2,
    TOGGLE_PIXEL_PANEL,
    PIXEL_PAGE_PREV,
    PIXEL_PAGE_NEXT,
    TOGGLE_CLIPBOARD_PANEL,
    CLEAR_CLIPBOARD_HISTORY,
    TOGGLE_PERSIAN_DIGITS,
    ZWNJ,
    CURSOR_LEFT,
    CURSOR_RIGHT,
    PASTE_CLIPBOARD,
    OPEN_SETTINGS
}

data class KeySpec(
    val label: String,
    val output: String = label,
    val action: KeyAction = KeyAction.CHAR,
    val weight: Float = 1f,
    val hint: String = "",
    val alternates: List<String> = emptyList(),
    val isModifier: Boolean = false,
    val isAccent: Boolean = false,
    val isPersianScript: Boolean = false,
    val isEmoji: Boolean = false,
    val isActive: Boolean = false
)

data class KeyboardRuntimeState(
    val language: KeyboardLanguage = KeyboardLanguage.EN,
    val page: KeyboardPage = KeyboardPage.ALPHA,
    val shiftState: ShiftState = ShiftState.OFF,
    val pixelCategory: PixelSymbolCategory = PixelSymbolCategory.GLYPH,
    val pixelPageIndex: Int = 0,
    val recentEmojis: List<String> = emptyList(),
    val clipboardHistory: List<String> = emptyList(),
    val persianDigitsEnabled: Boolean = true,
    val showNumberRow: Boolean = true,
    val compactPersianRow: Boolean = false,
    val enterLabel: String = "RET",
    val fieldSupportsAutoCap: Boolean = true,
    val forceAsciiNumeric: Boolean = false,
    val suggestions: List<String> = emptyList(),
    val lastShiftTapMs: Long = 0L,
    val lastSpaceTapMs: Long = 0L
)
