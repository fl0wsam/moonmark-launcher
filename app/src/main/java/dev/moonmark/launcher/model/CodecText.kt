package dev.moonmark.launcher.model

/**
 * Shared pure-Kotlin escaping & line-normalization helpers for tab/newline persistence codecs.
 */
object CodecText {
    fun escape(value: String, escapePipe: Boolean = false): String {
        val sb = StringBuilder(value.length)
        for (c in value) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '\t' -> sb.append("\\t")
                '\n' -> sb.append("\\n")
                '\r' -> Unit
                '|' -> if (escapePipe) sb.append("\\p") else sb.append(c)
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    fun unescape(value: String): String {
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    '\\' -> sb.append('\\')
                    't' -> sb.append('\t')
                    'n' -> sb.append('\n')
                    'p' -> sb.append('|')
                    else -> sb.append(value[i + 1])
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    fun splitLines(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split('\n')
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
    }
}
