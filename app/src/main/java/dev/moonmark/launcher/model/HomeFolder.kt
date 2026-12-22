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

object AppIntMapCodec {
    private const val FIELD_SEP = '\t'
    private const val RECORD_SEP = '\n'

    fun encode(values: Map<String, Int>, maxEntries: Int = 250): String {
        if (values.isEmpty()) return ""
        return values.entries
            .asSequence()
            .filter { it.key.isNotBlank() && it.value > 0 }
            .sortedByDescending { it.value }
            .take(maxEntries.coerceAtLeast(1))
            .joinToString(RECORD_SEP.toString()) { (k, v) ->
                "${CodecText.escape(k)}$FIELD_SEP$v"
            }
    }

    fun decode(raw: String, maxEntries: Int = 250): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        CodecText.splitLines(raw).forEach { line ->
            if (out.size >= maxEntries) return@forEach
            val parts = line.split(FIELD_SEP, limit = 2)
            if (parts.size == 2) {
                val k = CodecText.unescape(parts[0])
                val v = parts[1].trim().toIntOrNull() ?: 0
                if (k.isNotBlank() && v > 0) {
                    out[k] = v
                }
            }
        }
        return out
    }
}

@Immutable
data class DetoxDayRecord(
    val dateIso: String,
    val resisted: Int = 0,
    val unlocks: Int = 0,
    val screenMinutes: Long = 0L
)

object DetoxHistoryCodec {
    private const val FIELD_SEP = '\t'
    private const val RECORD_SEP = '\n'
    const val MAX_DAYS = 14

    fun encode(history: Map<String, DetoxDayRecord>): String {
        if (history.isEmpty()) return ""
        return history.values
            .asSequence()
            .filter { it.dateIso.isNotBlank() }
            .sortedBy { it.dateIso }
            .toList()
            .takeLast(MAX_DAYS)
            .joinToString(RECORD_SEP.toString()) { rec ->
                "${CodecText.escape(rec.dateIso)}$FIELD_SEP${rec.resisted.coerceAtLeast(0)}$FIELD_SEP${rec.unlocks.coerceAtLeast(0)}$FIELD_SEP${rec.screenMinutes.coerceAtLeast(0L)}"
            }
    }

    fun decode(raw: String): Map<String, DetoxDayRecord> {
        val out = LinkedHashMap<String, DetoxDayRecord>()
        CodecText.splitLines(raw).forEach { line ->
            val parts = line.split(FIELD_SEP, limit = 4)
            if (parts.size >= 3) {
                val dateIso = CodecText.unescape(parts[0]).trim()
                if (dateIso.isNotBlank()) {
                    out[dateIso] = DetoxDayRecord(
                        dateIso = dateIso,
                        resisted = (parts[1].toIntOrNull() ?: 0).coerceAtLeast(0),
                        unlocks = (parts[2].toIntOrNull() ?: 0).coerceAtLeast(0),
                        screenMinutes = (parts.getOrNull(3)?.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                    )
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
