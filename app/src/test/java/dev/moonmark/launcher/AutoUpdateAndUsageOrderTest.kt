package dev.moonmark.launcher

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.data.SettingsRepository
import dev.moonmark.launcher.domain.GitHubUpdateLogic
import dev.moonmark.launcher.domain.HomeAppsOrderLogic
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.AppLastUsedCodec
import dev.moonmark.launcher.model.HomeAppsSortMode
import dev.moonmark.launcher.model.LauncherSettings
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AutoUpdateAndUsageOrderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // --- GitHub Auto-Update Logic ---

    @Test
    fun semVerComparisonHandlesMultiDigitAndPrereleaseCorrectly() {
        assertTrue(GitHubUpdateLogic.isRemoteVersionNewer("1.2.0", "v1.2.1"))
        assertTrue(GitHubUpdateLogic.isRemoteVersionNewer("1.2.0", "v1.10.0"))
        assertTrue(GitHubUpdateLogic.isRemoteVersionNewer("1.2.0-rc1", "v1.2.0"))
        assertTrue(GitHubUpdateLogic.isRemoteVersionNewer("1.2.0-beta.2", "v1.2.0-beta.10"))

        assertFalse(GitHubUpdateLogic.isRemoteVersionNewer("1.2.0", "v1.2.0"))
        assertFalse(GitHubUpdateLogic.isRemoteVersionNewer("1.2.0", "1.2"))
        assertFalse(GitHubUpdateLogic.isRemoteVersionNewer("1.3.0", "v1.2.9"))
        assertFalse(GitHubUpdateLogic.isRemoteVersionNewer("1.2.0", "v1.2.0-rc1"))
        assertFalse(GitHubUpdateLogic.isRemoteVersionNewer("1.2.0", ""))
    }

    @Test
    fun githubHostAllowlistAndRedirectValidationBlockUntrustedUrls() {
        assertTrue(GitHubUpdateLogic.isAllowedGitHubUrl(GitHubUpdateLogic.LATEST_RELEASE_API_URL))
        assertTrue(
            GitHubUpdateLogic.isAllowedGitHubUrl(
                "https://github.com/fl0wsam/moonmark-launcher/releases/download/v1.3.0/moonmark-launcher-v1.3.0.apk"
            )
        )
        assertTrue(
            GitHubUpdateLogic.isAllowedGitHubUrl(
                "https://objects.githubusercontent.com/github-production-release-asset-123/file.apk?X-Amz=1"
            )
        )
        assertTrue(
            GitHubUpdateLogic.isAllowedGitHubUrl(
                "https://release-assets.githubusercontent.com/assets/moonmark.apk"
            )
        )

        // Reject HTTP, spoofed suffix domains, userinfo, and third-party hosts
        assertFalse(GitHubUpdateLogic.isAllowedGitHubUrl("http://github.com/fl0wsam/moonmark-launcher"))
        assertFalse(GitHubUpdateLogic.isAllowedGitHubUrl("https://evilgithub.com/file.apk"))
        assertFalse(GitHubUpdateLogic.isAllowedGitHubUrl("https://github.com.evil.org/file.apk"))
        assertFalse(GitHubUpdateLogic.isAllowedGitHubUrl("https://user@github.com/file.apk"))
        assertFalse(GitHubUpdateLogic.isAllowedGitHubUrl("https://example.com/moonmark.apk"))

        assertNotNull(
            GitHubUpdateLogic.resolveSafeRedirectUrl(
                "https://github.com/fl0wsam/moonmark-launcher/releases/download/v1.3.0/app.apk",
                "https://objects.githubusercontent.com/blob/app.apk"
            )
        )
        assertNull(
            GitHubUpdateLogic.resolveSafeRedirectUrl(
                "https://github.com/fl0wsam/moonmark-launcher/releases/download/v1.3.0/app.apk",
                "https://evil.example.com/malware.apk"
            )
        )
        assertNull(
            GitHubUpdateLogic.resolveSafeRedirectUrl(
                "https://github.com/fl0wsam/moonmark-launcher/releases/download/v1.3.0/app.apk",
                "http://objects.githubusercontent.com/downgrade.apk"
            )
        )
    }

    @Test
    fun parseLatestReleaseSelectsReleaseApkExtractsSha256AndRejectsDraftOrPrerelease() {
        val sha = "a".repeat(64)
        val json = """
            {
              "tag_name": "v1.3.0",
              "name": "Moonmark v1.3.0",
              "body": "Auto-update & usage-ordered Home screen.",
              "html_url": "https://github.com/fl0wsam/moonmark-launcher/releases/tag/v1.3.0",
              "draft": false,
              "prerelease": false,
              "published_at": "2026-12-22T12:00:00Z",
              "assets": [
                {
                  "name": "moonmark-launcher-v1.3.0-debug.apk",
                  "browser_download_url": "https://github.com/fl0wsam/moonmark-launcher/releases/download/v1.3.0/moonmark-launcher-v1.3.0-debug.apk",
                  "size": 2500000
                },
                {
                  "name": "moonmark-launcher-v1.3.0.apk",
                  "browser_download_url": "https://github.com/fl0wsam/moonmark-launcher/releases/download/v1.3.0/moonmark-launcher-v1.3.0.apk",
                  "size": 1900000,
                  "digest": "sha256:$sha"
                },
                {
                  "name": "moonmark-launcher-v1.3.0.aab",
                  "browser_download_url": "https://github.com/fl0wsam/moonmark-launcher/releases/download/v1.3.0/moonmark-launcher-v1.3.0.aab",
                  "size": 2100000
                },
                {
                  "name": "SHA256SUMS.txt",
                  "browser_download_url": "https://github.com/fl0wsam/moonmark-launcher/releases/download/v1.3.0/SHA256SUMS.txt",
                  "size": 256
                }
              ]
            }
        """.trimIndent()

        val release = GitHubUpdateLogic.parseLatestReleaseJson(json)
        assertNotNull(release)
        assertEquals("v1.3.0", release!!.tagName)
        assertEquals("1.3.0", release.versionName)
        assertEquals("moonmark-launcher-v1.3.0.apk", release.apkAssetName)
        assertEquals(1_900_000L, release.apkSizeBytes)
        assertEquals(sha, release.expectedSha256)
        assertEquals(
            "https://github.com/fl0wsam/moonmark-launcher/releases/download/v1.3.0/SHA256SUMS.txt",
            release.checksumAssetUrl
        )

        val prereleaseJson = json.replace("\"prerelease\": false", "\"prerelease\": true")
        assertNull(GitHubUpdateLogic.parseLatestReleaseJson(prereleaseJson))

        val draftJson = json.replace("\"draft\": false", "\"draft\": true")
        assertNull(GitHubUpdateLogic.parseLatestReleaseJson(draftJson))
    }

    @Test
    fun parseSha256SumsSanitizeFilenameAndAutoCheckScheduleWork() {
        val hashApk = "0123456789abcdef".repeat(4)
        val hashAab = "fedcba9876543210".repeat(4)
        val sums = """
            $hashAab  moonmark-launcher-v1.3.0.aab
            ${hashApk.uppercase()}  ./moonmark-launcher-v1.3.0.apk
        """.trimIndent()

        assertEquals(hashApk, GitHubUpdateLogic.parseSha256ForAsset(sums, "moonmark-launcher-v1.3.0.apk"))
        assertNull(GitHubUpdateLogic.parseSha256ForAsset(sums, "other.apk"))

        assertEquals(
            "moonmark-launcher-v1.3.0.apk",
            GitHubUpdateLogic.sanitizeApkFileName("../../moonmark-launcher-v1.3.0.apk", "1.3.0")
        )
        assertEquals(
            "moonmark-launcher-1.3.0.apk",
            GitHubUpdateLogic.sanitizeApkFileName("bad-file.txt", "v1.3.0")
        )

        val interval = GitHubUpdateLogic.AUTO_CHECK_INTERVAL_MS
        assertFalse(GitHubUpdateLogic.shouldAutoCheck(false, 0L, 1_000_000L, interval))
        assertTrue(GitHubUpdateLogic.shouldAutoCheck(true, 0L, 1_000_000L, interval))
        assertFalse(GitHubUpdateLogic.shouldAutoCheck(true, 1_000_000L, 1_000_000L + interval - 1L, interval))
        assertTrue(GitHubUpdateLogic.shouldAutoCheck(true, 1_000_000L, 1_000_000L + interval, interval))
    }

    // --- Usage-Ordered Home Screen Apps ---

    @Test
    fun recentUsageModeOrdersPinnedHomeAppsNewestFirstWithFallbackAndHidesVaulted() {
        val phone = AppEntry("com.phone", ".Main", "Phone")
        val calc = AppEntry("com.calc", ".Main", "Calculator")
        val browser = AppEntry("com.browser", ".Main", "Browser")
        val camera = AppEntry("com.camera", ".Main", "Camera")
        val telegram = AppEntry("org.telegram", ".Main", "Telegram")
        val workBrowser = AppEntry("com.browser", ".Main", "Browser", userSerial = 10L, isWorkProfile = true)

        val allApps = listOf(phone, calc, browser, camera, telegram, workBrowser)
        val pinned = listOf(phone.componentKey, calc.componentKey, browser.componentKey, camera.componentKey, workBrowser.componentKey)

        val ordered = HomeAppsOrderLogic.orderHomeApps(
            allApps = allApps,
            pinnedKeys = pinned,
            hiddenKeys = emptySet(),
            vaultedKeys = setOf(camera.componentKey),
            sortMode = HomeAppsSortMode.RECENT_USAGE,
            appLastUsedMs = mapOf(
                calc.componentKey to 5_000L,
                phone.componentKey to 2_000L,
                telegram.componentKey to 9_000L // Unpinned: excluded in RECENT_USAGE
            ),
            systemLastUsedByPackage = mapOf(
                // Personal Browser used most recently externally; must NOT promote workBrowser!
                "com.browser" to 8_000L
            )
        )

        assertEquals(
            listOf(browser.componentKey, calc.componentKey, phone.componentKey, workBrowser.componentKey),
            ordered.map { it.componentKey }
        )
    }

    @Test
    fun allRecentModePromotesUnpinnedRecentlyUsedAppsAndManualModePreservesPinnedOrder() {
        val phone = AppEntry("com.phone", ".Main", "Phone")
        val calc = AppEntry("com.calc", ".Main", "Calculator")
        val telegram = AppEntry("org.telegram", ".Main", "Telegram")
        val notes = AppEntry("com.notes", ".Main", "Notes")

        val allApps = listOf(phone, calc, telegram, notes)
        val pinned = listOf(phone.componentKey, calc.componentKey)

        val allRecent = HomeAppsOrderLogic.orderHomeApps(
            allApps = allApps,
            pinnedKeys = pinned,
            hiddenKeys = setOf(notes.componentKey),
            vaultedKeys = emptySet(),
            sortMode = HomeAppsSortMode.ALL_RECENT,
            appLastUsedMs = mapOf(
                telegram.componentKey to 10_000L,
                calc.componentKey to 4_000L,
                notes.componentKey to 20_000L // Hidden: must stay excluded
            ),
            maxCount = 20
        )
        assertEquals(
            listOf(telegram.componentKey, calc.componentKey, phone.componentKey),
            allRecent.map { it.componentKey }
        )

        val manual = HomeAppsOrderLogic.orderHomeApps(
            allApps = allApps,
            pinnedKeys = pinned,
            hiddenKeys = emptySet(),
            vaultedKeys = emptySet(),
            sortMode = HomeAppsSortMode.MANUAL,
            appLastUsedMs = mapOf(calc.componentKey to 99_000L)
        )
        assertEquals(listOf(phone.componentKey, calc.componentKey), manual.map { it.componentKey })
    }

    @Test
    fun legacyRecentAppKeysBreakTiesAndFolderAppsFollowSortMode() {
        val a = AppEntry("com.a", ".Main", "Alpha")
        val b = AppEntry("com.b", ".Main", "Beta")
        val c = AppEntry("com.c", ".Main", "Gamma")
        val byKey = listOf(a, b, c).associateBy { it.componentKey }

        // No timestamps yet, only legacy recentAppKeys from v1.2.0
        val homeOrdered = HomeAppsOrderLogic.orderHomeApps(
            allApps = listOf(a, b, c),
            pinnedKeys = listOf(a.componentKey, b.componentKey, c.componentKey),
            hiddenKeys = emptySet(),
            vaultedKeys = emptySet(),
            sortMode = HomeAppsSortMode.RECENT_USAGE,
            appLastUsedMs = emptyMap(),
            recentAppKeys = listOf(c.componentKey, b.componentKey)
        )
        assertEquals(listOf(c.componentKey, b.componentKey, a.componentKey), homeOrdered.map { it.componentKey })

        val folderRecent = HomeAppsOrderLogic.orderFolderApps(
            folderKeys = listOf(a.componentKey, b.componentKey, c.componentKey),
            appsByKey = byKey,
            invisibleKeys = emptySet(),
            sortMode = HomeAppsSortMode.RECENT_USAGE,
            appLastUsedMs = mapOf(b.componentKey to 500L, c.componentKey to 900L)
        )
        assertEquals(listOf(c.componentKey, b.componentKey, a.componentKey), folderRecent.map { it.componentKey })
    }

    @Test
    fun appLastUsedCodecBackupRoundTripAndRepositoryPersistenceWork() = runTest {
        val encoded = AppLastUsedCodec.encode(
            mapOf(
                "com.a/.Main" to 100L,
                "com.b/.Main\todd" to 500L,
                "com.zero/.Main" to 0L
            )
        )
        val decoded = AppLastUsedCodec.decode(encoded)
        assertEquals(2, decoded.size)
        assertEquals(100L, decoded["com.a/.Main"])
        assertEquals(500L, decoded["com.b/.Main\todd"])

        val settings = LauncherSettings(
            homeAppsSortMode = HomeAppsSortMode.ALL_RECENT,
            autoUpdateEnabled = false
        )
        val backupJson = LauncherBackupCodec.exportToJson(settings)
        val restored = LauncherBackupCodec.importFromJson(backupJson).getOrThrow()
        assertEquals(HomeAppsSortMode.ALL_RECENT, restored.homeAppsSortMode)
        assertFalse(restored.autoUpdateEnabled)

        val dir = tempFolder.newFolder("ds_v13_test")
        val repo = SettingsRepository(
            configStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "cfg.preferences_pb") },
            runtimeStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "rt.preferences_pb") },
            imeStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "ime.preferences_pb") },
            legacyStore = null,
            defaultLiteMode = false
        )

        // Default values
        val initial = repo.settingsFlow.first()
        assertEquals(HomeAppsSortMode.RECENT_USAGE, initial.homeAppsSortMode)
        assertTrue(initial.autoUpdateEnabled)

        // Recording launches persists monotonically increasing timestamps and recents
        repo.recordRecentAppLaunch("com.a/.Main", timestampMs = 1_000L)
        repo.recordRecentAppLaunch("com.b/.Main", timestampMs = 2_000L)
        val afterLaunches = repo.settingsFlow.first()
        assertEquals(1_000L, afterLaunches.appLastUsedMs["com.a/.Main"])
        assertEquals(2_000L, afterLaunches.appLastUsedMs["com.b/.Main"])
        assertEquals(listOf("com.b/.Main", "com.a/.Main"), afterLaunches.recentAppKeys)

        // Vaulting scrubs both recentAppKeys and appLastUsedMs
        repo.setVaulted("com.b/.Main", vaulted = true)
        val afterVault = repo.settingsFlow.first()
        assertNull(afterVault.appLastUsedMs["com.b/.Main"])
        assertFalse("com.b/.Main" in afterVault.recentAppKeys)

        // Update state persistence & pending install flag consume
        repo.setAutoUpdateEnabled(false)
        repo.recordUpdateCheck(123_456L)
        repo.setSkippedUpdateTag("v1.4.0")
        repo.setPendingUpdateInstall(true)
        val afterUpdate = repo.settingsFlow.first()
        assertFalse(afterUpdate.autoUpdateEnabled)
        assertEquals(123_456L, afterUpdate.lastUpdateCheckMs)
        assertEquals("v1.4.0", afterUpdate.skippedUpdateTag)
        assertTrue(repo.consumePendingUpdateInstall())
        assertFalse(repo.consumePendingUpdateInstall())
    }
}
