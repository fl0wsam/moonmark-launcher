package dev.moonmark.launcher.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.moonmark.launcher.data.TelemetrySnapshot
import dev.moonmark.launcher.domain.AppFilterLogic
import dev.moonmark.launcher.model.AgendaSnapshot
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.CalendarEventItem
import dev.moonmark.launcher.model.ChecklistItem
import dev.moonmark.launcher.model.CompassSnapshot
import dev.moonmark.launcher.model.FocusTimerSnapshot
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.HardwareControlSnapshot
import dev.moonmark.launcher.model.HealthUsageSnapshot
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.RingerProfile
import dev.moonmark.launcher.model.WeatherSnapshot
import dev.moonmark.launcher.service.MediaPlaybackSnapshot
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.MoonmarkTheme
import dev.moonmark.launcher.theme.PixelFontChoice
import dev.moonmark.launcher.ui.FrictionChallenge
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.drawer.AppDrawerScreen
import dev.moonmark.launcher.ui.friction.FrictionKeypadOverlay
import dev.moonmark.launcher.ui.home.HomeScreen
import dev.moonmark.launcher.ui.settings.SettingsScreen
import dev.moonmark.launcher.ui.widgets.WidgetBayCallbacks

private val noopWidgetCallbacks = WidgetBayCallbacks(
    onPlayKeySound = {},
    onRefreshWeather = {},
    onSearchWeatherCity = {},
    onCycleWeatherCityPreset = {},
    onToggleWeatherUnit = {},
    onCycleWorldClock = {},
    onAddHabit = {},
    onToggleHabit = {},
    onRemoveHabit = {},
    onRequestCalendarPermission = {},
    onUpdateCountdown = { _, _ -> },
    onRequestActivityPermission = {},
    onOpenUsageAccess = {},
    onToggleTorch = {},
    onCycleRinger = {},
    onStepVolume = {},
    onOpenNetworkPanel = {},
    onOpenBluetooth = {},
    onToggleFocusRunning = {},
    onResetFocus = {},
    onCycleFocusDuration = {},
    onToggleFocusLock = {},
    onMediaPrev = {},
    onMediaPlayPause = {},
    onMediaNext = {},
    onGrantMediaAccess = {},
    onAddChecklist = {},
    onToggleChecklist = {},
    onRemoveChecklist = {},
    onClearCompletedChecklist = {},
    onPickNativeWidget = {},
    onClearNativeWidget = {}
)

private fun sampleApps(): List<AppEntry> = listOf(
    AppEntry("com.android.dialer", ".Dialer", "Phone", true),
    AppEntry("com.google.android.apps.messaging", ".Main", "Messages", true),
    AppEntry("com.android.camera", ".Cam", "Camera", true),
    AppEntry("org.mozilla.firefox", ".Browser", "Firefox", false),
    AppEntry("com.android.settings", ".Settings", "Settings", true),
    AppEntry("com.google.android.deskclock", ".Clock", "Clock", true),
    AppEntry("com.google.android.calendar", ".Cal", "Calendar", true),
    AppEntry("com.android.calculator2", ".Calc", "Calculator", true),
    AppEntry("com.instagram.android", ".Main", "Instagram", false),
    AppEntry("com.spotify.music", ".Main", "Spotify", false),
    AppEntry("com.twitter.android", ".Main", "X", false),
    AppEntry("com.youtube.android", ".Main", "YouTube", false)
)

