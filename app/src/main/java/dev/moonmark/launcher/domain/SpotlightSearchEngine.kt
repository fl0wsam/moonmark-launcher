package dev.moonmark.launcher.domain

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

data class MathEvalResult(
    val expression: String,
    val formattedValue: String,
    val numericValue: Double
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
