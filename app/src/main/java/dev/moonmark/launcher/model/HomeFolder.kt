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
            val keys = f.componentKeys.distinct().joinToString(KEY_SEP.toString()) { CodecText.escape(it, escapePipe = true) }
            val enlarged = if (f.isEnlarged) "1" else "0"
            "${CodecText.escape(f.id, escapePipe = true)}$FIELD_SEP${CodecText.escape(f.title, escapePipe = true)}$FIELD_SEP${f.glyph.name}$FIELD_SEP$enlarged$FIELD_SEP$keys"
        }
    }

    fun decode(raw: String): List<HomeFolder> {
        return CodecText.splitLines(raw)
            .mapNotNull { line ->
                val parts = line.split(FIELD_SEP, limit = 5)
                if (parts.size < 5) return@mapNotNull null
                val glyph = runCatching { FolderGlyph.valueOf(parts[2]) }.getOrDefault(FolderGlyph.GRID)
                val keys = if (parts[4].isBlank()) {
                    emptyList()
                } else {
                    parts[4].split(KEY_SEP).filter { it.isNotBlank() }.map { CodecText.unescape(it) }
                }
                HomeFolder(
                    id = CodecText.unescape(parts[0]),
                    title = CodecText.unescape(parts[1]),
                    glyph = glyph,
                    componentKeys = keys,
                    isEnlarged = parts[3] == "1"
                )
            }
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
                "${CodecText.escape(k)}$FIELD_SEP${CodecText.escape(v.trim())}"
            }
    }

    fun decode(raw: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        CodecText.splitLines(raw).forEach { line ->
            val parts = line.split(FIELD_SEP, limit = 2)
            if (parts.size == 2) {
                val k = CodecText.unescape(parts[0])
                val v = CodecText.unescape(parts[1]).trim()
                if (k.isNotBlank() && v.isNotBlank()) {
                    out[k] = v
                }
            }
        }
        return out
    }
}

object AppLastUsedCodec {
    private const val FIELD_SEP = '\t'
    private const val RECORD_SEP = '\n'
    const val MAX_ENTRIES = 120

    fun encode(lastUsedMs: Map<String, Long>): String {
        if (lastUsedMs.isEmpty()) return ""
        return lastUsedMs.entries
            .asSequence()
            .filter { it.key.isNotBlank() && it.value > 0L }
            .sortedByDescending { it.value }
            .take(MAX_ENTRIES)
            .joinToString(RECORD_SEP.toString()) { (k, ts) ->
                "${CodecText.escape(k)}$FIELD_SEP$ts"
            }
    }

    fun decode(raw: String): Map<String, Long> {
        val out = LinkedHashMap<String, Long>()
        CodecText.splitLines(raw).forEach { line ->
            val parts = line.split(FIELD_SEP, limit = 2)
            if (parts.size == 2) {
                val k = CodecText.unescape(parts[0])
                val ts = parts[1].trim().toLongOrNull() ?: 0L
                if (k.isNotBlank() && ts > 0L) {
                    val existing = out[k] ?: 0L
                    if (ts > existing) out[k] = ts
                }
            }
        }
        return out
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
