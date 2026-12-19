package dev.moonmark.launcher

import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.model.AiProviderId
import dev.moonmark.launcher.model.AiQuotaCodec
import dev.moonmark.launcher.model.AiQuotaDefaults
import dev.moonmark.launcher.model.AiQuotaHint
import dev.moonmark.launcher.model.AiQuotaLogic
import dev.moonmark.launcher.model.AiServiceConfig
import dev.moonmark.launcher.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class AiQuotaLogicTest {

    @Test
    fun nextRenewalCalculatesDaysAndRollsOverShortMonthsCleanly() {
        val today = LocalDate.of(2026, 2, 10)
        // Day 20 in Feb -> 10 days left
        val (d1, date1) = AiQuotaLogic.nextRenewal(20, today)
        assertEquals(10, d1)
        assertEquals(LocalDate.of(2026, 2, 20), date1)

        // Day 31 in non-leap Feb -> clamps to Feb 28 (18 days left)
        val (d2, date2) = AiQuotaLogic.nextRenewal(31, today)
        assertEquals(18, d2)
        assertEquals(LocalDate.of(2026, 2, 28), date2)

        // Day 5 already passed -> automatically rolls over to March 5
        val (d3, date3) = AiQuotaLogic.nextRenewal(5, today)
        assertEquals(23, d3)
        assertEquals(LocalDate.of(2026, 3, 5), date3)
    }

    @Test
    fun usageStatsAutoEstimatesQuotaAndManualResetsWhenExpired() {
        val nowMs = 1_700_000_000_000L
        val today = LocalDate.of(2026, 12, 14)
        val cfg = AiServiceConfig(
            provider = AiProviderId.CLAUDE,
            planLabel = "PRO",
            renewalDayOfMonth = 28,
            windowHours = 5,
            estimatedActiveMinutesCap = 50,
            manualRemainingPercent = null,
            windowResetAtMs = 0L
        )

        // 25 active minutes out of 50 min cap -> 50% remaining with AUTO source & 5h reset timer
        val autoStatus = AiQuotaLogic.computeStatus(
            config = cfg,
            activeMinutesInWindow = 25,
            firstActiveTimestampMs = nowMs - 60 * 60_000L, // started 1h ago -> 4h left
            notifHint = null,
            syncedHint = null,
            nowMs = nowMs,
            today = today,
            appInstalled = true
        )
        assertEquals(50, autoStatus.remainingPercent)
        assertEquals("AUTO", autoStatus.sourceBadge)
        assertEquals("4H00", autoStatus.resetsInLabel)
        assertEquals(14, autoStatus.daysUntilRenewal)

        // Expired manual override auto-resets back to 100%
        val expiredManual = cfg.copy(manualRemainingPercent = 10, windowResetAtMs = nowMs - 1_000L)
        val resetStatus = AiQuotaLogic.computeStatus(
            config = expiredManual,
            activeMinutesInWindow = 0,
            firstActiveTimestampMs = 0L,
            notifHint = null,
            syncedHint = null,
            nowMs = nowMs,
            today = today,
            appInstalled = true
        )
        assertEquals(100, resetStatus.remainingPercent)
        assertEquals("FULL", resetStatus.resetsInLabel)

        // Live sync hint takes highest precedence
        val syncStatus = AiQuotaLogic.computeStatus(
            config = cfg,
            activeMinutesInWindow = 25,
            firstActiveTimestampMs = nowMs - 60_000L,
            notifHint = null,
            syncedHint = AiQuotaHint(remainingPercent = 74, resetAtMs = nowMs + 90 * 60_000L, planLabel = "MAX"),
            nowMs = nowMs,
            today = today,
            appInstalled = true
        )
        assertEquals(74, syncStatus.remainingPercent)
        assertEquals("SYNC", syncStatus.sourceBadge)
        assertEquals("MAX", syncStatus.config.planLabel)
        assertEquals("1H30", syncStatus.resetsInLabel)
    }

    @Test
    fun notificationParserDetectsLimitAndPercentageHints() {
        val nowMs = 1_700_000_000_000L

        val hit = AiQuotaLogic.parseNotificationQuotaHint(
            packageName = "com.anthropic.claude",
            title = "Claude",
            text = "Message limit reached. Resets in 3h 20m.",
            nowMs = nowMs
        )
        assertNotNull(hit)
        assertEquals(AiProviderId.CLAUDE, hit!!.first)
        assertEquals(0, hit.second.remainingPercent)
        assertEquals(nowMs + 200L * 60_000L, hit.second.resetAtMs)

        val used = AiQuotaLogic.parseNotificationQuotaHint(
            packageName = "com.openai.chatgpt",
            title = "ChatGPT Usage",
            text = "You have used 80% of your quota",
            nowMs = nowMs
        )
        assertNotNull(used)
        assertEquals(AiProviderId.CHATGPT, used!!.first)
        assertEquals(20, used.second.remainingPercent)

        val unrelated = AiQuotaLogic.parseNotificationQuotaHint(
            packageName = "com.anthropic.claude",
            title = "Claude",
            text = "Your response is ready!",
            nowMs = nowMs
        )
        assertNull(unrelated)
    }

    @Test
    fun syncJsonParserAndBackupCodecRoundTripAllFourProviders() {
        val nowMs = 1_700_000_000_000L
        val json = """
            {
              "claude": { "remaining": 68, "plan": "MAX", "resetMinutes": 180, "renewalDay": 14 },
              "chatgpt": { "remaining": 82, "plan": "PLUS" },
              "antigravity": { "remaining": 55, "resetMinutes": 240, "plan": "PRO" },
              "grok": { "remaining": 90, "plan": "SUPER" }
            }
        """.trimIndent()
        val parsed = AiQuotaLogic.parseSyncJson(json, nowMs)
        assertEquals(4, parsed.size)
        assertEquals(68, parsed[AiProviderId.CLAUDE]?.remainingPercent)
        assertEquals("MAX", parsed[AiProviderId.CLAUDE]?.planLabel)
        assertEquals(14, parsed[AiProviderId.CLAUDE]?.renewalDay)
        assertEquals(55, parsed[AiProviderId.ANTIGRAVITY]?.remainingPercent)
        assertEquals(90, parsed[AiProviderId.GROK]?.remainingPercent)

        val customServices = listOf(
            AiServiceConfig(AiProviderId.CLAUDE, "MAX", 14, 5, 60, 72, nowMs + 3_600_000L),
            AiServiceConfig(AiProviderId.CHATGPT, "PLUS", 3, 3, 45, null, 0L),
            AiServiceConfig(AiProviderId.ANTIGRAVITY, "ULTRA", 22, 168, 90, 40, nowMs + 7_200_000L),
            AiServiceConfig(AiProviderId.GROK, "SUPER", 9, 2, 35, 85, nowMs + 1_800_000L)
        )
        val encoded = AiQuotaCodec.encode(customServices)
        assertEquals(customServices, AiQuotaCodec.decode(encoded))

        val settings = LauncherSettings(
            aiServices = customServices,
            aiQuotaSyncUrl = "https://quota.example.com/quota.json"
        )
        val backupJson = LauncherBackupCodec.exportToJson(settings)
        val restored = LauncherBackupCodec.importFromJson(backupJson).getOrThrow()
        assertEquals(customServices, restored.aiServices)
        assertEquals("https://quota.example.com/quota.json", restored.aiQuotaSyncUrl)
        assertEquals(4, AiQuotaDefaults.defaultServices().size)
    }
}
