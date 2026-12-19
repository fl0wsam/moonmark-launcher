package dev.moonmark.launcher.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

enum class AiProviderId(
    val displayName: String,
    val shortCode: String,
    val defaultPlan: String,
    val packageName: String,
    val usageWebUrl: String,
    val defaultWindowHours: Int,
    val defaultActiveMinutesCap: Int
) {
    CLAUDE(
        displayName = "CLAUDE",
        shortCode = "CLD",
        defaultPlan = "PRO",
        packageName = "com.anthropic.claude",
        usageWebUrl = "https://claude.ai/settings/usage",
        defaultWindowHours = 5,
        defaultActiveMinutesCap = 45
    ),
    CHATGPT(
        displayName = "CHATGPT",
        shortCode = "GPT",
        defaultPlan = "PLUS",
        packageName = "com.openai.chatgpt",
        usageWebUrl = "https://chatgpt.com/#settings/Subscription",
        defaultWindowHours = 3,
        defaultActiveMinutesCap = 45
    ),
    ANTIGRAVITY(
        displayName = "ANTIGRAVITY",
        shortCode = "AGY",
        defaultPlan = "PRO",
        packageName = "",
        usageWebUrl = "https://antigravity.google",
        defaultWindowHours = 5,
        defaultActiveMinutesCap = 60
    ),
    GROK(
        displayName = "GROK",
        shortCode = "GRK",
        defaultPlan = "SUPER",
        packageName = "ai.x.grok",
        usageWebUrl = "https://grok.com",
        defaultWindowHours = 2,
        defaultActiveMinutesCap = 35
    );

    companion object {
        fun fromPackageOrNull(pkg: String?): AiProviderId? {
            if (pkg.isNullOrBlank()) return null
            return entries.firstOrNull { it.packageName.isNotEmpty() && it.packageName.equals(pkg, ignoreCase = true) }
        }

        fun fromKeyOrNull(raw: String?): AiProviderId? {
            if (raw.isNullOrBlank()) return null
            val norm = raw.trim().lowercase(Locale.US)
            return entries.firstOrNull {
                it.name.lowercase(Locale.US) == norm ||
                    it.shortCode.lowercase(Locale.US) == norm ||
                    it.displayName.lowercase(Locale.US) == norm
            }
        }
    }
}

@Immutable
data class AiServiceConfig(
    val provider: AiProviderId,
    val planLabel: String = provider.defaultPlan,
    val renewalDayOfMonth: Int = 1,
    val windowHours: Int = provider.defaultWindowHours,
    val estimatedActiveMinutesCap: Int = provider.defaultActiveMinutesCap,
    val manualRemainingPercent: Int? = null,
    val windowResetAtMs: Long = 0L
)

@Immutable
data class AiQuotaHint(
    val remainingPercent: Int,
    val resetAtMs: Long,
    val planLabel: String? = null,
    val renewalDay: Int? = null,
    val updatedAtMs: Long = 0L
)

@Immutable
data class AiServiceRuntimeStatus(
    val config: AiServiceConfig,
    val daysUntilRenewal: Int,
    val renewalProgress: Float,
    val nextRenewalShortDate: String,
    val remainingPercent: Int,
    val resetsInLabel: String,
    val sourceBadge: String,
    val activeMinutesInWindow: Int,
    val appInstalled: Boolean
)

@Immutable
data class AiQuotaSnapshot(
    val services: List<AiServiceRuntimeStatus> = emptyList(),
    val hasUsageAccess: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val syncError: String? = null
)

object AiQuotaDefaults {
    val planCycleOptions: List<String> = listOf("PRO", "PLUS", "MAX", "SUPER", "ULTRA", "FREE")
    val windowHourOptions: List<Int> = listOf(2, 3, 5, 24, 168)

    fun defaultServices(): List<AiServiceConfig> = listOf(
        AiServiceConfig(AiProviderId.CLAUDE, planLabel = "PRO", renewalDayOfMonth = 1, windowHours = 5),
        AiServiceConfig(AiProviderId.CHATGPT, planLabel = "PLUS", renewalDayOfMonth = 10, windowHours = 3),
        AiServiceConfig(AiProviderId.ANTIGRAVITY, planLabel = "PRO", renewalDayOfMonth = 15, windowHours = 5),
        AiServiceConfig(AiProviderId.GROK, planLabel = "SUPER", renewalDayOfMonth = 20, windowHours = 2)
    )
}

