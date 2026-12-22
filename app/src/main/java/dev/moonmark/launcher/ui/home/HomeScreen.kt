package dev.moonmark.launcher.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.moonmark.launcher.domain.ActiveScheduleProfile
import dev.moonmark.launcher.domain.BreakTrackerLogic
import dev.moonmark.launcher.domain.FrictionGateLogic
import dev.moonmark.launcher.domain.HomeAppsOrderLogic
import dev.moonmark.launcher.domain.TabletLayoutLogic
import dev.moonmark.launcher.icon.AppIconCache
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.AppUpdateSnapshot
import dev.moonmark.launcher.model.AppUpdateStatus
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HomeAppsSortMode
import dev.moonmark.launcher.model.HomeBackdropMode
import dev.moonmark.launcher.model.HomeClockStyle
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.PinnedShortcutEntry
import kotlin.math.roundToInt
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherFonts
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.components.DotMatrixBackdrop
import dev.moonmark.launcher.ui.components.DotStatusIndicator
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MoonmarkWallpaperCanvas
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.ui.LocalTelemetryFlow
import dev.moonmark.launcher.ui.components.PixelAppIcon
import dev.moonmark.launcher.ui.components.PixelDivider
import dev.moonmark.launcher.ui.components.PixelProgressBar
import dev.moonmark.launcher.ui.widgets.SwipeableWidgetBay
import dev.moonmark.launcher.ui.widgets.WidgetBayCallbacks
import dev.moonmark.launcher.wallpaper.WallpaperRenderConfig
import dev.moonmark.launcher.widget.NativeWidgetHostManager
import kotlin.math.abs

