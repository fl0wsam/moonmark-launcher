package dev.moonmark.launcher.model

/**
 * Dependency-free, bounded-depth RFC 8259 JSON parser & string escaper.
 * Pure Kotlin so it runs identically on Android and JVM unit tests with zero external libraries.
 */
object SimpleJson {
    private const val MAX_DEPTH = 32

    fun quote(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (c in value) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c.code < 0x20) {
                    sb.append("\\u")
                    sb.append(c.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(c)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    fun parse(raw: String): Any? {
        val cleaned = raw.removePrefix("\uFEFF")
        return Parser(cleaned).parseRoot()
    }

    @Suppress("UNCHECKED_CAST")
    fun parseObject(raw: String): Map<String, Any?> {
        val parsed = parse(raw)
        require(parsed is Map<*, *>) { "INVALID JSON OBJECT" }
        return parsed as Map<String, Any?>
    }

    private class Parser(private val s: String) {
        private var i = 0

        fun parseRoot(): Any? {
            skipWs()
            val v = parseValue(0)
            skipWs()
            require(i == s.length) { "UNEXPECTED TRAILING CHAR AT $i" }
            return v
        }

        private fun skipWs() {
            while (i < s.length && (s[i] == ' ' || s[i] == '\t' || s[i] == '\n' || s[i] == '\r')) {
                i++
            }
        }

        private fun parseValue(depth: Int): Any? {
            require(depth <= MAX_DEPTH) { "JSON MAX DEPTH EXCEEDED" }
            skipWs()
            require(i < s.length) { "UNEXPECTED END OF JSON" }
            return when (s[i]) {
                '{' -> parseObj(depth + 1)
                '[' -> parseArr(depth + 1)
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> error("UNEXPECTED TOKEN '${s[i]}' AT $i")
            }
        }

        private fun parseObj(depth: Int): Map<String, Any?> {
            i++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (i < s.length && s[i] == '}') {
                i++
                return map
            }
            while (true) {
                skipWs()
                require(i < s.length && s[i] == '"') { "EXPECTED OBJECT KEY AT $i" }
                val key = parseString()
                skipWs()
                require(i < s.length && s[i] == ':') { "EXPECTED ':' AFTER '$key'" }
                i++
                val value = parseValue(depth)
                map[key] = value
                skipWs()
                require(i < s.length) { "UNTERMINATED JSON OBJECT" }
                when (s[i++]) {
                    '}' -> return map
                    ',' -> continue
                    else -> error("EXPECTED ',' OR '}' AT ${i - 1}")
                }
            }
        }

        private fun parseArr(depth: Int): List<Any?> {
            i++ // '['
            val list = ArrayList<Any?>()
            skipWs()
            if (i < s.length && s[i] == ']') {
                i++
                return list
            }
            while (true) {
                list.add(parseValue(depth))
                skipWs()
                require(i < s.length) { "UNTERMINATED JSON ARRAY" }
                when (s[i++]) {
                    ']' -> return list
                    ',' -> continue
                    else -> error("EXPECTED ',' OR ']' AT ${i - 1}")
                }
            }
        }

        private fun parseString(): String {
            require(i < s.length && s[i] == '"') { "EXPECTED '\"' AT $i" }
            i++
            val sb = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                when {
                    c == '"' -> return sb.toString()
                    c == '\\' -> {
                        require(i < s.length) { "UNTERMINATED ESCAPE" }
                        when (val esc = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                require(i + 4 <= s.length) { "INVALID UNICODE ESCAPE" }
                                val hex = s.substring(i, i + 4)
                                require(hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                                    "INVALID UNICODE ESCAPE"
                                }
                                sb.append(hex.toInt(16).toChar())
                                i += 4
                            }
                            else -> error("INVALID ESCAPE '\\$esc'")
                        }
                    }
                    c.code < 0x20 -> error("UNESCAPED CONTROL CHAR IN STRING")
                    else -> sb.append(c)
                }
            }
            error("UNTERMINATED JSON STRING")
        }

        private fun parseLiteral(token: String, value: Any?): Any? {
            require(s.startsWith(token, i)) { "EXPECTED '$token' AT $i" }
            i += token.length
            return value
        }

        private fun parseNumber(): Number {
            val start = i
            if (s[i] == '-') i++
            require(i < s.length && s[i] in '0'..'9') { "INVALID NUMBER AT $start" }
            while (i < s.length && s[i] in '0'..'9') i++
            var isFloat = false
            if (i < s.length && s[i] == '.') {
                isFloat = true
                i++
                require(i < s.length && s[i] in '0'..'9') { "INVALID FRACTION AT $i" }
                while (i < s.length && s[i] in '0'..'9') i++
            }
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                isFloat = true
                i++
                if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
                require(i < s.length && s[i] in '0'..'9') { "INVALID EXPONENT AT $i" }
                while (i < s.length && s[i] in '0'..'9') i++
            }
            val token = s.substring(start, i)
            return if (isFloat) token.toDouble() else token.toLongOrNull() ?: token.toDouble()
        }
    }
}
