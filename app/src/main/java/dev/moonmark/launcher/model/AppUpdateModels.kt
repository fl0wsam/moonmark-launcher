package dev.moonmark.launcher.model

import androidx.compose.runtime.Immutable

enum class AppUpdateStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    NEEDS_INSTALL_PERMISSION,
    INSTALLING,
    ERROR
}

@Immutable
data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val expectedSha256: String? = null,
    val checksumAssetUrl: String? = null
)

@Immutable
data class AppUpdateSnapshot(
    val status: AppUpdateStatus = AppUpdateStatus.IDLE,
    val currentVersionName: String = "",
    val latestRelease: GitHubReleaseInfo? = null,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedApkPath: String? = null,
    val lastCheckedAtMs: Long = 0L,
    val errorMessage: String? = null,
    val isBannerDismissed: Boolean = false
) {
    val downloadProgress: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val showHomeBanner: Boolean
        get() = !isBannerDismissed && latestRelease != null && status in setOf(
            AppUpdateStatus.DOWNLOADING,
            AppUpdateStatus.VERIFYING,
            AppUpdateStatus.READY_TO_INSTALL,
            AppUpdateStatus.NEEDS_INSTALL_PERMISSION,
            AppUpdateStatus.INSTALLING
        )
}
