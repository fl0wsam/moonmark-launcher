package dev.moonmark.launcher.ui.widgets

import android.app.DatePickerDialog
import android.appwidget.AppWidgetHostView
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.moonmark.launcher.domain.BreakTrackerLogic
import dev.moonmark.launcher.domain.DetoxStatsLogic
import dev.moonmark.launcher.domain.PersianCalendarLogic
import dev.moonmark.launcher.icon.LocalDynamicIconTime
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.ui.LocalCompassFlow
import dev.moonmark.launcher.ui.LocalFocusTimerFlow
import dev.moonmark.launcher.model.AiProviderId
import dev.moonmark.launcher.model.AiQuotaDefaults
import dev.moonmark.launcher.model.AiQuotaLogic
import dev.moonmark.launcher.model.AiServiceConfig
import dev.moonmark.launcher.model.AiServiceRuntimeStatus
import dev.moonmark.launcher.model.ChecklistItem
import dev.moonmark.launcher.model.CountdownLogic
import dev.moonmark.launcher.model.HabitItem
import dev.moonmark.launcher.model.HabitLogic
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.WidgetHeightSize
import dev.moonmark.launcher.theme.LocalLauncherFonts
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.components.DotStatusIndicator
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelDivider
import dev.moonmark.launcher.ui.components.PixelProgressBar
import dev.moonmark.launcher.widget.NativeWidgetHostManager
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class WidgetBayCallbacks(
    val onPlayKeySound: () -> Unit,
    val onRefreshWeather: () -> Unit,
    val onSearchWeatherCity: (String) -> Unit,
    val onCycleWeatherCityPreset: () -> Unit,
    val onToggleWeatherUnit: () -> Unit,
    val onCycleWorldClock: () -> Unit,
    val onAddHabit: (String) -> Unit,
    val onToggleHabit: (String) -> Unit,
    val onRemoveHabit: (String) -> Unit,
    val onRequestCalendarPermission: () -> Unit,
    val onUpdateCountdown: (String, String) -> Unit,
    val onSetDailyStepGoal: (Int) -> Unit = {},
    val onRequestActivityPermission: () -> Unit,
    val onOpenUsageAccess: () -> Unit,
    val onToggleTorch: () -> Unit,
    val onCycleRinger: () -> Unit,
    val onStepVolume: (Int) -> Unit,
    val onOpenNetworkPanel: () -> Unit,
    val onOpenBluetooth: () -> Unit,
    val onToggleFocusRunning: () -> Unit,
    val onResetFocus: () -> Unit,
    val onCycleFocusDuration: () -> Unit,
    val onToggleFocusLock: () -> Unit,
    val onMediaPrev: () -> Unit,
    val onMediaPlayPause: () -> Unit,
    val onMediaNext: () -> Unit,
    val onGrantMediaAccess: () -> Unit,
    val onAddChecklist: (String) -> Unit,
    val onToggleChecklist: (String) -> Unit,
    val onRemoveChecklist: (String) -> Unit,
    val onClearCompletedChecklist: () -> Unit,
    val onPickNativeWidget: () -> Unit,
    val onRemoveHostedWidget: (Int) -> Unit = {},
    val onCycleHostedWidgetSize: (Int, WidgetHeightSize) -> Unit = { _, _ -> },
    val onRefreshAiQuota: () -> Unit = {},
    val onOpenAiApp: (AiProviderId) -> Unit = {},
    val onOpenAiWeb: (AiProviderId) -> Unit = {},
    val onAdjustAiQuota: (AiProviderId, Int?) -> Unit = { _, _ -> },
    val onUpdateAiService: (AiServiceConfig) -> Unit = {},
    val onSetAiSyncUrl: (String) -> Unit = {}
)

