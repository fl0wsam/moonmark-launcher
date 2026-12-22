package dev.moonmark.launcher.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import dev.moonmark.launcher.BuildConfig
import dev.moonmark.launcher.domain.GitHubUpdateLogic
import dev.moonmark.launcher.model.GitHubReleaseInfo
import dev.moonmark.launcher.service.UpdateInstallReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class AppUpdateRepository(private val context: Context) {

    private val updatesDir: File
        get() = File(context.cacheDir, "updates").apply { mkdirs() }

    private val userAgent: String
        get() = "MoonmarkLauncher/${BuildConfig.VERSION_NAME}"

    fun canRequestPackageInstalls(): Boolean {
        return runCatching { context.packageManager.canRequestPackageInstalls() }
            .getOrDefault(false)
    }

    fun isSelfInstallerOfRecord(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val info = context.packageManager.getInstallSourceInfo(context.packageName)
            info.installingPackageName == context.packageName
        }.getOrDefault(false)
    }

    /**
     * On Android 12+, PackageInstaller allows unattended updates via
     * `UPDATE_PACKAGES_WITHOUT_USER_ACTION` when Moonmark itself installed the current version.
     */
    fun canSilentlySelfUpdate(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            canRequestPackageInstalls() &&
            isSelfInstallerOfRecord()
    }

    fun openInstallPermissionSettings(): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openReleasePageInBrowser(url: String): Boolean {
        if (!GitHubUpdateLogic.isAllowedGitHubUrl(url)) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun fetchLatestRelease(): Result<GitHubReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = openGitHubConnection(
                urlStr = GitHubUpdateLogic.LATEST_RELEASE_API_URL,
                accept = "application/vnd.github+json",
                isApiCall = true,
                connectTimeoutMs = 8_000,
                readTimeoutMs = 8_000
            )
            val body = try {
                val code = conn.responseCode
                when {
                    code == HttpURLConnection.HTTP_NOT_FOUND -> return@runCatching null
                    code == HttpURLConnection.HTTP_FORBIDDEN || code == 429 ->
                        error("GITHUB RATE LIMIT // TRY LATER")
                    code !in 200..299 -> error("GITHUB HTTP $code")
                }
                readBoundedUtf8(conn, SafeHttp.DEFAULT_MAX_BYTES)
            } finally {
                conn.disconnect()
            }

            val parsed = GitHubUpdateLogic.parseLatestReleaseJson(body) ?: return@runCatching null
            if (parsed.expectedSha256 != null || parsed.checksumAssetUrl == null) {
                return@runCatching parsed
            }

            // Best-effort fetch of SHA256SUMS.txt published by release.yml
            val shaFromFile = runCatching {
                val checksumText = getUtf8FollowingGitHubRedirects(
                    initialUrl = parsed.checksumAssetUrl,
                    maxBytes = GitHubUpdateLogic.MAX_CHECKSUM_BYTES
                )
                GitHubUpdateLogic.parseSha256ForAsset(checksumText, parsed.apkAssetName)
            }.getOrNull()

            if (shaFromFile != null) {
                parsed.copy(expectedSha256 = shaFromFile)
            } else {
                parsed
            }
        }
    }

    suspend fun downloadAndVerifyApk(
        release: GitHubReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        onVerifying: () -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(GitHubUpdateLogic.isAllowedGitHubUrl(release.apkDownloadUrl)) {
                "UNTRUSTED DOWNLOAD URL"
            }

            val safeName = GitHubUpdateLogic.sanitizeApkFileName(
                rawName = release.apkAssetName,
                versionName = release.versionName
            )
            val finalFile = File(updatesDir, safeName)

            // Reuse already-downloaded APK if it passes SHA-256 and package verification
            if (finalFile.isFile && finalFile.length() > 0L) {
                val validCached = validateDownloadedApk(finalFile, release.expectedSha256).isSuccess
                if (validCached) {
                    val sz = finalFile.length()
                    onProgress(sz, sz)
                    return@runCatching finalFile
                } else {
                    finalFile.delete()
                }
            }

            val partFile = File(updatesDir, "$safeName.part")
            partFile.delete()

            val conn = connectFollowingGitHubRedirects(
                initialUrl = release.apkDownloadUrl,
                accept = "application/octet-stream",
                connectTimeoutMs = 12_000,
                readTimeoutMs = 20_000
            )

            try {
                val declaredLen = conn.contentLengthLong
                if (declaredLen > GitHubUpdateLogic.MAX_APK_BYTES) {
                    error("APK EXCEEDS SIZE LIMIT")
                }
                val expectedTotal = when {
                    declaredLen > 0L -> declaredLen
                    release.apkSizeBytes > 0L -> release.apkSizeBytes
                    else -> -1L
                }
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastReportMs = 0L
                val buf = ByteArray(16 * 1024)

                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buf)
                            if (read <= 0) break
                            downloaded += read
                            if (downloaded > GitHubUpdateLogic.MAX_APK_BYTES) {
                                error("APK EXCEEDS SIZE LIMIT")
                            }
                            output.write(buf, 0, read)
                            digest.update(buf, 0, read)
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 80L) {
                                lastReportMs = now
                                onProgress(downloaded, expectedTotal)
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(downloaded, if (expectedTotal > 0L) expectedTotal else downloaded)

                if (downloaded <= 0L) error("EMPTY APK DOWNLOAD")

                onVerifying()
                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                if (release.expectedSha256 != null &&
                    !actualSha256.equals(release.expectedSha256, ignoreCase = true)
                ) {
                    error("SHA-256 CHECKSUM MISMATCH")
                }

                // Validate APK package identity & versionCode before finalizing
                validateApkArchiveMetadata(partFile).getOrThrow()

                // Remove older cached APKs before moving new one into place
                updatesDir.listFiles()?.forEach { existing ->
                    if (existing != partFile && existing.name.endsWith(".apk", ignoreCase = true)) {
                        existing.delete()
                    }
                }
                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                finalFile
            } catch (t: Throwable) {
                partFile.delete()
                throw t
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun installDownloadedApk(apkFile: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(apkFile.isFile && apkFile.length() > 0L) { "APK FILE MISSING" }
            validateApkArchiveMetadata(apkFile).getOrThrow()

            val sessionResult = runCatching { commitPackageInstallerSession(apkFile) }
            if (sessionResult.isSuccess) return@runCatching

            // Fallback to system ACTION_VIEW installer via scoped FileProvider if PackageInstaller fails
            launchViewInstallerFallback(apkFile)
        }
    }

    suspend fun cleanupStaleApks() = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates")
            if (!dir.isDirectory) return@runCatching
            val currentCode = currentInstalledVersionCode()
            val maxAgeMs = 7L * 24L * 60L * 60L * 1000L
            val nowMs = System.currentTimeMillis()
            dir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".part")) {
                    file.delete()
                    return@forEach
                }
                if (!file.name.endsWith(".apk", ignoreCase = true)) return@forEach
                val tooOld = (nowMs - file.lastModified()) > maxAgeMs
                val archive = getArchiveInfo(file)
                val staleVersion = archive == null ||
                    archive.packageName != context.packageName ||
                    PackageInfoCompat.getLongVersionCode(archive) <= currentCode
                if (tooOld || staleVersion) {
                    file.delete()
                }
            }
        }
    }

    /**
     * Finds a previously downloaded, still-newer APK in `cacheDir/updates/` (e.g. if Android
     * restarted the launcher process after the user toggled "Allow from this source").
     */
    suspend fun findReadyCachedUpdate(): Pair<String, File>? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates")
            if (!dir.isDirectory) return@runCatching null
            val currentCode = currentInstalledVersionCode()
            val currentVer = BuildConfig.VERSION_NAME
            dir.listFiles()
                ?.asSequence()
                ?.filter { it.isFile && it.name.endsWith(".apk", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?.firstNotNullOfOrNull { file ->
                    val archive = getArchiveInfo(file) ?: return@firstNotNullOfOrNull null
                    if (archive.packageName != context.packageName) return@firstNotNullOfOrNull null
                    val apkCode = PackageInfoCompat.getLongVersionCode(archive)
                    val verName = archive.versionName?.trim().orEmpty()
                    val isNewer = apkCode > currentCode ||
                        (apkCode == currentCode && GitHubUpdateLogic.isRemoteVersionNewer(currentVer, verName))
                    if (isNewer) {
                        val tag = if (verName.isNotBlank()) "v${GitHubUpdateLogic.normalizeVersion(verName)}" else "UPDATE"
                        tag to file
                    } else {
                        null
                    }
                }
        }.getOrNull()
    }

    fun validateDownloadedApk(apkFile: File, expectedSha256: String?): Result<Unit> = runCatching {
        require(apkFile.isFile && apkFile.length() > 0L) { "APK FILE MISSING" }
        if (expectedSha256 != null) {
            val actual = computeFileSha256(apkFile)
            require(actual.equals(expectedSha256, ignoreCase = true)) {
                "SHA-256 CHECKSUM MISMATCH"
            }
        }
        validateApkArchiveMetadata(apkFile).getOrThrow()
    }

    private fun validateApkArchiveMetadata(apkFile: File): Result<Unit> = runCatching {
        val archive = getArchiveInfo(apkFile) ?: error("CORRUPT APK ARCHIVE")
        require(archive.packageName == context.packageName) {
            "PACKAGE ID MISMATCH"
        }
        val apkCode = PackageInfoCompat.getLongVersionCode(archive)
        val installedCode = currentInstalledVersionCode()
        require(apkCode >= installedCode) {
            "APK VERSION OLDER THAN INSTALLED"
        }
    }

    private fun commitPackageInstallerSession(apkFile: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                setPackageSource(PackageInstaller.PACKAGE_SOURCE_OTHER)
            }
        }

        val sessionId = installer.createSession(params)
        var session: PackageInstaller.Session? = null
        try {
            session = installer.openSession(sessionId)
            session.openWrite("moonmark_update", 0L, apkFile.length()).use { out ->
                FileInputStream(apkFile).use { input ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                    }
                }
                session.fsync(out)
            }

            val callbackIntent = Intent(context, UpdateInstallReceiver::class.java).apply {
                action = UpdateInstallReceiver.ACTION_INSTALL_RESULT
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
            session.commit(pendingIntent.intentSender)
        } catch (t: Throwable) {
            runCatching { session?.abandon() }
            throw t
        } finally {
            runCatching { session?.close() }
        }
    }

    private fun launchViewInstallerFallback(apkFile: File) {
        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun currentInstalledVersionCode(): Long {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        return PackageInfoCompat.getLongVersionCode(info)
    }

    private fun getArchiveInfo(apkFile: File) = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
        }
    }.getOrNull()

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun getUtf8FollowingGitHubRedirects(initialUrl: String, maxBytes: Int): String {
        val conn = connectFollowingGitHubRedirects(
            initialUrl = initialUrl,
            accept = "text/plain, */*",
            connectTimeoutMs = 8_000,
            readTimeoutMs = 8_000
        )
        return try {
            readBoundedUtf8(conn, maxBytes)
        } finally {
            conn.disconnect()
        }
    }

    private fun connectFollowingGitHubRedirects(
        initialUrl: String,
        accept: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpURLConnection {
        var currentUrl = initialUrl.trim()
        repeat(GitHubUpdateLogic.MAX_REDIRECTS + 1) {
            require(GitHubUpdateLogic.isAllowedGitHubUrl(currentUrl)) {
                "BLOCKED UNTRUSTED UPDATE HOST"
            }
            val conn = openGitHubConnection(
                urlStr = currentUrl,
                accept = accept,
                isApiCall = false,
                connectTimeoutMs = connectTimeoutMs,
                readTimeoutMs = readTimeoutMs
            )
            val code = conn.responseCode
            if (code in 200..299) {
                return conn
            }
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                currentUrl = GitHubUpdateLogic.resolveSafeRedirectUrl(currentUrl, location)
                    ?: error("BLOCKED REDIRECT TARGET")
            } else {
                conn.disconnect()
                error("DOWNLOAD HTTP $code")
            }
        }
        error("TOO MANY REDIRECTS")
    }

    private fun openGitHubConnection(
        urlStr: String,
        accept: String,
        isApiCall: Boolean,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpURLConnection {
        require(GitHubUpdateLogic.isAllowedGitHubUrl(urlStr)) { "UNTRUSTED GITHUB URL" }
        return (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", userAgent)
            if (isApiCall) {
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
        }
    }

    private fun readBoundedUtf8(conn: HttpURLConnection, maxBytes: Int): String {
        val declaredLen = conn.contentLengthLong
        if (declaredLen > maxBytes) error("RESPONSE TOO LARGE")
        conn.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) error("RESPONSE TOO LARGE")
                out.write(buf, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
