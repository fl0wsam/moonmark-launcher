package dev.moonmark.launcher.domain

import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Immutable

enum class TabletLayoutMode {
    COMPACT_PHONE,
    TABLET_PORTRAIT,
    TABLET_LANDSCAPE
}

@Immutable
data class TabletLayoutMetrics(
    val mode: TabletLayoutMode,
    val isTwoPaneHome: Boolean,
    val essentialsColumns: Int,
    val drawerColumns: Int,
    val maxHomeContentWidthDp: Int,
    val maxSettingsWidthDp: Int,
    val maxDialogWidthDp: Int,
    val horizontalPaddingDp: Int,
    val clockFontScale: Float
)

/**
 * Pure responsive layout calculator tuned for compact phones and 8-inch tablets
 * (e.g. 800x1280 portrait ~600dp and 1280x800 landscape ~960dp).
 */
object TabletLayoutLogic {

    fun compute(
        widthDp: Int,
        heightDp: Int,
        userEssentialsColumns: Int
    ): TabletLayoutMetrics {
        val safeUserCols = userEssentialsColumns.coerceIn(3, 5)
        val isLandscapeWide = widthDp >= 780 || (widthDp >= 660 && widthDp > heightDp)
        val isTabletPortrait = !isLandscapeWide && widthDp >= 560

        return when {
            isLandscapeWide -> TabletLayoutMetrics(
                mode = TabletLayoutMode.TABLET_LANDSCAPE,
                isTwoPaneHome = true,
                essentialsColumns = (safeUserCols).coerceIn(4, 5),
                drawerColumns = if (widthDp >= 960) 3 else 2,
                maxHomeContentWidthDp = 1200,
                maxSettingsWidthDp = 760,
                maxDialogWidthDp = 520,
                horizontalPaddingDp = 20,
                clockFontScale = 0.92f
            )

            isTabletPortrait -> TabletLayoutMetrics(
                mode = TabletLayoutMode.TABLET_PORTRAIT,
                isTwoPaneHome = false,
                essentialsColumns = (safeUserCols + 1).coerceIn(4, 6),
                drawerColumns = 2,
                maxHomeContentWidthDp = 740,
                maxSettingsWidthDp = 700,
                maxDialogWidthDp = 500,
                horizontalPaddingDp = 20,
                clockFontScale = 1.0f
            )

            else -> TabletLayoutMetrics(
                mode = TabletLayoutMode.COMPACT_PHONE,
                isTwoPaneHome = false,
                essentialsColumns = safeUserCols,
                drawerColumns = 1,
                maxHomeContentWidthDp = 600,
                maxSettingsWidthDp = 600,
                maxDialogWidthDp = 460,
                horizontalPaddingDp = 16,
                clockFontScale = 1.0f
            )
        }
    }
}

object DeviceProfileLogic {
    private const val LOW_RAM_THRESHOLD_BYTES = 3_500_000_000L // <= 3.5 GB RAM (covers 2GB & 3GB tablets)

    fun isLowRamHardware(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        if (am.isLowRamDevice) return true
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        return memInfo.totalMem in 1L..LOW_RAM_THRESHOLD_BYTES
    }

    fun recommendedIconCacheBudgetKb(isLowRam: Boolean): Int {
        return if (isLowRam) 2560 else 6144
    }

    fun recommendedIconDecodeSizePx(isLowRamOrLite: Boolean): Int {
        return if (isLowRamOrLite) 64 else 84
    }

    fun isSystemDarkMode(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }
}
