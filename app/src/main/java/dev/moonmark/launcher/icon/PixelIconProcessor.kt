package dev.moonmark.launcher.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.moonmark.launcher.model.LauncherIconStyle
import kotlin.math.roundToInt

/**
 * Pure pixel-processing kernels for transforming arbitrary Android app icons into
 * high-contrast monochrome glyphs, native Android 13+ themed monochrome silhouettes,
 * or retro 1-bit Bayer-dithered pixel art.
 */
object PixelIconKernel {

    private val BAYER_4X4 = intArrayOf(
        0, 8, 2, 10,
        12, 4, 14, 6,
        3, 11, 1, 9,
        15, 7, 13, 5
    )

    fun computePerceptualLuma(argb: Int): Float {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return (0.299f * r + 0.587f * g + 0.114f * b) / 255f
    }

    fun bayerThreshold4x4(x: Int, y: Int): Float {
        val idx = ((y and 3) shl 2) or (x and 3)
        return (BAYER_4X4[idx] + 0.5f) / 16f
    }

    /**
     * Returns true when a native monochrome alpha mask contains a usable silhouette:
     * neither nearly empty/transparent nor a full-bleed opaque plate carrying RGB detail.
     */
    fun hasUsableAlphaMask(src: IntArray): Boolean {
        if (src.isEmpty()) return false
        var visibleCount = 0
        var opaqueCount = 0
        var minLuma = 1f
        var maxLuma = 0f
        for (pixel in src) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha >= 24) {
                visibleCount++
                if (alpha >= 120) {
                    val l = computePerceptualLuma(pixel)
                    if (l < minLuma) minLuma = l
                    if (l > maxLuma) maxLuma = l
                    opaqueCount++
                }
            }
        }
        val coverage = visibleCount.toFloat() / src.size.toFloat()
        if (coverage < 0.02f || coverage > 0.88f) return false
        if (coverage > 0.60f && opaqueCount > 0 && (maxLuma - minLuma) > 0.25f) return false
        return true
    }

    /**
     * Tints a pure alpha-channel monochrome mask (from Android 13+ AdaptiveIconDrawable.monochrome)
     * directly with [inkArgb], preserving crisp anti-aliased edges for monochrome clarity.
     */
    fun tintAlphaMaskToInk(src: IntArray, inkArgb: Int): IntArray {
        val out = IntArray(src.size)
        val rgb = inkArgb and 0x00FFFFFF
        for (i in src.indices) {
            val alpha = (src[i] ushr 24) and 0xFF
            out[i] = if (alpha < 12) 0 else (alpha shl 24) or rgb
        }
        return out
    }

    /**
     * Converts a downsampled alpha mask from a native monochrome layer into crisp 1-bit pixels.
     */
    fun thresholdAlphaMaskTo1Bit(src: IntArray, inkArgb: Int): IntArray {
        val out = IntArray(src.size)
        val solidInk = (0xFF shl 24) or (inkArgb and 0x00FFFFFF)
        for (i in src.indices) {
            val alpha = (src[i] ushr 24) and 0xFF
            out[i] = if (alpha >= 88) solidInk else 0
        }
        return out
    }

    fun processMonochromePixels(
        src: IntArray,
        inkArgb: Int,
        bgArgb: Int,
        isDarkTheme: Boolean
    ): IntArray {
        val out = IntArray(src.size)
        var minLuma = 1f
        var maxLuma = 0f
        var opaqueCount = 0

        for (pixel in src) {
            val a = (pixel ushr 24) and 0xFF
            if (a > 40) {
                val l = computePerceptualLuma(pixel)
                if (l < minLuma) minLuma = l
                if (l > maxLuma) maxLuma = l
                opaqueCount++
            }
        }

        val span = (maxLuma - minLuma).coerceAtLeast(0.18f)
        val inkR = (inkArgb ushr 16) and 0xFF
        val inkG = (inkArgb ushr 8) and 0xFF
        val inkB = inkArgb and 0xFF
        val bgR = (bgArgb ushr 16) and 0xFF
        val bgG = (bgArgb ushr 8) and 0xFF
        val bgB = bgArgb and 0xFF

        for (i in src.indices) {
            val pixel = src[i]
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 16) {
                out[i] = 0
                continue
            }

            val rawLuma = computePerceptualLuma(pixel)
            val normalized = if (opaqueCount > 0) {
                ((rawLuma - minLuma) / span).coerceIn(0f, 1f)
            } else {
                rawLuma
            }

            val inkWeight = if (isDarkTheme) {
                0.28f + (normalized * 0.72f)
            } else {
                0.22f + ((1f - normalized) * 0.78f)
            }

            val r = (bgR + (inkR - bgR) * inkWeight).roundToInt().coerceIn(0, 255)
            val g = (bgG + (inkG - bgG) * inkWeight).roundToInt().coerceIn(0, 255)
            val b = (bgB + (inkB - bgB) * inkWeight).roundToInt().coerceIn(0, 255)
            out[i] = (alpha shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    fun processPixel1BitPixels(
        src: IntArray,
        width: Int,
        height: Int,
        inkArgb: Int,
        isDarkTheme: Boolean
    ): IntArray {
        val out = IntArray(src.size)
        var minLuma = 1f
        var maxLuma = 0f

        for (pixel in src) {
            val a = (pixel ushr 24) and 0xFF
            if (a > 64) {
                val l = computePerceptualLuma(pixel)
                if (l < minLuma) minLuma = l
                if (l > maxLuma) maxLuma = l
            }
        }
        val span = (maxLuma - minLuma).coerceAtLeast(0.22f)
        val solidInk = (0xFF shl 24) or (inkArgb and 0x00FFFFFF)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                val pixel = src[idx]
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha < 72) {
                    out[idx] = 0
                    continue
                }
                val luma = ((computePerceptualLuma(pixel) - minLuma) / span).coerceIn(0f, 1f)
                val intensity = if (isDarkTheme) luma else (1f - luma)
                val threshold = bayerThreshold4x4(x, y) * 0.85f + 0.08f
                out[idx] = if (intensity >= threshold) solidInk else 0
            }
        }
        return out
    }
}

