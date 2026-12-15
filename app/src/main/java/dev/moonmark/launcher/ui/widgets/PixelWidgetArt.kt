package dev.moonmark.launcher.ui.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.moonmark.launcher.model.WeatherCondition
import dev.moonmark.launcher.theme.LocalLauncherPalette
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crisp 9x9 pixel / dot-matrix weather icon drawn procedurally on Canvas.
 * Uses circular dots on Dot themes and sharp square pixels on Retro LCD/CRT themes.
 */
@Composable
fun PixelWeatherGlyph(
    condition: WeatherCondition,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp
) {
    val palette = LocalLauncherPalette.current
    val grid = weatherMatrixFor(condition)

    Canvas(modifier = modifier.size(size)) {
        val cells = 9
        val cellW = this.size.width / cells
        val cellH = this.size.height / cells
        val pad = cellW * 0.14f

        for (y in 0 until cells) {
            val row = grid[y]
            for (x in 0 until cells) {
                val ch = row[x]
                if (ch == '.') continue
                val color = if (ch == '!') palette.accent else palette.ink
                if (palette.isRetroSquare) {
                    drawRect(
                        color = color,
                        topLeft = Offset(x * cellW + pad, y * cellH + pad),
                        size = Size(cellW - pad * 2f, cellH - pad * 2f)
                    )
                } else {
                    drawCircle(
                        color = color,
                        radius = (cellW * 0.36f),
                        center = Offset(x * cellW + cellW / 2f, y * cellH + cellH / 2f)
                    )
                }
            }
        }
    }
}

private fun weatherMatrixFor(condition: WeatherCondition): List<String> = when (condition) {
    WeatherCondition.CLEAR -> listOf(
        "....!....",
        ".!.....!.",
        "...###...",
        "..#####..",
        "!.#####.!",
        "..#####..",
        "...###...",
        ".!.....!.",
        "....!...."
    )

    WeatherCondition.PARTLY_CLOUDY -> listOf(
        "..!......",
        ".!!!.....",
        "..!.##...",
        "...####..",
        "..######.",
        ".########",
        ".########",
        "..######.",
        "........."
    )

    WeatherCondition.CLOUDY -> listOf(
        ".........",
        "....###..",
        "..######.",
        ".########",
        "#########",
        "#########",
        ".#######.",
        ".........",
        "........."
    )

    WeatherCondition.FOG -> listOf(
        ".........",
        "..#####..",
        ".#######.",
        ".........",
        "#########",
        ".........",
        ".#######.",
        ".........",
        "..#####.."
    )

    WeatherCondition.DRIZZLE -> listOf(
        "...###...",
        ".#######.",
        "#########",
        ".#######.",
        ".........",
        "..!...!..",
        ".!...!...",
        "....!....",
        "........."
    )

    WeatherCondition.RAIN -> listOf(
        "...###...",
        ".#######.",
        "#########",
        ".#######.",
        ".........",
        ".!.!.!.!.",
        "!..!.!...",
        "..!.!.!..",
        ".!...!..."
    )

    WeatherCondition.SNOW -> listOf(
        "...###...",
        ".#######.",
        "#########",
        ".........",
        ".#..#..#.",
        "...!..!..",
        ".#..#..#.",
        "..!..!...",
        "........."
    )

    WeatherCondition.STORM -> listOf(
        "...###...",
        ".#######.",
        "#########",
        "....!!...",
        "...!!....",
        "..!!!!!..",
        "....!!...",
        "...!!....",
        "..!......"
    )
}

/**
 * Dot-matrix pedometer progress track with a walking pixel figure.
 */
@Composable
fun PixelWalkerTrack(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val clamped = progress.coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val totalDots = 16
        val yTrack = size.height * 0.78f
        val leftPad = 6.dp.toPx()
        val usableW = (size.width - leftPad * 2f).coerceAtLeast(1f)
        val stepX = usableW / (totalDots - 1)
        val dotR = 2.2.dp.toPx()

        val activeIdx = (clamped * (totalDots - 1)).toInt().coerceIn(0, totalDots - 1)

        // Draw dotted track
        for (i in 0 until totalDots) {
            val cx = leftPad + i * stepX
            val filled = i <= activeIdx
            val col = if (filled) palette.ink else palette.border
            if (palette.isRetroSquare) {
                drawRect(
                    color = col,
                    topLeft = Offset(cx - dotR, yTrack - dotR),
                    size = Size(dotR * 2f, dotR * 2f)
                )
            } else {
                drawCircle(color = col, radius = dotR, center = Offset(cx, yTrack))
            }
        }

        // Draw minimal 5x6 dot-matrix walking figure above current progress dot
        val figureX = leftPad + clamped * usableW
        val px = 2.2.dp.toPx()
        val figureTop = yTrack - px * 7.5f
        val sprite = listOf(
            "..#..",
            "..#..",
            ".###.",
            "#.#.#",
            ".#.#.",
            "#...#"
        )
        for (row in sprite.indices) {
            for (col in sprite[row].indices) {
                if (sprite[row][col] == '#') {
                    val x = figureX + (col - 2) * px
                    val y = figureTop + row * px
                    val color = if (row == 0) palette.accent else palette.ink
                    drawRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(px * 0.85f, px * 0.85f)
                    )
                }
            }
        }
    }
}

/**
 * Dot-matrix magnetic compass dial.
 */
@Composable
fun PixelCompassDial(
    azimuthDegrees: Float,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp
) {
    val palette = LocalLauncherPalette.current

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val outerR = (this.size.minDimension / 2f) - 6.dp.toPx()

        // 24 perimeter dots rotated so North moves opposite device heading
        val headingRad = Math.toRadians(-azimuthDegrees.toDouble())
        val count = 24
        for (i in 0 until count) {
            val angle = headingRad + Math.toRadians(i * (360.0 / count) - 90.0)
            val isNorth = i == 0
            val isCardinal = i % 6 == 0
            val r = when {
                isNorth -> 3.6.dp.toPx()
                isCardinal -> 2.4.dp.toPx()
                else -> 1.4.dp.toPx()
            }
            val color: Color = when {
                isNorth -> palette.accent
                isCardinal -> palette.ink
                else -> palette.borderStrong
            }
            val x = center.x + (outerR * cos(angle)).toFloat()
            val y = center.y + (outerR * sin(angle)).toFloat()
            if (palette.isRetroSquare) {
                drawRect(
                    color = color,
                    topLeft = Offset(x - r, y - r),
                    size = Size(r * 2f, r * 2f)
                )
            } else {
                drawCircle(color = color, radius = r, center = Offset(x, y))
            }
        }

        // Fixed top lubber line (device pointing direction)
        drawLine(
            color = palette.ink,
            start = Offset(center.x, center.y - outerR + 6.dp.toPx()),
            end = Offset(center.x, center.y - outerR + 15.dp.toPx()),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Square
        )

        // North needle pointing toward magnetic North
        val northAngle = headingRad - Math.PI / 2.0
        val needleLen = outerR * 0.56f
        val northTip = Offset(
            center.x + (needleLen * cos(northAngle)).toFloat(),
            center.y + (needleLen * sin(northAngle)).toFloat()
        )
        val southTip = Offset(
            center.x - (needleLen * 0.45f * cos(northAngle)).toFloat(),
            center.y - (needleLen * 0.45f * sin(northAngle)).toFloat()
        )
        drawLine(
            color = palette.accent,
            start = center,
            end = northTip,
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = palette.inkMuted,
            start = center,
            end = southTip,
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = palette.ink,
            radius = 3.dp.toPx(),
            center = center
        )
    }
}
