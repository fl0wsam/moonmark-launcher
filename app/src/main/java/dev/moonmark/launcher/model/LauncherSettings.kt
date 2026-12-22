package dev.moonmark.launcher.model

import androidx.compose.runtime.Immutable
import dev.moonmark.launcher.domain.VaultPinSecurity
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.PixelFontChoice
import java.time.LocalDate

@Immutable
data class LauncherSettings(
    val themeId: LauncherThemeId = LauncherThemeId.OBSIDIAN_DOT,
    val displayFont: PixelFontChoice = PixelFontChoice.DOTO,
    val bodyFont: PixelFontChoice = PixelFontChoice.DEPARTURE_MONO,
    val iconStyle: LauncherIconStyle = LauncherIconStyle.MONOCHROME,
    val pixelIconGridSize: Int = 18,
    val essentialsColumns: Int = 4,
    val displayContrast: DisplayContrastPreset = DisplayContrastPreset.STANDARD,
    val dotGridDensity: DotGridDensity = DotGridDensity.NORMAL,
    val customAppGlyphs: Map<String, String> = emptyMap(),
    val homeLayoutMode: HomeLayoutMode = HomeLayoutMode.ESSENTIALS_GRID,
    val homeAppsSortMode: HomeAppsSortMode = HomeAppsSortMode.RECENT_USAGE,
    val pinnedComponents: List<String> = emptyList(),
    val anchoredHomeKeys: List<String> = emptyList(),
    val guardedComponents: Set<String> = emptySet(),
    val appDailyLimitsMinutes: Map<String, Int> = emptyMap(),
    val mutedDigestPackages: Set<String> = emptySet(),
    val hiddenComponents: Set<String> = emptySet(),
    val vaultedComponents: Set<String> = emptySet(),
    val vaultPinHash: String = "",
    val folders: List<HomeFolder> = emptyList(),
    val appAliases: Map<String, String> = emptyMap(),
    val showNotificationDots: Boolean = true,
    val hostedAppWidgetId: Int = -1,
    val hostedAppWidgetLabel: String = "",
    val frictionMode: FrictionMode = FrictionMode.SELECTED_ONLY,
    val frictionCodeLength: Int = 4,
    val frictionCooldownSeconds: Int = 0,
    val intentBudgetEnabled: Boolean = true,
    val defaultBudgetMinutes: Int = 5,
    val detoxStatsDateIso: String = "",
    val impulsesResistedToday: Int = 0,
    val frictionUnlocksToday: Int = 0,
    val totalImpulsesResisted: Int = 0,
    val detoxHistory7d: Map<String, DetoxDayRecord> = emptyMap(),
    val workProfileEnabled: Boolean = false,
    val workStartMinute: Int = 9 * 60,
    val workEndMinute: Int = 17 * 60,
    val workThemeId: LauncherThemeId = LauncherThemeId.PAPER_EINK,
    val nightDetoxEnabled: Boolean = false,
    val nightDetoxStartMinute: Int = 22 * 60 + 30,
    val nightDetoxEndMinute: Int = 7 * 60,
    val nightDetoxThemeId: LauncherThemeId = LauncherThemeId.AMBER_CRT,
    val use24HourClock: Boolean = true,
    val showClockWidget: Boolean = true,
    val showTelemetryWidget: Boolean = true,
    val showWidgetBay: Boolean = true,
    val enabledWidgets: List<HomeWidgetType> = defaultWidgetOrder(),
    val showMediaWidget: Boolean = true,
    val showChecklistWidget: Boolean = true,
    val showPixelGridOverlay: Boolean = true,
    val autoFocusSearchInDrawer: Boolean = false,
    val autoLaunchSingleMatch: Boolean = false,
    val swipeDownAction: GestureAction = GestureAction.OPEN_SEARCH,
    val doubleTapAction: GestureAction = GestureAction.TOGGLE_THEME,
    val swipeLeftAction: GestureAction = GestureAction.OPEN_CAMERA,
    val swipeRightAction: GestureAction = GestureAction.OPEN_DIALER,
    val hapticsEnabled: Boolean = true,
    val retroSoundsEnabled: Boolean = true,
    val litePerformanceMode: Boolean = false,
    val weatherCity: String = "LONDON",
    val weatherLatitude: Double = 51.5072,
    val weatherLongitude: Double = -0.1276,
    val weatherUseFahrenheit: Boolean = false,
    val worldClockZoneId: String = "America/New_York",
    val worldClockCode: String = "NYC",
    val habits: List<HabitItem> = defaultHabits(),
    val countdownTitle: String = "EXPLORE MOONMARK",
    val countdownTargetIsoDate: String = LocalDate.now().plusDays(14).toString(),
    val dailyStepGoal: Int = 8000,
    val focusMinutes: Int = 25,
    val focusLockEnabled: Boolean = true,
    val hasSeededDefaults: Boolean = false,
    val longestBreakMinutes: Long = 0L,
    val lastBreakMinutes: Long = 0L,
    val lastActiveTimestamp: Long = 0L,
    val checklistItems: List<ChecklistItem> = defaultChecklist(),
    val aiServices: List<AiServiceConfig> = AiQuotaDefaults.defaultServices(),
    val aiQuotaSyncUrl: String = "",
    // Wallpaper Studio
    val wallpaperStyle: WallpaperStyle = WallpaperStyle.GLYPH_RINGS,
    val homeBackdropMode: HomeBackdropMode = HomeBackdropMode.CLASSIC_DOTS,
    val wallpaperShowFrameMarks: Boolean = true,
    val wallpaperInteractiveRipples: Boolean = true,
    val wallpaperAutoSyncStatic: Boolean = false,
    val homeWallpaperDimPercent: Int = 0,
    // Moonmark System Keyboard
    val keyboardDefaultLanguage: KeyboardLanguage = KeyboardLanguage.EN,
    val keyboardShowNumberRow: Boolean = true,
    val keyboardPersianDigits: Boolean = true,
    val keyboardHeightPreset: KeyboardHeightPreset = KeyboardHeightPreset.STANDARD,
    val keyboardSoundEnabled: Boolean = true,
    val keyboardHapticsEnabled: Boolean = true,
    val keyboardShowDotBackdrop: Boolean = true,
    val keyboardAutoCapitalize: Boolean = true,
    val keyboardCompactPersianRow: Boolean = false,
    val keyboardHapticStrength: KeyboardHapticStrength = KeyboardHapticStrength.TICK,
    val keyboardLongPressDelayMs: Int = 360,
    val keyboardRecentEmojis: List<String> = emptyList(),
    val keyboardSuggestionsEnabled: Boolean = true,
    val keyboardUserWords: Map<String, Int> = emptyMap(),
    // Pro Launcher Features
    val appLanguageMode: AppLanguageMode = AppLanguageMode.SYSTEM,
    val calendarDisplayMode: CalendarDisplayMode = CalendarDisplayMode.GREGORIAN,
    val systemThemeSyncEnabled: Boolean = false,
    val systemDayThemeId: LauncherThemeId = LauncherThemeId.PAPER_EINK,
    val systemNightThemeId: LauncherThemeId = LauncherThemeId.OBSIDIAN_DOT,
    val preferNativeMonochromeIcons: Boolean = true,
    val dynamicIconsEnabled: Boolean = true,
    val selectedIconPackPackage: String = "",
    val bottomDockMode: BottomDockMode = BottomDockMode.CLASSIC_BAR,
    val homePressAction: GestureAction = GestureAction.NONE,
    val hostedWidgets: List<HostedWidgetSlot> = emptyList(),
    val pinnedShortcuts: List<PinnedShortcutEntry> = emptyList(),
    val recentAppKeys: List<String> = emptyList(),
    val appLastUsedMs: Map<String, Long> = emptyMap(),
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val hasCompletedSetupWizard: Boolean = false,
    // Lunar Orbital Dial & Flight Deck Edition
    val homeClockStyle: HomeClockStyle = HomeClockStyle.DIGITAL_MATRIX,
    val lunarDialFaceMode: LunarDialFaceMode = LunarDialFaceMode.INSTRUMENT,
    val lunarDialComplication: LunarDialComplication = LunarDialComplication.WEATHER,
    // GitHub Self-Updater
    val autoUpdateEnabled: Boolean = true,
    val lastUpdateCheckMs: Long = 0L,
    val skippedUpdateTag: String = ""
) {
    /**
     * Dynamic essentials cap: 20 when Widget Bay is active,
     * expanding up to 32 when Widget Bay is disabled for a pure app-first Home.
     */
    val maxPinnedEssentials: Int
        get() = if (showWidgetBay) MAX_PINNED_WITH_WIDGETS else MAX_PINNED_NO_WIDGETS

    val hasVaultPin: Boolean
        get() = VaultPinSecurity.hasConfiguredPin(vaultPinHash)

    fun displayLabelFor(app: AppEntry): String =
        appAliases[app.componentKey]?.takeIf { it.isNotBlank() } ?: app.label

    companion object {
        const val MAX_PINNED_WITH_WIDGETS = 20
        const val MAX_PINNED_NO_WIDGETS = 32
        const val MAX_FOLDERS = 8

        fun defaultWidgetOrder(): List<HomeWidgetType> = listOf(
            HomeWidgetType.WEATHER_WORLD_CLOCK,
            HomeWidgetType.AI_QUOTA,
            HomeWidgetType.HABITS_MATRIX,
            HomeWidgetType.CALENDAR_COUNTDOWN,
            HomeWidgetType.MONTHLY_CALENDAR,
            HomeWidgetType.PEDOMETER_SCREENTIME,
            HomeWidgetType.HARDWARE_CONTROLS,
            HomeWidgetType.FOCUS_POMODORO,
            HomeWidgetType.PIXEL_COMPASS,
            HomeWidgetType.MEDIA_DECK,
            HomeWidgetType.CHECKLIST,
            HomeWidgetType.NATIVE_WIDGET
        )

        fun defaultHabits(): List<HabitItem> {
            val today = LocalDate.now()
            return listOf(
                HabitItem(
                    id = "habit-1",
                    title = "30M WALK OUTSIDE",
                    completedDates = setOf(
                        today.minusDays(2).toString(),
                        today.minusDays(1).toString()
                    ),
                    createdAt = 1L
                ),
                HabitItem(
                    id = "habit-2",
                    title = "READ 20 PAGES",
                    completedDates = setOf(today.minusDays(1).toString()),
                    createdAt = 2L
                ),
                HabitItem(
                    id = "habit-3",
                    title = "NO DOOMSCROLLING",
                    completedDates = setOf(
                        today.minusDays(3).toString(),
                        today.minusDays(2).toString(),
                        today.minusDays(1).toString()
                    ),
                    createdAt = 3L
                )
            )
        }

        fun defaultChecklist(): List<ChecklistItem> = listOf(
            ChecklistItem(
                id = "seed-1",
                text = "Swipe Widget Bay to explore tools",
                completed = false,
                createdAt = 1L
            ),
            ChecklistItem(
                id = "seed-2",
                text = "Create a 2x2 Smart Folder",
                completed = false,
                createdAt = 2L
            ),
            ChecklistItem(
                id = "seed-3",
                text = "Try LCD '94 & 1-Bit pixel icons",
                completed = false,
                createdAt = 3L
            )
        )
    }
}
