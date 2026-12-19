package dev.moonmark.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.moonmark.launcher.domain.BreakTrackerLogic
import dev.moonmark.launcher.domain.DetoxStatsLogic
import dev.moonmark.launcher.domain.DeviceProfileLogic
import dev.moonmark.launcher.domain.VaultPinSecurity
import dev.moonmark.launcher.model.AiProviderId
import dev.moonmark.launcher.model.AiQuotaCodec
import dev.moonmark.launcher.model.AiServiceConfig
import dev.moonmark.launcher.model.AppAliasCodec
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.ChecklistCodec
import dev.moonmark.launcher.model.ChecklistItem
import dev.moonmark.launcher.model.LunarDialFaceMode
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.EssentialsOrderLogic
import dev.moonmark.launcher.model.FolderGlyph
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HabitCodec
import dev.moonmark.launcher.model.HabitItem
import dev.moonmark.launcher.model.HabitLogic
import dev.moonmark.launcher.model.HomeClockStyle
import dev.moonmark.launcher.model.HomeFolder
import dev.moonmark.launcher.model.HomeFolderCodec
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.HomeBackdropMode
import dev.moonmark.launcher.model.HostedWidgetSlot
import dev.moonmark.launcher.model.HostedWidgetSlotCodec
import dev.moonmark.launcher.model.KeyboardHeightPreset
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.PinnedShortcutCodec
import dev.moonmark.launcher.model.PinnedShortcutEntry
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.model.WeatherSnapshot
import dev.moonmark.launcher.model.WidgetHeightSize
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.PixelFontChoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "moonmark_launcher_prefs"
)

class SettingsRepository(private val context: Context) {

