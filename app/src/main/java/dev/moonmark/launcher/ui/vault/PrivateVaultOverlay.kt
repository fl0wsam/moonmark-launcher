package dev.moonmark.launcher.ui.vault

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.moonmark.launcher.icon.AppIconCache
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.FolderGlyph
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.theme.LocalLauncherFonts
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.ui.components.DotMatrixBackdrop
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelAppIcon
import dev.moonmark.launcher.ui.components.PixelDivider
import dev.moonmark.launcher.ui.home.FolderGlyphArt

enum class VaultUiMode {
    CLOSED,
    PIN_CHALLENGE,
    UNLOCKED
}

@Composable
fun PrivateVaultOverlay(
    mode: VaultUiMode,
    vaultedApps: List<AppEntry>,
    allApps: List<AppEntry>,
    settings: LauncherSettings,
    iconCache: AppIconCache?,
    onPlayKeySound: () -> Unit,
    onPinVerified: () -> Unit,
    onPinMismatch: () -> Unit,
    onUpdateVaultPin: (String) -> Unit,
    onLaunchVaultApp: (AppEntry) -> Unit,
    onToggleVaultApp: (AppEntry, Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        DotMatrixBackdrop(
            enabled = settings.showPixelGridOverlay,
            density = settings.dotGridDensity
        )

        when (mode) {
            VaultUiMode.PIN_CHALLENGE -> VaultPinPad(
                expectedPin = settings.vaultPin,
                hapticsEnabled = settings.hapticsEnabled,
                onPlayKeySound = onPlayKeySound,
                onVerified = onPinVerified,
                onMismatch = onPinMismatch,
                onClose = onClose
            )

            VaultUiMode.UNLOCKED -> VaultUnlockedView(
                vaultedApps = vaultedApps,
                allApps = allApps,
                settings = settings,
                iconCache = iconCache,
                onPlayKeySound = onPlayKeySound,
                onUpdateVaultPin = onUpdateVaultPin,
                onLaunchVaultApp = onLaunchVaultApp,
                onToggleVaultApp = onToggleVaultApp,
                onClose = onClose
            )

            VaultUiMode.CLOSED -> Unit
        }
    }
}

