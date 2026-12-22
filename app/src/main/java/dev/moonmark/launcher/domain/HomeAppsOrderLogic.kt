package dev.moonmark.launcher.domain

import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.HomeAppsSortMode

/**
 * Pure-JVM ordering engine for apps shown on the Home screen and inside Smart Folders.
 * Supports:
 * - [HomeAppsSortMode.RECENT_USAGE]: pinned Home apps sorted by most recently used first.
 * - [HomeAppsSortMode.ALL_RECENT]: all visible recently used apps at the top, followed by pinned fallback.
 * - [HomeAppsSortMode.MANUAL]: exact user-configured pinned / folder order.
 */
object HomeAppsOrderLogic {

    fun effectiveLastUsedMs(
        app: AppEntry,
        appLastUsedMs: Map<String, Long>,
        systemLastUsedByPackage: Map<String, Long> = emptyMap()
    ): Long {
        val localMs = appLastUsedMs[app.componentKey] ?: 0L
        val sysMs = if (!app.isWorkProfile) {
            systemLastUsedByPackage[app.packageName] ?: 0L
        } else {
            0L
        }
        return maxOf(localMs, sysMs)
    }

    fun orderHomeApps(
        allApps: List<AppEntry>,
        pinnedKeys: List<String>,
        hiddenKeys: Set<String>,
        vaultedKeys: Set<String>,
        sortMode: HomeAppsSortMode,
        appLastUsedMs: Map<String, Long>,
        recentAppKeys: List<String> = emptyList(),
        systemLastUsedByPackage: Map<String, Long> = emptyMap(),
        maxCount: Int = 20
    ): List<AppEntry> {
        val invisibleKeys = hiddenKeys + vaultedKeys
        val byKey = allApps.associateBy { it.componentKey }
        val pinnedVisible = pinnedKeys
            .asSequence()
            .distinct()
            .filter { it !in invisibleKeys }
            .mapNotNull { byKey[it] }
            .toList()

        if (sortMode == HomeAppsSortMode.MANUAL) {
            return pinnedVisible
        }

        val recentRank = buildRecentRankMap(recentAppKeys)
        val pinnedRank = pinnedVisible.withIndex().associate { it.value.componentKey to it.index }

        if (sortMode == HomeAppsSortMode.RECENT_USAGE) {
            return pinnedVisible.sortedWith(
                usageComparator(
                    appLastUsedMs = appLastUsedMs,
                    systemLastUsedByPackage = systemLastUsedByPackage,
                    recentRank = recentRank,
                    fallbackRank = pinnedRank
                )
            )
        }

        // HomeAppsSortMode.ALL_RECENT:
        // Recently used visible apps rise to the top (newest first), filled by remaining pinned apps.
        val visibleApps = allApps.filter { it.componentKey !in invisibleKeys }
        val usedApps = visibleApps.filter { app ->
            effectiveLastUsedMs(app, appLastUsedMs, systemLastUsedByPackage) > 0L ||
                app.componentKey in recentRank
        }
        val combined = LinkedHashMap<String, AppEntry>(usedApps.size + pinnedVisible.size)
        usedApps.forEach { combined[it.componentKey] = it }
        pinnedVisible.forEach { combined.putIfAbsent(it.componentKey, it) }

        return combined.values
            .sortedWith(
                usageComparator(
                    appLastUsedMs = appLastUsedMs,
                    systemLastUsedByPackage = systemLastUsedByPackage,
                    recentRank = recentRank,
                    fallbackRank = pinnedRank
                )
            )
            .take(maxCount.coerceAtLeast(1))
    }

    fun orderFolderApps(
        folderKeys: List<String>,
        appsByKey: Map<String, AppEntry>,
        invisibleKeys: Set<String>,
        sortMode: HomeAppsSortMode,
        appLastUsedMs: Map<String, Long>,
        recentAppKeys: List<String> = emptyList(),
        systemLastUsedByPackage: Map<String, Long> = emptyMap()
    ): List<AppEntry> {
        val visible = folderKeys
            .asSequence()
            .distinct()
            .filter { it !in invisibleKeys }
            .mapNotNull { appsByKey[it] }
            .toList()
        if (sortMode == HomeAppsSortMode.MANUAL) return visible

        val recentRank = buildRecentRankMap(recentAppKeys)
        val originalRank = visible.withIndex().associate { it.value.componentKey to it.index }
        return visible.sortedWith(
            usageComparator(
                appLastUsedMs = appLastUsedMs,
                systemLastUsedByPackage = systemLastUsedByPackage,
                recentRank = recentRank,
                fallbackRank = originalRank
            )
        )
    }

    private fun buildRecentRankMap(recentAppKeys: List<String>): Map<String, Int> {
        val map = HashMap<String, Int>(recentAppKeys.size)
        recentAppKeys.forEachIndexed { idx, key ->
            map.putIfAbsent(key, idx)
        }
        return map
    }

    private fun usageComparator(
        appLastUsedMs: Map<String, Long>,
        systemLastUsedByPackage: Map<String, Long>,
        recentRank: Map<String, Int>,
        fallbackRank: Map<String, Int>
    ): Comparator<AppEntry> = Comparator { a, b ->
        val tsA = effectiveLastUsedMs(a, appLastUsedMs, systemLastUsedByPackage)
        val tsB = effectiveLastUsedMs(b, appLastUsedMs, systemLastUsedByPackage)
        if (tsA != tsB) return@Comparator tsB.compareTo(tsA)

        val recA = recentRank[a.componentKey] ?: Int.MAX_VALUE
        val recB = recentRank[b.componentKey] ?: Int.MAX_VALUE
        if (recA != recB) return@Comparator recA.compareTo(recB)

        val pinA = fallbackRank[a.componentKey] ?: Int.MAX_VALUE
        val pinB = fallbackRank[b.componentKey] ?: Int.MAX_VALUE
        if (pinA != pinB) return@Comparator pinA.compareTo(pinB)

        String.CASE_INSENSITIVE_ORDER.compare(a.label, b.label)
    }
}
