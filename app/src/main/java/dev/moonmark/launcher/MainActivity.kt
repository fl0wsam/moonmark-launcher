package dev.moonmark.launcher

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dev.moonmark.launcher.data.LauncherBackupCodec
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.moonmark.launcher.data.PrivateVaultAuthManager
import dev.moonmark.launcher.domain.FrictionGateLogic
import dev.moonmark.launcher.domain.HomeAppsOrderLogic
import dev.moonmark.launcher.domain.SpotlightCommandId
import dev.moonmark.launcher.icon.DynamicIconTime
import dev.moonmark.launcher.icon.LocalDynamicIconTime
import dev.moonmark.launcher.model.HomeAppsSortMode
import dev.moonmark.launcher.service.AppUpdateInstallBridge
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.MoonmarkTheme
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.theme.paletteFor
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.LauncherViewModel
import dev.moonmark.launcher.ui.LocalCompassFlow
import dev.moonmark.launcher.ui.LocalFocusTimerFlow
import dev.moonmark.launcher.ui.LocalTelemetryFlow
import dev.moonmark.launcher.ui.components.AppContextMenuDialog
import dev.moonmark.launcher.ui.drawer.AppDrawerScreen
import dev.moonmark.launcher.ui.friction.FrictionKeypadOverlay
import dev.moonmark.launcher.ui.home.FolderModalOverlay
import dev.moonmark.launcher.ui.home.HomeScreen
import dev.moonmark.launcher.ui.home.NotificationDigestOverlay
import dev.moonmark.launcher.ui.onboarding.SetupWizardOverlay
import dev.moonmark.launcher.ui.settings.SettingsScreen
import dev.moonmark.launcher.ui.vault.PrivateVaultOverlay
import dev.moonmark.launcher.ui.vault.VaultUiMode
import dev.moonmark.launcher.ui.widgets.WidgetBayCallbacks
import dev.moonmark.launcher.widget.NativeWidgetHostManager

class MainActivity : ComponentActivity() {

    private val launcherViewModel: LauncherViewModel by viewModels()
    private lateinit var widgetHostManager: NativeWidgetHostManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHostManager = NativeWidgetHostManager(applicationContext)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val state by launcherViewModel.uiState.collectAsStateWithLifecycle()
            val effectiveThemeId = state.effectivePolicy.effectiveThemeId
            val palette = paletteFor(effectiveThemeId, state.settings.displayContrast)

