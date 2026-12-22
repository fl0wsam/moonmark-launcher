package dev.moonmark.launcher.data

import dev.moonmark.launcher.model.AiQuotaCodec
import dev.moonmark.launcher.model.AppAliasCodec
import dev.moonmark.launcher.model.AppIntMapCodec
import dev.moonmark.launcher.model.AppLanguageMode
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.ChecklistCodec
import dev.moonmark.launcher.model.LunarDialComplication
import dev.moonmark.launcher.model.LunarDialFaceMode
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HabitCodec
import dev.moonmark.launcher.model.HomeAppsSortMode
import dev.moonmark.launcher.model.HomeClockStyle
import dev.moonmark.launcher.model.HomeFolderCodec
import dev.moonmark.launcher.model.HomeBackdropMode
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.KeyboardHapticStrength
import dev.moonmark.launcher.model.KeyboardHeightPreset
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.PinnedShortcutCodec
import dev.moonmark.launcher.model.SimpleJson
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.PixelFontChoice

/**
 * Pure-Kotlin, dependency-free JSON serializer & parser for full MOONMARK configuration backups
 * powered by [SimpleJson] (100% JVM unit-testable with zero external JSON libraries).
 */
object LauncherBackupCodec {

    private const val SCHEMA_VERSION = 2
    private const val MAX_COMPONENTS = 500
    const val MAX_IMPORT_BYTES = 2 * 1024 * 1024