@Composable
fun SwipeableWidgetBay(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks,
    widgetHostManager: NativeWidgetHostManager? = null,
    onVisibleWidgetChanged: (HomeWidgetType?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val widgets = state.settings.enabledWidgets
    if (widgets.isEmpty()) {
        LaunchedEffect(Unit) { onVisibleWidgetChanged(null) }
        return
    }

    val palette = LocalLauncherPalette.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { widgets.size })

    LaunchedEffect(pagerState.currentPage, widgets) {
        onVisibleWidgetChanged(widgets.getOrNull(pagerState.currentPage))
    }
    DisposableEffect(Unit) {
        onDispose { onVisibleWidgetChanged(null) }
    }

    val tabListState = rememberLazyListState()
    LaunchedEffect(pagerState.currentPage, widgets.size) {
        val target = pagerState.currentPage.coerceIn(0, (widgets.size - 1).coerceAtLeast(0))
        if (state.settings.litePerformanceMode) {
            tabListState.scrollToItem(target)
        } else {
            tabListState.animateScrollToItem(target)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Quick jump hardware tabs strip (auto-scrolls to follow active pager tab)
        LazyRow(
            state = tabListState,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(widgets, key = { _, w -> w.name }) { index, widgetType ->
                val isSelected = pagerState.currentPage == index
                val hasLivePulse = when (widgetType) {
                    HomeWidgetType.AI_QUOTA -> state.aiQuota.services.any { it.remainingPercent <= 20 || it.daysUntilRenewal <= 3 }
                    HomeWidgetType.FOCUS_POMODORO -> state.isFocusRunning
                    HomeWidgetType.MEDIA_DECK -> state.media.isPlaying
                    HomeWidgetType.HARDWARE_CONTROLS -> state.hardware.torchOn
                    else -> false
                }
                val shape = RoundedCornerShape(palette.buttonCornerRadius)
                Row(
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clip(shape)
                        .background(if (isSelected) palette.ink else palette.surface)
                        .border(
                            width = if (palette.isRetroSquare) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.ink else palette.border,
                            shape = shape
                        )
                        .semantics {
                            role = Role.Tab
                            contentDescription = "${widgetType.displayName} widget"
                        }
                        .clickable {
                            if (state.settings.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            callbacks.onPlayKeySound()
                            scope.launch {
                                if (state.settings.litePerformanceMode) {
                                    pagerState.scrollToPage(index)
                                } else {
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (hasLivePulse) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(if (palette.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape)
                                .background(palette.accent)
                        )
                    }
                    Text(
                        text = widgetType.shortCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) palette.background else palette.inkMuted
                    )
                }
            }
        }

        // Swipeable Horizontal Pager of modular pixel/dot-matrix widgets
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 0,
            pageSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            when (widgets.getOrNull(page)) {
                HomeWidgetType.WEATHER_WORLD_CLOCK -> WeatherWorldClockCard(state, callbacks)
                HomeWidgetType.AI_QUOTA -> AiQuotaCard(state, callbacks)
                HomeWidgetType.HABITS_MATRIX -> HabitsMatrixCard(state, callbacks)
                HomeWidgetType.CALENDAR_COUNTDOWN -> CalendarCountdownCard(state, callbacks)
                HomeWidgetType.MONTHLY_CALENDAR -> MonthlyCalendarCard(state, callbacks)
                HomeWidgetType.PEDOMETER_SCREENTIME -> PedometerScreenTimeCard(state, callbacks)
                HomeWidgetType.HARDWARE_CONTROLS -> HardwareControlsCard(state, callbacks)
                HomeWidgetType.FOCUS_POMODORO -> FocusPomodoroCard(state, callbacks)
                HomeWidgetType.PIXEL_COMPASS -> PixelCompassCard(state)
                HomeWidgetType.MEDIA_DECK -> MediaDeckCard(state, callbacks)
                HomeWidgetType.CHECKLIST -> ChecklistDeckCard(state, callbacks)
                HomeWidgetType.NATIVE_WIDGET -> NativeAndroidWidgetCard(state, callbacks, widgetHostManager)
                null -> Unit
            }
        }

        // Dot-matrix page indicator bar
        if (widgets.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                widgets.indices.forEach { idx ->
                    val selected = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(width = if (selected) 14.dp else 5.dp, height = 5.dp)
                            .clip(if (palette.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape)
                            .background(if (selected) palette.accent else palette.borderStrong)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiQuotaCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val settings = state.settings
    val ai = state.aiQuota

    var expandedProvider by remember { mutableStateOf<AiProviderId?>(null) }
    var editMode by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf(AiProviderId.CLAUDE) }
    var syncUrlDraft by remember(settings.aiQuotaSyncUrl) { mutableStateOf(settings.aiQuotaSyncUrl) }

    val today = LocalDynamicIconTime.current.date
    val fallbackStatuses = remember(settings.aiServices, today) {
        val nowMs = System.currentTimeMillis()
        settings.aiServices.map { cfg ->
            AiQuotaLogic.computeStatus(
                config = cfg,
                activeMinutesInWindow = 0,
                firstActiveTimestampMs = 0L,
                notifHint = null,
                syncedHint = null,
                nowMs = nowMs,
                today = today,
                appInstalled = false
            )
        }
    }
    val items = ai.services.ifEmpty { fallbackStatuses }
    val anyLow = items.any { it.remainingPercent <= 20 || it.daysUntilRenewal <= 3 }

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                DotStatusIndicator(active = anyLow || ai.hasUsageAccess, size = 7.dp)
                Text(
                    text = "AI // QUOTA",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted
                )
                if (ai.syncError != null) {
                    Text(
                        text = ai.syncError,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (!ai.hasUsageAccess) {
                    MonoHardwareKey(
                        label = "AUTO",
                        onClick = {
                            callbacks.onPlayKeySound()
                            callbacks.onOpenUsageAccess()
                        },
                        accent = true,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                }
                MonoHardwareKey(
                    label = if (ai.isSyncing) "..." else "SYNC",
                    onClick = callbacks.onRefreshAiQuota,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = if (editMode) "DONE" else "EDIT",
                    onClick = {
                        callbacks.onPlayKeySound()
                        editMode = !editMode
                        if (editMode) expandedProvider = null
                    },
                    filled = editMode,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(8.dp))

        if (!editMode) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items.forEach { status ->
                    val isExpanded = expandedProvider == status.config.provider
                    AiProviderStatusRow(
                        status = status,
                        expanded = isExpanded,
                        hapticsEnabled = settings.hapticsEnabled,
                        onToggleExpand = {
                            callbacks.onPlayKeySound()
                            expandedProvider = if (isExpanded) null else status.config.provider
                        },
                        onOpenApp = { callbacks.onOpenAiApp(status.config.provider) },
                        onOpenWeb = { callbacks.onOpenAiWeb(status.config.provider) },
                        onAdjustQuota = { pct -> callbacks.onAdjustAiQuota(status.config.provider, pct) }
                    )
                }
            }

            if (!ai.hasUsageAccess) {
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text = "TAP AUTO TO LINK MOBILE APP USAGE // TAP ANY ROW FOR APP, WEB OR CALIBRATE",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    maxLines = 2
                )
            }
        } else {
            // Inline Editor for Plans, Renewal Days, Rolling Windows & Optional JSON Auto-Sync URL
            val activeCfg = settings.aiServices.firstOrNull { it.provider == editingProvider }
                ?: AiServiceConfig(editingProvider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AiProviderId.entries.forEach { p ->
                    MonoHardwareKey(
                        label = p.shortCode,
                        onClick = {
                            callbacks.onPlayKeySound()
                            editingProvider = p
                        },
                        filled = editingProvider == p,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(9.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val plans = AiQuotaDefaults.planCycleOptions
                MonoHardwareKey(
                    label = "PLAN: ${activeCfg.planLabel}",
                    onClick = {
                        val next = plans[(plans.indexOf(activeCfg.planLabel) + 1) % plans.size]
                        callbacks.onUpdateAiService(activeCfg.copy(planLabel = next))
                    },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
                val windows = AiQuotaDefaults.windowHourOptions
                MonoHardwareKey(
                    label = "WIN: ${AiQuotaLogic.formatWindowLabel(activeCfg.windowHours)}",
                    onClick = {
                        val next = windows[(windows.indexOf(activeCfg.windowHours) + 1) % windows.size]
                        callbacks.onUpdateAiService(activeCfg.copy(windowHours = next))
                    },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoHardwareKey(
                    label = "-",
                    onClick = {
                        val d = if (activeCfg.renewalDayOfMonth <= 1) 31 else activeCfg.renewalDayOfMonth - 1
                        callbacks.onUpdateAiService(activeCfg.copy(renewalDayOfMonth = d))
                    },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                Text(
                    text = "RENEW DAY ${activeCfg.renewalDayOfMonth}",
                    fontFamily = fonts.bodyFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.ink,
                    modifier = Modifier.weight(1f)
                )
                MonoHardwareKey(
                    label = "+",
                    onClick = {
                        val d = if (activeCfg.renewalDayOfMonth >= 31) 1 else activeCfg.renewalDayOfMonth + 1
                        callbacks.onUpdateAiService(activeCfg.copy(renewalDayOfMonth = d))
                    },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = "CAP ${activeCfg.estimatedActiveMinutesCap}M",
                    onClick = {
                        val caps = listOf(25, 45, 60, 90, 120)
                        val next = caps[(caps.indexOf(activeCfg.estimatedActiveMinutesCap) + 1) % caps.size]
                        callbacks.onUpdateAiService(activeCfg.copy(estimatedActiveMinutesCap = next))
                    },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            PixelDivider()
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "OPTIONAL PERSONAL JSON AUTO-SYNC URL",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val inputShape = RoundedCornerShape(palette.iconCornerRadius)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(inputShape)
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.borderStrong, inputShape)
                        .padding(horizontal = 9.dp, vertical = 7.dp)
                ) {
                    if (syncUrlDraft.isEmpty()) {
                        Text(
                            text = "https://example.com/ai-quota.json",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = syncUrlDraft,
                        onValueChange = { syncUrlDraft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelSmall.copy(color = palette.ink),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = { callbacks.onSetAiSyncUrl(syncUrlDraft) }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                MonoHardwareKey(
                    label = "SAVE",
                    onClick = { callbacks.onSetAiSyncUrl(syncUrlDraft) },
                    accent = true,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        }
    }
}

@Composable
private fun AiProviderStatusRow(
    status: AiServiceRuntimeStatus,
    expanded: Boolean,
    hapticsEnabled: Boolean,
    onToggleExpand: () -> Unit,
    onOpenApp: () -> Unit,
    onOpenWeb: () -> Unit,
    onAdjustQuota: (Int?) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val lowQuota = status.remainingPercent <= 20
    val soonRenew = status.daysUntilRenewal <= 3
    val rowShape = RoundedCornerShape(palette.iconCornerRadius)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(if (expanded) palette.surfaceElevated else palette.background)
            .border(
                width = 1.dp,
                color = if (expanded || lowQuota) palette.accent else palette.border,
                shape = rowShape
            )
            .clickable(onClick = onToggleExpand)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = status.config.provider.shortCode,
                    fontFamily = fonts.displayFamily,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink
                )
                Text(
                    text = status.config.planLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                Text(
                    text = "D-${status.daysUntilRenewal}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (soonRenew) palette.accent else palette.inkMuted
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = status.resetsInLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                Text(
                    text = "${status.remainingPercent}%",
                    fontFamily = fonts.displayFamily,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (lowQuota) palette.accent else palette.ink
                )
                Text(
                    text = "[${status.sourceBadge}]",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (status.sourceBadge == "SYNC" || status.sourceBadge == "NOTIF") palette.accent else palette.inkMuted
                )
            }
        }

        PixelProgressBar(
            progress = status.remainingPercent / 100f,
            segments = 12,
            accentFill = lowQuota
        )

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "${status.config.provider.displayName} // RENEWS ${status.nextRenewalShortDate} // ${status.activeMinutesInWindow}M ACTIVE IN ${AiQuotaLogic.formatWindowLabel(status.config.windowHours)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MonoHardwareKey(
                        label = if (status.appInstalled) "APP" else "OPEN",
                        onClick = onOpenApp,
                        filled = true,
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                    MonoHardwareKey(
                        label = "WEB",
                        onClick = onOpenWeb,
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                    MonoHardwareKey(
                        label = "-15",
                        onClick = { onAdjustQuota((status.remainingPercent - 15).coerceAtLeast(0)) },
                        compact = true,
                        hapticsEnabled = hapticsEnabled
                    )
                    MonoHardwareKey(
                        label = "+15",
                        onClick = { onAdjustQuota((status.remainingPercent + 15).coerceAtMost(100)) },
                        compact = true,
                        hapticsEnabled = hapticsEnabled
                    )
                    MonoHardwareKey(
                        label = if (status.config.manualRemainingPercent != null) "AUTO" else "100%",
                        onClick = {
                            if (status.config.manualRemainingPercent != null) onAdjustQuota(null)
                            else onAdjustQuota(100)
                        },
                        accent = status.config.manualRemainingPercent != null,
                        compact = true,
                        hapticsEnabled = hapticsEnabled
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherWorldClockCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val w = state.weather
    val settings = state.settings
    var showCitySearch by remember { mutableStateOf(false) }
    var cityInput by remember { mutableStateOf("") }

    val iconTime = LocalDynamicIconTime.current
    val worldTime = remember(iconTime.hour, iconTime.minute, settings.worldClockZoneId, settings.use24HourClock) {
        runCatching {
            val zdt = ZonedDateTime.now(ZoneId.of(settings.worldClockZoneId))
            val pattern = if (settings.use24HourClock) "HH:mm" else "hh:mm a"
            zdt.format(DateTimeFormatter.ofPattern(pattern, Locale.US)).uppercase(Locale.US)
        }.getOrDefault("--:--")
    }

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "WTH // ${settings.weatherCity}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MonoHardwareKey(
                    label = if (settings.weatherUseFahrenheit) "°F" else "°C",
                    onClick = {
                        callbacks.onPlayKeySound()
                        callbacks.onToggleWeatherUnit()
                    },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = if (showCitySearch) "X" else "CITY",
                    onClick = {
                        callbacks.onPlayKeySound()
                        showCitySearch = !showCitySearch
                    },
                    compact = true,
                    filled = showCitySearch,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = if (w.isLoading) "..." else "SYNC",
                    onClick = {
                        callbacks.onPlayKeySound()
                        callbacks.onRefreshWeather()
                    },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        }

        AnimatedVisibility(visible = showCitySearch) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val shape = RoundedCornerShape(palette.iconCornerRadius)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.borderStrong, shape)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    if (cityInput.isEmpty()) {
                        Text(
                            text = "> CITY NAME OR TAP PRESET",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                    BasicTextField(
                        value = cityInput,
                        onValueChange = { cityInput = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (cityInput.isNotBlank()) {
                                    callbacks.onSearchWeatherCity(cityInput)
                                    cityInput = ""
                                    showCitySearch = false
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                MonoHardwareKey(
                    label = "GO",
                    onClick = {
                        if (cityInput.isNotBlank()) {
                            callbacks.onSearchWeatherCity(cityInput)
                            cityInput = ""
                            showCitySearch = false
                        } else {
                            callbacks.onCycleWeatherCityPreset()
                        }
                    },
                    accent = true,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PixelWeatherGlyph(condition = w.condition, size = 48.dp)
                Column {
                    Text(
                        text = if (w.isLoaded) w.formattedTemp(settings.weatherUseFahrenheit) else "--°",
                        fontFamily = fonts.displayFamily,
                        style = MaterialTheme.typography.displayMedium,
                        color = palette.ink
                    )
                    Text(
                        text = w.error ?: w.condition.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (w.error != null) palette.accent else palette.inkMuted
                    )
                    if (w.isLoaded) {
                        Text(
                            text = "${w.formattedRange(settings.weatherUseFahrenheit)}  HUM ${w.humidityPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                }
            }

            // Secondary World Clock Box
            val zoneShape = RoundedCornerShape(palette.iconCornerRadius)
            Column(
                modifier = Modifier
                    .clip(zoneShape)
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.border, zoneShape)
                    .clickable {
                        callbacks.onPlayKeySound()
                        callbacks.onCycleWorldClock()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "WORLD // ${settings.worldClockCode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = worldTime,
                    fontFamily = fonts.displayFamily,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.ink
                )
                Text(
                    text = "TAP ZONE",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
        }
    }
}

@Composable
private fun HabitsMatrixCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    val today = LocalDynamicIconTime.current.date
    val habits = settings.habits
    val doneToday = habits.count { HabitLogic.isCompletedOn(it, today) }

    var showAdd by remember { mutableStateOf(false) }
    var showAllHabits by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DAILY HABITS [$doneToday/${habits.size}]",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted
            )
            MonoHardwareKey(
                label = if (showAdd) "X" else "+ HABIT",
                onClick = {
                    callbacks.onPlayKeySound()
                    showAdd = !showAdd
                },
                compact = true,
                filled = showAdd,
                hapticsEnabled = settings.hapticsEnabled
            )
        }

        AnimatedVisibility(visible = showAdd) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val shape = RoundedCornerShape(palette.iconCornerRadius)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.borderStrong, shape)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = "> E.G. 20M MEDITATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (draft.isNotBlank()) {
                                    callbacks.onAddHabit(draft)
                                    draft = ""
                                    showAdd = false
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                MonoHardwareKey(
                    label = "ADD",
                    onClick = {
                        if (draft.isNotBlank()) {
                            callbacks.onAddHabit(draft)
                            draft = ""
                            showAdd = false
                        }
                    },
                    accent = true,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (habits.isEmpty()) {
            Text(
                text = "NO HABITS TRACKED. TAP + HABIT TO START A STREAK.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted
            )
        } else {
            val visibleHabits = if (showAllHabits) habits else habits.take(4)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                visibleHabits.forEach { habit ->
                    HabitMatrixRow(
                        habit = habit,
                        today = today,
                        onToggle = { callbacks.onToggleHabit(habit.id) },
                        onRemove = { callbacks.onRemoveHabit(habit.id) }
                    )
                }
                if (habits.size > 4) {
                    MonoHardwareKey(
                        label = if (showAllHabits) "SHOW LESS" else "+${habits.size - 4} MORE HABITS",
                        onClick = {
                            callbacks.onPlayKeySound()
                            showAllHabits = !showAllHabits
                        },
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun HabitMatrixRow(
    habit: HabitItem,
    today: LocalDate,
    onToggle: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val checked = HabitLogic.isCompletedOn(habit, today)
    val streak = HabitLogic.currentStreak(habit, today)
    val week = HabitLogic.lastSevenDays(habit, today)
    val dotShape = if (palette.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (checked) "[X]" else "[ ]",
            style = MaterialTheme.typography.labelLarge,
            color = if (checked) palette.accent else palette.ink
        )
        Text(
            text = habit.title,
            style = MaterialTheme.typography.labelMedium.forBilingualText(habit.title),
            color = if (checked) palette.ink else palette.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            week.forEachIndexed { idx, done ->
                val isTodayDot = idx == week.lastIndex
                Box(
                    modifier = Modifier
                        .size(if (isTodayDot) 7.dp else 6.dp)
                        .clip(dotShape)
                        .background(
                            when {
                                done && isTodayDot -> palette.accent
                                done -> palette.ink
                                else -> palette.border
                            }
                        )
                )
            }
        }
        Text(
            text = "${streak}D",
            style = MaterialTheme.typography.labelSmall,
            color = if (streak > 0) palette.ink else palette.inkMuted
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(6.dp))
                .semantics {
                    role = Role.Button
                    contentDescription = "Delete habit ${habit.title}"
                }
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "x",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted
            )
        }
    }
}

@Composable
private fun CalendarCountdownCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val settings = state.settings
    val today = LocalDynamicIconTime.current.date
    val daysLeft = CountdownLogic.daysRemaining(settings.countdownTargetIsoDate, today)
    val badge = CountdownLogic.formatBadge(daysLeft)
    val context = LocalContext.current

    var showEdit by remember { mutableStateOf(false) }
    var draftTitle by remember(settings.countdownTitle) { mutableStateOf(settings.countdownTitle) }
    val currentTargetDate = remember(settings.countdownTargetIsoDate, today) {
        runCatching { LocalDate.parse(settings.countdownTargetIsoDate) }.getOrDefault(today.plusDays(14))
    }

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        // Countdown row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = badge,
                    fontFamily = fonts.displayFamily,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.accent
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = settings.countdownTitle,
                        style = MaterialTheme.typography.titleSmall.forBilingualText(settings.countdownTitle),
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "TARGET // ${settings.countdownTargetIsoDate}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                }
            }
            MonoHardwareKey(
                label = if (showEdit) "DONE" else "EDIT",
                onClick = {
                    callbacks.onPlayKeySound()
                    if (showEdit && draftTitle.isNotBlank()) {
                        callbacks.onUpdateCountdown(draftTitle, settings.countdownTargetIsoDate)
                    }
                    showEdit = !showEdit
                },
                compact = true,
                filled = showEdit,
                hapticsEnabled = settings.hapticsEnabled
            )
        }

        AnimatedVisibility(visible = showEdit) {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val shape = RoundedCornerShape(palette.iconCornerRadius)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.borderStrong, shape)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    BasicTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium
                            .forBilingualText(draftTitle)
                            .copy(color = palette.ink),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(7L to "+7D", 14L to "+14D", 30L to "+30D", 90L to "+90D").forEach { (days, lbl) ->
                        MonoHardwareKey(
                            label = lbl,
                            onClick = {
                                callbacks.onPlayKeySound()
                                callbacks.onUpdateCountdown(draftTitle, today.plusDays(days).toString())
                            },
                            compact = true,
                            hapticsEnabled = settings.hapticsEnabled,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MonoHardwareKey(
                        label = "-1D",
                        onClick = {
                            callbacks.onPlayKeySound()
                            callbacks.onUpdateCountdown(draftTitle, currentTargetDate.minusDays(1).toString())
                        },
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                    MonoHardwareKey(
                        label = "+1D",
                        onClick = {
                            callbacks.onPlayKeySound()
                            callbacks.onUpdateCountdown(draftTitle, currentTargetDate.plusDays(1).toString())
                        },
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                    MonoHardwareKey(
                        label = "PICK DATE",
                        onClick = {
                            callbacks.onPlayKeySound()
                            runCatching {
                                DatePickerDialog(
                                    context,
                                    { _, year, monthZero, day ->
                                        val picked = LocalDate.of(year, monthZero + 1, day)
                                        callbacks.onUpdateCountdown(draftTitle, picked.toString())
                                    },
                                    currentTargetDate.year,
                                    currentTargetDate.monthValue - 1,
                                    currentTargetDate.dayOfMonth
                                ).show()
                            }
                        },
                        filled = true,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(10.dp))

        // Calendar Agenda section
        val agenda = state.agenda
        if (!agenda.hasCalendarPermission) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AGENDA // CALENDAR LOCKED",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                MonoHardwareKey(
                    label = "GRANT CAL",
                    onClick = {
                        callbacks.onPlayKeySound()
                        callbacks.onRequestCalendarPermission()
                    },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        } else if (agenda.events.isEmpty()) {
            Text(
                text = "AGENDA // CLEAR FOR NEXT 48 HOURS",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                agenda.events.take(3).forEach { ev ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${ev.dayLabel} ${ev.timeLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                        val evTitle = ev.title.uppercase()
                        Text(
                            text = evTitle,
                            style = MaterialTheme.typography.labelMedium.forBilingualText(evTitle),
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 7-day Detox & Screen-Time Pixel Trend Strip
        val todayDate = LocalDynamicIconTime.current.date
        val weekHistory = remember(settings.detoxHistory7d, todayDate) {
            DetoxStatsLogic.lastSevenDays(settings.detoxHistory7d, todayDate)
        }
        val hasAnyTrend = weekHistory.any { it.resisted > 0 || it.screenMinutes > 0L }
        if (hasAnyTrend) {
            Spacer(modifier = Modifier.height(8.dp))
            PixelDivider()
            Spacer(modifier = Modifier.height(6.dp))
            val maxVal = weekHistory.maxOf { maxOf(it.resisted.toLong(), it.screenMinutes / 15L) }.coerceAtLeast(1L)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "7D DETOX",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    weekHistory.forEachIndexed { idx, rec ->
                        val isTodayCol = idx == weekHistory.lastIndex
                        val metric = if (rec.resisted > 0) rec.resisted.toLong() else rec.screenMinutes / 15L
                        val hDp = (4f + (metric.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * 16f).dp
                        val barColor = when {
                            rec.resisted > 0 && isTodayCol -> palette.accent
                            rec.resisted > 0 -> palette.ink
                            rec.screenMinutes > 0L -> palette.borderStrong
                            else -> palette.border
                        }
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height(hDp)
                                .clip(RoundedCornerShape(if (palette.isRetroSquare) 1.dp else 3.dp))
                                .background(barColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyCalendarCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    val today = LocalDynamicIconTime.current.date
    val defaultShamsi = settings.calendarDisplayMode != CalendarDisplayMode.GREGORIAN
    var useShamsi by remember(defaultShamsi) { mutableStateOf(defaultShamsi) }
    var monthOffset by remember { mutableIntStateOf(0) }

    val grid = remember(today, useShamsi, monthOffset) {
        if (useShamsi) {
            val todayShamsi = PersianCalendarLogic.fromGregorian(today)
            val (targetY, targetM) = PersianCalendarLogic.addShamsiMonths(todayShamsi.year, todayShamsi.month, monthOffset)
            PersianCalendarLogic.buildShamsiMonthGrid(
                year = targetY,
                month = targetM,
                today = today,
                persianScript = true
            )
        } else {
            val target = today.withDayOfMonth(1).plusMonths(monthOffset.toLong())
            PersianCalendarLogic.buildGregorianMonthGrid(
                year = target.year,
                month = target.monthValue,
                today = today
            )
        }
    }
    val eventDates = state.agenda.eventDatesIso

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = grid.titlePrimary,
                    style = MaterialTheme.typography.titleSmall.forBilingualText(grid.titlePrimary),
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = grid.titleSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    maxLines = 1
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MonoHardwareKey(
                    label = "<",
                    onClick = {
                        callbacks.onPlayKeySound()
                        monthOffset--
                    },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                if (monthOffset != 0) {
                    MonoHardwareKey(
                        label = "NOW",
                        onClick = {
                            callbacks.onPlayKeySound()
                            monthOffset = 0
                        },
                        accent = true,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                }
                MonoHardwareKey(
                    label = ">",
                    onClick = {
                        callbacks.onPlayKeySound()
                        monthOffset++
                    },
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = if (useShamsi) "SHM" else "GRG",
                    onClick = {
                        callbacks.onPlayKeySound()
                        useShamsi = !useShamsi
                        monthOffset = 0
                    },
                    filled = useShamsi,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(6.dp))

        // Weekday header row
        Row(modifier = Modifier.fillMaxWidth()) {
            grid.weekdayHeaders.forEachIndexed { idx, hdr ->
                val isWeekend = (grid.isShamsi && idx == 6) || (!grid.isShamsi && idx == 6)
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = hdr,
                        style = MaterialTheme.typography.labelSmall.forBilingualText(hdr),
                        color = if (isWeekend) palette.accentText else palette.inkMuted,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        val totalSlots = grid.leadingBlanks + grid.cells.size
        val rowCount = (totalSlots + 6) / 7
        val cellShape = RoundedCornerShape(if (palette.isRetroSquare) 2.dp else 6.dp)
        val dotShape = if (palette.isRetroSquare) RoundedCornerShape(1.dp) else CircleShape

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (r in 0 until rowCount) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (c in 0 until 7) {
                        val slot = r * 7 + c
                        val cellIdx = slot - grid.leadingBlanks
                        val cell = grid.cells.getOrNull(cellIdx)
                        if (cell == null) {
                            Spacer(modifier = Modifier.weight(1f).height(24.dp))
                        } else {
                            val hasEvent = cell.gregorianDate.toString() in eventDates
                            val dayText = if (grid.isShamsi) {
                                PersianCalendarLogic.toPersianDigits(cell.dayNumber.toString())
                            } else {
                                cell.dayNumber.toString()
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(24.dp)
                                    .clip(cellShape)
                                    .background(
                                        when {
                                            cell.isToday -> palette.accent
                                            hasEvent -> palette.surfaceElevated
                                            else -> androidx.compose.ui.graphics.Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (hasEvent && !cell.isToday) {
                                            Modifier.border(1.dp, palette.border, cellShape)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = dayText,
                                        style = MaterialTheme.typography.labelSmall.forBilingualText(dayText),
                                        color = when {
                                            cell.isToday -> palette.onAccent
                                            c == 6 -> palette.accentText
                                            else -> palette.ink
                                        },
                                        maxLines = 1
                                    )
                                    if (hasEvent && !cell.isToday) {
                                        Box(
                                            modifier = Modifier
                                                .size(3.dp)
                                                .clip(dotShape)
                                                .background(palette.accent)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PedometerScreenTimeCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val health = state.healthUsage
    val settings = state.settings
    val stepGoal = settings.dailyStepGoal.coerceAtLeast(1000)
    val stepProgress = (health.stepsToday.toFloat() / stepGoal.toFloat()).coerceIn(0f, 1f)

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left: Pedometer
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STEPS // ${stepGoal / 1000}K",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "[-]",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (stepGoal > 1000) palette.accentText else palette.inkMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = stepGoal > 1000) {
                                    callbacks.onSetDailyStepGoal(stepGoal - 1000)
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        Text(
                            text = "[+]",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (stepGoal < 50000) palette.accentText else palette.inkMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = stepGoal < 50000) {
                                    callbacks.onSetDailyStepGoal(stepGoal + 1000)
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (!health.hasActivityPermission && health.hasStepSensor) {
                    Text(
                        text = "---",
                        fontFamily = fonts.displayFamily,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.inkMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MonoHardwareKey(
                        label = "ENABLE STEPS",
                        onClick = {
                            callbacks.onPlayKeySound()
                            callbacks.onRequestActivityPermission()
                        },
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                } else {
                    Text(
                        text = if (health.hasStepSensor) "${health.stepsToday}" else "NO SENSOR",
                        fontFamily = fonts.displayFamily,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.ink
                    )
                    PixelWalkerTrack(
                        progress = stepProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    )
                    Text(
                        text = "${health.estimatedKcal} KCAL // ${(stepProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                }
            }

            // Right: Screen Time
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SCREEN TIME",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (!health.hasUsagePermission) {
                    Text(
                        text = "LOCKED",
                        fontFamily = fonts.displayFamily,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.inkMuted
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MonoHardwareKey(
                        label = "USAGE ACCESS",
                        onClick = {
                            callbacks.onPlayKeySound()
                            callbacks.onOpenUsageAccess()
                        },
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                } else {
                    Text(
                        text = BreakTrackerLogic.formatDuration(health.screenTimeMinutes),
                        fontFamily = fonts.displayFamily,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.accent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (health.topApps.isEmpty()) {
                        Text(
                            text = "MINIMAL USAGE TODAY",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    } else {
                        health.topApps.take(2).forEach { app ->
                            Text(
                                text = "${app.label.uppercase()} ${app.minutes}M",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 7-day Detox & Screen-Time Pixel Trend Strip
        val todayDate = LocalDynamicIconTime.current.date
        val weekHistory = remember(settings.detoxHistory7d, todayDate) {
            DetoxStatsLogic.lastSevenDays(settings.detoxHistory7d, todayDate)
        }
        val hasAnyTrend = weekHistory.any { it.resisted > 0 || it.screenMinutes > 0L }
        if (hasAnyTrend) {
            Spacer(modifier = Modifier.height(8.dp))
            PixelDivider()
            Spacer(modifier = Modifier.height(6.dp))
            val maxVal = weekHistory.maxOf { maxOf(it.resisted.toLong(), it.screenMinutes / 15L) }.coerceAtLeast(1L)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "7D DETOX",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    weekHistory.forEachIndexed { idx, rec ->
                        val isTodayCol = idx == weekHistory.lastIndex
                        val metric = if (rec.resisted > 0) rec.resisted.toLong() else rec.screenMinutes / 15L
                        val hDp = (4f + (metric.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * 16f).dp
                        val barColor = when {
                            rec.resisted > 0 && isTodayCol -> palette.accent
                            rec.resisted > 0 -> palette.ink
                            rec.screenMinutes > 0L -> palette.borderStrong
                            else -> palette.border
                        }
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height(hDp)
                                .clip(RoundedCornerShape(if (palette.isRetroSquare) 1.dp else 3.dp))
                                .background(barColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HardwareControlsCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks
) {
    val palette = LocalLauncherPalette.current
    val hw = state.hardware
    val hapticsEnabled = state.settings.hapticsEnabled

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "HARDWARE DECK // QUICK SWITCHES",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted
            )
            DotStatusIndicator(active = hw.torchOn, size = 7.dp)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonoHardwareKey(
                label = if (hw.torchOn) "TORCH:ON" else "TORCH",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onToggleTorch()
                },
                accent = hw.torchOn,
                enabled = hw.torchAvailable,
                compact = true,
                hapticsEnabled = hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
            MonoHardwareKey(
                label = hw.ringerProfile.shortLabel,
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onCycleRinger()
                },
                filled = hw.ringerProfile.shortLabel != "RING",
                compact = true,
                hapticsEnabled = hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
            MonoHardwareKey(
                label = "NET",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onOpenNetworkPanel()
                },
                compact = true,
                hapticsEnabled = hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
            MonoHardwareKey(
                label = "BT",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onOpenBluetooth()
                },
                compact = true,
                hapticsEnabled = hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "VOL ${hw.mediaVolumePercent}%",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted
            )
            MonoHardwareKey(
                label = "-",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onStepVolume(-1)
                },
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
            PixelProgressBar(
                progress = hw.mediaVolumePercent / 100f,
                segments = 10,
                accentFill = false,
                modifier = Modifier.weight(1f)
            )
            MonoHardwareKey(
                label = "+",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onStepVolume(1)
                },
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
        }
    }
}

@Composable
private fun FocusPomodoroCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val timer by LocalFocusTimerFlow.current.collectAsStateWithLifecycle()
    val settings = state.settings

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        emphasized = timer.isRunning,
        contentPadding = PaddingValues(14.dp)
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
                DotStatusIndicator(active = timer.isRunning, size = 8.dp)
                Text(
                    text = if (timer.isBreakPhase) "BREAK // 5M REST" else "DEEP FOCUS // ${timer.focusDurationMinutes}M",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (timer.isRunning) palette.accent else palette.inkMuted
                )
            }
            Text(
                text = "DONE: ${timer.completedSessions}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = timer.formattedRemaining,
                fontFamily = fonts.displayFamily,
                style = MaterialTheme.typography.displayMedium,
                color = palette.ink
            )
            MonoHardwareKey(
                label = if (settings.focusLockEnabled) "LOCK:ON" else "LOCK:OFF",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onToggleFocusLock()
                },
                accent = settings.focusLockEnabled && timer.isRunning,
                compact = true,
                hapticsEnabled = settings.hapticsEnabled
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        PixelProgressBar(
            progress = timer.progress,
            segments = 16,
            accentFill = timer.isRunning
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonoHardwareKey(
                label = if (timer.isRunning) "PAUSE" else "START FOCUS",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onToggleFocusRunning()
                },
                filled = !timer.isRunning,
                accent = timer.isRunning,
                compact = true,
                hapticsEnabled = settings.hapticsEnabled,
                modifier = Modifier.weight(2f)
            )
            MonoHardwareKey(
                label = "${settings.focusMinutes}M",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onCycleFocusDuration()
                },
                compact = true,
                hapticsEnabled = settings.hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
            MonoHardwareKey(
                label = "RST",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onResetFocus()
                },
                compact = true,
                hapticsEnabled = settings.hapticsEnabled,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PixelCompassCard(state: LauncherUiState) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val c by LocalCompassFlow.current.collectAsStateWithLifecycle()

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PixelCompassDial(
                azimuthDegrees = c.azimuthDegrees,
                size = 96.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "MAGNETIC COMPASS",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%03d°", c.azimuthDegrees.toInt()),
                        fontFamily = fonts.displayFamily,
                        style = MaterialTheme.typography.displayMedium,
                        color = palette.ink
                    )
                    Text(
                        text = c.cardinalLabel,
                        fontFamily = fonts.displayFamily,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.accent,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Text(
                    text = if (c.hasSensor) "LIVE ROTATION VECTOR" else "NO COMPASS SENSOR",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
        }
    }
}

@Composable
private fun MediaDeckCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks
) {
    val palette = LocalLauncherPalette.current
    val media = state.media
    val hapticsEnabled = state.settings.hapticsEnabled

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DotStatusIndicator(active = media.isPlaying, size = 8.dp)
            Column(modifier = Modifier.weight(1f)) {
                val mediaTitle = media.title.uppercase()
                val mediaArtist = media.artist.uppercase()
                Text(
                    text = mediaTitle,
                    style = MaterialTheme.typography.titleSmall.forBilingualText(mediaTitle),
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mediaArtist,
                    style = MaterialTheme.typography.labelSmall.forBilingualText(mediaArtist),
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!state.hasNotificationAccess) {
                MonoHardwareKey(
                    label = "LINK",
                    onClick = {
                        callbacks.onPlayKeySound()
                        callbacks.onGrantMediaAccess()
                    },
                    compact = true,
                    hapticsEnabled = hapticsEnabled
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonoHardwareKey(
                label = "|<",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onMediaPrev()
                },
                modifier = Modifier.weight(1f),
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
            MonoHardwareKey(
                label = if (media.isPlaying) "PAUSE ||" else "PLAY >",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onMediaPlayPause()
                },
                modifier = Modifier.weight(2f),
                filled = media.isPlaying,
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
            MonoHardwareKey(
                label = ">|",
                onClick = {
                    callbacks.onPlayKeySound()
                    callbacks.onMediaNext()
                },
                modifier = Modifier.weight(1f),
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
        }
    }
}

@Composable
private fun ChecklistDeckCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks
) {
    val palette = LocalLauncherPalette.current
    val items: List<ChecklistItem> = state.settings.checklistItems
    val hapticsEnabled = state.settings.hapticsEnabled
    val haptics = LocalHapticFeedback.current
    var showComposer by remember { mutableStateOf(false) }
    var draftText by remember { mutableStateOf("") }
    val completedCount = items.count { it.completed }

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "NOTES // CHECKLIST [${items.size - completedCount}]",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (completedCount > 0) {
                    MonoHardwareKey(
                        label = "CLR",
                        onClick = {
                            callbacks.onPlayKeySound()
                            callbacks.onClearCompletedChecklist()
                        },
                        compact = true,
                        hapticsEnabled = hapticsEnabled
                    )
                }
                MonoHardwareKey(
                    label = if (showComposer) "X" else "+ ADD",
                    onClick = {
                        callbacks.onPlayKeySound()
                        showComposer = !showComposer
                    },
                    compact = true,
                    filled = showComposer,
                    hapticsEnabled = hapticsEnabled
                )
            }
        }

        AnimatedVisibility(visible = showComposer) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val inputShape = RoundedCornerShape(palette.iconCornerRadius)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(inputShape)
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.borderStrong, inputShape)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    if (draftText.isEmpty()) {
                        Text(
                            text = "> TYPE NOTE...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkMuted
                        )
                    }
                    BasicTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.ink),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (draftText.isNotBlank()) {
                                    callbacks.onAddChecklist(draftText)
                                    draftText = ""
                                    showComposer = false
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                MonoHardwareKey(
                    label = "OK",
                    onClick = {
                        if (draftText.isNotBlank()) {
                            callbacks.onAddChecklist(draftText)
                            draftText = ""
                            showComposer = false
                        }
                    },
                    accent = true,
                    compact = true,
                    hapticsEnabled = hapticsEnabled
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        var showAllChecklist by remember { mutableStateOf(false) }
        if (items.isEmpty()) {
            Text(
                text = "NO ACTIVE ITEMS. TAP + ADD TO CAPTURE.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted
            )
        } else {
            val visibleItems = if (showAllChecklist) items else items.take(4)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                visibleItems.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                if (hapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                callbacks.onToggleChecklist(item.id)
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (item.completed) "[X]" else "[ ]",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (item.completed) palette.accentText else palette.ink
                        )
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium
                                .forBilingualText(item.text)
                                .copy(
                                    textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                                ),
                            color = if (item.completed) palette.inkMuted else palette.ink,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "Delete item ${item.text}"
                                }
                                .clickable { callbacks.onRemoveChecklist(item.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "x",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkMuted
                            )
                        }
                    }
                }
                if (items.size > 4) {
                    MonoHardwareKey(
                        label = if (showAllChecklist) "SHOW LESS" else "+${items.size - 4} MORE ITEMS",
                        onClick = {
                            callbacks.onPlayKeySound()
                            showAllChecklist = !showAllChecklist
                        },
                        compact = true,
                        hapticsEnabled = hapticsEnabled,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun NativeAndroidWidgetCard(
    state: LauncherUiState,
    callbacks: WidgetBayCallbacks,
    widgetHostManager: NativeWidgetHostManager?
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    val validSlots = remember(settings.hostedWidgets, widgetHostManager) {
        settings.hostedWidgets.filter { slot ->
            slot.widgetId >= 0 && widgetHostManager?.getWidgetInfo(slot.widgetId) != null
        }
    }
    var selectedSlotIndex by remember(validSlots.size) {
        mutableIntStateOf(0)
    }
    val activeSlot = validSlots.getOrNull(selectedSlotIndex.coerceIn(0, (validSlots.size - 1).coerceAtLeast(0)))

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (activeSlot != null) {
                    "EXT [${selectedSlotIndex + 1}/${validSlots.size}] // ${activeSlot.label.ifBlank { "ANDROID WIDGET" }}"
                } else {
                    "EXT // ANDROID WIDGET SLOTS [0/5]"
                },
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (activeSlot != null) {
                    MonoHardwareKey(
                        label = activeSlot.size.shortCode,
                        onClick = {
                            callbacks.onPlayKeySound()
                            val sizes = WidgetHeightSize.entries
                            val next = sizes[(sizes.indexOf(activeSlot.size) + 1) % sizes.size]
                            callbacks.onCycleHostedWidgetSize(activeSlot.widgetId, next)
                        },
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                }
                if (validSlots.size < 5) {
                    MonoHardwareKey(
                        label = "+ ADD",
                        onClick = {
                            callbacks.onPlayKeySound()
                            callbacks.onPickNativeWidget()
                        },
                        filled = validSlots.isEmpty(),
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                }
                if (activeSlot != null) {
                    MonoHardwareKey(
                        label = "DEL",
                        onClick = {
                            callbacks.onPlayKeySound()
                            callbacks.onRemoveHostedWidget(activeSlot.widgetId)
                            if (selectedSlotIndex > 0) selectedSlotIndex--
                        },
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                }
            }
        }

        if (validSlots.size > 1) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                validSlots.forEachIndexed { idx, slot ->
                    MonoHardwareKey(
                        label = "${idx + 1}: ${slot.label.take(10).uppercase()}",
                        onClick = {
                            callbacks.onPlayKeySound()
                            selectedSlotIndex = idx
                        },
                        filled = idx == selectedSlotIndex,
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (activeSlot != null) {
            val hostMgr = widgetHostManager
            val containerShape = RoundedCornerShape(palette.iconCornerRadius)
            val heightDp = activeSlot.size.heightDp
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heightDp.dp)
                    .clip(containerShape)
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.border, containerShape)
                    .padding(4.dp)
            ) {
                val measuredWidthDp = (maxWidth.value - 8f).toInt().coerceAtLeast(160)
                val applySize: (AppWidgetHostView) -> Unit = { hv ->
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            hv.updateAppWidgetSize(
                                Bundle(),
                                listOf(SizeF(measuredWidthDp.toFloat(), heightDp.toFloat()))
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            hv.updateAppWidgetSize(null, measuredWidthDp, heightDp, measuredWidthDp, heightDp)
                        }
                    }
                }
                key(activeSlot.widgetId) {
                    AndroidView(
                        factory = { ctx ->
                            hostMgr?.createHostView(ctx, activeSlot.widgetId)?.also(applySize)
                                ?: android.widget.FrameLayout(ctx)
                        },
                        update = { view ->
                            if (view is AppWidgetHostView) {
                                applySize(view)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "NO THIRD-PARTY WIDGET BOUND YET.",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.ink
                )
                Text(
                    text = "TAP + ADD TO EMBED UP TO 5 ANDROID WIDGETS WITH RESIZABLE S / M / L HEIGHT INSIDE MOONMARK.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
        }
    }
}