@Composable
fun HomeScreen(
    state: LauncherUiState,
    iconCache: AppIconCache?,
    widgetCallbacks: WidgetBayCallbacks,
    widgetHostManager: NativeWidgetHostManager? = null,
    onAppClick: (AppEntry) -> Unit,
    onAppLongClick: (AppEntry) -> Unit,
    onMovePinnedApp: (AppEntry, Int) -> Unit,
    onReorderPinnedApp: (Int, Int) -> Unit = { _, _ -> },
    onLaunchPinnedShortcut: (PinnedShortcutEntry) -> Unit = {},
    onRemovePinnedShortcut: (String) -> Unit = {},
    onOpenFolder: (String) -> Unit,
    onCreateFolder: () -> Unit,
    onOpenNotificationDigest: () -> Unit,
    onRequestOpenVault: () -> Unit,
    onOpenDrawer: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onCycleTheme: () -> Unit,
    onCycleIconStyle: () -> Unit,
    onToggleLayoutMode: () -> Unit,
    onCycleHomeAppsSortMode: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    onToggleClockStyle: () -> Unit = {},
    onCycleLunarDialFace: () -> Unit = {},
    onCycleLunarDialComplication: () -> Unit = {},
    onDispatchGesture: (GestureAction) -> Unit,
    onVisibleWidgetChanged: (HomeWidgetType?) -> Unit = {},
    isOccluded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val settings = state.settings
    val haptics = LocalHapticFeedback.current
    val config = LocalConfiguration.current
    val layout = remember(config.screenWidthDp, config.screenHeightDp, settings.essentialsColumns) {
        TabletLayoutLogic.compute(
            widthDp = config.screenWidthDp,
            heightDp = config.screenHeightDp,
            userEssentialsColumns = settings.essentialsColumns
        )
    }
    val density = LocalDensity.current
    val verticalSwipeThresholdPx = with(density) { 44.dp.toPx() }
    val horizontalSwipeThresholdPx = with(density) { 56.dp.toPx() }
    val scrollState = rememberScrollState()
    val rightPaneScrollState = rememberScrollState()

    var dragY by remember { mutableFloatStateOf(0f) }
    var dragX by remember { mutableFloatStateOf(0f) }

    val isSystemLiveBackdrop = settings.homeBackdropMode == HomeBackdropMode.SYSTEM_LIVE
    val homeBgColor = if (isSystemLiveBackdrop) {
        palette.background.copy(alpha = 0.08f)
    } else {
        palette.background
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(homeBgColor)
            .pointerInput(settings.swipeDownAction, settings.hapticsEnabled, verticalSwipeThresholdPx) {
                detectVerticalDragGestures(
                    onDragStart = { dragY = 0f },
                    onVerticalDrag = { _, amount -> dragY += amount },
                    onDragEnd = {
                        if (dragY < -verticalSwipeThresholdPx) {
                            if (settings.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onOpenDrawer(false)
                        } else if (dragY > verticalSwipeThresholdPx &&
                            scrollState.value == 0 &&
                            rightPaneScrollState.value == 0
                        ) {
                            if (settings.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onDispatchGesture(settings.swipeDownAction)
                        }
                    }
                )
            }
            .pointerInput(settings.swipeLeftAction, settings.swipeRightAction, settings.hapticsEnabled, horizontalSwipeThresholdPx) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onHorizontalDrag = { _, amount -> dragX += amount },
                    onDragEnd = {
                        if (dragX < -horizontalSwipeThresholdPx) {
                            if (settings.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onDispatchGesture(settings.swipeLeftAction)
                        } else if (dragX > horizontalSwipeThresholdPx) {
                            if (settings.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onDispatchGesture(settings.swipeRightAction)
                        }
                    }
                )
            }
            .pointerInput(settings.doubleTapAction, settings.hapticsEnabled) {
                detectTapGestures(
                    onDoubleTap = {
                        if (settings.hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onDispatchGesture(settings.doubleTapAction)
                    }
                )
            }
    ) {
        when (settings.homeBackdropMode) {
            HomeBackdropMode.CLASSIC_DOTS -> {
                DotMatrixBackdrop(
                    enabled = settings.showPixelGridOverlay,
                    density = settings.dotGridDensity
                )
            }
            HomeBackdropMode.MOONMARK_WALLPAPER -> {
                val wpConfig = remember(
                    state.effectivePolicy.effectiveThemeId,
                    settings.displayContrast,
                    settings.dotGridDensity,
                    settings.displayFont,
                    settings.wallpaperStyle,
                    settings.wallpaperInteractiveRipples,
                    settings.litePerformanceMode
                ) {
                    WallpaperRenderConfig(
                        themeId = state.effectivePolicy.effectiveThemeId,
                        contrast = settings.displayContrast,
                        dotDensity = settings.dotGridDensity,
                        displayFont = settings.displayFont,
                        style = settings.wallpaperStyle,
                        showFrameMarks = false,
                        interactiveRipples = settings.wallpaperInteractiveRipples,
                        liteMode = settings.litePerformanceMode
                    )
                }
                MoonmarkWallpaperCanvas(
                    config = wpConfig,
                    animate = !settings.litePerformanceMode && !isOccluded,
                    allowTouchRipples = false,
                    allowFrameMarks = false
                )
            }
            HomeBackdropMode.SYSTEM_LIVE -> Unit
        }
        if (settings.homeBackdropMode != HomeBackdropMode.CLASSIC_DOTS && settings.homeWallpaperDimPercent > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = (settings.homeWallpaperDimPercent / 100f).coerceIn(0f, 0.7f)))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TopStatusStrip(
                themeCode = state.effectivePolicy.effectiveThemeId.shortCode,
                frictionActive = state.effectivePolicy.effectiveFrictionMode != FrictionMode.OFF,
                focusLockActive = state.isFocusLockActive,
                activeProfile = state.effectivePolicy.activeProfile,
                unreadCount = if (settings.showNotificationDots) state.notifications.totalUnread else 0,
                hapticsEnabled = settings.hapticsEnabled,
                horizontalPadding = layout.horizontalPaddingDp.dp,
                onOpenDigest = onOpenNotificationDigest,
                onLongPressBrand = onRequestOpenVault,
                onCycleTheme = onCycleTheme,
                onOpenSettings = onOpenSettings,
                modifier = Modifier
                    .widthIn(max = layout.maxHomeContentWidthDp.dp)
                    .fillMaxWidth()
            )

            if (palette.isLunarFlight) {
                OrbitalStripeBar(
                    height = 2.5.dp,
                    modifier = Modifier
                        .widthIn(max = layout.maxHomeContentWidthDp.dp)
                        .padding(horizontal = layout.horizontalPaddingDp.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (state.appUpdate.showHomeBanner) {
                HomeUpdateBanner(
                    update = state.appUpdate,
                    hapticsEnabled = settings.hapticsEnabled,
                    onInstallUpdate = onInstallUpdate,
                    onDismiss = onDismissUpdateBanner,
                    modifier = Modifier
                        .widthIn(max = layout.maxHomeContentWidthDp.dp)
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPaddingDp.dp)
                        .padding(bottom = 8.dp)
                )
            }

            if (layout.isTwoPaneHome) {
                // 8-inch+ Tablet Landscape: Side-by-side Split Dashboard (Widgets Left // Essentials Right)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = layout.maxHomeContentWidthDp.dp)
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPaddingDp.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .verticalScroll(scrollState),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (settings.showClockWidget) {
                            if (settings.homeClockStyle == HomeClockStyle.LUNAR_DIAL) {
                                LunarDialWatchCard(
                                    state = state,
                                    onCycleWatchFace = onCycleLunarDialFace,
                                    onCycleComplication = onCycleLunarDialComplication,
                                    onToggleClockStyle = onToggleClockStyle,
                                    onSwipeLeft = { onDispatchGesture(settings.swipeLeftAction) },
                                    onSwipeRight = { onDispatchGesture(settings.swipeRightAction) }
                                )
                            } else {
                                ClockDashboardCard(
                                    state = state,
                                    onToggleClockStyle = onToggleClockStyle,
                                    onSwipeLeft = { onDispatchGesture(settings.swipeLeftAction) },
                                    onSwipeRight = { onDispatchGesture(settings.swipeRightAction) }
                                )
                            }
                        }
                        if (settings.showTelemetryWidget) {
                            TelemetryRow(
                                state = state,
                                hideDuplicatePower = settings.showClockWidget && settings.homeClockStyle == HomeClockStyle.LUNAR_DIAL
                            )
                        }
                        if (settings.showWidgetBay && settings.enabledWidgets.isNotEmpty()) {
                            SwipeableWidgetBay(
                                state = state,
                                callbacks = widgetCallbacks,
                                widgetHostManager = widgetHostManager,
                                onVisibleWidgetChanged = onVisibleWidgetChanged
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .verticalScroll(rightPaneScrollState),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EssentialsDeck(
                            state = state,
                            iconCache = iconCache,
                            effectiveColumns = layout.essentialsColumns,
                            onAppClick = onAppClick,
                            onAppLongClick = onAppLongClick,
                            onMovePinnedApp = onMovePinnedApp,
                            onReorderPinnedApp = onReorderPinnedApp,
                            onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                            onRemovePinnedShortcut = onRemovePinnedShortcut,
                            onOpenFolder = onOpenFolder,
                            onCreateFolder = onCreateFolder,
                            onToggleLayout = onToggleLayoutMode,
                            onCycleIconStyle = onCycleIconStyle,
                            onCycleHomeAppsSortMode = onCycleHomeAppsSortMode,
                            onOpenDrawer = { onOpenDrawer(false) }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            } else {
                // Phone & Tablet Portrait (800x1280 centered spacious single column)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = layout.maxHomeContentWidthDp.dp)
                        .fillMaxWidth()
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = layout.horizontalPaddingDp.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (settings.showClockWidget) {
                        if (settings.homeClockStyle == HomeClockStyle.LUNAR_DIAL) {
                            LunarDialWatchCard(
                                state = state,
                                onCycleWatchFace = onCycleLunarDialFace,
                                onCycleComplication = onCycleLunarDialComplication,
                                onToggleClockStyle = onToggleClockStyle,
                                onSwipeLeft = { onDispatchGesture(settings.swipeLeftAction) },
                                onSwipeRight = { onDispatchGesture(settings.swipeRightAction) }
                            )
                        } else {
                            ClockDashboardCard(
                                state = state,
                                onToggleClockStyle = onToggleClockStyle,
                                onSwipeLeft = { onDispatchGesture(settings.swipeLeftAction) },
                                onSwipeRight = { onDispatchGesture(settings.swipeRightAction) }
                            )
                        }
                    }

                    if (settings.showTelemetryWidget) {
                        TelemetryRow(
                            state = state,
                            hideDuplicatePower = settings.showClockWidget && settings.homeClockStyle == HomeClockStyle.LUNAR_DIAL
                        )
                    }

                    if (settings.showWidgetBay && settings.enabledWidgets.isNotEmpty()) {
                        SwipeableWidgetBay(
                            state = state,
                            callbacks = widgetCallbacks,
                            widgetHostManager = widgetHostManager,
                            onVisibleWidgetChanged = onVisibleWidgetChanged
                        )
                    }

                    EssentialsDeck(
                        state = state,
                        iconCache = iconCache,
                        effectiveColumns = layout.essentialsColumns,
                        onAppClick = onAppClick,
                        onAppLongClick = onAppLongClick,
                        onMovePinnedApp = onMovePinnedApp,
                        onReorderPinnedApp = onReorderPinnedApp,
                        onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                        onRemovePinnedShortcut = onRemovePinnedShortcut,
                        onOpenFolder = onOpenFolder,
                        onCreateFolder = onCreateFolder,
                        onToggleLayout = onToggleLayoutMode,
                        onCycleIconStyle = onCycleIconStyle,
                        onCycleHomeAppsSortMode = onCycleHomeAppsSortMode,
                        onOpenDrawer = { onOpenDrawer(false) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (scrollState.canScrollForward && settings.homeBackdropMode == HomeBackdropMode.CLASSIC_DOTS) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(22.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, palette.background)
                                )
                            )
                    )
                }
                }
            }

            BottomHardwareDock(
                state = state,
                iconCache = iconCache,
                totalAppsCount = state.totalVisibleAppsCount,
                hapticsEnabled = settings.hapticsEnabled,
                maxWidthDp = layout.maxHomeContentWidthDp,
                horizontalPaddingDp = layout.horizontalPaddingDp,
                onLaunchApp = onAppClick,
                onLongPressApp = onAppLongClick,
                onOpenDrawer = { onOpenDrawer(false) },
                onOpenSearch = { onOpenDrawer(true) },
                onOpenSettings = onOpenSettings
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopStatusStrip(
    themeCode: String,
    frictionActive: Boolean,
    focusLockActive: Boolean,
    activeProfile: ActiveScheduleProfile,
    unreadCount: Int,
    hapticsEnabled: Boolean,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
    onOpenDigest: () -> Unit,
    onLongPressBrand: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val strings = LocalAppStrings.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = onOpenDigest,
                    onLongClick = onLongPressBrand
                )
                .padding(vertical = 2.dp)
        ) {
            DotStatusIndicator(active = frictionActive || focusLockActive || unreadCount > 0, size = 8.dp)
            val brandLabel = when {
                focusLockActive -> strings.brandFocus
                activeProfile != ActiveScheduleProfile.NONE -> "MOONMARK // ${activeProfile.badge}"
                unreadCount > 0 -> "MOONMARK // $unreadCount ${strings.brandUnreadSuffix}"
                else -> strings.brandOs
            }
            Text(
                text = brandLabel,
                style = MaterialTheme.typography.labelLarge.forBilingualText(brandLabel),
                color = if (focusLockActive || unreadCount > 0 || activeProfile != ActiveScheduleProfile.NONE) {
                    palette.accentText
                } else {
                    palette.ink
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MonoHardwareKey(
                label = if (unreadCount > 0) "● $unreadCount" else strings.btnDigestEmpty,
                onClick = onOpenDigest,
                accent = unreadCount > 0,
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
            MonoHardwareKey(
                label = themeCode,
                onClick = onCycleTheme,
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
            MonoHardwareKey(
                label = strings.btnConfigShort,
                onClick = onOpenSettings,
                compact = true,
                hapticsEnabled = hapticsEnabled
            )
        }
    }
}

@Composable
private fun HomeUpdateBanner(
    update: AppUpdateSnapshot,
    hapticsEnabled: Boolean,
    onInstallUpdate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val strings = LocalAppStrings.current
    val release = update.latestRelease ?: return
    val versionTag = release.tagName.uppercase()

    MonoCard(
        modifier = modifier,
        emphasized = true,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DotStatusIndicator(active = true, size = 7.dp)
            Column(modifier = Modifier.weight(1f)) {
                val headline = when (update.status) {
                    AppUpdateStatus.DOWNLOADING -> {
                        val pct = (update.downloadProgress * 100f).roundToInt()
                        if (update.totalBytes > 0L) "${strings.updateDownloadingPrefix} $versionTag // $pct%"
                        else "${strings.updateDownloadingPrefix} $versionTag..."
                    }
                    AppUpdateStatus.VERIFYING -> "${strings.updateVerifyingPrefix} $versionTag // SHA-256"
                    AppUpdateStatus.NEEDS_INSTALL_PERMISSION -> "${strings.updateReadyPrefix} // $versionTag"
                    AppUpdateStatus.INSTALLING -> "${strings.updateInstallingPrefix} $versionTag..."
                    else -> "${strings.updateReadyPrefix} // $versionTag"
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.labelLarge.forBilingualText(headline),
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subline = when (update.status) {
                    AppUpdateStatus.DOWNLOADING -> strings.updateSubFetching
                    AppUpdateStatus.VERIFYING -> strings.updateSubVerifying
                    AppUpdateStatus.NEEDS_INSTALL_PERMISSION -> strings.updateSubPermission
                    AppUpdateStatus.INSTALLING -> strings.updateSubInstalling
                    else -> strings.updateSubReady
                }
                Text(
                    text = subline,
                    style = MaterialTheme.typography.labelSmall.forBilingualText(subline),
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            when (update.status) {
                AppUpdateStatus.READY_TO_INSTALL -> {
                    MonoHardwareKey(
                        label = strings.btnUpdate,
                        onClick = onInstallUpdate,
                        accent = true,
                        compact = true,
                        hapticsEnabled = hapticsEnabled
                    )
                    MonoHardwareKey(
                        label = "X",
                        onClick = onDismiss,
                        compact = true,
                        hapticsEnabled = hapticsEnabled
                    )
                }
                AppUpdateStatus.NEEDS_INSTALL_PERMISSION -> {
                    MonoHardwareKey(
                        label = strings.btnAllow,
                        onClick = onInstallUpdate,
                        accent = true,
                        compact = true,
                        hapticsEnabled = hapticsEnabled
                    )
                    MonoHardwareKey(
                        label = "X",
                        onClick = onDismiss,
                        compact = true,
                        hapticsEnabled = hapticsEnabled
                    )
                }
                else -> Unit
            }
        }
        if (update.status == AppUpdateStatus.DOWNLOADING || update.status == AppUpdateStatus.VERIFYING) {
            Spacer(modifier = Modifier.height(6.dp))
            PixelProgressBar(
                progress = if (update.status == AppUpdateStatus.VERIFYING) 1f else update.downloadProgress,
                segments = 16,
                accentFill = true
            )
        }
    }
}

@Composable
private fun ClockDashboardCard(
    state: LauncherUiState,
    onToggleClockStyle: () -> Unit = {},
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val t by LocalTelemetryFlow.current.collectAsStateWithLifecycle()
    var dragX by remember { mutableFloatStateOf(0f) }
    val currentSwipeLeft by rememberUpdatedState(onSwipeLeft)
    val currentSwipeRight by rememberUpdatedState(onSwipeRight)
    val swipeThresholdPx = with(LocalDensity.current) { 42.dp.toPx() }

    MonoCard(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(swipeThresholdPx) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onHorizontalDrag = { _, amount -> dragX += amount },
                    onDragEnd = {
                        if (abs(dragX) > swipeThresholdPx) {
                            if (dragX < 0f) currentSwipeLeft() else currentSwipeRight()
                        }
                    }
                )
            },
        emphasized = true,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = t.hoursMinutes,
                    style = MaterialTheme.typography.displayLarge,
                    color = palette.ink
                )
                if (t.seconds.isNotEmpty() || t.amPm.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(
                        modifier = Modifier.padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (t.seconds.isNotEmpty()) {
                            Text(
                                text = ":${t.seconds}",
                                fontFamily = fonts.displayFamily,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.accent
                            )
                        }
                        if (t.amPm.isNotEmpty()) {
                            Text(
                                text = t.amPm,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = t.dayOfWeekShort,
                    fontFamily = fonts.displayFamily,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.ink
                )
                Text(
                    text = t.dateLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.inkMuted
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${t.dayOfYearLabel} // ${(t.dayProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    Text(
                        text = "[DIAL]",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onToggleClockStyle)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(9.dp))
        PixelProgressBar(
            progress = t.dayProgress,
            segments = 18,
            accentFill = false
        )
    }
}

@Composable
private fun TelemetryRow(
    state: LauncherUiState,
    hideDuplicatePower: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val t by LocalTelemetryFlow.current.collectAsStateWithLifecycle()
    val settings = state.settings
    val focusLockActive = state.isFocusLockActive
    val maxBreakText = if (settings.longestBreakMinutes > 0L) {
        BreakTrackerLogic.formatDuration(settings.longestBreakMinutes)
    } else {
        "0M"
    }
    val lastBreakText = if (settings.lastBreakMinutes > 0L) {
        BreakTrackerLogic.formatDuration(settings.lastBreakMinutes)
    } else {
        "0M"
    }
    val gateLabel = when {
        focusLockActive -> "FOCUS:ON"
        state.effectivePolicy.effectiveFrictionMode == FrictionMode.NON_ESSENTIALS -> "GATE:ALL"
        state.effectivePolicy.effectiveFrictionMode == FrictionMode.SELECTED_ONLY -> "GATE:SEL"
        else -> "GATE:OFF"
    }
    val gateColor = if (state.effectivePolicy.effectiveFrictionMode == FrictionMode.OFF && !focusLockActive) {
        palette.inkMuted
    } else {
        palette.accentText
    }

    if (hideDuplicatePower) {
        MonoCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BREAK $maxBreakText // LAST $lastBreakText // RES ${settings.impulsesResistedToday}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = gateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = gateColor
                )
            }
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MonoCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(11.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (t.isCharging) "PWR // CHG" else "POWER",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                DotStatusIndicator(active = t.isCharging || t.batteryPercent <= 20, size = 6.dp)
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "${t.batteryPercent}%",
                fontFamily = fonts.displayFamily,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.ink
            )
            Spacer(modifier = Modifier.height(5.dp))
            PixelProgressBar(
                progress = t.batteryPercent / 100f,
                segments = 10,
                accentFill = t.batteryPercent <= 20 || t.isCharging
            )
        }

        MonoCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(11.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MAX BREAK",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                Text(
                    text = gateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = gateColor
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = maxBreakText,
                fontFamily = fonts.displayFamily,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.ink
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "RESISTED: ${settings.impulsesResistedToday} // LAST: $lastBreakText",
                style = MaterialTheme.typography.labelSmall,
                color = if (settings.impulsesResistedToday > 0) palette.accentText else palette.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EssentialsDeck(
    state: LauncherUiState,
    iconCache: AppIconCache?,
    effectiveColumns: Int = state.settings.essentialsColumns,
    onAppClick: (AppEntry) -> Unit,
    onAppLongClick: (AppEntry) -> Unit,
    onMovePinnedApp: (AppEntry, Int) -> Unit,
    onReorderPinnedApp: (Int, Int) -> Unit = { _, _ -> },
    onLaunchPinnedShortcut: (PinnedShortcutEntry) -> Unit = {},
    onRemovePinnedShortcut: (String) -> Unit = {},
    onOpenFolder: (String) -> Unit,
    onCreateFolder: () -> Unit,
    onToggleLayout: () -> Unit,
    onCycleIconStyle: () -> Unit,
    onCycleHomeAppsSortMode: () -> Unit = {},
    onOpenDrawer: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val strings = LocalAppStrings.current
    val settings = state.settings
    val haptics = LocalHapticFeedback.current
    val focusLockActive = state.isFocusLockActive
    val unreadCounts = state.notifications.countsByPackage
    val anchoredSet = remember(settings.anchoredHomeKeys) { settings.anchoredHomeKeys.toSet() }
    var reorderMode by remember(settings.homeAppsSortMode) { mutableStateOf(false) }

    val appsByKey = remember(state.allApps) { state.allApps.associateBy { it.componentKey } }
    val invisibleKeys = remember(settings.hiddenComponents, settings.vaultedComponents) {
        settings.hiddenComponents + settings.vaultedComponents
    }
    val enlargedFolders = remember(settings.folders) { settings.folders.filter { it.isEnlarged } }
    val compactFolders = remember(settings.folders) { settings.folders.filterNot { it.isEnlarged } }

    MonoCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            ) {
                val deckTitle = if (settings.homeAppsSortMode == HomeAppsSortMode.ALL_RECENT) {
                    "${strings.recentHeader} [${state.pinnedApps.size}/${settings.maxPinnedEssentials}]"
                } else {
                    "${strings.essentialsHeader} [${state.pinnedApps.size}/${settings.maxPinnedEssentials}]"
                }
                Text(
                    text = deckTitle,
                    style = MaterialTheme.typography.labelMedium.forBilingualText(deckTitle),
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (settings.homeAppsSortMode == HomeAppsSortMode.MANUAL && state.pinnedApps.size > 1) {
                    Text(
                        text = if (reorderMode) "[${strings.btnDone}]" else "[ORD]",
                        style = MaterialTheme.typography.labelSmall.forBilingualText(strings.btnDone),
                        color = palette.accentText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { reorderMode = !reorderMode }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MonoHardwareKey(
                    label = strings.btnAddFolder,
                    onClick = onCreateFolder,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = settings.homeAppsSortMode.shortCode,
                    onClick = onCycleHomeAppsSortMode,
                    filled = settings.homeAppsSortMode == HomeAppsSortMode.RECENT_USAGE ||
                        settings.homeAppsSortMode == HomeAppsSortMode.FRECENCY,
                    accent = settings.homeAppsSortMode == HomeAppsSortMode.ALL_RECENT,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = settings.iconStyle.shortCode,
                    onClick = onCycleIconStyle,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = settings.homeLayoutMode.shortCode,
                    onClick = onToggleLayout,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        PixelDivider()
        Spacer(modifier = Modifier.height(12.dp))

        // Enlarged 2x2 Smart Folders
        if (enlargedFolders.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                enlargedFolders.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { folder ->
                            val folderApps = HomeAppsOrderLogic.orderFolderApps(
                                folderKeys = folder.componentKeys,
                                appsByKey = appsByKey,
                                invisibleKeys = invisibleKeys,
                                sortMode = settings.homeAppsSortMode,
                                appLastUsedMs = settings.appLastUsedMs,
                                recentAppKeys = settings.recentAppKeys,
                                systemLastUsedByPackage = state.systemLastUsedByPackage,
                                appLaunchCounts = settings.appLaunchCounts
                            )
                            EnlargedFolderCard(
                                folder = folder,
                                apps = folderApps,
                                settings = settings,
                                iconCache = iconCache,
                                unreadCounts = unreadCounts,
                                focusLockActive = focusLockActive,
                                effectiveFrictionMode = state.effectivePolicy.effectiveFrictionMode,
                                onLaunchApp = onAppClick,
                                onLongPressApp = onAppLongClick,
                                onOpenFolder = { onOpenFolder(folder.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Compact 1x1 Smart Folders
        if (compactFolders.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                compactFolders.chunked(4).forEach { rowFolders ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowFolders.forEach { folder ->
                            val folderApps = HomeAppsOrderLogic.orderFolderApps(
                                folderKeys = folder.componentKeys,
                                appsByKey = appsByKey,
                                invisibleKeys = invisibleKeys,
                                sortMode = settings.homeAppsSortMode,
                                appLastUsedMs = settings.appLastUsedMs,
                                recentAppKeys = settings.recentAppKeys,
                                systemLastUsedByPackage = state.systemLastUsedByPackage,
                                appLaunchCounts = settings.appLaunchCounts
                            )
                            val unread = if (settings.showNotificationDots) {
                                folderApps.sumOf { unreadCounts[it.packageName] ?: 0 }
                            } else {
                                0
                            }
                            CompactFolderTile(
                                folder = folder,
                                appCount = folderApps.size,
                                unreadCount = unread,
                                hapticsEnabled = settings.hapticsEnabled,
                                onOpenFolder = { onOpenFolder(folder.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(4 - rowFolders.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Pinned Web / App Shortcuts (Chrome Add-to-Home, Telegram chats, etc.)
        if (settings.pinnedShortcuts.isNotEmpty()) {
            Text(
                text = strings.pinnedShortcutsHeader,
                style = MaterialTheme.typography.labelSmall.forBilingualText(strings.pinnedShortcutsHeader),
                color = palette.inkMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                settings.pinnedShortcuts.forEach { sc ->
                    val chipShape = RoundedCornerShape(palette.buttonCornerRadius)
                    Box(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.borderStrong, chipShape)
                            .combinedClickable(
                                onClick = {
                                    if (settings.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onLaunchPinnedShortcut(sc)
                                },
                                onLongClick = {
                                    if (settings.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onRemovePinnedShortcut(sc.id)
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = ">> ${sc.label.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (state.pinnedApps.isEmpty() && settings.folders.isEmpty() && settings.pinnedShortcuts.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.noEssentialsYet,
                    style = MaterialTheme.typography.labelMedium.forBilingualText(strings.noEssentialsYet),
                    color = palette.inkMuted
                )
                MonoHardwareKey(
                    label = strings.browseToPinCta,
                    onClick = onOpenDrawer,
                    filled = true,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        } else if (settings.homeLayoutMode == HomeLayoutMode.ESSENTIALS_GRID) {
            val cols = effectiveColumns.coerceIn(3, 6)
            val iconDp = when (cols) {
                3 -> 56.dp
                5, 6 -> 44.dp
                else -> 50.dp
            }
            var draggingIndex by remember { mutableIntStateOf(-1) }
            var dragOffsetX by remember { mutableFloatStateOf(0f) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }

            if (reorderMode) {
                Text(
                    text = strings.reorderHint,
                    style = MaterialTheme.typography.labelSmall.forBilingualText(strings.reorderHint),
                    color = palette.accent
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            val rows = state.pinnedApps.chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEachIndexed { rowIdx, rowApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (cols >= 5) 6.dp else 8.dp)
                    ) {
                        rowApps.forEachIndexed { colIdx, app ->
                            val flatIndex = rowIdx * cols + colIdx
                            val isBeingDragged = draggingIndex == flatIndex
                            val guarded = FrictionGateLogic.shouldRequireFriction(
                                componentKey = app.componentKey,
                                settings = settings,
                                focusLockActive = focusLockActive,
                                effectiveModeOverride = state.effectivePolicy.effectiveFrictionMode,
                                packageUsageMinutesToday = state.healthUsage.packageMinutesToday
                            )
                            val unread = if (settings.showNotificationDots) unreadCounts[app.packageName] ?: 0 else 0
                            val dragModifier = if (reorderMode) {
                                Modifier
                                    .zIndex(if (isBeingDragged) 10f else 0f)
                                    .graphicsLayer {
                                        if (isBeingDragged) {
                                            translationX = dragOffsetX
                                            translationY = dragOffsetY
                                            scaleX = 1.08f
                                            scaleY = 1.08f
                                        }
                                    }
                                    .pointerInput(flatIndex, cols, state.pinnedApps.size) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingIndex = flatIndex
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                                if (settings.hapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                            },
                                            onDragEnd = {
                                                val cellW = (size.width.coerceAtLeast(64)).toFloat()
                                                val cellH = (size.height.coerceAtLeast(64)).toFloat()
                                                val dCols = (dragOffsetX / cellW).roundToInt()
                                                val dRows = (dragOffsetY / cellH).roundToInt()
                                                val targetIdx = (flatIndex + dCols + dRows * cols)
                                                    .coerceIn(0, (state.pinnedApps.size - 1).coerceAtLeast(0))
                                                if (targetIdx != flatIndex) {
                                                    onReorderPinnedApp(flatIndex, targetIdx)
                                                }
                                                draggingIndex = -1
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingIndex = -1
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetX += dragAmount.x
                                                dragOffsetY += dragAmount.y
                                            }
                                        )
                                    }
                            } else {
                                Modifier
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(dragModifier)
                                    .clip(RoundedCornerShape(palette.iconCornerRadius))
                                    .then(
                                        if (isBeingDragged) {
                                            Modifier.border(
                                                1.5.dp,
                                                palette.accent,
                                                RoundedCornerShape(palette.iconCornerRadius)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            if (reorderMode) return@combinedClickable
                                            if (settings.hapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            onAppClick(app)
                                        },
                                        onLongClick = {
                                            if (settings.hapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            onAppLongClick(app)
                                        }
                                    )
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                PixelAppIcon(
                                    app = app,
                                    iconStyle = settings.iconStyle,
                                    iconCache = iconCache,
                                    size = iconDp,
                                    showGuardedDot = guarded,
                                    unreadCount = unread,
                                    pixelGridSize = settings.pixelIconGridSize,
                                    customGlyphName = settings.customAppGlyphs[app.componentKey],
                                    liteMode = settings.litePerformanceMode,
                                    preferNativeMonochrome = settings.preferNativeMonochromeIcons,
                                    iconPackPackage = settings.selectedIconPackPackage,
                                    dynamicIconsEnabled = settings.dynamicIconsEnabled,
                                    calendarMode = settings.calendarDisplayMode
                                )
                                val isAnchored = app.componentKey in anchoredSet &&
                                    settings.homeAppsSortMode != HomeAppsSortMode.MANUAL
                                val gridAppLabel = (if (isAnchored) "· " else "") + settings.displayLabelFor(app).uppercase()
                                Text(
                                    text = gridAppLabel,
                                    style = MaterialTheme.typography.labelSmall.forBilingualText(gridAppLabel),
                                    color = if (isAnchored) palette.accentText else palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                if (reorderMode) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "<",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.accent,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(palette.surfaceElevated)
                                                .clickable { onMovePinnedApp(app, -1) }
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                        Text(
                                            text = ">",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.accent,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(palette.surfaceElevated)
                                                .clickable { onMovePinnedApp(app, 1) }
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                        repeat(cols - rowApps.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.pinnedApps.forEachIndexed { index, app ->
                    val guarded = FrictionGateLogic.shouldRequireFriction(
                        componentKey = app.componentKey,
                        settings = settings,
                        focusLockActive = focusLockActive,
                        effectiveModeOverride = state.effectivePolicy.effectiveFrictionMode,
                        packageUsageMinutesToday = state.healthUsage.packageMinutesToday
                    )
                    val unread = if (settings.showNotificationDots) unreadCounts[app.packageName] ?: 0 else 0
                    val rowShape = RoundedCornerShape(palette.iconCornerRadius)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, rowShape)
                            .combinedClickable(
                                onClick = {
                                    if (reorderMode) return@combinedClickable
                                    if (settings.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onAppClick(app)
                                },
                                onLongClick = {
                                    if (settings.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onAppLongClick(app)
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = String.format("%02d", index + 1),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkMuted
                        )
                        PixelAppIcon(
                            app = app,
                            iconStyle = settings.iconStyle,
                            iconCache = iconCache,
                            size = 32.dp,
                            showGuardedDot = guarded,
                            unreadCount = unread,
                            pixelGridSize = settings.pixelIconGridSize,
                            customGlyphName = settings.customAppGlyphs[app.componentKey],
                            liteMode = settings.litePerformanceMode,
                            preferNativeMonochrome = settings.preferNativeMonochromeIcons,
                            iconPackPackage = settings.selectedIconPackPackage,
                            dynamicIconsEnabled = settings.dynamicIconsEnabled,
                            calendarMode = settings.calendarDisplayMode
                        )
                        val listAppLabel = settings.displayLabelFor(app).uppercase()
                        Text(
                            text = listAppLabel,
                            style = MaterialTheme.typography.titleSmall.forBilingualText(listAppLabel),
                            color = palette.ink,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (reorderMode) {
                            MonoHardwareKey(
                                label = "^",
                                onClick = { onMovePinnedApp(app, -1) },
                                enabled = index > 0,
                                compact = true,
                                hapticsEnabled = settings.hapticsEnabled
                            )
                            MonoHardwareKey(
                                label = "v",
                                onClick = { onMovePinnedApp(app, 1) },
                                enabled = index < state.pinnedApps.lastIndex,
                                compact = true,
                                hapticsEnabled = settings.hapticsEnabled
                            )
                        } else {
                            Text(
                                text = when {
                                    unread > 0 -> "● $unread"
                                    guarded -> "[#]"
                                    else -> ">"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (unread > 0 || guarded) palette.accent else palette.inkMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomHardwareDock(
    state: LauncherUiState,
    iconCache: AppIconCache?,
    totalAppsCount: Int,
    hapticsEnabled: Boolean,
    maxWidthDp: Int = 600,
    horizontalPaddingDp: Int = 16,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val strings = LocalAppStrings.current
    val settings = state.settings
    val haptics = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background.copy(alpha = 0.94f)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PixelDivider()
        if (settings.bottomDockMode == BottomDockMode.QUICK_APPS && state.pinnedApps.isNotEmpty()) {
            val screenWidthDp = LocalConfiguration.current.screenWidthDp
            val dockLimit = if (screenWidthDp < 395) 3 else 4
            val dockApps = state.pinnedApps.take(dockLimit)
            val focusLockActive = state.isFocusLockActive
            Row(
                modifier = Modifier
                    .widthIn(max = maxWidthDp.dp)
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPaddingDp.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                dockApps.forEach { app ->
                    val unread = if (settings.showNotificationDots) {
                        state.notifications.countsByPackage[app.packageName] ?: 0
                    } else {
                        0
                    }
                    val guarded = FrictionGateLogic.shouldRequireFriction(
                        componentKey = app.componentKey,
                        settings = settings,
                        focusLockActive = focusLockActive,
                        effectiveModeOverride = state.effectivePolicy.effectiveFrictionMode,
                        packageUsageMinutesToday = state.healthUsage.packageMinutesToday
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(palette.iconCornerRadius))
                            .combinedClickable(
                                onClick = {
                                    if (hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onLaunchApp(app)
                                },
                                onLongClick = {
                                    if (hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onLongPressApp(app)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        PixelAppIcon(
                            app = app,
                            iconStyle = settings.iconStyle,
                            iconCache = iconCache,
                            size = 44.dp,
                            showGuardedDot = guarded,
                            unreadCount = unread,
                            pixelGridSize = settings.pixelIconGridSize,
                            customGlyphName = settings.customAppGlyphs[app.componentKey],
                            liteMode = settings.litePerformanceMode,
                            preferNativeMonochrome = settings.preferNativeMonochromeIcons,
                            iconPackPackage = settings.selectedIconPackPackage,
                            dynamicIconsEnabled = settings.dynamicIconsEnabled,
                            calendarMode = settings.calendarDisplayMode
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                MonoHardwareKey(
                    label = strings.btnAllAppsShort,
                    onClick = onOpenDrawer,
                    filled = true,
                    compact = true,
                    hapticsEnabled = hapticsEnabled
                )
                MonoHardwareKey(
                    label = strings.btnFind,
                    onClick = onOpenSearch,
                    compact = true,
                    hapticsEnabled = hapticsEnabled
                )
                MonoHardwareKey(
                    label = "::",
                    onClick = onOpenSettings,
                    compact = true,
                    hapticsEnabled = hapticsEnabled
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .widthIn(max = maxWidthDp.dp)
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPaddingDp.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoHardwareKey(
                    label = "${strings.btnAllAppsDock} // $totalAppsCount",
                    onClick = onOpenDrawer,
                    modifier = Modifier.weight(1f),
                    filled = true,
                    hapticsEnabled = hapticsEnabled
                )
                MonoHardwareKey(
                    label = strings.btnFind,
                    onClick = onOpenSearch,
                    hapticsEnabled = hapticsEnabled
                )
                MonoHardwareKey(
                    label = "::",
                    onClick = onOpenSettings,
                    hapticsEnabled = hapticsEnabled
                )
            }
        }
    }
}
