package dev.moonmark.launcher.model

import androidx.compose.runtime.Immutable

enum class AppCategory(val displayName: String, val shortCode: String) {
    ALL("ALL APPS", "ALL"),
    RECENT("RECENT", "REC"),
    NEW("NEW", "NEW"),
    WORK("WORK PROFILE", "WRK"),
    SOCIAL("SOCIAL", "SOC"),
    MEDIA("MEDIA", "MED"),
    TOOLS("TOOLS", "TLS"),
    PRODUCTIVITY("WORK & PROD", "PRD"),
    GAMES("GAMES", "GAM"),
    OTHER("OTHER", "OTH")
}

enum class CalendarDisplayMode(val displayName: String, val shortCode: String) {
    GREGORIAN("GREGORIAN", "GREG"),
    SHAMSI("PERSIAN SHAMSI", "SHAMSI"),
    DUAL("DUAL (SHAMSI + GREG)", "DUAL")
}

enum class HomeClockStyle(val displayName: String, val shortCode: String) {
    DIGITAL_MATRIX("DIGITAL MATRIX", "DIG"),
    LUNAR_DIAL("LUNAR DIAL", "DIAL")
}

enum class LunarDialFaceMode(val displayName: String, val shortCode: String) {
    INSTRUMENT("INSTRUMENT DIAL", "DIAL"),
    ORBITAL("ORBITAL SCANNER", "ORB"),
    EMBLEM("MOONMARK EMBLEM", "MRK")
}

enum class LunarDialComplication(val displayName: String, val shortCode: String) {
    WEATHER("WEATHER", "WTH"),
    MOON_PHASE("MOON PHASE", "MOON"),
    STEPS("DAILY STEPS", "STP"),
    AGENDA("NEXT EVENT", "CAL"),
    FOCUS("FOCUS TIMER", "FOC")
}

enum class BottomDockMode(val displayName: String, val subtitle: String) {
    CLASSIC_BAR("HARDWARE BAR", "Minimal ALL APPS + FIND + CFG dock"),
    QUICK_APPS("4-APP QUICK DOCK", "4 pinned quick-launch apps + compact APPS/FIND")
}

enum class WidgetHeightSize(val displayName: String, val shortCode: String, val heightDp: Int) {
    COMPACT("SMALL", "S", 160),
    MEDIUM("MEDIUM", "M", 230),
    TALL("LARGE", "L", 340)
}

@Immutable
data class HostedWidgetSlot(
    val widgetId: Int,
    val label: String,
    val size: WidgetHeightSize = WidgetHeightSize.MEDIUM
)

@Immutable
data class PinnedShortcutEntry(
    val id: String,
    val packageName: String,
    val shortcutId: String,
    val label: String,
    val userSerial: Long = 0L
)

@Immutable
data class AppShortcutItem(
    val id: String,
    val packageName: String,
    val label: String,
    val userSerial: Long = 0L
)

@Immutable
data class ContactSearchMatch(
    val id: String,
    val displayName: String,
    val phoneNumber: String
)

@Immutable
data class InstalledIconPack(
    val packageName: String,
    val label: String
)

object HostedWidgetSlotCodec {
    private const val FIELD_SEP = '\t'
    private const val REC_SEP = '\n'

    fun encode(slots: List<HostedWidgetSlot>): String {
        if (slots.isEmpty()) return ""
        return slots.take(5).joinToString(REC_SEP.toString()) { s ->
            val safeLabel = CodecText.escape(s.label.trim())
            "${s.widgetId}$FIELD_SEP$safeLabel$FIELD_SEP${s.size.name}"
        }
    }

    fun decode(raw: String): List<HostedWidgetSlot> {
        return CodecText.splitLines(raw)
            .mapNotNull { line ->
                val parts = line.split(FIELD_SEP, limit = 3)
                val id = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                if (id < 0) return@mapNotNull null
                val label = CodecText.unescape(parts.getOrNull(1).orEmpty()).ifBlank { "ANDROID WIDGET" }
                val size = runCatching { WidgetHeightSize.valueOf(parts.getOrNull(2).orEmpty()) }
                    .getOrDefault(WidgetHeightSize.MEDIUM)
                HostedWidgetSlot(widgetId = id, label = label, size = size)
            }
            .distinctBy { it.widgetId }
            .take(5)
    }
}

object PinnedShortcutCodec {
    private const val FIELD_SEP = '\t'
    private const val REC_SEP = '\n'

    fun encode(items: List<PinnedShortcutEntry>): String {
        if (items.isEmpty()) return ""
        return items.take(16).joinToString(REC_SEP.toString()) { item ->
            val safeId = CodecText.escape(item.id)
            val safePkg = CodecText.escape(item.packageName)
            val safeShortcutId = CodecText.escape(item.shortcutId)
            val safeLabel = CodecText.escape(item.label.trim())
            "$safeId$FIELD_SEP$safePkg$FIELD_SEP$safeShortcutId$FIELD_SEP$safeLabel$FIELD_SEP${item.userSerial}"
        }
    }

    fun decode(raw: String): List<PinnedShortcutEntry> {
        return CodecText.splitLines(raw)
            .mapNotNull { line ->
                val parts = line.split(FIELD_SEP, limit = 5)
                if (parts.size < 4) return@mapNotNull null
                val id = CodecText.unescape(parts[0])
                val pkg = CodecText.unescape(parts[1])
                val shortcutId = CodecText.unescape(parts[2])
                if (id.isBlank() || pkg.isBlank() || shortcutId.isBlank()) return@mapNotNull null
                PinnedShortcutEntry(
                    id = id,
                    packageName = pkg,
                    shortcutId = shortcutId,
                    label = CodecText.unescape(parts[3]).ifBlank { "SHORTCUT" },
                    userSerial = parts.getOrNull(4)?.toLongOrNull() ?: 0L
                )
            }
            .distinctBy { it.id }
            .take(16)
    }
}
