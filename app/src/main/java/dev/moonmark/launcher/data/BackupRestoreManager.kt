package dev.moonmark.launcher.data

import dev.moonmark.launcher.model.AiQuotaCodec
import dev.moonmark.launcher.model.AppAliasCodec
import dev.moonmark.launcher.model.BottomDockMode
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.model.ChecklistCodec
import dev.moonmark.launcher.model.LunarDialFaceMode
import dev.moonmark.launcher.model.DisplayContrastPreset
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.FrictionMode
import dev.moonmark.launcher.model.GestureAction
import dev.moonmark.launcher.model.HabitCodec
import dev.moonmark.launcher.model.HomeClockStyle
import dev.moonmark.launcher.model.HomeFolderCodec
import dev.moonmark.launcher.model.HomeBackdropMode
import dev.moonmark.launcher.model.HomeLayoutMode
import dev.moonmark.launcher.model.HomeWidgetType
import dev.moonmark.launcher.model.KeyboardHeightPreset
import dev.moonmark.launcher.model.KeyboardLanguage
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.model.PinnedShortcutCodec
import dev.moonmark.launcher.model.WallpaperStyle
import dev.moonmark.launcher.theme.LauncherThemeId
import dev.moonmark.launcher.theme.PixelFontChoice

/**
 * Pure-Kotlin, dependency-free JSON serializer & parser for full MOONMARK configuration backups
 * (100% JVM unit-testable with zero external JSON libraries).
 */
object LauncherBackupCodec {

    private const val SCHEMA_VERSION = 2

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
            "pinnedComponents" to quote(settings.pinnedComponents.joinToString("\n")),
            "guardedComponents" to quote(settings.guardedComponents.sorted().joinToString("\n")),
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
            "keyboardDefaultLanguage" to quote(settings.keyboardDefaultLanguage.name),
            "keyboardShowNumberRow" to settings.keyboardShowNumberRow.toString(),
            "keyboardPersianDigits" to settings.keyboardPersianDigits.toString(),
            "keyboardHeightPreset" to quote(settings.keyboardHeightPreset.name),
            "keyboardSoundEnabled" to settings.keyboardSoundEnabled.toString(),
            "keyboardHapticsEnabled" to settings.keyboardHapticsEnabled.toString(),
            "keyboardShowDotBackdrop" to settings.keyboardShowDotBackdrop.toString(),
            "keyboardAutoCapitalize" to settings.keyboardAutoCapitalize.toString(),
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
            "lunarDialFaceMode" to quote(settings.lunarDialFaceMode.name)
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
            val fields = parseFlatJsonObject(rawJson)
            val version = fields["schemaVersion"]?.toIntOrNull()
                ?: error("MISSING SCHEMA VERSION")
            require(version in 1..SCHEMA_VERSION) { "UNSUPPORTED SCHEMA V$version" }

            fun str(key: String, fallback: String): String = fields[key] ?: fallback
            fun bool(key: String, fallback: Boolean): Boolean =
                fields[key]?.toBooleanStrictOrNull() ?: fallback
            fun int(key: String, fallback: Int): Int = fields[key]?.toIntOrNull() ?: fallback
            fun dbl(key: String, fallback: Double): Double = fields[key]?.toDoubleOrNull() ?: fallback

            val widgetsRaw = str("enabledWidgets", "")
            val parsedWidgets = if (widgetsRaw.isBlank()) {
                base.enabledWidgets
            } else {
                widgetsRaw.split(",").mapNotNull { enumOrNull<HomeWidgetType>(it) }
                    .ifEmpty { base.enabledWidgets }
            }

            val pinned = str("pinnedComponents", "")
                .split("\n").filter { it.isNotBlank() }
            val guarded = str("guardedComponents", "")
                .split("\n").filter { it.isNotBlank() }.toSet()
            val hidden = str("hiddenComponents", "")
                .split("\n").filter { it.isNotBlank() }.toSet()