/**
 * Pure-Kotlin logic for automatic subscription renewal rollover, rolling usage-window
 * estimation from Android UsageStats foreground sessions, passive notification hints,
 * and optional self-hosted JSON sync parsing.
 */
object AiQuotaLogic {

    private val SHORT_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM", Locale.US)

    /**
     * Computes days remaining until the next monthly renewal day (clamped to valid month length)
     * and the exact next renewal [LocalDate]. Automatically rolls over to next month after renewal passes.
     */
    fun nextRenewal(renewalDayOfMonth: Int, today: LocalDate): Pair<Int, LocalDate> {
        val clampedDay = renewalDayOfMonth.coerceIn(1, 31)
        val thisYm = YearMonth.of(today.year, today.month)
        val candidateThisMonth = thisYm.atDay(clampedDay.coerceAtMost(thisYm.lengthOfMonth()))
        val nextDate = if (!candidateThisMonth.isBefore(today)) {
            candidateThisMonth
        } else {
            val nextYm = thisYm.plusMonths(1)
            nextYm.atDay(clampedDay.coerceAtMost(nextYm.lengthOfMonth()))
        }
        val days = ChronoUnit.DAYS.between(today, nextDate).toInt().coerceAtLeast(0)
        return days to nextDate
    }

    fun formatWindowLabel(windowHours: Int): String = when {
        windowHours >= 168 -> "7D"
        windowHours >= 24 -> "${windowHours / 24}D"
        else -> "${windowHours}H"
    }

    fun formatRemainingReset(resetAtMs: Long, nowMs: Long): String {
        val remMs = resetAtMs - nowMs
        if (remMs <= 0L) return "FULL"
        val totalMins = ((remMs + 59_999L) / 60_000L).toInt()
        val days = totalMins / (24 * 60)
        val hours = (totalMins % (24 * 60)) / 60
        val mins = totalMins % 60
        return when {
            days > 0 -> "${days}D${hours}H"
            hours > 0 -> "${hours}H%02d".format(Locale.US, mins)
            else -> "${mins}M"
        }
    }

    fun computeStatus(
        config: AiServiceConfig,
        activeMinutesInWindow: Int,
        firstActiveTimestampMs: Long,
        notifHint: AiQuotaHint?,
        syncedHint: AiQuotaHint?,
        nowMs: Long,
        today: LocalDate,
        appInstalled: Boolean
    ): AiServiceRuntimeStatus {
        val (daysLeft, nextDate) = nextRenewal(config.renewalDayOfMonth, today)
        val renewalProgress = (daysLeft / 30f).coerceIn(0f, 1f)
        val windowDurationMs = config.windowHours.coerceAtLeast(1) * 3_600_000L

        val effectivePlan = syncedHint?.planLabel?.takeIf { it.isNotBlank() } ?: config.planLabel
        val effectiveRenewalDay = syncedHint?.renewalDay?.coerceIn(1, 31) ?: config.renewalDayOfMonth
        val (resolvedDays, resolvedDate) = if (effectiveRenewalDay != config.renewalDayOfMonth) {
            nextRenewal(effectiveRenewalDay, today)
        } else {
            daysLeft to nextDate
        }

        // Priority order for remaining quota:
        // 1. Live remote JSON sync hint (if still active / recent)
        // 2. Active passive Notification limit hint (if reset window hasn't expired)
        // 3. User manual override (if reset window hasn't expired — auto-resets to 100% once expired!)
        // 4. Automatic UsageStats estimation from active foreground sessions inside the rolling window
        val syncedValid = syncedHint != null && (syncedHint.resetAtMs == 0L || syncedHint.resetAtMs > nowMs)
        val notifValid = notifHint != null && (notifHint.resetAtMs == 0L || notifHint.resetAtMs > nowMs)
        val manualValid = config.manualRemainingPercent != null &&
            (config.windowResetAtMs == 0L || config.windowResetAtMs > nowMs)

        val remainingPct: Int
        val resetAt: Long
        val source: String

        when {
            syncedValid -> {
                remainingPct = syncedHint!!.remainingPercent.coerceIn(0, 100)
                resetAt = syncedHint.resetAtMs
                source = "SYNC"
            }

            notifValid -> {
                remainingPct = notifHint!!.remainingPercent.coerceIn(0, 100)
                resetAt = notifHint.resetAtMs
                source = "NOTIF"
            }

            manualValid -> {
                remainingPct = config.manualRemainingPercent!!.coerceIn(0, 100)
                resetAt = config.windowResetAtMs
                source = "SET"
            }

            activeMinutesInWindow > 0 -> {
                val cap = config.estimatedActiveMinutesCap.coerceAtLeast(10)
                val usedFraction = (activeMinutesInWindow.toFloat() / cap.toFloat()).coerceIn(0f, 1f)
                remainingPct = ((1f - usedFraction) * 100f).roundToInt().coerceIn(0, 100)
                resetAt = if (firstActiveTimestampMs > 0L) {
                    firstActiveTimestampMs + windowDurationMs
                } else {
                    nowMs + windowDurationMs
                }
                source = "AUTO"
            }

            else -> {
                remainingPct = 100
                resetAt = 0L
                source = if (appInstalled) "AUTO" else "IDLE"
            }
        }

        val resetLabel = if (remainingPct >= 100 && resetAt <= nowMs) {
            "FULL"
        } else if (resetAt > nowMs) {
            formatRemainingReset(resetAt, nowMs)
        } else {
            formatWindowLabel(config.windowHours)
        }

        return AiServiceRuntimeStatus(
            config = config.copy(planLabel = effectivePlan, renewalDayOfMonth = effectiveRenewalDay),
            daysUntilRenewal = resolvedDays,
            renewalProgress = (resolvedDays / 30f).coerceIn(0f, 1f),
            nextRenewalShortDate = resolvedDate.format(SHORT_DATE_FMT).uppercase(Locale.US),
            remainingPercent = remainingPct,
            resetsInLabel = resetLabel,
            sourceBadge = source,
            activeMinutesInWindow = activeMinutesInWindow,
            appInstalled = appInstalled
        )
    }

