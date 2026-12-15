package dev.moonmark.launcher.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.moonmark.launcher.audio.RetroSoundEngine
import dev.moonmark.launcher.data.AiQuotaRepository
import dev.moonmark.launcher.data.AppRepository
import dev.moonmark.launcher.data.CalendarRepository
import dev.moonmark.launcher.data.CompassRepository
import dev.moonmark.launcher.data.ContactSearchRepository
import dev.moonmark.launcher.data.HardwareControlRepository
import dev.moonmark.launcher.data.HealthAndUsageRepository
import dev.moonmark.launcher.data.LauncherBackupCodec
import dev.moonmark.launcher.data.MediaControlController
import dev.moonmark.launcher.data.SettingsRepository
import dev.moonmark.launcher.data.SystemTelemetryRepository
import dev.moonmark.launcher.data.TelemetrySnapshot
import dev.moonmark.launcher.data.WeatherRepository
import dev.moonmark.launcher.domain.AppFilterLogic
import dev.moonmark.launcher.domain.AppSection
import dev.moonmark.launcher.domain.DeviceProfileLogic
import dev.moonmark.launcher.domain.EffectiveDetoxPolicy
import dev.moonmark.launcher.domain.FocusScheduleLogic
import dev.moonmark.launcher.domain.FrictionEvaluation
import dev.moonmark.launcher.domain.FrictionGateLogic
import dev.moonmark.launcher.icon.AppIconCache
import dev.moonmark.launcher.keyboard.KeyboardStatusHelper
import dev.moonmark.launcher.keyboard.KeyboardSystemStatus
import dev.moonmark.launcher.model.AgendaSnapshot
import dev.moonmark.launcher.model.AiProviderId
import dev.moonmark.launcher.model.AiQuotaSnapshot
import dev.moonmark.launcher.model.AiServiceConfig
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.AppShortcutItem
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.LunarDialFaceMode
import dev.moonmark.launcher.model.CompassSnapshot
import dev.moonmark.launcher.model.ContactSearchMatch
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.FocusTimerSnapshot
import dev.moonmark.launcher.model.FolderGlyph
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HardwareControlSnapshot
import dev.moonmark.launcher.model.HealthUsageSnapshot
import dev.moonmark.launcher.model.HomeBackdropMode
import dev.moonmark.launcher.model.HomeClockStyle
import dev.moonmark.launcher.model.HomeFolder
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.HostedWidgetSlot
import dev.moonmark.launcher.model.InstalledIconPack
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
import dev.moonmark.launcher.service.DetoxReminderScheduler
import dev.moonmark.launcher.service.MediaPlaybackSnapshot
import dev.moonmark.launcher.service.MoonmarkAccessibilityService
import dev.moonmark.launcher.service.NotificationDigestBridge
import dev.moonmark.launcher.service.NotificationDigestSnapshot
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.PixelFontChoice
import dev.moonmark.launcher.ui.vault.VaultUiMode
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
    val selectedBudgetMinutes: Int = 5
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
    val telemetry: TelemetrySnapshot = TelemetrySnapshot(),
    val media: MediaPlaybackSnapshot = MediaPlaybackSnapshot(),
    val notifications: NotificationDigestSnapshot = NotificationDigestSnapshot(),
    val weather: WeatherSnapshot = WeatherSnapshot(),
    val agenda: AgendaSnapshot = AgendaSnapshot(),
    val healthUsage: HealthUsageSnapshot = HealthUsageSnapshot(),
    val hardware: HardwareControlSnapshot = HardwareControlSnapshot(),
    val focusTimer: FocusTimerSnapshot = FocusTimerSnapshot(),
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
    val openFolderId: String? = null,
    val contextMenuApp: AppEntry? = null,
    val frictionChallenge: FrictionChallenge? = null,
    val statusBanner: String? = null
)

private data class OverlayState(
    val isDrawerOpen: Boolean = false,
    val drawerSearchQuery: String = "",
    val requestDrawerSearchFocus: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val isNotificationDigestOpen: Boolean = false,
    val vaultMode: VaultUiMode = VaultUiMode.CLOSED,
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
    val statusBanner: String? = null
)

private data class WidgetRuntimeState(
    val weather: WeatherSnapshot = WeatherSnapshot(),
    val agenda: AgendaSnapshot = AgendaSnapshot(),
    val healthUsage: HealthUsageSnapshot = HealthUsageSnapshot(),
    val focusTimer: FocusTimerSnapshot = FocusTimerSnapshot(),
    val aiQuota: AiQuotaSnapshot = AiQuotaSnapshot()
)

