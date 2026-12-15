package dev.moonmark.launcher

import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.domain.DeviceProfileLogic
import dev.moonmark.launcher.domain.TabletLayoutLogic
import dev.moonmark.launcher.domain.TabletLayoutMode
import dev.moonmark.launcher.model.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabletAndLiteModeTest {

    @Test
    fun compactPhoneUsesSinglePaneAndSingleColumnDrawer() {
        val m = TabletLayoutLogic.compute(widthDp = 390, heightDp = 844, userEssentialsColumns = 4)
        assertEquals(TabletLayoutMode.COMPACT_PHONE, m.mode)
        assertFalse(m.isTwoPaneHome)
        assertEquals(4, m.essentialsColumns)
        assertEquals(1, m.drawerColumns)
    }

    @Test
    fun eightInchPortraitTabletUsesSpaciousPortraitGridAndTwoColumnDrawer() {
        // 800x1280 @ ~213dpi (tvdpi/hdpi) ≈ 600x960 dp
        val m = TabletLayoutLogic.compute(widthDp = 600, heightDp = 960, userEssentialsColumns = 4)
        assertEquals(TabletLayoutMode.TABLET_PORTRAIT, m.mode)
        assertFalse(m.isTwoPaneHome)
        assertEquals(5, m.essentialsColumns)
        assertEquals(2, m.drawerColumns)
        assertEquals(740, m.maxHomeContentWidthDp)
    }

    @Test
    fun eightInchLandscapeTabletUsesTwoPaneSplitDashboard() {
        // 1280x800 @ ~213dpi ≈ 960x600 dp
        val wide = TabletLayoutLogic.compute(widthDp = 960, heightDp = 600, userEssentialsColumns = 4)
        assertEquals(TabletLayoutMode.TABLET_LANDSCAPE, wide.mode)
        assertTrue(wide.isTwoPaneHome)
        assertEquals(4, wide.essentialsColumns)
        assertEquals(3, wide.drawerColumns)

        // 1280x800 @ 240dpi (hdpi) ≈ 853x533 dp
        val hdpi = TabletLayoutLogic.compute(widthDp = 853, heightDp = 533, userEssentialsColumns = 5)
        assertEquals(TabletLayoutMode.TABLET_LANDSCAPE, hdpi.mode)
        assertTrue(hdpi.isTwoPaneHome)
        assertEquals(5, hdpi.essentialsColumns)
        assertEquals(2, hdpi.drawerColumns)
    }

    @Test
    fun lowRamBudgetsAndLiteModeBackupRoundTrip() {
        assertEquals(2560, DeviceProfileLogic.recommendedIconCacheBudgetKb(isLowRam = true))
        assertEquals(6144, DeviceProfileLogic.recommendedIconCacheBudgetKb(isLowRam = false))
        assertEquals(64, DeviceProfileLogic.recommendedIconDecodeSizePx(isLowRamOrLite = true))
        assertEquals(84, DeviceProfileLogic.recommendedIconDecodeSizePx(isLowRamOrLite = false))

        val settings = LauncherSettings(litePerformanceMode = true)
        val json = LauncherBackupCodec.exportToJson(settings)
        val restored = LauncherBackupCodec.importFromJson(json).getOrThrow()
        assertTrue(restored.litePerformanceMode)
    }
}
