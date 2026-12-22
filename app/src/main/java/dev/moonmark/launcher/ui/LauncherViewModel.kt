package dev.moonmark.launcher.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import dev.moonmark.launcher.BuildConfig
import dev.moonmark.launcher.domain.VaultPinSecurity
import dev.moonmark.launcher.audio.RetroSoundEngine
import dev.moonmark.launcher.data.AiQuotaRepository
import dev.moonmark.launcher.data.AppRepository
import dev.moonmark.launcher.data.AppUpdateRepository
import dev.moonmark.launcher.data.CalendarRepository
import dev.moonmark.launcher.data.CompassRepository
import dev.moonmark.launcher.data.ContactSearchRepository
import dev.moonmark.launcher.data.HardwareControlRepository
import dev.moonmark.launcher.data.HealthAndUsageRepository
import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.data.LocalCrashHandler
import dev.moonmark.launcher.data.MediaControlController
import dev.moonmark.launcher.data.PrivateVaultAuthManager
import dev.moonmark.launcher.data.SettingsRepository
import dev.moonmark.launcher.data.SystemTelemetryRepository
import dev.moonmark.launcher.data.TelemetrySnapshot
import dev.moonmark.launcher.data.WeatherRepository
import dev.moonmark.launcher.domain.ActiveScheduleProfile
import dev.moonmark.launcher.domain.AppFilterLogic
import dev.moonmark.launcher.domain.AppSection
import dev.moonmark.launcher.domain.DeviceProfileLogic
import dev.moonmark.launcher.domain.EffectiveDetoxPolicy
import dev.moonmark.launcher.domain.FocusScheduleLogic
import dev.moonmark.launcher.domain.FrictionEvaluation
import dev.moonmark.launcher.domain.FrictionGateLogic
import dev.moonmark.launcher.domain.GitHubUpdateLogic
import dev.moonmark.launcher.domain.HomeAppsOrderLogic
import dev.moonmark.launcher.domain.SpotlightCommandId
import dev.moonmark.launcher.domain.SpotlightCommandMatch
import dev.moonmark.launcher.icon.AppIconCache
import dev.moonmark.launcher.icon.DynamicIconTime
import dev.moonmark.launcher.keyboard.KeyboardStatusHelper
import dev.moonmark.launcher.keyboard.KeyboardSystemStatus
import dev.moonmark.launcher.model.AgendaSnapshot
import dev.moonmark.launcher.model.AiProviderId
import dev.moonmark.launcher.model.AiQuotaSnapshot
import dev.moonmark.launcher.model.AiServiceConfig
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.AppLanguageMode
import dev.moonmark.launcher.model.AppShortcutItem
import dev.moonmark.launcher.model.AppUpdateSnapshot
import dev.moonmark.launcher.model.AppUpdateStatus
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.GitHubReleaseInfo
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.ChecklistItem
import dev.moonmark.launcher.model.LunarDialComplication
import dev.moonmark.launcher.model.LunarDialFaceMode
import dev.moonmark.launcher.model.CompassSnapshot
import dev.moonmark.launcher.model.ContactSearchMatch
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.FocusTimerSnapshot
import dev.moonmark.launcher.model.FolderGlyph
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HabitItem
import dev.moonmark.launcher.model.HardwareControlSnapshot
import dev.moonmark.launcher.model.HealthUsageSnapshot
import dev.moonmark.launcher.model.HomeAppsSortMode
import dev.moonmark.launcher.model.HomeBackdropMode
import dev.moonmark.launcher.model.HomeClockStyle
import dev.moonmark.launcher.model.HomeFolder
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.HostedWidgetSlot
import dev.moonmark.launcher.model.InstalledIconPack
import dev.moonmark.launcher.model.KeyboardHapticStrength
import dev.moonmark.launcher.model.KeyboardHeightPreset
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.PinnedShortcutEntry
import dev.moonmark.launcher.model.PresetLocations
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.model.WallpaperTarget
import dev.moonmark.launcher.model.WeatherSnapshot
import dev.moonmark.launcher.model.WidgetHeightSize
import dev.moonmark.launcher.wallpaper.StaticWallpaperApplier
import dev.moonmark.launcher.wallpaper.WallpaperRenderConfig
import dev.moonmark.launcher.service.AiQuotaNotificationBridge
import dev.moonmark.launcher.service.AppUpdateInstallBridge
import dev.moonmark.launcher.service.DetoxReminderScheduler
import dev.moonmark.launcher.service.MediaPlaybackSnapshot
import dev.moonmark.launcher.service.MoonmarkAccessibilityService
import dev.moonmark.launcher.service.NotificationDigestBridge
import dev.moonmark.launcher.service.NotificationDigestSnapshot
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.PixelFontChoice
import dev.moonmark.launcher.ui.vault.VaultUiMode
import java.io.File
import java.time.LocalTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class FrictionChallenge(
    val app: AppEntry,
    val expectedCode: String,
    val enteredDigits: String = "",
    val mismatchCount: Int = 0,
    val remainingCooldownSeconds: Int = 0,
    val cooldownTotalSeconds: Int = 0,
    val selectedBudgetMinutes: Int = 5,
    val isDailyLimitExceeded: Boolean = false,
    val dailyLimitMinutes: Int = 0
)

@Immutable
data class LauncherUiState(
    val settings: LauncherSettings = LauncherSettings(),
    val effectivePolicy: EffectiveDetoxPolicy = EffectiveDetoxPolicy(),
    val allApps: List<AppEntry> = emptyList(),
    val pinnedApps: List<AppEntry> = emptyList(),
    val drawerApps: List<AppEntry> = emptyList(),
    val drawerSections: List<AppSection> = emptyList(),
    val hiddenApps: List<AppEntry> = emptyList(),
    val vaultedApps: List<AppEntry> = emptyList(),
    val systemLastUsedByPackage: Map<String, Long> = emptyMap(),
    val totalVisibleAppsCount: Int = 0,
    val telemetry: TelemetrySnapshot = TelemetrySnapshot(),
    val media: MediaPlaybackSnapshot = MediaPlaybackSnapshot(),
    val notifications: NotificationDigestSnapshot = NotificationDigestSnapshot(),
    val weather: WeatherSnapshot = WeatherSnapshot(),
    val agenda: AgendaSnapshot = AgendaSnapshot(),
    val healthUsage: HealthUsageSnapshot = HealthUsageSnapshot(),
    val hardware: HardwareControlSnapshot = HardwareControlSnapshot(),
    val focusTimer: FocusTimerSnapshot = FocusTimerSnapshot(),
    val isFocusRunning: Boolean = false,
    val isFocusLockActive: Boolean = false,
    val compass: CompassSnapshot = CompassSnapshot(),
    val aiQuota: AiQuotaSnapshot = AiQuotaSnapshot(),
    val isDefaultLauncher: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val hasPostNotificationPermission: Boolean = true,
    val isLockServiceEnabled: Boolean = false,
    val isLiveWallpaperActive: Boolean = false,
    val isApplyingWallpaper: Boolean = false,
    val keyboardStatus: KeyboardSystemStatus = KeyboardSystemStatus(),
    val isLowRamHardware: Boolean = false,
    val hasContactsPermission: Boolean = false,
    val contactSearchMatches: List<ContactSearchMatch> = emptyList(),
    val hasWorkProfile: Boolean = false,
    val isWorkProfilePaused: Boolean = false,
    val installedIconPacks: List<InstalledIconPack> = emptyList(),
    val contextMenuShortcuts: List<AppShortcutItem> = emptyList(),
    val showSetupWizard: Boolean = false,
    val isDrawerOpen: Boolean = false,
    val drawerSearchQuery: String = "",
    val requestDrawerSearchFocus: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val isNotificationDigestOpen: Boolean = false,
    val vaultMode: VaultUiMode = VaultUiMode.CLOSED,
    val vaultFailedAttempts: Int = 0,
    val vaultLockoutUntilElapsedMs: Long = 0L,
    val isVerifyingVaultPin: Boolean = false,
    val openFolderId: String? = null,
    val contextMenuApp: AppEntry? = null,
    val frictionChallenge: FrictionChallenge? = null,
    val appUpdate: AppUpdateSnapshot = AppUpdateSnapshot(currentVersionName = BuildConfig.VERSION_NAME),
    val lastCrashLog: String? = null,
    val statusBanner: String? = null,
    val statusBannerCanUndo: Boolean = false
)

private data class OverlayState(
    val isDrawerOpen: Boolean = false,
    val drawerSearchQuery: String = "",
    val requestDrawerSearchFocus: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val isNotificationDigestOpen: Boolean = false,
    val vaultMode: VaultUiMode = VaultUiMode.CLOSED,
    val vaultFailedAttempts: Int = 0,
    val vaultLockoutUntilElapsedMs: Long = 0L,
    val isVerifyingVaultPin: Boolean = false,
    val openFolderId: String? = null,
    val contextMenuApp: AppEntry? = null,
    val frictionChallenge: FrictionChallenge? = null,
    val isDefaultLauncher: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val hasPostNotificationPermission: Boolean = true,
    val isLockServiceEnabled: Boolean = false,
    val isLiveWallpaperActive: Boolean = false,
    val isApplyingWallpaper: Boolean = false,
    val keyboardStatus: KeyboardSystemStatus = KeyboardSystemStatus(),
    val hasContactsPermission: Boolean = false,
    val contactSearchMatches: List<ContactSearchMatch> = emptyList(),
    val hasWorkProfile: Boolean = false,
    val isWorkProfilePaused: Boolean = false,
    val installedIconPacks: List<InstalledIconPack> = emptyList(),
    val contextMenuShortcuts: List<AppShortcutItem> = emptyList(),
    val forceShowSetupWizard: Boolean = false,
    val appUpdate: AppUpdateSnapshot = AppUpdateSnapshot(currentVersionName = BuildConfig.VERSION_NAME),
    val lastCrashLog: String? = null,
    val statusBanner: String? = null,
    val statusBannerCanUndo: Boolean = false
)

private data class WidgetRuntimeState(
    val weather: WeatherSnapshot = WeatherSnapshot(),
    val agenda: AgendaSnapshot = AgendaSnapshot(),
    val healthUsage: HealthUsageSnapshot = HealthUsageSnapshot(),
    val aiQuota: AiQuotaSnapshot = AiQuotaSnapshot()
)

private sealed interface PendingUndoAction {
    data class Habit(val item: HabitItem) : PendingUndoAction
    data class Checklist(val item: ChecklistItem) : PendingUndoAction
    data class Shortcut(val entry: PinnedShortcutEntry) : PendingUndoAction
}