    private val defaultLiteMode: Boolean = DeviceProfileLogic.isLowRamHardware(context)

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val DISPLAY_FONT = stringPreferencesKey("display_font")
        val BODY_FONT = stringPreferencesKey("body_font")
        val ICON_STYLE = stringPreferencesKey("icon_style")
        val HOME_LAYOUT = stringPreferencesKey("home_layout")
        val PINNED_ORDERED = stringPreferencesKey("pinned_ordered")
        val GUARDED_SET = stringSetPreferencesKey("guarded_set")
        val HIDDEN_SET = stringSetPreferencesKey("hidden_set")
        val FRICTION_MODE = stringPreferencesKey("friction_mode")
        val FRICTION_LENGTH = intPreferencesKey("friction_length")
        val FRICTION_COOLDOWN = intPreferencesKey("friction_cooldown")
        val USE_24H = booleanPreferencesKey("use_24h")
        val SHOW_CLOCK = booleanPreferencesKey("show_clock")
        val SHOW_TELEMETRY = booleanPreferencesKey("show_telemetry")
        val SHOW_WIDGET_BAY = booleanPreferencesKey("show_widget_bay")
        val ENABLED_WIDGETS = stringPreferencesKey("enabled_widgets_ordered")
        val SHOW_GRID_OVERLAY = booleanPreferencesKey("show_grid_overlay")
        val AUTO_FOCUS_SEARCH = booleanPreferencesKey("auto_focus_search")
        val AUTO_LAUNCH_SINGLE = booleanPreferencesKey("auto_launch_single")
        val SWIPE_DOWN = stringPreferencesKey("swipe_down")
        val DOUBLE_TAP = stringPreferencesKey("double_tap")
        val SWIPE_LEFT = stringPreferencesKey("swipe_left")
        val SWIPE_RIGHT = stringPreferencesKey("swipe_right")
        val HAPTICS = booleanPreferencesKey("haptics")
        val RETRO_SOUNDS = booleanPreferencesKey("retro_sounds")
        val HAS_SEEDED = booleanPreferencesKey("has_seeded")
        val LONGEST_BREAK_MIN = longPreferencesKey("longest_break_min")
        val LAST_BREAK_MIN = longPreferencesKey("last_break_min")
        val BREAK_STATS_DATE = stringPreferencesKey("break_stats_date")
        val SCREEN_OFF_TS = longPreferencesKey("screen_off_ts")
        val LAST_ACTIVE_TS = longPreferencesKey("last_active_ts")
        val CHECKLIST_RAW = stringPreferencesKey("checklist_raw")
        val CHECKLIST_INITIALIZED = booleanPreferencesKey("checklist_initialized")
        val HABITS_RAW = stringPreferencesKey("habits_raw")
        val HABITS_INITIALIZED = booleanPreferencesKey("habits_initialized")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val WEATHER_FAHRENHEIT = booleanPreferencesKey("weather_fahrenheit")
        val WEATHER_CACHED_TEMP = doublePreferencesKey("weather_cached_temp")
        val WEATHER_CACHED_MAX = doublePreferencesKey("weather_cached_max")
        val WEATHER_CACHED_MIN = doublePreferencesKey("weather_cached_min")
        val WEATHER_CACHED_HUMIDITY = intPreferencesKey("weather_cached_humidity")
        val WEATHER_CACHED_CODE = intPreferencesKey("weather_cached_code")
        val WEATHER_CACHED_TS = longPreferencesKey("weather_cached_ts")
        val WORLD_CLOCK_ZONE = stringPreferencesKey("world_clock_zone")
        val WORLD_CLOCK_CODE = stringPreferencesKey("world_clock_code")
        val COUNTDOWN_TITLE = stringPreferencesKey("countdown_title")
        val COUNTDOWN_DATE = stringPreferencesKey("countdown_date")
        val STEP_GOAL = intPreferencesKey("step_goal")
        val STEP_BASELINE_DAY = stringPreferencesKey("step_baseline_day")
        val STEP_BASELINE_VALUE = intPreferencesKey("step_baseline_value")
        val FOCUS_MINUTES = intPreferencesKey("focus_minutes")
        val FOCUS_LOCK = booleanPreferencesKey("focus_lock")
        val FOLDERS_RAW = stringPreferencesKey("folders_raw")
        val APP_ALIASES_RAW = stringPreferencesKey("app_aliases_raw")
        val SHOW_NOTIF_DOTS = booleanPreferencesKey("show_notif_dots")
        val HOSTED_WIDGET_ID = intPreferencesKey("hosted_widget_id")
        val HOSTED_WIDGET_LABEL = stringPreferencesKey("hosted_widget_label")
        val VAULTED_SET = stringSetPreferencesKey("vaulted_set")
        val VAULT_PIN = stringPreferencesKey("vault_pin")
        val INTENT_BUDGET_ENABLED = booleanPreferencesKey("intent_budget_enabled")
        val DEFAULT_BUDGET_MIN = intPreferencesKey("default_budget_min")
        val DETOX_STATS_DATE = stringPreferencesKey("detox_stats_date")
        val RESISTED_TODAY = intPreferencesKey("resisted_today")
        val UNLOCKS_TODAY = intPreferencesKey("unlocks_today")
        val TOTAL_RESISTED = intPreferencesKey("total_resisted")
        val WORK_PROFILE_ENABLED = booleanPreferencesKey("work_profile_enabled")
        val WORK_START_MIN = intPreferencesKey("work_start_min")
        val WORK_END_MIN = intPreferencesKey("work_end_min")
        val WORK_THEME = stringPreferencesKey("work_theme")
        val NIGHT_DETOX_ENABLED = booleanPreferencesKey("night_detox_enabled")
        val NIGHT_START_MIN = intPreferencesKey("night_start_min")
        val NIGHT_END_MIN = intPreferencesKey("night_end_min")
        val NIGHT_THEME = stringPreferencesKey("night_theme")
        val PIXEL_GRID_SIZE = intPreferencesKey("pixel_grid_size")
        val ESSENTIALS_COLUMNS = intPreferencesKey("essentials_columns")
        val DISPLAY_CONTRAST = stringPreferencesKey("display_contrast")
        val DOT_GRID_DENSITY = stringPreferencesKey("dot_grid_density")
        val CUSTOM_APP_GLYPHS = stringPreferencesKey("custom_app_glyphs")
        val LITE_PERFORMANCE_MODE = booleanPreferencesKey("lite_performance_mode")
        val AI_SERVICES_RAW = stringPreferencesKey("ai_services_raw")
        val AI_SYNC_URL = stringPreferencesKey("ai_sync_url")
        val AI_WIDGET_MIGRATED = booleanPreferencesKey("ai_widget_migrated")
        val WALLPAPER_STYLE = stringPreferencesKey("wallpaper_style")
        val HOME_BACKDROP_MODE = stringPreferencesKey("home_backdrop_mode")
        val WALLPAPER_FRAME_MARKS = booleanPreferencesKey("wallpaper_frame_marks")
        val WALLPAPER_RIPPLES = booleanPreferencesKey("wallpaper_ripples")
        val WALLPAPER_AUTO_SYNC_STATIC = booleanPreferencesKey("wallpaper_auto_sync_static")
        val KB_DEFAULT_LANG = stringPreferencesKey("kb_default_lang")
        val KB_SHOW_NUMBER_ROW = booleanPreferencesKey("kb_show_number_row")
        val KB_PERSIAN_DIGITS = booleanPreferencesKey("kb_persian_digits")
        val KB_HEIGHT_PRESET = stringPreferencesKey("kb_height_preset")
        val KB_SOUND_ENABLED = booleanPreferencesKey("kb_sound_enabled")
        val KB_HAPTICS_ENABLED = booleanPreferencesKey("kb_haptics_enabled")
        val KB_SHOW_DOT_BACKDROP = booleanPreferencesKey("kb_show_dot_backdrop")
        val KB_AUTO_CAPITALIZE = booleanPreferencesKey("kb_auto_capitalize")
        val CALENDAR_DISPLAY_MODE = stringPreferencesKey("calendar_display_mode")
        val SYSTEM_THEME_SYNC = booleanPreferencesKey("system_theme_sync")
        val SYSTEM_DAY_THEME = stringPreferencesKey("system_day_theme")
        val SYSTEM_NIGHT_THEME = stringPreferencesKey("system_night_theme")
        val PREFER_NATIVE_MONO = booleanPreferencesKey("prefer_native_mono")
        val DYNAMIC_ICONS_ENABLED = booleanPreferencesKey("dynamic_icons_enabled")
        val SELECTED_ICON_PACK = stringPreferencesKey("selected_icon_pack")
        val BOTTOM_DOCK_MODE = stringPreferencesKey("bottom_dock_mode")
        val HOME_PRESS_ACTION = stringPreferencesKey("home_press_action")
        val HOSTED_WIDGETS_RAW = stringPreferencesKey("hosted_widgets_raw")
        val PINNED_SHORTCUTS_RAW = stringPreferencesKey("pinned_shortcuts_raw")
        val RECENT_APPS_RAW = stringPreferencesKey("recent_apps_raw")
        val SETUP_WIZARD_DONE = booleanPreferencesKey("setup_wizard_done")
        val HOME_CLOCK_STYLE = stringPreferencesKey("home_clock_style")
        val LUNAR_DIAL_FACE = stringPreferencesKey("lunar_dial_face")
    }

    val settingsFlow: Flow<LauncherSettings> = context.launcherDataStore.data.map { prefs ->
        val pinnedRaw = prefs[Keys.PINNED_ORDERED].orEmpty()
        val pinned = if (pinnedRaw.isBlank()) {
            emptyList()
        } else {
            pinnedRaw.split("\n").filter { it.isNotBlank() }
        }
        val checklist = readChecklist(prefs)
        val habits = readHabits(prefs)
        val enabledWidgets = readEnabledWidgets(prefs)
        val legacyWidgetId = prefs[Keys.HOSTED_WIDGET_ID] ?: -1
        val legacyWidgetLabel = prefs[Keys.HOSTED_WIDGET_LABEL].orEmpty()
        val parsedHostedWidgets = HostedWidgetSlotCodec.decode(prefs[Keys.HOSTED_WIDGETS_RAW].orEmpty())
            .ifEmpty {
                if (legacyWidgetId >= 0) {
                    listOf(HostedWidgetSlot(legacyWidgetId, legacyWidgetLabel.ifBlank { "ANDROID WIDGET" }))
                } else {
                    emptyList()
                }
            }
        val recentApps = prefs[Keys.RECENT_APPS_RAW].orEmpty()
            .split("\n").filter { it.isNotBlank() }.take(12)
        val hasSeeded = prefs[Keys.HAS_SEEDED] ?: false

        LauncherSettings(
            themeId = enumOrDefault(prefs[Keys.THEME_ID], LauncherThemeId.OBSIDIAN_DOT),
            displayFont = enumOrDefault(prefs[Keys.DISPLAY_FONT], PixelFontChoice.DOTO),
            bodyFont = enumOrDefault(prefs[Keys.BODY_FONT], PixelFontChoice.DEPARTURE_MONO),
            iconStyle = enumOrDefault(prefs[Keys.ICON_STYLE], LauncherIconStyle.MONOCHROME),
            pixelIconGridSize = (prefs[Keys.PIXEL_GRID_SIZE] ?: 18).coerceIn(12, 24),
            essentialsColumns = (prefs[Keys.ESSENTIALS_COLUMNS] ?: 4).coerceIn(3, 5),
            displayContrast = enumOrDefault(prefs[Keys.DISPLAY_CONTRAST], DisplayContrastPreset.STANDARD),
            dotGridDensity = enumOrDefault(prefs[Keys.DOT_GRID_DENSITY], DotGridDensity.NORMAL),
            customAppGlyphs = AppAliasCodec.decode(prefs[Keys.CUSTOM_APP_GLYPHS].orEmpty()),
            homeLayoutMode = enumOrDefault(prefs[Keys.HOME_LAYOUT], HomeLayoutMode.ESSENTIALS_GRID),
            pinnedComponents = pinned,
            guardedComponents = prefs[Keys.GUARDED_SET].orEmpty(),
            hiddenComponents = prefs[Keys.HIDDEN_SET].orEmpty(),
            vaultedComponents = prefs[Keys.VAULTED_SET].orEmpty(),
            vaultPinHash = prefs[Keys.VAULT_PIN].orEmpty(),
            folders = HomeFolderCodec.decode(prefs[Keys.FOLDERS_RAW].orEmpty()),
            appAliases = AppAliasCodec.decode(prefs[Keys.APP_ALIASES_RAW].orEmpty()),
            showNotificationDots = prefs[Keys.SHOW_NOTIF_DOTS] ?: true,
            hostedAppWidgetId = prefs[Keys.HOSTED_WIDGET_ID] ?: -1,
            hostedAppWidgetLabel = prefs[Keys.HOSTED_WIDGET_LABEL].orEmpty(),
            frictionMode = enumOrDefault(prefs[Keys.FRICTION_MODE], FrictionMode.SELECTED_ONLY),
            frictionCodeLength = (prefs[Keys.FRICTION_LENGTH] ?: 4).coerceIn(4, 8),
            frictionCooldownSeconds = (prefs[Keys.FRICTION_COOLDOWN] ?: 0).coerceIn(0, 10),
            intentBudgetEnabled = prefs[Keys.INTENT_BUDGET_ENABLED] ?: true,
            defaultBudgetMinutes = prefs[Keys.DEFAULT_BUDGET_MIN] ?: 5,
            detoxStatsDateIso = prefs[Keys.DETOX_STATS_DATE].orEmpty(),
            impulsesResistedToday = DetoxStatsLogic.effectiveTodayCount(
                prefs[Keys.DETOX_STATS_DATE].orEmpty(),
                prefs[Keys.RESISTED_TODAY] ?: 0,
                LocalDate.now()
            ),
            frictionUnlocksToday = DetoxStatsLogic.effectiveTodayCount(
                prefs[Keys.DETOX_STATS_DATE].orEmpty(),
                prefs[Keys.UNLOCKS_TODAY] ?: 0,
                LocalDate.now()
            ),
            totalImpulsesResisted = prefs[Keys.TOTAL_RESISTED] ?: 0,
            workProfileEnabled = prefs[Keys.WORK_PROFILE_ENABLED] ?: false,
            workStartMinute = prefs[Keys.WORK_START_MIN] ?: (9 * 60),
            workEndMinute = prefs[Keys.WORK_END_MIN] ?: (17 * 60),
            workThemeId = enumOrDefault(prefs[Keys.WORK_THEME], LauncherThemeId.PAPER_EINK),
            nightDetoxEnabled = prefs[Keys.NIGHT_DETOX_ENABLED] ?: false,
            nightDetoxStartMinute = prefs[Keys.NIGHT_START_MIN] ?: (22 * 60 + 30),
            nightDetoxEndMinute = prefs[Keys.NIGHT_END_MIN] ?: (7 * 60),
            nightDetoxThemeId = enumOrDefault(prefs[Keys.NIGHT_THEME], LauncherThemeId.AMBER_CRT),
            use24HourClock = prefs[Keys.USE_24H] ?: true,
            showClockWidget = prefs[Keys.SHOW_CLOCK] ?: true,
            showTelemetryWidget = prefs[Keys.SHOW_TELEMETRY] ?: true,
            showWidgetBay = prefs[Keys.SHOW_WIDGET_BAY] ?: true,
            enabledWidgets = enabledWidgets,
            showMediaWidget = HomeWidgetType.MEDIA_DECK in enabledWidgets,
            showChecklistWidget = HomeWidgetType.CHECKLIST in enabledWidgets,
            showPixelGridOverlay = prefs[Keys.SHOW_GRID_OVERLAY] ?: true,
            autoFocusSearchInDrawer = prefs[Keys.AUTO_FOCUS_SEARCH] ?: false,
            autoLaunchSingleMatch = prefs[Keys.AUTO_LAUNCH_SINGLE] ?: false,
            swipeDownAction = enumOrDefault(prefs[Keys.SWIPE_DOWN], GestureAction.OPEN_SEARCH),
            doubleTapAction = enumOrDefault(prefs[Keys.DOUBLE_TAP], GestureAction.TOGGLE_THEME),
            swipeLeftAction = enumOrDefault(prefs[Keys.SWIPE_LEFT], GestureAction.OPEN_CAMERA),
            swipeRightAction = enumOrDefault(prefs[Keys.SWIPE_RIGHT], GestureAction.OPEN_DIALER),
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            retroSoundsEnabled = prefs[Keys.RETRO_SOUNDS] ?: true,
            litePerformanceMode = prefs[Keys.LITE_PERFORMANCE_MODE] ?: defaultLiteMode,
            weatherCity = prefs[Keys.WEATHER_CITY] ?: "LONDON",
            weatherLatitude = prefs[Keys.WEATHER_LAT] ?: 51.5072,
            weatherLongitude = prefs[Keys.WEATHER_LON] ?: -0.1276,
            weatherUseFahrenheit = prefs[Keys.WEATHER_FAHRENHEIT] ?: false,
            worldClockZoneId = prefs[Keys.WORLD_CLOCK_ZONE] ?: "America/New_York",
            worldClockCode = prefs[Keys.WORLD_CLOCK_CODE] ?: "NYC",
            habits = habits,
            countdownTitle = prefs[Keys.COUNTDOWN_TITLE] ?: "EXPLORE MOONMARK",
            countdownTargetIsoDate = prefs[Keys.COUNTDOWN_DATE] ?: LocalDate.now().plusDays(14).toString(),
            dailyStepGoal = (prefs[Keys.STEP_GOAL] ?: 8000).coerceIn(1000, 50000),
            focusMinutes = (prefs[Keys.FOCUS_MINUTES] ?: 25).coerceIn(5, 90),
            focusLockEnabled = prefs[Keys.FOCUS_LOCK] ?: true,
            hasSeededDefaults = prefs[Keys.HAS_SEEDED] ?: false,
            longestBreakMinutes = BreakTrackerLogic.effectiveTodayMinutes(
                storedDateIso = prefs[Keys.BREAK_STATS_DATE].orEmpty(),
                minutes = prefs[Keys.LONGEST_BREAK_MIN] ?: 0L,
                todayIso = LocalDate.now().toString()
            ),
            lastBreakMinutes = BreakTrackerLogic.effectiveTodayMinutes(
                storedDateIso = prefs[Keys.BREAK_STATS_DATE].orEmpty(),
                minutes = prefs[Keys.LAST_BREAK_MIN] ?: 0L,
                todayIso = LocalDate.now().toString()
            ),
            lastActiveTimestamp = prefs[Keys.LAST_ACTIVE_TS] ?: 0L,
            checklistItems = checklist,
            aiServices = AiQuotaCodec.decode(prefs[Keys.AI_SERVICES_RAW].orEmpty()),
            aiQuotaSyncUrl = prefs[Keys.AI_SYNC_URL].orEmpty(),
            wallpaperStyle = enumOrDefault(prefs[Keys.WALLPAPER_STYLE], WallpaperStyle.GLYPH_RINGS),
            homeBackdropMode = enumOrDefault(prefs[Keys.HOME_BACKDROP_MODE], HomeBackdropMode.CLASSIC_DOTS),
            wallpaperShowFrameMarks = prefs[Keys.WALLPAPER_FRAME_MARKS] ?: true,
            wallpaperInteractiveRipples = prefs[Keys.WALLPAPER_RIPPLES] ?: true,
            wallpaperAutoSyncStatic = prefs[Keys.WALLPAPER_AUTO_SYNC_STATIC] ?: false,
            keyboardDefaultLanguage = enumOrDefault(prefs[Keys.KB_DEFAULT_LANG], KeyboardLanguage.EN),
            keyboardShowNumberRow = prefs[Keys.KB_SHOW_NUMBER_ROW] ?: true,
            keyboardPersianDigits = prefs[Keys.KB_PERSIAN_DIGITS] ?: true,
            keyboardHeightPreset = enumOrDefault(prefs[Keys.KB_HEIGHT_PRESET], KeyboardHeightPreset.STANDARD),
            keyboardSoundEnabled = prefs[Keys.KB_SOUND_ENABLED] ?: true,
            keyboardHapticsEnabled = prefs[Keys.KB_HAPTICS_ENABLED] ?: true,
            keyboardShowDotBackdrop = prefs[Keys.KB_SHOW_DOT_BACKDROP] ?: true,
            keyboardAutoCapitalize = prefs[Keys.KB_AUTO_CAPITALIZE] ?: true,
            calendarDisplayMode = enumOrDefault(prefs[Keys.CALENDAR_DISPLAY_MODE], CalendarDisplayMode.GREGORIAN),
            systemThemeSyncEnabled = prefs[Keys.SYSTEM_THEME_SYNC] ?: false,
            systemDayThemeId = enumOrDefault(prefs[Keys.SYSTEM_DAY_THEME], LauncherThemeId.PAPER_EINK),
            systemNightThemeId = enumOrDefault(prefs[Keys.SYSTEM_NIGHT_THEME], LauncherThemeId.OBSIDIAN_DOT),
            preferNativeMonochromeIcons = prefs[Keys.PREFER_NATIVE_MONO] ?: true,
            dynamicIconsEnabled = prefs[Keys.DYNAMIC_ICONS_ENABLED] ?: true,
            selectedIconPackPackage = prefs[Keys.SELECTED_ICON_PACK].orEmpty(),
            bottomDockMode = enumOrDefault(prefs[Keys.BOTTOM_DOCK_MODE], BottomDockMode.CLASSIC_BAR),
            homePressAction = enumOrDefault(prefs[Keys.HOME_PRESS_ACTION], GestureAction.NONE),
            hostedWidgets = parsedHostedWidgets,
            pinnedShortcuts = PinnedShortcutCodec.decode(prefs[Keys.PINNED_SHORTCUTS_RAW].orEmpty()),
            recentAppKeys = recentApps,
            hasCompletedSetupWizard = prefs[Keys.SETUP_WIZARD_DONE] ?: hasSeeded,
            homeClockStyle = enumOrDefault(prefs[Keys.HOME_CLOCK_STYLE], HomeClockStyle.DIGITAL_MATRIX),
            lunarDialFaceMode = enumOrDefault(prefs[Keys.LUNAR_DIAL_FACE], LunarDialFaceMode.INSTRUMENT)
        )
    }

    suspend fun readCachedWeather(): WeatherSnapshot? {
        val prefs = context.launcherDataStore.data.first()
        val ts = prefs[Keys.WEATHER_CACHED_TS] ?: 0L
        if (ts <= 0L) return null
        return WeatherSnapshot(
            cityName = prefs[Keys.WEATHER_CITY] ?: "LONDON",
            tempCelsius = prefs[Keys.WEATHER_CACHED_TEMP] ?: 14.0,
            tempMaxCelsius = prefs[Keys.WEATHER_CACHED_MAX] ?: 17.0,
            tempMinCelsius = prefs[Keys.WEATHER_CACHED_MIN] ?: 9.0,
            humidityPercent = prefs[Keys.WEATHER_CACHED_HUMIDITY] ?: 60,
            weatherCode = prefs[Keys.WEATHER_CACHED_CODE] ?: 2,
            updatedAtMs = ts,
            isLoaded = true
        )
    }

    suspend fun saveCachedWeather(snapshot: WeatherSnapshot) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.WEATHER_CACHED_TEMP] = snapshot.tempCelsius
            prefs[Keys.WEATHER_CACHED_MAX] = snapshot.tempMaxCelsius
            prefs[Keys.WEATHER_CACHED_MIN] = snapshot.tempMinCelsius
            prefs[Keys.WEATHER_CACHED_HUMIDITY] = snapshot.humidityPercent
            prefs[Keys.WEATHER_CACHED_CODE] = snapshot.weatherCode
            prefs[Keys.WEATHER_CACHED_TS] = snapshot.updatedAtMs
        }
    }

    suspend fun setWeatherLocation(city: String, lat: Double, lon: Double) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.WEATHER_CITY] = city.trim().uppercase()
            prefs[Keys.WEATHER_LAT] = lat
            prefs[Keys.WEATHER_LON] = lon
            prefs[Keys.WEATHER_CACHED_TS] = 0L
        }
    }

    suspend fun setWorldClock(code: String, zoneId: String) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.WORLD_CLOCK_CODE] = code.uppercase()
            prefs[Keys.WORLD_CLOCK_ZONE] = zoneId
        }
    }

    suspend fun setCountdown(title: String, targetIsoDate: String) {
        val cleanTitle = title.trim().ifEmpty { "MILESTONE" }.uppercase()
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.COUNTDOWN_TITLE] = cleanTitle
            prefs[Keys.COUNTDOWN_DATE] = targetIsoDate
        }
    }

    suspend fun setStepGoal(goal: Int) {
        context.launcherDataStore.edit { it[Keys.STEP_GOAL] = goal.coerceIn(1000, 50000) }
    }

    suspend fun readOrUpdateStepBaseline(todayIso: String, rawSensorSteps: Int): Int {
        var baseline = rawSensorSteps
        context.launcherDataStore.edit { prefs ->
            val savedDay = prefs[Keys.STEP_BASELINE_DAY]
            val savedVal = prefs[Keys.STEP_BASELINE_VALUE]
            if (savedDay == todayIso && savedVal != null && rawSensorSteps >= savedVal) {
                baseline = savedVal
            } else {
                prefs[Keys.STEP_BASELINE_DAY] = todayIso
                prefs[Keys.STEP_BASELINE_VALUE] = rawSensorSteps
                baseline = rawSensorSteps
            }
        }
        return baseline
    }

    suspend fun setFocusMinutes(minutes: Int) {
        context.launcherDataStore.edit { it[Keys.FOCUS_MINUTES] = minutes.coerceIn(5, 90) }
    }

    suspend fun toggleWidgetEnabled(widget: HomeWidgetType) {
        context.launcherDataStore.edit { prefs ->
            val current = readEnabledWidgets(prefs).toMutableList()
            if (widget in current) {
                if (current.size > 1) current.remove(widget)
            } else {
                current.add(widget)
            }
            prefs[Keys.ENABLED_WIDGETS] = current.joinToString(",") { it.name }
        }
    }

    suspend fun moveWidget(widget: HomeWidgetType, delta: Int) {
        context.launcherDataStore.edit { prefs ->
            val current = readEnabledWidgets(prefs).toMutableList()
            val idx = current.indexOf(widget)
            if (idx < 0) return@edit
            val target = (idx + delta).coerceIn(0, current.lastIndex)
            if (target == idx) return@edit
            current.removeAt(idx)
            current.add(target, widget)
            prefs[Keys.ENABLED_WIDGETS] = current.joinToString(",") { it.name }
        }
    }

    // --- Habits CRUD ---

    suspend fun addHabit(title: String) {
        val clean = title.trim().uppercase()
        if (clean.isEmpty()) return
        context.launcherDataStore.edit { prefs ->
            val current = readHabits(prefs).toMutableList()
            current.add(
                0,
                HabitItem(
                    id = UUID.randomUUID().toString(),
                    title = clean,
                    completedDates = emptySet(),
                    createdAt = System.currentTimeMillis()
                )
            )
            prefs[Keys.HABITS_RAW] = HabitCodec.encode(current.take(10))
            prefs[Keys.HABITS_INITIALIZED] = true
        }
    }

    suspend fun toggleHabitToday(id: String, today: LocalDate = LocalDate.now()) {
        context.launcherDataStore.edit { prefs ->
            val updated = readHabits(prefs).map { item ->
                if (item.id == id) HabitLogic.toggleDate(item, today) else item
            }
            prefs[Keys.HABITS_RAW] = HabitCodec.encode(updated)
            prefs[Keys.HABITS_INITIALIZED] = true
        }
    }

    suspend fun removeHabit(id: String) {
        context.launcherDataStore.edit { prefs ->
            val updated = readHabits(prefs).filterNot { it.id == id }
            prefs[Keys.HABITS_RAW] = HabitCodec.encode(updated)
            prefs[Keys.HABITS_INITIALIZED] = true
        }
    }

    // --- Core Settings ---

    suspend fun setTheme(themeId: LauncherThemeId) {
        context.launcherDataStore.edit { it[Keys.THEME_ID] = themeId.name }
    }

    suspend fun setDisplayFont(choice: PixelFontChoice) {
        context.launcherDataStore.edit { it[Keys.DISPLAY_FONT] = choice.name }
    }

    suspend fun setBodyFont(choice: PixelFontChoice) {
        context.launcherDataStore.edit { it[Keys.BODY_FONT] = choice.name }
    }

    suspend fun setIconStyle(style: LauncherIconStyle) {
        context.launcherDataStore.edit { it[Keys.ICON_STYLE] = style.name }
    }

    suspend fun setHomeLayoutMode(mode: HomeLayoutMode) {
        context.launcherDataStore.edit { it[Keys.HOME_LAYOUT] = mode.name }
    }

    suspend fun toggleHomeLayoutMode() {
        context.launcherDataStore.edit { prefs ->
            val current = enumOrDefault(prefs[Keys.HOME_LAYOUT], HomeLayoutMode.ESSENTIALS_GRID)
            val next = if (current == HomeLayoutMode.ESSENTIALS_GRID) {
                HomeLayoutMode.ESSENTIALS_LIST
            } else {
                HomeLayoutMode.ESSENTIALS_GRID
            }
            prefs[Keys.HOME_LAYOUT] = next.name
        }
    }

    suspend fun seedDefaultsIfNeeded(defaultPinned: List<String>) {
        context.launcherDataStore.edit { prefs ->
            if (prefs[Keys.HAS_SEEDED] == true) return@edit
            prefs[Keys.PINNED_ORDERED] = defaultPinned
                .take(LauncherSettings.MAX_PINNED_WITH_WIDGETS)
                .joinToString("\n")
            prefs[Keys.HAS_SEEDED] = true
        }
    }

    suspend fun togglePinned(componentKey: String) {
        context.launcherDataStore.edit { prefs ->
            val showBay = prefs[Keys.SHOW_WIDGET_BAY] ?: true
            val maxCap = if (showBay) {
                LauncherSettings.MAX_PINNED_WITH_WIDGETS
            } else {
                LauncherSettings.MAX_PINNED_NO_WIDGETS
            }
            val list = prefs[Keys.PINNED_ORDERED]
                .orEmpty()
                .split("\n")
                .filter { it.isNotBlank() }
                .toMutableList()

            if (componentKey in list) {
                list.remove(componentKey)
            } else if (list.size < maxCap) {
                list.add(componentKey)
            }
            prefs[Keys.PINNED_ORDERED] = list.joinToString("\n")
        }
    }

    suspend fun movePinnedApp(componentKey: String, delta: Int) {
        context.launcherDataStore.edit { prefs ->
            val list = prefs[Keys.PINNED_ORDERED]
                .orEmpty()
                .split("\n")
                .filter { it.isNotBlank() }
            val reordered = EssentialsOrderLogic.moveItem(list, componentKey, delta)
            prefs[Keys.PINNED_ORDERED] = reordered.joinToString("\n")
        }
    }

    // --- Smart Folders CRUD ---

    suspend fun createFolder(
        title: String,
        glyph: FolderGlyph = FolderGlyph.GRID,
        initialKeys: List<String> = emptyList(),
        isEnlarged: Boolean = true
    ): HomeFolder? {
        val clean = title.trim().ifEmpty { "FOLDER" }.uppercase()
        var created: HomeFolder? = null
        context.launcherDataStore.edit { prefs ->
            val current = HomeFolderCodec.decode(prefs[Keys.FOLDERS_RAW].orEmpty()).toMutableList()
            if (current.size >= LauncherSettings.MAX_FOLDERS) return@edit
            val folder = HomeFolder(
                id = UUID.randomUUID().toString(),
                title = clean,
                glyph = glyph,
                componentKeys = initialKeys.distinct(),
                isEnlarged = isEnlarged
            )
            current.add(folder)
            prefs[Keys.FOLDERS_RAW] = HomeFolderCodec.encode(current)
            created = folder
        }
        return created
    }

    suspend fun updateFolder(folder: HomeFolder) {
        context.launcherDataStore.edit { prefs ->
            val current = HomeFolderCodec.decode(prefs[Keys.FOLDERS_RAW].orEmpty())
            val updated = current.map { if (it.id == folder.id) folder else it }
            prefs[Keys.FOLDERS_RAW] = HomeFolderCodec.encode(updated)
        }
    }

    suspend fun toggleAppInFolder(folderId: String, componentKey: String) {
        context.launcherDataStore.edit { prefs ->
            val current = HomeFolderCodec.decode(prefs[Keys.FOLDERS_RAW].orEmpty())
            val updated = current.map { folder ->
                if (folder.id != folderId) {
                    folder
                } else {
                    val keys = folder.componentKeys.toMutableList()
                    if (componentKey in keys) keys.remove(componentKey) else keys.add(componentKey)
                    folder.copy(componentKeys = keys)
                }
            }
            prefs[Keys.FOLDERS_RAW] = HomeFolderCodec.encode(updated)
        }
    }

    suspend fun deleteFolder(folderId: String) {
        context.launcherDataStore.edit { prefs ->
            val current = HomeFolderCodec.decode(prefs[Keys.FOLDERS_RAW].orEmpty())
            prefs[Keys.FOLDERS_RAW] = HomeFolderCodec.encode(current.filterNot { it.id == folderId })
        }
    }

    // --- App Display Aliases ---

    suspend fun setAppAlias(componentKey: String, alias: String) {
        context.launcherDataStore.edit { prefs ->
            val current = AppAliasCodec.decode(prefs[Keys.APP_ALIASES_RAW].orEmpty()).toMutableMap()
            val clean = alias.trim()
            if (clean.isEmpty()) {
                current.remove(componentKey)
            } else {
                current[componentKey] = clean
            }
            prefs[Keys.APP_ALIASES_RAW] = AppAliasCodec.encode(current)
        }
    }

    // --- Private Vault, Detox Stats & Scheduled Profiles ---

    suspend fun setVaulted(componentKey: String, vaulted: Boolean) {
        val pkgName = componentKey.substringBefore('/')
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.VAULTED_SET].orEmpty().toMutableSet()
            if (vaulted) {
                current.add(componentKey)
                // Remove from pinned essentials, folders, pinned shortcuts, and recents so vaulted apps leave zero trace
                val pinned = prefs[Keys.PINNED_ORDERED]
                    .orEmpty()
                    .split("\n")
                    .filter { it.isNotBlank() && it != componentKey }
                prefs[Keys.PINNED_ORDERED] = pinned.joinToString("\n")
                val cleanedFolders = HomeFolderCodec.decode(prefs[Keys.FOLDERS_RAW].orEmpty())
                    .map { f -> f.copy(componentKeys = f.componentKeys.filterNot { it == componentKey }) }
                prefs[Keys.FOLDERS_RAW] = HomeFolderCodec.encode(cleanedFolders)
                val cleanedShortcuts = PinnedShortcutCodec.decode(prefs[Keys.PINNED_SHORTCUTS_RAW].orEmpty())
                    .filterNot { it.packageName == pkgName }
                prefs[Keys.PINNED_SHORTCUTS_RAW] = PinnedShortcutCodec.encode(cleanedShortcuts)
                val cleanedRecents = prefs[Keys.RECENT_APPS_RAW]
                    .orEmpty()
                    .split("\n")
                    .filter { it.isNotBlank() && it != componentKey }
                prefs[Keys.RECENT_APPS_RAW] = cleanedRecents.joinToString("\n")
            } else {
                current.remove(componentKey)
            }
            prefs[Keys.VAULTED_SET] = current
        }
    }

    suspend fun setVaultPin(pin: String) {
        val clean = pin.filter { it in '0'..'9' }.take(4)
        if (!VaultPinSecurity.isValidPinFormat(clean)) return
        val hashed = withContext(Dispatchers.Default) { VaultPinSecurity.hashPin(clean) }
        context.launcherDataStore.edit { it[Keys.VAULT_PIN] = hashed }
    }

    suspend fun migrateLegacyVaultPinIfNeeded(plaintextPin: String) {
        if (!VaultPinSecurity.isValidPinFormat(plaintextPin)) return
        val hashed = withContext(Dispatchers.Default) { VaultPinSecurity.hashPin(plaintextPin) }
        context.launcherDataStore.edit { prefs ->
            val existing = prefs[Keys.VAULT_PIN].orEmpty()
            if (VaultPinSecurity.isLegacyPlaintext(existing) && VaultPinSecurity.verifyPin(plaintextPin, existing)) {
                prefs[Keys.VAULT_PIN] = hashed
            }
        }
    }

    suspend fun recordImpulseResisted(today: LocalDate = LocalDate.now()) {
        context.launcherDataStore.edit { prefs ->
            val update = DetoxStatsLogic.recordResisted(
                storedDateIso = prefs[Keys.DETOX_STATS_DATE].orEmpty(),
                resistedToday = prefs[Keys.RESISTED_TODAY] ?: 0,
                unlocksToday = prefs[Keys.UNLOCKS_TODAY] ?: 0,
                totalResisted = prefs[Keys.TOTAL_RESISTED] ?: 0,
                today = today
            )
            prefs[Keys.DETOX_STATS_DATE] = update.statsDateIso
            prefs[Keys.RESISTED_TODAY] = update.resistedToday
            prefs[Keys.UNLOCKS_TODAY] = update.unlocksToday
            prefs[Keys.TOTAL_RESISTED] = update.totalResisted
        }
    }

    suspend fun recordFrictionUnlock(today: LocalDate = LocalDate.now()) {
        context.launcherDataStore.edit { prefs ->
            val update = DetoxStatsLogic.recordUnlock(
                storedDateIso = prefs[Keys.DETOX_STATS_DATE].orEmpty(),
                resistedToday = prefs[Keys.RESISTED_TODAY] ?: 0,
                unlocksToday = prefs[Keys.UNLOCKS_TODAY] ?: 0,
                totalResisted = prefs[Keys.TOTAL_RESISTED] ?: 0,
                today = today
            )
            prefs[Keys.DETOX_STATS_DATE] = update.statsDateIso
            prefs[Keys.RESISTED_TODAY] = update.resistedToday
            prefs[Keys.UNLOCKS_TODAY] = update.unlocksToday
            prefs[Keys.TOTAL_RESISTED] = update.totalResisted
        }
    }

    suspend fun setDefaultBudgetMinutes(minutes: Int) {
        context.launcherDataStore.edit { it[Keys.DEFAULT_BUDGET_MIN] = minutes }
    }

    suspend fun updateWorkProfile(
        enabled: Boolean? = null,
        startMinute: Int? = null,
        endMinute: Int? = null,
        themeId: LauncherThemeId? = null
    ) {
        context.launcherDataStore.edit { prefs ->
            enabled?.let { prefs[Keys.WORK_PROFILE_ENABLED] = it }
            startMinute?.let { prefs[Keys.WORK_START_MIN] = it.coerceIn(0, 1439) }
            endMinute?.let { prefs[Keys.WORK_END_MIN] = it.coerceIn(0, 1439) }
            themeId?.let { prefs[Keys.WORK_THEME] = it.name }
        }
    }

    suspend fun updateNightDetoxProfile(
        enabled: Boolean? = null,
        startMinute: Int? = null,
        endMinute: Int? = null,
        themeId: LauncherThemeId? = null
    ) {
        context.launcherDataStore.edit { prefs ->
            enabled?.let { prefs[Keys.NIGHT_DETOX_ENABLED] = it }
            startMinute?.let { prefs[Keys.NIGHT_START_MIN] = it.coerceIn(0, 1439) }
            endMinute?.let { prefs[Keys.NIGHT_END_MIN] = it.coerceIn(0, 1439) }
            themeId?.let { prefs[Keys.NIGHT_THEME] = it.name }
        }
    }

    // --- Phase 4: Display Calibration, Custom Pixel Glyphs & JSON Backup Restore ---

    suspend fun setPixelIconGridSize(size: Int) {
        context.launcherDataStore.edit { it[Keys.PIXEL_GRID_SIZE] = size.coerceIn(12, 24) }
    }

    suspend fun setEssentialsColumns(cols: Int) {
        context.launcherDataStore.edit { it[Keys.ESSENTIALS_COLUMNS] = cols.coerceIn(3, 5) }
    }

    suspend fun setDisplayContrast(preset: DisplayContrastPreset) {
        context.launcherDataStore.edit { it[Keys.DISPLAY_CONTRAST] = preset.name }
    }

    suspend fun setDotGridDensity(density: DotGridDensity) {
        context.launcherDataStore.edit { it[Keys.DOT_GRID_DENSITY] = density.name }
    }

    suspend fun setCustomAppGlyph(componentKey: String, glyphName: String) {
        context.launcherDataStore.edit { prefs ->
            val current = AppAliasCodec.decode(prefs[Keys.CUSTOM_APP_GLYPHS].orEmpty()).toMutableMap()
            if (glyphName.isBlank()) {
                current.remove(componentKey)
            } else {
                current[componentKey] = glyphName
            }
            prefs[Keys.CUSTOM_APP_GLYPHS] = AppAliasCodec.encode(current)
        }
    }

    suspend fun applyRestoredSettings(restored: LauncherSettings) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.THEME_ID] = restored.themeId.name
            prefs[Keys.DISPLAY_FONT] = restored.displayFont.name
            prefs[Keys.BODY_FONT] = restored.bodyFont.name
            prefs[Keys.ICON_STYLE] = restored.iconStyle.name
            prefs[Keys.PIXEL_GRID_SIZE] = restored.pixelIconGridSize
            prefs[Keys.ESSENTIALS_COLUMNS] = restored.essentialsColumns
            prefs[Keys.DISPLAY_CONTRAST] = restored.displayContrast.name
            prefs[Keys.DOT_GRID_DENSITY] = restored.dotGridDensity.name
            prefs[Keys.HOME_LAYOUT] = restored.homeLayoutMode.name
            prefs[Keys.PINNED_ORDERED] = restored.pinnedComponents.joinToString("\n")
            prefs[Keys.GUARDED_SET] = restored.guardedComponents
            prefs[Keys.HIDDEN_SET] = restored.hiddenComponents
            prefs[Keys.FOLDERS_RAW] = HomeFolderCodec.encode(restored.folders)
            prefs[Keys.APP_ALIASES_RAW] = AppAliasCodec.encode(restored.appAliases)
            prefs[Keys.CUSTOM_APP_GLYPHS] = AppAliasCodec.encode(restored.customAppGlyphs)
            prefs[Keys.SHOW_NOTIF_DOTS] = restored.showNotificationDots
            prefs[Keys.FRICTION_MODE] = restored.frictionMode.name
            prefs[Keys.FRICTION_LENGTH] = restored.frictionCodeLength
            prefs[Keys.FRICTION_COOLDOWN] = restored.frictionCooldownSeconds
            prefs[Keys.INTENT_BUDGET_ENABLED] = restored.intentBudgetEnabled
            prefs[Keys.DEFAULT_BUDGET_MIN] = restored.defaultBudgetMinutes
            prefs[Keys.WORK_PROFILE_ENABLED] = restored.workProfileEnabled
            prefs[Keys.WORK_START_MIN] = restored.workStartMinute
            prefs[Keys.WORK_END_MIN] = restored.workEndMinute
            prefs[Keys.WORK_THEME] = restored.workThemeId.name
            prefs[Keys.NIGHT_DETOX_ENABLED] = restored.nightDetoxEnabled
            prefs[Keys.NIGHT_START_MIN] = restored.nightDetoxStartMinute
            prefs[Keys.NIGHT_END_MIN] = restored.nightDetoxEndMinute
            prefs[Keys.NIGHT_THEME] = restored.nightDetoxThemeId.name
            prefs[Keys.USE_24H] = restored.use24HourClock
            prefs[Keys.SHOW_CLOCK] = restored.showClockWidget
            prefs[Keys.SHOW_TELEMETRY] = restored.showTelemetryWidget
            prefs[Keys.SHOW_WIDGET_BAY] = restored.showWidgetBay
            prefs[Keys.ENABLED_WIDGETS] = restored.enabledWidgets.joinToString(",") { it.name }
            prefs[Keys.SHOW_GRID_OVERLAY] = restored.showPixelGridOverlay
            prefs[Keys.AUTO_FOCUS_SEARCH] = restored.autoFocusSearchInDrawer
            prefs[Keys.AUTO_LAUNCH_SINGLE] = restored.autoLaunchSingleMatch
            prefs[Keys.SWIPE_DOWN] = restored.swipeDownAction.name
            prefs[Keys.DOUBLE_TAP] = restored.doubleTapAction.name
            prefs[Keys.SWIPE_LEFT] = restored.swipeLeftAction.name
            prefs[Keys.SWIPE_RIGHT] = restored.swipeRightAction.name
            prefs[Keys.HAPTICS] = restored.hapticsEnabled
            prefs[Keys.RETRO_SOUNDS] = restored.retroSoundsEnabled
            prefs[Keys.LITE_PERFORMANCE_MODE] = restored.litePerformanceMode
            prefs[Keys.WEATHER_CITY] = restored.weatherCity
            prefs[Keys.WEATHER_LAT] = restored.weatherLatitude
            prefs[Keys.WEATHER_LON] = restored.weatherLongitude
            prefs[Keys.WEATHER_FAHRENHEIT] = restored.weatherUseFahrenheit
            prefs[Keys.WORLD_CLOCK_ZONE] = restored.worldClockZoneId
            prefs[Keys.WORLD_CLOCK_CODE] = restored.worldClockCode
            prefs[Keys.HABITS_RAW] = HabitCodec.encode(restored.habits)
            prefs[Keys.HABITS_INITIALIZED] = true
            prefs[Keys.COUNTDOWN_TITLE] = restored.countdownTitle
            prefs[Keys.COUNTDOWN_DATE] = restored.countdownTargetIsoDate
            prefs[Keys.STEP_GOAL] = restored.dailyStepGoal
            prefs[Keys.FOCUS_MINUTES] = restored.focusMinutes
            prefs[Keys.FOCUS_LOCK] = restored.focusLockEnabled
            prefs[Keys.CHECKLIST_RAW] = ChecklistCodec.encode(restored.checklistItems)
            prefs[Keys.CHECKLIST_INITIALIZED] = true
            prefs[Keys.AI_SERVICES_RAW] = AiQuotaCodec.encode(restored.aiServices)
            prefs[Keys.AI_SYNC_URL] = restored.aiQuotaSyncUrl
            prefs[Keys.WALLPAPER_STYLE] = restored.wallpaperStyle.name
            prefs[Keys.HOME_BACKDROP_MODE] = restored.homeBackdropMode.name
            prefs[Keys.WALLPAPER_FRAME_MARKS] = restored.wallpaperShowFrameMarks
            prefs[Keys.WALLPAPER_RIPPLES] = restored.wallpaperInteractiveRipples
            prefs[Keys.WALLPAPER_AUTO_SYNC_STATIC] = restored.wallpaperAutoSyncStatic
            prefs[Keys.KB_DEFAULT_LANG] = restored.keyboardDefaultLanguage.name
            prefs[Keys.KB_SHOW_NUMBER_ROW] = restored.keyboardShowNumberRow
            prefs[Keys.KB_PERSIAN_DIGITS] = restored.keyboardPersianDigits
            prefs[Keys.KB_HEIGHT_PRESET] = restored.keyboardHeightPreset.name
            prefs[Keys.KB_SOUND_ENABLED] = restored.keyboardSoundEnabled
            prefs[Keys.KB_HAPTICS_ENABLED] = restored.keyboardHapticsEnabled
            prefs[Keys.KB_SHOW_DOT_BACKDROP] = restored.keyboardShowDotBackdrop
            prefs[Keys.KB_AUTO_CAPITALIZE] = restored.keyboardAutoCapitalize
            prefs[Keys.CALENDAR_DISPLAY_MODE] = restored.calendarDisplayMode.name
            prefs[Keys.SYSTEM_THEME_SYNC] = restored.systemThemeSyncEnabled
            prefs[Keys.SYSTEM_DAY_THEME] = restored.systemDayThemeId.name
            prefs[Keys.SYSTEM_NIGHT_THEME] = restored.systemNightThemeId.name
            prefs[Keys.PREFER_NATIVE_MONO] = restored.preferNativeMonochromeIcons
            prefs[Keys.DYNAMIC_ICONS_ENABLED] = restored.dynamicIconsEnabled
            prefs[Keys.SELECTED_ICON_PACK] = restored.selectedIconPackPackage
            prefs[Keys.BOTTOM_DOCK_MODE] = restored.bottomDockMode.name
            prefs[Keys.HOME_PRESS_ACTION] = restored.homePressAction.name
            prefs[Keys.PINNED_SHORTCUTS_RAW] = PinnedShortcutCodec.encode(restored.pinnedShortcuts)
            prefs[Keys.HOME_CLOCK_STYLE] = restored.homeClockStyle.name
            prefs[Keys.LUNAR_DIAL_FACE] = restored.lunarDialFaceMode.name
            prefs[Keys.WEATHER_CACHED_TS] = 0L
            prefs[Keys.SETUP_WIZARD_DONE] = true
            prefs[Keys.HAS_SEEDED] = true
        }
    }

    suspend fun toggleGuarded(componentKey: String) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.GUARDED_SET].orEmpty().toMutableSet()
            if (!current.add(componentKey)) {
                current.remove(componentKey)
            }
            prefs[Keys.GUARDED_SET] = current
        }
    }

    suspend fun setHidden(componentKey: String, hidden: Boolean) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_SET].orEmpty().toMutableSet()
            if (hidden) {
                current.add(componentKey)
                val pinned = prefs[Keys.PINNED_ORDERED]
                    .orEmpty()
                    .split("\n")
                    .filter { it.isNotBlank() && it != componentKey }
                prefs[Keys.PINNED_ORDERED] = pinned.joinToString("\n")
                val cleanedFolders = HomeFolderCodec.decode(prefs[Keys.FOLDERS_RAW].orEmpty())
                    .map { f -> f.copy(componentKeys = f.componentKeys.filterNot { it == componentKey }) }
                prefs[Keys.FOLDERS_RAW] = HomeFolderCodec.encode(cleanedFolders)
            } else {
                current.remove(componentKey)
            }
            prefs[Keys.HIDDEN_SET] = current
        }
    }

    suspend fun setFrictionMode(mode: FrictionMode) {
        context.launcherDataStore.edit { it[Keys.FRICTION_MODE] = mode.name }
    }

    suspend fun setFrictionCodeLength(length: Int) {
        context.launcherDataStore.edit { it[Keys.FRICTION_LENGTH] = length.coerceIn(4, 8) }
    }

    suspend fun setFrictionCooldownSeconds(seconds: Int) {
        context.launcherDataStore.edit { it[Keys.FRICTION_COOLDOWN] = seconds.coerceIn(0, 10) }
    }

    suspend fun updateBooleanSetting(
        use24HourClock: Boolean? = null,
        showClockWidget: Boolean? = null,
        showTelemetryWidget: Boolean? = null,
        showWidgetBay: Boolean? = null,
        showPixelGridOverlay: Boolean? = null,
        autoFocusSearchInDrawer: Boolean? = null,
        autoLaunchSingleMatch: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        retroSoundsEnabled: Boolean? = null,
        weatherUseFahrenheit: Boolean? = null,
        focusLockEnabled: Boolean? = null,
        showNotificationDots: Boolean? = null,
        intentBudgetEnabled: Boolean? = null,
        litePerformanceMode: Boolean? = null
    ) {
        context.launcherDataStore.edit { prefs ->
            use24HourClock?.let { prefs[Keys.USE_24H] = it }
            showClockWidget?.let { prefs[Keys.SHOW_CLOCK] = it }
            showTelemetryWidget?.let { prefs[Keys.SHOW_TELEMETRY] = it }
            showWidgetBay?.let { prefs[Keys.SHOW_WIDGET_BAY] = it }
            showPixelGridOverlay?.let { prefs[Keys.SHOW_GRID_OVERLAY] = it }
            autoFocusSearchInDrawer?.let { prefs[Keys.AUTO_FOCUS_SEARCH] = it }
            autoLaunchSingleMatch?.let { prefs[Keys.AUTO_LAUNCH_SINGLE] = it }
            hapticsEnabled?.let { prefs[Keys.HAPTICS] = it }
            retroSoundsEnabled?.let { prefs[Keys.RETRO_SOUNDS] = it }
            weatherUseFahrenheit?.let { prefs[Keys.WEATHER_FAHRENHEIT] = it }
            focusLockEnabled?.let { prefs[Keys.FOCUS_LOCK] = it }
            showNotificationDots?.let { prefs[Keys.SHOW_NOTIF_DOTS] = it }
            intentBudgetEnabled?.let { prefs[Keys.INTENT_BUDGET_ENABLED] = it }
            litePerformanceMode?.let { prefs[Keys.LITE_PERFORMANCE_MODE] = it }
        }
    }

    suspend fun updateGesture(
        swipeDown: GestureAction? = null,
        doubleTap: GestureAction? = null,
        swipeLeft: GestureAction? = null,
        swipeRight: GestureAction? = null
    ) {
        context.launcherDataStore.edit { prefs ->
            swipeDown?.let { prefs[Keys.SWIPE_DOWN] = it.name }
            doubleTap?.let { prefs[Keys.DOUBLE_TAP] = it.name }
            swipeLeft?.let { prefs[Keys.SWIPE_LEFT] = it.name }
            swipeRight?.let { prefs[Keys.SWIPE_RIGHT] = it.name }
        }
    }

    suspend fun addChecklistItem(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        context.launcherDataStore.edit { prefs ->
            val current = readChecklist(prefs).toMutableList()
            current.add(
                0,
                ChecklistItem(
                    id = UUID.randomUUID().toString(),
                    text = clean,
                    completed = false,
                    createdAt = System.currentTimeMillis()
                )
            )
            prefs[Keys.CHECKLIST_RAW] = ChecklistCodec.encode(current.take(25))
            prefs[Keys.CHECKLIST_INITIALIZED] = true
        }
    }

    suspend fun toggleChecklistItem(id: String) {
        context.launcherDataStore.edit { prefs ->
            val updated = readChecklist(prefs).map { item ->
                if (item.id == id) item.copy(completed = !item.completed) else item
            }
            prefs[Keys.CHECKLIST_RAW] = ChecklistCodec.encode(updated)
            prefs[Keys.CHECKLIST_INITIALIZED] = true
        }
    }

    suspend fun removeChecklistItem(id: String) {
        context.launcherDataStore.edit { prefs ->
            val updated = readChecklist(prefs).filterNot { it.id == id }
            prefs[Keys.CHECKLIST_RAW] = ChecklistCodec.encode(updated)
            prefs[Keys.CHECKLIST_INITIALIZED] = true
        }
    }

    suspend fun clearCompletedChecklistItems() {
        context.launcherDataStore.edit { prefs ->
            val updated = readChecklist(prefs).filterNot { it.completed }
            prefs[Keys.CHECKLIST_RAW] = ChecklistCodec.encode(updated)
            prefs[Keys.CHECKLIST_INITIALIZED] = true
        }
    }

    suspend fun recordScreenOff(nowMs: Long) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.SCREEN_OFF_TS] = nowMs
        }
    }

    suspend fun recordScreenUnlock(nowMs: Long, today: LocalDate = LocalDate.now()) {
        val currentPrefs = context.launcherDataStore.data.first()
        val screenOffTs = currentPrefs[Keys.SCREEN_OFF_TS] ?: 0L
        if (screenOffTs <= 0L) return
        context.launcherDataStore.edit { prefs ->
            val offTs = prefs[Keys.SCREEN_OFF_TS] ?: 0L
            if (offTs <= 0L) return@edit
            val update = BreakTrackerLogic.recordReturn(
                previousTimestampMs = offTs,
                nowMs = nowMs,
                previousLongestMinutes = prefs[Keys.LONGEST_BREAK_MIN] ?: 0L,
                previousLastMinutes = prefs[Keys.LAST_BREAK_MIN] ?: 0L,
                storedDateIso = prefs[Keys.BREAK_STATS_DATE].orEmpty(),
                todayIso = today.toString()
            )
            prefs[Keys.LAST_BREAK_MIN] = update.lastBreakMinutes
            prefs[Keys.LONGEST_BREAK_MIN] = update.longestBreakMinutes
            prefs[Keys.BREAK_STATS_DATE] = update.statsDateIso
            prefs[Keys.SCREEN_OFF_TS] = 0L
        }
    }

    suspend fun updateAiService(updated: AiServiceConfig) {
        context.launcherDataStore.edit { prefs ->
            val current = AiQuotaCodec.decode(prefs[Keys.AI_SERVICES_RAW].orEmpty())
            val next = current.map { if (it.provider == updated.provider) updated else it }
            prefs[Keys.AI_SERVICES_RAW] = AiQuotaCodec.encode(next)
        }
    }

    suspend fun setAiServiceManualQuota(
        provider: AiProviderId,
        remainingPercent: Int?,
        resetAtMs: Long
    ) {
        context.launcherDataStore.edit { prefs ->
            val current = AiQuotaCodec.decode(prefs[Keys.AI_SERVICES_RAW].orEmpty())
            val next = current.map { cfg ->
                if (cfg.provider == provider) {
                    cfg.copy(
                        manualRemainingPercent = remainingPercent?.coerceIn(0, 100),
                        windowResetAtMs = resetAtMs
                    )
                } else {
                    cfg
                }
            }
            prefs[Keys.AI_SERVICES_RAW] = AiQuotaCodec.encode(next)
        }
    }

    suspend fun ensureAiQuotaWidgetMigrated() {
        context.launcherDataStore.edit { prefs ->
            if (prefs[Keys.AI_WIDGET_MIGRATED] == true) return@edit
            val raw = prefs[Keys.ENABLED_WIDGETS]
            if (!raw.isNullOrBlank()) {
                val parsed = raw.split(",").mapNotNull { token ->
                    runCatching { HomeWidgetType.valueOf(token) }.getOrNull()
                }.toMutableList()
                if (HomeWidgetType.AI_QUOTA !in parsed) {
                    val insertAt = if (parsed.isNotEmpty()) 1 else 0
                    parsed.add(insertAt, HomeWidgetType.AI_QUOTA)
                    prefs[Keys.ENABLED_WIDGETS] = parsed.joinToString(",") { it.name }
                }
            }
            prefs[Keys.AI_WIDGET_MIGRATED] = true
        }
    }

    suspend fun setAiQuotaSyncUrl(url: String) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.AI_SYNC_URL] = url.trim()
        }
    }

    // --- Wallpaper Studio & Moonmark System Keyboard ---

    suspend fun setWallpaperStyle(style: WallpaperStyle) {
        context.launcherDataStore.edit { it[Keys.WALLPAPER_STYLE] = style.name }
    }

    suspend fun setHomeBackdropMode(mode: HomeBackdropMode) {
        context.launcherDataStore.edit { it[Keys.HOME_BACKDROP_MODE] = mode.name }
    }

    suspend fun updateWallpaperFlags(
        showFrameMarks: Boolean? = null,
        interactiveRipples: Boolean? = null,
        autoSyncStatic: Boolean? = null
    ) {
        context.launcherDataStore.edit { prefs ->
            showFrameMarks?.let { prefs[Keys.WALLPAPER_FRAME_MARKS] = it }
            interactiveRipples?.let { prefs[Keys.WALLPAPER_RIPPLES] = it }
            autoSyncStatic?.let { prefs[Keys.WALLPAPER_AUTO_SYNC_STATIC] = it }
        }
    }

    suspend fun setKeyboardDefaultLanguage(lang: KeyboardLanguage) {
        context.launcherDataStore.edit { it[Keys.KB_DEFAULT_LANG] = lang.name }
    }

    suspend fun setKeyboardHeightPreset(preset: KeyboardHeightPreset) {
        context.launcherDataStore.edit { it[Keys.KB_HEIGHT_PRESET] = preset.name }
    }

    suspend fun updateKeyboardFlags(
        showNumberRow: Boolean? = null,
        persianDigits: Boolean? = null,
        soundEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        showDotBackdrop: Boolean? = null,
        autoCapitalize: Boolean? = null
    ) {
        context.launcherDataStore.edit { prefs ->
            showNumberRow?.let { prefs[Keys.KB_SHOW_NUMBER_ROW] = it }
            persianDigits?.let { prefs[Keys.KB_PERSIAN_DIGITS] = it }
            soundEnabled?.let { prefs[Keys.KB_SOUND_ENABLED] = it }
            hapticsEnabled?.let { prefs[Keys.KB_HAPTICS_ENABLED] = it }
            showDotBackdrop?.let { prefs[Keys.KB_SHOW_DOT_BACKDROP] = it }
            autoCapitalize?.let { prefs[Keys.KB_AUTO_CAPITALIZE] = it }
        }
    }

    // --- Pro Launcher Features ---

    suspend fun setCalendarDisplayMode(mode: CalendarDisplayMode) {
        context.launcherDataStore.edit { it[Keys.CALENDAR_DISPLAY_MODE] = mode.name }
    }

    suspend fun updateSystemThemeSync(
        enabled: Boolean? = null,
        dayTheme: LauncherThemeId? = null,
        nightTheme: LauncherThemeId? = null
    ) {
        context.launcherDataStore.edit { prefs ->
            enabled?.let { prefs[Keys.SYSTEM_THEME_SYNC] = it }
            dayTheme?.let { prefs[Keys.SYSTEM_DAY_THEME] = it.name }
            nightTheme?.let { prefs[Keys.SYSTEM_NIGHT_THEME] = it.name }
        }
    }

    suspend fun updateIconEnhancements(
        preferNativeMonochrome: Boolean? = null,
        dynamicIconsEnabled: Boolean? = null,
        selectedIconPackPackage: String? = null
    ) {
        context.launcherDataStore.edit { prefs ->
            preferNativeMonochrome?.let { prefs[Keys.PREFER_NATIVE_MONO] = it }
            dynamicIconsEnabled?.let { prefs[Keys.DYNAMIC_ICONS_ENABLED] = it }
            selectedIconPackPackage?.let { prefs[Keys.SELECTED_ICON_PACK] = it.trim() }
        }
    }

    suspend fun setBottomDockMode(mode: BottomDockMode) {
        context.launcherDataStore.edit { it[Keys.BOTTOM_DOCK_MODE] = mode.name }
    }

    suspend fun setHomePressAction(action: GestureAction) {
        context.launcherDataStore.edit { it[Keys.HOME_PRESS_ACTION] = action.name }
    }

    suspend fun reorderPinnedComponent(fromIndex: Int, toIndex: Int) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_ORDERED].orEmpty()
                .split("\n").filter { it.isNotBlank() }.toMutableList()
            if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
                return@edit
            }
            val moved = current.removeAt(fromIndex)
            current.add(toIndex, moved)
            prefs[Keys.PINNED_ORDERED] = current.joinToString("\n")
        }
    }

    suspend fun recordRecentAppLaunch(componentKey: String) {
        if (componentKey.isBlank()) return
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_APPS_RAW].orEmpty()
                .split("\n").filter { it.isNotBlank() && it != componentKey }
            val next = (listOf(componentKey) + current).take(12)
            prefs[Keys.RECENT_APPS_RAW] = next.joinToString("\n")
        }
    }

    suspend fun addHostedWidgetSlot(slot: HostedWidgetSlot): List<Int> {
        val evicted = mutableListOf<Int>()
        context.launcherDataStore.edit { prefs ->
            val current = HostedWidgetSlotCodec.decode(prefs[Keys.HOSTED_WIDGETS_RAW].orEmpty())
                .filterNot { it.widgetId == slot.widgetId }
                .toMutableList()
            current.add(slot)
            val overflow = (current.size - 5).coerceAtLeast(0)
            if (overflow > 0) {
                evicted.addAll(current.take(overflow).map { it.widgetId })
            }
            val trimmed = current.takeLast(5)
            prefs[Keys.HOSTED_WIDGETS_RAW] = HostedWidgetSlotCodec.encode(trimmed)
            prefs[Keys.HOSTED_WIDGET_ID] = trimmed.firstOrNull()?.widgetId ?: -1
            prefs[Keys.HOSTED_WIDGET_LABEL] = trimmed.firstOrNull()?.label.orEmpty()
        }
        return evicted
    }

    suspend fun updateHostedWidgetSize(widgetId: Int, size: WidgetHeightSize) {
        context.launcherDataStore.edit { prefs ->
            val updated = HostedWidgetSlotCodec.decode(prefs[Keys.HOSTED_WIDGETS_RAW].orEmpty()).map {
                if (it.widgetId == widgetId) it.copy(size = size) else it
            }
            prefs[Keys.HOSTED_WIDGETS_RAW] = HostedWidgetSlotCodec.encode(updated)
        }
    }

    suspend fun removeHostedWidgetSlot(widgetId: Int) {
        context.launcherDataStore.edit { prefs ->
            val updated = HostedWidgetSlotCodec.decode(prefs[Keys.HOSTED_WIDGETS_RAW].orEmpty())
                .filterNot { it.widgetId == widgetId }
            prefs[Keys.HOSTED_WIDGETS_RAW] = HostedWidgetSlotCodec.encode(updated)
            prefs[Keys.HOSTED_WIDGET_ID] = updated.firstOrNull()?.widgetId ?: -1
            prefs[Keys.HOSTED_WIDGET_LABEL] = updated.firstOrNull()?.label.orEmpty()
        }
    }

    suspend fun addPinnedShortcut(entry: PinnedShortcutEntry) {
        context.launcherDataStore.edit { prefs ->
            val current = PinnedShortcutCodec.decode(prefs[Keys.PINNED_SHORTCUTS_RAW].orEmpty())
                .filterNot { it.id == entry.id }
            val next = (listOf(entry) + current).take(16)
            prefs[Keys.PINNED_SHORTCUTS_RAW] = PinnedShortcutCodec.encode(next)
        }
    }

    suspend fun removePinnedShortcut(id: String) {
        context.launcherDataStore.edit { prefs ->
            val updated = PinnedShortcutCodec.decode(prefs[Keys.PINNED_SHORTCUTS_RAW].orEmpty())
                .filterNot { it.id == id }
            prefs[Keys.PINNED_SHORTCUTS_RAW] = PinnedShortcutCodec.encode(updated)
        }
    }

    suspend fun setSetupWizardCompleted(completed: Boolean) {
        context.launcherDataStore.edit { it[Keys.SETUP_WIZARD_DONE] = completed }
    }

    // --- Lunar Dial & Flight Deck Edition ---

    suspend fun setHomeClockStyle(style: HomeClockStyle) {
        context.launcherDataStore.edit { it[Keys.HOME_CLOCK_STYLE] = style.name }
    }

    suspend fun setLunarDialFaceMode(face: LunarDialFaceMode) {
        context.launcherDataStore.edit { it[Keys.LUNAR_DIAL_FACE] = face.name }
    }

    suspend fun applyLunarPreset(darkVariant: Boolean) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.THEME_ID] = if (darkVariant) LauncherThemeId.LUNAR_DARK.name else LauncherThemeId.LUNAR_CHALK.name
            prefs[Keys.SHOW_CLOCK] = true
            prefs[Keys.HOME_CLOCK_STYLE] = HomeClockStyle.LUNAR_DIAL.name
            prefs[Keys.LUNAR_DIAL_FACE] = LunarDialFaceMode.INSTRUMENT.name
            prefs[Keys.WALLPAPER_STYLE] = WallpaperStyle.LUNAR_ORBIT.name
            prefs[Keys.HOME_BACKDROP_MODE] = HomeBackdropMode.MOONMARK_WALLPAPER.name
        }
    }

    private fun readChecklist(prefs: Preferences): List<ChecklistItem> {
        return if (prefs[Keys.CHECKLIST_INITIALIZED] == true) {
            ChecklistCodec.decode(prefs[Keys.CHECKLIST_RAW].orEmpty())
        } else {
            LauncherSettings.defaultChecklist()
        }
    }

    private fun readHabits(prefs: Preferences): List<HabitItem> {
        return if (prefs[Keys.HABITS_INITIALIZED] == true) {
            HabitCodec.decode(prefs[Keys.HABITS_RAW].orEmpty())
        } else {
            LauncherSettings.defaultHabits()
        }
    }

    private fun readEnabledWidgets(prefs: Preferences): List<HomeWidgetType> {
        val raw = prefs[Keys.ENABLED_WIDGETS]
        if (raw.isNullOrBlank()) return LauncherSettings.defaultWidgetOrder()
        val parsed = raw.split(",").mapNotNull { token ->
            runCatching { HomeWidgetType.valueOf(token) }.getOrNull()
        }
        return parsed.ifEmpty { LauncherSettings.defaultWidgetOrder() }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