    fun exportToJson(settings: LauncherSettings): String {
        val entries = linkedMapOf<String, String>(
            "schemaVersion" to SCHEMA_VERSION.toString(),
            "themeId" to quote(settings.themeId.name),
            "displayFont" to quote(settings.displayFont.name),
            "bodyFont" to quote(settings.bodyFont.name),
            "iconStyle" to quote(settings.iconStyle.name),
            "pixelIconGridSize" to settings.pixelIconGridSize.toString(),
            "essentialsColumns" to settings.essentialsColumns.toString(),
            "displayContrast" to quote(settings.displayContrast.name),
            "dotGridDensity" to quote(settings.dotGridDensity.name),
            "homeLayoutMode" to quote(settings.homeLayoutMode.name),
            "homeAppsSortMode" to quote(settings.homeAppsSortMode.name),
            "pinnedComponents" to quote(settings.pinnedComponents.joinToString("\n")),
            "anchoredHomeKeys" to quote(settings.anchoredHomeKeys.take(4).joinToString("\n")),
            "guardedComponents" to quote(settings.guardedComponents.sorted().joinToString("\n")),
            "appDailyLimitsMinutes" to quote(AppIntMapCodec.encode(settings.appDailyLimitsMinutes, maxEntries = 100)),
            "mutedDigestPackages" to quote(settings.mutedDigestPackages.sorted().joinToString("\n")),
            "hiddenComponents" to quote(settings.hiddenComponents.sorted().joinToString("\n")),
            "folders" to quote(HomeFolderCodec.encode(settings.folders)),
            "appAliases" to quote(AppAliasCodec.encode(settings.appAliases)),
            "customAppGlyphs" to quote(AppAliasCodec.encode(settings.customAppGlyphs)),
            "showNotificationDots" to settings.showNotificationDots.toString(),
            "frictionMode" to quote(settings.frictionMode.name),
            "frictionCodeLength" to settings.frictionCodeLength.toString(),
            "frictionCooldownSeconds" to settings.frictionCooldownSeconds.toString(),
            "intentBudgetEnabled" to settings.intentBudgetEnabled.toString(),
            "defaultBudgetMinutes" to settings.defaultBudgetMinutes.toString(),
            "workProfileEnabled" to settings.workProfileEnabled.toString(),
            "workStartMinute" to settings.workStartMinute.toString(),
            "workEndMinute" to settings.workEndMinute.toString(),
            "workThemeId" to quote(settings.workThemeId.name),
            "nightDetoxEnabled" to settings.nightDetoxEnabled.toString(),
            "nightDetoxStartMinute" to settings.nightDetoxStartMinute.toString(),
            "nightDetoxEndMinute" to settings.nightDetoxEndMinute.toString(),
            "nightDetoxThemeId" to quote(settings.nightDetoxThemeId.name),
            "use24HourClock" to settings.use24HourClock.toString(),
            "showClockWidget" to settings.showClockWidget.toString(),
            "showTelemetryWidget" to settings.showTelemetryWidget.toString(),
            "showWidgetBay" to settings.showWidgetBay.toString(),
            "enabledWidgets" to quote(settings.enabledWidgets.joinToString(",") { it.name }),
            "showPixelGridOverlay" to settings.showPixelGridOverlay.toString(),
            "autoFocusSearchInDrawer" to settings.autoFocusSearchInDrawer.toString(),
            "autoLaunchSingleMatch" to settings.autoLaunchSingleMatch.toString(),
            "swipeDownAction" to quote(settings.swipeDownAction.name),
            "doubleTapAction" to quote(settings.doubleTapAction.name),
            "swipeLeftAction" to quote(settings.swipeLeftAction.name),
            "swipeRightAction" to quote(settings.swipeRightAction.name),
            "hapticsEnabled" to settings.hapticsEnabled.toString(),
            "retroSoundsEnabled" to settings.retroSoundsEnabled.toString(),
            "litePerformanceMode" to settings.litePerformanceMode.toString(),
            "weatherCity" to quote(settings.weatherCity),
            "weatherLatitude" to settings.weatherLatitude.toString(),
            "weatherLongitude" to settings.weatherLongitude.toString(),
            "weatherUseFahrenheit" to settings.weatherUseFahrenheit.toString(),
            "worldClockZoneId" to quote(settings.worldClockZoneId),
            "worldClockCode" to quote(settings.worldClockCode),
            "habits" to quote(HabitCodec.encode(settings.habits)),
            "countdownTitle" to quote(settings.countdownTitle),
            "countdownTargetIsoDate" to quote(settings.countdownTargetIsoDate),
            "dailyStepGoal" to settings.dailyStepGoal.toString(),
            "focusMinutes" to settings.focusMinutes.toString(),
            "focusLockEnabled" to settings.focusLockEnabled.toString(),
            "checklistItems" to quote(ChecklistCodec.encode(settings.checklistItems)),
            "aiServices" to quote(AiQuotaCodec.encode(settings.aiServices)),
            "aiQuotaSyncUrl" to quote(settings.aiQuotaSyncUrl),
            "wallpaperStyle" to quote(settings.wallpaperStyle.name),
            "homeBackdropMode" to quote(settings.homeBackdropMode.name),
            "wallpaperShowFrameMarks" to settings.wallpaperShowFrameMarks.toString(),
            "wallpaperInteractiveRipples" to settings.wallpaperInteractiveRipples.toString(),
            "wallpaperAutoSyncStatic" to settings.wallpaperAutoSyncStatic.toString(),
            "homeWallpaperDimPercent" to settings.homeWallpaperDimPercent.toString(),
            "keyboardDefaultLanguage" to quote(settings.keyboardDefaultLanguage.name),
            "keyboardShowNumberRow" to settings.keyboardShowNumberRow.toString(),
            "keyboardPersianDigits" to settings.keyboardPersianDigits.toString(),
            "keyboardHeightPreset" to quote(settings.keyboardHeightPreset.name),
            "keyboardSoundEnabled" to settings.keyboardSoundEnabled.toString(),
            "keyboardHapticsEnabled" to settings.keyboardHapticsEnabled.toString(),
            "keyboardShowDotBackdrop" to settings.keyboardShowDotBackdrop.toString(),
            "keyboardAutoCapitalize" to settings.keyboardAutoCapitalize.toString(),
            "keyboardCompactPersianRow" to settings.keyboardCompactPersianRow.toString(),
            "keyboardHapticStrength" to quote(settings.keyboardHapticStrength.name),
            "keyboardLongPressDelayMs" to settings.keyboardLongPressDelayMs.toString(),
            "keyboardSuggestionsEnabled" to settings.keyboardSuggestionsEnabled.toString(),
            "appLanguageMode" to quote(settings.appLanguageMode.name),
            "calendarDisplayMode" to quote(settings.calendarDisplayMode.name),
            "systemThemeSyncEnabled" to settings.systemThemeSyncEnabled.toString(),
            "systemDayThemeId" to quote(settings.systemDayThemeId.name),
            "systemNightThemeId" to quote(settings.systemNightThemeId.name),
            "preferNativeMonochromeIcons" to settings.preferNativeMonochromeIcons.toString(),
            "dynamicIconsEnabled" to settings.dynamicIconsEnabled.toString(),
            "selectedIconPackPackage" to quote(settings.selectedIconPackPackage),
            "bottomDockMode" to quote(settings.bottomDockMode.name),
            "homePressAction" to quote(settings.homePressAction.name),
            "pinnedShortcuts" to quote(PinnedShortcutCodec.encode(settings.pinnedShortcuts)),
            "homeClockStyle" to quote(settings.homeClockStyle.name),
            "lunarDialFaceMode" to quote(settings.lunarDialFaceMode.name),
            "lunarDialComplication" to quote(settings.lunarDialComplication.name),
            "autoUpdateEnabled" to settings.autoUpdateEnabled.toString()
        )
        return buildString {
            appendLine("{")
            entries.entries.forEachIndexed { idx, (k, v) ->
                append("  ").append(quote(k)).append(": ").append(v)
                if (idx < entries.size - 1) append(",")
                appendLine()
            }
            append("}")
        }
    }

