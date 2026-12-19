package dev.moonmark.launcher.wallpaper

import dev.moonmark.launcher.model.WallpaperStyle
import kotlin.math.roundToInt

/**
 * Pure-Kotlin geometry, Bayer dithering, and battery-aware frame-pacing math
 * for the MOONMARK wallpaper engine (100% JVM unit-testable).
 */
object WallpaperMath {

    // Normalized 4x4 Bayer ordered-dither threshold matrix in [0, 1)
    private val BAYER_4X4 = floatArrayOf(
        0f / 16f, 8f / 16f, 2f / 16f, 10f / 16f,
        12f / 16f, 4f / 16f, 14f / 16f, 6f / 16f,
        3f / 16f, 11f / 16f, 1f / 16f, 9f / 16f,
        15f / 16f, 7f / 16f, 13f / 16f, 5f / 16f
    )

    fun bayerThreshold(x: Int, y: Int): Float {
        val bx = ((x % 4) + 4) % 4
        val by = ((y % 4) + 4) % 4
        return BAYER_4X4[by * 4 + bx]
    }

    fun columnHash(index: Int): Float {
        var h = (index * 374761393) xor (index ushr 13)
        h = (h xor (h ushr 16)) * 668265263
        h = h xor (h ushr 13)
        return ((h and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()).coerceIn(0f, 1f)
    }

    data class ExportDimensions(val width: Int, val height: Int)

    /**
     * Computes crisp screen-matched bitmap dimensions while protecting low-RAM 8-inch tablets
     * from OOM during WallpaperManager.setBitmap().
     */
    fun computeExportDimensions(
        screenWidth: Int,
        screenHeight: Int,
        liteMode: Boolean
    ): ExportDimensions {
        val safeW = screenWidth.coerceAtLeast(320)
        val safeH = screenHeight.coerceAtLeast(320)
        val maxEdge = if (liteMode) 1440 else 2400
        val longEdge = maxOf(safeW, safeH)
        if (longEdge <= maxEdge) {
            return ExportDimensions(safeW, safeH)
        }
        val scale = maxEdge.toFloat() / longEdge.toFloat()
        return ExportDimensions(
            width = (safeW * scale).roundToInt().coerceAtLeast(320),
            height = (safeH * scale).roundToInt().coerceAtLeast(320)
        )
    }

    /**
     * Battery-smart frame interval for Live Wallpaper rendering.
     * Returns 0L when static/idle rendering is sufficient (redraw only on touch/config change).
     */
    fun recommendedFrameIntervalMs(
        style: WallpaperStyle,
        liteMode: Boolean,
        hasActiveRipples: Boolean
    ): Long {
        if (hasActiveRipples) {
            return if (liteMode) 45L else 28L
        }
        if (liteMode) {
            return when (style) {
                WallpaperStyle.MATRIX_RAIN -> 110L
                WallpaperStyle.TERMINAL_GRID -> 100L
                WallpaperStyle.GLYPH_RINGS, WallpaperStyle.LUNAR_ORBIT -> 120L
                WallpaperStyle.DOT_MATRIX, WallpaperStyle.PIXEL_HORIZON, WallpaperStyle.LUNAR_PHASE -> 0L
            }
        }
        return when (style) {
            WallpaperStyle.MATRIX_RAIN -> 42L
            WallpaperStyle.TERMINAL_GRID -> 36L
            WallpaperStyle.GLYPH_RINGS, WallpaperStyle.LUNAR_ORBIT -> 40L
            WallpaperStyle.DOT_MATRIX -> 50L
            WallpaperStyle.PIXEL_HORIZON -> 65L
            WallpaperStyle.LUNAR_PHASE -> 85L
        }
    }

    fun rippleProgress(ageSec: Float, durationSec: Float = 1.25f): Float {
        if (durationSec <= 0f) return 1f
        return (ageSec / durationSec).coerceIn(0f, 1f)
    }

    fun rippleAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val inv = 1f - p
        return inv * inv
    }
}
