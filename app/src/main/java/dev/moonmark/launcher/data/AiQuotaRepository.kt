package dev.moonmark.launcher.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import dev.moonmark.launcher.model.AiProviderId
import dev.moonmark.launcher.model.AiQuotaHint
import dev.moonmark.launcher.model.AiQuotaLogic
import dev.moonmark.launcher.model.AiQuotaSnapshot
import dev.moonmark.launcher.model.AiServiceConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class WindowUsageStats(
    val activeMinutes: Int,
    val firstEventTimestampMs: Long
)

class AiQuotaRepository(
    private val context: Context,
    private val healthUsageRepo: HealthAndUsageRepository
) {
    private val syncMutex = Mutex()
    private var lastSyncedUrl: String = ""
    private var lastSyncedHints: Map<AiProviderId, AiQuotaHint> = emptyMap()
    private var lastSyncedAtMs: Long = 0L

    suspend fun evaluateSnapshot(
        configs: List<AiServiceConfig>,
        notifHints: Map<AiProviderId, AiQuotaHint>,
        syncUrl: String,
        hasNotificationAccess: Boolean,
        forceRemoteSync: Boolean
    ): AiQuotaSnapshot = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val today = LocalDate.now()
        val hasUsage = healthUsageRepo.hasUsageStatsPermission()
        var syncError: String? = null

        val cleanUrl = syncUrl.trim()
        val fifteenMinMs = 15L * 60L * 1000L
        val (syncedHints, syncedAt) = syncMutex.withLock {
            if (cleanUrl.isEmpty()) {
                lastSyncedUrl = ""
                lastSyncedHints = emptyMap()
                lastSyncedAtMs = 0L
            } else if (!SafeHttp.isValidHttpsUrl(cleanUrl)) {
                if (lastSyncedUrl != cleanUrl) {
                    lastSyncedUrl = cleanUrl
                    lastSyncedHints = emptyMap()
                    lastSyncedAtMs = 0L
                }
                syncError = "HTTPS REQUIRED"
            } else {
                val urlChanged = cleanUrl != lastSyncedUrl
                if (urlChanged) {
                    lastSyncedUrl = cleanUrl
                    lastSyncedHints = emptyMap()
                    lastSyncedAtMs = 0L
                }
                val stale = (nowMs - lastSyncedAtMs) >= fifteenMinMs
                if (forceRemoteSync || stale) {
                    fetchRemoteSyncJson(cleanUrl, nowMs).onSuccess { parsed ->
                        lastSyncedHints = parsed
                        lastSyncedAtMs = nowMs
                    }.onFailure {
                        syncError = "SYNC OFFLINE"
                    }
                }
            }
            lastSyncedHints to lastSyncedAtMs
        }

        val maxWindowHours = configs.maxOfOrNull { it.windowHours }?.coerceIn(1, 168) ?: 5
        val eventsByPkg = if (hasUsage) {
            queryProviderActiveSessions(nowMs - maxWindowHours * 3_600_000L, nowMs)
        } else {
            emptyMap()
        }

        val statuses = configs.map { cfg ->
            val pkg = cfg.provider.packageName
            val installed = isAppInstalled(pkg)
            val windowStartMs = nowMs - cfg.windowHours.coerceAtLeast(1) * 3_600_000L
            val windowUsage = if (pkg.isNotEmpty() && hasUsage) {
                summarizeSessionsWithinWindow(eventsByPkg[pkg].orEmpty(), windowStartMs, nowMs)
            } else {
                WindowUsageStats(activeMinutes = 0, firstEventTimestampMs = 0L)
            }

            AiQuotaLogic.computeStatus(
                config = cfg,
                activeMinutesInWindow = windowUsage.activeMinutes,
                firstActiveTimestampMs = windowUsage.firstEventTimestampMs,
                notifHint = notifHints[cfg.provider],
                syncedHint = syncedHints[cfg.provider],
                nowMs = nowMs,
                today = today,
                appInstalled = installed
            )
        }

        AiQuotaSnapshot(
            services = statuses,
            hasUsageAccess = hasUsage,
            hasNotificationAccess = hasNotificationAccess,
            isSyncing = false,
            lastSyncedAtMs = syncedAt,
            syncError = syncError
        )
    }

    fun openProviderAppOrWeb(provider: AiProviderId): Boolean {
        if (provider.packageName.isNotEmpty()) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(provider.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { context.startActivity(launchIntent); true }.getOrDefault(false)) {
                    return true
                }
            }
        }
        return openProviderWebUsage(provider)
    }

    fun openProviderWebUsage(provider: AiProviderId): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(provider.usageWebUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun isAppInstalled(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return runCatching {
            context.packageManager.getLaunchIntentForPackage(packageName) != null
        }.getOrDefault(false)
    }

    /**
     * Queries Android's official [UsageStatsManager.queryEvents] for foreground/background
     * intervals of installed AI mobile apps (Claude, ChatGPT, Grok).
     */
    private fun queryProviderActiveSessions(
        startMs: Long,
        endMs: Long
    ): Map<String, List<Pair<Long, Long>>> {
        val targetPkgs = AiProviderId.entries.mapNotNull { it.packageName.takeIf(String::isNotBlank) }.toSet()
        if (targetPkgs.isEmpty()) return emptyMap()

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyMap()

        val events = runCatching { usm.queryEvents(startMs, endMs) }.getOrNull() ?: return emptyMap()
        val event = UsageEvents.Event()
        val openStartByPkg = HashMap<String, Long>()
        val intervalsByPkg = HashMap<String, MutableList<Pair<Long, Long>>>()

        val resumeType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }
        val pauseType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_PAUSED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_BACKGROUND
        }

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg !in targetPkgs) continue

            when (event.eventType) {
                resumeType -> {
                    if (!openStartByPkg.containsKey(pkg)) {
                        openStartByPkg[pkg] = event.timeStamp
                    }
                }

                pauseType -> {
                    val began = openStartByPkg.remove(pkg)
                    if (began != null && event.timeStamp > began) {
                        intervalsByPkg.getOrPut(pkg) { mutableListOf() }.add(began to event.timeStamp)
                    }
                }
            }
        }

        // Close any still-active session cleanly at endMs
        openStartByPkg.forEach { (pkg, began) ->
            if (endMs > began) {
                intervalsByPkg.getOrPut(pkg) { mutableListOf() }.add(began to endMs)
            }
        }
        return intervalsByPkg
    }

    private fun summarizeSessionsWithinWindow(
        intervals: List<Pair<Long, Long>>,
        windowStartMs: Long,
        nowMs: Long
    ): WindowUsageStats {
        var totalMs = 0L
        var earliest = 0L
        for ((s, e) in intervals) {
            val clampedStart = s.coerceAtLeast(windowStartMs)
            val clampedEnd = e.coerceAtMost(nowMs)
            if (clampedEnd > clampedStart) {
                totalMs += (clampedEnd - clampedStart)
                if (earliest == 0L || clampedStart < earliest) {
                    earliest = clampedStart
                }
            }
        }
        val activeMins = (totalMs / 60_000L).toInt().coerceAtLeast(if (totalMs >= 15_000L) 1 else 0)
        return WindowUsageStats(activeMinutes = activeMins, firstEventTimestampMs = earliest)
    }

    private fun fetchRemoteSyncJson(urlStr: String, nowMs: Long): Result<Map<AiProviderId, AiQuotaHint>> =
        runCatching {
            val body = SafeHttp.getUtf8(
                urlStr = urlStr,
                connectTimeoutMs = 4_000,
                readTimeoutMs = 4_000,
                accept = "application/json",
                maxBytes = 256 * 1024
            )
            AiQuotaLogic.parseSyncJson(body, nowMs)
        }
}