private fun sampleUiState(
    themeId: LauncherThemeId = LauncherThemeId.OBSIDIAN_DOT,
    displayFont: PixelFontChoice = PixelFontChoice.DOTO,
    bodyFont: PixelFontChoice = PixelFontChoice.DEPARTURE_MONO,
    iconStyle: LauncherIconStyle = LauncherIconStyle.GLYPH_BADGE,
    layoutMode: HomeLayoutMode = HomeLayoutMode.ESSENTIALS_GRID
): LauncherUiState {
    val apps = sampleApps()
    val pinned = apps.take(8)
    val settings = LauncherSettings(
        themeId = themeId,
        displayFont = displayFont,
        bodyFont = bodyFont,
        iconStyle = iconStyle,
        homeLayoutMode = layoutMode,
        pinnedComponents = pinned.map { it.componentKey },
        frictionMode = FrictionMode.NON_ESSENTIALS,
        longestBreakMinutes = 94L,
        lastBreakMinutes = 26L,
        checklistItems = listOf(
            ChecklistItem("1", "Review launcher typography", true, 1L),
            ChecklistItem("2", "Ship MOONMARK Phase 1", false, 2L),
            ChecklistItem("3", "Walk 20 min without phone", false, 3L)
        )
    )
    return LauncherUiState(
        settings = settings,
        allApps = apps,
        pinnedApps = pinned,
        drawerApps = apps,
        drawerSections = AppFilterLogic.groupBySection(apps),
        telemetry = TelemetrySnapshot(
            hoursMinutes = "13:42",
            seconds = "09",
            dayOfWeekShort = "MON",
            dateLabel = "14 DEC",
            dayOfYearLabel = "D348",
            dayProgress = 0.57f,
            batteryPercent = 82,
            isCharging = false
        ),
        weather = WeatherSnapshot(
            cityName = "LONDON",
            tempCelsius = 14.0,
            tempMaxCelsius = 17.0,
            tempMinCelsius = 9.0,
            humidityPercent = 64,
            weatherCode = 2,
            isLoaded = true
        ),
        agenda = AgendaSnapshot(
            events = listOf(
                CalendarEventItem(1L, "Design Review", "15:00", "TODAY"),
                CalendarEventItem(2L, "Evening Walk", "18:30", "TODAY")
            ),
            hasCalendarPermission = true
        ),
        healthUsage = HealthUsageSnapshot(
            stepsToday = 5420,
            hasStepSensor = true,
            hasActivityPermission = true,
            screenTimeMinutes = 86L,
            hasUsagePermission = true
        ),
        hardware = HardwareControlSnapshot(
            torchAvailable = true,
            torchOn = false,
            ringerProfile = RingerProfile.RING,
            mediaVolumePercent = 65
        ),
        focusTimer = FocusTimerSnapshot(
            focusDurationMinutes = 25,
            remainingSeconds = 19 * 60 + 42,
            isRunning = true,
            completedSessions = 2
        ),
        compass = CompassSnapshot(azimuthDegrees = 42f, hasSensor = true),
        media = MediaPlaybackSnapshot(
            title = "AVIAN // LO-FI TAPE",
            artist = "DEPARTURE SOUND",
            isPlaying = true,
            hasActiveSession = true,
            hasNotificationAccess = true
        ),
        hasNotificationAccess = true
    )
}

