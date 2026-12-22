package dev.moonmark.launcher.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import dev.moonmark.launcher.model.AgendaSnapshot
import dev.moonmark.launcher.model.CalendarEventItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class CalendarRepository(private val context: Context) {

    fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadUpcomingEvents(
        use24Hour: Boolean,
        maxEvents: Int = 3
    ): AgendaSnapshot = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) {
            return@withContext AgendaSnapshot(
                events = emptyList(),
                hasCalendarPermission = false
            )
        }

        val nowMs = System.currentTimeMillis()
        val endMs = nowMs + 48L * 60L * 60L * 1000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, nowMs)
        ContentUris.appendId(builder, endMs)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY
        )

        val events = mutableListOf<CalendarEventItem>()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val timeFmt = DateTimeFormatter.ofPattern(
            if (use24Hour) "HH:mm" else "hh:mm a",
            Locale.US
        )

        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext() && events.size < maxEvents) {
                    val id = cursor.getLong(0)
                    val title = cursor.getString(1)?.trim().takeUnless { it.isNullOrEmpty() } ?: "EVENT"
                    val beginMs = cursor.getLong(2)
                    val allDay = cursor.getInt(3) == 1

                    val startZdt = Instant.ofEpochMilli(beginMs).atZone(
                        if (allDay) java.time.ZoneOffset.UTC else zone
                    )
                    val eventDate = startZdt.toLocalDate()
                    // In positive UTC offsets (e.g. UTC+3:30), yesterday's UTC all-day event overlaps early morning local time
                    if (allDay && eventDate < today) continue
                    val dayLabel = when {
                        eventDate == today -> "TODAY"
                        eventDate == today.plusDays(1) -> "TMRW"
                        else -> eventDate.format(DateTimeFormatter.ofPattern("EEE", Locale.US)).uppercase(Locale.US)
                    }
                    val timeLabel = if (allDay) "ALL DAY" else startZdt.format(timeFmt).uppercase(Locale.US)
                    events.add(
                        CalendarEventItem(
                            id = id,
                            title = title,
                            timeLabel = timeLabel,
                            dayLabel = dayLabel
                        )
                    )
                }
            }
        }

        val eventDatesIso = HashSet<String>(32)
        runCatching {
            val monthStartMs = today.minusDays(15).atStartOfDay(zone).toInstant().toEpochMilli()
            val monthEndMs = today.plusDays(45).atStartOfDay(zone).toInstant().toEpochMilli()
            val monthUri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(monthUri, monthStartMs)
            ContentUris.appendId(monthUri, monthEndMs)
            context.contentResolver.query(
                monthUri.build(),
                arrayOf(CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val beginMs = cursor.getLong(0)
                    val allDay = cursor.getInt(1) == 1
                    val eventDate = Instant.ofEpochMilli(beginMs).atZone(
                        if (allDay) java.time.ZoneOffset.UTC else zone
                    ).toLocalDate()
                    eventDatesIso.add(eventDate.toString())
                }
            }
        }

        AgendaSnapshot(
            events = events,
            eventDatesIso = eventDatesIso,
            hasCalendarPermission = true
        )
    }
}
