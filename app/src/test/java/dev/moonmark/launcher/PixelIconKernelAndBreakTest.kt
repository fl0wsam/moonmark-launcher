package dev.moonmark.launcher

import dev.moonmark.launcher.domain.BreakTrackerLogic
import dev.moonmark.launcher.icon.PixelIconKernel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelIconKernelAndBreakTest {

    @Test
    fun monochromeKernelPreservesTransparencyAndMapsInk() {
        val transparent = 0x00000000
        val brightRed = 0xFFFF2222.toInt()
        val darkBlue = 0xFF101040.toInt()
        val ink = 0xFFF3F3F3.toInt()
        val bg = 0xFF1C1C1C.toInt()

        val out = PixelIconKernel.processMonochromePixels(
            src = intArrayOf(transparent, brightRed, darkBlue),
            inkArgb = ink,
            bgArgb = bg,
            isDarkTheme = true
        )

        assertEquals(0, out[0])
        assertTrue(PixelIconKernel.computePerceptualLuma(out[1]) > PixelIconKernel.computePerceptualLuma(out[2]))
    }

    @Test
    fun pixel1BitDitheringOutputsOnlySolidInkOrTransparent() {
        val ink = 0xFF182212.toInt()
        val src = IntArray(16) { idx ->
            val v = idx * 16
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val out = PixelIconKernel.processPixel1BitPixels(
            src = src,
            width = 4,
            height = 4,
            inkArgb = ink,
            isDarkTheme = false
        )
        assertTrue(out.all { it == 0 || it == ink })
        assertTrue(out.any { it == ink })
        assertTrue(out.any { it == 0 })
    }

    @Test
    fun breakTrackerRecordsLongestUninterruptedBreak() {
        val start = 1_000_000L
        val after45Min = start + 45 * 60_000L
        val update = BreakTrackerLogic.recordReturn(
            previousTimestampMs = start,
            nowMs = after45Min,
            previousLongestMinutes = 20L,
            previousLastMinutes = 10L
        )
        assertEquals(45L, update.lastBreakMinutes)
        assertEquals(45L, update.longestBreakMinutes)
        assertEquals("1H 34M", BreakTrackerLogic.formatDuration(94L))
        assertEquals("45M", BreakTrackerLogic.formatDuration(45L))
        assertEquals("--", BreakTrackerLogic.formatDuration(0L))
    }
}
