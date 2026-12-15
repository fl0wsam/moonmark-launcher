package dev.moonmark.launcher.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Immutable
import dev.moonmark.launcher.domain.PersianCalendarLogic
import dev.moonmark.launcher.model.CalendarDisplayMode
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
data class TelemetrySnapshot(
    val hoursMinutes: String = "00:00",
    val amPm: String = "",
    val seconds: String = "",
    val dayOfWeekShort: String = "MON",
    val dateLabel: String = "01 JAN",
    val shamsiDateLabel: String = "",
    val shamsiDayOfMonth: Int = 1,
    val gregorianDayOfMonth: Int = 1,
    val currentHour: Int = 10,
    val currentMinute: Int = 10,
    val dayOfYearLabel: String = "D001",
    val dayProgress: Float = 0.5f,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false
)

class SystemTelemetryRepository(private val context: Context) {

    /**
     * Observes clock & battery telemetry.
     * When [liveSeconds] is false (Lite Mode or backgrounded), uses zero polling coroutines
     * and wakes strictly on Android's native [Intent.ACTION_TIME_TICK] (once per minute).
     */
    fun observeTelemetry(
        use24Hour: Boolean,
        liveSeconds: Boolean = true,
        calendarMode: CalendarDisplayMode = CalendarDisplayMode.GREGORIAN
    ): Flow<TelemetrySnapshot> = callbackFlow {
        var batteryPct = readCurrentBatteryPercent()
        var charging = readCurrentChargingState()

        fun emitNow() {
            trySend(buildSnapshot(use24Hour, liveSeconds, calendarMode, batteryPct, charging))
        }

        emitNow()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                        val nextPct = if (level >= 0 && scale > 0) {
                            ((level * 100f) / scale).toInt().coerceIn(0, 100)
                        } else {
                            batteryPct
                        }
                        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                        val nextCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL
                        if (nextPct != batteryPct || nextCharging != charging) {
                            batteryPct = nextPct
                            charging = nextCharging
                            emitNow()
                        }
                    }

                    Intent.ACTION_TIME_TICK,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    Intent.ACTION_DATE_CHANGED -> emitNow()
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        context.registerReceiver(receiver, filter)

        val ticker = if (liveSeconds) {
            launch {
                while (isActive) {
                    delay(1_000L)
                    emitNow()
                }
            }
        } else {
            null
        }

        awaitClose {
            ticker?.cancel()
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    private fun readCurrentBatteryPercent(): Int {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 85
    }

    private fun readCurrentChargingState(): Boolean {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun buildSnapshot(
        use24Hour: Boolean,
        liveSeconds: Boolean,
        calendarMode: CalendarDisplayMode,
        batteryPercent: Int,
        isCharging: Boolean
    ): TelemetrySnapshot {
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val shamsi = PersianCalendarLogic.fromGregorian(today)
        val timeFmt = if (use24Hour) FMT_24H else FMT_12H
        val amPm = if (use24Hour) "" else now.format(FMT_AMPM).uppercase(Locale.US)
        val seconds = if (liveSeconds) String.format(Locale.US, "%02d", now.second) else ""
        val gregDow = now.format(FMT_DOW).uppercase(Locale.US)
        val gregDate = now.format(FMT_DATE).uppercase(Locale.US)
        val shamsiShort = PersianCalendarLogic.formatCompactShort(today)
        val shamsiFull = PersianCalendarLogic.formatCompactLatin(today)

        val dow = when (calendarMode) {
            CalendarDisplayMode.SHAMSI -> PersianCalendarLogic.weekdayShortLatin(today.dayOfWeek)
            else -> gregDow
        }
        val dateLabel = when (calendarMode) {
            CalendarDisplayMode.GREGORIAN -> gregDate
            CalendarDisplayMode.SHAMSI -> shamsiFull
            CalendarDisplayMode.DUAL -> "$shamsiShort // $gregDate"
        }

        val dayOfYear = String.format(Locale.US, "D%03d", now.dayOfYear)
        val minutesPassed = now.hour * 60 + now.minute
        val progress = (minutesPassed / 1440f).coerceIn(0f, 1f)

        return TelemetrySnapshot(
            hoursMinutes = now.format(timeFmt),
            amPm = amPm,
            seconds = seconds,
            dayOfWeekShort = dow,
            dateLabel = dateLabel,
            shamsiDateLabel = PersianCalendarLogic.formatPersian(today),
            shamsiDayOfMonth = shamsi.day,
            gregorianDayOfMonth = today.dayOfMonth,
            currentHour = now.hour,
            currentMinute = now.minute,
            dayOfYearLabel = dayOfYear,
            dayProgress = progress,
            batteryPercent = batteryPercent,
            isCharging = isCharging
        )
    }

    companion object {
        private val FMT_24H: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        private val FMT_12H: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm", Locale.US)
        private val FMT_AMPM: DateTimeFormatter = DateTimeFormatter.ofPattern("a", Locale.US)
        private val FMT_DOW: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.US)
        private val FMT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM", Locale.US)
    }
}
