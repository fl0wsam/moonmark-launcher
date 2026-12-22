package dev.moonmark.launcher.model

import androidx.compose.runtime.Immutable

@Immutable
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val isSystemApp: Boolean = false,
    val userSerial: Long = 0L,
    val isWorkProfile: Boolean = false,
    val category: AppCategory = AppCategory.OTHER,
    val firstInstallTimeMs: Long = 0L
) {
    val componentKey: String
        get() = if (userSerial == 0L) {
            "$packageName/$activityName"
        } else {
            "$packageName/$activityName#u$userSerial"
        }

    fun isRecentlyInstalled(nowMs: Long, windowMs: Long = NEW_APP_WINDOW_MS): Boolean {
        return firstInstallTimeMs > 0L && (nowMs - firstInstallTimeMs) in 0L..windowMs
    }

    companion object {
        const val NEW_APP_WINDOW_MS = 72L * 60L * 60L * 1000L // 72 hours
    }

    val normalizedLabel: String
        get() = label.trim().lowercase()

    val sectionKey: Char
        get() {
            val first = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            return if (first in 'A'..'Z') first else '#'
        }

    val glyphCode: String
        get() {
            val words = label.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return when {
                words.size >= 2 -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
                words.size == 1 -> words[0].take(2).uppercase()
                else -> "??"
            }
        }
}

enum class LauncherIconStyle(val displayName: String, val shortCode: String, val description: String) {
    MONOCHROME(
        displayName = "MONOCHROME",
        shortCode = "MONO",
        description = "High-contrast monochrome tinted glyphs"
    ),
    PIXEL_1BIT(
        displayName = "1-BIT PIXEL",
        shortCode = "1BIT",
        description = "Retro 1-bit Bayer-dithered pixel bitmaps"
    ),
    PIXEL_GLYPH(
        displayName = "16x16 PIXEL PACK",
        shortCode = "PXL",
        description = "Handcrafted 32-icon pixel pack (auto + custom per-app)"
    ),
    GLYPH_BADGE(
        displayName = "GLYPH BADGE",
        shortCode = "TEXT",
        description = "Minimal two-letter pixel monogram tiles"
    ),
    ORIGINAL(
        displayName = "ORIGINAL",
        shortCode = "ORIG",
        description = "Unmodified system app icons"
    )
}

enum class DotGridDensity(val displayName: String, val spacingDp: Float) {
    SPARSE("SPARSE", 22f),
    NORMAL("NORMAL", 15f),
    DENSE("DENSE", 10f)
}

enum class DisplayContrastPreset(val displayName: String, val factor: Float) {
    SOFT("SOFT", 0.85f),
    STANDARD("STD", 1.0f),
    CRISP("CRISP+", 1.25f)
}

enum class HomeLayoutMode(val displayName: String, val shortCode: String) {
    ESSENTIALS_GRID("MODULAR GRID", "GRID"),
    ESSENTIALS_LIST("INDEXED LIST", "LIST")
}

enum class HomeAppsSortMode(
    val displayName: String,
    val shortCode: String,
    val description: String
) {
    RECENT_USAGE(
        displayName = "RECENT USAGE",
        shortCode = "REC",
        description = "Pinned Home apps sorted with most recently used first"
    ),
    FRECENCY(
        displayName = "SMART FRECENCY",
        shortCode = "FRQ",
        description = "Blends launch frequency + recency so daily favorites stay high"
    ),
    ALL_RECENT(
        displayName = "ALL RECENT APPS",
        shortCode = "ALL",
        description = "All recently used apps automatically rise to the top of Home"
    ),
    MANUAL(
        displayName = "MANUAL ORDER",
        shortCode = "PIN",
        description = "Keep custom drag-and-drop Essentials order"
    )
}

enum class AppLanguageMode(
    val displayName: String,
    val shortCode: String
) {
    SYSTEM("AUTO (SYSTEM)", "SYS"),
    ENGLISH("ENGLISH", "EN"),
    PERSIAN("فارسی", "فا")
}

enum class FrictionMode(val displayName: String, val description: String) {
    NON_ESSENTIALS(
        displayName = "NON-ESSENTIALS",
        description = "Intentional mode: all non-pinned apps require keypad code"
    ),
    SELECTED_ONLY(
        displayName = "GUARDED APPS",
        description = "Only apps you mark as Guarded require keypad code"
    ),
    OFF(
        displayName = "OFF",
        description = "All apps launch immediately without friction"
    )
}

enum class GestureAction(val displayName: String) {
    NONE("DISABLED"),
    OPEN_DRAWER("OPEN A-Z DRAWER"),
    OPEN_SEARCH("INSTANT SEARCH"),
    EXPAND_NOTIFICATIONS("NOTIFICATION SHADE"),
    TOGGLE_THEME("CYCLE THEME"),
    OPEN_SETTINGS("LAUNCHER CONFIG"),
    OPEN_CAMERA("LAUNCH CAMERA"),
    OPEN_DIALER("LAUNCH PHONE"),
    LOCK_SCREEN("LOCK SCREEN")
}
