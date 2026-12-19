package dev.moonmark.launcher.keyboard

/**
 * Pure-Kotlin 5-item in-memory private clipboard ring buffer for Moonmark Keyboard.
 * Never touches disk; automatically rejects blank entries, caps length, and deduplicates
 * most-recent-first while strictly skipping sensitive or password-field content at the caller.
 */
object ClipboardHistoryLogic {
    const val MAX_ITEMS = 5
    const val MAX_ENTRY_CHARS = 1000

    fun record(history: List<String>, rawText: String?): List<String> {
        val text = rawText?.trim()?.take(MAX_ENTRY_CHARS).orEmpty()
        if (text.isEmpty()) return history
        val filtered = history.filterNot { it == text }
        return (listOf(text) + filtered).take(MAX_ITEMS)
    }

    fun formatPreview(entry: String, maxChars: Int = 34): String {
        val singleLine = entry.replace(Regex("[\\r\\n\\t]+"), " ").trim()
        return if (singleLine.length <= maxChars) singleLine else singleLine.take(maxChars - 1) + "…"
    }
}
