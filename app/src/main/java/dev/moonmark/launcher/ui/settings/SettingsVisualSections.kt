package dev.moonmark.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.moonmark.launcher.model.AppLanguageMode
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.HomeAppsSortMode
import dev.moonmark.launcher.model.HomeClockStyle
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.model.LunarDialComplication
import dev.moonmark.launcher.model.LunarDialFaceMode
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.OrbitalStripeColors
import dev.moonmark.launcher.theme.PixelFontChoice
import dev.moonmark.launcher.theme.fontFamilyFor
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.theme.paletteFor
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelDivider

@Composable
internal fun DefaultHomeSectionCard(
    state: LauncherUiState,
    onOpenHomeSettings: () -> Unit,
    onReopenSetupWizard: () -> Unit,
    onSelectAppLanguageMode: (AppLanguageMode) -> Unit = {}
) {
    val palette = LocalLauncherPalette.current
    val strings = LocalAppStrings.current
    val settings = state.settings
    MonoCard(emphasized = !state.isDefaultLauncher) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.defaultHomeTitle,
                    style = MaterialTheme.typography.labelMedium.forBilingualText(strings.defaultHomeTitle),
                    color = palette.inkMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                val homeStatus = if (state.isDefaultLauncher) strings.defaultHomeActive else strings.defaultHomeInactive
                Text(
                    text = homeStatus,
                    style = MaterialTheme.typography.titleSmall.forBilingualText(homeStatus),
                    color = if (state.isDefaultLauncher) palette.ink else palette.accent
                )
            }
            MonoHardwareKey(
                label = if (state.isDefaultLauncher) strings.btnChange else strings.btnSetHome,
                onClick = onOpenHomeSettings,
                accent = !state.isDefaultLauncher,
                compact = true,
                hapticsEnabled = settings.hapticsEnabled
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        MonoHardwareKey(
            label = strings.btnQuickSetupWizard,
            onClick = onReopenSetupWizard,
            compact = true,
            hapticsEnabled = settings.hapticsEnabled,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = strings.appLanguageTitle,
            style = MaterialTheme.typography.labelMedium.forBilingualText(strings.appLanguageTitle),
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppLanguageMode.entries.forEach { langMode ->
                MonoHardwareKey(
                    label = "${langMode.shortCode} // ${langMode.displayName}",
                    onClick = { onSelectAppLanguageMode(langMode) },
                    filled = settings.appLanguageMode == langMode,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun ThemeStudioSectionCard(
    state: LauncherUiState,
    onSelectTheme: (LauncherThemeId) -> Unit,
    onApplyLunarPreset: (Boolean) -> Unit,
    onSelectHomeClockStyle: (HomeClockStyle) -> Unit,
    onSelectLunarDialFaceMode: (LunarDialFaceMode) -> Unit,
    onSelectLunarDialComplication: (LunarDialComplication) -> Unit,
    onToggleSystemThemeSync: () -> Unit,
    onCycleSystemDayTheme: () -> Unit,
    onCycleSystemNightTheme: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    MonoCard {
        val pairs = LauncherThemeId.entries.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            pairs.forEach { rowThemes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowThemes.forEach { themeId ->
                        ThemeSwatchCard(
                            themeId = themeId,
                            selected = state.effectivePolicy.effectiveThemeId == themeId,
                            contrast = settings.displayContrast,
                            onClick = { onSelectTheme(themeId) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowThemes.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "MOONMARK // LUNAR FLIGHT DECK (1-TAP)",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonoHardwareKey(
                label = "LUNAR DARK DECK",
                onClick = { onApplyLunarPreset(true) },
                accent = state.effectivePolicy.effectiveThemeId == LauncherThemeId.LUNAR_DARK &&
                    settings.homeClockStyle == HomeClockStyle.LUNAR_DIAL,
                compact = true,
                hapticsEnabled = settings.hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
            MonoHardwareKey(
                label = "LUNAR CHALK DECK",
                onClick = { onApplyLunarPreset(false) },
                accent = state.effectivePolicy.effectiveThemeId == LauncherThemeId.LUNAR_CHALK &&
                    settings.homeClockStyle == HomeClockStyle.LUNAR_DIAL,
                compact = true,
                hapticsEnabled = settings.hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "HOME CLOCK INSTRUMENT",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomeClockStyle.entries.forEach { clkStyle ->
                MonoHardwareKey(
                    label = clkStyle.displayName,
                    onClick = { onSelectHomeClockStyle(clkStyle) },
                    filled = settings.homeClockStyle == clkStyle,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (settings.homeClockStyle == HomeClockStyle.LUNAR_DIAL) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LunarDialFaceMode.entries.forEach { face ->
                    MonoHardwareKey(
                        label = face.shortCode,
                        onClick = { onSelectLunarDialFaceMode(face) },
                        filled = settings.lunarDialFaceMode == face,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "LUNAR DIAL RIGHT COMPLICATION",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                LunarDialComplication.entries.forEach { slot ->
                    MonoHardwareKey(
                        label = slot.shortCode,
                        onClick = { onSelectLunarDialComplication(slot) },
                        filled = settings.lunarDialComplication == slot,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(8.dp))

        SettingsToggleRow(
            title = "AUTO-SYNC WITH ANDROID DARK / LIGHT MODE",
            checked = settings.systemThemeSyncEnabled,
            onToggle = onToggleSystemThemeSync
        )
        if (settings.systemThemeSyncEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonoHardwareKey(
                    label = "DAY: ${settings.systemDayThemeId.shortCode}",
                    onClick = onCycleSystemDayTheme,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
                MonoHardwareKey(
                    label = "NIGHT: ${settings.systemNightThemeId.shortCode}",
                    onClick = onCycleSystemNightTheme,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun TypographySectionCard(
    state: LauncherUiState,
    onSelectDisplayFont: (PixelFontChoice) -> Unit,
    onSelectBodyFont: (PixelFontChoice) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    MonoCard {
        Text(
            text = "DISPLAY FONT (CLOCK & HEADERS)",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        FontSelectorGrid(
            selected = settings.displayFont,
            onSelect = onSelectDisplayFont
        )

        Spacer(modifier = Modifier.height(14.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "UI FONT (APPS, LABELS & LISTS)",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        FontSelectorGrid(
            selected = settings.bodyFont,
            onSelect = onSelectBodyFont
        )
    }
}

@Composable
internal fun IconAndDisplaySectionCard(
    state: LauncherUiState,
    onSelectIconStyle: (LauncherIconStyle) -> Unit,
    onSelectPixelGridSize: (Int) -> Unit,
    onSelectEssentialsColumns: (Int) -> Unit,
    onSelectDisplayContrast: (DisplayContrastPreset) -> Unit,
    onSelectDotGridDensity: (DotGridDensity) -> Unit,
    onTogglePreferNativeMonochrome: () -> Unit,
    onToggleDynamicIcons: () -> Unit,
    onSelectIconPack: (String) -> Unit,
    onSelectCalendarDisplayMode: (CalendarDisplayMode) -> Unit,
    onSelectBottomDockMode: (BottomDockMode) -> Unit,
    onSelectHomeLayout: (HomeLayoutMode) -> Unit,
    onSelectHomeAppsSortMode: (HomeAppsSortMode) -> Unit = {},
    onOpenUsageAccess: () -> Unit = {},
    onToggleLiteMode: () -> Unit,
    onToggleSetting: (
        use24HourClock: Boolean?,
        showClockWidget: Boolean?,
        showTelemetryWidget: Boolean?,
        showWidgetBay: Boolean?,
        showPixelGridOverlay: Boolean?,
        autoFocusSearch: Boolean?,
        autoLaunchSingle: Boolean?,
        hapticsEnabled: Boolean?,
        retroSoundsEnabled: Boolean?,
        showNotificationDots: Boolean?,
        intentBudgetEnabled: Boolean?
    ) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    MonoCard {
        Text(
            text = "AUTO ICON CONVERTER",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LauncherIconStyle.entries.forEach { style ->
                SelectableRowOption(
                    title = style.displayName,
                    subtitle = style.description,
                    selected = settings.iconStyle == style,
                    onClick = { onSelectIconStyle(style) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "1-BIT PIXEL RESOLUTION",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(12, 16, 18, 24).forEach { sz ->
                MonoHardwareKey(
                    label = "${sz}PX",
                    onClick = { onSelectPixelGridSize(sz) },
                    filled = settings.pixelIconGridSize == sz,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "ESSENTIALS GRID COLUMNS",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(3, 4, 5).forEach { cols ->
                MonoHardwareKey(
                    label = "$cols COLS",
                    onClick = { onSelectEssentialsColumns(cols) },
                    filled = settings.essentialsColumns == cols,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "DISPLAY CONTRAST & DOT DENSITY",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DisplayContrastPreset.entries.forEach { preset ->
                MonoHardwareKey(
                    label = preset.displayName,
                    onClick = { onSelectDisplayContrast(preset) },
                    filled = settings.displayContrast == preset,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DotGridDensity.entries.forEach { density ->
                MonoHardwareKey(
                    label = density.displayName,
                    onClick = { onSelectDotGridDensity(density) },
                    filled = settings.dotGridDensity == density,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        SettingsToggleRow(
            title = "ANDROID 13+ NATIVE MONOCHROME ICONS",
            checked = settings.preferNativeMonochromeIcons,
            onToggle = onTogglePreferNativeMonochrome
        )
        SettingsToggleRow(
            title = "DYNAMIC CALENDAR & LIVE CLOCK ICONS",
            checked = settings.dynamicIconsEnabled,
            onToggle = onToggleDynamicIcons
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "EXTERNAL ICON PACK (PLAY STORE)",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SelectableRowOption(
                title = "SYSTEM DEFAULT (NO PACK)",
                subtitle = "Use native app icons + MOONMARK shaders",
                selected = settings.selectedIconPackPackage.isBlank(),
                onClick = { onSelectIconPack("") }
            )
            state.installedIconPacks.forEach { pack ->
                SelectableRowOption(
                    title = pack.label.uppercase(),
                    subtitle = pack.packageName,
                    selected = settings.selectedIconPackPackage == pack.packageName,
                    onClick = { onSelectIconPack(pack.packageName) }
                )
            }
            if (state.installedIconPacks.isEmpty()) {
                Text(
                    text = "INSTALL ANY THIRD-PARTY ANDROID ICON PACK AND IT WILL APPEAR HERE AUTOMATICALLY.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "CALENDAR SYSTEM (HOME + DYNAMIC ICON)",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CalendarDisplayMode.entries.forEach { calMode ->
                MonoHardwareKey(
                    label = calMode.shortCode,
                    onClick = { onSelectCalendarDisplayMode(calMode) },
                    filled = settings.calendarDisplayMode == calMode,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "BOTTOM DOCK STYLE",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BottomDockMode.entries.forEach { dockMode ->
                MonoHardwareKey(
                    label = dockMode.displayName,
                    onClick = { onSelectBottomDockMode(dockMode) },
                    filled = settings.bottomDockMode == dockMode,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "ESSENTIALS LAYOUT",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomeLayoutMode.entries.forEach { mode ->
                MonoHardwareKey(
                    label = mode.displayName,
                    onClick = { onSelectHomeLayout(mode) },
                    filled = settings.homeLayoutMode == mode,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "HOME APPS ORDER",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HomeAppsSortMode.entries.forEach { sortMode ->
                MonoHardwareKey(
                    label = sortMode.shortCode,
                    onClick = { onSelectHomeAppsSortMode(sortMode) },
                    filled = settings.homeAppsSortMode == sortMode,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${settings.homeAppsSortMode.displayName}: ${settings.homeAppsSortMode.description.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkMuted
        )
        if (settings.homeAppsSortMode != HomeAppsSortMode.MANUAL && !state.healthUsage.hasUsagePermission) {
            Spacer(modifier = Modifier.height(6.dp))
            MonoHardwareKey(
                label = "OPTIONAL: SYNC EXTERNAL APP USAGE (GRANT)",
                onClick = onOpenUsageAccess,
                compact = true,
                hapticsEnabled = settings.hapticsEnabled,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        SettingsToggleRow(
            title = "DOT MATRIX / LCD GRID TEXTURE",
            checked = settings.showPixelGridOverlay,
            onToggle = {
                onToggleSetting(null, null, null, null, !settings.showPixelGridOverlay, null, null, null, null, null, null)
            }
        )
        SettingsToggleRow(
            title = "24-HOUR DIGITAL CLOCK",
            checked = settings.use24HourClock,
            onToggle = {
                onToggleSetting(!settings.use24HourClock, null, null, null, null, null, null, null, null, null, null)
            }
        )
        SettingsToggleRow(
            title = "TACTILE HAPTIC FEEDBACK",
            checked = settings.hapticsEnabled,
            onToggle = {
                onToggleSetting(null, null, null, null, null, null, null, !settings.hapticsEnabled, null, null, null)
            }
        )
        SettingsToggleRow(
            title = "RETRO HARDWARE SOUND FX",
            checked = settings.retroSoundsEnabled,
            onToggle = {
                onToggleSetting(null, null, null, null, null, null, null, null, !settings.retroSoundsEnabled, null, null)
            }
        )
        SettingsToggleRow(
            title = "QUIET NOTIFICATION DOTS & DIGEST",
            checked = settings.showNotificationDots,
            onToggle = {
                onToggleSetting(null, null, null, null, null, null, null, null, null, !settings.showNotificationDots, null)
            }
        )

        Spacer(modifier = Modifier.height(6.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(8.dp))

        SettingsToggleRow(
            title = "LITE PERFORMANCE MODE (TABLET / LOW-RAM)",
            checked = settings.litePerformanceMode,
            onToggle = onToggleLiteMode
        )
        Text(
            text = if (state.isLowRamHardware) {
                "AUTO-TUNED FOR LOW-RAM HARDWARE: MINUTE CLOCK (0 POLLING), INSTANT TRANSITIONS, 64PX ICON CACHE."
            } else {
                "MINUTE-ONLY CLOCK, ZERO-ANIMATION INSTANT OVERLAYS & COMPACT 64PX ICON CACHE FOR MAXIMUM SPEED."
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkMuted
        )
    }
}

@Composable
private fun ThemeSwatchCard(
    themeId: LauncherThemeId,
    selected: Boolean,
    contrast: DisplayContrastPreset = DisplayContrastPreset.STANDARD,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preview = remember(themeId, contrast) { paletteFor(themeId, contrast) }
    val activePalette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(preview.cardCornerRadius.coerceAtMost(12.dp))

    Column(
        modifier = modifier
            .clip(shape)
            .background(preview.background)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) activePalette.accent else preview.borderStrong,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (preview.isLunarFlight) {
                    OrbitalStripeColors.Stripe.forEach { bandColor ->
                        Box(
                            modifier = Modifier
                                .size(width = 6.dp, height = 10.dp)
                                .background(bandColor)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(if (preview.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape)
                            .background(preview.ink)
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(if (preview.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape)
                            .background(preview.accent)
                    )
                }
            }
            if (selected) {
                Text(
                    text = "ACTIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = preview.accentText
                )
            }
        }

        Text(
            text = themeId.displayName,
            style = MaterialTheme.typography.labelLarge,
            color = preview.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = themeId.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = preview.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FontSelectorGrid(
    selected: PixelFontChoice,
    onSelect: (PixelFontChoice) -> Unit
) {
    val palette = LocalLauncherPalette.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelFontChoice.entries.forEach { choice ->
            val family = remember(choice) { fontFamilyFor(choice) }
            val isSelected = choice == selected
            val shape = RoundedCornerShape(palette.iconCornerRadius)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (isSelected) palette.surfaceElevated else palette.background)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.accent else palette.border,
                        shape = shape
                    )
                    .clickable { onSelect(choice) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = choice.sample,
                        fontFamily = family,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (choice == PixelFontChoice.VT323) 20.sp else 16.sp,
                        color = palette.ink
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${choice.displayName} — ${choice.subtitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (isSelected) "[ON]" else "[  ]",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) palette.accent else palette.inkMuted
                )
            }
        }
    }
}