    /**
     * Passively inspects an Android notification from Claude, ChatGPT, or Grok for rate-limit
     * or remaining quota hints (e.g. "Message limit reached — resets in 3h 20m" or "15% remaining").
     */
    fun parseNotificationQuotaHint(
        packageName: String,
        title: String,
        text: String,
        nowMs: Long
    ): Pair<AiProviderId, AiQuotaHint>? {
        val provider = AiProviderId.fromPackageOrNull(packageName) ?: return null
        val combined = "$title $text".lowercase(Locale.US)
        val hasQuotaKeyword = listOf(
            "limit", "quota", "usage", "remaining", "messages left", "rate limit", "resets"
        ).any { combined.contains(it) }
        if (!hasQuotaKeyword) return null

        val percentRegex = Regex("""(\d{1,3})\s*%""")
        val pctMatch = percentRegex.find(combined)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val isLimitReached = combined.contains("reached") || combined.contains("limit hit") ||
            combined.contains("out of") || combined.contains("0 messages")

        val remainingPct = when {
            isLimitReached -> 0
            pctMatch != null && (combined.contains("used") || combined.contains("consumed")) -> {
                (100 - pctMatch).coerceIn(0, 100)
            }
            pctMatch != null -> pctMatch.coerceIn(0, 100)
            else -> return null
        }

        // Try to parse "in Xh Ym" or "in X hours" or "in X min"
        val hoursMatch = Regex("""(\d{1,2})\s*(?:h|hr|hrs|hour|hours)\b""").find(combined)
            ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val minsMatch = Regex("""(\d{1,2})\s*(?:m|min|mins|minute|minutes)\b""").find(combined)
            ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        val durationMs = if (hoursMatch > 0 || minsMatch > 0) {
            (hoursMatch * 60L + minsMatch) * 60_000L
        } else {
            provider.defaultWindowHours * 3_600_000L
        }

        return provider to AiQuotaHint(
            remainingPercent = remainingPct,
            resetAtMs = nowMs + durationMs,
            updatedAtMs = nowMs
        )
    }

