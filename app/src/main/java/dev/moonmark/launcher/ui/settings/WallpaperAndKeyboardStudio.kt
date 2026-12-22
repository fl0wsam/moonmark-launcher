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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.moonmark.launcher.model.HomeBackdropMode
import dev.moonmark.launcher.model.KeyboardHapticStrength
import dev.moonmark.launcher.model.KeyboardHeightPreset
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.model.WallpaperTarget
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.components.DotStatusIndicator
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MoonmarkWallpaperCanvas
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelDivider
import dev.moonmark.launcher.wallpaper.WallpaperRenderConfig

@Composable
fun WallpaperStudioCard(
    state: LauncherUiState,
    onSelectStyle: (WallpaperStyle) -> Unit,
    onSelectHomeBackdropMode: (HomeBackdropMode) -> Unit,
    onSelectHomeWallpaperDim: (Int) -> Unit = {},
    onUpdateFlags: (showFrameMarks: Boolean?, interactiveRipples: Boolean?, autoSyncStatic: Boolean?) -> Unit,
    onOpenLiveWallpaperPicker: () -> Unit,
    onApplyStaticWallpaper: (WallpaperTarget) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    val previewShape = RoundedCornerShape(palette.iconCornerRadius)

    val previewConfig = remember(
        state.effectivePolicy.effectiveThemeId,
        settings.displayContrast,
        settings.dotGridDensity,
        settings.displayFont,
        settings.wallpaperStyle,
        settings.wallpaperShowFrameMarks,
        settings.wallpaperInteractiveRipples,
        settings.litePerformanceMode
    ) {
        WallpaperRenderConfig(
            themeId = state.effectivePolicy.effectiveThemeId,
            contrast = settings.displayContrast,
            dotDensity = settings.dotGridDensity,
            displayFont = settings.displayFont,
            style = settings.wallpaperStyle,
            showFrameMarks = settings.wallpaperShowFrameMarks,
            interactiveRipples = settings.wallpaperInteractiveRipples,
            liteMode = settings.litePerformanceMode
        )
    }

    MonoCard {
        // 1. Live Interactive Preview Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(186.dp)
                .clip(previewShape)
                .border(
                    width = if (palette.isRetroSquare) 1.5.dp else 1.dp,
                    color = palette.borderStrong,
                    shape = previewShape
                )
        ) {
            MoonmarkWallpaperCanvas(
                config = previewConfig,
                animate = !settings.litePerformanceMode,
                allowTouchRipples = settings.wallpaperInteractiveRipples,
                allowFrameMarks = settings.wallpaperShowFrameMarks
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(palette.buttonCornerRadius))
                        .background(palette.surface.copy(alpha = 0.85f))
                        .border(1.dp, palette.borderStrong, RoundedCornerShape(palette.buttonCornerRadius))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (settings.wallpaperInteractiveRipples) "PREVIEW // TAP RIPPLE" else "PREVIEW // STATIC",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.ink
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(palette.buttonCornerRadius))
                        .background(
                            if (state.isLiveWallpaperActive) palette.accent else palette.surface.copy(alpha = 0.85f)
                        )
                        .border(
                            1.dp,
                            if (state.isLiveWallpaperActive) palette.accent else palette.borderStrong,
                            RoundedCornerShape(palette.buttonCornerRadius)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (state.isLiveWallpaperActive) "LIVE ACTIVE" else "SYNCED: ${state.effectivePolicy.effectiveThemeId.shortCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isLiveWallpaperActive) palette.onAccent else palette.inkMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 2. Style Selector (5 procedural styles)
        Text(
            text = "PROCEDURAL STYLE",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            WallpaperStyle.entries.forEach { style ->
                val selected = settings.wallpaperStyle == style
                val rowShape = RoundedCornerShape(palette.iconCornerRadius)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(if (selected) palette.surfaceElevated else palette.background)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) palette.accent else palette.border,
                            shape = rowShape
                        )
                        .clickable { onSelectStyle(style) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${style.displayName} // ${style.shortCode}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.ink
                        )
                        Text(
                            text = style.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (selected) "[*]" else "[ ]",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) palette.accent else palette.inkMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        // 3. Apply Actions (Live Wallpaper + Zero-Battery Static Lock/Home)
        MonoHardwareKey(
            label = if (state.isLiveWallpaperActive) {
                "LIVE WALLPAPER ACTIVE // CONFIGURE"
            } else {
                "SET INTERACTIVE LIVE WALLPAPER"
            },
            onClick = onOpenLiveWallpaperPicker,
            accent = !state.isLiveWallpaperActive,
            filled = state.isLiveWallpaperActive,
            hapticsEnabled = settings.hapticsEnabled,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "STATIC EXPORT (0% BATTERY — IDEAL FOR LOCK SCREEN & TABLETS)",
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WallpaperTarget.entries.forEach { target ->
                MonoHardwareKey(
                    label = if (state.isApplyingWallpaper) "..." else "SET ${target.displayName}",
                    onClick = { onApplyStaticWallpaper(target) },
                    enabled = !state.isApplyingWallpaper,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        // 4. Home Screen Backdrop Mode
        Text(
            text = "HOME LAUNCHER BACKDROP",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HomeBackdropMode.entries.forEach { mode ->
                MonoHardwareKey(
                    label = mode.shortCode,
                    onClick = { onSelectHomeBackdropMode(mode) },
                    filled = settings.homeBackdropMode == mode,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = settings.homeBackdropMode.subtitle.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkMuted
        )

        if (settings.homeBackdropMode != HomeBackdropMode.CLASSIC_DOTS) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "HOME WALLPAPER DIM SCRIM (${settings.homeWallpaperDimPercent}%)",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf(0, 15, 30, 45, 60).forEach { pct ->
                    MonoHardwareKey(
                        label = "${pct}%",
                        onClick = { onSelectHomeWallpaperDim(pct) },
                        filled = settings.homeWallpaperDimPercent == pct,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        StudioToggleRow(
            title = "CORNER FRAME MARKS & THEME TAG",
            checked = settings.wallpaperShowFrameMarks,
            onToggle = { onUpdateFlags(!settings.wallpaperShowFrameMarks, null, null) }
        )
        StudioToggleRow(
            title = "TOUCH RIPPLES & PARALLAX (LIVE)",
            checked = settings.wallpaperInteractiveRipples,
            onToggle = { onUpdateFlags(null, !settings.wallpaperInteractiveRipples, null) }
        )
        StudioToggleRow(
            title = "AUTO-SYNC STATIC ON THEME CHANGE",
            checked = settings.wallpaperAutoSyncStatic,
            onToggle = { onUpdateFlags(null, null, !settings.wallpaperAutoSyncStatic) }
        )
    }
}

@Composable
fun KeyboardStudioCard(
    state: LauncherUiState,
    onSelectLanguage: (KeyboardLanguage) -> Unit,
    onSelectHeight: (KeyboardHeightPreset) -> Unit,
    onUpdateFlags: (
        showNumberRow: Boolean?,
        persianDigits: Boolean?,
        soundEnabled: Boolean?,
        hapticsEnabled: Boolean?,
        showDotBackdrop: Boolean?,
        autoCapitalize: Boolean?
    ) -> Unit,
    onUpdateErgonomics: (
        compactPersianRow: Boolean?,
        hapticStrength: KeyboardHapticStrength?,
        longPressDelayMs: Int?
    ) -> Unit = { _, _, _ -> },
    onToggleSuggestions: () -> Unit = {},
    onClearUserWords: () -> Unit = {},
    onOpenEnableKeyboardSettings: () -> Unit,
    onOpenKeyboardPicker: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val strings = LocalAppStrings.current
    val settings = state.settings
    val kbStatus = state.keyboardStatus
    var testInputText by remember { mutableStateOf("") }

    MonoCard(emphasized = kbStatus.isSelectedDefault) {
        // 1. Live System Keyboard Status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                DotStatusIndicator(active = kbStatus.isSelectedDefault, size = 9.dp)
                Column {
                    Text(
                        text = when {
                            kbStatus.isSelectedDefault -> "ACTIVE // MOONMARK KEYBOARD"
                            kbStatus.isEnabled -> "ENABLED // NOT SELECTED YET"
                            else -> "NOT ENABLED IN ANDROID YET"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (kbStatus.isSelectedDefault) palette.ink else palette.accent
                    )
                    Text(
                        text = "AUTO-SYNCED TO ${state.effectivePolicy.effectiveThemeId.displayName} + ${settings.bodyFont.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. Two-Step Setup Hardware Keys
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonoHardwareKey(
                label = if (kbStatus.isEnabled) "1. ENABLED ✓" else "1. ENABLE IME",
                onClick = onOpenEnableKeyboardSettings,
                accent = !kbStatus.isEnabled,
                filled = kbStatus.isEnabled,
                compact = true,
                hapticsEnabled = settings.hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
            MonoHardwareKey(
                label = if (kbStatus.isSelectedDefault) "2. ACTIVE ✓" else "2. SELECT IME",
                onClick = onOpenKeyboardPicker,
                accent = kbStatus.isEnabled && !kbStatus.isSelectedDefault,
                filled = kbStatus.isSelectedDefault,
                compact = true,
                hapticsEnabled = settings.hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3. Built-In Live Test Typing Sandbox
        Text(
            text = "LIVE TEST PAD (TAP TO TEST EN / فارسی / نیم‌فاصله)",
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val boxShape = RoundedCornerShape(palette.iconCornerRadius)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(boxShape)
                    .background(palette.background)
                    .border(1.dp, palette.borderStrong, boxShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (testInputText.isEmpty()) {
                    val hint = "TAP TO TYPE HERE // سلام MOONMARK..."
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodyMedium.forBilingualText(hint),
                        color = palette.inkMuted
                    )
                }
                BasicTextField(
                    value = testInputText,
                    onValueChange = { testInputText = it },
                    textStyle = MaterialTheme.typography.bodyMedium
                        .forBilingualText(testInputText)
                        .copy(color = palette.ink),
                    cursorBrush = SolidColor(palette.accent),
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (testInputText.isNotEmpty()) {
                MonoHardwareKey(
                    label = "CLR",
                    onClick = { testInputText = "" },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        // 4. Default Language & Key Height
        Text(
            text = "DEFAULT STARTUP LANGUAGE",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KeyboardLanguage.entries.forEach { lang ->
                MonoHardwareKey(
                    label = "${lang.displayName} (${lang.nativeLabel})",
                    onClick = { onSelectLanguage(lang) },
                    filled = settings.keyboardDefaultLanguage == lang,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "KEY HEIGHT PRESET",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            KeyboardHeightPreset.entries.forEach { preset ->
                MonoHardwareKey(
                    label = preset.displayName,
                    onClick = { onSelectHeight(preset) },
                    filled = settings.keyboardHeightPreset == preset,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        StudioToggleRow(
            title = "PERSISTENT NUMBER ROW (1-0 / ۱-۰)",
            checked = settings.keyboardShowNumberRow,
            onToggle = { onUpdateFlags(!settings.keyboardShowNumberRow, null, null, null, null, null) }
        )
        StudioToggleRow(
            title = "PERSIAN DIGITS IN FA MODE (۱۲۳)",
            checked = settings.keyboardPersianDigits,
            onToggle = { onUpdateFlags(null, !settings.keyboardPersianDigits, null, null, null, null) }
        )
        StudioToggleRow(
            title = "KEYBOARD DOT-MATRIX BACKDROP",
            checked = settings.keyboardShowDotBackdrop,
            onToggle = { onUpdateFlags(null, null, null, null, !settings.keyboardShowDotBackdrop, null) }
        )
        StudioToggleRow(
            title = "RETRO HARDWARE KEY CLICK SFX",
            checked = settings.keyboardSoundEnabled,
            onToggle = { onUpdateFlags(null, null, !settings.keyboardSoundEnabled, null, null, null) }
        )
        StudioToggleRow(
            title = "KEYBOARD HAPTIC FEEDBACK",
            checked = settings.keyboardHapticsEnabled,
            onToggle = { onUpdateFlags(null, null, null, !settings.keyboardHapticsEnabled, null, null) }
        )
        StudioToggleRow(
            title = "AUTO-CAPITALIZE SENTENCES (EN)",
            checked = settings.keyboardAutoCapitalize,
            onToggle = { onUpdateFlags(null, null, null, null, null, !settings.keyboardAutoCapitalize) }
        )
        StudioToggleRow(
            title = "COMPACT 11-KEY PERSIAN ROW (WIDER KEYS)",
            checked = settings.keyboardCompactPersianRow,
            onToggle = { onUpdateErgonomics(!settings.keyboardCompactPersianRow, null, null) }
        )
        StudioToggleRow(
            title = strings.kbSuggestionsToggle,
            checked = settings.keyboardSuggestionsEnabled,
            onToggle = onToggleSuggestions
        )
        if (settings.keyboardSuggestionsEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dictText = "${strings.kbLearnedWordsPrefix} ${settings.keyboardUserWords.size}"
                Text(
                    text = dictText,
                    style = MaterialTheme.typography.labelSmall.forBilingualText(dictText),
                    color = palette.inkMuted,
                    modifier = Modifier.weight(1f)
                )
                if (settings.keyboardUserWords.isNotEmpty()) {
                    MonoHardwareKey(
                        label = strings.btnClear,
                        onClick = onClearUserWords,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "HAPTIC STRENGTH",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            KeyboardHapticStrength.entries.forEach { strength ->
                MonoHardwareKey(
                    label = strength.shortCode,
                    onClick = { onUpdateErgonomics(null, strength, null) },
                    filled = settings.keyboardHapticStrength == strength,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "LONG-PRESS POPUP DELAY (${settings.keyboardLongPressDelayMs} MS)",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(250, 360, 500).forEach { delayMs ->
                MonoHardwareKey(
                    label = "${delayMs}MS",
                    onClick = { onUpdateErgonomics(null, null, delayMs) },
                    filled = settings.keyboardLongPressDelayMs == delayMs,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "PRO GESTURES: SLIDE SPACE = CURSOR // SHIFT+SPACE = SELECT // SWIPE ⌫ = WORD DEL // TAP CLIP = 5-ITEM DRAWER // HOLD LANG = IME",
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkMuted
        )
    }
}

@Composable
private fun StudioToggleRow(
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
            style = MaterialTheme.typography.labelMedium.forBilingualText(title),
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