            base.copy(
                themeId = enumOrDefault(fields["themeId"], base.themeId),
                displayFont = enumOrDefault(fields["displayFont"], base.displayFont),
                bodyFont = enumOrDefault(fields["bodyFont"], base.bodyFont),
                iconStyle = enumOrDefault(fields["iconStyle"], base.iconStyle),
                pixelIconGridSize = int("pixelIconGridSize", base.pixelIconGridSize).coerceIn(12, 24),
                essentialsColumns = int("essentialsColumns", base.essentialsColumns).coerceIn(3, 5),
                displayContrast = enumOrDefault(fields["displayContrast"], base.displayContrast),
                dotGridDensity = enumOrDefault(fields["dotGridDensity"], base.dotGridDensity),
                homeLayoutMode = enumOrDefault(fields["homeLayoutMode"], base.homeLayoutMode),
                pinnedComponents = pinned,
                guardedComponents = guarded,
                hiddenComponents = hidden,
                folders = HomeFolderCodec.decode(str("folders", "")),
                appAliases = AppAliasCodec.decode(str("appAliases", "")),
                customAppGlyphs = AppAliasCodec.decode(str("customAppGlyphs", "")),
                showNotificationDots = bool("showNotificationDots", base.showNotificationDots),
                frictionMode = enumOrDefault(fields["frictionMode"], base.frictionMode),
                frictionCodeLength = int("frictionCodeLength", base.frictionCodeLength).coerceIn(4, 8),
                frictionCooldownSeconds = int("frictionCooldownSeconds", base.frictionCooldownSeconds).coerceIn(0, 10),
                intentBudgetEnabled = bool("intentBudgetEnabled", base.intentBudgetEnabled),
                defaultBudgetMinutes = int("defaultBudgetMinutes", base.defaultBudgetMinutes),
                workProfileEnabled = bool("workProfileEnabled", base.workProfileEnabled),
                workStartMinute = int("workStartMinute", base.workStartMinute).coerceIn(0, 1439),
                workEndMinute = int("workEndMinute", base.workEndMinute).coerceIn(0, 1439),
                workThemeId = enumOrDefault(fields["workThemeId"], base.workThemeId),
                nightDetoxEnabled = bool("nightDetoxEnabled", base.nightDetoxEnabled),
                nightDetoxStartMinute = int("nightDetoxStartMinute", base.nightDetoxStartMinute).coerceIn(0, 1439),
                nightDetoxEndMinute = int("nightDetoxEndMinute", base.nightDetoxEndMinute).coerceIn(0, 1439),
                nightDetoxThemeId = enumOrDefault(fields["nightDetoxThemeId"], base.nightDetoxThemeId),
                use24HourClock = bool("use24HourClock", base.use24HourClock),
                showClockWidget = bool("showClockWidget", base.showClockWidget),
                showTelemetryWidget = bool("showTelemetryWidget", base.showTelemetryWidget),
                showWidgetBay = bool("showWidgetBay", base.showWidgetBay),
                enabledWidgets = parsedWidgets,
                showPixelGridOverlay = bool("showPixelGridOverlay", base.showPixelGridOverlay),
                autoFocusSearchInDrawer = bool("autoFocusSearchInDrawer", base.autoFocusSearchInDrawer),
                autoLaunchSingleMatch = bool("autoLaunchSingleMatch", base.autoLaunchSingleMatch),
                swipeDownAction = enumOrDefault(fields["swipeDownAction"], base.swipeDownAction),
                doubleTapAction = enumOrDefault(fields["doubleTapAction"], base.doubleTapAction),
                swipeLeftAction = enumOrDefault(fields["swipeLeftAction"], base.swipeLeftAction),
                swipeRightAction = enumOrDefault(fields["swipeRightAction"], base.swipeRightAction),
                hapticsEnabled = bool("hapticsEnabled", base.hapticsEnabled),
                retroSoundsEnabled = bool("retroSoundsEnabled", base.retroSoundsEnabled),
                litePerformanceMode = bool("litePerformanceMode", base.litePerformanceMode),
                weatherCity = str("weatherCity", base.weatherCity),
                weatherLatitude = dbl("weatherLatitude", base.weatherLatitude),
                weatherLongitude = dbl("weatherLongitude", base.weatherLongitude),
                weatherUseFahrenheit = bool("weatherUseFahrenheit", base.weatherUseFahrenheit),
                worldClockZoneId = str("worldClockZoneId", base.worldClockZoneId),
                worldClockCode = str("worldClockCode", base.worldClockCode),
                habits = HabitCodec.decode(str("habits", "")),
                countdownTitle = str("countdownTitle", base.countdownTitle),
                countdownTargetIsoDate = str("countdownTargetIsoDate", base.countdownTargetIsoDate),
                dailyStepGoal = int("dailyStepGoal", base.dailyStepGoal).coerceIn(1000, 50000),
                focusMinutes = int("focusMinutes", base.focusMinutes).coerceIn(5, 90),
                focusLockEnabled = bool("focusLockEnabled", base.focusLockEnabled),
                checklistItems = ChecklistCodec.decode(str("checklistItems", "")),
                aiServices = AiQuotaCodec.decode(str("aiServices", "")),
                aiQuotaSyncUrl = str("aiQuotaSyncUrl", base.aiQuotaSyncUrl),
                wallpaperStyle = enumOrDefault(fields["wallpaperStyle"], base.wallpaperStyle),
                homeBackdropMode = enumOrDefault(fields["homeBackdropMode"], base.homeBackdropMode),
                wallpaperShowFrameMarks = bool("wallpaperShowFrameMarks", base.wallpaperShowFrameMarks),
                wallpaperInteractiveRipples = bool("wallpaperInteractiveRipples", base.wallpaperInteractiveRipples),
                wallpaperAutoSyncStatic = bool("wallpaperAutoSyncStatic", base.wallpaperAutoSyncStatic),
                keyboardDefaultLanguage = enumOrDefault(fields["keyboardDefaultLanguage"], base.keyboardDefaultLanguage),
                keyboardShowNumberRow = bool("keyboardShowNumberRow", base.keyboardShowNumberRow),
                keyboardPersianDigits = bool("keyboardPersianDigits", base.keyboardPersianDigits),
                keyboardHeightPreset = enumOrDefault(fields["keyboardHeightPreset"], base.keyboardHeightPreset),
                keyboardSoundEnabled = bool("keyboardSoundEnabled", base.keyboardSoundEnabled),
                keyboardHapticsEnabled = bool("keyboardHapticsEnabled", base.keyboardHapticsEnabled),
                keyboardShowDotBackdrop = bool("keyboardShowDotBackdrop", base.keyboardShowDotBackdrop),
                keyboardAutoCapitalize = bool("keyboardAutoCapitalize", base.keyboardAutoCapitalize),
                calendarDisplayMode = enumOrDefault(fields["calendarDisplayMode"], base.calendarDisplayMode),
                systemThemeSyncEnabled = bool("systemThemeSyncEnabled", base.systemThemeSyncEnabled),
                systemDayThemeId = enumOrDefault(fields["systemDayThemeId"], base.systemDayThemeId),
                systemNightThemeId = enumOrDefault(fields["systemNightThemeId"], base.systemNightThemeId),
                preferNativeMonochromeIcons = bool("preferNativeMonochromeIcons", base.preferNativeMonochromeIcons),
                dynamicIconsEnabled = bool("dynamicIconsEnabled", base.dynamicIconsEnabled),
                selectedIconPackPackage = str("selectedIconPackPackage", base.selectedIconPackPackage),
                bottomDockMode = enumOrDefault(fields["bottomDockMode"], base.bottomDockMode),
                homePressAction = enumOrDefault(fields["homePressAction"], base.homePressAction),
                pinnedShortcuts = PinnedShortcutCodec.decode(str("pinnedShortcuts", "")),
                homeClockStyle = enumOrDefault(fields["homeClockStyle"], base.homeClockStyle),
                lunarDialFaceMode = enumOrDefault(fields["lunarDialFaceMode"], base.lunarDialFaceMode),
                hasCompletedSetupWizard = true,
                hasSeededDefaults = true
            )
        }

    private fun quote(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (c in value) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(c)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun parseFlatJsonObject(raw: String): Map<String, String> {
        val s = raw.trim()
        require(s.startsWith("{") && s.endsWith("}")) { "INVALID JSON OBJECT" }
        val result = LinkedHashMap<String, String>()
        var i = 1
        val n = s.length - 1

        fun skipWs() {
            while (i < n && s[i].isWhitespace()) i++
        }

        fun readQuotedString(): String {
            require(i < n && s[i] == '"') { "EXPECTED QUOTE AT $i" }
            i++
            val sb = StringBuilder()
            while (i < n) {
                val c = s[i++]
                if (c == '\\' && i < n) {
                    when (val esc = s[i++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        else -> sb.append(esc)
                    }
                } else if (c == '"') {
                    return sb.toString()
                } else {
                    sb.append(c)
                }
            }
            error("UNTERMINATED JSON STRING")
        }

        while (i < n) {
            skipWs()
            if (i >= n) break
            if (s[i] == ',') {
                i++
                continue
            }
            val key = readQuotedString()
            skipWs()
            require(i < n && s[i] == ':') { "EXPECTED COLON AFTER $key" }
            i++
            skipWs()
            val value = if (i < n && s[i] == '"') {
                readQuotedString()
            } else {
                val start = i
                while (i < n && s[i] != ',' && !s[i].isWhitespace()) i++
                s.substring(start, i)
            }
            result[key] = value
        }
        return result
    }

    private inline fun <reified T : Enum<T>> enumOrNull(raw: String?): T? =
        if (raw.isNullOrBlank()) null else runCatching { enumValueOf<T>(raw) }.getOrNull()

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T =
        enumOrNull<T>(raw) ?: fallback
}
