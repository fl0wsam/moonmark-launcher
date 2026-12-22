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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.moonmark.launcher.BuildConfig
import dev.moonmark.launcher.domain.DetoxStatsLogic
import dev.moonmark.launcher.domain.FocusScheduleLogic
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.AppUpdateStatus
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelDivider
import dev.moonmark.launcher.ui.components.PixelProgressBar
import kotlin.math.roundToInt

@Composable
internal fun FrictionDetoxSectionCard(
    state: LauncherUiState,
    onSelectFrictionMode: (FrictionMode) -> Unit,
    onSelectFrictionLength: (Int) -> Unit,
    onSelectFrictionCooldown: (Int) -> Unit,
    onRequestPostNotifications: () -> Unit,
    onToggleWorkProfile: () -> Unit,
    onCycleWorkWindow: () -> Unit,
    onCycleWorkTheme: () -> Unit,
    onToggleNightDetox: () -> Unit,
    onCycleNightWindow: () -> Unit,
    onCycleNightTheme: () -> Unit,
    onToggleIntentBudget: () -> Unit,
    onClearAllDailyLimits: () -> Unit = {}
) {
    val palette = LocalLauncherPalette.current
    val strings = LocalAppStrings.current
    val settings = state.settings
    MonoCard {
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

        // 7-Day Detox History Pixel Bar Chart
        val sevenDays = remember(settings.detoxHistory7d) {
            DetoxStatsLogic.lastSevenDays(settings.detoxHistory7d)
        }
        val maxResisted = (sevenDays.maxOfOrNull { it.resisted } ?: 0).coerceAtLeast(1)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = strings.detox7DayTitle,
            style = MaterialTheme.typography.labelSmall.forBilingualText(strings.detox7DayTitle),
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            sevenDays.forEach { rec ->
                val frac = (rec.resisted.toFloat() / maxResisted.toFloat()).coerceIn(0f, 1f)
                val barHeight = (6 + (frac * 24f)).dp
                val dayShort = rec.dateIso.takeLast(2)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = if (rec.resisted > 0) "${rec.resisted}" else "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (rec.resisted > 0) palette.accentText else palette.inkMuted
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height(barHeight)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (rec.resisted > 0) palette.accent else palette.border)
                    )
                    Text(
                        text = dayShort,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val limHdr = "${strings.dailyLimitsActiveTitle} [${settings.appDailyLimitsMinutes.size}]"
                Text(
                    text = limHdr,
                    style = MaterialTheme.typography.labelMedium.forBilingualText(limHdr),
                    color = palette.ink
                )
                Text(
                    text = "LONG-PRESS ANY APP TO SET 15M / 30M / 60M DAILY LIMIT",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
            if (settings.appDailyLimitsMinutes.isNotEmpty()) {
                MonoHardwareKey(
                    label = strings.btnClearLimits,
                    onClick = onClearAllDailyLimits,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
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
            onToggle = onToggleIntentBudget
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
}

@Composable
internal fun WidgetBaySectionCard(
    state: LauncherUiState,
    onToggleClockWidget: () -> Unit,
    onToggleTelemetryWidget: () -> Unit,
    onToggleWidgetBay: () -> Unit,
    onToggleWidgetEnabled: (HomeWidgetType) -> Unit,
    onMoveWidget: (HomeWidgetType, Int) -> Unit,
    onCycleWeatherCity: () -> Unit,
    onCycleWorldClock: () -> Unit,
    onSetDailyStepGoal: (Int) -> Unit,
    onOpenNotificationAccess: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    MonoCard {
        SettingsToggleRow(
            title = "DOT-MATRIX CLOCK & DATE",
            checked = settings.showClockWidget,
            onToggle = onToggleClockWidget
        )
        SettingsToggleRow(
            title = "POWER & MINDFUL BREAK TELEMETRY",
            checked = settings.showTelemetryWidget,
            onToggle = onToggleTelemetryWidget
        )
        SettingsToggleRow(
            title = "SWIPEABLE WIDGET BAY (OFF = 32 ESSENTIALS)",
            checked = settings.showWidgetBay,
            onToggle = onToggleWidgetBay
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
                    text = "DAILY STEP GOAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.ink
                )
                Text(
                    text = "${settings.dailyStepGoal} STEPS / DAY",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonoHardwareKey(
                    label = "-1K",
                    onClick = { onSetDailyStepGoal(settings.dailyStepGoal - 1000) },
                    enabled = settings.dailyStepGoal > 1000,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = "+1K",
                    onClick = { onSetDailyStepGoal(settings.dailyStepGoal + 1000) },
                    enabled = settings.dailyStepGoal < 50000,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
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
}

@Composable
internal fun GesturesSearchSectionCard(
    state: LauncherUiState,
    onUpdateGesture: (
        swipeDown: GestureAction?,
        doubleTap: GestureAction?,
        swipeLeft: GestureAction?,
        swipeRight: GestureAction?
    ) -> Unit,
    onSelectHomePressAction: (GestureAction) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onToggleAutoFocusSearch: () -> Unit,
    onToggleAutoLaunchSingle: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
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
            onToggle = onToggleAutoFocusSearch
        )
        SettingsToggleRow(
            title = "AUTO-LAUNCH SINGLE SEARCH MATCH",
            checked = settings.autoLaunchSingleMatch,
            onToggle = onToggleAutoLaunchSingle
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
}

@Composable
internal fun VaultAndHiddenSectionCard(
    state: LauncherUiState,
    onOpenPrivateVault: () -> Unit,
    onUnhideApp: (AppEntry) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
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
                        val label = hidden.label.uppercase()
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall.forBilingualText(label),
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
}

@Composable
internal fun BackupAboutSectionCard(
    state: LauncherUiState,
    onToggleAutoUpdate: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenReleaseNotes: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onClearCrashLog: () -> Unit = {},
    onCrashLogCopied: () -> Unit = {}
) {
    val palette = LocalLauncherPalette.current
    val strings = LocalAppStrings.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val settings = state.settings
    val hapticsEnabled = settings.hapticsEnabled
    val update = state.appUpdate
    val release = update.latestRelease

    MonoCard {
        Text(
            text = "AUTO-UPDATE // GITHUB RELEASES",
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkMuted
        )
        SettingsToggleRow(
            title = "AUTO-UPDATE FROM GITHUB (FL0WSAM/MOONMARK-LAUNCHER)",
            checked = settings.autoUpdateEnabled,
            onToggle = onToggleAutoUpdate
        )

        val statusSummary = when (update.status) {
            AppUpdateStatus.CHECKING -> "CHECKING GITHUB RELEASES..."
            AppUpdateStatus.UP_TO_DATE -> "UP TO DATE // V${BuildConfig.VERSION_NAME}"
            AppUpdateStatus.AVAILABLE -> "NEW VERSION AVAILABLE // ${release?.tagName?.uppercase().orEmpty()}"
            AppUpdateStatus.DOWNLOADING -> {
                val pct = (update.downloadProgress * 100f).roundToInt()
                if (update.totalBytes > 0L) "DOWNLOADING ${release?.tagName?.uppercase().orEmpty()} // $pct%"
                else "DOWNLOADING ${release?.tagName?.uppercase().orEmpty()}..."
            }
            AppUpdateStatus.VERIFYING -> "VERIFYING SHA-256 & PACKAGE SIGNATURE..."
            AppUpdateStatus.READY_TO_INSTALL -> "VERIFIED & READY // ${release?.tagName?.uppercase().orEmpty()}"
            AppUpdateStatus.NEEDS_INSTALL_PERMISSION -> "ALLOW INSTALL UNKNOWN APPS TO APPLY ${release?.tagName?.uppercase().orEmpty()}"
            AppUpdateStatus.INSTALLING -> "INSTALLING ${release?.tagName?.uppercase().orEmpty()}..."
            AppUpdateStatus.ERROR -> update.errorMessage ?: "UPDATE CHECK FAILED"
            AppUpdateStatus.IDLE -> "INSTALLED: V${BuildConfig.VERSION_NAME} // AUTO-CHECK EVERY 6H"
        }

        Text(
            text = statusSummary,
            style = MaterialTheme.typography.labelSmall,
            color = when (update.status) {
                AppUpdateStatus.ERROR,
                AppUpdateStatus.READY_TO_INSTALL,
                AppUpdateStatus.NEEDS_INSTALL_PERMISSION,
                AppUpdateStatus.AVAILABLE -> palette.accentText
                else -> palette.inkMuted
            }
        )

        if (update.status == AppUpdateStatus.DOWNLOADING || update.status == AppUpdateStatus.VERIFYING) {
            Spacer(modifier = Modifier.height(6.dp))
            PixelProgressBar(
                progress = if (update.status == AppUpdateStatus.VERIFYING) 1f else update.downloadProgress,
                segments = 16,
                accentFill = true
            )
        }

        if (release != null && release.releaseNotes.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = release.releaseNotes,
                style = MaterialTheme.typography.labelSmall.forBilingualText(release.releaseNotes),
                color = palette.inkMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (update.status) {
                AppUpdateStatus.READY_TO_INSTALL -> {
                    MonoHardwareKey(
                        label = "INSTALL ${release?.tagName?.uppercase() ?: "UPDATE"}",
                        onClick = onInstallUpdate,
                        accent = true,
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }
                AppUpdateStatus.NEEDS_INSTALL_PERMISSION -> {
                    MonoHardwareKey(
                        label = "ALLOW & INSTALL",
                        onClick = onInstallUpdate,
                        accent = true,
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }
                AppUpdateStatus.CHECKING,
                AppUpdateStatus.DOWNLOADING,
                AppUpdateStatus.VERIFYING,
                AppUpdateStatus.INSTALLING -> {
                    MonoHardwareKey(
                        label = "WORKING...",
                        onClick = {},
                        enabled = false,
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    MonoHardwareKey(
                        label = if (release != null) "UPDATE TO ${release.tagName.uppercase()}" else "CHECK FOR UPDATES",
                        onClick = onCheckForUpdate,
                        accent = release != null,
                        filled = release == null,
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            MonoHardwareKey(
                label = "GITHUB",
                onClick = onOpenReleaseNotes,
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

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
                hapticsEnabled = hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
            MonoHardwareKey(
                label = "IMPORT JSON",
                onClick = onImportBackup,
                compact = true,
                hapticsEnabled = hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = strings.crashLogHeader,
            style = MaterialTheme.typography.labelMedium.forBilingualText(strings.crashLogHeader),
            color = palette.inkMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        val crashLog = state.lastCrashLog
        if (crashLog.isNullOrBlank()) {
            Text(
                text = strings.crashLogEmpty,
                style = MaterialTheme.typography.labelSmall.forBilingualText(strings.crashLogEmpty),
                color = palette.inkMuted
            )
        } else {
            val boxShape = RoundedCornerShape(palette.iconCornerRadius)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(palette.background)
                    .border(1.dp, palette.accent, boxShape)
                    .padding(10.dp)
            ) {
                Text(
                    text = crashLog,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.ink,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonoHardwareKey(
                    label = strings.btnCopy,
                    onClick = {
                        clipboard.setText(AnnotatedString(crashLog))
                        onCrashLogCopied()
                    },
                    filled = true,
                    compact = true,
                    hapticsEnabled = hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
                MonoHardwareKey(
                    label = strings.btnClearLog,
                    onClick = onClearCrashLog,
                    accent = true,
                    compact = true,
                    hapticsEnabled = hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "MOONMARK LAUNCHER // V${BuildConfig.VERSION_NAME} (SUITE: LAUNCHER + WALLPAPER + KEYBOARD)",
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
}

@Composable
internal fun SettingsSectionHeader(title: String) {
    val palette = LocalLauncherPalette.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.forBilingualText(title),
        color = palette.accent,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
internal fun SelectableRowOption(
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
internal fun SettingsToggleRow(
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

@Composable
internal fun GestureCycleRow(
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