@OptIn(ExperimentalCoroutinesApi::class)
class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)
    private val appRepo = AppRepository(application)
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
    private val latestSteps = MutableStateFlow(0)
    private val stepPermissionTrigger = MutableStateFlow(0)
    private val isLauncherForeground = MutableStateFlow(true)
    private val visibleWidgetType = MutableStateFlow<HomeWidgetType?>(null)
    private val lowRamHardware = DeviceProfileLogic.isLowRamHardware(application)

    private var bannerJob: Job? = null
    private var cooldownJob: Job? = null
    private var focusTimerJob: Job? = null
    private var contactSearchJob: Job? = null
    private var shortcutLoadJob: Job? = null

    private val telemetryFlow = combine(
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
    }

    // Only power up orientation/magnetic sensors while launcher is foregrounded AND the compass page is visible.
    private val compassFlow = combine(
        settingsRepo.settingsFlow.map { it.showWidgetBay && HomeWidgetType.PIXEL_COMPASS in it.enabledWidgets }.distinctUntilChanged(),
        isLauncherForeground,
        visibleWidgetType
    ) { compassEnabled, foreground, visible ->
        compassEnabled && foreground && visible == HomeWidgetType.PIXEL_COMPASS
    }.distinctUntilChanged().flatMapLatest { active ->
        if (active) compassRepo.observeCompass() else flowOf(CompassSnapshot())
    }

    private val installedAppsFlow = appRepo.observeInstalledApps()

    // Isolated derived app lists: NEVER recomputed on clock ticks, battery updates, or sensor events.
    private val derivedAppsFlow = combine(
        settingsRepo.settingsFlow.map {
            AppDerivationKeys(
                pinned = it.pinnedComponents,
                hidden = it.hiddenComponents,
                vaulted = it.vaultedComponents,
                aliases = it.appAliases
            )
        }.distinctUntilChanged(),
        installedAppsFlow,
        overlayState.map { it.drawerSearchQuery }.distinctUntilChanged()
    ) { keys, apps, searchQuery ->
        val invisibleKeys = keys.hidden + keys.vaulted
        val byKey = apps.associateBy { it.componentKey }
        val pinnedApps = keys.pinned.mapNotNull { byKey[it] }
            .filter { it.componentKey !in invisibleKeys }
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
        DerivedAppsSnapshot(
            allApps = apps,
            pinnedApps = pinnedApps,
            drawerApps = filtered,
            drawerSections = sections,
            hiddenApps = hiddenApps,
            vaultedApps = vaultedApps
        )
    }

    private val runtimeCombinedFlow = combine(
        widgetRuntime,
        hardwareRepo.state,
        compassFlow,
        mediaController.mediaState,
        NotificationDigestBridge.state
    ) { wState, hw, compass, media, notifications ->
        Quint(wState, hw, compass, media, notifications)
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        settingsRepo.settingsFlow,
        derivedAppsFlow,
        telemetryFlow,
        runtimeCombinedFlow,
        overlayState
    ) { settings, derivedApps, telemetry, runtime, overlay ->
        val (wState, hw, compass, media, notifications) = runtime
        val nowTime = LocalTime.now()
        val effectivePolicy = FocusScheduleLogic.resolveEffectivePolicy(
            settings = settings,
            minuteOfDay = nowTime.hour * 60 + nowTime.minute,
            isSystemDarkMode = DeviceProfileLogic.isSystemDarkMode(getApplication())
        )

        LauncherUiState(
            settings = settings,
            effectivePolicy = effectivePolicy,
            allApps = derivedApps.allApps,
            pinnedApps = derivedApps.pinnedApps,
            drawerApps = derivedApps.drawerApps,
            drawerSections = derivedApps.drawerSections,
            hiddenApps = derivedApps.hiddenApps,
            vaultedApps = derivedApps.vaultedApps,
            telemetry = telemetry,
            media = media.copy(hasNotificationAccess = overlay.hasNotificationAccess || media.hasNotificationAccess),
            notifications = notifications,
            weather = wState.weather,
            agenda = wState.agenda,
            healthUsage = wState.healthUsage,
            hardware = hw,
            focusTimer = wState.focusTimer,
            compass = compass,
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
            openFolderId = overlay.openFolderId,
            contextMenuApp = overlay.contextMenuApp,
            frictionChallenge = overlay.frictionChallenge,
            statusBanner = overlay.statusBanner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LauncherUiState(isLowRamHardware = lowRamHardware)
    )

    init {
        hardwareRepo.initializeAsync(viewModelScope)
        refreshSystemPermissions()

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
                    widgetRuntime.update { cur ->
                        if (cur.focusTimer.isRunning) cur
                        else cur.copy(
                            focusTimer = cur.focusTimer.copy(
                                focusDurationMinutes = mins,
                                remainingSeconds = if (cur.focusTimer.isBreakPhase) 5 * 60 else mins * 60
                            )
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

        // Automatically recompute AI Quota whenever service config, sync URL, or notification hints change
        viewModelScope.launch {
            combine(
                settingsRepo.settingsFlow.map { it.aiServices to it.aiQuotaSyncUrl }.distinctUntilChanged(),
                AiQuotaNotificationBridge.hints
            ) { (services, syncUrl), notifHints ->
                Triple(services, syncUrl, notifHints)
            }.collect { (services, syncUrl, notifHints) ->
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

        // Observe hardware step sensor (restarts when ACTIVITY_RECOGNITION is granted)
        viewModelScope.launch {
            stepPermissionTrigger.flatMapLatest {
                healthUsageRepo.observeStepsToday()
            }.collect { steps ->
                latestSteps.value = steps
                widgetRuntime.update { cur ->
                    cur.copy(healthUsage = cur.healthUsage.copy(stepsToday = steps))
                }
            }
        }

        refreshCalendarAndHealth()
    }

    override fun onCleared() {
        focusTimerJob?.cancel()
        cooldownJob?.cancel()
        bannerJob?.cancel()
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
        hardwareRepo.refresh()
        refreshCalendarAndHealth()
        refreshAiQuota(forceRemoteSync = false)
        viewModelScope.launch {
            settingsRepo.recordLauncherResume(System.currentTimeMillis())
            refreshWeatherIfStale(force = false)
        }
    }

    fun onLauncherPaused() {
        isLauncherForeground.value = false
        viewModelScope.launch {
            settingsRepo.recordLauncherPause(System.currentTimeMillis())
        }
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
        overlayState.update {
            it.copy(
                isDefaultLauncher = appRepo.isDefaultLauncher(),
                hasNotificationAccess = mediaController.isNotificationAccessGranted(),
                hasPostNotificationPermission = DetoxReminderScheduler.hasNotificationPermission(appCtx),
                isLockServiceEnabled = MoonmarkAccessibilityService.isServiceActive(),
                isLiveWallpaperActive = StaticWallpaperApplier.isMoonmarkLiveWallpaperActive(appCtx),
                keyboardStatus = KeyboardStatusHelper.queryStatus(appCtx),
                hasContactsPermission = contactRepo.hasContactsPermission(),
                hasWorkProfile = appRepo.hasWorkProfile(),
                isWorkProfilePaused = appRepo.isWorkProfilePaused()
            )
        }
        viewModelScope.launch {
            val packs = iconCache.iconPackManager.queryInstalledIconPacks()
            overlayState.update { it.copy(installedIconPacks = packs) }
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
        refreshCalendarAndHealth()
        if (calendarRepo.hasCalendarPermission()) {
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("CALENDAR AGENDA LINKED")
        }
    }

    fun onActivityPermissionResult() {
        stepPermissionTrigger.update { it + 1 }
        refreshCalendarAndHealth()
        if (healthUsageRepo.hasActivityPermission()) {
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("STEP SENSOR ENABLED")
        }
    }

    private fun refreshCalendarAndHealth() {
        viewModelScope.launch {
            val use24 = uiState.value.settings.use24HourClock
            val agenda = calendarRepo.loadUpcomingEvents(use24Hour = use24)
            val usage = healthUsageRepo.loadUsageSnapshot(stepsToday = latestSteps.value)
            widgetRuntime.update {
                it.copy(agenda = agenda, healthUsage = usage)
            }
        }
    }

    // --- AI Subscriptions & Rolling Quota Tracker ---

    fun refreshAiQuota(forceRemoteSync: Boolean = true) {
        viewModelScope.launch {
            if (forceRemoteSync) {
                widgetRuntime.update { it.copy(aiQuota = it.aiQuota.copy(isSyncing = true, syncError = null)) }
            }
            val settings = uiState.value.settings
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
            settingsRepo.setAiQuotaSyncUrl(url)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner(if (url.isBlank()) "AI SYNC URL CLEARED" else "AI AUTO-SYNC URL SAVED")
            delay(100L)
            refreshAiQuota(forceRemoteSync = true)
        }
    }

    // --- Weather & World Clock ---

    fun refreshWeather() {
        viewModelScope.launch { refreshWeatherIfStale(force = true) }
    }

    private suspend fun refreshWeatherIfStale(force: Boolean) {
        val settings = uiState.value.settings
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
            settingsRepo.saveCachedWeather(snapshot)
            widgetRuntime.update { it.copy(weather = snapshot) }
        }.onFailure {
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
                    soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
                    showStatusBanner("WEATHER // ${city.name}")
                    delay(120L)
                    refreshWeatherIfStale(force = true)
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
        val currentName = uiState.value.settings.weatherCity
        val curIdx = presets.indexOfFirst { it.name.equals(currentName, ignoreCase = true) }
        val next = presets[(curIdx + 1) % presets.size]
        viewModelScope.launch {
            settingsRepo.setWeatherLocation(next.name, next.latitude, next.longitude)
            showStatusBanner("WEATHER // ${next.name}")
            delay(120L)
            refreshWeatherIfStale(force = true)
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
            settingsRepo.removeHabit(id)
            playKeySound()
        }
    }

    fun updateCountdown(title: String, isoDate: String) {
        viewModelScope.launch {
            settingsRepo.setCountdown(title, isoDate)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("COUNTDOWN UPDATED")
        }
    }

    // --- Hardware Controls & Usage ---

    fun openUsageAccessSettings() = healthUsageRepo.openUsageAccessSettings()

    fun toggleTorch() {
        if (!hardwareRepo.toggleTorch()) {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("FLASHLIGHT UNAVAILABLE")
        }
    }

    fun cycleRingerProfile() = hardwareRepo.cycleRingerProfile()

    fun stepMediaVolume(delta: Int) = hardwareRepo.stepMediaVolume(delta)

    fun openNetworkPanel() = hardwareRepo.openNetworkPanel()

    fun openBluetoothSettings() = hardwareRepo.openBluetoothSettings()

    // --- Pomodoro Focus Timer ---

    fun toggleFocusRunning() {
        val cur = widgetRuntime.value.focusTimer
        if (cur.isRunning) {
            focusTimerJob?.cancel()
            widgetRuntime.update { it.copy(focusTimer = cur.copy(isRunning = false)) }
            showStatusBanner("FOCUS PAUSED")
        } else {
            widgetRuntime.update { it.copy(focusTimer = cur.copy(isRunning = true)) }
            showStatusBanner(if (cur.isBreakPhase) "BREAK STARTED" else "DEEP FOCUS ACTIVE")
            focusTimerJob?.cancel()
            focusTimerJob = viewModelScope.launch {
                while (isActive) {
                    delay(1_000L)
                    val active = widgetRuntime.value.focusTimer
                    if (!active.isRunning) break
                    if (active.remainingSeconds > 1) {
                        widgetRuntime.update {
                            it.copy(focusTimer = active.copy(remainingSeconds = active.remainingSeconds - 1))
                        }
                    } else {
                        soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
                        val wasBreak = active.isBreakPhase
                        val nextBreak = !wasBreak
                        val nextSeconds = if (nextBreak) 5 * 60 else active.focusDurationMinutes * 60
                        val nextDone = if (wasBreak) active.completedSessions else active.completedSessions + 1
                        widgetRuntime.update {
                            it.copy(
                                focusTimer = active.copy(
                                    isRunning = false,
                                    isBreakPhase = nextBreak,
                                    remainingSeconds = nextSeconds,
                                    completedSessions = nextDone
                                )
                            )
                        }
                        showStatusBanner(
                            if (wasBreak) "BREAK COMPLETE // READY"
                            else "FOCUS SESSION COMPLETE!"
                        )
                        break
                    }
                }
            }
        }
    }

    fun resetFocusTimer() {
        focusTimerJob?.cancel()
        val mins = uiState.value.settings.focusMinutes
        widgetRuntime.update {
            it.copy(
                focusTimer = it.focusTimer.copy(
                    focusDurationMinutes = mins,
                    remainingSeconds = mins * 60,
                    isRunning = false,
                    isBreakPhase = false
                )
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
            widgetRuntime.update {
                it.copy(
                    focusTimer = it.focusTimer.copy(
                        focusDurationMinutes = next,
                        remainingSeconds = next * 60,
                        isRunning = false,
                        isBreakPhase = false
                    )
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
                isSettingsOpen = false,
                isDrawerOpen = false,
                contextMenuApp = null
            )
        }
    }

    fun onVaultPinMismatch() {
        soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
    }

    fun closeVault() {
        playKeySound()
        overlayState.update { it.copy(vaultMode = VaultUiMode.CLOSED) }
    }

    fun setVaultedApp(app: AppEntry, vaulted: Boolean) {
        viewModelScope.launch {
            settingsRepo.setVaulted(app.componentKey, vaulted)
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner(
                if (vaulted) "LOCKED IN VAULT: ${app.label.uppercase()}"
                else "REMOVED FROM VAULT: ${app.label.uppercase()}"
            )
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
        launchAppImmediately(app)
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
        viewModelScope.launch { settingsRepo.movePinnedApp(app.componentKey, delta) }
    }

    fun openNotificationDigest() {
        playKeySound()
        overlayState.update { it.copy(isNotificationDigestOpen = true) }
    }

    fun closeNotificationDigest() {
        overlayState.update { it.copy(isNotificationDigestOpen = false) }
    }

    fun launchPackageFromDigest(packageName: String) {
        closeNotificationDigest()
        val match = uiState.value.allApps.firstOrNull { it.packageName == packageName }
        if (match != null) {
            onAppClicked(match)
        }
    }

    fun onNativeWidgetBound(widgetId: Int, label: String) {
        viewModelScope.launch {
            settingsRepo.addHostedWidgetSlot(HostedWidgetSlot(widgetId = widgetId, label = label))
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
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

    fun clearNativeWidget() {
        viewModelScope.launch {
            settingsRepo.clearHostedAppWidget()
            playKeySound()
            showStatusBanner("ANDROID WIDGET REMOVED")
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
                hiddenComponents = state.settings.hiddenComponents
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
        val ok = appRepo.launchShortcut(shortcut.packageName, shortcut.id, shortcut.userSerial)
        if (!ok) {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("SHORTCUT UNAVAILABLE")
        }
    }

    fun launchPinnedShortcut(entry: PinnedShortcutEntry) {
        playKeySound()
        val ok = appRepo.launchShortcut(entry.packageName, entry.shortcutId, entry.userSerial)
        if (!ok) {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("SHORTCUT EXPIRED")
        }
    }

    fun removePinnedShortcut(id: String) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.removePinnedShortcut(id)
            showStatusBanner("SHORTCUT REMOVED")
        }
    }

    fun onAppClicked(app: AppEntry) {
        val state = uiState.value
        val policy = state.effectivePolicy
        val focusLockActive = state.focusTimer.isRunning &&
            !state.focusTimer.isBreakPhase &&
            state.settings.focusLockEnabled

        if (FrictionGateLogic.shouldRequireFriction(
                componentKey = app.componentKey,
                settings = state.settings,
                focusLockActive = focusLockActive,
                effectiveModeOverride = policy.effectiveFrictionMode
            )
        ) {
            playKeySound()
            startFrictionChallenge(app, state.settings, policy)
        } else {
            playKeySound()
            launchAppImmediately(app)
        }
    }

    private fun startFrictionChallenge(
        app: AppEntry,
        settings: LauncherSettings,
        policy: EffectiveDetoxPolicy
    ) {
        val code = FrictionGateLogic.generateCode(policy.effectiveCodeLength)
        val cooldown = policy.effectiveCooldownSeconds
        cooldownJob?.cancel()
        overlayState.update {
            it.copy(
                frictionChallenge = FrictionChallenge(
                    app = app,
                    expectedCode = code,
                    enteredDigits = "",
                    mismatchCount = 0,
                    remainingCooldownSeconds = cooldown,
                    selectedBudgetMinutes = if (settings.intentBudgetEnabled) settings.defaultBudgetMinutes else 0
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
        val current = overlayState.value.frictionChallenge ?: return
        if (current.remainingCooldownSeconds > 0) return

        val candidate = current.enteredDigits + digit
        when (FrictionGateLogic.evaluateInput(current.expectedCode, candidate)) {
            FrictionEvaluation.IN_PROGRESS -> {
                playKeySound()
                overlayState.update {
                    it.copy(frictionChallenge = current.copy(enteredDigits = candidate))
                }
            }

            FrictionEvaluation.MATCHED -> {
                soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
                val target = current.app
                val budgetMin = if (uiState.value.settings.intentBudgetEnabled) current.selectedBudgetMinutes else 0
                viewModelScope.launch { settingsRepo.recordFrictionUnlock() }
                if (budgetMin > 0) {
                    DetoxReminderScheduler.scheduleBudgetNudge(
                        context = getApplication(),
                        appLabel = uiState.value.settings.displayLabelFor(target),
                        budgetMinutes = budgetMin
                    )
                }
                dismissFrictionChallenge(countAsResisted = false)
                launchAppImmediately(target)
                if (budgetMin > 0) {
                    showStatusBanner("BUDGET // ${budgetMin}M REMINDER SET")
                }
            }

            FrictionEvaluation.MISMATCHED -> {
                soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
                overlayState.update {
                    it.copy(
                        frictionChallenge = current.copy(
                            enteredDigits = "",
                            mismatchCount = current.mismatchCount + 1
                        )
                    )
                }
            }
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

    private fun launchAppImmediately(app: AppEntry) {
        val launched = appRepo.launchApp(app, liteMode = uiState.value.settings.litePerformanceMode)
        if (launched) {
            viewModelScope.launch { settingsRepo.recordRecentAppLaunch(app.componentKey) }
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

    fun buildBackupJson(): String = LauncherBackupCodec.exportToJson(uiState.value.settings)

    fun notifyBackupExported(success: Boolean) {
        if (success) {
            soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("BACKUP EXPORTED TO JSON")
        } else {
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("BACKUP EXPORT FAILED")
        }
    }

    fun restoreFromBackupJson(rawJson: String) {
        val result = LauncherBackupCodec.importFromJson(rawJson, uiState.value.settings)
        result.onSuccess { restored ->
            viewModelScope.launch {
                settingsRepo.applyRestoredSettings(restored)
                soundEngine.playConfirm(restored.retroSoundsEnabled)
                showStatusBanner("CONFIG RESTORED FROM JSON")
            }
        }.onFailure { err ->
            soundEngine.playError(uiState.value.settings.retroSoundsEnabled)
            showStatusBanner("INVALID BACKUP: ${err.message ?: "ERROR"}")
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
            settingsRepo.removeChecklistItem(id)
            playKeySound()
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
            showStatusBanner("THEME // ${themeId.displayName}")
            val cur = uiState.value
            if (cur.settings.wallpaperAutoSyncStatic && !cur.isLiveWallpaperActive) {
                applyStaticWallpaperInternal(
                    target = WallpaperTarget.BOTH,
                    themeOverride = themeId,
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
        autoCapitalize: Boolean? = null
    ) {
        playKeySound()
        viewModelScope.launch {
            settingsRepo.updateKeyboardFlags(
                showNumberRow = showNumberRow,
                persianDigits = persianDigits,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                showDotBackdrop = showDotBackdrop,
                autoCapitalize = autoCapitalize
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
        viewModelScope.launch { settingsRepo.reorderPinnedComponent(fromIndex, toIndex) }
    }

    fun toggleWorkProfilePaused() {
        playKeySound()
        appRepo.toggleWorkProfilePaused()
        refreshSystemPermissions()
        showStatusBanner(
            if (appRepo.isWorkProfilePaused()) "WORK PROFILE PAUSED" else "WORK PROFILE ACTIVE"
        )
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

    fun applyLunarPreset(darkVariant: Boolean) {
        soundEngine.playConfirm(uiState.value.settings.retroSoundsEnabled)
        viewModelScope.launch {
            settingsRepo.applyLunarPreset(darkVariant)
            showStatusBanner(
                if (darkVariant) "MOONMARK // LUNAR DARK FLIGHT DECK"
                else "MOONMARK // LUNAR CHALK FLIGHT DECK"
            )
        }
    }

    fun cycleTheme() {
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

    private fun showStatusBanner(message: String) {
        bannerJob?.cancel()
        overlayState.update { it.copy(statusBanner = message) }
        bannerJob = viewModelScope.launch {
            delay(2_200L)
            overlayState.update { it.copy(statusBanner = null) }
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
private data class Quint<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

private data class AppDerivationKeys(
    val pinned: List<String>,
    val hidden: Set<String>,
    val vaulted: Set<String>,
    val aliases: Map<String, String>
)

private data class DerivedAppsSnapshot(
    val allApps: List<AppEntry>,
    val pinnedApps: List<AppEntry>,
    val drawerApps: List<AppEntry>,
    val drawerSections: List<AppSection>,
    val hiddenApps: List<AppEntry>,
    val vaultedApps: List<AppEntry>
)
