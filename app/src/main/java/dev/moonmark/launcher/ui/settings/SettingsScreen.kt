package dev.moonmark.launcher.ui.settings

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.AppLanguageMode
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HomeAppsSortMode
import dev.moonmark.launcher.model.HomeBackdropMode
import dev.moonmark.launcher.model.HomeClockStyle
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.KeyboardHapticStrength
import dev.moonmark.launcher.model.KeyboardHeightPreset
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.model.LunarDialComplication
import dev.moonmark.launcher.model.LunarDialFaceMode
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.model.WallpaperTarget
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.LauncherStrings
import dev.moonmark.launcher.theme.PixelFontChoice
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.components.DotMatrixBackdrop
import dev.moonmark.launcher.ui.components.DotStatusIndicator
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelDivider
import kotlinx.coroutines.launch

private enum class SettingsSectionId(
    val chipLabel: String,
    val headerTitle: String?,
    val keywords: String
) {
    DEFAULT_HOME(
        chipLabel = "HOME",
        headerTitle = null,
        keywords = "default home launcher setup wizard onboarding language persian farsi english rtl فارسی زبان"
    ),
    THEME(
        chipLabel = "01 THEME",
        headerTitle = "01 // THEME STUDIO",
        keywords = "theme obsidian chalk lcd amber paper terminal lunar dark light dial clock complication moon phase system sync تم ساعت"
    ),
    FONT(
        chipLabel = "02 FONT",
        headerTitle = "02 // PIXEL TYPOGRAPHY",
        keywords = "font typography display body doto departure silkscreen vt323 فونت"
    ),
    WALLPAPER(
        chipLabel = "03 WALL",
        headerTitle = "03 // WALLPAPER STUDIO (LIVE + STATIC)",
        keywords = "wallpaper live static lock home backdrop scrim dim dot matrix glyph rings pixel horizon rain terminal lunar orbit phase moon ripples تصویر زمینه پس زمینه"
    ),
    KEYBOARD(
        chipLabel = "04 KEYB",
        headerTitle = "04 // SYSTEM KEYBOARD (EN // FA)",
        keywords = "keyboard ime persian farsi english zwnj digits number row haptic strength long press delay compact 11 key sound suggestions dictionary کیبورد صفحه کلید نیم فاصله"
    ),
    ICONS_DISPLAY(
        chipLabel = "05 ICON",
        headerTitle = "05 // ICON ENGINE, DISPLAY & AUDIO",
        keywords = "icon monochrome pixel 1-bit glyph pack dynamic calendar shamsi jalali dock columns contrast density grid 24h haptics sound audio notification dots lite tablet ram sort order recent usage frecency anchor manual آیکون تقویم"
    ),
    FRICTION_DETOX(
        chipLabel = "06 DETOX",
        headerTitle = "06 // INTENTIONAL FRICTION & DETOX",
        keywords = "friction detox keypad code cooldown pause budget mindful work profile night schedule daily limit history 7 day تمرکز محدودیت"
    ),
    WIDGETS(
        chipLabel = "07 WDGT",
        headerTitle = "07 // SWIPEABLE WIDGET BAY",
        keywords = "widget bay weather city world clock zone ai quota habits countdown pedometer step goal focus pomodoro compass media checklist native monthly calendar shamsi ویجت تقویم"
    ),
    GESTURES(
        chipLabel = "08 GEST",
        headerTitle = "08 // GESTURES & SEARCH",
        keywords = "gesture swipe down left right double tap home button spotlight contacts search accessibility lock screen ژست جستجو"
    ),
    VAULT(
        chipLabel = "09 VAULT",
        headerTitle = "09 // PRIVATE VAULT & HIDDEN APPS",
        keywords = "vault private pin biometric hidden apps restore گاوصندوق مخفی"
    ),
    BACKUP(
        chipLabel = "10 SYS",
        headerTitle = "10 // UPDATES, BACKUP & ABOUT",
        keywords = "update auto github release apk download backup export import json restore version about fonts license crash log diagnostics آپدیت پشتیبان خطا"
    );

    fun localizedChip(strings: LauncherStrings): String = when (this) {
        DEFAULT_HOME -> strings.chipHome
        THEME -> strings.chipTheme
        FONT -> strings.chipFont
        WALLPAPER -> strings.chipWall
        KEYBOARD -> strings.chipKeyb
        ICONS_DISPLAY -> strings.chipIcon
        FRICTION_DETOX -> strings.chipDetox
        WIDGETS -> strings.chipWidget
        GESTURES -> strings.chipGest
        VAULT -> strings.chipVault
        BACKUP -> strings.chipSys
    }

    fun localizedHeader(strings: LauncherStrings): String? = when (this) {
        DEFAULT_HOME -> null
        THEME -> strings.sectionTheme
        FONT -> strings.sectionFont
        WALLPAPER -> strings.sectionWallpaper
        KEYBOARD -> strings.sectionKeyboard
        ICONS_DISPLAY -> strings.sectionIconsDisplay
        FRICTION_DETOX -> strings.sectionFrictionDetox
        WIDGETS -> strings.sectionWidgets
        GESTURES -> strings.sectionGestures
        VAULT -> strings.sectionVault
        BACKUP -> strings.sectionBackup
    }
}