@OptIn(ExperimentalCoroutinesApi::class)
class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)
    private val appRepo = AppRepository(application)
    private val appUpdateRepo = AppUpdateRepository(application)
    private val telemetryRepo = SystemTelemetryRepository(application)
    private val mediaController = MediaControlController(application)
    private val weatherRepo = WeatherRepository()
    private val calendarRepo = CalendarRepository(application)
    private val contactRepo = ContactSearchRepository(application)
    private val healthUsageRepo = HealthAndUsageRepository(application, settingsRepo)
    private val aiQuotaRepo = AiQuotaRepository(application, healthUsageRepo)
    private val hardwareRepo = HardwareControlRepository(application)
    private val compassRepo = CompassRepository(application)
    private val soundEngine = RetroSoundEngine(application)
    val iconCache = AppIconCache(application)

    private val overlayState = MutableStateFlow(OverlayState())
    private val widgetRuntime = MutableStateFlow(WidgetRuntimeState())
    private val _focusTimerState = MutableStateFlow(FocusTimerSnapshot())
    val focusTimerState: StateFlow<FocusTimerSnapshot> = _focusTimerState
    private val latestSteps = MutableStateFlow(0)
    private val stepPermissionTrigger = MutableStateFlow(0)
    private val systemLastUsedFlow = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val isLauncherForeground = MutableStateFlow(true)
    private val visibleWidgetType = MutableStateFlow<HomeWidgetType?>(null)
    private val lowRamHardware = DeviceProfileLogic.isLowRamHardware(application)

    private var bannerJob: Job? = null
    private var pendingUndoAction: PendingUndoAction? = null
    private var cooldownJob: Job? = null
    private var focusTimerJob: Job? = null
    private var contactSearchJob: Job? = null
    private var shortcutLoadJob: Job? = null
    private var updateJob: Job? = null
    private var pendingInstallAfterPermission: Boolean = false
    private var updateFailureStreak: Int = 0
    private var updateBackoffUntilElapsedMs: Long = 0L
    private var lastSystemUsageOrderRefreshMs: Long = 0L

    val telemetryState: StateFlow<TelemetrySnapshot> = combine(
        settingsRepo.settingsFlow.map {
            Triple(it.use24HourClock, it.litePerformanceMode, it.calendarDisplayMode)
        }.distinctUntilChanged(),
        isLauncherForeground
    ) { (use24h, liteMode, calMode), foreground ->
        Quad(use24h, liteMode, calMode, foreground)
    }.distinctUntilChanged().flatMapLatest { (use24h, liteMode, calMode, foreground) ->
        telemetryRepo.observeTelemetry(
            use24Hour = use24h,
            liveSeconds = foreground && !liteMode,
            calendarMode = calMode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TelemetrySnapshot()
    )

    val dynamicIconTimeState: StateFlow<DynamicIconTime> = telemetryState
        .map { t ->
            DynamicIconTime(
                date = java.time.LocalDate.now(),
                hour = t.currentHour,
                minute = t.currentMinute
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DynamicIconTime()
        )

    private val minuteBucketFlow = telemetryState
        .map { it.currentHour * 60 + it.currentMinute }
        .distinctUntilChanged()

    private val focusActiveFlagsFlow = _focusTimerState
        .map { it.isRunning to (it.isRunning && !it.isBreakPhase) }
        .distinctUntilChanged()

    // Only power up orientation/magnetic sensors while launcher is foregrounded, unobstructed,
    // AND the compass page is active. Throttles harder in Lite Mode.
    val compassState: StateFlow<CompassSnapshot> = combine(
        settingsRepo.settingsFlow.map {
            (it.showWidgetBay && HomeWidgetType.PIXEL_COMPASS in it.enabledWidgets) to it.litePerformanceMode
        }.distinctUntilChanged(),
        isLauncherForeground,
        visibleWidgetType,
        overlayState.map {
            it.isDrawerOpen || it.isSettingsOpen || it.isNotificationDigestOpen ||
                it.vaultMode != VaultUiMode.CLOSED || it.openFolderId != null || it.frictionChallenge != null
        }.distinctUntilChanged()
    ) { (compassEnabled, liteMode), foreground, visible, occluded ->
        val active = compassEnabled && foreground && !occluded && visible == HomeWidgetType.PIXEL_COMPASS
        active to liteMode
    }.distinctUntilChanged().flatMapLatest { (active, liteMode) ->
        if (active) compassRepo.observeCompass(liteMode = liteMode) else flowOf(CompassSnapshot())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CompassSnapshot()
    )

    private val installedAppsFlow = appRepo.observeInstalledApps(
        onPackageChanged = { pkg -> iconCache.evictPackage(pkg) }
    )

    private var lastThemeCycleMs: Long = 0L
    private var focusDeadlineElapsedMs: Long = 0L
    private var lastCalendarHealthRefreshMs: Long = 0L
    private var lastAiResumeRefreshMs: Long = 0L
    private var weatherFailureStreak: Int = 0
    private var weatherBackoffUntilElapsedMs: Long = 0L
    private var screenReceiverRegistered: Boolean = false

    private val screenBreakReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    viewModelScope.launch {
                        settingsRepo.recordScreenOff(System.currentTimeMillis())
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    viewModelScope.launch {
                        settingsRepo.recordScreenUnlock(System.currentTimeMillis())
                    }
                }
            }
        }
    }

    // Isolated derived app lists: NEVER recomputed on clock ticks, battery updates, or sensor events.
    private val derivedAppsFlow = combine(
        settingsRepo.settingsFlow.map {
            AppDerivationKeys(
                pinned = it.pinnedComponents,
                anchoredHomeKeys = it.anchoredHomeKeys,
                hidden = it.hiddenComponents,
                vaulted = it.vaultedComponents,
                aliases = it.appAliases,
                sortMode = it.homeAppsSortMode,
                appLastUsedMs = it.appLastUsedMs,
                appLaunchCounts = it.appLaunchCounts,
                recentAppKeys = it.recentAppKeys,
                maxPinnedEssentials = it.maxPinnedEssentials
            )
        }.distinctUntilChanged(),
        installedAppsFlow,
        overlayState.map { it.drawerSearchQuery }.distinctUntilChanged(),
        systemLastUsedFlow
    ) { keys, apps, searchQuery, systemLastUsed ->
        val invisibleKeys = keys.hidden + keys.vaulted
        val pinnedApps = HomeAppsOrderLogic.orderHomeApps(
            allApps = apps,
            pinnedKeys = keys.pinned,
            hiddenKeys = keys.hidden,
            vaultedKeys = keys.vaulted,
            sortMode = keys.sortMode,
            appLastUsedMs = keys.appLastUsedMs,
            recentAppKeys = keys.recentAppKeys,
            systemLastUsedByPackage = systemLastUsed,
            appLaunchCounts = keys.appLaunchCounts,
            anchoredKeys = keys.anchoredHomeKeys,
            maxCount = keys.maxPinnedEssentials
        )
        val filtered = AppFilterLogic.filterAndRank(
            apps = apps,
            query = searchQuery,
            hiddenComponents = invisibleKeys,
            aliases = keys.aliases
        )
        val sections = AppFilterLogic.groupBySection(filtered, aliases = keys.aliases)
        val hiddenApps = apps.filter {
            it.componentKey in keys.hidden && it.componentKey !in keys.vaulted
        }
        val vaultedApps = apps.filter { it.componentKey in keys.vaulted }
        val visibleCount = apps.count { it.componentKey !in invisibleKeys }
        DerivedAppsSnapshot(
            allApps = apps,
            pinnedApps = pinnedApps,
            drawerApps = filtered,
            drawerSections = sections,
            hiddenApps = hiddenApps,
            vaultedApps = vaultedApps,
            systemLastUsedByPackage = systemLastUsed,
            totalVisibleAppsCount = visibleCount
        )
    }

    private val runtimeCombinedFlow = combine(
        widgetRuntime,
        hardwareRepo.state,
        focusActiveFlagsFlow,
        mediaController.mediaState,
        NotificationDigestBridge.state
    ) { wState, hw, focusFlags, media, notifications ->
        Quint(wState, hw, focusFlags, media, notifications)
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        settingsRepo.settingsFlow,
        derivedAppsFlow,
        minuteBucketFlow,
        runtimeCombinedFlow,
        overlayState
    ) { settings, derivedApps, minuteOfDay, runtime, overlay ->
        val (wState, hw, focusFlags, media, notifications) = runtime
        val (isFocusRunning, isFocusWorkPhaseRunning) = focusFlags
        val effectivePolicy = FocusScheduleLogic.resolveEffectivePolicy(
            settings = settings,
            minuteOfDay = minuteOfDay,
            isSystemDarkMode = DeviceProfileLogic.isSystemDarkMode(getApplication())
        )

        val vaultedPackages = settings.vaultedComponents.map { it.substringBefore('/') }.toSet()
        val hiddenDigestPackages = vaultedPackages + settings.mutedDigestPackages
        val safeNotifications = if (hiddenDigestPackages.isEmpty()) {
            notifications
        } else {
            val filteredSummaries = notifications.summaries.filterNot { it.packageName in hiddenDigestPackages }
            val filteredCounts = notifications.countsByPackage.filterKeys { it !in hiddenDigestPackages }
            notifications.copy(
                countsByPackage = filteredCounts,
                summaries = filteredSummaries,
                totalUnread = filteredCounts.values.sum()
            )
        }

        LauncherUiState(
            settings = settings,
            effectivePolicy = effectivePolicy,
            allApps = derivedApps.allApps,
            pinnedApps = derivedApps.pinnedApps,
            drawerApps = derivedApps.drawerApps,
            drawerSections = derivedApps.drawerSections,
            hiddenApps = derivedApps.hiddenApps,
            vaultedApps = derivedApps.vaultedApps,
            systemLastUsedByPackage = derivedApps.systemLastUsedByPackage,
            totalVisibleAppsCount = derivedApps.totalVisibleAppsCount,
            media = media.copy(hasNotificationAccess = overlay.hasNotificationAccess || media.hasNotificationAccess),
            notifications = safeNotifications,
            weather = wState.weather,
            agenda = wState.agenda,
            healthUsage = wState.healthUsage,
            hardware = hw,
            isFocusRunning = isFocusRunning,
            isFocusLockActive = isFocusWorkPhaseRunning && settings.focusLockEnabled,
            aiQuota = wState.aiQuota,
            isDefaultLauncher = overlay.isDefaultLauncher,
            hasNotificationAccess = overlay.hasNotificationAccess || media.hasNotificationAccess || notifications.isConnected,
            hasPostNotificationPermission = overlay.hasPostNotificationPermission,
            isLockServiceEnabled = overlay.isLockServiceEnabled,
            isLiveWallpaperActive = overlay.isLiveWallpaperActive,
            isApplyingWallpaper = overlay.isApplyingWallpaper,
            keyboardStatus = overlay.keyboardStatus,
            isLowRamHardware = lowRamHardware,
            hasContactsPermission = overlay.hasContactsPermission,
            contactSearchMatches = overlay.contactSearchMatches,
            hasWorkProfile = overlay.hasWorkProfile,
            isWorkProfilePaused = overlay.isWorkProfilePaused,
            installedIconPacks = overlay.installedIconPacks,
            contextMenuShortcuts = overlay.contextMenuShortcuts,
            showSetupWizard = overlay.forceShowSetupWizard || (!settings.hasCompletedSetupWizard && settings.hasSeededDefaults),
            isDrawerOpen = overlay.isDrawerOpen,
            drawerSearchQuery = overlay.drawerSearchQuery,
            requestDrawerSearchFocus = overlay.requestDrawerSearchFocus,
            isSettingsOpen = overlay.isSettingsOpen,
            isNotificationDigestOpen = overlay.isNotificationDigestOpen,
            vaultMode = overlay.vaultMode,
            vaultFailedAttempts = overlay.vaultFailedAttempts,
            vaultLockoutUntilElapsedMs = overlay.vaultLockoutUntilElapsedMs,
            isVerifyingVaultPin = overlay.isVerifyingVaultPin,
            openFolderId = overlay.openFolderId,
            contextMenuApp = overlay.contextMenuApp,
            frictionChallenge = overlay.frictionChallenge,
            appUpdate = overlay.appUpdate,
            lastCrashLog = overlay.lastCrashLog,
            statusBanner = overlay.statusBanner,
            statusBannerCanUndo = overlay.statusBannerCanUndo
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LauncherUiState(isLowRamHardware = lowRamHardware)
    )

    init {
        hardwareRepo.initializeAsync(viewModelScope)
        refreshSystemPermissions()
        registerScreenBreakReceiver()

        // Keep NotificationDigestBridge aware of vaulted packages to prevent content leaks
        viewModelScope.launch {
            settingsRepo.settingsFlow
                .map { it.vaultedComponents.map { key -> key.substringBefore('/') }.toSet() }
                .distinctUntilChanged()
                .collect { vaultedPkgs ->
                    NotificationDigestBridge.setVaultedPackages(vaultedPkgs)
                }
        }

        // Seed smart default essentials on first run
        viewModelScope.launch {
            combine(settingsRepo.settingsFlow, installedAppsFlow) { settings, apps ->
                settings.hasSeededDefaults to apps
            }.collect { (hasSeeded, apps) ->
                if (!hasSeeded && apps.isNotEmpty()) {
                    val defaults = AppFilterLogic.pickSmartDefaultEssentials(apps, limit = 8)
                    settingsRepo.seedDefaultsIfNeeded(defaults)
                }
            }
        }

        // Keep idle focus timer synced with preferred focusMinutes
        viewModelScope.launch {
            settingsRepo.settingsFlow
                .map { it.focusMinutes }
                .distinctUntilChanged()
                .collect { mins ->
                    _focusTimerState.update { cur ->
                        if (cur.isRunning) cur
                        else cur.copy(
                            focusDurationMinutes = mins,
                            remainingSeconds = if (cur.isBreakPhase) 5 * 60 else mins * 60
                        )
                    }
                }
        }

        // Load cached weather + auto-fetch if stale
        viewModelScope.launch {
            settingsRepo.ensureAiQuotaWidgetMigrated()
            val cached = settingsRepo.readCachedWeather()
            if (cached != null) {
                widgetRuntime.update { it.copy(weather = cached) }
            }
            refreshWeatherIfStale(force = false)
        }

        // Automatically recompute AI Quota when widget is enabled & config/URL/hints change
        viewModelScope.launch {
            combine(
                settingsRepo.settingsFlow.map {
                    Triple(
                        it.showWidgetBay && HomeWidgetType.AI_QUOTA in it.enabledWidgets,
                        it.aiServices,
                        it.aiQuotaSyncUrl
                    )
                }.distinctUntilChanged(),
                AiQuotaNotificationBridge.hints
            ) { (enabled, services, syncUrl), notifHints ->
                Quad(enabled, services, syncUrl, notifHints)
            }.collect { (enabled, services, syncUrl, notifHints) ->
                if (!enabled) return@collect
                val snap = aiQuotaRepo.evaluateSnapshot(
                    configs = services,
                    notifHints = notifHints,
                    syncUrl = syncUrl,
                    hasNotificationAccess = mediaController.isNotificationAccessGranted(),
                    forceRemoteSync = false
                )
                widgetRuntime.update { it.copy(aiQuota = snap) }
            }
        }

        // Observe hardware step sensor ONLY while foregrounded and a step consumer (Pedometer or Lunar Dial) is active
        viewModelScope.launch {
            combine(
                isLauncherForeground,
                settingsRepo.settingsFlow.map { s ->
                    (s.showWidgetBay && HomeWidgetType.PEDOMETER_SCREENTIME in s.enabledWidgets) ||
                        (s.showClockWidget && s.homeClockStyle == HomeClockStyle.LUNAR_DIAL)
                }.distinctUntilChanged(),
                stepPermissionTrigger
            ) { foreground, needed, trigger ->
                (foreground && needed) to trigger
            }.distinctUntilChanged().flatMapLatest { (active, _) ->
                if (active) healthUsageRepo.observeStepsToday() else flowOf(latestSteps.value)
            }.collect { steps ->
                latestSteps.value = steps
                widgetRuntime.update { cur ->
                    cur.copy(healthUsage = cur.healthUsage.copy(stepsToday = steps))
                }
            }
        }

        refreshCalendarAndHealth(force = true)
        refreshSystemAppUsageOrder(force = true)

        // Clean stale cached update APKs, resume pending install after permission restart, & observe results
        viewModelScope.launch {
            appUpdateRepo.cleanupStaleApks()
            val pendingInstall = settingsRepo.consumePendingUpdateInstall()
            val cached = appUpdateRepo.findReadyCachedUpdate()
            if (cached != null) {
                val (tag, apkFile) = cached
                val canInstall = appUpdateRepo.canRequestPackageInstalls()
                val settings = settingsRepo.settingsFlow.first()
                val isSkipped = !pendingInstall && settings.skippedUpdateTag == tag
                val placeholderRelease = GitHubReleaseInfo(
                    tagName = tag,
                    versionName = GitHubUpdateLogic.normalizeVersion(tag),
                    releaseName = tag,
                    releaseNotes = "",
                    htmlUrl = GitHubUpdateLogic.RELEASES_PAGE_URL,
                    publishedAt = "",
                    apkAssetName = apkFile.name,
                    apkDownloadUrl = GitHubUpdateLogic.RELEASES_PAGE_URL,
                    apkSizeBytes = apkFile.length()
                )
                overlayState.update { st ->
                    st.copy(
                        appUpdate = AppUpdateSnapshot(
                            status = if (canInstall) AppUpdateStatus.READY_TO_INSTALL else AppUpdateStatus.NEEDS_INSTALL_PERMISSION,
                            currentVersionName = BuildConfig.VERSION_NAME,
                            latestRelease = placeholderRelease,
                            downloadedBytes = apkFile.length(),
                            totalBytes = apkFile.length(),
                            downloadedApkPath = apkFile.absolutePath,
                            lastCheckedAtMs = settings.lastUpdateCheckMs,
                            isBannerDismissed = isSkipped
                        )
                    )
                }
                if (pendingInstall && canInstall) {
                    installReadyUpdateInternal(apkFile)
                }
            }
        }
        viewModelScope.launch {
            AppUpdateInstallBridge.lastResult.collect { res ->
                if (res == null) return@collect
                AppUpdateInstallBridge.consumeResult(res.id)
                when {
                    res.success -> {
                        overlayState.update { st ->
                            st.copy(
                                appUpdate = st.appUpdate.copy(
                                    status = AppUpdateStatus.UP_TO_DATE,
                                    errorMessage = null
                                )
                            )
                        }
                        soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
                        showStatusBanner(res.message)
                    }
                    res.aborted -> {
                        overlayState.update { st ->
                            val hasApk = !st.appUpdate.downloadedApkPath.isNullOrBlank()
                            st.copy(
                                appUpdate = st.appUpdate.copy(
                                    status = if (hasApk) AppUpdateStatus.READY_TO_INSTALL else AppUpdateStatus.AVAILABLE,
                                    errorMessage = null
                                )
                            )
                        }
                        showStatusBanner(res.message)
                    }
                    else -> {
                        overlayState.update { st ->
                            st.copy(
                                appUpdate = st.appUpdate.copy(
                                    status = AppUpdateStatus.ERROR,
                                    errorMessage = res.message
                                )
                            )
                        }
                        soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
                        showStatusBanner(res.message)
                    }
                }
            }
        }
        // Delay initial GitHub auto-update check so cold start stays instant and offline-first
        viewModelScope.launch {
            delay(2_500L)
            val settings = settingsRepo.settingsFlow.first()
            if (GitHubUpdateLogic.shouldAutoCheck(
                    autoUpdateEnabled = settings.autoUpdateEnabled,
                    lastCheckedAtMs = settings.lastUpdateCheckMs,
                    nowMs = System.currentTimeMillis()
                )
            ) {
                checkForAppUpdate(manual = false)
            }
        }
    }

    private fun registerScreenBreakReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            ContextCompat.registerReceiver(
                getApplication(),
                screenBreakReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenReceiverRegistered = true
        }
    }

    override fun onCleared() {
        focusTimerJob?.cancel()
        cooldownJob?.cancel()
        bannerJob?.cancel()
        updateJob?.cancel()
        if (screenReceiverRegistered) {
            screenReceiverRegistered = false
            runCatching { getApplication<Application>().unregisterReceiver(screenBreakReceiver) }
        }
        hardwareRepo.release()
        soundEngine.release()
        super.onCleared()
    }

    fun playKeySound() {
        soundEngine.playKeyClick(uiState.value.settings.retroSoundsEnabled)
    }

    fun onLauncherResumed() {
        isLauncherForeground.value = true
        refreshSystemPermissions()
        hardwareRepo.refreshAsync(viewModelScope)
        refreshCalendarAndHealth(force = false)
        refreshSystemAppUsageOrder(force = false)
        if (pendingInstallAfterPermission && appUpdateRepo.canRequestPackageInstalls()) {
            pendingInstallAfterPermission = false
            viewModelScope.launch { settingsRepo.setPendingUpdateInstall(false) }
            installReadyUpdate()
        }
        viewModelScope.launch {
            settingsRepo.recordScreenUnlock(System.currentTimeMillis())
            val settings = settingsRepo.settingsFlow.first()
            val nowElapsed = SystemClock.elapsedRealtime()
            if (settings.showWidgetBay &&
                HomeWidgetType.AI_QUOTA in settings.enabledWidgets &&
                (nowElapsed - lastAiResumeRefreshMs) >= RESUME_REFRESH_DEBOUNCE_MS
            ) {
                lastAiResumeRefreshMs = nowElapsed
                refreshAiQuota(forceRemoteSync = false)
            }
            refreshWeatherIfStale(force = false, settingsOverride = settings)
            if (nowElapsed >= updateBackoffUntilElapsedMs &&
                GitHubUpdateLogic.shouldAutoCheck(
                    autoUpdateEnabled = settings.autoUpdateEnabled,
                    lastCheckedAtMs = settings.lastUpdateCheckMs,
                    nowMs = System.currentTimeMillis()
                )
            ) {
                checkForAppUpdate(manual = false)
            }
        }
    }

    private fun refreshSystemAppUsageOrder(force: Boolean) {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (!force && (nowElapsed - lastSystemUsageOrderRefreshMs) < USAGE_ORDER_REFRESH_DEBOUNCE_MS) {
            return
        }
        lastSystemUsageOrderRefreshMs = nowElapsed
        viewModelScope.launch {
            val map = healthUsageRepo.loadPackageLastUsedMs()
            if (map != systemLastUsedFlow.value) {
                systemLastUsedFlow.value = map
            }
        }
    }

    fun onLauncherPaused() {
        isLauncherForeground.value = false
        PrivateVaultAuthManager.cancelActive()
    }

    fun onVisibleWidgetChanged(widget: HomeWidgetType?) {
        visibleWidgetType.value = widget
    }

    fun onTrimMemory(level: Int) {
        iconCache.trimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            soundEngine.release()
        }
    }

    fun refreshSystemPermissions() {
        val appCtx = getApplication<Application>()
        viewModelScope.launch {
            val (statusTuple, packs) = withContext(Dispatchers.IO) {
                val isDef = appRepo.isDefaultLauncher()
                val hasNotif = mediaController.isNotificationAccessGranted()
                val hasPost = DetoxReminderScheduler.hasNotificationPermission(appCtx)
                val lockActive = MoonmarkAccessibilityService.isServiceActive()
                val liveWp = StaticWallpaperApplier.isMoonmarkLiveWallpaperActive(appCtx)
                val kbStatus = KeyboardStatusHelper.queryStatus(appCtx)
                val hasContacts = contactRepo.hasContactsPermission()
                val hasWork = appRepo.hasWorkProfile()
                val workPaused = appRepo.isWorkProfilePaused()
                val iconPacks = iconCache.iconPackManager.queryInstalledIconPacks()
                listOf(isDef, hasNotif, hasPost, lockActive, liveWp, hasContacts, hasWork, workPaused) to (kbStatus to iconPacks)
            }
            overlayState.update {
                it.copy(
                    isDefaultLauncher = statusTuple[0],
                    hasNotificationAccess = statusTuple[1],
                    hasPostNotificationPermission = statusTuple[2],
                    isLockServiceEnabled = statusTuple[3],
                    isLiveWallpaperActive = statusTuple[4],
                    keyboardStatus = packs.first,
                    hasContactsPermission = statusTuple[5],
                    hasWorkProfile = statusTuple[6],
                    isWorkProfilePaused = statusTuple[7],
                    installedIconPacks = packs.second
                )
            }
        }
    }

    fun onPostNotificationPermissionResult() {
        refreshSystemPermissions()
        if (DetoxReminderScheduler.hasNotificationPermission(getApplication())) {
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("MINDFUL NUDGES ENABLED")
        }
    }

    fun onCalendarPermissionResult() {
        refreshCalendarAndHealth(force = true)
        if (calendarRepo.hasCalendarPermission()) {
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("CALENDAR AGENDA LINKED")
        }
    }

    fun onActivityPermissionResult() {
        stepPermissionTrigger.update { it + 1 }
        refreshCalendarAndHealth(force = true)
        if (healthUsageRepo.hasActivityPermission()) {
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("STEP SENSOR ENABLED")
        }
    }

    private fun refreshCalendarAndHealth(force: Boolean = false) {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (!force && (nowElapsed - lastCalendarHealthRefreshMs) < RESUME_REFRESH_DEBOUNCE_MS) {
            return
        }
        lastCalendarHealthRefreshMs = nowElapsed
        viewModelScope.launch {
            val settings = settingsRepo.settingsFlow.first()
            val needCalendar = settings.showWidgetBay &&
                (HomeWidgetType.CALENDAR_COUNTDOWN in settings.enabledWidgets ||
                    HomeWidgetType.MONTHLY_CALENDAR in settings.enabledWidgets)
            val needHealth = (settings.showWidgetBay && HomeWidgetType.PEDOMETER_SCREENTIME in settings.enabledWidgets) ||
                settings.appDailyLimitsMinutes.isNotEmpty()
            if (!needCalendar && !needHealth) return@launch
            val agenda = if (needCalendar) calendarRepo.loadUpcomingEvents(use24Hour = settings.use24HourClock) else null
            val usage = if (needHealth) healthUsageRepo.loadUsageSnapshot(stepsToday = latestSteps.value) else null
            if (usage != null && usage.hasUsagePermission) {
                settingsRepo.recordTodayScreenMinutes(usage.screenTimeMinutes)
            }
            widgetRuntime.update { cur ->
                cur.copy(
                    agenda = agenda ?: cur.agenda,
                    healthUsage = usage ?: cur.healthUsage
                )
            }
        }
    }

    // --- AI Subscriptions & Rolling Quota Tracker ---

    fun refreshAiQuota(forceRemoteSync: Boolean = true) {
        viewModelScope.launch {
            if (forceRemoteSync) {
                widgetRuntime.update { it.copy(aiQuota = it.aiQuota.copy(isSyncing = true, syncError = null)) }
            }
            val settings = settingsRepo.settingsFlow.first()
            val snap = aiQuotaRepo.evaluateSnapshot(
                configs = settings.aiServices,
                notifHints = AiQuotaNotificationBridge.hints.value,
                syncUrl = settings.aiQuotaSyncUrl,
                hasNotificationAccess = mediaController.isNotificationAccessGranted(),
                forceRemoteSync = forceRemoteSync
            )
            widgetRuntime.update { it.copy(aiQuota = snap) }
            if (forceRemoteSync) {
                soundEngine.playConfirm(settings.retroSoundsEnabled)
                showStatusBanner(
                    snap.syncError ?: if (snap.hasUsageAccess) "AI QUOTA // AUTO SYNCED" else "AI QUOTA // UPDATED"
                )
            }
        }
    }

    fun openAiProviderApp(provider: AiProviderId) {
        playKeySound()
        aiQuotaRepo.openProviderAppOrWeb(provider)
        if (provider.packageName.isNotEmpty()) {
            val state = uiState.value
            val match = state.allApps.firstOrNull { app ->
                app.packageName == provider.packageName &&
                    app.componentKey !in state.settings.vaultedComponents
            }
            if (match != null) {
                viewModelScope.launch { settingsRepo.recordRecentAppLaunch(match.componentKey) }
            }
        }
    }

    fun openAiProviderWeb(provider: AiProviderId) {
        playKeySound()
        aiQuotaRepo.openProviderWebUsage(provider)
    }

    fun adjustAiProviderQuota(provider: AiProviderId, newRemainingPercent: Int?) {
        val cfg = uiState.value.settings.aiServices.firstOrNull { it.provider == provider } ?: return
        val nowMs = System.currentTimeMillis()
        val resetAtMs = if (newRemainingPercent != null && newRemainingPercent < 100) {
            if (cfg.windowResetAtMs > nowMs) cfg.windowResetAtMs
            else nowMs + cfg.windowHours.coerceAtLeast(1) * 3_600_000L
        } else {
            0L
        }
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setAiServiceManualQuota(provider, newRemainingPercent, resetAtMs)
            showStatusBanner(
                if (newRemainingPercent == null) "${provider.shortCode} // AUTO TRACKING"
                else "${provider.shortCode} // ${newRemainingPercent}% LEFT"
            )
        }
    }

    fun updateAiServiceConfig(updated: AiServiceConfig) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.updateAiService(updated)
        }
    }

    fun setAiQuotaSyncUrl(url: String) {
        viewModelScope.launch {
            val trimmed = url.trim()
            if (trimmed.isNotEmpty() && !dev.moonmark.launcher.data.SafeHttp.isValidHttpsUrl(trimmed)) {
                soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
                showStatusBanner("SYNC URL MUST START WITH HTTPS://")
                return@launch
            }
            settingsRepo.setAiQuotaSyncUrl(trimmed)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner(if (trimmed.isEmpty()) "AI SYNC URL CLEARED" else "AI AUTO-SYNC URL SAVED")
            refreshAiQuota(forceRemoteSync = true)
        }
    }

    // --- Weather & World Clock ---

    fun refreshWeather() {
        viewModelScope.launch { refreshWeatherIfStale(force = true) }
    }

    private suspend fun refreshWeatherIfStale(
        force: Boolean,
        settingsOverride: LauncherSettings? = null
    ) {
        val settings = settingsOverride ?: settingsRepo.settingsFlow.first()
        val weatherVisible = (settings.showWidgetBay && HomeWidgetType.WEATHER_WORLD_CLOCK in settings.enabledWidgets) ||
            (settings.showClockWidget && settings.homeClockStyle == HomeClockStyle.LUNAR_DIAL)
        if (!force && !weatherVisible) return

        val nowElapsed = SystemClock.elapsedRealtime()
        if (!force && nowElapsed < weatherBackoffUntilElapsedMs) return

        val current = widgetRuntime.value.weather
        val thirtyMinutesMs = 30L * 60L * 1000L
        val fresh = current.isLoaded &&
            current.cityName.equals(settings.weatherCity, ignoreCase = true) &&
            (System.currentTimeMillis() - current.updatedAtMs) < thirtyMinutesMs
        if (!force && fresh) return

        widgetRuntime.update {
            it.copy(weather = it.weather.copy(isLoading = true, error = null))
        }
        val result = weatherRepo.fetchForecast(
            cityName = settings.weatherCity,
            latitude = settings.weatherLatitude,
            longitude = settings.weatherLongitude
        )
        result.onSuccess { snapshot ->
            weatherFailureStreak = 0
            weatherBackoffUntilElapsedMs = 0L
            settingsRepo.saveCachedWeather(snapshot)
            widgetRuntime.update { it.copy(weather = snapshot) }
        }.onFailure {
            weatherFailureStreak = (weatherFailureStreak + 1).coerceAtMost(4)
            val backoffMin = when (weatherFailureStreak) {
                1 -> 2L
                2 -> 4L
                3 -> 8L
                else -> 15L
            }
            weatherBackoffUntilElapsedMs = SystemClock.elapsedRealtime() + backoffMin * 60_000L
            widgetRuntime.update {
                it.copy(
                    weather = it.weather.copy(
                        isLoading = false,
                        error = if (it.weather.isLoaded) null else "OFFLINE // TAP SYNC"
                    )
                )
            }
        }
    }

    fun searchWeatherCity(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            widgetRuntime.update { it.copy(weather = it.weather.copy(isLoading = true, error = null)) }
            weatherRepo.searchCity(clean)
                .onSuccess { city ->
                    settingsRepo.setWeatherLocation(city.name, city.latitude, city.longitude)
                    val updated = settingsRepo.settingsFlow.first().copy(
                        weatherCity = city.name,
                        weatherLatitude = city.latitude,
                        weatherLongitude = city.longitude
                    )
                    soundEngine.playConfirm(updated.retroSoundsEnabled)
                    showStatusBanner("WEATHER // ${city.name}")
                    refreshWeatherIfStale(force = true, settingsOverride = updated)
                }
                .onFailure {
                    soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
                    widgetRuntime.update {
                        it.copy(weather = it.weather.copy(isLoading = false, error = "CITY NOT FOUND"))
                    }
                }
        }
    }

    fun cycleWeatherCityPreset() {
        val presets = PresetLocations.cities
        viewModelScope.launch {
            val currentSettings = settingsRepo.settingsFlow.first()
            val curIdx = presets.indexOfFirst { it.name.equals(currentSettings.weatherCity, ignoreCase = true) }
            val next = presets[(curIdx + 1) % presets.size]
            settingsRepo.setWeatherLocation(next.name, next.latitude, next.longitude)
            showStatusBanner("WEATHER // ${next.name}")
            refreshWeatherIfStale(
                force = true,
                settingsOverride = currentSettings.copy(
                    weatherCity = next.name,
                    weatherLatitude = next.latitude,
                    weatherLongitude = next.longitude
                )
            )
        }
    }

    fun toggleWeatherUnit() {
        val next = !uiState.value.settings.weatherUseFahrenheit
        viewModelScope.launch {
            settingsRepo.updateBooleanSetting(weatherUseFahrenheit = next)
        }
    }

    fun cycleWorldClock() {
        val zones = PresetLocations.worldClocks
        val current = uiState.value.settings.worldClockZoneId
        val idx = zones.indexOfFirst { it.zoneId == current }
        val next = zones[(idx + 1) % zones.size]
        viewModelScope.launch {
            settingsRepo.setWorldClock(next.shortCode, next.zoneId)
            showStatusBanner("WORLD CLOCK // ${next.label}")
        }
    }

    // --- Habits & Countdown ---

    fun addHabit(title: String) {
        viewModelScope.launch {
            settingsRepo.addHabit(title)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
        }
    }

    fun toggleHabitToday(id: String) {
        viewModelScope.launch {
            settingsRepo.toggleHabitToday(id)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
        }
    }

    fun removeHabit(id: String) {
        viewModelScope.launch {
            val removed = settingsRepo.removeHabit(id)
            playKeySound()
            if (removed != null) {
                showUndoBanner("HABIT REMOVED", PendingUndoAction.Habit(removed))
            }
        }
    }

    fun updateCountdown(title: String, isoDate: String) {
        viewModelScope.launch {
            settingsRepo.setCountdown(title, isoDate)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("COUNTDOWN UPDATED")
        }
    }

    fun setDailyStepGoal(goal: Int) {
        playKeySound()
        val clamped = goal.coerceIn(1000, 50000)
        viewModelScope.launch {
            settingsRepo.setStepGoal(clamped)
            showStatusBanner("STEP GOAL // $clamped")
        }
    }

    // --- Hardware Controls & Usage ---

    fun openUsageAccessSettings() = healthUsageRepo.openUsageAccessSettings()

    fun toggleTorch() {
        viewModelScope.launch {
            if (!hardwareRepo.toggleTorch()) {
                soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
                showStatusBanner("FLASHLIGHT UNAVAILABLE")
            }
        }
    }

    fun cycleRingerProfile() = hardwareRepo.cycleRingerProfileAsync(viewModelScope)

    fun stepMediaVolume(delta: Int) = hardwareRepo.stepMediaVolumeAsync(viewModelScope, delta)

    fun openNetworkPanel() = hardwareRepo.openNetworkPanel()

    fun openBluetoothSettings() = hardwareRepo.openBluetoothSettings()

    // --- Pomodoro Focus Timer ---

    fun toggleFocusRunning() {
        var nowRunning = false
        var startedBreak = false
        var remainingAtStart = 0
        _focusTimerState.update { cur ->
            if (cur.isRunning) {
                nowRunning = false
                cur.copy(isRunning = false)
            } else {
                nowRunning = true
                startedBreak = cur.isBreakPhase
                remainingAtStart = cur.remainingSeconds.coerceAtLeast(1)
                cur.copy(isRunning = true)
            }
        }
        if (!nowRunning) {
            focusTimerJob?.cancel()
            focusDeadlineElapsedMs = 0L
            showStatusBanner("FOCUS PAUSED")
        } else {
            launchFocusCountdown(remainingAtStart, startedBreak)
        }
    }

    fun startFocusForMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 90)
        focusTimerJob?.cancel()
        viewModelScope.launch { settingsRepo.setFocusMinutes(clamped) }
        _focusTimerState.update {
            it.copy(
                focusDurationMinutes = clamped,
                remainingSeconds = clamped * 60,
                isRunning = true,
                isBreakPhase = false
            )
        }
        launchFocusCountdown(clamped * 60, startedBreak = false)
    }

    private fun launchFocusCountdown(remainingAtStart: Int, startedBreak: Boolean) {
        focusDeadlineElapsedMs = SystemClock.elapsedRealtime() + remainingAtStart * 1_000L
        showStatusBanner(if (startedBreak) "BREAK STARTED" else "DEEP FOCUS ACTIVE")
        focusTimerJob?.cancel()
        focusTimerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val remainingMs = focusDeadlineElapsedMs - SystemClock.elapsedRealtime()
                val remainingSec = ((remainingMs + 999L) / 1_000L).toInt().coerceAtLeast(0)
                var finishedPhase: Boolean? = null
                _focusTimerState.update { active ->
                    finishedPhase = null
                    if (!active.isRunning) return@update active
                    if (remainingSec > 0) {
                        active.copy(remainingSeconds = remainingSec)
                    } else {
                        finishedPhase = active.isBreakPhase
                        val nextBreak = !active.isBreakPhase
                        val nextSeconds = if (nextBreak) 5 * 60 else active.focusDurationMinutes * 60
                        val nextDone = if (active.isBreakPhase) active.completedSessions else active.completedSessions + 1
                        active.copy(
                            isRunning = false,
                            isBreakPhase = nextBreak,
                            remainingSeconds = nextSeconds,
                            completedSessions = nextDone
                        )
                    }
                }
                val wasBreak = finishedPhase
                if (wasBreak != null) {
                    focusDeadlineElapsedMs = 0L
                    soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
                    showStatusBanner(
                        if (wasBreak) "BREAK COMPLETE // READY"
                        else "FOCUS SESSION COMPLETE!"
                    )
                    break
                }
            }
        }
    }

    fun resetFocusTimer() {
        focusTimerJob?.cancel()
        val mins = uiState.value.settings.focusMinutes
        _focusTimerState.update {
            it.copy(
                focusDurationMinutes = mins,
                remainingSeconds = mins * 60,
                isRunning = false,
                isBreakPhase = false
            )
        }
    }

    fun cycleFocusDuration() {
        val options = listOf(15, 25, 45)
        val cur = uiState.value.settings.focusMinutes
        val next = options[(options.indexOf(cur) + 1) % options.size]
        focusTimerJob?.cancel()
        viewModelScope.launch {
            settingsRepo.setFocusMinutes(next)
            _focusTimerState.update {
                it.copy(
                    focusDurationMinutes = next,
                    remainingSeconds = next * 60,
                    isRunning = false,
                    isBreakPhase = false
                )
            }
        }
    }

    fun toggleFocusLock() {
        val next = !uiState.value.settings.focusLockEnabled
        viewModelScope.launch {
            settingsRepo.updateBooleanSetting(focusLockEnabled = next)
            showStatusBanner(if (next) "FOCUS LOCK ENABLED" else "FOCUS LOCK OFF")
        }
    }

    // --- Widget Bay Config ---

    fun toggleWidgetEnabled(widget: HomeWidgetType) {
        playKeySound()
        viewModelScope.launch { settingsRepo.toggleWidgetEnabled(widget) }
    }

    fun moveWidget(widget: HomeWidgetType, delta: Int) {
        playKeySound()
        viewModelScope.launch { settingsRepo.moveWidget(widget, delta) }
    }

    // --- Navigation & Drawer ---

    fun onHomePressed() {
        val cur = overlayState.value
        val alreadyCleanHome = !cur.isDrawerOpen &&
            !cur.isSettingsOpen &&
            !cur.isNotificationDigestOpen &&
            cur.vaultMode == VaultUiMode.CLOSED &&
            cur.openFolderId == null &&
            cur.contextMenuApp == null &&
            cur.frictionChallenge == null &&
            !cur.forceShowSetupWizard

        if (alreadyCleanHome) {
            val homeAction = uiState.value.settings.homePressAction
            if (homeAction != GestureAction.NONE) {
                dispatchGesture(homeAction)
            }
            return
        }

        cooldownJob?.cancel()
        overlayState.update {
            it.copy(
                isDrawerOpen = false,
                drawerSearchQuery = "",
                requestDrawerSearchFocus = false,
                isSettingsOpen = false,
                isNotificationDigestOpen = false,
                vaultMode = VaultUiMode.CLOSED,
                openFolderId = null,
                contextMenuApp = null,
                frictionChallenge = null
            )
        }
    }

    // --- Phase 3: Private Vault & Scheduled Detox Profiles ---

    fun openVaultPinChallenge() {
        playKeySound()
        overlayState.update {
            it.copy(
                vaultMode = VaultUiMode.PIN_CHALLENGE,
                isSettingsOpen = false,
                isDrawerOpen = false,
                contextMenuApp = null
            )
        }
    }

    fun unlockVaultDirectly() {
        soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
        overlayState.update {
            it.copy(
                vaultMode = VaultUiMode.UNLOCKED,
                vaultFailedAttempts = 0,
                vaultLockoutUntilElapsedMs = 0L,
                isVerifyingVaultPin = false,
                isSettingsOpen = false,
                isDrawerOpen = false,
                contextMenuApp = null
            )
        }
    }

    fun submitVaultPin(candidate: String) {
        val nowElapsed = SystemClock.elapsedRealtime()
        val snap = overlayState.value
        if (snap.isVerifyingVaultPin || nowElapsed < snap.vaultLockoutUntilElapsedMs) return
        overlayState.update { it.copy(isVerifyingVaultPin = true) }
        viewModelScope.launch {
            val currentSettings = settingsRepo.settingsFlow.first()
            val stored = currentSettings.vaultPinHash
            val ok = withContext(Dispatchers.Default) {
                VaultPinSecurity.verifyPin(candidate, stored)
            }
            if (ok) {
                if (VaultPinSecurity.isLegacyPlaintext(stored)) {
                    settingsRepo.migrateLegacyVaultPinIfNeeded(candidate)
                }
                unlockVaultDirectly()
            } else {
                soundEngine.playError(currentSettings.retroSoundsEnabled)
                overlayState.update { st ->
                    val nextAttempts = st.vaultFailedAttempts + 1
                    val lockSec = VaultPinSecurity.lockoutDurationSeconds(nextAttempts)
                    val lockUntil = if (lockSec > 0) {
                        SystemClock.elapsedRealtime() + lockSec * 1_000L
                    } else {
                        st.vaultLockoutUntilElapsedMs
                    }
                    st.copy(
                        vaultFailedAttempts = nextAttempts,
                        vaultLockoutUntilElapsedMs = lockUntil,
                        isVerifyingVaultPin = false
                    )
                }
            }
        }
    }

    fun setupVaultPin(newPin: String) {
        viewModelScope.launch {
            settingsRepo.setVaultPin(newPin)
            unlockVaultDirectly()
            showStatusBanner("VAULT PASSCODE SET")
        }
    }

    fun onVaultSetupMismatch() {
        soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
    }

    fun closeVault() {
        playKeySound()
        overlayState.update { it.copy(vaultMode = VaultUiMode.CLOSED, isVerifyingVaultPin = false) }
    }

    fun setVaultedApp(app: AppEntry, vaulted: Boolean) {
        viewModelScope.launch {
            val cur = settingsRepo.settingsFlow.first()
            settingsRepo.setVaulted(app.componentKey, vaulted)
            soundEngine.playConfirm(cur.retroSoundsEnabled)
            val msg = when {
                vaulted && !cur.hasVaultPin -> "LOCKED IN VAULT // OPEN VAULT TO SET PIN"
                vaulted -> "LOCKED IN VAULT: ${app.label.uppercase()}"
                else -> "REMOVED FROM VAULT: ${app.label.uppercase()}"
            }
            showStatusBanner(msg)
        }
        dismissAppContextMenu()
    }

    fun updateVaultPin(newPin: String) {
        viewModelScope.launch {
            settingsRepo.setVaultPin(newPin)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("VAULT PIN UPDATED")
        }
    }

    fun launchVaultApp(app: AppEntry) {
        playKeySound()
        closeVault()
        launchAppImmediately(app, recordRecent = false)
    }

    fun toggleWorkProfileEnabled() {
        val next = !uiState.value.settings.workProfileEnabled
        playKeySound()
        viewModelScope.launch {
            settingsRepo.updateWorkProfile(enabled = next)
            showStatusBanner(if (next) "WORK SCHEDULE ON" else "WORK SCHEDULE OFF")
        }
    }

    fun cycleWorkWindowPreset() {
        val presets = listOf(
            (8 * 60) to (16 * 60),
            (9 * 60) to (17 * 60),
            (10 * 60) to (18 * 60)
        )
        val cur = uiState.value.settings.workStartMinute to uiState.value.settings.workEndMinute
        val next = presets[(presets.indexOf(cur) + 1) % presets.size]
        playKeySound()
        viewModelScope.launch {
            settingsRepo.updateWorkProfile(startMinute = next.first, endMinute = next.second)
        }
    }

    fun cycleWorkTheme() {
        val all = LauncherThemeId.entries
        val cur = uiState.value.settings.workThemeId
        val next = all[(all.indexOf(cur) + 1) % all.size]
        playKeySound()
        viewModelScope.launch { settingsRepo.updateWorkProfile(themeId = next) }
    }

    fun toggleNightDetoxEnabled() {
        val next = !uiState.value.settings.nightDetoxEnabled
        playKeySound()
        viewModelScope.launch {
            settingsRepo.updateNightDetoxProfile(enabled = next)
            showStatusBanner(if (next) "NIGHT DETOX SCHEDULE ON" else "NIGHT DETOX OFF")
        }
    }

    fun cycleNightWindowPreset() {
        val presets = listOf(
            (21 * 60 + 30) to (6 * 60 + 30),
            (22 * 60 + 30) to (7 * 60),
            (23 * 60) to (8 * 60)
        )
        val cur = uiState.value.settings.nightDetoxStartMinute to uiState.value.settings.nightDetoxEndMinute
        val next = presets[(presets.indexOf(cur) + 1) % presets.size]
        playKeySound()
        viewModelScope.launch {
            settingsRepo.updateNightDetoxProfile(startMinute = next.first, endMinute = next.second)
        }
    }

    fun cycleNightTheme() {
        val all = LauncherThemeId.entries
        val cur = uiState.value.settings.nightDetoxThemeId
        val next = all[(all.indexOf(cur) + 1) % all.size]
        playKeySound()
        viewModelScope.launch { settingsRepo.updateNightDetoxProfile(themeId = next) }
    }

    // --- Smart Folders, Aliases, Digest & Native Widget ---

    fun openFolder(folderId: String) {
        playKeySound()
        overlayState.update { it.copy(openFolderId = folderId) }
    }

    fun closeFolder() {
        overlayState.update { it.copy(openFolderId = null) }
    }

    fun createNewFolder(initialApp: AppEntry? = null) {
        val currentCount = uiState.value.settings.folders.size
        if (currentCount >= LauncherSettings.MAX_FOLDERS) {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("MAX ${LauncherSettings.MAX_FOLDERS} FOLDERS REACHED")
            return
        }
        viewModelScope.launch {
            val defaultNames = listOf("COMM", "WORK", "MEDIA", "TOOLS", "FINANCE", "DAILY", "LAB", "VAULT")
            val defaultGlyphs = FolderGlyph.entries
            val title = defaultNames.getOrElse(currentCount) { "FOLDER ${currentCount + 1}" }
            val glyph = defaultGlyphs[currentCount % defaultGlyphs.size]
            val created = settingsRepo.createFolder(
                title = title,
                glyph = glyph,
                initialKeys = listOfNotNull(initialApp?.componentKey),
                isEnlarged = true
            )
            if (created != null) {
                soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
                dismissAppContextMenu()
                overlayState.update { it.copy(openFolderId = created.id) }
                showStatusBanner("CREATED 2x2 FOLDER // ${created.title}")
            }
        }
    }

    fun updateFolder(folder: HomeFolder) {
        playKeySound()
        viewModelScope.launch { settingsRepo.updateFolder(folder) }
    }

    fun toggleAppInFolder(folderId: String, componentKey: String) {
        playKeySound()
        viewModelScope.launch { settingsRepo.toggleAppInFolder(folderId, componentKey) }
    }

    fun deleteFolder(folderId: String) {
        playKeySound()
        closeFolder()
        viewModelScope.launch {
            settingsRepo.deleteFolder(folderId)
            showStatusBanner("FOLDER DELETED")
        }
    }

    fun setAppAlias(app: AppEntry, alias: String) {
        viewModelScope.launch {
            settingsRepo.setAppAlias(app.componentKey, alias)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner(
                if (alias.isBlank()) "RESET NAME: ${app.label.uppercase()}"
                else "ALIASED -> ${alias.uppercase()}"
            )
        }
    }

    fun movePinnedApp(app: AppEntry, delta: Int) {
        playKeySound()
        viewModelScope.launch {
            if (uiState.value.settings.homeAppsSortMode != HomeAppsSortMode.MANUAL) {
                settingsRepo.setHomeAppsSortMode(HomeAppsSortMode.MANUAL)
            }
            settingsRepo.movePinnedApp(app.componentKey, delta)
        }
    }

    fun setHomeAppsSortMode(mode: HomeAppsSortMode) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setHomeAppsSortMode(mode)
            showStatusBanner("HOME ORDER // ${mode.displayName}")
        }
    }

    fun cycleHomeAppsSortMode() {
        val all = HomeAppsSortMode.entries
        val current = uiState.value.settings.homeAppsSortMode
        val next = all[(all.indexOf(current) + 1) % all.size]
        setHomeAppsSortMode(next)
    }

    // --- GitHub Releases Auto-Updater ---

    fun toggleAutoUpdateEnabled() {
        playKeySound()
        val next = !uiState.value.settings.autoUpdateEnabled
        viewModelScope.launch {
            settingsRepo.setAutoUpdateEnabled(next)
            showStatusBanner(if (next) "AUTO-UPDATE FROM GITHUB ON" else "AUTO-UPDATE PAUSED")
            if (next) {
                checkForAppUpdate(manual = false)
            }
        }
    }

    fun checkForAppUpdate(manual: Boolean = true) {
        if (updateJob?.isActive == true) {
            if (manual) showStatusBanner("UPDATE CHECK IN PROGRESS...")
            return
        }
        if (manual) {
            playKeySound()
        }
        updateJob = viewModelScope.launch {
            val settings = settingsRepo.settingsFlow.first()
            val curVersion = BuildConfig.VERSION_NAME
            if (manual) {
                overlayState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            status = AppUpdateStatus.CHECKING,
                            currentVersionName = curVersion,
                            errorMessage = null,
                            isBannerDismissed = false
                        )
                    )
                }
            }

            val releaseResult = appUpdateRepo.fetchLatestRelease()
            releaseResult.onFailure { err ->
                updateFailureStreak = (updateFailureStreak + 1).coerceAtMost(4)
                val backoffMin = when (updateFailureStreak) {
                    1 -> 15L
                    2 -> 30L
                    else -> 60L
                }
                updateBackoffUntilElapsedMs = SystemClock.elapsedRealtime() + backoffMin * 60_000L
                val msg = (err.message?.takeIf { it.isNotBlank() } ?: "UPDATE CHECK FAILED").uppercase()
                if (manual) {
                    overlayState.update { st ->
                        st.copy(
                            appUpdate = st.appUpdate.copy(
                                status = AppUpdateStatus.ERROR,
                                currentVersionName = curVersion,
                                errorMessage = msg
                            )
                        )
                    }
                    soundEngine.playError(settings.retroSoundsEnabled)
                    showStatusBanner(msg)
                }
                return@launch
            }

            updateFailureStreak = 0
            updateBackoffUntilElapsedMs = 0L
            val nowMs = System.currentTimeMillis()
            settingsRepo.recordUpdateCheck(nowMs)

            val release = releaseResult.getOrNull()
            if (release == null || !GitHubUpdateLogic.isRemoteVersionNewer(curVersion, release.tagName)) {
                overlayState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            status = AppUpdateStatus.UP_TO_DATE,
                            currentVersionName = curVersion,
                            latestRelease = null,
                            downloadedApkPath = null,
                            lastCheckedAtMs = nowMs,
                            errorMessage = null,
                            isBannerDismissed = false
                        )
                    )
                }
                if (manual) {
                    soundEngine.playConfirm(settings.retroSoundsEnabled)
                    showStatusBanner("UP TO DATE // V$curVersion")
                }
                return@launch
            }

            // Newer version found on GitHub Releases!
            val isSkippedOnHome = !manual && settings.skippedUpdateTag == release.tagName
            if (manual && settings.skippedUpdateTag == release.tagName) {
                settingsRepo.setSkippedUpdateTag("")
            }

            overlayState.update { st ->
                st.copy(
                    appUpdate = AppUpdateSnapshot(
                        status = if (isSkippedOnHome) AppUpdateStatus.AVAILABLE else AppUpdateStatus.DOWNLOADING,
                        currentVersionName = curVersion,
                        latestRelease = release,
                        downloadedBytes = 0L,
                        totalBytes = release.apkSizeBytes,
                        lastCheckedAtMs = nowMs,
                        isBannerDismissed = isSkippedOnHome
                    )
                )
            }

            if (isSkippedOnHome) return@launch

            if (manual) {
                showStatusBanner("FOUND ${release.tagName.uppercase()} // DOWNLOADING...")
            }

            val dlResult = appUpdateRepo.downloadAndVerifyApk(
                release = release,
                onProgress = { downloaded, total ->
                    overlayState.update { st ->
                        st.copy(
                            appUpdate = st.appUpdate.copy(
                                status = AppUpdateStatus.DOWNLOADING,
                                downloadedBytes = downloaded,
                                totalBytes = if (total > 0L) total else st.appUpdate.totalBytes
                            )
                        )
                    }
                },
                onVerifying = {
                    overlayState.update { st ->
                        st.copy(
                            appUpdate = st.appUpdate.copy(status = AppUpdateStatus.VERIFYING)
                        )
                    }
                }
            )

            dlResult.onFailure { err ->
                val msg = (err.message?.takeIf { it.isNotBlank() } ?: "DOWNLOAD FAILED").uppercase()
                overlayState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            status = AppUpdateStatus.ERROR,
                            errorMessage = msg
                        )
                    )
                }
                if (manual) {
                    soundEngine.playError(settings.retroSoundsEnabled)
                    showStatusBanner(msg)
                }
                return@launch
            }

            val apkFile = dlResult.getOrThrow()
            val canInstall = appUpdateRepo.canRequestPackageInstalls()
            val readyStatus = if (canInstall) {
                AppUpdateStatus.READY_TO_INSTALL
            } else {
                AppUpdateStatus.NEEDS_INSTALL_PERMISSION
            }

            overlayState.update { st ->
                st.copy(
                    appUpdate = st.appUpdate.copy(
                        status = readyStatus,
                        downloadedApkPath = apkFile.absolutePath,
                        downloadedBytes = apkFile.length(),
                        totalBytes = apkFile.length(),
                        errorMessage = null,
                        isBannerDismissed = false
                    )
                )
            }

            if (manual) {
                installReadyUpdateInternal(apkFile)
            } else if (appUpdateRepo.canSilentlySelfUpdate()) {
                // Unattended self-update on Android 12+ when Moonmark is installer of record
                installReadyUpdateInternal(apkFile)
            }
        }
    }

    fun installReadyUpdate() {
        playKeySound()
        val snap = overlayState.value.appUpdate
        val apkPath = snap.downloadedApkPath
        if (apkPath.isNullOrBlank()) {
            checkForAppUpdate(manual = true)
            return
        }
        val apkFile = File(apkPath)
        if (!apkFile.isFile) {
            checkForAppUpdate(manual = true)
            return
        }
        viewModelScope.launch {
            installReadyUpdateInternal(apkFile)
        }
    }

    private suspend fun installReadyUpdateInternal(apkFile: File) {
        if (!appUpdateRepo.canRequestPackageInstalls()) {
            pendingInstallAfterPermission = true
            settingsRepo.setPendingUpdateInstall(true)
            overlayState.update { st ->
                st.copy(
                    appUpdate = st.appUpdate.copy(
                        status = AppUpdateStatus.NEEDS_INSTALL_PERMISSION,
                        errorMessage = null
                    )
                )
            }
            val opened = appUpdateRepo.openInstallPermissionSettings()
            showStatusBanner(
                if (opened) "ALLOW UNKNOWN APPS TO INSTALL UPDATE"
                else "ENABLE INSTALL UNKNOWN APPS IN SETTINGS"
            )
            return
        }
        settingsRepo.setPendingUpdateInstall(false)

        overlayState.update { st ->
            st.copy(
                appUpdate = st.appUpdate.copy(
                    status = AppUpdateStatus.INSTALLING,
                    errorMessage = null
                )
            )
        }
        val installRes = appUpdateRepo.installDownloadedApk(apkFile)
        installRes.onFailure { err ->
            val msg = (err.message?.takeIf { it.isNotBlank() } ?: "INSTALL FAILED").uppercase()
            overlayState.update { st ->
                st.copy(
                    appUpdate = st.appUpdate.copy(
                        status = AppUpdateStatus.ERROR,
                        errorMessage = msg
                    )
                )
            }
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner(msg)
        }
    }

    fun dismissUpdateBanner() {
        playKeySound()
        val tag = overlayState.value.appUpdate.latestRelease?.tagName.orEmpty()
        overlayState.update { st ->
            st.copy(appUpdate = st.appUpdate.copy(isBannerDismissed = true))
        }
        if (tag.isNotBlank()) {
            viewModelScope.launch { settingsRepo.setSkippedUpdateTag(tag) }
        }
    }

    fun openUpdateReleasePage() {
        playKeySound()
        val url = overlayState.value.appUpdate.latestRelease?.htmlUrl
            ?: GitHubUpdateLogic.RELEASES_PAGE_URL
        if (!appUpdateRepo.openReleasePageInBrowser(url)) {
            showStatusBanner("UNABLE TO OPEN RELEASE PAGE")
        }
    }

    fun openNotificationDigest() {
        playKeySound()
        overlayState.update { it.copy(isNotificationDigestOpen = true) }
    }

    fun closeNotificationDigest() {
        overlayState.update { it.copy(isNotificationDigestOpen = false) }
    }

    fun dismissDigestNotifications(keys: List<String>) {
        if (keys.isEmpty()) return
        playKeySound()
        val ok = NotificationDigestBridge.dismissNotificationKeys(keys)
        if (!ok) {
            showStatusBanner("NOTIFICATION SERVICE DISCONNECTED")
        }
    }

    fun clearAllDigestNotifications() {
        playKeySound()
        val ok = NotificationDigestBridge.dismissAllNotifications()
        if (ok) {
            showStatusBanner("CLEARABLE NOTIFICATIONS DISMISSED")
        } else {
            showStatusBanner("NOTIFICATION SERVICE DISCONNECTED")
        }
    }

    fun setDigestPackageMuted(packageName: String, muted: Boolean) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setDigestPackageMuted(packageName, muted)
            val shortName = packageName.substringAfterLast('.').uppercase()
            showStatusBanner(if (muted) "DIGEST MUTED // $shortName" else "DIGEST UNMUTED // $shortName")
        }
    }

    fun launchPackageFromDigest(packageName: String) {
        closeNotificationDigest()
        val state = uiState.value
        val vaultedPkgs = state.settings.vaultedComponents.map { it.substringBefore('/') }.toSet()
        if (packageName in vaultedPkgs) return
        val match = state.allApps.firstOrNull {
            it.packageName == packageName && it.componentKey !in state.settings.vaultedComponents
        }
        if (match != null) {
            onAppClicked(match)
        }
    }

    fun onNativeWidgetBound(widgetId: Int, label: String, onEvicted: (List<Int>) -> Unit = {}) {
        viewModelScope.launch {
            val evicted = settingsRepo.addHostedWidgetSlot(HostedWidgetSlot(widgetId = widgetId, label = label))
            if (evicted.isNotEmpty()) onEvicted(evicted)
            soundEngine.playConfirm(settingsRepo.settingsFlow.first().retroSoundsEnabled)
            showStatusBanner("WIDGET ADDED // ${label.uppercase()}")
        }
    }

    fun removeHostedWidget(widgetId: Int) {
        viewModelScope.launch {
            settingsRepo.removeHostedWidgetSlot(widgetId)
            playKeySound()
            showStatusBanner("ANDROID WIDGET REMOVED")
        }
    }

    fun updateHostedWidgetSize(widgetId: Int, size: WidgetHeightSize) {
        viewModelScope.launch {
            settingsRepo.updateHostedWidgetSize(widgetId, size)
            showStatusBanner("WIDGET HEIGHT // ${size.displayName}")
        }
    }

    fun openDrawer(focusSearch: Boolean = false) {
        playKeySound()
        val autoFocus = focusSearch || uiState.value.settings.autoFocusSearchInDrawer
        overlayState.update {
            it.copy(
                isDrawerOpen = true,
                isSettingsOpen = false,
                drawerSearchQuery = "",
                requestDrawerSearchFocus = autoFocus
            )
        }
    }

    fun closeDrawer() {
        playKeySound()
        overlayState.update {
            it.copy(
                isDrawerOpen = false,
                drawerSearchQuery = "",
                requestDrawerSearchFocus = false
            )
        }
    }

    fun onDrawerSearchFocusConsumed() {
        overlayState.update { it.copy(requestDrawerSearchFocus = false) }
    }

    fun updateDrawerSearchQuery(query: String) {
        overlayState.update { it.copy(drawerSearchQuery = query) }
        contactSearchJob?.cancel()
        if (query.trim().length >= 2 && overlayState.value.hasContactsPermission) {
            contactSearchJob = viewModelScope.launch {
                delay(120L)
                val hits = contactRepo.search(query)
                overlayState.update { it.copy(contactSearchMatches = hits) }
            }
        } else if (overlayState.value.contactSearchMatches.isNotEmpty()) {
            overlayState.update { it.copy(contactSearchMatches = emptyList()) }
        }

        val state = uiState.value
        if (state.settings.autoLaunchSingleMatch && query.trim().length >= 2) {
            val matches = AppFilterLogic.filterAndRank(
                apps = state.allApps,
                query = query,
                hiddenComponents = state.settings.hiddenComponents + state.settings.vaultedComponents,
                aliases = state.settings.appAliases
            )
            if (matches.size == 1) {
                onAppClicked(matches.first())
            }
        }
    }

    fun openSettings() {
        playKeySound()
        overlayState.update {
            it.copy(
                isSettingsOpen = true,
                isDrawerOpen = false,
                contextMenuApp = null
            )
        }
        viewModelScope.launch {
            val log = withContext(Dispatchers.IO) {
                LocalCrashHandler.readCrashLog(getApplication())
            }
            overlayState.update { it.copy(lastCrashLog = log) }
        }
    }

    fun clearLocalCrashLog() {
        playKeySound()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                LocalCrashHandler.clearCrashLog(getApplication())
            }
            overlayState.update { it.copy(lastCrashLog = null) }
            showStatusBanner("CRASH LOG CLEARED")
        }
    }

    fun executeSpotlightCommand(match: SpotlightCommandMatch) {
        playKeySound()
        closeDrawer()
        when (match.id) {
            SpotlightCommandId.TORCH -> toggleTorch()
            SpotlightCommandId.LOCK -> requestLockScreen()
            SpotlightCommandId.FOCUS -> {
                val mins = match.argument.toIntOrNull()?.coerceIn(5, 90)
                if (mins != null) startFocusForMinutes(mins) else toggleFocusRunning()
            }
            SpotlightCommandId.THEME -> {
                val arg = match.argument.trim().lowercase()
                if (arg.isEmpty()) {
                    cycleTheme()
                } else {
                    val matchedTheme = LauncherThemeId.entries.firstOrNull { t ->
                        t.name.lowercase().contains(arg) ||
                            t.displayName.lowercase().contains(arg) ||
                            t.shortCode.lowercase() == arg
                    }
                    if (matchedTheme != null) setTheme(matchedTheme) else cycleTheme()
                }
            }
            SpotlightCommandId.VAULT -> Unit // Handled by MainActivity biometric/PIN flow
            SpotlightCommandId.MUTE -> cycleRingerProfile()
            SpotlightCommandId.DIAL -> toggleHomeClockStyle()
            SpotlightCommandId.UPDATE -> checkForAppUpdate(manual = true)
            SpotlightCommandId.WIFI -> openNetworkPanel()
            SpotlightCommandId.BLUETOOTH -> openBluetoothSettings()
            SpotlightCommandId.TIMER -> {
                val mins = match.argument.toIntOrNull()?.coerceIn(5, 90)
                startFocusForMinutes(mins ?: uiState.value.settings.focusMinutes)
            }
            SpotlightCommandId.SETTINGS -> openSettings()
        }
    }

    fun closeSettings() {
        playKeySound()
        overlayState.update { it.copy(isSettingsOpen = false) }
    }

    fun openAppContextMenu(app: AppEntry) {
        playKeySound()
        shortcutLoadJob?.cancel()
        overlayState.update { it.copy(contextMenuApp = app, contextMenuShortcuts = emptyList()) }
        shortcutLoadJob = viewModelScope.launch {
            val shortcuts = appRepo.queryAppShortcuts(app)
            overlayState.update { st ->
                if (st.contextMenuApp?.componentKey == app.componentKey) {
                    st.copy(contextMenuShortcuts = shortcuts)
                } else {
                    st
                }
            }
        }
    }

    fun dismissAppContextMenu() {
        shortcutLoadJob?.cancel()
        overlayState.update { it.copy(contextMenuApp = null, contextMenuShortcuts = emptyList()) }
    }

    fun launchAppShortcut(shortcut: AppShortcutItem) {
        dismissAppContextMenu()
        val vaultedPkgs = uiState.value.settings.vaultedComponents.map { it.substringBefore('/') }.toSet()
        if (shortcut.packageName in vaultedPkgs) {
            showStatusBanner("APP IS LOCKED IN VAULT")
            return
        }
        val ok = appRepo.launchShortcut(shortcut.packageName, shortcut.id, shortcut.userSerial)
        if (ok) {
            val match = uiState.value.allApps.firstOrNull {
                it.packageName == shortcut.packageName && it.userSerial == shortcut.userSerial
            }
            if (match != null) {
                viewModelScope.launch { settingsRepo.recordRecentAppLaunch(match.componentKey) }
            }
        } else {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("SHORTCUT UNAVAILABLE")
        }
    }

    fun launchPinnedShortcut(entry: PinnedShortcutEntry) {
        playKeySound()
        val vaultedPkgs = uiState.value.settings.vaultedComponents.map { it.substringBefore('/') }.toSet()
        if (entry.packageName in vaultedPkgs) {
            showStatusBanner("SHORTCUT LOCKED IN VAULT")
            return
        }
        val ok = appRepo.launchShortcut(entry.packageName, entry.shortcutId, entry.userSerial)
        if (ok) {
            val match = uiState.value.allApps.firstOrNull {
                it.packageName == entry.packageName && it.userSerial == entry.userSerial
            }
            if (match != null) {
                viewModelScope.launch { settingsRepo.recordRecentAppLaunch(match.componentKey) }
            }
        } else {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("SHORTCUT EXPIRED")
        }
    }

    fun removePinnedShortcut(id: String) {
        playKeySound()
        viewModelScope.launch {
            val removed = settingsRepo.removePinnedShortcut(id)
            if (removed != null) {
                showUndoBanner("SHORTCUT REMOVED", PendingUndoAction.Shortcut(removed))
            } else {
                showStatusBanner("SHORTCUT REMOVED")
            }
        }
    }

    fun onAppClicked(app: AppEntry) {
        val state = uiState.value
        val policy = state.effectivePolicy
        val focusLockActive = state.isFocusLockActive
        val usageMap = state.healthUsage.packageMinutesToday

        if (FrictionGateLogic.shouldRequireFriction(
                componentKey = app.componentKey,
                settings = state.settings,
                focusLockActive = focusLockActive,
                effectiveModeOverride = policy.effectiveFrictionMode,
                packageUsageMinutesToday = usageMap
            )
        ) {
            val limitExceeded = FrictionGateLogic.isDailyLimitExceeded(
                componentKey = app.componentKey,
                settings = state.settings,
                packageUsageMinutesToday = usageMap
            )
            val limitMinutes = FrictionGateLogic.dailyLimitMinutesFor(app.componentKey, state.settings)
            playKeySound()
            startFrictionChallenge(app, state.settings, policy, limitExceeded, limitMinutes)
        } else {
            playKeySound()
            launchAppImmediately(app)
        }
    }

    private fun startFrictionChallenge(
        app: AppEntry,
        settings: LauncherSettings,
        policy: EffectiveDetoxPolicy,
        isDailyLimitExceeded: Boolean = false,
        dailyLimitMinutes: Int = 0
    ) {
        val (effectiveLength, cooldown) = FrictionGateLogic.effectiveChallengeParams(
            baseCodeLength = policy.effectiveCodeLength,
            baseCooldownSeconds = policy.effectiveCooldownSeconds,
            limitExceeded = isDailyLimitExceeded
        )
        val code = FrictionGateLogic.generateCode(effectiveLength)
        cooldownJob?.cancel()
        overlayState.update {
            it.copy(
                frictionChallenge = FrictionChallenge(
                    app = app,
                    expectedCode = code,
                    enteredDigits = "",
                    mismatchCount = 0,
                    remainingCooldownSeconds = cooldown,
                    cooldownTotalSeconds = cooldown,
                    selectedBudgetMinutes = if (settings.intentBudgetEnabled) settings.defaultBudgetMinutes else 0,
                    isDailyLimitExceeded = isDailyLimitExceeded,
                    dailyLimitMinutes = dailyLimitMinutes
                )
            )
        }
        if (cooldown > 0) {
            cooldownJob = viewModelScope.launch {
                for (rem in cooldown - 1 downTo 0) {
                    delay(1_000L)
                    overlayState.update { st ->
                        val active = st.frictionChallenge ?: return@update st
                        st.copy(frictionChallenge = active.copy(remainingCooldownSeconds = rem))
                    }
                }
            }
        }
    }

    fun onFrictionBudgetSelected(minutes: Int) {
        playKeySound()
        overlayState.update { st ->
            val active = st.frictionChallenge ?: return@update st
            st.copy(frictionChallenge = active.copy(selectedBudgetMinutes = minutes))
        }
        viewModelScope.launch { settingsRepo.setDefaultBudgetMinutes(minutes) }
    }

    fun onFrictionDigitPressed(digit: Char) {
        var evalResult: FrictionEvaluation? = null
        var matchedChallenge: FrictionChallenge? = null
        overlayState.update { st ->
            evalResult = null
            matchedChallenge = null
            val active = st.frictionChallenge ?: return@update st
            if (active.remainingCooldownSeconds > 0) return@update st
            val candidate = active.enteredDigits + digit
            val eval = FrictionGateLogic.evaluateInput(active.expectedCode, candidate)
            evalResult = eval
            when (eval) {
                FrictionEvaluation.IN_PROGRESS -> {
                    st.copy(frictionChallenge = active.copy(enteredDigits = candidate))
                }
                FrictionEvaluation.MATCHED -> {
                    matchedChallenge = active
                    st.copy(frictionChallenge = null)
                }
                FrictionEvaluation.MISMATCHED -> {
                    st.copy(
                        frictionChallenge = active.copy(
                            enteredDigits = "",
                            mismatchCount = active.mismatchCount + 1
                        )
                    )
                }
            }
        }
        when (evalResult) {
            FrictionEvaluation.IN_PROGRESS -> playKeySound()
            FrictionEvaluation.MISMATCHED -> soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            FrictionEvaluation.MATCHED -> {
                val matched = matchedChallenge ?: return
                cooldownJob?.cancel()
                val curSettings = uiState.value.settings
                soundEngine.playConfirm(curSettings.retroSoundsEnabled)
                val target = matched.app
                val budgetMin = if (curSettings.intentBudgetEnabled) matched.selectedBudgetMinutes else 0
                viewModelScope.launch { settingsRepo.recordFrictionUnlock() }
                if (budgetMin > 0) {
                    DetoxReminderScheduler.scheduleBudgetNudge(
                        context = getApplication(),
                        appLabel = curSettings.displayLabelFor(target),
                        budgetMinutes = budgetMin
                    )
                }
                launchAppImmediately(target)
                if (budgetMin > 0) {
                    showStatusBanner("BUDGET // ${budgetMin}M REMINDER SET")
                }
            }
            null -> Unit
        }
    }

    fun onFrictionBackspace() {
        playKeySound()
        overlayState.update { st ->
            val active = st.frictionChallenge ?: return@update st
            if (active.enteredDigits.isEmpty()) return@update st
            st.copy(
                frictionChallenge = active.copy(
                    enteredDigits = active.enteredDigits.dropLast(1)
                )
            )
        }
    }

    fun onFrictionClear() {
        playKeySound()
        overlayState.update { st ->
            val active = st.frictionChallenge ?: return@update st
            st.copy(frictionChallenge = active.copy(enteredDigits = ""))
        }
    }

    fun dismissFrictionChallenge(countAsResisted: Boolean = true) {
        val hadActive = overlayState.value.frictionChallenge != null
        cooldownJob?.cancel()
        overlayState.update { it.copy(frictionChallenge = null) }
        if (countAsResisted && hadActive) {
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            viewModelScope.launch { settingsRepo.recordImpulseResisted() }
            showStatusBanner("IMPULSE RESISTED // +1 TODAY")
        }
    }

    private fun launchAppImmediately(app: AppEntry, recordRecent: Boolean = true) {
        val launched = appRepo.launchApp(app, liteMode = uiState.value.settings.litePerformanceMode)
        if (launched) {
            if (recordRecent) {
                viewModelScope.launch { settingsRepo.recordRecentAppLaunch(app.componentKey) }
            }
            overlayState.update {
                it.copy(
                    isDrawerOpen = false,
                    drawerSearchQuery = "",
                    requestDrawerSearchFocus = false,
                    contactSearchMatches = emptyList(),
                    contextMenuApp = null
                )
            }
        } else {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("UNABLE TO LAUNCH ${app.label.uppercase()}")
        }
    }

    fun dispatchGesture(action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_DRAWER -> openDrawer(focusSearch = false)
            GestureAction.OPEN_SEARCH -> openDrawer(focusSearch = true)
            GestureAction.EXPAND_NOTIFICATIONS -> appRepo.expandNotificationShade()
            GestureAction.TOGGLE_THEME -> cycleTheme()
            GestureAction.OPEN_SETTINGS -> openSettings()
            GestureAction.OPEN_CAMERA -> appRepo.launchCamera()
            GestureAction.OPEN_DIALER -> appRepo.launchDialer()
            GestureAction.LOCK_SCREEN -> requestLockScreen()
        }
    }

    // --- Phase 4: Display Calibration, Custom Glyphs, Lock Service & Backup/Restore ---

    fun requestLockScreen() {
        playKeySound()
        if (!MoonmarkAccessibilityService.requestLockScreen()) {
            showStatusBanner("ENABLE MOONMARK LOCK IN ACCESSIBILITY")
            MoonmarkAccessibilityService.openAccessibilitySettings(getApplication())
        }
    }

    fun openAccessibilitySettings() {
        playKeySound()
        MoonmarkAccessibilityService.openAccessibilitySettings(getApplication())
    }

    fun setPixelIconGridSize(size: Int) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setPixelIconGridSize(size)
            showStatusBanner("1-BIT GRID // ${size}x$size PX")
        }
    }

    fun setEssentialsColumns(cols: Int) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setEssentialsColumns(cols)
            showStatusBanner("HOME GRID // $cols COLUMNS")
        }
    }

    fun setDisplayContrast(preset: DisplayContrastPreset) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setDisplayContrast(preset)
            showStatusBanner("CONTRAST // ${preset.displayName}")
        }
    }

    fun setDotGridDensity(density: DotGridDensity) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setDotGridDensity(density)
            showStatusBanner("DOT GRID // ${density.displayName}")
        }
    }

    fun setCustomAppGlyph(app: AppEntry, glyphName: String) {
        viewModelScope.launch {
            settingsRepo.setCustomAppGlyph(app.componentKey, glyphName)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner(
                if (glyphName.isBlank()) "ICON RESET: AUTO"
                else "PIXEL ICON -> $glyphName"
            )
        }
    }

    suspend fun buildBackupJsonAsync(): String =
        LauncherBackupCodec.exportToJson(settingsRepo.settingsFlow.first())

    fun notifyBackupExported(success: Boolean) {
        if (success) {
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("BACKUP EXPORTED TO JSON")
        } else {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("BACKUP EXPORT FAILED")
        }
    }

    fun notifyBackupImportFailed() {
        soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
        showStatusBanner("BACKUP IMPORT FAILED")
    }

    fun restoreFromBackupJson(rawJson: String) {
        viewModelScope.launch {
            val base = settingsRepo.settingsFlow.first()
            val result = withContext(Dispatchers.Default) {
                LauncherBackupCodec.importFromJson(rawJson, base)
            }
            result.onSuccess { restored ->
                settingsRepo.applyRestoredSettings(restored)
                soundEngine.playConfirm(restored.retroSoundsEnabled)
                showStatusBanner("CONFIG RESTORED FROM JSON")
            }.onFailure { err ->
                soundEngine.playError(base.retroSoundsEnabled)
                showStatusBanner("INVALID BACKUP: ${err.message ?: "ERROR"}")
            }
        }
    }

    // --- App Context Actions ---

    fun togglePinApp(app: AppEntry) {
        val wasPinned = app.componentKey in uiState.value.settings.pinnedComponents
        val count = uiState.value.settings.pinnedComponents.size
        val maxCap = uiState.value.settings.maxPinnedEssentials
        if (!wasPinned && count >= maxCap) {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("MAX $maxCap ESSENTIALS REACHED")
            return
        }
        viewModelScope.launch {
            settingsRepo.togglePinned(app.componentKey)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner(
                if (wasPinned) "UNPINNED ${app.label.uppercase()}"
                else "PINNED ${app.label.uppercase()}"
            )
        }
        dismissAppContextMenu()
    }

    fun toggleGuardApp(app: AppEntry) {
        val wasGuarded = app.componentKey in uiState.value.settings.guardedComponents
        viewModelScope.launch {
            settingsRepo.toggleGuarded(app.componentKey)
            playKeySound()
            showStatusBanner(
                if (wasGuarded) "GUARD REMOVED: ${app.label.uppercase()}"
                else "FRICTION GUARDED: ${app.label.uppercase()}"
            )
        }
        dismissAppContextMenu()
    }

    fun toggleAnchoredHomeApp(app: AppEntry) {
        val currentAnchored = uiState.value.settings.anchoredHomeKeys
        val alreadyAnchored = app.componentKey in currentAnchored
        if (!alreadyAnchored && currentAnchored.size >= HomeAppsOrderLogic.MAX_ANCHORED_APPS) {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("MAX ${HomeAppsOrderLogic.MAX_ANCHORED_APPS} TOP ANCHORS REACHED")
            return
        }
        viewModelScope.launch {
            val nowAnchored = settingsRepo.toggleAnchoredHomeApp(app.componentKey)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner(
                if (nowAnchored) "LOCKED TO TOP // ${app.label.uppercase()}"
                else "TOP ANCHOR REMOVED // ${app.label.uppercase()}"
            )
        }
        dismissAppContextMenu()
    }

    fun cycleAppDailyLimit(app: AppEntry) {
        val cur = FrictionGateLogic.dailyLimitMinutesFor(app.componentKey, uiState.value.settings)
        val steps = listOf(0, 15, 30, 60)
        val idx = steps.indexOf(cur)
        val next = steps[(idx + 1) % steps.size]
        setAppDailyLimit(app, next)
    }

    fun setAppDailyLimit(app: AppEntry, minutes: Int) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setAppDailyLimitMinutes(app.componentKey, minutes)
            if (minutes > 0) {
                refreshCalendarAndHealth(force = true)
                showStatusBanner("DAILY LIMIT ${minutes}M // ${app.label.uppercase()}")
            } else {
                showStatusBanner("DAILY LIMIT OFF // ${app.label.uppercase()}")
            }
        }
    }

    fun clearAllAppDailyLimits() {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.clearAllAppDailyLimits()
            showStatusBanner("ALL DAILY APP LIMITS CLEARED")
        }
    }

    fun hideApp(app: AppEntry) {
        viewModelScope.launch {
            settingsRepo.setHidden(app.componentKey, hidden = true)
            playKeySound()
            showStatusBanner("HIDDEN ${app.label.uppercase()}")
        }
        dismissAppContextMenu()
    }

    fun unhideApp(app: AppEntry) {
        viewModelScope.launch {
            settingsRepo.setHidden(app.componentKey, hidden = false)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("RESTORED ${app.label.uppercase()}")
        }
    }

    fun openAppInfo(app: AppEntry) {
        dismissAppContextMenu()
        appRepo.openAppInfo(app)
    }

    fun requestUninstall(app: AppEntry) {
        dismissAppContextMenu()
        appRepo.requestUninstall(app)
    }

    fun openDefaultHomeSettings() = appRepo.openDefaultHomeSettings()

    fun openNotificationAccessSettings() = appRepo.openNotificationListenerSettings()

    // --- Media Controls ---

    fun mediaPlayPause() = mediaController.playPause()

    fun mediaNext() = mediaController.nextTrack()

    fun mediaPrevious() = mediaController.previousTrack()

    // --- Checklist Actions ---

    fun addChecklistItem(text: String) {
        viewModelScope.launch {
            settingsRepo.addChecklistItem(text)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
        }
    }

    fun toggleChecklistItem(id: String) {
        viewModelScope.launch {
            settingsRepo.toggleChecklistItem(id)
            playKeySound()
        }
    }

    fun removeChecklistItem(id: String) {
        viewModelScope.launch {
            val removed = settingsRepo.removeChecklistItem(id)
            playKeySound()
            if (removed != null) {
                showUndoBanner("TASK REMOVED", PendingUndoAction.Checklist(removed))
            }
        }
    }

    fun clearCompletedChecklist() {
        viewModelScope.launch {
            settingsRepo.clearCompletedChecklistItems()
            playKeySound()
        }
    }

    // --- Settings Actions ---

    fun setTheme(themeId: LauncherThemeId) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setTheme(themeId)
            val curSettings = settingsRepo.settingsFlow.first()
            val nowTime = LocalTime.now()
            val policy = FocusScheduleLogic.resolveEffectivePolicy(
                settings = curSettings.copy(themeId = themeId),
                minuteOfDay = nowTime.hour * 60 + nowTime.minute,
                isSystemDarkMode = DeviceProfileLogic.isSystemDarkMode(getApplication())
            )
            if (policy.effectiveThemeId != themeId) {
                val reason = if (policy.activeProfile != ActiveScheduleProfile.NONE) {
                    policy.activeProfile.displayName
                } else {
                    "SYSTEM SYNC"
                }
                showStatusBanner("THEME SAVED (OVERRIDDEN BY $reason)")
            } else {
                showStatusBanner("THEME // ${themeId.displayName}")
            }
            if (curSettings.wallpaperAutoSyncStatic && !overlayState.value.isLiveWallpaperActive) {
                applyStaticWallpaperInternal(
                    target = WallpaperTarget.BOTH,
                    themeOverride = policy.effectiveThemeId,
                    silent = true
                )
            }
        }
    }

    // --- Wallpaper Studio & System Keyboard Actions ---

    fun setWallpaperStyle(style: WallpaperStyle) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setWallpaperStyle(style)
            showStatusBanner("WALLPAPER // ${style.displayName}")
        }
    }

    fun setHomeBackdropMode(mode: HomeBackdropMode) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setHomeBackdropMode(mode)
            showStatusBanner("HOME BACKDROP // ${mode.displayName}")
        }
    }

    fun setHomeWallpaperDimPercent(percent: Int) {
        playKeySound()
        val clamped = percent.coerceIn(0, 60)
        viewModelScope.launch {
            settingsRepo.setHomeWallpaperDimPercent(clamped)
            showStatusBanner("WALLPAPER SCRIM // ${clamped}%")
        }
    }

    fun updateWallpaperFlags(
        showFrameMarks: Boolean? = null,
        interactiveRipples: Boolean? = null,
        autoSyncStatic: Boolean? = null
    ) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.updateWallpaperFlags(
                showFrameMarks = showFrameMarks,
                interactiveRipples = interactiveRipples,
                autoSyncStatic = autoSyncStatic
            )
        }
    }

    fun openLiveWallpaperPicker() {
        playKeySound()
        val ok = StaticWallpaperApplier.openLiveWallpaperPicker(getApplication())
        if (!ok) {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("LIVE WALLPAPER PICKER UNAVAILABLE")
        }
    }

    fun applyStaticWallpaper(target: WallpaperTarget) {
        playKeySound()
        viewModelScope.launch {
            applyStaticWallpaperInternal(target = target, themeOverride = null, silent = false)
        }
    }

    private suspend fun applyStaticWallpaperInternal(
        target: WallpaperTarget,
        themeOverride: LauncherThemeId?,
        silent: Boolean
    ) {
        val state = uiState.value
        val settings = state.settings
        val effectiveTheme = themeOverride ?: state.effectivePolicy.effectiveThemeId
        val config = WallpaperRenderConfig(
            themeId = effectiveTheme,
            contrast = settings.displayContrast,
            dotDensity = settings.dotGridDensity,
            displayFont = settings.displayFont,
            style = settings.wallpaperStyle,
            showFrameMarks = settings.wallpaperShowFrameMarks,
            interactiveRipples = settings.wallpaperInteractiveRipples,
            liteMode = settings.litePerformanceMode
        )

        if (!silent) {
            overlayState.update { it.copy(isApplyingWallpaper = true) }
        }
        val result = StaticWallpaperApplier.applyStaticWallpaper(
            context = getApplication(),
            config = config,
            target = target
        )
        if (!silent) {
            overlayState.update { it.copy(isApplyingWallpaper = false) }
            if (result.isSuccess) {
                soundEngine.playConfirm(settings.retroSoundsEnabled)
                showStatusBanner("STATIC WALLPAPER APPLIED // ${target.displayName}")
            } else {
                soundEngine.playError(settings.retroSoundsEnabled)
                showStatusBanner("WALLPAPER APPLY FAILED")
            }
        }
        refreshSystemPermissions()
    }

    fun setKeyboardDefaultLanguage(lang: KeyboardLanguage) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setKeyboardDefaultLanguage(lang)
            showStatusBanner("KEYBOARD // ${lang.displayName}")
        }
    }

    fun setKeyboardHeightPreset(preset: KeyboardHeightPreset) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setKeyboardHeightPreset(preset)
        }
    }

    fun updateKeyboardFlags(
        showNumberRow: Boolean? = null,
        persianDigits: Boolean? = null,
        soundEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        showDotBackdrop: Boolean? = null,
        autoCapitalize: Boolean? = null,
        compactPersianRow: Boolean? = null,
        hapticStrength: KeyboardHapticStrength? = null,
        longPressDelayMs: Int? = null
    ) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.updateKeyboardFlags(
                showNumberRow = showNumberRow,
                persianDigits = persianDigits,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                showDotBackdrop = showDotBackdrop,
                autoCapitalize = autoCapitalize,
                compactPersianRow = compactPersianRow,
                hapticStrength = hapticStrength,
                longPressDelayMs = longPressDelayMs
            )
        }
    }

    fun openEnableKeyboardSettings() {
        playKeySound()
        KeyboardStatusHelper.openEnableKeyboardSettings(getApplication())
    }

    fun openKeyboardPicker() {
        playKeySound()
        val ok = KeyboardStatusHelper.showKeyboardPicker(getApplication())
        if (!ok) {
            KeyboardStatusHelper.openEnableKeyboardSettings(getApplication())
        }
        refreshSystemPermissions()
    }

    fun setKeyboardSuggestionsEnabled(enabled: Boolean) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setKeyboardSuggestionsEnabled(enabled)
            showStatusBanner(if (enabled) "KEYBOARD SUGGESTIONS ON" else "KEYBOARD SUGGESTIONS OFF")
        }
    }

    fun clearKeyboardUserWords() {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.clearKeyboardUserWords()
            showStatusBanner("PERSONAL DICTIONARY CLEARED")
        }
    }

    fun setAppLanguageMode(mode: AppLanguageMode) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setAppLanguageMode(mode)
            showStatusBanner("LANGUAGE // ${mode.displayName}")
        }
    }

    // --- Pro Launcher Actions ---

    fun setCalendarDisplayMode(mode: CalendarDisplayMode) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setCalendarDisplayMode(mode)
            showStatusBanner("CALENDAR // ${mode.displayName}")
        }
    }

    fun toggleSystemThemeSync() {
        playKeySound()
        val next = !uiState.value.settings.systemThemeSyncEnabled
        viewModelScope.launch {
            settingsRepo.updateSystemThemeSync(enabled = next)
            showStatusBanner(if (next) "SYSTEM DARK/LIGHT SYNC ON" else "SYSTEM THEME SYNC OFF")
        }
    }

    fun cycleSystemDayTheme() {
        playKeySound()
        val all = LauncherThemeId.entries
        val cur = uiState.value.settings.systemDayThemeId
        val next = all[(all.indexOf(cur) + 1) % all.size]
        viewModelScope.launch { settingsRepo.updateSystemThemeSync(dayTheme = next) }
    }

    fun cycleSystemNightTheme() {
        playKeySound()
        val all = LauncherThemeId.entries
        val cur = uiState.value.settings.systemNightThemeId
        val next = all[(all.indexOf(cur) + 1) % all.size]
        viewModelScope.launch { settingsRepo.updateSystemThemeSync(nightTheme = next) }
    }

    fun togglePreferNativeMonochrome() {
        playKeySound()
        val next = !uiState.value.settings.preferNativeMonochromeIcons
        viewModelScope.launch {
            settingsRepo.updateIconEnhancements(preferNativeMonochrome = next)
            iconCache.clear()
            showStatusBanner(if (next) "ANDROID 13+ MONOCHROME ON" else "LEGACY MONOCHROME FILTER")
        }
    }

    fun toggleDynamicIcons() {
        playKeySound()
        val next = !uiState.value.settings.dynamicIconsEnabled
        viewModelScope.launch {
            settingsRepo.updateIconEnhancements(dynamicIconsEnabled = next)
            showStatusBanner(if (next) "DYNAMIC CALENDAR & CLOCK ON" else "DYNAMIC ICONS OFF")
        }
    }

    fun selectIconPack(packageName: String) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.updateIconEnhancements(selectedIconPackPackage = packageName)
            iconCache.clear()
            val label = overlayState.value.installedIconPacks
                .firstOrNull { it.packageName == packageName }?.label ?: "SYSTEM DEFAULT"
            showStatusBanner("ICON PACK // ${label.uppercase()}")
        }
    }

    fun setBottomDockMode(mode: BottomDockMode) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setBottomDockMode(mode)
            showStatusBanner("DOCK // ${mode.displayName}")
        }
    }

    fun setHomePressAction(action: GestureAction) {
        playKeySound()
        viewModelScope.launch { settingsRepo.setHomePressAction(action) }
    }

    fun reorderPinnedApp(fromIndex: Int, toIndex: Int) {
        playKeySound()
        viewModelScope.launch {
            if (uiState.value.settings.homeAppsSortMode != HomeAppsSortMode.MANUAL) {
                settingsRepo.setHomeAppsSortMode(HomeAppsSortMode.MANUAL)
            }
            settingsRepo.reorderPinnedComponent(fromIndex, toIndex)
        }
    }

    fun toggleWorkProfilePaused() {
        playKeySound()
        viewModelScope.launch {
            val (requested, nextPaused) = withContext(Dispatchers.IO) {
                val currentlyPaused = appRepo.isWorkProfilePaused()
                val ok = appRepo.toggleWorkProfilePaused()
                ok to !currentlyPaused
            }
            if (requested) {
                overlayState.update { it.copy(isWorkProfilePaused = nextPaused) }
                showStatusBanner(if (nextPaused) "WORK PROFILE PAUSED" else "WORK PROFILE ACTIVE")
            } else {
                refreshSystemPermissions()
                showStatusBanner("WORK PROFILE TOGGLE UNAVAILABLE")
            }
        }
    }

    fun onContactsPermissionResult() {
        refreshSystemPermissions()
        if (contactRepo.hasContactsPermission()) {
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("SPOTLIGHT CONTACTS ENABLED")
            val q = overlayState.value.drawerSearchQuery
            if (q.trim().length >= 2) updateDrawerSearchQuery(q)
        }
    }

    fun openWebSearch(query: String) {
        playKeySound()
        appRepo.openWebSearch(query)
        closeDrawer()
    }

    fun openMapsSearch(query: String) {
        playKeySound()
        appRepo.openMapsSearch(query)
        closeDrawer()
    }

    fun openPlayStoreSearch(query: String) {
        playKeySound()
        appRepo.openPlayStoreSearch(query)
        closeDrawer()
    }

    fun dialContact(phone: String) {
        playKeySound()
        appRepo.dialNumber(phone)
        closeDrawer()
    }

    fun smsContact(phone: String) {
        playKeySound()
        appRepo.smsNumber(phone)
        closeDrawer()
    }

    fun completeSetupWizard() {
        soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
        overlayState.update { it.copy(forceShowSetupWizard = false) }
        viewModelScope.launch { settingsRepo.setSetupWizardCompleted(true) }
    }

    fun reopenSetupWizard() {
        playKeySound()
        overlayState.update { it.copy(isSettingsOpen = false, forceShowSetupWizard = true) }
    }

    // --- Lunar Dial & Flight Deck Edition ---

    fun setHomeClockStyle(style: HomeClockStyle) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setHomeClockStyle(style)
            showStatusBanner("CLOCK // ${style.displayName}")
        }
    }

    fun toggleHomeClockStyle() {
        val next = if (uiState.value.settings.homeClockStyle == HomeClockStyle.LUNAR_DIAL) {
            HomeClockStyle.DIGITAL_MATRIX
        } else {
            HomeClockStyle.LUNAR_DIAL
        }
        setHomeClockStyle(next)
    }

    fun setLunarDialFaceMode(face: LunarDialFaceMode) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setLunarDialFaceMode(face)
            showStatusBanner("DIAL FACE // ${face.displayName}")
        }
    }

    fun cycleLunarDialFace() {
        val all = LunarDialFaceMode.entries
        val cur = uiState.value.settings.lunarDialFaceMode
        val next = all[(all.indexOf(cur) + 1) % all.size]
        setLunarDialFaceMode(next)
    }

    fun setLunarDialComplication(complication: LunarDialComplication) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setLunarDialComplication(complication)
            showStatusBanner("DIAL SLOT // ${complication.displayName}")
        }
    }

    fun cycleLunarDialComplication() {
        val all = LunarDialComplication.entries
        val cur = uiState.value.settings.lunarDialComplication
        val next = all[(all.indexOf(cur) + 1) % all.size]
        setLunarDialComplication(next)
    }

    fun applyLunarPreset(darkVariant: Boolean) {
        soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
        val requestedTheme = if (darkVariant) LauncherThemeId.LUNAR_DARK else LauncherThemeId.LUNAR_CHALK
        viewModelScope.launch {
            settingsRepo.applyLunarPreset(darkVariant)
            val curSettings = settingsRepo.settingsFlow.first()
            val nowTime = LocalTime.now()
            val policy = FocusScheduleLogic.resolveEffectivePolicy(
                settings = curSettings.copy(themeId = requestedTheme),
                minuteOfDay = nowTime.hour * 60 + nowTime.minute,
                isSystemDarkMode = DeviceProfileLogic.isSystemDarkMode(getApplication())
            )
            if (policy.effectiveThemeId != requestedTheme) {
                val reason = if (policy.activeProfile != ActiveScheduleProfile.NONE) {
                    policy.activeProfile.displayName
                } else {
                    "SYSTEM SYNC"
                }
                showStatusBanner("LUNAR DECK APPLIED (THEME OVERRIDDEN BY $reason)")
            } else {
                showStatusBanner(
                    if (darkVariant) "MOONMARK // LUNAR DARK FLIGHT DECK"
                    else "MOONMARK // LUNAR CHALK FLIGHT DECK"
                )
            }
            if (curSettings.wallpaperAutoSyncStatic && !overlayState.value.isLiveWallpaperActive) {
                applyStaticWallpaperInternal(
                    target = WallpaperTarget.BOTH,
                    themeOverride = policy.effectiveThemeId,
                    silent = true
                )
            }
        }
    }

    fun cycleTheme() {
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastThemeCycleMs < 220L) return
        lastThemeCycleMs = nowMs
        val all = LauncherThemeId.entries
        val current = uiState.value.settings.themeId
        val next = all[(all.indexOf(current) + 1) % all.size]
        setTheme(next)
    }

    fun cycleIconStyle() {
        val all = LauncherIconStyle.entries
        val current = uiState.value.settings.iconStyle
        val next = all[(all.indexOf(current) + 1) % all.size]
        setIconStyle(next)
    }

    fun setDisplayFont(choice: PixelFontChoice) {
        playKeySound()
        viewModelScope.launch { settingsRepo.setDisplayFont(choice) }
    }

    fun setBodyFont(choice: PixelFontChoice) {
        playKeySound()
        viewModelScope.launch { settingsRepo.setBodyFont(choice) }
    }

    fun setIconStyle(style: LauncherIconStyle) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.setIconStyle(style)
            showStatusBanner("ICONS // ${style.displayName}")
        }
    }

    fun setHomeLayoutMode(mode: HomeLayoutMode) {
        playKeySound()
        viewModelScope.launch { settingsRepo.setHomeLayoutMode(mode) }
    }

    fun toggleHomeLayoutMode() {
        playKeySound()
        viewModelScope.launch { settingsRepo.toggleHomeLayoutMode() }
    }

    fun setFrictionMode(mode: FrictionMode) {
        playKeySound()
        viewModelScope.launch { settingsRepo.setFrictionMode(mode) }
    }

    fun setFrictionCodeLength(length: Int) {
        playKeySound()
        viewModelScope.launch { settingsRepo.setFrictionCodeLength(length) }
    }

    fun setFrictionCooldownSeconds(seconds: Int) {
        playKeySound()
        viewModelScope.launch { settingsRepo.setFrictionCooldownSeconds(seconds) }
    }

    fun updateBooleanSetting(
        use24HourClock: Boolean? = null,
        showClockWidget: Boolean? = null,
        showTelemetryWidget: Boolean? = null,
        showWidgetBay: Boolean? = null,
        showPixelGridOverlay: Boolean? = null,
        autoFocusSearchInDrawer: Boolean? = null,
        autoLaunchSingleMatch: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        retroSoundsEnabled: Boolean? = null,
        showNotificationDots: Boolean? = null,
        intentBudgetEnabled: Boolean? = null,
        litePerformanceMode: Boolean? = null
    ) {
        if (retroSoundsEnabled == false) {
            soundEngine.release()
        } else if (retroSoundsEnabled == true) {
            soundEngine.playConfirm(true)
        } else {
            playKeySound()
        }
        viewModelScope.launch {
            settingsRepo.updateBooleanSetting(
                use24HourClock = use24HourClock,
                showClockWidget = showClockWidget,
                showTelemetryWidget = showTelemetryWidget,
                showWidgetBay = showWidgetBay,
                showPixelGridOverlay = showPixelGridOverlay,
                autoFocusSearchInDrawer = autoFocusSearchInDrawer,
                autoLaunchSingleMatch = autoLaunchSingleMatch,
                hapticsEnabled = hapticsEnabled,
                retroSoundsEnabled = retroSoundsEnabled,
                showNotificationDots = showNotificationDots,
                intentBudgetEnabled = intentBudgetEnabled,
                litePerformanceMode = litePerformanceMode
            )
            if (litePerformanceMode != null) {
                showStatusBanner(
                    if (litePerformanceMode) "LITE PERFORMANCE MODE ON"
                    else "STANDARD VISUAL MODE"
                )
            }
        }
    }

    fun updateGesture(
        swipeDown: GestureAction? = null,
        doubleTap: GestureAction? = null,
        swipeLeft: GestureAction? = null,
        swipeRight: GestureAction? = null
    ) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.updateGesture(
                swipeDown = swipeDown,
                doubleTap = doubleTap,
                swipeLeft = swipeLeft,
                swipeRight = swipeRight
            )
        }
    }

    fun showStatusBanner(message: String) {
        bannerJob?.cancel()
        pendingUndoAction = null
        overlayState.update { it.copy(statusBanner = message, statusBannerCanUndo = false) }
        bannerJob = viewModelScope.launch {
            delay(2_200L)
            overlayState.update { it.copy(statusBanner = null, statusBannerCanUndo = false) }
        }
    }

    private fun showUndoBanner(message: String, undoAction: PendingUndoAction) {
        bannerJob?.cancel()
        pendingUndoAction = undoAction
        overlayState.update { it.copy(statusBanner = message, statusBannerCanUndo = true) }
        bannerJob = viewModelScope.launch {
            delay(3_200L)
            pendingUndoAction = null
            overlayState.update { it.copy(statusBanner = null, statusBannerCanUndo = false) }
        }
    }

    fun undoLastDeletedAction() {
        val action = pendingUndoAction ?: return
        bannerJob?.cancel()
        pendingUndoAction = null
        overlayState.update { it.copy(statusBanner = null, statusBannerCanUndo = false) }
        viewModelScope.launch {
            when (action) {
                is PendingUndoAction.Habit -> settingsRepo.restoreHabit(action.item)
                is PendingUndoAction.Checklist -> settingsRepo.restoreChecklistItem(action.item)
                is PendingUndoAction.Shortcut -> settingsRepo.addPinnedShortcut(action.entry)
            }
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("RESTORED")
        }
    }

    companion object {
        private const val RESUME_REFRESH_DEBOUNCE_MS = 30_000L
        private const val USAGE_ORDER_REFRESH_DEBOUNCE_MS = 1_500L
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
private data class Quint<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

private data class AppDerivationKeys(
    val pinned: List<String>,
    val anchoredHomeKeys: List<String>,
    val hidden: Set<String>,
    val vaulted: Set<String>,
    val aliases: Map<String, String>,
    val sortMode: HomeAppsSortMode,
    val appLastUsedMs: Map<String, Long>,
    val appLaunchCounts: Map<String, Int>,
    val recentAppKeys: List<String>,
    val maxPinnedEssentials: Int
)

private data class DerivedAppsSnapshot(
    val allApps: List<AppEntry>,
    val pinnedApps: List<AppEntry>,
    val drawerApps: List<AppEntry>,
    val drawerSections: List<AppSection>,
    val hiddenApps: List<AppEntry>,
    val vaultedApps: List<AppEntry>,
    val systemLastUsedByPackage: Map<String, Long>,
    val totalVisibleAppsCount: Int
)
