package dev.moonmark.launcher.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat
import dev.moonmark.launcher.model.AppUsageItem
import dev.moonmark.launcher.model.HealthUsageSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/**
 * Pure-JVM session-interval aggregator for Android UsageEvents so today's screen time is computed
 * strictly within [windowStartMs, windowEndMs] without INTERVAL_DAILY UTC bucket bleed-over.
 */
object UsageEventsAggregator {
    const val KIND_RESUMED = 1
    const val KIND_PAUSED = 2
    const val KIND_SCREEN_OFF = 3

    data class EventSample(
        val packageName: String,
        val timestampMs: Long,
        val kind: Int
    )

    fun aggregateForegroundMs(
        events: List<EventSample>,
        windowStartMs: Long,
        windowEndMs: Long,
        excludedPackage: String
    ): Map<String, Long> {
        if (windowEndMs <= windowStartMs) return emptyMap()
        val totals = LinkedHashMap<String, Long>()
        var activePkg: String? = null
        var activeStartMs = 0L

        fun closeActive(atMs: Long) {
            val pkg = activePkg ?: return
            val clampedEnd = atMs.coerceIn(windowStartMs, windowEndMs)
            val clampedStart = activeStartMs.coerceIn(windowStartMs, windowEndMs)
            if (pkg != excludedPackage && clampedEnd > clampedStart) {
                totals[pkg] = (totals[pkg] ?: 0L) + (clampedEnd - clampedStart)
            }
            activePkg = null
            activeStartMs = 0L
        }

        for (ev in events) {
            val ts = ev.timestampMs.coerceIn(windowStartMs, windowEndMs)
            when (ev.kind) {
                KIND_RESUMED -> {
                    if (activePkg != null && activePkg != ev.packageName) {
                        closeActive(ts)
                    }
                    if (activePkg == null) {
                        activePkg = ev.packageName
                        activeStartMs = ts
                    }
                }
                KIND_PAUSED -> {
                    if (activePkg == ev.packageName) {
                        closeActive(ts)
                    }
                }
                KIND_SCREEN_OFF -> {
                    closeActive(ts)
                }
            }
        }
        // Close any still-foreground app up to windowEndMs (capped at 4h to avoid orphaned events)
        if (activePkg != null && (windowEndMs - activeStartMs) in 1L..(4L * 3_600_000L)) {
            closeActive(windowEndMs)
        }
        return totals
    }
}