@Composable
fun SettingsScreen(
    state: LauncherUiState,
    onClose: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onSelectTheme: (LauncherThemeId) -> Unit,
    onSelectDisplayFont: (PixelFontChoice) -> Unit,
    onSelectBodyFont: (PixelFontChoice) -> Unit,
    onSelectIconStyle: (LauncherIconStyle) -> Unit,
    onSelectPixelGridSize: (Int) -> Unit,
    onSelectEssentialsColumns: (Int) -> Unit,
    onSelectDisplayContrast: (DisplayContrastPreset) -> Unit,
    onSelectDotGridDensity: (DotGridDensity) -> Unit,
    onSelectHomeLayout: (HomeLayoutMode) -> Unit,
    onSelectHomeAppsSortMode: (HomeAppsSortMode) -> Unit = {},
    onOpenUsageAccess: () -> Unit = {},
    onSelectFrictionMode: (FrictionMode) -> Unit,
    onSelectFrictionLength: (Int) -> Unit,
    onSelectFrictionCooldown: (Int) -> Unit,
    onToggleWidgetEnabled: (HomeWidgetType) -> Unit,
    onMoveWidget: (HomeWidgetType, Int) -> Unit,
    onCycleWeatherCity: () -> Unit,
    onCycleWorldClock: () -> Unit,
    onSetDailyStepGoal: (Int) -> Unit = {},
    onRequestPostNotifications: () -> Unit,
    onToggleWorkProfile: () -> Unit,
    onCycleWorkWindow: () -> Unit,
    onCycleWorkTheme: () -> Unit,
    onToggleNightDetox: () -> Unit,
    onCycleNightWindow: () -> Unit,
    onCycleNightTheme: () -> Unit,
    onOpenPrivateVault: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onToggleAutoUpdate: () -> Unit = {},
    onCheckForUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onOpenUpdateReleasePage: () -> Unit = {},
    onSelectAppLanguageMode: (AppLanguageMode) -> Unit = {},
    onToggleKeyboardSuggestions: () -> Unit = {},
    onClearKeyboardUserWords: () -> Unit = {},
    onClearAllDailyLimits: () -> Unit = {},
    onClearCrashLog: () -> Unit = {},
    onCrashLogCopied: () -> Unit = {},
    onToggleLiteMode: () -> Unit = {},
    onSelectWallpaperStyle: (WallpaperStyle) -> Unit = {},
    onSelectHomeBackdropMode: (HomeBackdropMode) -> Unit = {},
    onSelectHomeWallpaperDim: (Int) -> Unit = {},
    onUpdateWallpaperFlags: (showFrameMarks: Boolean?, interactiveRipples: Boolean?, autoSyncStatic: Boolean?) -> Unit = { _, _, _ -> },
    onOpenLiveWallpaperPicker: () -> Unit = {},
    onApplyStaticWallpaper: (WallpaperTarget) -> Unit = {},
    onSelectKeyboardLanguage: (KeyboardLanguage) -> Unit = {},
    onSelectKeyboardHeight: (KeyboardHeightPreset) -> Unit = {},
    onUpdateKeyboardFlags: (
        showNumberRow: Boolean?,
        persianDigits: Boolean?,
        soundEnabled: Boolean?,
        hapticsEnabled: Boolean?,
        showDotBackdrop: Boolean?,
        autoCapitalize: Boolean?
    ) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateKeyboardErgonomics: (
        compactPersianRow: Boolean?,
        hapticStrength: KeyboardHapticStrength?,
        longPressDelayMs: Int?
    ) -> Unit = { _, _, _ -> },
    onOpenEnableKeyboardSettings: () -> Unit = {},
    onOpenKeyboardPicker: () -> Unit = {},
    onSelectCalendarDisplayMode: (CalendarDisplayMode) -> Unit = {},
    onToggleSystemThemeSync: () -> Unit = {},
    onCycleSystemDayTheme: () -> Unit = {},
    onCycleSystemNightTheme: () -> Unit = {},
    onTogglePreferNativeMonochrome: () -> Unit = {},
    onToggleDynamicIcons: () -> Unit = {},
    onSelectIconPack: (String) -> Unit = {},
    onSelectBottomDockMode: (BottomDockMode) -> Unit = {},
    onSelectHomePressAction: (GestureAction) -> Unit = {},
    onRequestContactsPermission: () -> Unit = {},
    onReopenSetupWizard: () -> Unit = {},
    onSelectHomeClockStyle: (HomeClockStyle) -> Unit = {},
    onSelectLunarDialFaceMode: (LunarDialFaceMode) -> Unit = {},
    onSelectLunarDialComplication: (LunarDialComplication) -> Unit = {},
    onApplyLunarPreset: (Boolean) -> Unit = {},
    onToggleSetting: (
        use24HourClock: Boolean?,
        showClockWidget: Boolean?,
        showTelemetryWidget: Boolean?,
        showWidgetBay: Boolean?,
        showPixelGridOverlay: Boolean?,
        autoFocusSearch: Boolean?,
        autoLaunchSingle: Boolean?,
        hapticsEnabled: Boolean?,
        retroSoundsEnabled: Boolean?,
        showNotificationDots: Boolean?,
        intentBudgetEnabled: Boolean?
    ) -> Unit,
    onUpdateGesture: (
        swipeDown: GestureAction?,
        doubleTap: GestureAction?,
        swipeLeft: GestureAction?,
        swipeRight: GestureAction?
    ) -> Unit,
    onUnhideApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val strings = LocalAppStrings.current
    val settings = state.settings
    val listState = rememberLazyListState()
    val chipListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var filterQuery by remember { mutableStateOf("") }

    val visibleSections = remember(filterQuery) {
        val tokens = filterQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) {
            SettingsSectionId.entries
        } else {
            SettingsSectionId.entries.filter { sec ->
                val haystack = "${sec.chipLabel} ${sec.headerTitle.orEmpty()} ${sec.keywords}".lowercase()
                tokens.all { token -> token in haystack }
            }
        }
    }

    val activeSectionIndex by remember(visibleSections) {
        derivedStateOf {
            listState.firstVisibleItemIndex.coerceIn(0, (visibleSections.size - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(activeSectionIndex, visibleSections.size) {
        if (visibleSections.isNotEmpty()) {
            val target = activeSectionIndex.coerceIn(0, visibleSections.lastIndex)
            if (settings.litePerformanceMode) {
                chipListState.scrollToItem(target)
            } else {
                chipListState.animateScrollToItem(target)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .pointerInput(Unit) { detectTapGestures {} },
        contentAlignment = Alignment.TopCenter
    ) {
        DotMatrixBackdrop(
            enabled = settings.showPixelGridOverlay,
            density = settings.dotGridDensity
        )

        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DotStatusIndicator(active = true, size = 8.dp)
                    Text(
                        text = strings.settingsHeader,
                        style = MaterialTheme.typography.titleMedium.forBilingualText(strings.settingsHeader),
                        color = palette.ink
                    )
                }

                MonoHardwareKey(
                    label = strings.btnBackHome,
                    onClick = onClose,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }

            // Instant settings filter bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val searchShape = RoundedCornerShape(palette.iconCornerRadius)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(searchShape)
                        .background(palette.surface)
                        .border(1.dp, palette.borderStrong, searchShape)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = ">",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (filterQuery.isEmpty()) {
                            Text(
                                text = strings.settingsFilterHint,
                                style = MaterialTheme.typography.labelMedium.forBilingualText(strings.settingsFilterHint),
                                color = palette.inkMuted,
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = filterQuery,
                            onValueChange = { filterQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium
                                .forBilingualText(filterQuery)
                                .copy(color = palette.ink),
                            cursorBrush = SolidColor(palette.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (filterQuery.isNotEmpty()) {
                    MonoHardwareKey(
                        label = strings.btnClear,
                        onClick = { filterQuery = "" },
                        compact = true,
                        hapticsEnabled = settings.hapticsEnabled
                    )
                }
            }

            // Sticky quick-jump section chip strip
            if (visibleSections.isNotEmpty()) {
                LazyRow(
                    state = chipListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(visibleSections, key = { _, s -> s.name }) { idx, sec ->
                        val selected = idx == activeSectionIndex
                        val chipShape = RoundedCornerShape(palette.buttonCornerRadius)
                        Box(
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .clip(chipShape)
                                .background(if (selected) palette.ink else palette.surface)
                                .border(
                                    width = if (palette.isRetroSquare) 1.5.dp else 1.dp,
                                    color = if (selected) palette.ink else palette.borderStrong,
                                    shape = chipShape
                                )
                                .semantics {
                                    role = Role.Tab
                                    contentDescription = "Jump to ${sec.headerTitle ?: sec.chipLabel}"
                                }
                                .clickable {
                                    scope.launch {
                                        if (settings.litePerformanceMode) {
                                            listState.scrollToItem(idx)
                                        } else {
                                            listState.animateScrollToItem(idx)
                                        }
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val chipTxt = sec.localizedChip(strings)
                            Text(
                                text = chipTxt,
                                style = MaterialTheme.typography.labelSmall.forBilingualText(chipTxt),
                                color = if (selected) palette.background else palette.ink
                            )
                        }
                    }
                }
            }

            PixelDivider(modifier = Modifier.padding(horizontal = 16.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (visibleSections.isEmpty()) {
                    item(key = "empty_filter") {
                        MonoCard {
                            val noMatchTxt = "${strings.settingsNoMatchesPrefix} \"${filterQuery.uppercase()}\""
                            Text(
                                text = noMatchTxt,
                                style = MaterialTheme.typography.titleSmall.forBilingualText(noMatchTxt),
                                color = palette.ink
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            MonoHardwareKey(
                                label = strings.settingsShowAll,
                                onClick = { filterQuery = "" },
                                compact = true,
                                hapticsEnabled = settings.hapticsEnabled
                            )
                        }
                    }
                } else {
                    itemsIndexed(visibleSections, key = { _, s -> s.name }) { _, sec ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            sec.localizedHeader(strings)?.let { SettingsSectionHeader(it) }
                            when (sec) {
                                SettingsSectionId.DEFAULT_HOME -> DefaultHomeSectionCard(
                                    state = state,
                                    onOpenHomeSettings = onOpenHomeSettings,
                                    onReopenSetupWizard = onReopenSetupWizard,
                                    onSelectAppLanguageMode = onSelectAppLanguageMode
                                )
                                SettingsSectionId.THEME -> ThemeStudioSectionCard(
                                    state = state,
                                    onSelectTheme = onSelectTheme,
                                    onApplyLunarPreset = onApplyLunarPreset,
                                    onSelectHomeClockStyle = onSelectHomeClockStyle,
                                    onSelectLunarDialFaceMode = onSelectLunarDialFaceMode,
                                    onSelectLunarDialComplication = onSelectLunarDialComplication,
                                    onToggleSystemThemeSync = onToggleSystemThemeSync,
                                    onCycleSystemDayTheme = onCycleSystemDayTheme,
                                    onCycleSystemNightTheme = onCycleSystemNightTheme
                                )
                                SettingsSectionId.FONT -> TypographySectionCard(
                                    state = state,
                                    onSelectDisplayFont = onSelectDisplayFont,
                                    onSelectBodyFont = onSelectBodyFont
                                )
                                SettingsSectionId.WALLPAPER -> WallpaperStudioCard(
                                    state = state,
                                    onSelectStyle = onSelectWallpaperStyle,
                                    onSelectHomeBackdropMode = onSelectHomeBackdropMode,
                                    onSelectHomeWallpaperDim = onSelectHomeWallpaperDim,
                                    onUpdateFlags = onUpdateWallpaperFlags,
                                    onOpenLiveWallpaperPicker = onOpenLiveWallpaperPicker,
                                    onApplyStaticWallpaper = onApplyStaticWallpaper
                                )
                                SettingsSectionId.KEYBOARD -> KeyboardStudioCard(
                                    state = state,
                                    onSelectLanguage = onSelectKeyboardLanguage,
                                    onSelectHeight = onSelectKeyboardHeight,
                                    onUpdateFlags = onUpdateKeyboardFlags,
                                    onUpdateErgonomics = onUpdateKeyboardErgonomics,
                                    onToggleSuggestions = onToggleKeyboardSuggestions,
                                    onClearUserWords = onClearKeyboardUserWords,
                                    onOpenEnableKeyboardSettings = onOpenEnableKeyboardSettings,
                                    onOpenKeyboardPicker = onOpenKeyboardPicker
                                )
                                SettingsSectionId.ICONS_DISPLAY -> IconAndDisplaySectionCard(
                                    state = state,
                                    onSelectIconStyle = onSelectIconStyle,
                                    onSelectPixelGridSize = onSelectPixelGridSize,
                                    onSelectEssentialsColumns = onSelectEssentialsColumns,
                                    onSelectDisplayContrast = onSelectDisplayContrast,
                                    onSelectDotGridDensity = onSelectDotGridDensity,
                                    onTogglePreferNativeMonochrome = onTogglePreferNativeMonochrome,
                                    onToggleDynamicIcons = onToggleDynamicIcons,
                                    onSelectIconPack = onSelectIconPack,
                                    onSelectCalendarDisplayMode = onSelectCalendarDisplayMode,
                                    onSelectBottomDockMode = onSelectBottomDockMode,
                                    onSelectHomeLayout = onSelectHomeLayout,
                                    onSelectHomeAppsSortMode = onSelectHomeAppsSortMode,
                                    onOpenUsageAccess = onOpenUsageAccess,
                                    onToggleLiteMode = onToggleLiteMode,
                                    onToggleSetting = onToggleSetting
                                )
                                SettingsSectionId.FRICTION_DETOX -> FrictionDetoxSectionCard(
                                    state = state,
                                    onSelectFrictionMode = onSelectFrictionMode,
                                    onSelectFrictionLength = onSelectFrictionLength,
                                    onSelectFrictionCooldown = onSelectFrictionCooldown,
                                    onRequestPostNotifications = onRequestPostNotifications,
                                    onToggleWorkProfile = onToggleWorkProfile,
                                    onCycleWorkWindow = onCycleWorkWindow,
                                    onCycleWorkTheme = onCycleWorkTheme,
                                    onToggleNightDetox = onToggleNightDetox,
                                    onCycleNightWindow = onCycleNightWindow,
                                    onCycleNightTheme = onCycleNightTheme,
                                    onToggleIntentBudget = {
                                        onToggleSetting(null, null, null, null, null, null, null, null, null, null, !settings.intentBudgetEnabled)
                                    },
                                    onClearAllDailyLimits = onClearAllDailyLimits
                                )
                                SettingsSectionId.WIDGETS -> WidgetBaySectionCard(
                                    state = state,
                                    onToggleClockWidget = {
                                        onToggleSetting(null, !settings.showClockWidget, null, null, null, null, null, null, null, null, null)
                                    },
                                    onToggleTelemetryWidget = {
                                        onToggleSetting(null, null, !settings.showTelemetryWidget, null, null, null, null, null, null, null, null)
                                    },
                                    onToggleWidgetBay = {
                                        onToggleSetting(null, null, null, !settings.showWidgetBay, null, null, null, null, null, null, null)
                                    },
                                    onToggleWidgetEnabled = onToggleWidgetEnabled,
                                    onMoveWidget = onMoveWidget,
                                    onCycleWeatherCity = onCycleWeatherCity,
                                    onCycleWorldClock = onCycleWorldClock,
                                    onSetDailyStepGoal = onSetDailyStepGoal,
                                    onOpenNotificationAccess = onOpenNotificationAccess
                                )
                                SettingsSectionId.GESTURES -> GesturesSearchSectionCard(
                                    state = state,
                                    onUpdateGesture = onUpdateGesture,
                                    onSelectHomePressAction = onSelectHomePressAction,
                                    onRequestContactsPermission = onRequestContactsPermission,
                                    onToggleAutoFocusSearch = {
                                        onToggleSetting(null, null, null, null, null, !settings.autoFocusSearchInDrawer, null, null, null, null, null)
                                    },
                                    onToggleAutoLaunchSingle = {
                                        onToggleSetting(null, null, null, null, null, null, !settings.autoLaunchSingleMatch, null, null, null, null)
                                    },
                                    onOpenAccessibilitySettings = onOpenAccessibilitySettings
                                )
                                SettingsSectionId.VAULT -> VaultAndHiddenSectionCard(
                                    state = state,
                                    onOpenPrivateVault = onOpenPrivateVault,
                                    onUnhideApp = onUnhideApp
                                )
                                SettingsSectionId.BACKUP -> BackupAboutSectionCard(
                                    state = state,
                                    onToggleAutoUpdate = onToggleAutoUpdate,
                                    onCheckForUpdate = onCheckForUpdate,
                                    onInstallUpdate = onInstallUpdate,
                                    onOpenReleaseNotes = onOpenUpdateReleasePage,
                                    onExportBackup = onExportBackup,
                                    onImportBackup = onImportBackup,
                                    onClearCrashLog = onClearCrashLog,
                                    onCrashLogCopied = onCrashLogCopied
                                )
                            }
                        }
                    }
                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
