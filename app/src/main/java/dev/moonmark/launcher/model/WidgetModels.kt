package dev.moonmark.launcher.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class HomeWidgetType(
    val displayName: String,
    val shortCode: String,
    val subtitle: String
) {
    WEATHER_WORLD_CLOCK("WEATHER // WORLD", "WTH", "Live Open-Meteo pixel weather & dual clock"),
    AI_QUOTA("AI // QUOTA", "AI", "Claude, ChatGPT, Antigravity & Grok subscriptions"),
    HABITS_MATRIX("DAILY HABITS", "HBT", "7-day dot-matrix streak tracker"),
    CALENDAR_COUNTDOWN("AGENDA // D-DAY", "CAL", "Upcoming events & milestone countdown"),
    PEDOMETER_SCREENTIME("STEPS // SCREEN", "FIT", "Dot-matrix pedometer & daily screen time"),
    HARDWARE_CONTROLS("HARDWARE DECK", "HW", "Torch, ringer profile, volume & quick panels"),
    FOCUS_POMODORO("POMODORO FOCUS", "FOC", "Deep-work timer with optional friction lock"),
    PIXEL_COMPASS("DOT COMPASS", "CMP", "Real-time magnetic heading dial"),
    MEDIA_DECK("MEDIA DECK", "MED", "Transport keys & live playing metadata"),
    CHECKLIST("NOTES // TASKS", "CHK", "Quick inline micro-checklist"),
    NATIVE_WIDGET("ANDROID WIDGET", "EXT", "Host any third-party Android widget inside MOONMARK")
}

@Immutable
data class HabitItem(
    val id: String,
    val title: String,
    val completedDates: Set<String> = emptySet(),
    val createdAt: Long = 0L
)

object HabitLogic {

    fun isCompletedOn(habit: HabitItem, date: LocalDate): Boolean {
        return date.toString() in habit.completedDates
    }

    fun toggleDate(habit: HabitItem, date: LocalDate): HabitItem {
        val key = date.toString()
        val updated = habit.completedDates.toMutableSet()
        if (!updated.add(key)) {
            updated.remove(key)
        }
        return habit.copy(completedDates = updated)
    }

    /**
     * Computes consecutive day streak up to [today] (or [today] minus 1 if today isn't checked yet).
     */
    fun currentStreak(habit: HabitItem, today: LocalDate): Int {
        if (habit.completedDates.isEmpty()) return 0
        var cursor = if (today.toString() in habit.completedDates) today else today.minusDays(1)
        var streak = 0
        while (cursor.toString() in habit.completedDates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * Returns 7 booleans ordered oldest -> today for the 7-day dot-matrix strip.
     */
    fun lastSevenDays(habit: HabitItem, today: LocalDate): List<Boolean> {
        return (6 downTo 0).map { offset ->
            today.minusDays(offset.toLong()).toString() in habit.completedDates
        }
    }
}

object HabitCodec {
    private const val FIELD_SEP = '\t'
    private const val RECORD_SEP = '\n'

    fun encode(items: List<HabitItem>): String {
        if (items.isEmpty()) return ""
        return items.joinToString(RECORD_SEP.toString()) { item ->
            val dates = item.completedDates.sorted().takeLast(60).joinToString(",")
            "${escape(item.id)}$FIELD_SEP${escape(item.title)}$FIELD_SEP$dates$FIELD_SEP${item.createdAt}"
        }
    }

    fun decode(raw: String): List<HabitItem> {
        if (raw.isBlank()) return emptyList()
        return raw.split(RECORD_SEP)
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split(FIELD_SEP, limit = 4)
                if (parts.size < 4) return@mapNotNull null
                val dates = parts[2].split(",").filter { it.isNotBlank() }.toSet()
                HabitItem(
                    id = unescape(parts[0]),
                    title = unescape(parts[1]),
                    completedDates = dates,
                    createdAt = parts[3].toLongOrNull() ?: 0L
                )
            }
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "")

    private fun unescape(value: String): String {
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    '\\' -> sb.append('\\')
                    't' -> sb.append('\t')
                    'n' -> sb.append('\n')
                    else -> sb.append(value[i + 1])
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }
}

object CountdownLogic {
    fun daysRemaining(targetIsoDate: String, today: LocalDate): Long? {
        val parsed = runCatching { LocalDate.parse(targetIsoDate) }.getOrNull() ?: return null
        return ChronoUnit.DAYS.between(today, parsed)
    }

    fun formatBadge(days: Long?): String = when {
        days == null -> "D---"
        days > 0L -> "D-$days"
        days == 0L -> "D-DAY"
        else -> "D+${-days}"
    }
}

enum class WeatherCondition(val label: String) {
    CLEAR("CLEAR SKY"),
    PARTLY_CLOUDY("PARTLY CLOUDY"),
    CLOUDY("OVERCAST"),
    FOG("FOG / HAZE"),
    DRIZZLE("LIGHT DRIZZLE"),
    RAIN("RAIN"),
    SNOW("SNOWFALL"),
    STORM("THUNDERSTORM");

