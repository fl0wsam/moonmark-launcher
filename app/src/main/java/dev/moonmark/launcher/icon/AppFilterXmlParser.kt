package dev.moonmark.launcher.icon

/**
 * Pure-Kotlin parser for Android Icon Pack appfilter.xml mappings:
 * `<item component="ComponentInfo{pkg/activity}" drawable="icon_name" />`
 * 100% JVM unit-testable with zero Android XML parser dependency.
 */
object AppFilterXmlParser {

    private val ITEM_REGEX = Regex(
        pattern = """<item\b[^>]*?component\s*=\s*"([^"]+)"[^>]*?drawable\s*=\s*"([^"]+)"[^>]*/?>""",
        options = setOf(RegexOption.IGNORE_CASE)
    )
    private val ITEM_REGEX_REVERSED = Regex(
        pattern = """<item\b[^>]*?drawable\s*=\s*"([^"]+)"[^>]*?component\s*=\s*"([^"]+)"[^>]*/?>""",
        options = setOf(RegexOption.IGNORE_CASE)
    )
    private val COMP_INFO_REGEX = Regex("""ComponentInfo\{([^/}]+)/([^}]+)\}""")

    fun parse(xmlContent: String): Map<String, String> {
        if (xmlContent.isBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()

        fun register(componentRaw: String, drawable: String) {
            val cleanDrawable = drawable.trim()
            if (cleanDrawable.isEmpty()) return
            val match = COMP_INFO_REGEX.find(componentRaw) ?: return
            val pkg = match.groupValues[1].trim()
            val cls = match.groupValues[2].trim()
            if (pkg.isEmpty()) return
            val normalizedCls = if (cls.startsWith(".")) "$pkg$cls" else cls
            result["$pkg/$normalizedCls"] = cleanDrawable
            // Also record package-level fallback if not yet present
            result.putIfAbsent(pkg, cleanDrawable)
        }

        ITEM_REGEX.findAll(xmlContent).forEach { m ->
            register(m.groupValues[1], m.groupValues[2])
        }
        ITEM_REGEX_REVERSED.findAll(xmlContent).forEach { m ->
            register(m.groupValues[2], m.groupValues[1])
        }
        return result
    }
}