@Composable
private fun VaultPinPad(
    expectedPin: String,
    hapticsEnabled: Boolean,
    onPlayKeySound: () -> Unit,
    onVerified: () -> Unit,
    onMismatch: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val haptics = LocalHapticFeedback.current
    var entered by remember { mutableStateOf("") }
    var wrongAttempts by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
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
                FolderGlyphArt(glyph = FolderGlyph.LOCK, size = 20.dp)
                Text(
                    text = "PRIVATE VAULT // PIN",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink
                )
            }
            MonoHardwareKey(
                label = "ESC",
                onClick = onClose,
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
        }

        MonoCard(
            modifier = Modifier.fillMaxWidth(),
            emphasized = true,
            contentPadding = PaddingValues(18.dp)
        ) {
            Text(
                text = "ENTER 4-DIGIT VAULT PASSCODE",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (expectedPin == "0000") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "DEFAULT PIN: 0000 (CHANGEABLE INSIDE VAULT)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val shape = RoundedCornerShape(palette.iconCornerRadius)
                for (i in 0 until 4) {
                    val filled = i < entered.length
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(shape)
                            .background(if (filled) palette.ink else palette.surfaceElevated)
                            .border(
                                1.5.dp,
                                if (i == entered.length) palette.accent else palette.borderStrong,
                                shape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (filled) "●" else "_",
                            fontFamily = fonts.displayFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (filled) palette.background else palette.inkMuted
                        )
                    }
                }
            }
            if (wrongAttempts > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "INCORRECT PIN ($wrongAttempts)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("CLR", "0", "DEL")
            )
            val keyShape = RoundedCornerShape(if (palette.isRetroSquare) 4.dp else 14.dp)
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { label ->
                        val isAction = label.length > 1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(keyShape)
                                .background(if (isAction) palette.surface else palette.surfaceElevated)
                                .border(1.dp, palette.borderStrong, keyShape)
                                .clickable {
                                    if (hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    when (label) {
                                        "CLR" -> {
                                            onPlayKeySound()
                                            entered = ""
                                        }
                                        "DEL" -> {
                                            onPlayKeySound()
                                            entered = entered.dropLast(1)
                                        }
                                        else -> {
                                            val candidate = entered + label
                                            if (candidate.length < 4) {
                                                onPlayKeySound()
                                                entered = candidate
                                            } else if (candidate == expectedPin) {
                                                entered = ""
                                                onVerified()
                                            } else {
                                                entered = ""
                                                wrongAttempts++
                                                onMismatch()
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontFamily = if (isAction) fonts.bodyFamily else fonts.displayFamily,
                                style = if (isAction) MaterialTheme.typography.labelLarge else MaterialTheme.typography.headlineMedium,
                                color = if (isAction) palette.inkMuted else palette.ink
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultUnlockedView(
    vaultedApps: List<AppEntry>,
    allApps: List<AppEntry>,
    settings: LauncherSettings,
    iconCache: AppIconCache?,
    onPlayKeySound: () -> Unit,
    onUpdateVaultPin: (String) -> Unit,
    onLaunchVaultApp: (AppEntry) -> Unit,
    onToggleVaultApp: (AppEntry, Boolean) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    var showManageApps by remember { mutableStateOf(false) }
    var showPinSetter by remember { mutableStateOf(false) }
    var newPinDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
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
                FolderGlyphArt(glyph = FolderGlyph.LOCK, size = 20.dp)
                Text(
                    text = "PRIVATE VAULT [${vaultedApps.size}]",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonoHardwareKey(
                    label = if (showManageApps) "DONE" else "+ APPS",
                    onClick = {
                        onPlayKeySound()
                        showManageApps = !showManageApps
                    },
                    filled = showManageApps,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = "PIN",
                    onClick = {
                        onPlayKeySound()
                        showPinSetter = !showPinSetter
                        newPinDraft = ""
                    },
                    filled = showPinSetter,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = "LOCK",
                    onClick = onClose,
                    accent = true,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        }

        AnimatedVisibility(visible = showPinSetter) {
            MonoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                contentPadding = PaddingValues(12.dp)
            ) {
                Text(
                    text = "SET NEW 4-DIGIT FALLBACK PIN: ${newPinDraft.padEnd(4, '_')}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.ink
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ("0123456789").forEach { d ->
                        MonoHardwareKey(
                            label = d.toString(),
                            onClick = {
                                onPlayKeySound()
                                if (newPinDraft.length < 4) {
                                    newPinDraft += d
                                    if (newPinDraft.length == 4) {
                                        onUpdateVaultPin(newPinDraft)
                                        showPinSetter = false
                                    }
                                }
                            },
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!showManageApps) {
                if (vaultedApps.isEmpty()) {
                    MonoCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "VAULT IS EMPTY.",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.ink
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "TAP + APPS ABOVE OR LONG-PRESS ANY APP IN A-Z TO LOCK IT INSIDE THIS PRIVATE VAULT (HIDDEN FROM HOME, FOLDERS & SEARCH).",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                } else {
                    vaultedApps.forEach { app ->
                        val shape = RoundedCornerShape(palette.iconCornerRadius)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(palette.surface)
                                .border(1.dp, palette.borderStrong, shape)
                                .clickable { onLaunchVaultApp(app) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PixelAppIcon(
                                app = app,
                                iconStyle = settings.iconStyle,
                                iconCache = iconCache,
                                pixelGridSize = settings.pixelIconGridSize,
                                customGlyphName = settings.customAppGlyphs[app.componentKey],
                                size = 40.dp
                            )
                            Text(
                                text = settings.displayLabelFor(app).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            MonoHardwareKey(
                                label = "UNVAULT",
                                onClick = { onToggleVaultApp(app, false) },
                                compact = true,
                                hapticsEnabled = settings.hapticsEnabled
                            )
                        }
                    }
                }
            } else {
                allApps.forEach { app ->
                    val inside = app.componentKey in settings.vaultedComponents
                    val shape = RoundedCornerShape(palette.iconCornerRadius)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (inside) palette.surfaceElevated else palette.surface)
                            .border(1.dp, if (inside) palette.accent else palette.border, shape)
                            .clickable { onToggleVaultApp(app, !inside) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = settings.displayLabelFor(app).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (inside) "[ VAULTED ]" else "[ + LOCK ]",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (inside) palette.accent else palette.inkMuted
                        )
                    }
                }
            }
        }
    }
}