            LaunchedEffect(palette.isDark) {
                val barStyle = if (palette.isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> widgetHostManager.startListening()
                        Lifecycle.Event.ON_RESUME -> launcherViewModel.onLauncherResumed()
                        Lifecycle.Event.ON_PAUSE -> launcherViewModel.onLauncherPaused()
                        Lifecycle.Event.ON_STOP -> widgetHostManager.stopListening()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            MoonmarkTheme(
                themeId = effectiveThemeId,
                displayFont = state.settings.displayFont,
                bodyFont = state.settings.bodyFont,
                contrast = state.settings.displayContrast,
                languageMode = state.settings.appLanguageMode
            ) {
                LauncherRoot(
                    activity = this@MainActivity,
                    state = state,
                    viewModel = launcherViewModel,
                    widgetHostManager = widgetHostManager
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (handleIncomingIntent(intent)) return
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            launcherViewModel.onHomePressed()
        }
    }

    private fun handleIncomingIntent(intent: Intent?): Boolean {
        if (intent?.getBooleanExtra(EXTRA_OPEN_SETTINGS, false) == true) {
            intent.removeExtra(EXTRA_OPEN_SETTINGS)
            launcherViewModel.openSettings()
            return true
        }
        return false
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        launcherViewModel.onTrimMemory(level)
    }

    companion object {
        const val EXTRA_OPEN_SETTINGS = "dev.moonmark.launcher.EXTRA_OPEN_SETTINGS"
    }
}

@Composable
private fun LauncherRoot(
    activity: Activity,
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    widgetHostManager: NativeWidgetHostManager
) {
    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.onCalendarPermissionResult() }

    val activityPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.onActivityPermissionResult() }

    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.onPostNotificationPermissionResult() }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.onContactsPermissionResult() }

    val ioScope = rememberCoroutineScope()
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            ioScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = viewModel.buildBackupJsonAsync()
                        val stream = activity.contentResolver.openOutputStream(uri) ?: return@runCatching false
                        stream.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                        true
                    }.getOrDefault(false)
                }
                viewModel.notifyBackupExported(ok)
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ioScope.launch {
                val content = withContext(Dispatchers.IO) {
                    runCatching {
                        val stream = activity.contentResolver.openInputStream(uri) ?: return@runCatching null
                        stream.use { input ->
                            val buf = ByteArray(LauncherBackupCodec.MAX_IMPORT_BYTES + 1)
                            var total = 0
                            while (total < buf.size) {
                                val read = input.read(buf, total, buf.size - total)
                                if (read <= 0) break
                                total += read
                            }
                            if (total > LauncherBackupCodec.MAX_IMPORT_BYTES) null
                            else String(buf, 0, total, Charsets.UTF_8)
                        }
                    }.getOrNull()
                }
                if (content != null) {
                    viewModel.restoreFromBackupJson(content)
                } else {
                    viewModel.notifyBackupImportFailed()
                }
            }
        }
    }

    val requestOpenVault = remember(activity, viewModel) {
        {
            PrivateVaultAuthManager.authenticate(
                activity = activity,
                hasVaultPin = viewModel.uiState.value.settings.hasVaultPin,
                onAuthenticated = viewModel::unlockVaultDirectly,
                onFallbackToVaultPin = viewModel::openVaultPinChallenge,
                onLockedOut = { viewModel.showStatusBanner(it.uppercase()) },
                onAuthError = { viewModel.showStatusBanner(it.uppercase()) }
            )
        }
    }

    var pendingWidgetId by rememberSaveable { mutableIntStateOf(-1) }

    val widgetConfigureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val id = pendingWidgetId
        pendingWidgetId = -1
        if (result.resultCode == Activity.RESULT_OK && id >= 0) {
            viewModel.onNativeWidgetBound(id, widgetHostManager.getWidgetLabel(id)) { evicted ->
                evicted.forEach { widgetHostManager.deleteWidgetId(it) }
            }
        } else if (id >= 0) {
            widgetHostManager.deleteWidgetId(id)
        }
    }

    val widgetPickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val id = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
            ?: pendingWidgetId
        if (result.resultCode == Activity.RESULT_OK && id >= 0) {
            val configIntent = widgetHostManager.createConfigureIntentIfNeeded(id)
            if (configIntent != null) {
                pendingWidgetId = id
                runCatching { widgetConfigureLauncher.launch(configIntent) }.onFailure {
                    pendingWidgetId = -1
                    widgetHostManager.deleteWidgetId(id)
                }
            } else {
                pendingWidgetId = -1
                viewModel.onNativeWidgetBound(id, widgetHostManager.getWidgetLabel(id)) { evicted ->
                    evicted.forEach { widgetHostManager.deleteWidgetId(it) }
                }
            }
        } else {
            if (id >= 0) widgetHostManager.deleteWidgetId(id)
            pendingWidgetId = -1
        }
    }

    val widgetCallbacks = remember(viewModel, widgetHostManager) {
        WidgetBayCallbacks(
            onPlayKeySound = viewModel::playKeySound,
            onRefreshWeather = viewModel::refreshWeather,
            onSearchWeatherCity = viewModel::searchWeatherCity,
            onCycleWeatherCityPreset = viewModel::cycleWeatherCityPreset,
            onToggleWeatherUnit = viewModel::toggleWeatherUnit,
            onCycleWorldClock = viewModel::cycleWorldClock,
            onAddHabit = viewModel::addHabit,
            onToggleHabit = viewModel::toggleHabitToday,
            onRemoveHabit = viewModel::removeHabit,
            onRequestCalendarPermission = {
                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
            },
            onUpdateCountdown = viewModel::updateCountdown,
            onSetDailyStepGoal = viewModel::setDailyStepGoal,
            onRequestActivityPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    activityPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                } else {
                    viewModel.onActivityPermissionResult()
                }
            },
            onOpenUsageAccess = viewModel::openUsageAccessSettings,
            onToggleTorch = viewModel::toggleTorch,
            onCycleRinger = viewModel::cycleRingerProfile,
            onStepVolume = viewModel::stepMediaVolume,
            onOpenNetworkPanel = viewModel::openNetworkPanel,
            onOpenBluetooth = viewModel::openBluetoothSettings,
            onToggleFocusRunning = viewModel::toggleFocusRunning,
            onResetFocus = viewModel::resetFocusTimer,
            onCycleFocusDuration = viewModel::cycleFocusDuration,
            onToggleFocusLock = viewModel::toggleFocusLock,
            onMediaPrev = viewModel::mediaPrevious,
            onMediaPlayPause = viewModel::mediaPlayPause,
            onMediaNext = viewModel::mediaNext,
            onGrantMediaAccess = viewModel::openNotificationAccessSettings,
            onAddChecklist = viewModel::addChecklistItem,
            onToggleChecklist = viewModel::toggleChecklistItem,
            onRemoveChecklist = viewModel::removeChecklistItem,
            onClearCompletedChecklist = viewModel::clearCompletedChecklist,
            onPickNativeWidget = {
                val allocated = widgetHostManager.allocateWidgetId()
                pendingWidgetId = allocated
                runCatching {
                    widgetPickLauncher.launch(widgetHostManager.createPickIntent(allocated))
                }.onFailure {
                    pendingWidgetId = -1
                    widgetHostManager.deleteWidgetId(allocated)
                    viewModel.showStatusBanner("WIDGET PICKER UNAVAILABLE")
                }
            },
            onRemoveHostedWidget = { widgetId ->
                widgetHostManager.deleteWidgetId(widgetId)
                viewModel.removeHostedWidget(widgetId)
            },
            onCycleHostedWidgetSize = viewModel::updateHostedWidgetSize,
            onRefreshAiQuota = { viewModel.refreshAiQuota(forceRemoteSync = true) },
            onOpenAiApp = viewModel::openAiProviderApp,
            onOpenAiWeb = viewModel::openAiProviderWeb,
            onAdjustAiQuota = viewModel::adjustAiProviderQuota,
            onUpdateAiService = viewModel::updateAiServiceConfig,
            onSetAiSyncUrl = viewModel::setAiQuotaSyncUrl
        )
    }

    BackHandler(enabled = true) {
        when {
            state.showSetupWizard -> viewModel.completeSetupWizard()
            state.contextMenuApp != null -> viewModel.dismissAppContextMenu()
            state.frictionChallenge != null -> viewModel.dismissFrictionChallenge(countAsResisted = true)
            state.vaultMode != VaultUiMode.CLOSED -> viewModel.closeVault()
            state.openFolderId != null -> viewModel.closeFolder()
            state.isNotificationDigestOpen -> viewModel.closeNotificationDigest()
            state.isSettingsOpen -> viewModel.closeSettings()
            state.isDrawerOpen -> viewModel.closeDrawer()
            else -> Unit
        }
    }

    val focusLockActive = state.isFocusLockActive
    val liteMode = state.settings.litePerformanceMode

    val hasFullOverlay = state.isDrawerOpen ||
        state.isSettingsOpen ||
        state.vaultMode != VaultUiMode.CLOSED ||
        state.frictionChallenge != null ||
        state.openFolderId != null ||
        state.isNotificationDigestOpen ||
        state.contextMenuApp != null ||
        state.showSetupWizard

    val dynamicIconTime by viewModel.dynamicIconTimeState.collectAsStateWithLifecycle()
    val pendingUpdateConfirmIntent by AppUpdateInstallBridge.pendingConfirmIntent.collectAsStateWithLifecycle()

    LaunchedEffect(pendingUpdateConfirmIntent) {
        val confirmIntent = pendingUpdateConfirmIntent ?: return@LaunchedEffect
        AppUpdateInstallBridge.consumeConfirmIntent()
        runCatching { activity.startActivity(confirmIntent) }.onFailure {
            viewModel.showStatusBanner("UNABLE TO OPEN INSTALLER")
        }
    }

    CompositionLocalProvider(
        LocalDynamicIconTime provides dynamicIconTime,
        LocalTelemetryFlow provides viewModel.telemetryState,
        LocalCompassFlow provides viewModel.compassState,
        LocalFocusTimerFlow provides viewModel.focusTimerState
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        HomeScreen(
            state = state,
            iconCache = viewModel.iconCache,
            widgetCallbacks = widgetCallbacks,
            widgetHostManager = widgetHostManager,
            isOccluded = hasFullOverlay,
            modifier = if (hasFullOverlay) Modifier.semantics { hideFromAccessibility() } else Modifier,
            onAppClick = viewModel::onAppClicked,
            onAppLongClick = viewModel::openAppContextMenu,
            onMovePinnedApp = viewModel::movePinnedApp,
            onReorderPinnedApp = viewModel::reorderPinnedApp,
            onLaunchPinnedShortcut = viewModel::launchPinnedShortcut,
            onRemovePinnedShortcut = viewModel::removePinnedShortcut,
            onOpenFolder = viewModel::openFolder,
            onCreateFolder = { viewModel.createNewFolder(null) },
            onOpenNotificationDigest = viewModel::openNotificationDigest,
            onRequestOpenVault = requestOpenVault,
            onOpenDrawer = viewModel::openDrawer,
            onOpenSettings = viewModel::openSettings,
            onCycleTheme = viewModel::cycleTheme,
            onCycleIconStyle = viewModel::cycleIconStyle,
            onToggleLayoutMode = viewModel::toggleHomeLayoutMode,
            onCycleHomeAppsSortMode = viewModel::cycleHomeAppsSortMode,
            onInstallUpdate = viewModel::installReadyUpdate,
            onDismissUpdateBanner = viewModel::dismissUpdateBanner,
            onToggleClockStyle = viewModel::toggleHomeClockStyle,
            onCycleLunarDialFace = viewModel::cycleLunarDialFace,
            onCycleLunarDialComplication = viewModel::cycleLunarDialComplication,
            onDispatchGesture = viewModel::dispatchGesture,
            onVisibleWidgetChanged = viewModel::onVisibleWidgetChanged
        )

        AnimatedVisibility(
            visible = state.isDrawerOpen,
            enter = if (liteMode) EnterTransition.None else slideInVertically(initialOffsetY = { it / 5 }) + fadeIn(),
            exit = if (liteMode) ExitTransition.None else slideOutVertically(targetOffsetY = { it / 5 }) + fadeOut()
        ) {
            AppDrawerScreen(
                state = state,
                iconCache = viewModel.iconCache,
                onSearchQueryChange = viewModel::updateDrawerSearchQuery,
                onSearchFocusConsumed = viewModel::onDrawerSearchFocusConsumed,
                onAppClick = viewModel::onAppClicked,
                onAppLongClick = viewModel::openAppContextMenu,
                onWebSearch = viewModel::openWebSearch,
                onMapsSearch = viewModel::openMapsSearch,
                onPlayStoreSearch = viewModel::openPlayStoreSearch,
                onDialContact = viewModel::dialContact,
                onSmsContact = viewModel::smsContact,
                onRequestContactsPermission = {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                },
                onToggleWorkProfilePaused = viewModel::toggleWorkProfilePaused,
                onExecuteCommand = { match ->
                    if (match.id == SpotlightCommandId.VAULT) {
                        viewModel.closeDrawer()
                        requestOpenVault()
                    } else {
                        viewModel.executeSpotlightCommand(match)
                    }
                },
                onToggleChecklistItem = viewModel::toggleChecklistItem,
                onToggleHabitToday = viewModel::toggleHabitToday,
                onLaunchPinnedShortcut = viewModel::launchPinnedShortcut,
                onClose = viewModel::closeDrawer
            )
        }

        AnimatedVisibility(
            visible = state.isSettingsOpen,
            enter = if (liteMode) EnterTransition.None else fadeIn(),
            exit = if (liteMode) ExitTransition.None else fadeOut()
        ) {
            SettingsScreen(
                state = state,
                onClose = viewModel::closeSettings,
                onOpenHomeSettings = viewModel::openDefaultHomeSettings,
                onOpenNotificationAccess = viewModel::openNotificationAccessSettings,
                onSelectTheme = viewModel::setTheme,
                onSelectDisplayFont = viewModel::setDisplayFont,
                onSelectBodyFont = viewModel::setBodyFont,
                onSelectIconStyle = viewModel::setIconStyle,
                onSelectPixelGridSize = viewModel::setPixelIconGridSize,
                onSelectEssentialsColumns = viewModel::setEssentialsColumns,
                onSelectDisplayContrast = viewModel::setDisplayContrast,
                onSelectDotGridDensity = viewModel::setDotGridDensity,
                onSelectHomeLayout = viewModel::setHomeLayoutMode,
                onSelectHomeAppsSortMode = viewModel::setHomeAppsSortMode,
                onOpenUsageAccess = viewModel::openUsageAccessSettings,
                onSelectFrictionMode = viewModel::setFrictionMode,
                onSelectFrictionLength = viewModel::setFrictionCodeLength,
                onSelectFrictionCooldown = viewModel::setFrictionCooldownSeconds,
                onToggleWidgetEnabled = viewModel::toggleWidgetEnabled,
                onMoveWidget = viewModel::moveWidget,
                onCycleWeatherCity = viewModel::cycleWeatherCityPreset,
                onCycleWorldClock = viewModel::cycleWorldClock,
                onSetDailyStepGoal = viewModel::setDailyStepGoal,
                onRequestPostNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.onPostNotificationPermissionResult()
                    }
                },
                onToggleWorkProfile = viewModel::toggleWorkProfileEnabled,
                onCycleWorkWindow = viewModel::cycleWorkWindowPreset,
                onCycleWorkTheme = viewModel::cycleWorkTheme,
                onToggleNightDetox = viewModel::toggleNightDetoxEnabled,
                onCycleNightWindow = viewModel::cycleNightWindowPreset,
                onCycleNightTheme = viewModel::cycleNightTheme,
                onOpenPrivateVault = requestOpenVault,
                onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                onExportBackup = { exportBackupLauncher.launch("moonmark-backup.json") },
                onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                onToggleAutoUpdate = viewModel::toggleAutoUpdateEnabled,
                onCheckForUpdate = { viewModel.checkForAppUpdate(manual = true) },
                onInstallUpdate = viewModel::installReadyUpdate,
                onOpenUpdateReleasePage = viewModel::openUpdateReleasePage,
                onSelectAppLanguageMode = viewModel::setAppLanguageMode,
                onToggleKeyboardSuggestions = {
                    viewModel.setKeyboardSuggestionsEnabled(!state.settings.keyboardSuggestionsEnabled)
                },
                onClearKeyboardUserWords = viewModel::clearKeyboardUserWords,
                onClearAllDailyLimits = viewModel::clearAllAppDailyLimits,
                onClearCrashLog = viewModel::clearLocalCrashLog,
                onCrashLogCopied = { viewModel.showStatusBanner("CRASH LOG COPIED") },
                onToggleLiteMode = {
                    viewModel.updateBooleanSetting(litePerformanceMode = !state.settings.litePerformanceMode)
                },
                onSelectWallpaperStyle = viewModel::setWallpaperStyle,
                onSelectHomeBackdropMode = viewModel::setHomeBackdropMode,
                onSelectHomeWallpaperDim = viewModel::setHomeWallpaperDimPercent,
                onUpdateWallpaperFlags = { frame, ripples, autoSync ->
                    viewModel.updateWallpaperFlags(
                        showFrameMarks = frame,
                        interactiveRipples = ripples,
                        autoSyncStatic = autoSync
                    )
                },
                onOpenLiveWallpaperPicker = viewModel::openLiveWallpaperPicker,
                onApplyStaticWallpaper = viewModel::applyStaticWallpaper,
                onSelectKeyboardLanguage = viewModel::setKeyboardDefaultLanguage,
                onSelectKeyboardHeight = viewModel::setKeyboardHeightPreset,
                onUpdateKeyboardFlags = { numRow, faDigits, sfx, haptics, dots, autoCap ->
                    viewModel.updateKeyboardFlags(
                        showNumberRow = numRow,
                        persianDigits = faDigits,
                        soundEnabled = sfx,
                        hapticsEnabled = haptics,
                        showDotBackdrop = dots,
                        autoCapitalize = autoCap
                    )
                },
                onUpdateKeyboardErgonomics = { compactFa, hapticStrength, longPressDelayMs ->
                    viewModel.updateKeyboardFlags(
                        compactPersianRow = compactFa,
                        hapticStrength = hapticStrength,
                        longPressDelayMs = longPressDelayMs
                    )
                },
                onOpenEnableKeyboardSettings = viewModel::openEnableKeyboardSettings,
                onOpenKeyboardPicker = viewModel::openKeyboardPicker,
                onSelectCalendarDisplayMode = viewModel::setCalendarDisplayMode,
                onToggleSystemThemeSync = viewModel::toggleSystemThemeSync,
                onCycleSystemDayTheme = viewModel::cycleSystemDayTheme,
                onCycleSystemNightTheme = viewModel::cycleSystemNightTheme,
                onTogglePreferNativeMonochrome = viewModel::togglePreferNativeMonochrome,
                onToggleDynamicIcons = viewModel::toggleDynamicIcons,
                onSelectIconPack = viewModel::selectIconPack,
                onSelectBottomDockMode = viewModel::setBottomDockMode,
                onSelectHomePressAction = viewModel::setHomePressAction,
                onRequestContactsPermission = {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                },
                onReopenSetupWizard = viewModel::reopenSetupWizard,
                onSelectHomeClockStyle = viewModel::setHomeClockStyle,
                onSelectLunarDialFaceMode = viewModel::setLunarDialFaceMode,
                onSelectLunarDialComplication = viewModel::setLunarDialComplication,
                onApplyLunarPreset = viewModel::applyLunarPreset,
                onToggleSetting = { use24h, clock, tel, bay, grid, autoFocus, autoLaunch, haptics, sfx, dots, budget ->
                    viewModel.updateBooleanSetting(
                        use24HourClock = use24h,
                        showClockWidget = clock,
                        showTelemetryWidget = tel,
                        showWidgetBay = bay,
                        showPixelGridOverlay = grid,
                        autoFocusSearchInDrawer = autoFocus,
                        autoLaunchSingleMatch = autoLaunch,
                        hapticsEnabled = haptics,
                        retroSoundsEnabled = sfx,
                        showNotificationDots = dots,
                        intentBudgetEnabled = budget
                    )
                },
                onUpdateGesture = { down, dbl, left, right ->
                    viewModel.updateGesture(
                        swipeDown = down,
                        doubleTap = dbl,
                        swipeLeft = left,
                        swipeRight = right
                    )
                },
                onUnhideApp = viewModel::unhideApp
            )
        }

        val activeFolder = remember(state.openFolderId, state.settings.folders) {
            state.settings.folders.firstOrNull { it.id == state.openFolderId }
        }
        if (activeFolder != null) {
            val nonVaultedApps = remember(state.allApps, state.settings.vaultedComponents) {
                state.allApps.filter { it.componentKey !in state.settings.vaultedComponents }
            }
            val byKey = remember(nonVaultedApps) { nonVaultedApps.associateBy { it.componentKey } }
            val invisibleKeys = remember(state.settings.hiddenComponents, state.settings.vaultedComponents) {
                state.settings.hiddenComponents + state.settings.vaultedComponents
            }
            val folderApps = HomeAppsOrderLogic.orderFolderApps(
                folderKeys = activeFolder.componentKeys,
                appsByKey = byKey,
                invisibleKeys = invisibleKeys,
                sortMode = state.settings.homeAppsSortMode,
                appLastUsedMs = state.settings.appLastUsedMs,
                recentAppKeys = state.settings.recentAppKeys,
                systemLastUsedByPackage = state.systemLastUsedByPackage,
                appLaunchCounts = state.settings.appLaunchCounts
            )
            FolderModalOverlay(
                folder = activeFolder,
                folderApps = folderApps,
                allApps = nonVaultedApps,
                settings = state.settings,
                iconCache = viewModel.iconCache,
                unreadCounts = state.notifications.countsByPackage,
                focusLockActive = focusLockActive,
                effectiveFrictionMode = state.effectivePolicy.effectiveFrictionMode,
                onLaunchApp = { app ->
                    viewModel.closeFolder()
                    viewModel.onAppClicked(app)
                },
                onLongPressApp = viewModel::openAppContextMenu,
                onUpdateFolder = viewModel::updateFolder,
                onToggleAppInFolder = viewModel::toggleAppInFolder,
                onDeleteFolder = viewModel::deleteFolder,
                onDismiss = viewModel::closeFolder
            )
        }

        if (state.isNotificationDigestOpen) {
            NotificationDigestOverlay(
                digest = state.notifications,
                hasNotificationAccess = state.hasNotificationAccess,
                hapticsEnabled = state.settings.hapticsEnabled,
                mutedPackages = state.settings.mutedDigestPackages,
                onOpenPackage = viewModel::launchPackageFromDigest,
                onClearPackage = viewModel::dismissDigestNotifications,
                onClearAll = viewModel::clearAllDigestNotifications,
                onToggleMutePackage = viewModel::setDigestPackageMuted,
                onGrantAccess = viewModel::openNotificationAccessSettings,
                onDismiss = viewModel::closeNotificationDigest
            )
        }

        AnimatedVisibility(
            visible = state.vaultMode != VaultUiMode.CLOSED,
            enter = if (liteMode) EnterTransition.None else fadeIn(),
            exit = if (liteMode) ExitTransition.None else fadeOut()
        ) {
            PrivateVaultOverlay(
                mode = state.vaultMode,
                vaultedApps = state.vaultedApps,
                allApps = state.allApps,
                settings = state.settings,
                iconCache = viewModel.iconCache,
                failedAttempts = state.vaultFailedAttempts,
                lockoutUntilElapsedMs = state.vaultLockoutUntilElapsedMs,
                isVerifyingPin = state.isVerifyingVaultPin,
                onPlayKeySound = viewModel::playKeySound,
                onSubmitPin = viewModel::submitVaultPin,
                onSetupPin = viewModel::setupVaultPin,
                onSetupMismatch = viewModel::onVaultSetupMismatch,
                onUpdateVaultPin = viewModel::updateVaultPin,
                onLaunchVaultApp = viewModel::launchVaultApp,
                onToggleVaultApp = viewModel::setVaultedApp,
                onClose = viewModel::closeVault
            )
        }

        AnimatedVisibility(
            visible = state.frictionChallenge != null,
            enter = if (liteMode) EnterTransition.None else fadeIn(),
            exit = if (liteMode) ExitTransition.None else fadeOut()
        ) {
            state.frictionChallenge?.let { challenge ->
                FrictionKeypadOverlay(
                    challenge = challenge,
                    iconStyle = state.settings.iconStyle,
                    iconCache = viewModel.iconCache,
                    cooldownTotalSeconds = state.effectivePolicy.effectiveCooldownSeconds,
                    intentBudgetEnabled = state.settings.intentBudgetEnabled,
                    resistedTodayCount = state.settings.impulsesResistedToday,
                    hapticsEnabled = state.settings.hapticsEnabled,
                    showGridOverlay = state.settings.showPixelGridOverlay,
                    dotGridDensity = state.settings.dotGridDensity,
                    pixelGridSize = state.settings.pixelIconGridSize,
                    customGlyphName = state.settings.customAppGlyphs[challenge.app.componentKey],
                    onSelectBudgetMinutes = viewModel::onFrictionBudgetSelected,
                    onDigit = viewModel::onFrictionDigitPressed,
                    onBackspace = viewModel::onFrictionBackspace,
                    onClear = viewModel::onFrictionClear,
                    onAbort = { viewModel.dismissFrictionChallenge(countAsResisted = true) }
                )
            }
        }

        state.contextMenuApp?.let { targetApp ->
            AppContextMenuDialog(
                app = targetApp,
                currentAlias = state.settings.appAliases[targetApp.componentKey].orEmpty(),
                currentCustomGlyph = state.settings.customAppGlyphs[targetApp.componentKey].orEmpty(),
                isPinned = targetApp.componentKey in state.settings.pinnedComponents,
                isAnchored = targetApp.componentKey in state.settings.anchoredHomeKeys,
                dailyLimitMinutes = FrictionGateLogic.dailyLimitMinutesFor(targetApp.componentKey, state.settings),
                canReorderPinned = state.settings.homeAppsSortMode == HomeAppsSortMode.MANUAL,
                isGuarded = targetApp.componentKey in state.settings.guardedComponents,
                folders = state.settings.folders,
                shortcuts = state.contextMenuShortcuts,
                hapticsEnabled = state.settings.hapticsEnabled,
                onLaunchShortcut = viewModel::launchAppShortcut,
                onTogglePin = { viewModel.togglePinApp(targetApp) },
                onToggleAnchor = { viewModel.toggleAnchoredHomeApp(targetApp) },
                onCycleDailyLimit = { viewModel.cycleAppDailyLimit(targetApp) },
                onMovePinned = { delta -> viewModel.movePinnedApp(targetApp, delta) },
                onToggleGuard = { viewModel.toggleGuardApp(targetApp) },
                onSetAlias = { alias -> viewModel.setAppAlias(targetApp, alias) },
                onSetCustomGlyph = { glyph -> viewModel.setCustomAppGlyph(targetApp, glyph) },
                onToggleFolderMembership = { folderId ->
                    viewModel.toggleAppInFolder(folderId, targetApp.componentKey)
                },
                onCreateFolderWithApp = { viewModel.createNewFolder(targetApp) },
                onLockInVault = { viewModel.setVaultedApp(targetApp, true) },
                onHide = { viewModel.hideApp(targetApp) },
                onAppInfo = { viewModel.openAppInfo(targetApp) },
                onUninstall = { viewModel.requestUninstall(targetApp) },
                onDismiss = viewModel::dismissAppContextMenu
            )
        }

        if (state.showSetupWizard) {
            SetupWizardOverlay(
                state = state,
                onSelectTheme = viewModel::setTheme,
                onSelectAppLanguageMode = viewModel::setAppLanguageMode,
                onSelectCalendarMode = viewModel::setCalendarDisplayMode,
                onSelectIconStyle = viewModel::setIconStyle,
                onSelectDockMode = viewModel::setBottomDockMode,
                onOpenHomeSettings = viewModel::openDefaultHomeSettings,
                onOpenLiveWallpaperPicker = viewModel::openLiveWallpaperPicker,
                onApplyStaticWallpaper = viewModel::applyStaticWallpaper,
                onOpenEnableKeyboard = viewModel::openEnableKeyboardSettings,
                onOpenKeyboardPicker = viewModel::openKeyboardPicker,
                onFinish = viewModel::completeSetupWizard
            )
        }

        AnimatedVisibility(
            visible = state.statusBanner != null,
            enter = if (liteMode) EnterTransition.None else fadeIn(),
            exit = if (liteMode) ExitTransition.None else fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = 84.dp, start = 20.dp, end = 20.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        ) {
            state.statusBanner?.let { banner ->
                val palette = LocalLauncherPalette.current
                val shape = RoundedCornerShape(palette.buttonCornerRadius)
                Row(
                    modifier = Modifier
                        .clip(shape)
                        .background(palette.ink)
                        .border(1.dp, palette.accent, shape)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.background,
                        textAlign = TextAlign.Center
                    )
                    if (state.statusBannerCanUndo) {
                        val undoLabel = LocalAppStrings.current.btnUndo
                        Text(
                            text = undoLabel,
                            style = MaterialTheme.typography.labelLarge.forBilingualText(undoLabel),
                            color = palette.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { viewModel.undoLastDeletedAction() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
    }
}
