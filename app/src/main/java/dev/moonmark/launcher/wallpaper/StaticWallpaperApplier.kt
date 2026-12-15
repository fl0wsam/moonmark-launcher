package dev.moonmark.launcher.wallpaper

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.view.WindowManager
import dev.moonmark.launcher.model.WallpaperTarget
import dev.moonmark.launcher.theme.PixelTypefaceCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates exact-resolution zero-battery static MOONMARK wallpapers for Lock Screen / Home Screen
 * and provides safe Live Wallpaper picker launch + active status checks.
 */
object StaticWallpaperApplier {

    suspend fun applyStaticWallpaper(
        context: Context,
        config: WallpaperRenderConfig,
        target: WallpaperTarget
    ): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            val appCtx = context.applicationContext
            val dm = appCtx.resources.displayMetrics
            val (rawW, rawH) = resolveScreenSize(appCtx, dm.widthPixels, dm.heightPixels)
            val dims = WallpaperMath.computeExportDimensions(rawW, rawH, config.liteMode)

            val bitmap = Bitmap.createBitmap(dims.width, dims.height, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                val scaledDensity = dm.density * (dims.width.toFloat() / rawW.coerceAtLeast(1).toFloat())
                val typeface = PixelTypefaceCache.get(appCtx, config.displayFont)
                MoonmarkWallpaperRenderer().draw(
                    canvas = canvas,
                    width = dims.width,
                    height = dims.height,
                    density = scaledDensity.coerceAtLeast(1f),
                    config = config,
                    timeSec = 1.6f, // Pleasing non-zero phase for waves/rings
                    parallaxOffset = 0.5f,
                    ripples = emptyList(),
                    typeface = typeface,
                    allowFrameMarks = config.showFrameMarks
                )

                val manager = WallpaperManager.getInstance(appCtx)
                val flags = when (target) {
                    WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                    WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                    WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                }
                manager.setBitmap(bitmap, null, true, flags)
            } finally {
                bitmap.recycle()
            }
            Unit
        }
    }

    fun isMoonmarkLiveWallpaperActive(context: Context): Boolean {
        return runCatching {
            val info = WallpaperManager.getInstance(context.applicationContext).wallpaperInfo ?: return false
            info.packageName == context.packageName &&
                info.serviceName == MoonmarkWallpaperService::class.java.name
        }.getOrDefault(false)
    }

    fun openLiveWallpaperPicker(context: Context): Boolean {
        val component = ComponentName(context, MoonmarkWallpaperService::class.java)
        val directIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedDirect = runCatching {
            context.startActivity(directIntent)
            true
        }.getOrDefault(false)
        if (launchedDirect) return true

        val chooserIntent = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooserIntent)
            true
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun resolveScreenSize(context: Context, fallbackW: Int, fallbackH: Int): Pair<Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            ?: return fallbackW to fallbackH
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            bounds.width().coerceAtLeast(320) to bounds.height().coerceAtLeast(320)
        } else {
            val metrics = android.util.DisplayMetrics()
            wm.defaultDisplay?.getRealMetrics(metrics)
            metrics.widthPixels.coerceAtLeast(fallbackW) to metrics.heightPixels.coerceAtLeast(fallbackH)
        }
    }
}
