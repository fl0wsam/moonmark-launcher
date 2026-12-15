package dev.moonmark.launcher.domain

import dev.moonmark.launcher.model.AppCategory
import dev.moonmark.launcher.model.AppEntry

data class AppSection(
    val letter: Char,
    val apps: List<AppEntry>
)

object AppFilterLogic {

    fun filterAndRank(
        apps: List<AppEntry>,
        query: String,
        hiddenComponents: Set<String>,
        aliases: Map<String, String> = emptyMap()
    ): List<AppEntry> {
        val visible = apps.filter { it.componentKey !in hiddenComponents }
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) {
            return visible.sortedWith(
                compareBy(String.CASE_INSENSITIVE_ORDER) { app ->
                    aliases[app.componentKey]?.takeIf { it.isNotBlank() } ?: app.label
                }
            )
        }

        val rescuedQwerty = SpotlightSearchEngine.transliteratePersianLayoutToQwerty(trimmed)
        val queries = if (rescuedQwerty != null && rescuedQwerty != trimmed) {
            listOf(trimmed, rescuedQwerty)
        } else {
            listOf(trimmed)
        }

        return visible
            .mapNotNull { app ->
                val alias = aliases[app.componentKey]?.trim()?.lowercase().orEmpty()
                val label = app.normalizedLabel
                val words = label.split(Regex("[\\s\\-_.]"))
                val aliasWords = if (alias.isNotEmpty()) alias.split(Regex("[\\s\\-_.]")) else emptyList()
                val pkg = app.packageName.lowercase()

                var bestScore: Int? = null
                for ((qi, q) in queries.withIndex()) {
                    val penalty = if (qi == 0) 0 else 1
                    val s: Int? = when {
                        alias == q || label == q -> 0
                        alias.startsWith(q) || label.startsWith(q) -> 1
                        aliasWords.any { it.startsWith(q) } || words.any { it.startsWith(q) } -> 2
                        alias.contains(q) || label.contains(q) -> 3
                        SpotlightSearchEngine.matchesAcronym(alias, q) ||
                            SpotlightSearchEngine.matchesAcronym(label, q) -> 4
                        pkg.contains(q) -> 5
                        else -> {
                            val fuzzyAlias = SpotlightSearchEngine.fuzzySubsequenceScore(alias, q)
                            val fuzzyLabel = SpotlightSearchEngine.fuzzySubsequenceScore(label, q)
                            val bestFuzzy = listOfNotNull(fuzzyAlias, fuzzyLabel).minOrNull()
                            if (bestFuzzy != null) 6 + bestFuzzy else null
                        }
                    }
                    if (s != null) {
                        val total = s + penalty
                        if (bestScore == null || total < bestScore) bestScore = total
                    }
                }
                bestScore?.let { it to app }
            }
            .sortedWith(
                compareBy<Pair<Int, AppEntry>> { it.first }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { (_, app) ->
                        aliases[app.componentKey]?.takeIf { it.isNotBlank() } ?: app.label
                    }
            )
            .map { it.second }
    }

    fun filterByCategory(
        apps: List<AppEntry>,
        category: AppCategory,
        recentKeys: List<String>,
        nowMs: Long
    ): List<AppEntry> {
        return when (category) {
            AppCategory.ALL -> apps
            AppCategory.RECENT -> {
                val byKey = apps.associateBy { it.componentKey }
                recentKeys.mapNotNull { byKey[it] }
            }
            AppCategory.NEW -> apps.filter { it.isRecentlyInstalled(nowMs) }
                .sortedByDescending { it.firstInstallTimeMs }
            AppCategory.WORK -> apps.filter { it.isWorkProfile }
            else -> apps.filter { it.category == category }
        }
    }

    fun groupBySection(
        apps: List<AppEntry>,
        aliases: Map<String, String> = emptyMap()
    ): List<AppSection> {
        if (apps.isEmpty()) return emptyList()
        val grouped = apps.groupBy { app ->
            val effective = aliases[app.componentKey]?.takeIf { it.isNotBlank() } ?: app.label
            val first = effective.trim().firstOrNull()?.uppercaseChar() ?: '#'
            if (first in 'A'..'Z') first else '#'
        }
        val orderedKeys = grouped.keys.sortedWith { a, b ->
            when {
                a == '#' && b == '#' -> 0
                a == '#' -> 1
                b == '#' -> -1
                else -> a.compareTo(b)
            }
        }
        return orderedKeys.map { key ->
            AppSection(
                letter = key,
                apps = grouped[key].orEmpty()
            )
        }
    }

    /**
     * Picks sensible first-run essential apps (Phone, Messages, Camera, Browser, Settings, Clock,
     * Calendar, Calculator) if installed on the user's device.
     */
    fun pickSmartDefaultEssentials(apps: List<AppEntry>, limit: Int = 8): List<String> {
        val priorityTokens = listOf(
            listOf("dialer", "phone", "contacts"),
            listOf("messaging", "messages", "sms", "mms"),
            listOf("camera"),
            listOf("chrome", "browser", "firefox", "brave", "duckduckgo"),
            listOf("settings"),
            listOf("deskclock", "clock", "alarm"),
            listOf("calendar"),
            listOf("calculator", "calc")
        )
        val selected = LinkedHashSet<String>()
        for (tokens in priorityTokens) {
            if (selected.size >= limit) break
            val match = apps.firstOrNull { app ->
                val pkg = app.packageName.lowercase()
                val lbl = app.normalizedLabel
                app.componentKey !in selected && !app.isWorkProfile && tokens.any { tok ->
                    lbl == tok || lbl.startsWith("$tok ") || pkg.contains(tok)
                }
            }
            if (match != null) {
                selected.add(match.componentKey)
            }
        }
        if (selected.size < 4) {
            apps.filterNot { it.isWorkProfile }.take(6).forEach { app ->
                if (selected.size < limit) selected.add(app.componentKey)
            }
        }
        return selected.toList()
    }
}
