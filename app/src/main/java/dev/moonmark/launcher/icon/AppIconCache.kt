package dev.moonmark.launcher.icon

import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import dev.moonmark.launcher.domain.DeviceProfileLogic
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.LauncherIconStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

/**
 * Memory-bounded, low-RAM-aware LRU cache for styled app icons with support for:
 * - Native Android 13+ AdaptiveIconDrawable.monochrome layers
 * - External third-party Play Store Icon Packs
 * - Work Profile / Private Space icons via LauncherApps
 */
class AppIconCache(private val appContext: Context) {

    private val isLowRamHardware: Boolean = DeviceProfileLogic.isLowRamHardware(appContext)
    private val maxCacheKb: Int = DeviceProfileLogic.recommendedIconCacheBudgetKb(isLowRamHardware)
    val iconPackManager: IconPackManager = IconPackManager(appContext)

    private val launcherApps: LauncherApps? =
        appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private val userManager: UserManager? =
        appContext.getSystemService(Context.USER_SERVICE) as? UserManager

    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(2)

    private val cache = object : LruCache<String, ImageBitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val bytes = value.width.toLong() * value.height.toLong() * 4L
            return (bytes / 1024L).toInt().coerceAtLeast(1)
        }
    }

    private fun buildKey(
        app: AppEntry,
        style: LauncherIconStyle,
        inkArgb: Int,
        bgArgb: Int,
        isDarkTheme: Boolean,
        pixelGridSize: Int,
        decodePx: Int,
        preferNativeMonochrome: Boolean,
        iconPackPackage: String
    ): String = "${app.componentKey}|${style.name}|$inkArgb|$bgArgb|$isDarkTheme|$pixelGridSize|$decodePx|$preferNativeMonochrome|$iconPackPackage"

    fun getCached(
        app: AppEntry,
        style: LauncherIconStyle,
        inkArgb: Int,
        bgArgb: Int,
        isDarkTheme: Boolean,
        pixelGridSize: Int = 18,
        liteMode: Boolean = false,
        preferNativeMonochrome: Boolean = true,
        iconPackPackage: String = ""
    ): ImageBitmap? {
        if (style == LauncherIconStyle.GLYPH_BADGE) return null
        val decodePx = DeviceProfileLogic.recommendedIconDecodeSizePx(isLowRamHardware || liteMode)
        val key = buildKey(
            app, style, inkArgb, bgArgb, isDarkTheme, pixelGridSize, decodePx,
            preferNativeMonochrome, iconPackPackage
        )
        return cache.get(key)
    }

    suspend fun loadIcon(
        app: AppEntry,
        style: LauncherIconStyle,
        inkArgb: Int,
        bgArgb: Int,
        isDarkTheme: Boolean,
        pixelGridSize: Int = 18,
        liteMode: Boolean = false,
        preferNativeMonochrome: Boolean = true,
        iconPackPackage: String = ""
    ): ImageBitmap? {
        if (style == LauncherIconStyle.GLYPH_BADGE) return null

        val decodePx = DeviceProfileLogic.recommendedIconDecodeSizePx(isLowRamHardware || liteMode)
        val key = buildKey(
            app, style, inkArgb, bgArgb, isDarkTheme, pixelGridSize, decodePx,
            preferNativeMonochrome, iconPackPackage
        )
        cache.get(key)?.let { return it }

        return withContext(decodeDispatcher) {
            cache.get(key)?.let { return@withContext it }

            val fromPack: Drawable? = if (iconPackPackage.isNotBlank()) {
                iconPackManager.loadIconForApp(iconPackPackage, app)
            } else {
                null
            }

            val drawable = fromPack ?: resolveSystemDrawable(app) ?: return@withContext null

            val bitmap = PixelIconRenderer.drawableToStyledImageBitmap(
                drawable = drawable,
                style = style,
                inkArgb = inkArgb,
                bgArgb = bgArgb,
                isDarkTheme = isDarkTheme,
                targetSizePx = decodePx,
                pixelGridSize = pixelGridSize,
                preferNativeMonochrome = preferNativeMonochrome && fromPack == null
            )
            cache.put(key, bitmap)
            bitmap
        }
    }

    private fun resolveSystemDrawable(app: AppEntry): Drawable? {
        val la = launcherApps
        val um = userManager
        if (app.userSerial != 0L && la != null && um != null) {
            val handle = runCatching { um.getUserForSerialNumber(app.userSerial) }.getOrNull()
                ?: Process.myUserHandle()
            val info = runCatching {
                la.getActivityList(app.packageName, handle)
                    .firstOrNull { it.componentName.className == app.activityName }
            }.getOrNull()
            val icon = runCatching { info?.getIcon(0) }.getOrNull()
            if (icon != null) return icon
        }

        return runCatching {
            appContext.packageManager.getActivityIcon(
                ComponentName(app.packageName, app.activityName)
            )
        }.getOrNull() ?: runCatching {
            appContext.packageManager.getApplicationIcon(app.packageName)
        }.getOrNull()
    }

    fun trimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                cache.evictAll()
                iconPackManager.clearCache()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                cache.trimToSize(maxCacheKb / 3)
                iconPackManager.clearCache()
            }
            else -> cache.trimToSize(maxCacheKb / 2)
        }
    }

    fun evictPackage(packageName: String) {
        val prefix = "$packageName/"
        val packSuffix = "|$packageName"
        val snapshotKeys = cache.snapshot().keys
        var evictedPack = false
        for (key in snapshotKeys) {
            if (key.startsWith(prefix) || key.endsWith(packSuffix)) {
                cache.remove(key)
                if (key.endsWith(packSuffix)) evictedPack = true
            }
        }
        if (evictedPack) {
            iconPackManager.clearCache()
        }
    }

    fun clear() {
        cache.evictAll()
        iconPackManager.clearCache()
    }
}
