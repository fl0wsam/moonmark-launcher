package dev.moonmark.launcher.domain

import dev.moonmark.launcher.model.ChecklistItem
import dev.moonmark.launcher.model.HabitItem
import dev.moonmark.launcher.model.PinnedShortcutEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

data class MathEvalResult(
    val expression: String,
    val formattedValue: String,
    val numericValue: Double
)

data class UnitConversionResult(
    val inputLabel: String,
    val outputValue: String,
    val outputUnit: String,
    val numericValue: Double
)

data class DateConversionResult(
    val inputLabel: String,
    val primaryOutput: String,
    val secondaryOutput: String
)

enum class SpotlightCommandId(
    val command: String,
    val title: String,
    val description: String
) {
    TORCH("/torch", "TOGGLE TORCH", "Switch camera flashlight ON / OFF"),
    LOCK("/lock", "LOCK SCREEN", "Lock device via Accessibility service"),
    FOCUS("/focus", "START FOCUS", "Start Pomodoro timer (e.g. /focus 25)"),
    THEME("/theme", "SWITCH THEME", "Cycle or pick theme (e.g. /theme lunar)"),
    VAULT("/vault", "PRIVATE VAULT", "Authenticate and open hidden vault"),
    MUTE("/mute", "CYCLE RINGER", "Toggle RING / VIBRATE / SILENT"),
    DIAL("/dial", "TOGGLE LUNAR DIAL", "Switch Lunar Dial <-> Digital Matrix"),
    UPDATE("/update", "CHECK UPDATE", "Check GitHub Releases for latest APK"),
    WIFI("/wifi", "WI-FI PANEL", "Open system network & Wi-Fi panel"),
    BLUETOOTH("/bt", "BLUETOOTH", "Open Bluetooth devices & pairing"),
    TIMER("/timer", "FOCUS TIMER", "Start focus countdown (e.g. /timer 15)"),
    SETTINGS("/settings", "OPEN CONFIG", "Open Moonmark Launcher Settings")
}

data class SpotlightCommandMatch(
    val id: SpotlightCommandId,
    val rawCommand: String,
    val argument: String = ""
)

/**
 * Pure-Kotlin Spotlight search helpers:
 * 1) Safe recursive-descent math calculator (+ - * / % ^ parentheses & Persian digits)
 * 2) Persian -> QWERTY wrong-layout typo rescue (e.g., "لخخلث" -> "google")
 * 3) Fuzzy subsequence + word-initial acronym matching (e.g., "whtsp" -> WhatsApp, "gs" -> Google Settings)
 */
object SpotlightSearchEngine {

    private val PERSIAN_TO_QWERTY = mapOf(
        'ض' to 'q', 'ص' to 'w', 'ث' to 'e', 'ق' to 'r', 'ف' to 't', 'غ' to 'y', 'ع' to 'u',
        'ه' to 'i', 'خ' to 'o', 'ح' to 'p', 'ج' to '[', 'چ' to ']',
        'ش' to 'a', 'س' to 's', 'ی' to 'd', 'ب' to 'f', 'ل' to 'g', 'ا' to 'h', 'آ' to 'h',
        'ت' to 'j', 'ن' to 'k', 'م' to 'l', 'ک' to ';', 'گ' to '\'',
        'ظ' to 'z', 'ط' to 'x', 'ز' to 'c', 'ژ' to 'c', 'ر' to 'v', 'ذ' to 'b',
        'د' to 'n', 'پ' to 'm', 'و' to ','
    )