class HealthAndUsageRepository(
    private val context: Context,
    private val settingsRepo: SettingsRepository
) {

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    fun hasStepSensor(): Boolean {
        return sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    }

    fun hasActivityPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun observeStepsToday(): Flow<Int> = callbackFlow {
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sensor == null || !hasActivityPermission()) {
            trySend(0)
            awaitClose {}
            return@callbackFlow
        }

        // Cache today's step baseline in memory so DataStore is only written on day rollover or reboot
        var cachedDayIso: String? = null
        var cachedBaseline: Int = -1

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val raw = event?.values?.firstOrNull()?.toInt() ?: return
                val todayIso = LocalDate.now().toString()
                if (cachedDayIso == todayIso && cachedBaseline >= 0 && raw >= cachedBaseline) {
                    trySend((raw - cachedBaseline).coerceAtLeast(0))
                    return
                }
                launch(Dispatchers.IO) {
                    val baseline = settingsRepo.readOrUpdateStepBaseline(todayIso, raw)
                    cachedDayIso = todayIso
                    cachedBaseline = baseline
                    trySend((raw - baseline).coerceAtLeast(0))
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        // Batch hardware FIFO up to 5 seconds at NORMAL sampling rate to save battery
        sensorManager.registerListener(
            listener,
            sensor,
            SensorManager.SENSOR_DELAY_NORMAL,
            5_000_000
        )
        awaitClose {
            runCatching { sensorManager.unregisterListener(listener) }
        }
    }

    suspend fun loadUsageSnapshot(stepsToday: Int): HealthUsageSnapshot = withContext(Dispatchers.IO) {
        val usageGranted = hasUsageStatsPermission()
        val activityGranted = hasActivityPermission()
        val sensorPresent = hasStepSensor()

        if (!usageGranted) {
            return@withContext HealthUsageSnapshot(
                stepsToday = stepsToday,
                hasStepSensor = sensorPresent,
                hasActivityPermission = activityGranted,
                screenTimeMinutes = 0L,
                topApps = emptyList(),
                hasUsagePermission = false
            )
        }

        val usageManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        val startOfDayMs = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val nowMs = System.currentTimeMillis()

        val samples = ArrayList<UsageEventsAggregator.EventSample>(256)
        runCatching {
            val usageEvents = usageManager?.queryEvents(startOfDayMs, nowMs)
            if (usageEvents != null) {
                val event = UsageEvents.Event()
                while (usageEvents.hasNextEvent()) {
                    usageEvents.getNextEvent(event)
                    val kind = when (event.eventType) {
                        UsageEvents.Event.ACTIVITY_RESUMED -> UsageEventsAggregator.KIND_RESUMED
                        UsageEvents.Event.ACTIVITY_PAUSED,
                        UsageEvents.Event.ACTIVITY_STOPPED -> UsageEventsAggregator.KIND_PAUSED
                        UsageEvents.Event.SCREEN_NON_INTERACTIVE -> UsageEventsAggregator.KIND_SCREEN_OFF
                        else -> 0
                    }
                    if (kind != 0) {
                        samples.add(
                            UsageEventsAggregator.EventSample(
                                packageName = event.packageName.orEmpty(),
                                timestampMs = event.timeStamp,
                                kind = kind
                            )
                        )
                    }
                }
            }
        }

        val pm = context.packageManager
        val ownPkg = context.packageName
        val aggregated = UsageEventsAggregator.aggregateForegroundMs(
            events = samples,
            windowStartMs = startOfDayMs,
            windowEndMs = nowMs,
            excludedPackage = ownPkg
        )

        val totalMinutes = aggregated.values.sum() / 60_000L
        val top = aggregated.entries
            .sortedByDescending { it.value }
            .take(3)
            .mapNotNull { (pkg, ms) ->
                val mins = ms / 60_000L
                if (mins <= 0L) return@mapNotNull null
                val label = runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))
                AppUsageItem(packageName = pkg, label = label, minutes = mins)
            }

        val packageMinutesToday = aggregated.mapValues { (_, ms) -> ms / 60_000L }
            .filterValues { it > 0L }

        HealthUsageSnapshot(
            stepsToday = stepsToday,
            hasStepSensor = sensorPresent,
            hasActivityPermission = activityGranted,
            screenTimeMinutes = totalMinutes,
            topApps = top,
            packageMinutesToday = packageMinutesToday,
            hasUsagePermission = true
        )
    }

    /**
     * Queries Android's [UsageStatsManager] for the most recent foreground usage timestamp per
     * package when Usage Access has been granted. Returns an empty map with zero overhead otherwise.
     */
    suspend fun loadPackageLastUsedMs(lookbackDays: Long = 14L): Map<String, Long> =
        withContext(Dispatchers.IO) {
            if (!hasUsageStatsPermission()) return@withContext emptyMap()
            val usageManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext emptyMap()
            val nowMs = System.currentTimeMillis()
            val startMs = (nowMs - lookbackDays.coerceIn(1L, 30L) * 24L * 60L * 60L * 1000L)
                .coerceAtLeast(0L)
            val maxValidTs = nowMs + 60_000L
            val ownPkg = context.packageName
            val result = HashMap<String, Long>(64)
            runCatching {
                val stats = usageManager.queryUsageStats(
                    UsageStatsManager.INTERVAL_BEST,
                    startMs,
                    nowMs
                ).orEmpty()
                for (stat in stats) {
                    val pkg = stat.packageName ?: continue
                    if (pkg == ownPkg) continue
                    val rawTs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        maxOf(stat.lastTimeUsed, stat.lastTimeVisible)
                    } else {
                        stat.lastTimeUsed
                    }
                    if (rawTs <= 0L || rawTs > maxValidTs) continue
                    val prev = result[pkg] ?: 0L
                    if (rawTs > prev) {
                        result[pkg] = rawTs
                    }
                }
            }
            result
        }
}