    companion object {
        fun fromWmoCode(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            51, 53, 55, 56, 57 -> DRIZZLE
            61, 63, 65, 66, 67, 80, 81, 82 -> RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> STORM
            else -> CLOUDY
        }
    }
}

@Immutable
data class WeatherSnapshot(
    val cityName: String = "LONDON",
    val tempCelsius: Double = 14.0,
    val tempMaxCelsius: Double = 17.0,
    val tempMinCelsius: Double = 9.0,
    val humidityPercent: Int = 62,
    val weatherCode: Int = 2,
    val updatedAtMs: Long = 0L,
    val isLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null
) {
    val condition: WeatherCondition
        get() = WeatherCondition.fromWmoCode(weatherCode)

    fun formattedTemp(fahrenheit: Boolean): String {
        val value = if (fahrenheit) (tempCelsius * 9.0 / 5.0) + 32.0 else tempCelsius
        val unit = if (fahrenheit) "F" else "C"
        return "${kotlin.math.round(value).toInt()}°$unit"
    }

    fun formattedRange(fahrenheit: Boolean): String {
        val hi = if (fahrenheit) (tempMaxCelsius * 9.0 / 5.0) + 32.0 else tempMaxCelsius
        val lo = if (fahrenheit) (tempMinCelsius * 9.0 / 5.0) + 32.0 else tempMinCelsius
        return "H:${kotlin.math.round(hi).toInt()}° L:${kotlin.math.round(lo).toInt()}°"
    }
}

@Immutable
data class CityPreset(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

@Immutable
data class WorldClockZone(
    val shortCode: String,
    val label: String,
    val zoneId: String
)

object PresetLocations {
    val cities = listOf(
        CityPreset("LONDON", 51.5072, -0.1276),
        CityPreset("TEHRAN", 35.6892, 51.3890),
        CityPreset("NEW YORK", 40.7128, -74.0060),
        CityPreset("TOKYO", 35.6762, 139.6503),
        CityPreset("BERLIN", 52.5200, 13.4050),
        CityPreset("DUBAI", 25.2048, 55.2708),
        CityPreset("SAN FRANCISCO", 37.7749, -122.4194),
        CityPreset("TORONTO", 43.6532, -79.3832)
    )

    val worldClocks = listOf(
        WorldClockZone("UTC", "UTC / GMT", "UTC"),
        WorldClockZone("LON", "LONDON", "Europe/London"),
        WorldClockZone("NYC", "NEW YORK", "America/New_York"),
        WorldClockZone("TEH", "TEHRAN", "Asia/Tehran"),
        WorldClockZone("BER", "BERLIN", "Europe/Berlin"),
        WorldClockZone("TYO", "TOKYO", "Asia/Tokyo"),
        WorldClockZone("DXB", "DUBAI", "Asia/Dubai"),
        WorldClockZone("SFO", "SAN FRANCISCO", "America/Los_Angeles")
    )
}

@Immutable
data class CalendarEventItem(
    val id: Long,
    val title: String,
    val timeLabel: String,
    val dayLabel: String
)

@Immutable
data class AgendaSnapshot(
    val events: List<CalendarEventItem> = emptyList(),
    val hasCalendarPermission: Boolean = false
)

@Immutable
data class AppUsageItem(
    val packageName: String,
    val label: String,
    val minutes: Long
)

@Immutable
data class HealthUsageSnapshot(
    val stepsToday: Int = 0,
    val hasStepSensor: Boolean = false,
    val hasActivityPermission: Boolean = false,
    val screenTimeMinutes: Long = 0L,
    val topApps: List<AppUsageItem> = emptyList(),
    val hasUsagePermission: Boolean = false
) {
    val estimatedKcal: Int
        get() = (stepsToday * 0.04f).toInt()
}

enum class RingerProfile(val shortLabel: String) {
    RING("RING"),
    VIBRATE("VIB"),
    SILENT("MUTE")
}

@Immutable
data class HardwareControlSnapshot(
    val torchAvailable: Boolean = false,
    val torchOn: Boolean = false,
    val ringerProfile: RingerProfile = RingerProfile.RING,
    val mediaVolumePercent: Int = 50
)

@Immutable
data class FocusTimerSnapshot(
    val focusDurationMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isBreakPhase: Boolean = false,
    val completedSessions: Int = 0
) {
    val formattedRemaining: String
        get() {
            val mins = (remainingSeconds / 60).coerceAtLeast(0)
            val secs = (remainingSeconds % 60).coerceAtLeast(0)
            return String.format("%02d:%02d", mins, secs)
        }

    val progress: Float
        get() {
            val total = if (isBreakPhase) 5 * 60 else (focusDurationMinutes * 60).coerceAtLeast(60)
            return (1f - (remainingSeconds.toFloat() / total.toFloat())).coerceIn(0f, 1f)
        }
}

@Immutable
data class CompassSnapshot(
    val azimuthDegrees: Float = 0f,
    val hasSensor: Boolean = false
) {
    val cardinalLabel: String
        get() {
            val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            val norm = ((azimuthDegrees % 360f) + 360f) % 360f
            val idx = (((norm + 22.5f) / 45f).toInt()) % 8
            return dirs[idx]
        }
}