object PixelIconRenderer {

    fun drawableToStyledImageBitmap(
        drawable: Drawable,
        style: LauncherIconStyle,
        inkArgb: Int,
        bgArgb: Int,
        isDarkTheme: Boolean,
        targetSizePx: Int = 96,
        pixelGridSize: Int = 18,
        preferNativeMonochrome: Boolean = true
    ): ImageBitmap {
        val nativeMono: Drawable? = if (
            preferNativeMonochrome &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            drawable is AdaptiveIconDrawable
        ) {
            runCatching { drawable.monochrome }.getOrNull()
        } else {
            null
        }

        return when (style) {
            LauncherIconStyle.ORIGINAL -> {
                renderDrawableToBitmap(drawable, targetSizePx, adaptiveZoom = false).asImageBitmap()
            }

            LauncherIconStyle.MONOCHROME -> {
                if (nativeMono != null) {
                    val raw = renderDrawableToBitmap(nativeMono, targetSizePx, adaptiveZoom = true)
                    val pixels = IntArray(raw.width * raw.height)
                    raw.getPixels(pixels, 0, raw.width, 0, 0, raw.width, raw.height)
                    val usable = PixelIconKernel.hasUsableAlphaMask(pixels)
                    if (usable) {
                        val tinted = PixelIconKernel.tintAlphaMaskToInk(pixels, inkArgb)
                        val result = Bitmap.createBitmap(raw.width, raw.height, Bitmap.Config.ARGB_8888)
                        result.setPixels(tinted, 0, raw.width, 0, 0, raw.width, raw.height)
                        raw.recycle()
                        return result.asImageBitmap()
                    }
                    raw.recycle()
                }
                val raw = renderDrawableToBitmap(drawable, targetSizePx, adaptiveZoom = false)
                val pixels = IntArray(raw.width * raw.height)
                raw.getPixels(pixels, 0, raw.width, 0, 0, raw.width, raw.height)
                val processed = PixelIconKernel.processMonochromePixels(
                    src = pixels,
                    inkArgb = inkArgb,
                    bgArgb = bgArgb,
                    isDarkTheme = isDarkTheme
                )
                val result = Bitmap.createBitmap(raw.width, raw.height, Bitmap.Config.ARGB_8888)
                result.setPixels(processed, 0, raw.width, 0, 0, raw.width, raw.height)
                raw.recycle()
                result.asImageBitmap()
            }

            LauncherIconStyle.PIXEL_1BIT,
            LauncherIconStyle.PIXEL_GLYPH -> {
                val grid = pixelGridSize.coerceIn(12, 24)
                if (nativeMono != null) {
                    val small = renderDrawableToBitmap(nativeMono, grid, adaptiveZoom = true)
                    val pixels = IntArray(grid * grid)
                    small.getPixels(pixels, 0, grid, 0, 0, grid, grid)
                    val usable = PixelIconKernel.hasUsableAlphaMask(pixels)
                    if (usable) {
                        val bits = PixelIconKernel.thresholdAlphaMaskTo1Bit(pixels, inkArgb)
                        val pixelBitmap = Bitmap.createBitmap(grid, grid, Bitmap.Config.ARGB_8888)
                        pixelBitmap.setPixels(bits, 0, grid, 0, 0, grid, grid)
                        small.recycle()
                        return pixelBitmap.asImageBitmap()
                    }
                    small.recycle()
                }
                val small = renderDrawableToBitmap(drawable, grid, adaptiveZoom = false)
                val pixels = IntArray(grid * grid)
                small.getPixels(pixels, 0, grid, 0, 0, grid, grid)
                val dithered = PixelIconKernel.processPixel1BitPixels(
                    src = pixels,
                    width = grid,
                    height = grid,
                    inkArgb = inkArgb,
                    isDarkTheme = isDarkTheme
                )
                val pixelBitmap = Bitmap.createBitmap(grid, grid, Bitmap.Config.ARGB_8888)
                pixelBitmap.setPixels(dithered, 0, grid, 0, 0, grid, grid)
                small.recycle()
                pixelBitmap.asImageBitmap()
            }

            LauncherIconStyle.GLYPH_BADGE -> {
                renderDrawableToBitmap(drawable, 48, adaptiveZoom = false).asImageBitmap()
            }
        }
    }

    private fun renderDrawableToBitmap(
        drawable: Drawable,
        sizePx: Int,
        adaptiveZoom: Boolean
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val safeDrawable = runCatching { drawable.constantState?.newDrawable()?.mutate() }
            .getOrNull() ?: drawable.mutate()
        val oldBounds = safeDrawable.copyBounds()
        if (adaptiveZoom) {
            // AdaptiveIconDrawable monochrome layers have 18dp padding on each side of a 108dp canvas;
            // scaling by ~1.36x centers the actual glyph cleanly inside MOONMARK's icon tile.
            val inset = (-sizePx * 0.18f).roundToInt()
            safeDrawable.setBounds(inset, inset, sizePx - inset, sizePx - inset)
        } else {
            safeDrawable.setBounds(0, 0, sizePx, sizePx)
        }
        safeDrawable.draw(canvas)
        safeDrawable.bounds = oldBounds
        return bitmap
    }
}
