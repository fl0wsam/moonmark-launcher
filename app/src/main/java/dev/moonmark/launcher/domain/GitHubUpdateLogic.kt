package dev.moonmark.launcher.domain

import dev.moonmark.launcher.model.GitHubReleaseInfo
import dev.moonmark.launcher.model.SimpleJson
import java.net.URI

/**
 * Pure-JVM GitHub Releases parsing, semantic version comparison, SHA-256 checksum parsing,
 * and HTTPS host allowlisting for Moonmark's self-updater.
 */
object GitHubUpdateLogic {
    const val GITHUB_OWNER = "fl0wsam"
    const val GITHUB_REPO = "moonmark-launcher"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"
    const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours
    const val MAX_APK_BYTES = 64L * 1024L * 1024L // 64 MB
    const val MAX_CHECKSUM_BYTES = 64 * 1024 // 64 KB
    const val MAX_REDIRECTS = 5

    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")
    private val HOST_LABEL_REGEX = Regex("^[a-z0-9-]+$")

    fun normalizeVersion(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V").trim()
    }

    /**
     * Compares two semantic version strings (e.g. "v1.10.0" vs "1.2.0", "1.3.0" vs "1.3.0-rc1").
     * Returns positive if [remote] > [current], 0 if equal, negative if [remote] < [current].
     */
    fun compareVersions(remote: String, current: String): Int {
        val a = parseSemVer(remote)
        val b = parseSemVer(current)
        val maxLen = maxOf(a.numericParts.size, b.numericParts.size)
        for (i in 0 until maxLen) {
            val av = a.numericParts.getOrElse(i) { 0L }
            val bv = b.numericParts.getOrElse(i) { 0L }
            if (av != bv) return av.compareTo(bv)
        }
        val aPre = a.preRelease
        val bPre = b.preRelease
        if (aPre == null && bPre == null) return 0
        if (aPre == null) return 1 // Stable > prerelease
        if (bPre == null) return -1

        val aTokens = aPre.split('.')
        val bTokens = bPre.split('.')
        val maxPre = maxOf(aTokens.size, bTokens.size)
        for (i in 0 until maxPre) {
            val at = aTokens.getOrNull(i) ?: return -1
            val bt = bTokens.getOrNull(i) ?: return 1
            val an = at.toLongOrNull()
            val bn = bt.toLongOrNull()
            val cmp = when {
                an != null && bn != null -> an.compareTo(bn)
                an != null -> -1
                bn != null -> 1
                else -> at.compareTo(bt, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    fun isRemoteVersionNewer(currentVersion: String, remoteTagOrVersion: String): Boolean {
        val normRemote = normalizeVersion(remoteTagOrVersion)
        val normCurrent = normalizeVersion(currentVersion)
        if (normRemote.isEmpty() || normCurrent.isEmpty()) return false
        return compareVersions(normRemote, normCurrent) > 0
    }

    fun shouldAutoCheck(
        autoUpdateEnabled: Boolean,
        lastCheckedAtMs: Long,
        nowMs: Long,
        intervalMs: Long = AUTO_CHECK_INTERVAL_MS
    ): Boolean {
        if (!autoUpdateEnabled) return false
        if (lastCheckedAtMs <= 0L) return true
        val elapsed = nowMs - lastCheckedAtMs
        return elapsed < 0L || elapsed >= intervalMs
    }

    /**
     * Strict HTTPS allowlist restricting all update API calls, redirects, and APK downloads
     * exclusively to GitHub / GitHub CDN domains.
     */
    fun isAllowedGitHubUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            val uri = URI(trimmed)
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (uri.userInfo != null) return false
            val host = uri.host?.trimEnd('.')?.lowercase() ?: return false
            if (host.isEmpty()) return false
            val labels = host.split('.')
            if (labels.any { it.isEmpty() || !HOST_LABEL_REGEX.matches(it) }) return false
            host == "github.com" ||
                host == "api.github.com" ||
                host.endsWith(".github.com") ||
                host.endsWith(".githubusercontent.com")
        }.getOrDefault(false)
    }

    @Suppress("UNCHECKED_CAST")
    fun parseLatestReleaseJson(rawJson: String): GitHubReleaseInfo? {
        val root = runCatching { SimpleJson.parseObject(rawJson) }.getOrNull() ?: return null
        if (root["draft"] == true || root["prerelease"] == true) return null

        val tagName = (root["tag_name"] as? String)?.trim().orEmpty()
        if (tagName.isEmpty()) return null
        val versionName = normalizeVersion(tagName)
        if (versionName.isEmpty()) return null

        val releaseName = (root["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: tagName
        val releaseNotes = (root["body"] as? String)?.trim().orEmpty().take(2000)
        val htmlUrl = (root["html_url"] as? String)?.trim()
            ?.takeIf { isAllowedGitHubUrl(it) }
            ?: RELEASES_PAGE_URL
        val publishedAt = (root["published_at"] as? String)?.trim().orEmpty()

        val rawAssets = (root["assets"] as? List<*>)
            ?.mapNotNull { it as? Map<String, Any?> }
            .orEmpty()

        val apkCandidates = rawAssets.mapNotNull { asset ->
            val name = (asset["name"] as? String)?.trim().orEmpty()
            val url = (asset["browser_download_url"] as? String)?.trim().orEmpty()
            if (!name.endsWith(".apk", ignoreCase = true)) return@mapNotNull null
            if (!isAllowedGitHubUrl(url)) return@mapNotNull null
            val size = (asset["size"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
            if (size > MAX_APK_BYTES) return@mapNotNull null
            val digest = parseSha256DigestField(asset["digest"] as? String)
            val lower = name.lowercase()
            val isDebugOrUnsigned = "debug" in lower || "unsigned" in lower
            val priority = when {
                "moonmark" in lower && !isDebugOrUnsigned -> 0
                !isDebugOrUnsigned -> 1
                else -> 2
            }
            ApkAssetCandidate(
                name = name,
                downloadUrl = url,
                sizeBytes = size,
                sha256 = digest,
                priority = priority
            )
        }

        val bestApk = apkCandidates.minByOrNull { it.priority } ?: return null

        val checksumAssetUrl = rawAssets.firstNotNullOfOrNull { asset ->
            val name = (asset["name"] as? String)?.trim().orEmpty()
            val lower = name.lowercase()
            val url = (asset["browser_download_url"] as? String)?.trim().orEmpty()
            val isChecksumFile = lower == "sha256sums.txt" ||
                lower == "sha256sums" ||
                lower.endsWith(".sha256") ||
                lower.endsWith(".sha256.txt")
            if (isChecksumFile && isAllowedGitHubUrl(url)) url else null
        }

        return GitHubReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            releaseName = releaseName,
            releaseNotes = releaseNotes,
            htmlUrl = htmlUrl,
            publishedAt = publishedAt,
            apkAssetName = bestApk.name,
            apkDownloadUrl = bestApk.downloadUrl,
            apkSizeBytes = bestApk.sizeBytes,
            expectedSha256 = bestApk.sha256,
            checksumAssetUrl = checksumAssetUrl
        )
    }

    fun parseSha256DigestField(rawDigest: String?): String? {
        val trimmed = rawDigest?.trim().orEmpty()
        if (!trimmed.startsWith("sha256:", ignoreCase = true)) return null
        val hex = trimmed.substringAfter(':').trim()
        return if (SHA256_REGEX.matches(hex)) hex.lowercase() else null
    }

    /**
     * Extracts the expected lowercase 64-char SHA-256 hex digest for [assetName]
     * from a standard `sha256sum` output file (e.g. `SHA256SUMS.txt`).
     */
    fun parseSha256ForAsset(checksumContent: String, assetName: String): String? {
        val targetBase = assetName.substringAfterLast('/').substringAfterLast('\\').trim()
        if (targetBase.isEmpty()) return null
        for (rawLine in checksumContent.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val spaceIdx = line.indexOfFirst { it == ' ' || it == '\t' }
            if (spaceIdx <= 0) continue
            val hashPart = line.substring(0, spaceIdx).trim()
            if (!SHA256_REGEX.matches(hashPart)) continue
            val filePart = line.substring(spaceIdx)
                .trim()
                .removePrefix("*")
                .removePrefix("./")
                .substringAfterLast('/')
                .substringAfterLast('\\')
            if (filePart.equals(targetBase, ignoreCase = true)) {
                return hashPart.lowercase()
            }
        }
        return null
    }

    fun sanitizeApkFileName(rawName: String, versionName: String): String {
        val base = rawName.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = base.replace(Regex("[^A-Za-z0-9._-]"), "_").trimStart('.')
        if (cleaned.endsWith(".apk", ignoreCase = true) && cleaned.length > 4) {
            return cleaned
        }
        val safeVer = normalizeVersion(versionName).replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "latest" }
        return "moonmark-launcher-$safeVer.apk"
    }

    fun resolveSafeRedirectUrl(currentUrl: String, locationHeader: String?): String? {
        val loc = locationHeader?.trim().orEmpty()
        if (loc.isEmpty()) return null
        val resolved = runCatching { URI(currentUrl).resolve(loc).toString() }.getOrNull() ?: return null
        return if (isAllowedGitHubUrl(resolved)) resolved else null
    }

    private data class ParsedSemVer(
        val numericParts: List<Long>,
        val preRelease: String?
    )

    private fun parseSemVer(raw: String): ParsedSemVer {
        val normalized = normalizeVersion(raw).substringBefore('+')
        val dashIdx = normalized.indexOf('-')
        val core = if (dashIdx >= 0) normalized.substring(0, dashIdx) else normalized
        val pre = if (dashIdx >= 0) normalized.substring(dashIdx + 1).takeIf { it.isNotBlank() } else null
        val nums = core.split('.').map { seg ->
            seg.takeWhile { it in '0'..'9' }.toLongOrNull() ?: 0L
        }
        return ParsedSemVer(nums, pre)
    }

    private data class ApkAssetCandidate(
        val name: String,
        val downloadUrl: String,
        val sizeBytes: Long,
        val sha256: String?,
        val priority: Int
    )
}
