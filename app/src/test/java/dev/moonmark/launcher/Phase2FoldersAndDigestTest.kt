package dev.moonmark.launcher

import dev.moonmark.launcher.domain.AppFilterLogic
import dev.moonmark.launcher.model.AppAliasCodec
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.EssentialsOrderLogic
import dev.moonmark.launcher.model.FolderGlyph
import dev.moonmark.launcher.model.HomeFolder
import dev.moonmark.launcher.model.HomeFolderCodec
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.service.NotificationDigestAggregator
import dev.moonmark.launcher.service.RawNotificationRecord
import org.junit.Assert.assertEquals
import org.junit.Test

class Phase2FoldersAndDigestTest {

    @Test
    fun homeFolderCodecRoundTripsAllFieldsAndSpecialChars() {
        val original = listOf(
            HomeFolder(
                id = "f-1",
                title = "COMM | CHAT",
                glyph = FolderGlyph.COMM,
                componentKeys = listOf("com.msg/.Main", "com.dialer/.Phone"),
                isEnlarged = true
            ),
            HomeFolder(
                id = "f-2",
                title = "WORK\\TOOLS",
                glyph = FolderGlyph.WORK,
                componentKeys = listOf("com.cal/.Main"),
                isEnlarged = false
            )
        )
        val decoded = HomeFolderCodec.decode(HomeFolderCodec.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun aliasCodecAndAliasSearchWorkTogether() {
        val aliases = mapOf(
            "com.whatsapp/.Main" to "CHAT",
            "com.android.chrome/.Main" to "WEB"
        )
        assertEquals(aliases, AppAliasCodec.decode(AppAliasCodec.encode(aliases)))

        val apps = listOf(
            AppEntry("com.whatsapp", ".Main", "WhatsApp"),
            AppEntry("com.android.chrome", ".Main", "Chrome"),
            AppEntry("com.android.camera", ".Cam", "Camera")
        )

        // Searching by alias matches top-ranked
        val byAlias = AppFilterLogic.filterAndRank(apps, "chat", emptySet(), aliases)
        assertEquals(listOf("WhatsApp"), byAlias.map { it.label })

        // Searching by original label still works even when aliased
        val byOriginal = AppFilterLogic.filterAndRank(apps, "whats", emptySet(), aliases)
        assertEquals(listOf("WhatsApp"), byOriginal.map { it.label })

        // Section grouping follows effective display alias ("WEB" -> W)
        val sorted = AppFilterLogic.filterAndRank(apps, "", emptySet(), aliases)
        val sections = AppFilterLogic.groupBySection(sorted, aliases)
        assertEquals(listOf('C', 'W'), sections.map { it.letter })
    }

    @Test
    fun essentialsCapExpandsTo32WhenWidgetBayDisabled() {
        assertEquals(20, LauncherSettings(showWidgetBay = true).maxPinnedEssentials)
        assertEquals(32, LauncherSettings(showWidgetBay = false).maxPinnedEssentials)
    }

    @Test
    fun essentialsReorderMovesAndClampsAtBounds() {
        val start = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), EssentialsOrderLogic.moveItem(start, "b", -1))
        assertEquals(listOf("a", "b", "c"), EssentialsOrderLogic.moveItem(start, "a", -1))
        assertEquals(listOf("a", "c", "b"), EssentialsOrderLogic.moveItem(start, "b", 1))
        assertEquals(listOf("a", "b", "c"), EssentialsOrderLogic.moveItem(start, "c", 1))
    }

    @Test
    fun notificationAggregatorFiltersOngoingSummariesAndSelf() {
        val records = listOf(
            RawNotificationRecord("dev.moonmark.launcher", "MOONMARK", "Self", "", false, false, 900L),
            RawNotificationRecord("com.music", "Music", "Playing", "Track", true, false, 800L),
            RawNotificationRecord("com.msg", "Messages", "2 messages", "", false, true, 700L),
            RawNotificationRecord("com.msg", "Messages", "Ali", "Hey!", false, false, 500L),
            RawNotificationRecord("com.msg", "Messages", "Sara", "Are you free?", false, false, 600L),
            RawNotificationRecord("com.mail", "Mail", "Invoice", "Attached", false, false, 400L)
        )
        val digest = NotificationDigestAggregator.aggregate(
            records = records,
            excludedPackage = "dev.moonmark.launcher",
            isConnected = true
        )
        assertEquals(3, digest.totalUnread)
        assertEquals(mapOf("com.msg" to 2, "com.mail" to 1), digest.countsByPackage)
        assertEquals(listOf("com.msg", "com.mail"), digest.summaries.map { it.packageName })
        assertEquals("Sara", digest.summaries.first().latestTitle)
    }
}