@Preview(name = "Home - Obsidian Dot", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun HomeObsidianDotPreview() {
    val state = sampleUiState(LauncherThemeId.OBSIDIAN_DOT)
    MoonmarkTheme(state.settings.themeId, state.settings.displayFont, state.settings.bodyFont) {
        HomeScreen(
            state = state,
            iconCache = null,
            widgetCallbacks = noopWidgetCallbacks,
            onAppClick = {},
            onAppLongClick = {},
            onMovePinnedApp = { _, _ -> },
            onOpenFolder = {},
            onCreateFolder = {},
            onOpenNotificationDigest = {},
            onRequestOpenVault = {},
            onOpenDrawer = {},
            onOpenSettings = {},
            onCycleTheme = {},
            onCycleIconStyle = {},
            onToggleLayoutMode = {},
            onDispatchGesture = {}
        )
    }
}

@Preview(name = "Home - LCD 94 Retro", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun HomeLcd94Preview() {
    val state = sampleUiState(
        themeId = LauncherThemeId.LCD_94,
        displayFont = PixelFontChoice.DEPARTURE_MONO,
        bodyFont = PixelFontChoice.DEPARTURE_MONO,
        layoutMode = HomeLayoutMode.ESSENTIALS_LIST
    )
    MoonmarkTheme(state.settings.themeId, state.settings.displayFont, state.settings.bodyFont) {
        HomeScreen(
            state = state,
            iconCache = null,
            widgetCallbacks = noopWidgetCallbacks,
            onAppClick = {},
            onAppLongClick = {},
            onMovePinnedApp = { _, _ -> },
            onOpenFolder = {},
            onCreateFolder = {},
            onOpenNotificationDigest = {},
            onRequestOpenVault = {},
            onOpenDrawer = {},
            onOpenSettings = {},
            onCycleTheme = {},
            onCycleIconStyle = {},
            onToggleLayoutMode = {},
            onDispatchGesture = {}
        )
    }
}

@Preview(name = "Friction Gate", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun FrictionGatePreview() {
    val state = sampleUiState(LauncherThemeId.OBSIDIAN_DOT)
    val instagram = sampleApps().first { it.label == "Instagram" }
    MoonmarkTheme(state.settings.themeId, state.settings.displayFont, state.settings.bodyFont) {
        FrictionKeypadOverlay(
            challenge = FrictionChallenge(
                app = instagram,
                expectedCode = "7394",
                enteredDigits = "73",
                mismatchCount = 0,
                remainingCooldownSeconds = 0
            ),
            iconStyle = LauncherIconStyle.GLYPH_BADGE,
            iconCache = null,
            cooldownTotalSeconds = 0,
            intentBudgetEnabled = true,
            resistedTodayCount = 4,
            hapticsEnabled = false,
            showGridOverlay = true,
            onSelectBudgetMinutes = {},
            onDigit = {},
            onBackspace = {},
            onClear = {},
            onAbort = {}
        )
    }
}

@Preview(name = "App Drawer A-Z", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun AppDrawerPreview() {
    val state = sampleUiState(LauncherThemeId.AMBER_CRT, PixelFontChoice.VT323, PixelFontChoice.DEPARTURE_MONO)
    MoonmarkTheme(state.settings.themeId, state.settings.displayFont, state.settings.bodyFont) {
        AppDrawerScreen(
            state = state,
            iconCache = null,
            onSearchQueryChange = {},
            onSearchFocusConsumed = {},
            onAppClick = {},
            onAppLongClick = {},
            onClose = {}
        )
    }
}

@Preview(name = "Settings Studio", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun SettingsStudioPreview() {
    val state = sampleUiState(LauncherThemeId.CHALK_DOT)
    MoonmarkTheme(state.settings.themeId, state.settings.displayFont, state.settings.bodyFont) {
        SettingsScreen(
            state = state,
            onClose = {},
            onOpenHomeSettings = {},
            onOpenNotificationAccess = {},
            onSelectTheme = {},
            onSelectDisplayFont = {},
            onSelectBodyFont = {},
            onSelectIconStyle = {},
            onSelectPixelGridSize = {},
            onSelectEssentialsColumns = {},
            onSelectDisplayContrast = {},
            onSelectDotGridDensity = {},
            onSelectHomeLayout = {},
            onSelectFrictionMode = {},
            onSelectFrictionLength = {},
            onSelectFrictionCooldown = {},
            onToggleWidgetEnabled = {},
            onMoveWidget = { _, _ -> },
            onCycleWeatherCity = {},
            onCycleWorldClock = {},
            onRequestPostNotifications = {},
            onToggleWorkProfile = {},
            onCycleWorkWindow = {},
            onCycleWorkTheme = {},
            onToggleNightDetox = {},
            onCycleNightWindow = {},
            onCycleNightTheme = {},
            onOpenPrivateVault = {},
            onOpenAccessibilitySettings = {},
            onExportBackup = {},
            onImportBackup = {},
            onToggleSetting = { _, _, _, _, _, _, _, _, _, _, _ -> },
            onUpdateGesture = { _, _, _, _ -> },
            onUnhideApp = {}
        )
    }
}
