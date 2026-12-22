package dev.moonmark.launcher.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.moonmark.launcher.model.AppLanguageMode
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.model.WallpaperTarget
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherFonts
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.theme.paletteFor
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.components.DotStatusIndicator
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelDivider
import dev.moonmark.launcher.ui.components.PixelProgressBar

/**
 * 30-Second First-Run Setup Wizard for MOONMARK Launcher, Wallpaper & Keyboard.
 */
@Composable
fun SetupWizardOverlay(
    state: LauncherUiState,
    onSelectTheme: (LauncherThemeId) -> Unit,
    onSelectAppLanguageMode: (AppLanguageMode) -> Unit = {},
    onSelectCalendarMode: (CalendarDisplayMode) -> Unit,
    onSelectIconStyle: (LauncherIconStyle) -> Unit,
    onSelectDockMode: (BottomDockMode) -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenLiveWallpaperPicker: () -> Unit,
    onApplyStaticWallpaper: (WallpaperTarget) -> Unit,
    onOpenEnableKeyboard: () -> Unit,
    onOpenKeyboardPicker: () -> Unit,
    onFinish: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val strings = LocalAppStrings.current
    val settings = state.settings
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 3

    BackHandler(enabled = step > 0) {
        step = (step - 1).coerceAtLeast(0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.80f))
            .pointerInput(Unit) { detectTapGestures {} }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        MonoCard(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth(),
            emphasized = true,
            contentPadding = PaddingValues(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DotStatusIndicator(active = true, size = 9.dp)
                    val wizHdr = "${strings.wizardTitlePrefix} [${step + 1}/$totalSteps]"
                    Text(
                        text = wizHdr,
                        style = MaterialTheme.typography.titleSmall.forBilingualText(wizHdr),
                        color = palette.ink
                    )
                }
                MonoHardwareKey(
                    label = strings.btnSkip,
                    onClick = onFinish,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            PixelProgressBar(
                progress = (step + 1).toFloat() / totalSteps.toFloat(),
                segments = 12,
                accentFill = true
            )
            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (step) {
                    0 -> {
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
                        Text(
                            text = "01 // PICK YOUR VISUAL SIGNATURE",
                            fontFamily = fonts.displayFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.ink
                        )
                        Text(
                            text = "THIS THEME AUTOMATICALLY SYNCS ACROSS LAUNCHER, WALLPAPER & KEYBOARD.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                        LauncherThemeId.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { tid ->
                                    val preview = remember(tid) { paletteFor(tid) }
                                    val selected = settings.themeId == tid
                                    val shape = RoundedCornerShape(preview.cardCornerRadius.coerceAtMost(12.dp))
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(shape)
                                            .background(preview.background)
                                            .border(
                                                if (selected) 2.dp else 1.dp,
                                                if (selected) palette.accent else preview.borderStrong,
                                                shape
                                            )
                                            .clickable { onSelectTheme(tid) }
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(if (preview.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape)
                                                        .background(preview.ink)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(if (preview.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape)
                                                        .background(preview.accent)
                                                )
                                            }
                                            if (selected) {
                                                Text(
                                                    text = "ON",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = preview.accent
                                                )
                                            }
                                        }
                                        Text(
                                            text = tid.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = preview.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        Text(
                            text = "02 // CALENDAR, ICONS & DOCK",
                            fontFamily = fonts.displayFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.ink
                        )
                        Text(
                            text = "CALENDAR DISPLAY",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CalendarDisplayMode.entries.forEach { mode ->
                                MonoHardwareKey(
                                    label = mode.shortCode,
                                    onClick = { onSelectCalendarMode(mode) },
                                    filled = settings.calendarDisplayMode == mode,
                                    compact = true,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        PixelDivider()
                        Text(
                            text = "ICON STYLE (ANDROID 13+ MONOCHROME READY)",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                LauncherIconStyle.MONOCHROME,
                                LauncherIconStyle.PIXEL_GLYPH,
                                LauncherIconStyle.PIXEL_1BIT
                            ).forEach { style ->
                                MonoHardwareKey(
                                    label = style.shortCode,
                                    onClick = { onSelectIconStyle(style) },
                                    filled = settings.iconStyle == style,
                                    compact = true,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        PixelDivider()
                        Text(
                            text = "BOTTOM DOCK STYLE",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BottomDockMode.entries.forEach { dock ->
                                MonoHardwareKey(
                                    label = dock.displayName,
                                    onClick = { onSelectDockMode(dock) },
                                    filled = settings.bottomDockMode == dock,
                                    compact = true,
                                    hapticsEnabled = settings.hapticsEnabled,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "03 // ACTIVATE FULL SUITE",
                            fontFamily = fonts.displayFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.ink
                        )
                        Text(
                            text = "ONE-TAP ACTIVATION FOR HOME LAUNCHER, MATCHING WALLPAPER & BILINGUAL KEYBOARD.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )

                        MonoHardwareKey(
                            label = if (state.isDefaultLauncher) "HOME LAUNCHER ACTIVE ✓" else "1. SET MOONMARK AS DEFAULT HOME",
                            onClick = onOpenHomeSettings,
                            accent = !state.isDefaultLauncher,
                            filled = state.isDefaultLauncher,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MonoHardwareKey(
                                label = if (state.isLiveWallpaperActive) "LIVE WP ✓" else "SET LIVE WP",
                                onClick = onOpenLiveWallpaperPicker,
                                filled = state.isLiveWallpaperActive,
                                compact = true,
                                hapticsEnabled = settings.hapticsEnabled,
                                modifier = Modifier.weight(1f)
                            )
                            MonoHardwareKey(
                                label = "STATIC LOCK+HOME",
                                onClick = { onApplyStaticWallpaper(WallpaperTarget.BOTH) },
                                compact = true,
                                hapticsEnabled = settings.hapticsEnabled,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MonoHardwareKey(
                                label = if (state.keyboardStatus.isEnabled) "IME ON ✓" else "ENABLE KEYBOARD",
                                onClick = onOpenEnableKeyboard,
                                filled = state.keyboardStatus.isEnabled,
                                compact = true,
                                hapticsEnabled = settings.hapticsEnabled,
                                modifier = Modifier.weight(1f)
                            )
                            MonoHardwareKey(
                                label = if (state.keyboardStatus.isSelectedDefault) "IME ACTIVE ✓" else "SELECT KEYBOARD",
                                onClick = onOpenKeyboardPicker,
                                filled = state.keyboardStatus.isSelectedDefault,
                                compact = true,
                                hapticsEnabled = settings.hapticsEnabled,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            PixelDivider()
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (step > 0) {
                    MonoHardwareKey(
                        label = strings.btnBack,
                        onClick = { step-- },
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }
                MonoHardwareKey(
                    label = if (step < totalSteps - 1) strings.btnNext else strings.btnEnterMoonmark,
                    onClick = {
                        if (step < totalSteps - 1) step++ else onFinish()
                    },
                    accent = step == totalSteps - 1,
                    filled = step < totalSteps - 1,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1.4f)
                )
            }
        }
    }
}
