package dev.moonmark.launcher.model

import androidx.compose.runtime.Immutable

enum class FolderGlyph(val label: String) {
    GRID("GRID"),
    COMM("COMM"),
    WORK("WORK"),
    MEDIA("MEDIA"),
    TOOLS("TOOLS"),
    FINANCE("FIN"),
    STAR("STAR"),
    LOCK("VAULT")
}

@Immutable
data class HomeFolder(
    val id: String,
    val title: String,
    val glyph: FolderGlyph = FolderGlyph.GRID,
    val componentKeys: List<String> = emptyList(),
    val isEnlarged: Boolean = true
)

/**
 * Dependency-free pure-Kotlin serializer for [HomeFolder] list stored in DataStore.
 * Format per line: `<id>\t<title>\t<glyph>\t<0|1 enlarged>\t<key1|key2|...>`
 */
object HomeFolderCodec {
    private const val FIELD_SEP = '\t'
    private const val RECORD_SEP = '\n'
    private const val KEY_SEP = '|'

    fun encode(folders: List<HomeFolder>): String {
        if (folders.isEmpty()) return ""
        return folders.joinToString(RECORD_SEP.toString()) { f ->
            val keys = f.componentKeys.distinct().joinToString(KEY_SEP.toString()) { escape(it) }
            val enlarged = if (f.isEnlarged) "1" else "0"
            "${escape(f.id)}$FIELD_SEP${escape(f.title)}$FIELD_SEP${f.glyph.name}$FIELD_SEP$enlarged$FIELD_SEP$keys"
        }
    }

    fun decode(raw: String): List<HomeFolder> {
        if (raw.isBlank()) return emptyList()
        return raw.split(RECORD_SEP)
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split(FIELD_SEP, limit = 5)
                if (parts.size < 5) return@mapNotNull null
                val glyph = runCatching { FolderGlyph.valueOf(parts[2]) }.getOrDefault(FolderGlyph.GRID)
                val keys = if (parts[4].isBlank()) {
                    emptyList()
                } else {
                    parts[4].split(KEY_SEP).filter { it.isNotBlank() }.map { unescape(it) }
                }
                HomeFolder(
                    id = unescape(parts[0]),
                    title = unescape(parts[1]),
                    glyph = glyph,
                    componentKeys = keys,
                    isEnlarged = parts[3] == "1"
                )
            }
    }

    private fun escape(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("\t", "\\t")
            .replace("\n", "\\n")
            .replace("|", "\\p")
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
}

/**
 * Pure-Kotlin codec for custom per-app display aliases (`componentKey -> alias`).
 */
object AppAliasCodec {
    private const val FIELD_SEP = '\t'
    private const val RECORD_SEP = '\n'

    fun encode(aliases: Map<String, String>): String {
        if (aliases.isEmpty()) return ""
        return aliases.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .joinToString(RECORD_SEP.toString()) { (k, v) ->
                "${escape(k)}$FIELD_SEP${escape(v.trim())}"
            }
    }

    fun decode(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        raw.split(RECORD_SEP).filter { it.isNotBlank() }.forEach { line ->
            val parts = line.split(FIELD_SEP, limit = 2)
            if (parts.size == 2) {
                val k = unescape(parts[0])
                val v = unescape(parts[1]).trim()
                if (k.isNotBlank() && v.isNotBlank()) {
                    out[k] = v
                }
            }
        }
        return out
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "")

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

object EssentialsOrderLogic {
    fun moveItem(list: List<String>, key: String, delta: Int): List<String> {
        val idx = list.indexOf(key)
        if (idx < 0) return list
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return list
        val copy = list.toMutableList()
        copy.removeAt(idx)
        copy.add(target, key)
        return copy
    }
}
