package dev.moonmark.launcher.ui.vault

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import kotlinx.coroutines.delay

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
    failedAttempts: Int,
    lockoutUntilElapsedMs: Long,
    isVerifyingPin: Boolean,
    onPlayKeySound: () -> Unit,
    onSubmitPin: (String) -> Unit,
    onSetupPin: (String) -> Unit,
    onSetupMismatch: () -> Unit,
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
            .pointerInput(Unit) { detectTapGestures {} },
        contentAlignment = Alignment.Center
    ) {
        DotMatrixBackdrop(
            enabled = settings.showPixelGridOverlay,
            density = settings.dotGridDensity
        )

        when (mode) {
            VaultUiMode.PIN_CHALLENGE -> VaultPinPad(
                isSetupMode = !settings.hasVaultPin,
                failedAttempts = failedAttempts,
                lockoutUntilElapsedMs = lockoutUntilElapsedMs,
                isVerifying = isVerifyingPin,
                hapticsEnabled = settings.hapticsEnabled,
                onPlayKeySound = onPlayKeySound,
                onSubmitPin = onSubmitPin,
                onSetupPin = onSetupPin,
                onSetupMismatch = onSetupMismatch,
                onClose = onClose
            )

            VaultUiMode.UNLOCKED -> VaultUnlockedView(
                vaultedApps = vaultedApps,
                allApps = allApps,
                settings = settings,
                iconCache = iconCache,
                onPlayKeySound = onPlayKeySound,
                onSetupMismatch = onSetupMismatch,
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
    isSetupMode: Boolean,
    failedAttempts: Int,
    lockoutUntilElapsedMs: Long,
    isVerifying: Boolean,
    hapticsEnabled: Boolean,
    onPlayKeySound: () -> Unit,
    onSubmitPin: (String) -> Unit,
    onSetupPin: (String) -> Unit,
    onSetupMismatch: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val haptics = LocalHapticFeedback.current
    var entered by remember(isSetupMode) { mutableStateOf("") }
    var firstDraft by remember(isSetupMode) { mutableStateOf<String?>(null) }
    var setupError by remember(isSetupMode) { mutableStateOf(false) }
    var isSavingSetup by remember(isSetupMode) { mutableStateOf(false) }
    var nowElapsedMs by remember { mutableStateOf(SystemClock.elapsedRealtime()) }

    val lockoutRemainingSec = ((lockoutUntilElapsedMs - nowElapsedMs).coerceAtLeast(0L) + 999L) / 1000L
    val isLockedOut = !isSetupMode && lockoutRemainingSec > 0L
    val keypadDisabled = isLockedOut || isVerifying || isSavingSetup

    LaunchedEffect(lockoutUntilElapsedMs) {
        while (SystemClock.elapsedRealtime() < lockoutUntilElapsedMs) {
            nowElapsedMs = SystemClock.elapsedRealtime()
            delay(500L)
        }
        nowElapsedMs = SystemClock.elapsedRealtime()
    }

    LaunchedEffect(failedAttempts) {
        if (!isSetupMode && failedAttempts > 0) {
            entered = ""
            nowElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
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
                    text = if (isSetupMode) "PRIVATE VAULT // SETUP" else "PRIVATE VAULT // PIN",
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
            val promptLabel = when {
                isSavingSetup -> "SECURING PASSCODE..."
                isVerifying -> "VERIFYING PASSCODE..."
                isSetupMode && firstDraft == null -> "CREATE A 4-DIGIT VAULT PASSCODE"
                isSetupMode -> "CONFIRM YOUR 4-DIGIT PASSCODE"
                isLockedOut -> "TOO MANY ATTEMPTS // WAIT ${lockoutRemainingSec}S"
                else -> "ENTER 4-DIGIT VAULT PASSCODE"
            }
            Text(
                text = promptLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (isLockedOut) palette.accentText else palette.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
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
                                if (i == entered.length && !keypadDisabled) palette.accent else palette.borderStrong,
                                shape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (filled) "*" else "_",
                            fontFamily = fonts.displayFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (filled) palette.background else palette.inkMuted
                        )
                    }
                }
            }
            when {
                setupError -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "PASSCODES DID NOT MATCH // TRY AGAIN",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                !isSetupMode && failedAttempts > 0 -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isLockedOut) {
                            "LOCKED FOR ${lockoutRemainingSec}S ($failedAttempts FAILED)"
                        } else {
                            "INCORRECT PIN ($failedAttempts)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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
                                .semantics {
                                    role = Role.Button
                                    contentDescription = when (label) {
                                        "CLR" -> "Clear passcode"
                                        "DEL" -> "Delete last digit"
                                        else -> "Digit $label"
                                    }
                                }
                                .clickable(enabled = !keypadDisabled) {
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
                                            } else if (isSetupMode) {
                                                val prev = firstDraft
                                                if (prev == null) {
                                                    onPlayKeySound()
                                                    firstDraft = candidate
                                                    entered = ""
                                                    setupError = false
                                                } else if (prev == candidate) {
                                                    entered = candidate
                                                    setupError = false
                                                    isSavingSetup = true
                                                    onSetupPin(candidate)
                                                } else {
                                                    entered = ""
                                                    firstDraft = null
                                                    setupError = true
                                                    onSetupMismatch()
                                                }
                                            } else {
                                                entered = candidate
                                                onSubmitPin(candidate)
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
                                color = if (keypadDisabled) palette.inkMuted.copy(alpha = 0.45f)
                                else if (isAction) palette.inkMuted else palette.ink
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
    onSetupMismatch: () -> Unit,
    onUpdateVaultPin: (String) -> Unit,
    onLaunchVaultApp: (AppEntry) -> Unit,
    onToggleVaultApp: (AppEntry, Boolean) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    var showManageApps by remember { mutableStateOf(false) }
    var showPinSetter by remember { mutableStateOf(!settings.hasVaultPin) }
    var firstPinDraft by remember { mutableStateOf<String?>(null) }
    var newPinDraft by remember { mutableStateOf("") }
    var pinChangeError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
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
                FolderGlyphArt(glyph = FolderGlyph.LOCK, size = 20.dp)
                Text(
                    text = "PRIVATE VAULT [${vaultedApps.size}]",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
                    label = if (settings.hasVaultPin) "PIN" else "SET PIN",
                    onClick = {
                        onPlayKeySound()
                        showPinSetter = !showPinSetter
                        firstPinDraft = null
                        newPinDraft = ""
                        pinChangeError = false
                    },
                    filled = showPinSetter,
                    accent = !settings.hasVaultPin && !showPinSetter,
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
                val masked = "*".repeat(newPinDraft.length).padEnd(4, '_')
                val headerText = when {
                    pinChangeError -> "MISMATCH // RE-ENTER 4-DIGIT PIN: $masked"
                    firstPinDraft == null -> if (settings.hasVaultPin) "NEW 4-DIGIT PIN: $masked" else "SET FALLBACK PIN: $masked"
                    else -> "CONFIRM 4-DIGIT PIN: $masked"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = headerText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (pinChangeError) palette.accentText else palette.ink,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MonoHardwareKey(
                            label = "DEL",
                            onClick = {
                                onPlayKeySound()
                                newPinDraft = newPinDraft.dropLast(1)
                            },
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled
                        )
                        MonoHardwareKey(
                            label = "X",
                            onClick = {
                                onPlayKeySound()
                                firstPinDraft = null
                                newPinDraft = ""
                                pinChangeError = false
                                showPinSetter = false
                            },
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("12345", "67890").forEach { rowDigits ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowDigits.forEach { d ->
                                MonoHardwareKey(
                                    label = d.toString(),
                                    onClick = {
                                        if (newPinDraft.length < 4) {
                                            val next = newPinDraft + d
                                            if (next.length < 4) {
                                                onPlayKeySound()
                                                newPinDraft = next
                                                pinChangeError = false
                                            } else {
                                                val prev = firstPinDraft
                                                if (prev == null) {
                                                    onPlayKeySound()
                                                    firstPinDraft = next
                                                    newPinDraft = ""
                                                    pinChangeError = false
                                                } else if (prev == next) {
                                                    onUpdateVaultPin(next)
                                                    firstPinDraft = null
                                                    newPinDraft = ""
                                                    pinChangeError = false
                                                    showPinSetter = false
                                                } else {
                                                    firstPinDraft = null
                                                    newPinDraft = ""
                                                    pinChangeError = true
                                                    onSetupMismatch()
                                                }
                                            }
                                        }
                                    },
                                    hapticsEnabled = settings.hapticsEnabled,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!showManageApps) {
                if (vaultedApps.isEmpty()) {
                    item(key = "vault_empty") {
                        MonoCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "VAULT IS EMPTY.",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.ink
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "TAP + APPS ABOVE OR LONG-PRESS ANY APP IN A-Z TO LOCK IT INSIDE THIS PRIVATE VAULT (HIDDEN FROM HOME, FOLDERS, DIGEST & SEARCH).",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                        }
                    }
                } else {
                    items(vaultedApps, key = { it.componentKey }) { app ->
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
                                liteMode = settings.litePerformanceMode,
                                preferNativeMonochrome = settings.preferNativeMonochromeIcons,
                                iconPackPackage = settings.selectedIconPackPackage,
                                dynamicIconsEnabled = settings.dynamicIconsEnabled,
                                calendarMode = settings.calendarDisplayMode,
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
                items(allApps, key = { "manage_${it.componentKey}" }) { app ->
                    val inside = app.componentKey in settings.vaultedComponents
                    val shape = RoundedCornerShape(palette.iconCornerRadius)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (inside) palette.surfaceElevated else palette.surface)
                            .border(1.dp, if (inside) palette.accent else palette.border, shape)
                            .clickable { onToggleVaultApp(app, !inside) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            color = if (inside) palette.accentText else palette.inkMuted
                        )
                    }
                }
            }
        }
    }
}
