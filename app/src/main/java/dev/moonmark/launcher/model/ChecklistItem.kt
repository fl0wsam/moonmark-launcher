package dev.moonmark.launcher.model

import androidx.compose.runtime.Immutable

@Immutable
data class ChecklistItem(
    val id: String,
    val text: String,
    val completed: Boolean = false,
    val createdAt: Long = 0L
)

/**
 * Dependency-free, pure-Kotlin serializer for checklist items stored in DataStore.
 * Format: one record per line with escaped control characters:
 * `<id>\t<0|1>\t<createdAt>\t<escapedText>`
 */
object ChecklistCodec {
    private const val FIELD_SEP = '\t'
    private const val RECORD_SEP = '\n'

    fun encode(items: List<ChecklistItem>): String {
        if (items.isEmpty()) return ""
        return items.joinToString(RECORD_SEP.toString()) { item ->
            val safeId = escape(item.id)
            val flag = if (item.completed) "1" else "0"
            val safeText = escape(item.text)
            "$safeId$FIELD_SEP$flag$FIELD_SEP${item.createdAt}$FIELD_SEP$safeText"
        }
    }

    fun decode(raw: String): List<ChecklistItem> {
        if (raw.isBlank()) return emptyList()
        return raw.split(RECORD_SEP)
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split(FIELD_SEP, limit = 4)
                if (parts.size < 4) return@mapNotNull null
                ChecklistItem(
                    id = unescape(parts[0]),
                    completed = parts[1] == "1",
                    createdAt = parts[2].toLongOrNull() ?: 0L,
                    text = unescape(parts[3])
                )
            }
    }

    private fun escape(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("\t", "\\t")
            .replace("\n", "\\n")
            .replace("\r", "")

    private fun unescape(value: String): String {
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    '\\' -> sb.append('\\')
                    't' -> sb.append('\t')
                    'n' -> sb.append('\n')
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
}