    fun importFromJson(rawJson: String, base: LauncherSettings = LauncherSettings()): Result<LauncherSettings> =
        runCatching {
            require(rawJson.length <= MAX_IMPORT_BYTES) { "BACKUP TOO LARGE" }
            val fields = SimpleJson.parseObject(rawJson)
            val version = (fields["schemaVersion"] as? Number)?.toInt()
                ?: error("MISSING SCHEMA VERSION")
            require(version in 1..SCHEMA_VERSION) { "UNSUPPORTED SCHEMA V$version" }

            fun str(key: String, fallback: String): String =
                (fields[key] as? String) ?: fallback
            fun bool(key: String, fallback: Boolean): Boolean =
                (fields[key] as? Boolean)
                    ?: (fields[key] as? String)?.toBooleanStrictOrNull()
                    ?: fallback
            fun int(key: String, fallback: Int): Int =
                (fields[key] as? Number)?.toInt()
                    ?: (fields[key] as? String)?.toIntOrNull()
                    ?: fallback
            fun dbl(key: String, fallback: Double): Double =
                (fields[key] as? Number)?.toDouble()?.takeIf { it.isFinite() }
                    ?: (fields[key] as? String)?.toDoubleOrNull()?.takeIf { it.isFinite() }
                    ?: fallback

            val parsedWidgets = if (fields.containsKey("enabledWidgets") && fields["enabledWidgets"] is String) {
                val widgetsRaw = fields["enabledWidgets"] as String
                if (widgetsRaw.isBlank()) base.enabledWidgets
                else widgetsRaw.split(",").mapNotNull { enumOrNull<HomeWidgetType>(it) }.distinct().ifEmpty { base.enabledWidgets }
            } else {
                base.enabledWidgets
            }

            val pinned = if (fields["pinnedComponents"] is String) {
                (fields["pinnedComponents"] as String)
                    .split("\n").map { it.trimEnd('\r') }.filter { it.isNotBlank() }.take(MAX_COMPONENTS)
            } else base.pinnedComponents

            val anchored = if (fields["anchoredHomeKeys"] is String) {
                (fields["anchoredHomeKeys"] as String)
                    .split("\n").map { it.trimEnd('\r') }.filter { it.isNotBlank() }.distinct().take(4)
            } else base.anchoredHomeKeys

            val dailyLimits = if (fields["appDailyLimitsMinutes"] is String) {
                AppIntMapCodec.decode(fields["appDailyLimitsMinutes"] as String, maxEntries = 100)
            } else base.appDailyLimitsMinutes

            val mutedDigest = if (fields["mutedDigestPackages"] is String) {
                (fields["mutedDigestPackages"] as String)
                    .split("\n").map { it.trimEnd('\r') }.filter { it.isNotBlank() }.take(MAX_COMPONENTS).toSet()
            } else base.mutedDigestPackages

            val guarded = if (fields["guardedComponents"] is String) {
                (fields["guardedComponents"] as String)
                    .split("\n").map { it.trimEnd('\r') }.filter { it.isNotBlank() }.take(MAX_COMPONENTS).toSet()
            } else base.guardedComponents

            val hidden = if (fields["hiddenComponents"] is String) {
                (fields["hiddenComponents"] as String)
                    .split("\n").map { it.trimEnd('\r') }.filter { it.isNotBlank() }.take(MAX_COMPONENTS).toSet()
            } else base.hiddenComponents

            val folders = if (fields["folders"] is String) {
                HomeFolderCodec.decode(fields["folders"] as String)
            } else base.folders

            val appAliases = if (fields["appAliases"] is String) {
                AppAliasCodec.decode(fields["appAliases"] as String)
            } else base.appAliases

            val customAppGlyphs = if (fields["customAppGlyphs"] is String) {
                AppAliasCodec.decode(fields["customAppGlyphs"] as String)
            } else base.customAppGlyphs

            val habits = if (fields["habits"] is String) {
                HabitCodec.decode(fields["habits"] as String)
            } else base.habits

            val checklistItems = if (fields["checklistItems"] is String) {
                ChecklistCodec.decode(fields["checklistItems"] as String)
            } else base.checklistItems

            val aiServices = if (fields["aiServices"] is String) {
                AiQuotaCodec.decode(fields["aiServices"] as String)
            } else base.aiServices

            val pinnedShortcuts = if (fields["pinnedShortcuts"] is String) {
                PinnedShortcutCodec.decode(fields["pinnedShortcuts"] as String)
            } else base.pinnedShortcuts

            val rawSyncUrl = str("aiQuotaSyncUrl", base.aiQuotaSyncUrl).trim()
            val safeSyncUrl = if (rawSyncUrl.isEmpty() || SafeHttp.isValidHttpsUrl(rawSyncUrl)) rawSyncUrl else ""

            val lat = dbl("weatherLatitude", base.weatherLatitude).coerceIn(-90.0, 90.0)
            val lon = dbl("weatherLongitude", base.weatherLongitude).coerceIn(-180.0, 180.0)

            base.copy(
                themeId = enumOrDefault(fields["themeId"] as? String, base.themeId),
                displayFont = enumOrDefault(fields["displayFont"] as? String, base.displayFont),
                bodyFont = enumOrDefault(fields["bodyFont"] as? String, base.bodyFont),
                iconStyle = enumOrDefault(fields["iconStyle"] as? String, base.iconStyle),
                pixelIconGridSize = int("pixelIconGridSize", base.pixelIconGridSize).coerceIn(12, 24),
                essentialsColumns = int("essentialsColumns", base.essentialsColumns).coerceIn(3, 5),
                displayContrast = enumOrDefault(fields["displayContrast"] as? String, base.displayContrast),
                dotGridDensity = enumOrDefault(fields["dotGridDensity"] as? String, base.dotGridDensity),
                homeLayoutMode = enumOrDefault(fields["homeLayoutMode"] as? String, base.homeLayoutMode),
                homeAppsSortMode = enumOrDefault(fields["homeAppsSortMode"] as? String, base.homeAppsSortMode),
                pinnedComponents = pinned,
                anchoredHomeKeys = anchored,
                guardedComponents = guarded,
                appDailyLimitsMinutes = dailyLimits,
                mutedDigestPackages = mutedDigest,
                hiddenComponents = hidden,
                folders = folders,
                appAliases = appAliases,
                customAppGlyphs = customAppGlyphs,
                showNotificationDots = bool("showNotificationDots", base.showNotificationDots),
                frictionMode = enumOrDefault(fields["frictionMode"] as? String, base.frictionMode),
                frictionCodeLength = int("frictionCodeLength", base.frictionCodeLength).coerceIn(4, 8),
                frictionCooldownSeconds = int("frictionCooldownSeconds", base.frictionCooldownSeconds).coerceIn(0, 10),
                intentBudgetEnabled = bool("intentBudgetEnabled", base.intentBudgetEnabled),
                defaultBudgetMinutes = int("defaultBudgetMinutes", base.defaultBudgetMinutes).coerceIn(1, 180),
                workProfileEnabled = bool("workProfileEnabled", base.workProfileEnabled),
                workStartMinute = int("workStartMinute", base.workStartMinute).coerceIn(0, 1439),
                workEndMinute = int("workEndMinute", base.workEndMinute).coerceIn(0, 1439),
                workThemeId = enumOrDefault(fields["workThemeId"] as? String, base.workThemeId),
                nightDetoxEnabled = bool("nightDetoxEnabled", base.nightDetoxEnabled),
                nightDetoxStartMinute = int("nightDetoxStartMinute", base.nightDetoxStartMinute).coerceIn(0, 1439),
                nightDetoxEndMinute = int("nightDetoxEndMinute", base.nightDetoxEndMinute).coerceIn(0, 1439),
                nightDetoxThemeId = enumOrDefault(fields["nightDetoxThemeId"] as? String, base.nightDetoxThemeId),
                use24HourClock = bool("use24HourClock", base.use24HourClock),
                showClockWidget = bool("showClockWidget", base.showClockWidget),
                showTelemetryWidget = bool("showTelemetryWidget", base.showTelemetryWidget),
                showWidgetBay = bool("showWidgetBay", base.showWidgetBay),
                enabledWidgets = parsedWidgets,
                showPixelGridOverlay = bool("showPixelGridOverlay", base.showPixelGridOverlay),
                autoFocusSearchInDrawer = bool("autoFocusSearchInDrawer", base.autoFocusSearchInDrawer),
                autoLaunchSingleMatch = bool("autoLaunchSingleMatch", base.autoLaunchSingleMatch),
                swipeDownAction = enumOrDefault(fields["swipeDownAction"] as? String, base.swipeDownAction),
                doubleTapAction = enumOrDefault(fields["doubleTapAction"] as? String, base.doubleTapAction),
                swipeLeftAction = enumOrDefault(fields["swipeLeftAction"] as? String, base.swipeLeftAction),
                swipeRightAction = enumOrDefault(fields["swipeRightAction"] as? String, base.swipeRightAction),
                hapticsEnabled = bool("hapticsEnabled", base.hapticsEnabled),
                retroSoundsEnabled = bool("retroSoundsEnabled", base.retroSoundsEnabled),
                litePerformanceMode = bool("litePerformanceMode", base.litePerformanceMode),
                weatherCity = str("weatherCity", base.weatherCity).take(64),
                weatherLatitude = lat,
                weatherLongitude = lon,
                weatherUseFahrenheit = bool("weatherUseFahrenheit", base.weatherUseFahrenheit),
                worldClockZoneId = str("worldClockZoneId", base.worldClockZoneId).take(64),
                worldClockCode = str("worldClockCode", base.worldClockCode).take(8),
                habits = habits,
                countdownTitle = str("countdownTitle", base.countdownTitle).take(64),
                countdownTargetIsoDate = str("countdownTargetIsoDate", base.countdownTargetIsoDate).take(16),
                dailyStepGoal = int("dailyStepGoal", base.dailyStepGoal).coerceIn(1000, 50000),
                focusMinutes = int("focusMinutes", base.focusMinutes).coerceIn(5, 90),
                focusLockEnabled = bool("focusLockEnabled", base.focusLockEnabled),
                checklistItems = checklistItems,
                aiServices = aiServices,
                aiQuotaSyncUrl = safeSyncUrl,
                wallpaperStyle = enumOrDefault(fields["wallpaperStyle"] as? String, base.wallpaperStyle),
                homeBackdropMode = enumOrDefault(fields["homeBackdropMode"] as? String, base.homeBackdropMode),
                wallpaperShowFrameMarks = bool("wallpaperShowFrameMarks", base.wallpaperShowFrameMarks),
                wallpaperInteractiveRipples = bool("wallpaperInteractiveRipples", base.wallpaperInteractiveRipples),
                wallpaperAutoSyncStatic = bool("wallpaperAutoSyncStatic", base.wallpaperAutoSyncStatic),
                homeWallpaperDimPercent = int("homeWallpaperDimPercent", base.homeWallpaperDimPercent).coerceIn(0, 60),
                keyboardDefaultLanguage = enumOrDefault(fields["keyboardDefaultLanguage"] as? String, base.keyboardDefaultLanguage),
                keyboardShowNumberRow = bool("keyboardShowNumberRow", base.keyboardShowNumberRow),
                keyboardPersianDigits = bool("keyboardPersianDigits", base.keyboardPersianDigits),
                keyboardHeightPreset = enumOrDefault(fields["keyboardHeightPreset"] as? String, base.keyboardHeightPreset),
                keyboardSoundEnabled = bool("keyboardSoundEnabled", base.keyboardSoundEnabled),
                keyboardHapticsEnabled = bool("keyboardHapticsEnabled", base.keyboardHapticsEnabled),
                keyboardShowDotBackdrop = bool("keyboardShowDotBackdrop", base.keyboardShowDotBackdrop),
                keyboardAutoCapitalize = bool("keyboardAutoCapitalize", base.keyboardAutoCapitalize),
                keyboardCompactPersianRow = bool("keyboardCompactPersianRow", base.keyboardCompactPersianRow),
                keyboardHapticStrength = enumOrDefault(fields["keyboardHapticStrength"] as? String, base.keyboardHapticStrength),
                keyboardLongPressDelayMs = int("keyboardLongPressDelayMs", base.keyboardLongPressDelayMs).coerceIn(200, 600),
                keyboardSuggestionsEnabled = bool("keyboardSuggestionsEnabled", base.keyboardSuggestionsEnabled),
                appLanguageMode = enumOrDefault(fields["appLanguageMode"] as? String, base.appLanguageMode),
                calendarDisplayMode = enumOrDefault(fields["calendarDisplayMode"] as? String, base.calendarDisplayMode),
                systemThemeSyncEnabled = bool("systemThemeSyncEnabled", base.systemThemeSyncEnabled),
                systemDayThemeId = enumOrDefault(fields["systemDayThemeId"] as? String, base.systemDayThemeId),
                systemNightThemeId = enumOrDefault(fields["systemNightThemeId"] as? String, base.systemNightThemeId),
                preferNativeMonochromeIcons = bool("preferNativeMonochromeIcons", base.preferNativeMonochromeIcons),
                dynamicIconsEnabled = bool("dynamicIconsEnabled", base.dynamicIconsEnabled),
                selectedIconPackPackage = str("selectedIconPackPackage", base.selectedIconPackPackage).take(128),
                bottomDockMode = enumOrDefault(fields["bottomDockMode"] as? String, base.bottomDockMode),
                homePressAction = enumOrDefault(fields["homePressAction"] as? String, base.homePressAction),
                pinnedShortcuts = pinnedShortcuts,
                homeClockStyle = enumOrDefault(fields["homeClockStyle"] as? String, base.homeClockStyle),
                lunarDialFaceMode = enumOrDefault(fields["lunarDialFaceMode"] as? String, base.lunarDialFaceMode),
                lunarDialComplication = enumOrDefault(fields["lunarDialComplication"] as? String, base.lunarDialComplication),
                autoUpdateEnabled = bool("autoUpdateEnabled", base.autoUpdateEnabled),
                hasCompletedSetupWizard = true,
                hasSeededDefaults = true
            )
        }

    private fun quote(value: String): String = SimpleJson.quote(value)

    private inline fun <reified T : Enum<T>> enumOrNull(raw: String?): T? =
        if (raw.isNullOrBlank()) null else runCatching { enumValueOf<T>(raw) }.getOrNull()

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T =
        enumOrNull<T>(raw) ?: fallback
}