    fun normalizeDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                '×' -> sb.append('*')
                '÷' -> sb.append('/')
                '−', '–' -> sb.append('-')
                '٫' -> sb.append('.')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Converts accidental Persian keyboard typing into its QWERTY Latin equivalent
     * so typing "لخخلث" immediately matches "Google".
     */
    fun transliteratePersianLayoutToQwerty(raw: String): String? {
        var convertedAny = false
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val mapped = PERSIAN_TO_QWERTY[ch]
            if (mapped != null) {
                sb.append(mapped)
                convertedAny = true
            } else {
                sb.append(ch.lowercaseChar())
            }
        }
        return if (convertedAny) sb.toString().trim() else null
    }

    /**
     * Checks whether [query] matches the initial letters of words in [label] (e.g., "gs" -> "Google Settings").
     */
    fun matchesAcronym(label: String, query: String): Boolean {
        if (query.length < 2) return false
        val words = label.split(Regex("[\\s\\-_.]+")).filter { it.isNotEmpty() }
        if (words.size < query.length) return false
        val initials = buildString { words.forEach { append(it.first().lowercaseChar()) } }
        return initials.startsWith(query) || initials.contains(query)
    }

    /**
     * Fuzzy subsequence match with contiguous/boundary scoring (lower is better, null = no match).
     * Requires query length >= 3 so short queries don't produce noisy false positives.
     */
    fun fuzzySubsequenceScore(target: String, query: String): Int? {
        if (query.length < 3 || target.length < query.length) return null
        var qi = 0
        var gaps = 0
        var lastMatchIdx = -1
        for (ti in target.indices) {
            if (qi < query.length && target[ti] == query[qi]) {
                if (lastMatchIdx >= 0 && ti > lastMatchIdx + 1) {
                    gaps += (ti - lastMatchIdx - 1)
                }
                lastMatchIdx = ti
                qi++
            }
        }
        if (qi != query.length) return null
        // Reject wildly scattered matches (e.g., "abc" spread across 18 characters)
        if (gaps > query.length * 2 + 2) return null
        return gaps
    }

    /**
     * Safely evaluates arithmetic expressions like "450 * 1.15", "(2400 + 600) / 4", "15% of 800", "2^10".
     * Returns null unless the input contains at least one operator and parses cleanly to a finite number.
     */
    fun evaluateMathExpression(rawQuery: String): MathEvalResult? {
        val normalized = normalizeDigits(rawQuery).trim().lowercase()
        if (normalized.isEmpty()) return null

        // Convenience: "15% of 800" -> "(15 / 100) * 800"
        val pctOfMatch = Regex("^([0-9]+(?:\\.[0-9]+)?)\\s*%\\s*of\\s*([0-9]+(?:\\.[0-9]+)?)$")
            .matchEntire(normalized)
        val expr = if (pctOfMatch != null) {
            val pct = pctOfMatch.groupValues[1]
            val base = pctOfMatch.groupValues[2]
            "($pct / 100) * $base"
        } else {
            normalized
        }

        // Must contain at least one math operator so plain numbers like "2026" don't trigger calculator
        if (expr.none { it == '+' || it == '-' || it == '*' || it == '/' || it == '%' || it == '^' }) {
            return null
        }
        if (!expr.all { it.isDigit() || it in "+-*/%^(). " }) return null

        val parser = MathParser(expr)
        val value = parser.parse() ?: return null
        if (!value.isFinite()) return null

        val formatted = formatNumber(value)
        return MathEvalResult(
            expression = rawQuery.trim(),
            formattedValue = formatted,
            numericValue = value
        )
    }

    private val UNIT_REGEX = Regex(
        "^([-+]?[0-9]+(?:\\.[0-9]+)?)\\s*([a-z/]+)\\s+(?:to|in)\\s+([a-z/]+)$"
    )
    private val DATE_REGEX = Regex("^([0-9]{4})[/\\-.]([0-9]{1,2})[/\\-.]([0-9]{1,2})$")

    private enum class UnitDimension { LENGTH, MASS, DATA, SPEED, TIME }

    private data class LinearUnit(val dim: UnitDimension, val canonical: String, val toBase: Double)

    private val LINEAR_UNITS = mapOf(
        // Length (base: meter)
        "mm" to LinearUnit(UnitDimension.LENGTH, "mm", 0.001),
        "cm" to LinearUnit(UnitDimension.LENGTH, "cm", 0.01),
        "m" to LinearUnit(UnitDimension.LENGTH, "m", 1.0),
        "meter" to LinearUnit(UnitDimension.LENGTH, "m", 1.0),
        "meters" to LinearUnit(UnitDimension.LENGTH, "m", 1.0),
        "km" to LinearUnit(UnitDimension.LENGTH, "km", 1000.0),
        "in" to LinearUnit(UnitDimension.LENGTH, "in", 0.0254),
        "inch" to LinearUnit(UnitDimension.LENGTH, "in", 0.0254),
        "ft" to LinearUnit(UnitDimension.LENGTH, "ft", 0.3048),
        "feet" to LinearUnit(UnitDimension.LENGTH, "ft", 0.3048),
        "yd" to LinearUnit(UnitDimension.LENGTH, "yd", 0.9144),
        "mi" to LinearUnit(UnitDimension.LENGTH, "mi", 1609.344),
        "mile" to LinearUnit(UnitDimension.LENGTH, "mi", 1609.344),
        "miles" to LinearUnit(UnitDimension.LENGTH, "mi", 1609.344),
        // Mass (base: gram)
        "mg" to LinearUnit(UnitDimension.MASS, "mg", 0.001),
        "g" to LinearUnit(UnitDimension.MASS, "g", 1.0),
        "kg" to LinearUnit(UnitDimension.MASS, "kg", 1000.0),
        "oz" to LinearUnit(UnitDimension.MASS, "oz", 28.349523125),
        "lb" to LinearUnit(UnitDimension.MASS, "lb", 453.59237),
        "lbs" to LinearUnit(UnitDimension.MASS, "lb", 453.59237),
        // Data (base: byte, IEC binary 1024)
        "b" to LinearUnit(UnitDimension.DATA, "B", 1.0),
        "kb" to LinearUnit(UnitDimension.DATA, "KB", 1024.0),
        "mb" to LinearUnit(UnitDimension.DATA, "MB", 1024.0 * 1024.0),
        "gb" to LinearUnit(UnitDimension.DATA, "GB", 1024.0 * 1024.0 * 1024.0),
        "tb" to LinearUnit(UnitDimension.DATA, "TB", 1024.0 * 1024.0 * 1024.0 * 1024.0),
        // Speed (base: m/s)
        "m/s" to LinearUnit(UnitDimension.SPEED, "m/s", 1.0),
        "ms" to LinearUnit(UnitDimension.SPEED, "m/s", 1.0),
        "kmh" to LinearUnit(UnitDimension.SPEED, "km/h", 1.0 / 3.6),
        "kph" to LinearUnit(UnitDimension.SPEED, "km/h", 1.0 / 3.6),
        "km/h" to LinearUnit(UnitDimension.SPEED, "km/h", 1.0 / 3.6),
        "mph" to LinearUnit(UnitDimension.SPEED, "mph", 0.44704),
        "kt" to LinearUnit(UnitDimension.SPEED, "kt", 0.514444),
        "kn" to LinearUnit(UnitDimension.SPEED, "kt", 0.514444),
        // Time (base: second)
        "s" to LinearUnit(UnitDimension.TIME, "s", 1.0),
        "sec" to LinearUnit(UnitDimension.TIME, "s", 1.0),
        "min" to LinearUnit(UnitDimension.TIME, "min", 60.0),
        "h" to LinearUnit(UnitDimension.TIME, "hr", 3600.0),
        "hr" to LinearUnit(UnitDimension.TIME, "hr", 3600.0),
        "d" to LinearUnit(UnitDimension.TIME, "day", 86400.0),
        "day" to LinearUnit(UnitDimension.TIME, "day", 86400.0)
    )

    /**
     * Offline unit converter supporting length, mass, temperature, data, speed, and time.
     * Examples: "100 km to mi", "72 f to c", "80 kg to lb", "2.5 gb to mb".
     */
    fun evaluateUnitConversion(rawQuery: String): UnitConversionResult? {
        val norm = normalizeDigits(rawQuery).trim().lowercase(Locale.US)
        val match = UNIT_REGEX.matchEntire(norm) ?: return null
        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        if (!amount.isFinite()) return null
        val fromRaw = match.groupValues[2]
        val toRaw = match.groupValues[3]

        val tempUnits = setOf("c", "f", "k", "celsius", "fahrenheit", "kelvin")
        if (fromRaw in tempUnits && toRaw in tempUnits) {
            val fromCanon = when (fromRaw) {
                "c", "celsius" -> "°C"
                "f", "fahrenheit" -> "°F"
                else -> "K"
            }
            val toCanon = when (toRaw) {
                "c", "celsius" -> "°C"
                "f", "fahrenheit" -> "°F"
                else -> "K"
            }
            val celsius = when (fromCanon) {
                "°C" -> amount
                "°F" -> (amount - 32.0) * 5.0 / 9.0
                else -> amount - 273.15
            }
            val converted = when (toCanon) {
                "°C" -> celsius
                "°F" -> celsius * 9.0 / 5.0 + 32.0
                else -> celsius + 273.15
            }
            if (!converted.isFinite()) return null
            return UnitConversionResult(
                inputLabel = "${formatNumber(amount)} $fromCanon",
                outputValue = formatNumber(converted),
                outputUnit = toCanon,
                numericValue = converted
            )
        }

        val fromUnit = LINEAR_UNITS[fromRaw] ?: return null
        val toUnit = LINEAR_UNITS[toRaw] ?: return null
        if (fromUnit.dim != toUnit.dim) return null
        val converted = (amount * fromUnit.toBase) / toUnit.toBase
        if (!converted.isFinite()) return null
        return UnitConversionResult(
            inputLabel = "${formatNumber(amount)} ${fromUnit.canonical}",
            outputValue = formatNumber(converted),
            outputUnit = toUnit.canonical,
            numericValue = converted
        )
    }

    /**
     * Offline bidirectional Shamsi <-> Gregorian date converter.
     * Examples: "1405/01/01" -> "2026-03-21 SAT", "2026-12-19" -> "1405/09/28 SHANBEH".
     */
    fun evaluateDateConversion(rawQuery: String): DateConversionResult? {
        val norm = normalizeDigits(rawQuery).trim()
        val match = DATE_REGEX.matchEntire(norm) ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val d = match.groupValues[3].toIntOrNull() ?: return null

        return when (y) {
            in 1300..1550 -> {
                val greg = PersianCalendarLogic.toGregorian(y, m, d) ?: return null
                val gregFormatted = greg.format(DateTimeFormatter.ofPattern("yyyy-MM-dd (EEE)", Locale.US))
                    .uppercase(Locale.US)
                val shamsi = PersianCalendarLogic.fromGregorian(greg)
                DateConversionResult(
                    inputLabel = String.format(Locale.US, "SHAMSI %04d/%02d/%02d", y, m, d),
                    primaryOutput = gregFormatted,
                    secondaryOutput = "${shamsi.day} ${shamsi.monthLatin} ${shamsi.year} // ${PersianCalendarLogic.formatPersian(greg)}"
                )
            }
            in 1900..2200 -> {
                val greg = runCatching { LocalDate.of(y, m, d) }.getOrNull() ?: return null
                val shamsi = PersianCalendarLogic.fromGregorian(greg)
                val dowLatin = PersianCalendarLogic.weekdayFullLatin(greg.dayOfWeek)
                DateConversionResult(
                    inputLabel = String.format(Locale.US, "GREG %04d-%02d-%02d", y, m, d),
                    primaryOutput = String.format(Locale.US, "%04d/%02d/%02d (%s)", shamsi.year, shamsi.month, shamsi.day, dowLatin),
                    secondaryOutput = "${shamsi.day} ${shamsi.monthLatin} // ${PersianCalendarLogic.formatPersian(greg)}"
                )
            }
            else -> null
        }
    }

    /**
     * Matches Raycast-style slash commands such as "/torch", "/focus 25", "/theme lunar", "/vault", "/lock".
     */
    fun matchCommands(rawQuery: String): List<SpotlightCommandMatch> {
        val trimmed = normalizeDigits(rawQuery).trim()
        if (!trimmed.startsWith("/")) return emptyList()
        val parts = trimmed.split(Regex("\\s+"), limit = 2)
        val cmdPrefix = parts[0].lowercase(Locale.US)
        val arg = parts.getOrNull(1)?.trim().orEmpty()
        if (cmdPrefix == "/") {
            return SpotlightCommandId.entries.map { SpotlightCommandMatch(it, it.command, arg) }
        }
        return SpotlightCommandId.entries
            .filter { it.command.startsWith(cmdPrefix) || it.name.lowercase(Locale.US).startsWith(cmdPrefix.removePrefix("/")) }
            .map { SpotlightCommandMatch(it, trimmed, arg) }
    }

    /**
     * Matches local Checklist tasks inside Spotlight search (requires >= 2 chars, non-slash query).
     */
    fun matchChecklistItems(
        items: List<ChecklistItem>,
        rawQuery: String,
        limit: Int = 3
    ): List<ChecklistItem> {
        val queries = spotlightSearchVariants(rawQuery)
        if (queries.isEmpty()) return emptyList()
        return items
            .filter { item ->
                val text = item.text.lowercase(Locale.ROOT)
                queries.any { q -> text.contains(q) || fuzzySubsequenceScore(text, q) != null }
            }
            .sortedBy { it.completed }
            .take(limit.coerceAtLeast(0))
    }

    /**
     * Matches local Habits inside Spotlight search (requires >= 2 chars, non-slash query).
     */
    fun matchHabits(
        habits: List<HabitItem>,
        rawQuery: String,
        limit: Int = 3
    ): List<HabitItem> {
        val queries = spotlightSearchVariants(rawQuery)
        if (queries.isEmpty()) return emptyList()
        return habits
            .filter { habit ->
                val title = habit.title.lowercase(Locale.ROOT)
                queries.any { q -> title.contains(q) || fuzzySubsequenceScore(title, q) != null }
            }
            .take(limit.coerceAtLeast(0))
    }

    /**
     * Matches Pinned Web/App Shortcuts inside Spotlight search (requires >= 2 chars, non-slash query).
     */
    fun matchPinnedShortcuts(
        shortcuts: List<PinnedShortcutEntry>,
        rawQuery: String,
        limit: Int = 3
    ): List<PinnedShortcutEntry> {
        val queries = spotlightSearchVariants(rawQuery)
        if (queries.isEmpty()) return emptyList()
        return shortcuts
            .filter { sc ->
                val label = sc.label.lowercase(Locale.ROOT)
                queries.any { q -> label.contains(q) || matchesAcronym(sc.label, q) || fuzzySubsequenceScore(label, q) != null }
            }
            .take(limit.coerceAtLeast(0))
    }

    private fun spotlightSearchVariants(rawQuery: String): List<String> {
        val clean = normalizeDigits(rawQuery).trim()
        if (clean.length < 2 || clean.startsWith("/")) return emptyList()
        val lower = clean.lowercase(Locale.ROOT)
        val qwerty = transliteratePersianLayoutToQwerty(clean)?.lowercase(Locale.ROOT)
        return if (qwerty != null && qwerty != lower && qwerty.length >= 2) {
            listOf(lower, qwerty)
        } else {
            listOf(lower)
        }
    }

    private fun formatNumber(value: Double): String {
        val clean = if (abs(value) < 1e-12) 0.0 else value
        val rounded = clean.roundToLong()
        return if (abs(clean - rounded.toDouble()) < 1e-9 && abs(clean) < 1e15) {
            rounded.toString()
        } else {
            val s = String.format(java.util.Locale.US, "%.6f", clean).trimEnd('0').trimEnd('.')
            if (s == "-0") "0" else s
        }
    }

    private class MathParser(private val s: String) {
        private var pos = 0

        fun parse(): Double? {
            val res = parseAddSub() ?: return null
            skipWs()
            return if (pos == s.length) res else null
        }

        private fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        private fun parseAddSub(depth: Int = 0): Double? {
            if (depth > 32) return null
            var left = parseMulDiv(depth) ?: return null
            while (true) {
                skipWs()
                if (pos >= s.length) break
                val op = s[pos]
                if (op != '+' && op != '-') break
                pos++
                val right = parseMulDiv(depth) ?: return null
                left = if (op == '+') left + right else left - right
            }
            return left
        }

        private fun parseMulDiv(depth: Int = 0): Double? {
            var left = parsePower(depth) ?: return null
            while (true) {
                skipWs()
                if (pos >= s.length) break
                val op = s[pos]
                if (op != '*' && op != '/' && op != '%') break
                pos++
                val right = parsePower(depth) ?: return null
                left = when (op) {
                    '*' -> left * right
                    '/' -> if (abs(right) < 1e-12) return null else left / right
                    '%' -> if (abs(right) < 1e-12) return null else left % right
                    else -> left
                }
            }
            return left
        }

        private fun parsePower(depth: Int = 0): Double? {
            if (depth > 32) return null
            skipWs()
            if (pos < s.length && s[pos] == '-') {
                pos++
                val magnitude = parsePower(depth + 1) ?: return null
                return -magnitude
            }
            if (pos < s.length && s[pos] == '+') {
                pos++
                return parsePower(depth + 1)
            }
            val base = parsePrimary(depth + 1) ?: return null
            skipWs()
            if (pos < s.length && s[pos] == '^') {
                pos++
                val exp = parsePower(depth + 1) ?: return null
                return base.pow(exp)
            }
            return base
        }

        private fun parsePrimary(depth: Int = 0): Double? {
            if (depth > 32) return null
            skipWs()
            if (pos >= s.length) return null
            if (s[pos] == '(') {
                pos++
                val inner = parseAddSub(depth + 1) ?: return null
                skipWs()
                if (pos >= s.length || s[pos] != ')') return null
                pos++
                return inner
            }
            val start = pos
            var hasDot = false
            while (pos < s.length && (s[pos].isDigit() || (s[pos] == '.' && !hasDot))) {
                if (s[pos] == '.') hasDot = true
                pos++
            }
            if (pos == start) return null
            val num = s.substring(start, pos).toDoubleOrNull() ?: return null
            // Trailing percentage modifier: "50%" -> 0.5 (but keep "10 % 3" and "10 % -3" as modulo)
            val numEnd = pos
            skipWs()
            if (pos < s.length && s[pos] == '%') {
                val hadSpaceBeforePct = pos > numEnd
                var peek = pos + 1
                while (peek < s.length && s[peek].isWhitespace()) peek++
                val followedByDirectOperand = peek < s.length && (s[peek].isDigit() || s[peek] == '(' || s[peek] == '.')
                val followedBySignedOperand = hadSpaceBeforePct &&
                    peek + 1 < s.length &&
                    (s[peek] == '-' || s[peek] == '+') &&
                    (s[peek + 1].isDigit() || s[peek + 1] == '(' || s[peek + 1] == '.')
                if (!followedByDirectOperand && !followedBySignedOperand) {
                    pos++
                    return num / 100.0
                }
            }
            return num
        }
    }
}