    /**
     * Pure-Kotlin dependency-free parser for an optional personal JSON sync endpoint.
     * Example payload:
     * {
     *   "claude": { "remaining": 74, "plan": "PRO", "resetMinutes": 140, "renewalDay": 14 },
     *   "chatgpt": { "remaining": 88, "plan": "PLUS" },
     *   "antigravity": { "remaining": 62, "resetMinutes": 210 },
     *   "grok": { "remaining": 95 }
     * }
     */
    fun parseSyncJson(rawJson: String, nowMs: Long): Map<AiProviderId, AiQuotaHint> {
        val root = runCatching { SimpleJson.parseObject(rawJson) }.getOrNull() ?: return emptyMap()
        val out = LinkedHashMap<AiProviderId, AiQuotaHint>()

        for ((rawKey, rawVal) in root) {
            val provider = AiProviderId.fromKeyOrNull(rawKey) ?: continue
            val body = rawVal as? Map<*, *> ?: continue
            val normalized = LinkedHashMap<String, Any?>()
            for ((k, v) in body) {
                if (k is String) normalized[k.lowercase(Locale.US)] = v
            }
            val remainingNum = (normalized["remaining"] ?: normalized["remainingpercent"] ?: normalized["percent"]) as? Number
                ?: continue
            val remaining = remainingNum.toDouble().let { if (it.isFinite()) it.toInt() else continue }
            val resetMins = ((normalized["resetminutes"] ?: normalized["resetinminutes"]) as? Number)?.toInt() ?: 0
            val renewalDay = (normalized["renewalday"] as? Number)?.toInt()
            val plan = (normalized["plan"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.US)?.take(8)

            out[provider] = AiQuotaHint(
                remainingPercent = remaining.coerceIn(0, 100),
                resetAtMs = if (resetMins > 0) nowMs + resetMins * 60_000L else 0L,
                planLabel = plan,
                renewalDay = renewalDay?.coerceIn(1, 31),
                updatedAtMs = nowMs
            )
        }
        return out
    }
}

/**
 * Pure-Kotlin tab/newline codec for persisting [AiServiceConfig] entries in DataStore and JSON backups.
 */
object AiQuotaCodec {
    private const val FIELD_SEP = '\t'
    private const val RECORD_SEP = '\n'

    fun encode(items: List<AiServiceConfig>): String {
        if (items.isEmpty()) return ""
        return items.joinToString(RECORD_SEP.toString()) { item ->
            val manualStr = item.manualRemainingPercent?.toString() ?: ""
            listOf(
                item.provider.name,
                CodecText.escape(item.planLabel.trim()).ifBlank { item.provider.defaultPlan },
                item.renewalDayOfMonth.coerceIn(1, 31).toString(),
                item.windowHours.coerceIn(1, 168).toString(),
                item.estimatedActiveMinutesCap.coerceIn(10, 300).toString(),
                manualStr,
                item.windowResetAtMs.toString()
            ).joinToString(FIELD_SEP.toString())
        }
    }

    fun decode(raw: String): List<AiServiceConfig> {
        val defaultsByProvider = AiQuotaDefaults.defaultServices().associateBy { it.provider }
        if (raw.isBlank()) return AiQuotaDefaults.defaultServices()

        val parsed = LinkedHashMap<AiProviderId, AiServiceConfig>()
        CodecText.splitLines(raw).forEach { line ->
            val parts = line.split(FIELD_SEP)
            if (parts.size < 7) return@forEach
            val provider = runCatching { AiProviderId.valueOf(parts[0]) }.getOrNull() ?: return@forEach
            val def = defaultsByProvider.getValue(provider)
            parsed[provider] = AiServiceConfig(
                provider = provider,
                planLabel = CodecText.unescape(parts[1]).ifBlank { def.planLabel },
                renewalDayOfMonth = parts[2].toIntOrNull()?.coerceIn(1, 31) ?: def.renewalDayOfMonth,
                windowHours = parts[3].toIntOrNull()?.coerceIn(1, 168) ?: def.windowHours,
                estimatedActiveMinutesCap = parts[4].toIntOrNull()?.coerceIn(10, 300) ?: def.estimatedActiveMinutesCap,
                manualRemainingPercent = parts[5].toIntOrNull()?.coerceIn(0, 100),
                windowResetAtMs = parts[6].toLongOrNull() ?: 0L
            )
        }

        // Always keep all 4 core providers in stable order
        return AiProviderId.entries.map { provider ->
            parsed[provider] ?: defaultsByProvider.getValue(provider)
        }
    }
}
