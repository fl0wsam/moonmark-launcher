package dev.moonmark.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.moonmark.launcher.domain.DetoxStatsLogic
import dev.moonmark.launcher.domain.FocusScheduleLogic
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.LunarDialFaceMode
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HomeBackdropMode
import dev.moonmark.launcher.model.HomeClockStyle
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.KeyboardHeightPreset
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.model.WallpaperTarget
import dev.moonmark.launcher.theme.OrbitalStripeColors
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.PixelFontChoice
import dev.moonmark.launcher.theme.fontFamilyFor
import dev.moonmark.launcher.theme.paletteFor
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.components.DotMatrixBackdrop
import dev.moonmark.launcher.ui.components.DotStatusIndicator
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelDivider

@Composable
fun SettingsScreen(
    state: LauncherUiState,
    onClose: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onSelectTheme: (LauncherThemeId) -> Unit,
    onSelectDisplayFont: (PixelFontChoice) -> Unit,
    onSelectBodyFont: (PixelFontChoice) -> Unit,
    onSelectIconStyle: (LauncherIconStyle) -> Unit,
    onSelectPixelGridSize: (Int) -> Unit,
    onSelectEssentialsColumns: (Int) -> Unit,
    onSelectDisplayContrast: (DisplayContrastPreset) -> Unit,
    onSelectDotGridDensity: (DotGridDensity) -> Unit,
    onSelectHomeLayout: (HomeLayoutMode) -> Unit,
    onSelectFrictionMode: (FrictionMode) -> Unit,
    onSelectFrictionLength: (Int) -> Unit,
    onSelectFrictionCooldown: (Int) -> Unit,
    onToggleWidgetEnabled: (HomeWidgetType) -> Unit,
    onMoveWidget: (HomeWidgetType, Int) -> Unit,
    onCycleWeatherCity: () -> Unit,
    onCycleWorldClock: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onToggleWorkProfile: () -> Unit,
    onCycleWorkWindow: () -> Unit,
    onCycleWorkTheme: () -> Unit,
    onToggleNightDetox: () -> Unit,
    onCycleNightWindow: () -> Unit,
    onCycleNightTheme: () -> Unit,
    onOpenPrivateVault: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onToggleLiteMode: () -> Unit = {},
    onSelectWallpaperStyle: (WallpaperStyle) -> Unit = {},
    onSelectHomeBackdropMode: (HomeBackdropMode) -> Unit = {},
    onUpdateWallpaperFlags: (showFrameMarks: Boolean?, interactiveRipples: Boolean?, autoSyncStatic: Boolean?) -> Unit = { _, _, _ -> },
    onOpenLiveWallpaperPicker: () -> Unit = {},
    onApplyStaticWallpaper: (WallpaperTarget) -> Unit = {},
    onSelectKeyboardLanguage: (KeyboardLanguage) -> Unit = {},
    onSelectKeyboardHeight: (KeyboardHeightPreset) -> Unit = {},
    onUpdateKeyboardFlags: (
        showNumberRow: Boolean?,
        persianDigits: Boolean?,
        soundEnabled: Boolean?,
        hapticsEnabled: Boolean?,
        showDotBackdrop: Boolean?,
        autoCapitalize: Boolean?
    ) -> Unit = { _, _, _, _, _, _ -> },
    onOpenEnableKeyboardSettings: () -> Unit = {},
    onOpenKeyboardPicker: () -> Unit = {},
    onSelectCalendarDisplayMode: (CalendarDisplayMode) -> Unit = {},
    onToggleSystemThemeSync: () -> Unit = {},
    onCycleSystemDayTheme: () -> Unit = {},
    onCycleSystemNightTheme: () -> Unit = {},
    onTogglePreferNativeMonochrome: () -> Unit = {},
    onToggleDynamicIcons: () -> Unit = {},
    onSelectIconPack: (String) -> Unit = {},
    onSelectBottomDockMode: (BottomDockMode) -> Unit = {},
    onSelectHomePressAction: (GestureAction) -> Unit = {},
    onRequestContactsPermission: () -> Unit = {},
    onReopenSetupWizard: () -> Unit = {},
    onSelectHomeClockStyle: (HomeClockStyle) -> Unit = {},
    onSelectLunarDialFaceMode: (LunarDialFaceMode) -> Unit = {},
    onApplyLunarPreset: (Boolean) -> Unit = {},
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
    ) -> Unit,
    onUpdateGesture: (
        swipeDown: GestureAction?,
        doubleTap: GestureAction?,
        swipeLeft: GestureAction?,
        swipeRight: GestureAction?
    ) -> Unit,
    onUnhideApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .pointerInput(Unit) { detectTapGestures {} },
        contentAlignment = Alignment.TopCenter
    ) {
        DotMatrixBackdrop(
            enabled = settings.showPixelGridOverlay,
            density = settings.dotGridDensity
        )

        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DotStatusIndicator(active = true, size = 8.dp)
                    Text(
                        text = "SYS // CONFIG",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink
                    )
                }

                MonoHardwareKey(
                    label = "< HOME",
                    onClick = onClose,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }

            PixelDivider(modifier = Modifier.padding(horizontal = 16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Default Home Launcher status
                MonoCard(emphasized = !state.isDefaultLauncher) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DEFAULT HOME LAUNCHER",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (state.isDefaultLauncher) {
                                    "ACTIVE // MOONMARK IS HOME"
                                } else {
                                    "NOT DEFAULT HOME YET"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (state.isDefaultLauncher) palette.ink else palette.accent
                            )
                        }
                        MonoHardwareKey(
                            label = if (state.isDefaultLauncher) "CHANGE" else "SET HOME",
                            onClick = onOpenHomeSettings,
                            accent = !state.isDefaultLauncher,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MonoHardwareKey(
                        label = "RUN 30-SECOND QUICK SETUP WIZARD",
                        onClick = onReopenSetupWizard,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 2. Theme Studio
                SettingsSectionHeader("01 // THEME STUDIO")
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

                // 3. Pixel Typography Studio
                SettingsSectionHeader("02 // PIXEL TYPOGRAPHY")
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

                // 3. Wallpaper Studio (Live + Static)
                SettingsSectionHeader("03 // WALLPAPER STUDIO (LIVE + STATIC)")
                WallpaperStudioCard(
                    state = state,
                    onSelectStyle = onSelectWallpaperStyle,
                    onSelectHomeBackdropMode = onSelectHomeBackdropMode,
                    onUpdateFlags = onUpdateWallpaperFlags,
                    onOpenLiveWallpaperPicker = onOpenLiveWallpaperPicker,
                    onApplyStaticWallpaper = onApplyStaticWallpaper
                )

                // 4. MOONMARK System Keyboard Studio (EN // فارسی)
                SettingsSectionHeader("04 // SYSTEM KEYBOARD (EN // FA)")
                KeyboardStudioCard(
                    state = state,
                    onSelectLanguage = onSelectKeyboardLanguage,
                    onSelectHeight = onSelectKeyboardHeight,
                    onUpdateFlags = onUpdateKeyboardFlags,
                    onOpenEnableKeyboardSettings = onOpenEnableKeyboardSettings,
                    onOpenKeyboardPicker = onOpenKeyboardPicker
                )

                // 5. Icon Engine, Display & Retro Audio
                SettingsSectionHeader("05 // ICON ENGINE, DISPLAY & AUDIO")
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

                // 5. Intentional Friction Gate & Detox Engine (Phase 3)
                SettingsSectionHeader("06 // INTENTIONAL FRICTION & DETOX")
                MonoCard {
                    // Detox Scorecard
                    val resistRate = DetoxStatsLogic.resistRatePercent(
                        settings.impulsesResistedToday,
                        settings.frictionUnlocksToday
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("RESISTED TODAY", style = MaterialTheme.typography.labelSmall, color = palette.inkMuted)
                            Text(
                                "${settings.impulsesResistedToday} IMPULSES",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.accent
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("ALL-TIME // RATE", style = MaterialTheme.typography.labelSmall, color = palette.inkMuted)
                            Text(
                                "${settings.totalImpulsesResisted} TOTAL // $resistRate%",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    PixelDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FrictionMode.entries.forEach { mode ->
                            SelectableRowOption(
                                title = mode.displayName,
                                subtitle = mode.description,
                                selected = settings.frictionMode == mode,
                                onClick = { onSelectFrictionMode(mode) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    PixelDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "KEYPAD CODE LENGTH",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(4, 6, 8).forEach { len ->
                            MonoHardwareKey(
                                label = "$len DIGITS",
                                onClick = { onSelectFrictionLength(len) },
                                filled = settings.frictionCodeLength == len,
                                compact = true,
                                hapticsEnabled = settings.hapticsEnabled,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "BREATHING COOLDOWN DELAY",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0, 3, 5).forEach { sec ->
                            MonoHardwareKey(
                                label = if (sec == 0) "NONE" else "${sec}S PAUSE",
                                onClick = { onSelectFrictionCooldown(sec) },
                                filled = settings.frictionCooldownSeconds == sec,
                                compact = true,
                                hapticsEnabled = settings.hapticsEnabled,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    PixelDivider()
                    Spacer(modifier = Modifier.height(8.dp))

                    SettingsToggleRow(
                        title = "INTENT TIME-BUDGET PROMPT (2M/5M/15M)",
                        checked = settings.intentBudgetEnabled,
                        onToggle = {
                            onToggleSetting(null, null, null, null, null, null, null, null, null, null, !settings.intentBudgetEnabled)
                        }
                    )
                    if (settings.intentBudgetEnabled && !state.hasPostNotificationPermission) {
                        MonoHardwareKey(
                            label = "ALLOW MINDFUL REMINDER NOTIFICATIONS",
                            onClick = onRequestPostNotifications,
                            accent = true,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    PixelDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "SCHEDULED AUTO-PROFILES (ACTIVE: ${state.effectivePolicy.activeProfile.displayName})",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Work Profile
                    SettingsToggleRow(
                        title = "WORK PROFILE (${FocusScheduleLogic.formatMinuteOfDay(settings.workStartMinute)}-${FocusScheduleLogic.formatMinuteOfDay(settings.workEndMinute)})",
                        checked = settings.workProfileEnabled,
                        onToggle = onToggleWorkProfile
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MonoHardwareKey(
                            label = "HOURS: ${FocusScheduleLogic.formatMinuteOfDay(settings.workStartMinute)}-${FocusScheduleLogic.formatMinuteOfDay(settings.workEndMinute)}",
                            onClick = onCycleWorkWindow,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                        MonoHardwareKey(
                            label = "THEME: ${settings.workThemeId.shortCode}",
                            onClick = onCycleWorkTheme,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Night Detox Profile
                    SettingsToggleRow(
                        title = "NIGHT DETOX (6-DIGIT + 3S PAUSE)",
                        checked = settings.nightDetoxEnabled,
                        onToggle = onToggleNightDetox
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MonoHardwareKey(
                            label = "HOURS: ${FocusScheduleLogic.formatMinuteOfDay(settings.nightDetoxStartMinute)}-${FocusScheduleLogic.formatMinuteOfDay(settings.nightDetoxEndMinute)}",
                            onClick = onCycleNightWindow,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                        MonoHardwareKey(
                            label = "THEME: ${settings.nightDetoxThemeId.shortCode}",
                            onClick = onCycleNightTheme,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 6. Swipeable Widget Bay Manager
                SettingsSectionHeader("07 // SWIPEABLE WIDGET BAY")
                MonoCard {
                    SettingsToggleRow(
                        title = "DOT-MATRIX CLOCK & DATE",
                        checked = settings.showClockWidget,
                        onToggle = {
                            onToggleSetting(null, !settings.showClockWidget, null, null, null, null, null, null, null, null, null)
                        }
                    )
                    SettingsToggleRow(
                        title = "POWER & MINDFUL BREAK TELEMETRY",
                        checked = settings.showTelemetryWidget,
                        onToggle = {
                            onToggleSetting(null, null, !settings.showTelemetryWidget, null, null, null, null, null, null, null, null)
                        }
                    )
                    SettingsToggleRow(
                        title = "SWIPEABLE WIDGET BAY (OFF = 32 ESSENTIALS)",
                        checked = settings.showWidgetBay,
                        onToggle = {
                            onToggleSetting(null, null, null, !settings.showWidgetBay, null, null, null, null, null, null, null)
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    PixelDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "ACTIVE WIDGET DECK & ORDER",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Ordered active widgets first, then disabled widgets
                    val orderedDisplay = settings.enabledWidgets +
                        HomeWidgetType.entries.filter { it !in settings.enabledWidgets }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        orderedDisplay.forEach { widget ->
                            val enabled = widget in settings.enabledWidgets
                            val activeIdx = settings.enabledWidgets.indexOf(widget)
                            val rowShape = RoundedCornerShape(palette.iconCornerRadius)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .background(if (enabled) palette.surfaceElevated else palette.background)
                                    .border(1.dp, if (enabled) palette.borderStrong else palette.border, rowShape)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onToggleWidgetEnabled(widget) }
                                ) {
                                    Text(
                                        text = "${widget.shortCode} // ${widget.displayName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (enabled) palette.ink else palette.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = widget.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (enabled) {
                                    MonoHardwareKey(
                                        label = "^",
                                        onClick = { onMoveWidget(widget, -1) },
                                        enabled = activeIdx > 0,
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled
                                    )
                                    MonoHardwareKey(
                                        label = "v",
                                        onClick = { onMoveWidget(widget, 1) },
                                        enabled = activeIdx in 0 until settings.enabledWidgets.lastIndex,
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled
                                    )
                                }
                                MonoHardwareKey(
                                    label = if (enabled) "ON" else "OFF",
                                    onClick = { onToggleWidgetEnabled(widget) },
                                    accent = enabled,
                                    enabled = !enabled || settings.enabledWidgets.size > 1,
                                    compact = true,
                                    hapticsEnabled = settings.hapticsEnabled
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    PixelDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MonoHardwareKey(
                            label = "CITY: ${settings.weatherCity}",
                            onClick = onCycleWeatherCity,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                        MonoHardwareKey(
                            label = "ZONE: ${settings.worldClockCode}",
                            onClick = onCycleWorldClock,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LIVE TRACK METADATA",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.ink
                            )
                            Text(
                                text = if (state.hasNotificationAccess) {
                                    "NOTIFICATION ACCESS LINKED"
                                } else {
                                    "OPTIONAL: SHOW SONG TITLE & ARTIST"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                        }
                        MonoHardwareKey(
                            label = if (state.hasNotificationAccess) "LINKED" else "GRANT",
                            onClick = onOpenNotificationAccess,
                            compact = true,
                            filled = state.hasNotificationAccess,
                            hapticsEnabled = settings.hapticsEnabled
                        )
                    }
                }

                // 7. Gestures & Search
                SettingsSectionHeader("08 // GESTURES & SEARCH")
                MonoCard {
                    GestureCycleRow(
                        label = "SWIPE DOWN",
                        current = settings.swipeDownAction,
                        onCycle = { next -> onUpdateGesture(next, null, null, null) }
                    )
                    GestureCycleRow(
                        label = "DOUBLE TAP",
                        current = settings.doubleTapAction,
                        onCycle = { next -> onUpdateGesture(null, next, null, null) }
                    )
                    GestureCycleRow(
                        label = "SWIPE LEFT",
                        current = settings.swipeLeftAction,
                        onCycle = { next -> onUpdateGesture(null, null, next, null) }
                    )
                    GestureCycleRow(
                        label = "SWIPE RIGHT",
                        current = settings.swipeRightAction,
                        onCycle = { next -> onUpdateGesture(null, null, null, next) }
                    )
                    GestureCycleRow(
                        label = "HOME BUTTON (ON HOME)",
                        current = settings.homePressAction,
                        onCycle = onSelectHomePressAction
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    PixelDivider()
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SPOTLIGHT CONTACT SEARCH",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.ink
                            )
                            Text(
                                text = if (state.hasContactsPermission) {
                                    "LINKED // CALL & SMS DIRECTLY FROM DRAWER"
                                } else {
                                    "OPTIONAL: FIND CONTACTS INSIDE UNIVERSAL SEARCH"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                        }
                        MonoHardwareKey(
                            label = if (state.hasContactsPermission) "LINKED" else "GRANT",
                            onClick = onRequestContactsPermission,
                            filled = state.hasContactsPermission,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled
                        )
                    }

                    SettingsToggleRow(
                        title = "AUTO-FOCUS SEARCH IN A-Z DRAWER",
                        checked = settings.autoFocusSearchInDrawer,
                        onToggle = {
                            onToggleSetting(null, null, null, null, null, !settings.autoFocusSearchInDrawer, null, null, null, null, null)
                        }
                    )
                    SettingsToggleRow(
                        title = "AUTO-LAUNCH SINGLE SEARCH MATCH",
                        checked = settings.autoLaunchSingleMatch,
                        onToggle = {
                            onToggleSetting(null, null, null, null, null, null, !settings.autoLaunchSingleMatch, null, null, null, null)
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    PixelDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DOUBLE-TAP LOCK SCREEN SERVICE",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.ink
                            )
                            Text(
                                text = if (state.isLockServiceEnabled) {
                                    "ACCESSIBILITY LOCK ACTIVE"
                                } else {
                                    "OPTIONAL: SET DOUBLE TAP TO LOCK SCREEN"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                        }
                        MonoHardwareKey(
                            label = if (state.isLockServiceEnabled) "ACTIVE" else "ENABLE",
                            onClick = onOpenAccessibilitySettings,
                            filled = state.isLockServiceEnabled,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled
                        )
                    }
                }

                // 8. Private Vault & Hidden Apps
                SettingsSectionHeader("09 // PRIVATE VAULT & HIDDEN APPS")
                MonoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PRIVATE APP VAULT [${state.vaultedApps.size}]",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink
                            )
                            Text(
                                text = "BIOMETRIC / PIN LOCKED. TIP: HOLD 'MOONMARK // OS' ON HOME.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                        }
                        MonoHardwareKey(
                            label = "UNLOCK",
                            onClick = onOpenPrivateVault,
                            accent = true,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    PixelDivider()
                    Spacer(modifier = Modifier.height(10.dp))

                    if (state.hiddenApps.isEmpty()) {
                        Text(
                            text = "NO HIDDEN APPS. LONG-PRESS ANY APP IN A-Z TO HIDE IT.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.hiddenApps.forEach { hidden ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = hidden.label.uppercase(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.ink,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    MonoHardwareKey(
                                        label = "RESTORE",
                                        onClick = { onUnhideApp(hidden) },
                                        compact = true,
                                        hapticsEnabled = settings.hapticsEnabled
                                    )
                                }
                            }
                        }
                    }
                }

                // 9. Backup, Restore & Credits
                SettingsSectionHeader("10 // BACKUP, RESTORE & ABOUT")
                MonoCard {
                    Text(
                        text = "CONFIG BACKUP // JSON",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MonoHardwareKey(
                            label = "EXPORT JSON",
                            onClick = onExportBackup,
                            filled = true,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                        MonoHardwareKey(
                            label = "IMPORT JSON",
                            onClick = onImportBackup,
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    PixelDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "MOONMARK LAUNCHER // V${dev.moonmark.launcher.BuildConfig.VERSION_NAME} (SUITE: LAUNCHER + WALLPAPER + KEYBOARD)",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "MINIMALIST RETRO-FUTURISTIC ANDROID LAUNCHER, ORBITAL WALLPAPER ENGINE & BILINGUAL KEYBOARD.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "OPEN-SOURCE FONTS (SIL OFL 1.1): DEPARTURE MONO, DOTO, SILKSCREEN, VT323.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    val palette = LocalLauncherPalette.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = palette.accent,
        modifier = Modifier.padding(top = 4.dp)
    )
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

@Composable
private fun SelectableRowOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(palette.iconCornerRadius)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) palette.surfaceElevated else palette.background)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.accent else palette.border,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = palette.ink
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted
            )
        }
        Text(
            text = if (selected) "[*]" else "[ ]",
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.accent else palette.inkMuted
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = palette.ink,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (checked) "[ ON ]" else "[OFF]",
            style = MaterialTheme.typography.labelLarge,
            color = if (checked) palette.accentText else palette.inkMuted
        )
    }
}

@Composable
private fun GestureCycleRow(
    label: String,
    current: GestureAction,
    onCycle: (GestureAction) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val actions = GestureAction.entries

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { role = Role.Button }
            .clickable {
                val next = actions[(actions.indexOf(current) + 1) % actions.size]
                onCycle(next)
            }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Text(
            text = "[ ${current.displayName} ]",
            style = MaterialTheme.typography.labelMedium,
            color = palette.ink
        )
    }
}
