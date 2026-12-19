package dev.moonmark.launcher.wallpaper

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.moonmark.launcher.domain.MoonPhaseLogic
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.theme.OrbitalStripeColors
import dev.moonmark.launcher.theme.LauncherPalette
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.PixelFontChoice
import dev.moonmark.launcher.theme.paletteFor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class WallpaperRenderConfig(
    val themeId: LauncherThemeId = LauncherThemeId.OBSIDIAN_DOT,
    val contrast: DisplayContrastPreset = DisplayContrastPreset.STANDARD,
    val dotDensity: DotGridDensity = DotGridDensity.NORMAL,
    val displayFont: PixelFontChoice = PixelFontChoice.DOTO,
    val style: WallpaperStyle = WallpaperStyle.GLYPH_RINGS,
    val showFrameMarks: Boolean = true,
    val interactiveRipples: Boolean = true,
    val liteMode: Boolean = false
)

data class TouchRipple(
    val normX: Float,
    val normY: Float,
    val startTimeSec: Float
)

/**
 * Shared zero-allocation Canvas renderer powering:
 * 1) Live Wallpaper (MoonmarkWallpaperService)
 * 2) Zero-battery Static Lock/Home Bitmap exporter (StaticWallpaperApplier)
 * 3) Compose Wallpaper Studio preview & optional HomeScreen wallpaper backdrop
 */
class MoonmarkWallpaperRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.SQUARE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val arcRect = RectF()
    private val matrixGlyphs = charArrayOf('0', '1', ':', '.', '+', '/', '-', '=', '7', '9', 'A', 'F')
    private var cachedPaletteTheme: LauncherThemeId? = null
    private var cachedPaletteContrast: DisplayContrastPreset? = null
    private var cachedPalette: LauncherPalette? = null
    private var cachedFooterKey: String = ""
    private var cachedFooterLabel: String = ""

    private fun resolvePalette(config: WallpaperRenderConfig): LauncherPalette {
        val existing = cachedPalette
        if (existing != null && cachedPaletteTheme == config.themeId && cachedPaletteContrast == config.contrast) {
            return existing
        }
        return paletteFor(config.themeId, config.contrast).also {
            cachedPaletteTheme = config.themeId
            cachedPaletteContrast = config.contrast
            cachedPalette = it
        }
    }

    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        density: Float,
        config: WallpaperRenderConfig,
        timeSec: Float = 0f,
        parallaxOffset: Float = 0.5f,
        ripples: List<TouchRipple> = emptyList(),
        typeface: Typeface = Typeface.MONOSPACE,
        allowFrameMarks: Boolean = config.showFrameMarks
    ) {
        if (width <= 0 || height <= 0) return

        val palette = resolvePalette(config)
        val w = width.toFloat()
        val h = height.toFloat()
        val dp = density.coerceAtLeast(1f)
        val parallaxPx = if (config.interactiveRipples) (parallaxOffset - 0.5f) * 24f * dp else 0f

        // 1. Solid theme background base
        canvas.drawColor(palette.background.toArgb())

        // 2. Style-specific procedural art
        when (config.style) {
            WallpaperStyle.DOT_MATRIX -> drawDotMatrixStyle(canvas, w, h, dp, palette, config, timeSec, parallaxPx)
            WallpaperStyle.GLYPH_RINGS -> drawGlyphRingsStyle(canvas, w, h, dp, palette, config, timeSec, parallaxPx)
            WallpaperStyle.PIXEL_HORIZON -> drawPixelHorizonStyle(canvas, w, h, dp, palette, config, timeSec, parallaxPx)
            WallpaperStyle.MATRIX_RAIN -> drawMatrixRainStyle(canvas, w, h, dp, palette, config, timeSec, parallaxPx, typeface)
            WallpaperStyle.TERMINAL_GRID -> drawTerminalGridStyle(canvas, w, h, dp, palette, config, timeSec, parallaxPx, typeface)
            WallpaperStyle.LUNAR_ORBIT -> drawLunarOrbitStyle(canvas, w, h, dp, palette, config, timeSec, parallaxPx, typeface, allowFrameMarks)
            WallpaperStyle.LUNAR_PHASE -> drawLunarPhaseStyle(canvas, w, h, dp, palette, config, timeSec, parallaxPx, typeface, allowFrameMarks)
        }

        // 3. Interactive touch ripples (quantized dot rings in theme accent)
        if (config.interactiveRipples && ripples.isNotEmpty()) {
            drawTouchRipples(canvas, w, h, dp, palette, timeSec, ripples)
        }

        // 4. Optional registration marks & subtle theme telemetry footer
        if (allowFrameMarks) {
            drawFrameMarks(canvas, w, h, dp, palette, config, typeface)
        }
    }

    private fun drawDotMatrixStyle(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: LauncherPalette,
        config: WallpaperRenderConfig,
        timeSec: Float,
        parallaxPx: Float
    ) {
        val baseSpacingDp = when (config.dotDensity) {
            DotGridDensity.SPARSE -> 24f
            DotGridDensity.NORMAL -> 17f
            DotGridDensity.DENSE -> 12f
        }
        val spacing = (baseSpacingDp * dp * if (config.liteMode) 1.25f else 1f).coerceAtLeast(12f)
        val cx = w * 0.5f + parallaxPx * 0.4f
        val cy = h * 0.52f
        val maxDist = hypot(w * 0.5f, h * 0.5f).coerceAtLeast(1f)

        val baseRadius = (if (palette.isRetroSquare) 1.35f else 1.5f) * dp
        val inkArgb = palette.ink.toArgb()
        val accentArgb = palette.accent.toArgb()
        val baseDotAlpha = if (palette.isDark) 0.14f else 0.12f

        val cols = (w / spacing).toInt() + 1
        val rows = (h / spacing).toInt() + 1
        val startX = (w - (cols - 1) * spacing) * 0.5f
        val startY = (h - (rows - 1) * spacing) * 0.5f

        for (r in 0 until rows) {
            val y = startY + r * spacing
            for (c in 0 until cols) {
                val x = startX + c * spacing
                val distNorm = hypot(x - cx, y - cy) / maxDist
                val wave = 0.5f + 0.5f * sin(distNorm * 9.0f - timeSec * 1.4f).toFloat()
                val ringCrest = (1f - abs(distNorm - (0.34f + 0.04f * sin(timeSec * 0.6f).toFloat())) * 7.5f)
                    .coerceIn(0f, 1f)

                val alpha = (baseDotAlpha + wave * 0.14f + ringCrest * 0.36f).coerceIn(0.06f, 0.85f)
                val radius = baseRadius * (0.85f + wave * 0.35f + ringCrest * 0.65f)

                fillPaint.color = if (ringCrest > 0.62f && (c + r) % 3 == 0) {
                    withAlpha(accentArgb, alpha)
                } else {
                    withAlpha(inkArgb, alpha)
                }

                drawDot(canvas, x, y, radius, palette.isRetroSquare)
            }
        }

        // Subtle center reticle dot
        fillPaint.color = withAlpha(accentArgb, 0.88f)
        drawDot(canvas, cx, cy, 3.2f * dp, palette.isRetroSquare)
        strokePaint.color = withAlpha(palette.borderStrong.toArgb(), 0.5f)
        strokePaint.strokeWidth = 1.2f * dp
        val arm = 12f * dp
        val gap = 6f * dp
        canvas.drawLine(cx - arm, cy, cx - gap, cy, strokePaint)
        canvas.drawLine(cx + gap, cy, cx + arm, cy, strokePaint)
        canvas.drawLine(cx, cy - arm, cx, cy - gap, strokePaint)
        canvas.drawLine(cx, cy + gap, cx, cy + arm, strokePaint)
    }

    private fun drawGlyphRingsStyle(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: LauncherPalette,
        config: WallpaperRenderConfig,
        timeSec: Float,
        parallaxPx: Float
    ) {
        // 1. Calm subtle dot-matrix field
        drawBaseDotField(canvas, w, h, dp, palette, config.dotDensity, config.liteMode, alphaMul = 0.85f)

        val minDim = min(w, h)
        val cx = w * 0.5f + parallaxPx * 0.55f
        // Offset slightly below center in portrait so Android lock-screen clock sits cleanly above
        val cy = if (h > w) h * 0.56f else h * 0.50f

        val outerR = minDim * 0.34f
        val midR = minDim * 0.24f
        val innerR = minDim * 0.13f

        val inkArgb = palette.ink.toArgb()
        val mutedArgb = palette.inkMuted.toArgb()
        val accentArgb = palette.accent.toArgb()
        val borderArgb = palette.borderStrong.toArgb()

        // 2. Outer fine structural ring (subtle dashed/segmented glyph arc)
        strokePaint.strokeWidth = (if (palette.isRetroSquare) 2.2f else 1.8f) * dp
        strokePaint.color = withAlpha(borderArgb, 0.55f)
        arcRect.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
        val slowRotDeg = (timeSec * 4.5f) % 360f
        canvas.drawArc(arcRect, slowRotDeg - 55f, 110f, false, strokePaint)
        canvas.drawArc(arcRect, slowRotDeg + 125f, 110f, false, strokePaint)

        // 3. Outer dot-matrix ring (48 precision dots with breathing telemetry highlight)
        val outerDots = if (config.liteMode) 36 else 48
        val dotR = (if (palette.isRetroSquare) 1.7f else 1.85f) * dp
        val sweepAngle = (timeSec * 0.55f) % (2f * PI.toFloat())
        for (i in 0 until outerDots) {
            val angle = (i.toFloat() / outerDots.toFloat()) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
            val px = cx + cos(angle) * outerR
            val py = cy + sin(angle) * outerR

            val angularDist = shortestAngleDist(angle, sweepAngle)
            val pulse = (1f - angularDist / 0.85f).coerceIn(0f, 1f)
            val isCardinal = i % (outerDots / 4) == 0

            val alpha = when {
                isCardinal -> 0.88f
                else -> 0.20f + pulse * 0.65f
            }
            fillPaint.color = if (isCardinal && i == 0) {
                withAlpha(accentArgb, 0.95f)
            } else {
                withAlpha(inkArgb, alpha)
            }
            drawDot(canvas, px, py, if (isCardinal) dotR * 1.45f else dotR * (0.9f + pulse * 0.45f), palette.isRetroSquare)
        }

        // 4. Middle counter-rotating glyph dots (24 dots)
        val midDots = 24
        val counterRot = -timeSec * 0.25f
        for (i in 0 until midDots) {
            val angle = (i.toFloat() / midDots.toFloat()) * (2f * PI.toFloat()) + counterRot
            val px = cx + cos(angle) * midR
            val py = cy + sin(angle) * midR
            val highlight = (i % 6 == 0)
            fillPaint.color = if (highlight) withAlpha(inkArgb, 0.72f) else withAlpha(mutedArgb, 0.34f)
            drawDot(canvas, px, py, if (highlight) dotR * 1.25f else dotR * 0.85f, palette.isRetroSquare)
        }

        // 5. Inner Signal Red / Theme Accent segmented pulse arc & core dot
        val breath = 0.5f + 0.5f * sin(timeSec * 1.7f).toFloat()
        arcRect.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
        strokePaint.strokeWidth = 2.4f * dp
        strokePaint.color = withAlpha(accentArgb, 0.55f + breath * 0.35f)
        canvas.drawArc(arcRect, -130f + slowRotDeg * 1.6f, 75f, false, strokePaint)
        strokePaint.color = withAlpha(inkArgb, 0.45f)
        canvas.drawArc(arcRect, 35f + slowRotDeg * 1.6f, 110f, false, strokePaint)

        // Core precision dot + 4 micro dots
        fillPaint.color = withAlpha(accentArgb, 0.82f + breath * 0.18f)
        drawDot(canvas, cx, cy, (3.6f + breath * 1.1f) * dp, palette.isRetroSquare)

        // Vertical telemetry spine below the glyph
        val spineStartY = cy + outerR + 18f * dp
        val spineDots = 5
        for (i in 0 until spineDots) {
            val sy = spineStartY + i * 9f * dp
            if (sy < h - 42f * dp) {
                val a = (0.60f - i * 0.11f).coerceAtLeast(0.12f)
                fillPaint.color = if (i == 0) withAlpha(accentArgb, 0.85f) else withAlpha(inkArgb, a)
                drawDot(canvas, cx, sy, 1.5f * dp, palette.isRetroSquare)
            }
        }
    }

    private fun drawPixelHorizonStyle(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: LauncherPalette,
        config: WallpaperRenderConfig,
        timeSec: Float,
        parallaxPx: Float
    ) {
        val horizonY = h * 0.60f
        val cell = ((if (config.liteMode) 8f else 6f) * dp).coerceAtLeast(6f)
        val inkArgb = palette.ink.toArgb()
        val accentArgb = palette.accent.toArgb()
        val surfaceElevatedArgb = palette.surfaceElevated.toArgb()
        val borderArgb = palette.borderStrong.toArgb()

        // 1. 1-Bit Bayer ordered-dithered sky gradient down to horizon
        val skyRows = (horizonY / cell).toInt()
        val skyCols = (w / cell).toInt() + 1
        fillPaint.color = withAlpha(surfaceElevatedArgb, if (palette.isDark) 0.92f else 0.72f)
        for (r in 0 until skyRows) {
            val t = r.toFloat() / skyRows.coerceAtLeast(1).toFloat()
            // Subtle band intensification approaching horizon
            val intensity = (t * t * 0.78f).coerceIn(0f, 0.85f)
            if (intensity < 0.04f) continue
            val y = r * cell
            for (c in 0 until skyCols) {
                if (intensity > WallpaperMath.bayerThreshold(c, r)) {
                    canvas.drawRect(c * cell, y, c * cell + cell * 0.85f, y + cell * 0.85f, fillPaint)
                }
            }
        }

        // 2. Retro Pixel Sun / Moon disc quantized to grid cells
        val sunRadius = min(w, h) * 0.19f
        val sunCx = w * 0.5f + parallaxPx * 0.45f
        val sunCy = horizonY - sunRadius * 0.25f
        val sunStartCol = ((sunCx - sunRadius) / cell).toInt().coerceAtLeast(0)
        val sunEndCol = ((sunCx + sunRadius) / cell).toInt().coerceAtMost(skyCols)
        val sunStartRow = ((sunCy - sunRadius) / cell).toInt().coerceAtLeast(0)
        val sunEndRow = (horizonY / cell).toInt()

        val pulseOffset = sin(timeSec * 0.9f).toFloat() * 0.06f
        for (r in sunStartRow until sunEndRow) {
            val py = r * cell + cell * 0.5f
            val relY = (py - (sunCy - sunRadius)) / (sunRadius * 2f)
            // Classic retro horizontal slice cutouts in lower half of the sun
            if (relY > 0.52f && r % 3 == 0) continue
            if (relY > 0.76f && r % 2 == 0) continue

            for (c in sunStartCol..sunEndCol) {
                val px = c * cell + cell * 0.5f
                val dist = hypot(px - sunCx, py - sunCy) / sunRadius
                if (dist <= 1f) {
                    val dither = (1f - dist * 0.35f + pulseOffset).coerceIn(0.25f, 1f)
                    if (dither > WallpaperMath.bayerThreshold(c, r) * 0.65f) {
                        fillPaint.color = if (relY < 0.45f) {
                            withAlpha(accentArgb, 0.88f)
                        } else {
                            withAlpha(inkArgb, 0.82f)
                        }
                        canvas.drawRect(
                            c * cell + 0.5f,
                            r * cell + 0.5f,
                            c * cell + cell * 0.86f,
                            r * cell + cell * 0.86f,
                            fillPaint
                        )
                    }
                }
            }
        }

        // 3. Horizon crisp rule
        strokePaint.strokeWidth = 2f * dp
        strokePaint.color = withAlpha(inkArgb, 0.72f)
        canvas.drawLine(0f, horizonY, w, horizonY, strokePaint)

        // 4. Perspective synth-pixel ground grid
        val groundH = h - horizonY
        val numHoriz = if (config.liteMode) 9 else 13
        val scrollPhase = (timeSec * 0.35f) % 1f
        strokePaint.strokeWidth = 1.2f * dp
        for (i in 0 until numHoriz) {
            val t = ((i.toFloat() + scrollPhase) / numHoriz.toFloat()).coerceIn(0f, 1f)
            val y = horizonY + (t * t) * groundH
            strokePaint.color = withAlpha(borderArgb, 0.22f + t * 0.55f)
            canvas.drawLine(0f, y, w, y, strokePaint)
        }

        val numRadials = 10
        val vanishX = w * 0.5f + parallaxPx * 0.7f
        for (i in -numRadials..numRadials) {
            val bottomX = vanishX + i * (w / 7.5f)
            strokePaint.color = withAlpha(borderArgb, if (i == 0) 0.55f else 0.30f)
            canvas.drawLine(vanishX, horizonY, bottomX, h, strokePaint)
        }
    }

    private fun drawMatrixRainStyle(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: LauncherPalette,
        config: WallpaperRenderConfig,
        timeSec: Float,
        parallaxPx: Float,
        typeface: Typeface
    ) {
        drawBaseDotField(canvas, w, h, dp, palette, config.dotDensity, config.liteMode, alphaMul = 0.55f)

        val colStep = ((if (config.liteMode) 26f else 20f) * dp).coerceAtLeast(16f)
        val rowStep = (18f * dp).coerceAtLeast(14f)
        val cols = (w / colStep).toInt() + 1
        val rows = (h / rowStep).toInt() + 2

        textPaint.typeface = typeface
        textPaint.textSize = (11.5f * dp).coerceAtLeast(11f)
        val glyphs = matrixGlyphs
        val inkArgb = palette.ink.toArgb()
        val mutedArgb = palette.inkMuted.toArgb()
        val accentArgb = palette.accent.toArgb()

        for (c in 0 until cols) {
            val seed = WallpaperMath.columnHash(c * 17 + 3)
            if (seed < 0.22f) continue // Leave breathing negative space for minimalist look

            val speed = 1.6f + WallpaperMath.columnHash(c * 31 + 7) * 2.8f
            val trailLen = 5 + (WallpaperMath.columnHash(c * 13 + 11) * 9f).toInt()
            val headRow = ((seed * rows) + timeSec * speed) % (rows + trailLen)
            val x = c * colStep + colStep * 0.5f + parallaxPx * (0.25f + seed * 0.4f)
            val isAccentColumn = c % 7 == 0

            for (step in 0 until trailLen) {
                val r = headRow.toInt() - step
                if (r < 0 || r >= rows) continue
                val y = r * rowStep + rowStep
                val fade = 1f - (step.toFloat() / trailLen.toFloat())
                val glyphIndex = ((c * 7 + r * 13 + (timeSec * 1.8f).toInt()) and 0x7FFFFFFF) % glyphs.size

                textPaint.color = when {
                    step == 0 && isAccentColumn -> withAlpha(accentArgb, 0.92f)
                    step == 0 -> withAlpha(inkArgb, 0.84f)
                    else -> withAlpha(mutedArgb, (fade * fade * 0.62f).coerceIn(0.05f, 0.62f))
                }
                canvas.drawText(glyphs, glyphIndex, 1, x, y, textPaint)
            }
        }
    }

    private fun drawTerminalGridStyle(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: LauncherPalette,
        config: WallpaperRenderConfig,
        timeSec: Float,
        parallaxPx: Float,
        typeface: Typeface
    ) {
        val majorStep = (56f * dp).coerceAtLeast(40f)
        val minorStep = majorStep * 0.5f
        val borderArgb = palette.border.toArgb()
        val borderStrongArgb = palette.borderStrong.toArgb()
        val inkArgb = palette.ink.toArgb()
        val accentArgb = palette.accent.toArgb()

        // 1. Minor & Major drafting grid
        strokePaint.strokeWidth = 0.8f * dp
        strokePaint.color = withAlpha(borderArgb, 0.35f)
        var x = (parallaxPx * 0.3f) % minorStep
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, strokePaint)
            x += minorStep
        }
        var y = 0f
        while (y < h) {
            canvas.drawLine(0f, y, w, y, strokePaint)
            y += minorStep
        }

        strokePaint.strokeWidth = 1.2f * dp
        strokePaint.color = withAlpha(borderStrongArgb, 0.42f)
        x = (parallaxPx * 0.3f) % majorStep
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, strokePaint)
            x += majorStep
        }
        y = 0f
        while (y < h) {
            canvas.drawLine(0f, y, w, y, strokePaint)
            y += majorStep
        }

        // 2. Subtle CRT horizontal scanlines on dark themes
        if (palette.isDark && !config.liteMode) {
            strokePaint.strokeWidth = 1f * dp
            strokePaint.color = withAlpha(Color.Black.toArgb(), 0.20f)
            val scanStep = 4f * dp
            var sy = 0f
            while (sy < h) {
                canvas.drawLine(0f, sy, w, sy, strokePaint)
                sy += scanStep
            }
        }

        // 3. Dual-trace retro oscilloscope wave across lower-mid screen
        val baseY = if (h > w) h * 0.58f else h * 0.52f
        val amp = min(w, h) * 0.085f
        val stepPx = (if (config.liteMode) 8f else 5f) * dp
        val samples = (w / stepPx).toInt().coerceAtLeast(12)

        // Baseline axis
        strokePaint.strokeWidth = 1f * dp
        strokePaint.color = withAlpha(borderStrongArgb, 0.6f)
        canvas.drawLine(0f, baseY, w, baseY, strokePaint)

        // Harmonic accent trace
        fillPaint.color = withAlpha(accentArgb, 0.52f)
        val dotR = (if (palette.isRetroSquare) 1.6f else 1.8f) * dp
        for (i in 0..samples) {
            val sx = i * stepPx
            val norm = sx / w
            val envelope = sin(norm * PI).toFloat().coerceAtLeast(0f)
            val wave = sin(norm * 14f - timeSec * 1.9f).toFloat() * 0.65f +
                cos(norm * 27f + timeSec * 1.1f).toFloat() * 0.35f
            val sy = baseY + wave * amp * 0.72f * envelope
            drawDot(canvas, sx, sy, dotR * 0.9f, palette.isRetroSquare)
        }

        // Primary ink stepped wave
        strokePaint.strokeWidth = 2f * dp
        strokePaint.color = withAlpha(inkArgb, 0.85f)
        var prevX = 0f
        var prevY = baseY
        for (i in 1..samples) {
            val sx = i * stepPx
            val norm = sx / w
            val envelope = sin(norm * PI).toFloat().coerceAtLeast(0f)
            val rawWave = sin(norm * 10f + timeSec * 1.4f).toFloat() * 0.75f +
                sin(norm * 23f - timeSec * 2.2f).toFloat() * 0.25f
            // Slight vertical quantization for crisp pixel oscilloscope aesthetic
            val quantStep = 3.5f * dp
            val sy = baseY + ((rawWave * amp * envelope) / quantStep).roundToInt() * quantStep
            canvas.drawLine(prevX, prevY, sx, sy, strokePaint)
            prevX = sx
            prevY = sy
        }

        // Minimal telemetry coordinate tag above axis
        textPaint.typeface = typeface
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 9.5f * dp
        textPaint.color = withAlpha(palette.inkMuted.toArgb(), 0.75f)
        canvas.drawText("OSC // CH.01  [440HZ]", 18f * dp, baseY - amp - 12f * dp, textPaint)
        textPaint.textAlign = Paint.Align.CENTER
    }

    private fun drawLunarOrbitStyle(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: LauncherPalette,
        config: WallpaperRenderConfig,
        timeSec: Float,
        parallaxPx: Float,
        typeface: Typeface,
        allowFrameMarks: Boolean
    ) {
        val inkArgb = palette.ink.toArgb()
        val mutedArgb = palette.inkMuted.toArgb()
        val borderArgb = palette.borderStrong.toArgb()
        val blueArgb = OrbitalStripeColors.Blue.toArgb()
        val goldArgb = OrbitalStripeColors.Gold.toArgb()
        val orangeArgb = OrbitalStripeColors.Orange.toArgb()
        val redArgb = OrbitalStripeColors.Red.toArgb()

        // 1. Multi-depth parallax cosmic stars
        val starCount = if (config.liteMode) 48 else 92
        for (i in 0 until starCount) {
            val sx0 = WallpaperMath.columnHash(i * 41 + 5)
            val sy0 = WallpaperMath.columnHash(i * 73 + 19)
            val depth = 0.25f + WallpaperMath.columnHash(i * 19 + 3) * 0.9f
            val twinkle = 0.65f + 0.35f * sin(timeSec * (0.8f + depth) + i * 1.7f).toFloat()
            val sx = ((sx0 * w + parallaxPx * depth) % w + w) % w
            val sy = sy0 * h
            val starR = (0.75f + depth * 0.85f) * dp
            val alpha = ((if (palette.isDark) 0.18f else 0.14f) + depth * 0.38f) * twinkle
            fillPaint.color = when {
                i % 19 == 0 -> withAlpha(goldArgb, alpha * 1.15f)
                i % 13 == 0 -> withAlpha(blueArgb, alpha * 1.2f)
                else -> withAlpha(inkArgb, alpha)
            }
            drawDot(canvas, sx, sy, starR, square = true)
        }

        // 2. Large Lunar Orbital Chart (below lockscreen clock zone in portrait)
        val minDim = min(w, h)
        val isCompactPreview = (h / dp) < 280f
        val cx = w * 0.5f + parallaxPx * 0.45f
        val cy = if (h > w) h * 0.56f else h * 0.50f
        val outerR = minDim * (if (isCompactPreview) 0.28f else 0.36f)
        val midR = minDim * (if (isCompactPreview) 0.18f else 0.24f)
        val innerR = minDim * (if (isCompactPreview) 0.09f else 0.12f)

        // Aerospace crosshair axes
        strokePaint.strokeWidth = 0.9f * dp
        strokePaint.color = withAlpha(borderArgb, 0.32f)
        canvas.drawLine(cx - outerR * 1.12f, cy, cx + outerR * 1.12f, cy, strokePaint)
        canvas.drawLine(cx, cy - outerR * 1.12f, cx, cy + outerR * 1.12f, strokePaint)

        // Outer azimuth bezel + 36 precision ticks
        strokePaint.strokeWidth = 1.4f * dp
        strokePaint.color = withAlpha(borderArgb, 0.58f)
        canvas.drawCircle(cx, cy, outerR, strokePaint)

        val ticks = 36
        for (i in 0 until ticks) {
            val angle = (i.toFloat() / ticks.toFloat()) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
            val isCardinal = i % 9 == 0
            val len = (if (isCardinal) 9f else 4f) * dp
            strokePaint.strokeWidth = (if (isCardinal) 2f else 1f) * dp
            strokePaint.color = when {
                i == 0 -> withAlpha(redArgb, 0.92f)
                isCardinal -> withAlpha(inkArgb, 0.78f)
                else -> withAlpha(mutedArgb, 0.42f)
            }
            canvas.drawLine(
                cx + cos(angle) * (outerR - len),
                cy + sin(angle) * (outerR - len),
                cx + cos(angle) * outerR,
                cy + sin(angle) * outerR,
                strokePaint
            )
        }

        // O2 / STEP curved side arcs on outer bezel
        arcRect.set(cx - outerR - 7f * dp, cy - outerR - 7f * dp, cx + outerR + 7f * dp, cy + outerR + 7f * dp)
        strokePaint.strokeWidth = 3f * dp
        strokePaint.color = withAlpha(blueArgb, 0.82f)
        canvas.drawArc(arcRect, 145f, 70f, false, strokePaint)
        strokePaint.color = withAlpha(orangeArgb, 0.82f)
        canvas.drawArc(arcRect, -35f, 70f, false, strokePaint)

        // Concentric inner orbit circles
        strokePaint.strokeWidth = 1.1f * dp
        strokePaint.color = withAlpha(borderArgb, 0.48f)
        canvas.drawCircle(cx, cy, midR, strokePaint)
        canvas.drawCircle(cx, cy, innerR, strokePaint)

        // Tilted elliptical planetary orbit
        canvas.save()
        canvas.rotate(-26f, cx, cy)
        arcRect.set(cx - outerR * 0.94f, cy - outerR * 0.36f, cx + outerR * 0.94f, cy + outerR * 0.36f)
        strokePaint.strokeWidth = 1.3f * dp
        strokePaint.color = withAlpha(blueArgb, 0.52f)
        canvas.drawOval(arcRect, strokePaint)

        val ellAngle = timeSec * 0.18f + 0.8f
        val ex = cx + cos(ellAngle) * outerR * 0.94f
        val ey = cy + sin(ellAngle) * outerR * 0.36f
        fillPaint.color = withAlpha(goldArgb, 0.95f)
        canvas.drawCircle(ex, ey, 4.2f * dp, fillPaint)
        canvas.restore()

        // Orbiting planetary markers on mid & outer rings
        val p1Angle = timeSec * 0.12f - 0.7f
        val p1x = cx + cos(p1Angle) * midR
        val p1y = cy + sin(p1Angle) * midR
        fillPaint.color = withAlpha(blueArgb, 0.95f)
        canvas.drawCircle(p1x, p1y, 5.2f * dp, fillPaint)
        strokePaint.strokeWidth = 1.2f * dp
        strokePaint.color = withAlpha(inkArgb, 0.75f)
        canvas.drawCircle(p1x, p1y, 8.5f * dp, strokePaint)

        val p2Angle = -timeSec * 0.08f + 2.2f
        val p2x = cx + cos(p2Angle) * outerR
        val p2y = cy + sin(p2Angle) * outerR
        fillPaint.color = withAlpha(orangeArgb, 0.95f)
        canvas.drawCircle(p2x, p2y, 4.4f * dp, fillPaint)

        // Central star beacon
        fillPaint.color = withAlpha(inkArgb, 0.92f)
        canvas.drawCircle(cx, cy, 4.5f * dp, fillPaint)
        fillPaint.color = withAlpha(redArgb, 0.95f)
        canvas.drawCircle(cx, cy, 2f * dp, fillPaint)

        // 4-color orbital telemetry stripe accent below the orbital chart
        val stripeW = minDim * 0.34f
        val stripeY = cy + outerR + 24f * dp
        val bottomClearance = if (allowFrameMarks) 86f * dp else 52f * dp
        if (stripeY < h - bottomClearance) {
            val bandW = stripeW / 4f
            val stripeLeft = cx - stripeW * 0.5f
            val stripeH = 3.2f * dp
            OrbitalStripeColors.Stripe.forEachIndexed { idx, bandColor ->
                fillPaint.color = bandColor.toArgb()
                canvas.drawRect(
                    stripeLeft + idx * bandW,
                    stripeY,
                    stripeLeft + (idx + 1) * bandW - 2f * dp,
                    stripeY + stripeH,
                    fillPaint
                )
            }
            if (allowFrameMarks && (h / dp) >= 320f) {
                val moon = MoonPhaseLogic.compute()
                textPaint.typeface = typeface
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 9f * dp
                textPaint.color = withAlpha(mutedArgb, 0.78f)
                canvas.drawText("MOONMARK // ${moon.shortCode} ${moon.illuminationPercent}%", cx, stripeY + 15f * dp, textPaint)
            }
        }
    }

    /**
     * Live Astronomical Moon Phase wallpaper:
     * OLED / paper-grade dot-matrix lunar disc lit accurately by the current synodic cycle,
     * framed by orbital reticles, Bayer terminator shading, and crisp live telemetry.
     */
    private fun drawLunarPhaseStyle(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: LauncherPalette,
        config: WallpaperRenderConfig,
        timeSec: Float,
        parallaxPx: Float,
        typeface: Typeface,
        allowFrameMarks: Boolean
    ) {
        val moon = MoonPhaseLogic.compute()
        val inkArgb = palette.ink.toArgb()
        val mutedArgb = palette.inkMuted.toArgb()
        val borderArgb = palette.borderStrong.toArgb()
        val accentArgb = palette.accent.toArgb()
        val blueArgb = palette.telemetryBlueText.toArgb()
        val goldArgb = palette.telemetryGoldText.toArgb()

        // 1. Subtle deep-space star/dot field
        drawBaseDotField(canvas, w, h, dp, palette, config.dotDensity, config.liteMode, alphaMul = 0.42f)

        val minDim = min(w, h)
        val cx = w * 0.5f + parallaxPx * 0.45f
        val cy = h * 0.46f
        val moonR = minDim * 0.30f

        // 2. Concentric orbital coordinate rings & azimuth ticks
        strokePaint.strokeWidth = 1.0f * dp
        strokePaint.color = withAlpha(borderArgb, 0.45f)
        canvas.drawCircle(cx, cy, moonR * 1.18f, strokePaint)
        strokePaint.color = withAlpha(borderArgb, 0.28f)
        canvas.drawCircle(cx, cy, moonR * 1.38f, strokePaint)

        val tickOuter = moonR * 1.24f
        val tickInner = moonR * 1.18f
        for (i in 0 until 24) {
            val angle = (i / 24.0) * (2.0 * PI)
            val major = i % 6 == 0
            strokePaint.color = withAlpha(if (major) inkArgb else borderArgb, if (major) 0.55f else 0.35f)
            strokePaint.strokeWidth = (if (major) 1.5f else 0.9f) * dp
            val rIn = if (major) moonR * 1.14f else tickInner
            val rOut = if (major) moonR * 1.28f else tickOuter
            canvas.drawLine(
                cx + cos(angle).toFloat() * rIn,
                cy + sin(angle).toFloat() * rIn,
                cx + cos(angle).toFloat() * rOut,
                cy + sin(angle).toFloat() * rOut,
                strokePaint
            )
        }

        // Orbiting lunar telemetry satellite bead along outer ring
        val satAngle = (moon.cycleFraction * 2f * PI.toFloat()) - (PI.toFloat() * 0.5f) + timeSec * 0.04f
        val satX = cx + cos(satAngle) * (moonR * 1.38f)
        val satY = cy + sin(satAngle) * (moonR * 1.38f)
        fillPaint.color = withAlpha(accentArgb, 0.92f)
        drawDot(canvas, satX, satY, 3.2f * dp, palette.isRetroSquare)

        // 3. Precision dot-matrix lunar disc with live astronomical terminator + subtle mare shading
        val gridSpacing = ((if (config.liteMode) 8.5f else 6.2f) * dp).coerceIn(5f, moonR / 8f)
        val baseDotR = (gridSpacing * 0.34f).coerceAtLeast(1.1f * dp)
        val steps = (moonR / gridSpacing).toInt() + 1

        for (gy in -steps..steps) {
            val py = cy + gy * gridSpacing
            val ny = (py - cy) / moonR
            if (abs(ny) > 1.0f) continue
            for (gx in -steps..steps) {
                val px = cx + gx * gridSpacing
                val nx = (px - cx) / moonR
                val r2 = nx * nx + ny * ny
                if (r2 > 1.0f) continue

                val lit = MoonPhaseLogic.isLitAtNormalized(nx, ny, moon.cycleFraction)
                val brightness = MoonPhaseLogic.surfaceBrightnessAtNormalized(nx, ny, moon.cycleFraction)

                // Subtle procedural lunar maria texture (deterministic, zero allocs)
                val mariaWave = 0.5f + 0.5f * (
                    sin(nx * 4.3f + 0.8f) * cos(ny * 3.7f - 0.5f) +
                        0.4f * sin((nx + ny) * 7.1f)
                    ).toFloat()
                val mariaShade = 0.72f + 0.28f * mariaWave.coerceIn(0f, 1f)

                if (lit) {
                    val alpha = (0.34f + 0.64f * brightness * mariaShade).coerceIn(0.28f, 0.96f)
                    val radius = baseDotR * (0.68f + 0.42f * brightness)
                    fillPaint.color = withAlpha(inkArgb, alpha)
                    drawDot(canvas, px, py, radius, palette.isRetroSquare)
                } else {
                    // Faint earthshine dots on the night hemisphere so the spherical silhouette stays readable
                    val limbBoost = if (r2 > 0.84f) 0.22f else 0.11f
                    fillPaint.color = withAlpha(mutedArgb, limbBoost)
                    drawDot(canvas, px, py, baseDotR * 0.46f, palette.isRetroSquare)
                }
            }
        }

        // Crisp subtle lunar limb ring
        strokePaint.strokeWidth = 1.1f * dp
        strokePaint.color = withAlpha(inkArgb, 0.38f)
        canvas.drawCircle(cx, cy, moonR + 2f * dp, strokePaint)

        // 4. Orbital telemetry stripe + astronomical readout below disc
        val stripeW = minDim * 0.36f
        val stripeY = cy + moonR * 1.46f
        val bottomClearance = if (allowFrameMarks) 92f * dp else 54f * dp
        if (stripeY < h - bottomClearance) {
            val bandW = stripeW / 4f
            val stripeLeft = cx - stripeW * 0.5f
            val stripeH = 3.0f * dp
            OrbitalStripeColors.Stripe.forEachIndexed { idx, bandColor ->
                fillPaint.color = bandColor.toArgb()
                canvas.drawRect(
                    stripeLeft + idx * bandW,
                    stripeY,
                    stripeLeft + (idx + 1) * bandW - 2f * dp,
                    stripeY + stripeH,
                    fillPaint
                )
            }

            if ((h / dp) >= 260f) {
                textPaint.typeface = typeface
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = (10.5f * dp).coerceIn(10f, 18f * dp)
                textPaint.color = withAlpha(inkArgb, 0.88f)
                canvas.drawText(
                    "${moon.phaseName} // ${moon.illuminationPercent}%",
                    cx,
                    stripeY + 18f * dp,
                    textPaint
                )

                val ageText = String.format(
                    java.util.Locale.US,
                    "AGE %.1fD  //  FULL IN %.1fD",
                    moon.ageDays,
                    moon.daysToFull
                )
                textPaint.textSize = (8.8f * dp).coerceIn(8.5f, 14f * dp)
                textPaint.color = withAlpha(if (moon.isWaxing) blueArgb else goldArgb, 0.85f)
                canvas.drawText(ageText, cx, stripeY + 32f * dp, textPaint)
            }
        }
    }

    private fun drawBaseDotField(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: LauncherPalette,
        density: DotGridDensity,
        liteMode: Boolean,
        alphaMul: Float = 1f
    ) {
        val baseDp = if (palette.isRetroSquare) (density.spacingDp * 0.85f) else density.spacingDp
        val spacing = (baseDp * dp * if (liteMode) 1.35f else 1.1f).coerceAtLeast(10f)
        val dotRadius = (if (palette.isRetroSquare) 1.0f else 1.15f) * dp
        val gridArgb = palette.gridDot.toArgb()
        val origAlpha = android.graphics.Color.alpha(gridArgb) / 255f
        fillPaint.color = withAlpha(gridArgb, (origAlpha * alphaMul).coerceIn(0.03f, 0.45f))

        var y = spacing * 0.5f
        while (y < h) {
            var x = spacing * 0.5f
            while (x < w) {
                drawDot(canvas, x, y, dotRadius, palette.isRetroSquare)
                x += spacing
            }
            y += spacing
        }
    }

    private fun drawTouchRipples(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: LauncherPalette,
        timeSec: Float,
        ripples: List<TouchRipple>
    ) {
        val maxR = min(w, h) * 0.28f
        val accentArgb = palette.accent.toArgb()
        val dotR = (if (palette.isRetroSquare) 1.7f else 1.9f) * dp

        for (ripple in ripples) {
            val age = timeSec - ripple.startTimeSec
            if (age < 0f || age > 1.25f) continue
            val progress = WallpaperMath.rippleProgress(age, 1.25f)
            val alpha = WallpaperMath.rippleAlpha(progress)
            if (alpha <= 0.02f) continue

            val rx = ripple.normX * w
            val ry = ripple.normY * h
            val radius = (12f * dp) + progress * maxR
            val dots = 24
            fillPaint.color = withAlpha(accentArgb, alpha * 0.9f)
            for (i in 0 until dots) {
                val angle = (i.toFloat() / dots.toFloat()) * (2f * PI.toFloat())
                val dx = rx + cos(angle) * radius
                val dy = ry + sin(angle) * radius
                drawDot(canvas, dx, dy, dotR * (1.2f - progress * 0.4f), palette.isRetroSquare)
            }
        }
    }

    private fun drawFrameMarks(
        canvas: Canvas,
        w: Float,
        h: Float,
        dp: Float,
        palette: LauncherPalette,
        config: WallpaperRenderConfig,
        typeface: Typeface
    ) {
        val heightDp = h / dp
        val isCompactPreview = heightDp < 280f
        val marginX = 20f * dp
        val marginTop = if (isCompactPreview) 36f * dp else 48f * dp
        // Keep registration marks & footer clear of gesture/3-button nav bar and live picker controls
        val marginBottom = if (isCompactPreview) 14f * dp else 64f * dp
        val arm = 10f * dp

        strokePaint.strokeWidth = 1.4f * dp
        strokePaint.color = withAlpha(palette.borderStrong.toArgb(), 0.65f)

        // Top-left
        canvas.drawLine(marginX, marginTop, marginX + arm, marginTop, strokePaint)
        canvas.drawLine(marginX, marginTop, marginX, marginTop + arm, strokePaint)
        // Top-right
        canvas.drawLine(w - marginX, marginTop, w - marginX - arm, marginTop, strokePaint)
        canvas.drawLine(w - marginX, marginTop, w - marginX, marginTop + arm, strokePaint)
        // Bottom-left
        canvas.drawLine(marginX, h - marginBottom, marginX + arm, h - marginBottom, strokePaint)
        canvas.drawLine(marginX, h - marginBottom, marginX, h - marginBottom - arm, strokePaint)
        // Bottom-right
        canvas.drawLine(w - marginX, h - marginBottom, w - marginX - arm, h - marginBottom, strokePaint)
        canvas.drawLine(w - marginX, h - marginBottom, w - marginX, h - marginBottom - arm, strokePaint)

        // Subtle footer tag (hidden inside short preview cards to avoid colliding with orbital rings)
        if (!isCompactPreview) {
            val footerKey = "${config.themeId.shortCode}|${config.style.shortCode}"
            if (footerKey != cachedFooterKey) {
                cachedFooterKey = footerKey
                cachedFooterLabel = "MOONMARK // ${config.themeId.shortCode} // ${config.style.shortCode}"
            }
            textPaint.typeface = typeface
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = (9.5f * dp).coerceIn(9f, 18f * dp)
            textPaint.color = withAlpha(palette.inkMuted.toArgb(), 0.72f)
            canvas.drawText(cachedFooterLabel, w * 0.5f, h - marginBottom + 3f * dp, textPaint)
        }
    }

    private fun drawDot(canvas: Canvas, cx: Float, cy: Float, radius: Float, square: Boolean) {
        if (square) {
            canvas.drawRect(cx - radius, cy - radius, cx + radius, cy + radius, fillPaint)
        } else {
            canvas.drawCircle(cx, cy, radius, fillPaint)
        }
    }

    private fun shortestAngleDist(a: Float, b: Float): Float {
        var diff = (a - b) % (2f * PI.toFloat())
        if (diff > PI) diff -= (2f * PI.toFloat())
        if (diff < -PI) diff += (2f * PI.toFloat())
        return abs(diff)
    }

    private fun withAlpha(argb: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (argb and 0x00FFFFFF)
    }
}
