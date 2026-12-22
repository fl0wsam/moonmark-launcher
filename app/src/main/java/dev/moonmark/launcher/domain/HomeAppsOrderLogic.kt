package dev.moonmark.launcher.domain

import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.HomeAppsSortMode
import kotlin.math.ln

/**
 * Pure-JVM ordering engine for apps shown on the Home screen and inside Smart Folders.
 * Supports:
 * - [HomeAppsSortMode.RECENT_USAGE]: pinned Home apps sorted by most recently used first.
 * - [HomeAppsSortMode.FRECENCY]: pinned Home apps scored by decayed recency + log launch frequency.
 * - [HomeAppsSortMode.ALL_RECENT]: all visible recently used apps at the top, followed by pinned fallback.
 * - [HomeAppsSortMode.MANUAL]: exact user-configured pinned / folder order.
 *
 * Up to 4 [anchoredKeys] stay locked at the very top across all dynamic sort modes.
 */
object HomeAppsOrderLogic {
    const val MAX_ANCHORED_APPS = 4
    private const val HALF_LIFE_HOURS = 12.0
    private const val MS_PER_HOUR = 3_600_000.0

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

    /**
     * Computes a Frecency score blending time-decayed recency with logarithmic launch count.
     */
    fun frecencyScore(
        app: AppEntry,
        appLastUsedMs: Map<String, Long>,
        appLaunchCounts: Map<String, Int>,
        systemLastUsedByPackage: Map<String, Long> = emptyMap(),
        nowMs: Long = System.currentTimeMillis()
    ): Double {
        val lastMs = effectiveLastUsedMs(app, appLastUsedMs, systemLastUsedByPackage)
        val count = (appLaunchCounts[app.componentKey] ?: 0).coerceAtLeast(0)
        if (lastMs <= 0L && count == 0) return 0.0

        val recencyBonus = if (lastMs > 0L) {
            val ageHours = ((nowMs - lastMs).coerceAtLeast(0L)).toDouble() / MS_PER_HOUR
            100.0 / (1.0 + ageHours / HALF_LIFE_HOURS)
        } else {
            0.0
        }
        val freqBonus = if (count > 0) ln(1.0 + count.toDouble()) * 25.0 else 0.0
        return recencyBonus + freqBonus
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
        appLaunchCounts: Map<String, Int> = emptyMap(),
        anchoredKeys: List<String> = emptyList(),
        nowMs: Long = System.currentTimeMillis(),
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

        val anchoredVisible = anchoredKeys
            .asSequence()
            .distinct()
            .filter { it !in invisibleKeys }
            .mapNotNull { byKey[it] }
            .take(MAX_ANCHORED_APPS)
            .toList()
        val anchoredSet = anchoredVisible.mapTo(HashSet()) { it.componentKey }

        if (sortMode == HomeAppsSortMode.RECENT_USAGE || sortMode == HomeAppsSortMode.FRECENCY) {
            val pinnedAnchorVisible = anchoredVisible.filter { it.componentKey in pinnedRank }
            val pinnedAnchorSet = pinnedAnchorVisible.mapTo(HashSet()) { it.componentKey }
            val dynamicPart = pinnedVisible
                .filter { it.componentKey !in pinnedAnchorSet }
                .sortedWith(
                    if (sortMode == HomeAppsSortMode.FRECENCY) {
                        frecencyComparator(
                            appLastUsedMs = appLastUsedMs,
                            appLaunchCounts = appLaunchCounts,
                            systemLastUsedByPackage = systemLastUsedByPackage,
                            recentRank = recentRank,
                            fallbackRank = pinnedRank,
                            nowMs = nowMs
                        )
                    } else {
                        usageComparator(
                            appLastUsedMs = appLastUsedMs,
                            systemLastUsedByPackage = systemLastUsedByPackage,
                            recentRank = recentRank,
                            fallbackRank = pinnedRank
                        )
                    }
                )
            return pinnedAnchorVisible + dynamicPart
        }

        // HomeAppsSortMode.ALL_RECENT:
        // Anchored apps stay locked at slots 1..4; recently used visible apps fill right after.
        val visibleApps = allApps.filter { it.componentKey !in invisibleKeys && it.componentKey !in anchoredSet }
        val usedApps = visibleApps.filter { app ->
            effectiveLastUsedMs(app, appLastUsedMs, systemLastUsedByPackage) > 0L ||
                app.componentKey in recentRank
        }
        val combined = LinkedHashMap<String, AppEntry>(usedApps.size + pinnedVisible.size)
        usedApps.forEach { combined[it.componentKey] = it }
        pinnedVisible.forEach {
            if (it.componentKey !in anchoredSet) combined.putIfAbsent(it.componentKey, it)
        }

        val sortedDynamic = combined.values.sortedWith(
            usageComparator(
                appLastUsedMs = appLastUsedMs,
                systemLastUsedByPackage = systemLastUsedByPackage,
                recentRank = recentRank,
                fallbackRank = pinnedRank
            )
        )
        return (anchoredVisible + sortedDynamic).take(maxCount.coerceAtLeast(1))
    }

    fun orderFolderApps(
        folderKeys: List<String>,
        appsByKey: Map<String, AppEntry>,
        invisibleKeys: Set<String>,
        sortMode: HomeAppsSortMode,
        appLastUsedMs: Map<String, Long>,
        recentAppKeys: List<String> = emptyList(),
        systemLastUsedByPackage: Map<String, Long> = emptyMap(),
        appLaunchCounts: Map<String, Int> = emptyMap(),
        nowMs: Long = System.currentTimeMillis()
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
            if (sortMode == HomeAppsSortMode.FRECENCY) {
                frecencyComparator(
                    appLastUsedMs = appLastUsedMs,
                    appLaunchCounts = appLaunchCounts,
                    systemLastUsedByPackage = systemLastUsedByPackage,
                    recentRank = recentRank,
                    fallbackRank = originalRank,
                    nowMs = nowMs
                )
            } else {
                usageComparator(
                    appLastUsedMs = appLastUsedMs,
                    systemLastUsedByPackage = systemLastUsedByPackage,
                    recentRank = recentRank,
                    fallbackRank = originalRank
                )
            }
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

    private fun frecencyComparator(
        appLastUsedMs: Map<String, Long>,
        appLaunchCounts: Map<String, Int>,
        systemLastUsedByPackage: Map<String, Long>,
        recentRank: Map<String, Int>,
        fallbackRank: Map<String, Int>,
        nowMs: Long
    ): Comparator<AppEntry> = Comparator { a, b ->
        val sA = frecencyScore(a, appLastUsedMs, appLaunchCounts, systemLastUsedByPackage, nowMs)
        val sB = frecencyScore(b, appLastUsedMs, appLaunchCounts, systemLastUsedByPackage, nowMs)
        if (kotlin.math.abs(sA - sB) > 1e-6) return@Comparator sB.compareTo(sA)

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
