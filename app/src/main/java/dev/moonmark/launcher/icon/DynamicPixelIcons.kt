package dev.moonmark.launcher.icon

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.moonmark.launcher.domain.PersianCalendarLogic
import dev.moonmark.launcher.model.AppEntry
import dev.moonmark.launcher.model.CalendarDisplayMode
import dev.moonmark.launcher.theme.LocalLauncherFonts
import dev.moonmark.launcher.theme.LocalLauncherPalette
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class DynamicIconKind {
    NONE,
    CALENDAR,
    CLOCK
}

/**
 * Shared minute-resolution clock/date state provided once at LauncherRoot so Dynamic Calendar &
 * Clock icons update live without spawning per-icon coroutines or waking up in background.
 */
@Immutable
data class DynamicIconTime(
    val date: LocalDate = LocalDate.now(),
    val hour: Int = LocalTime.now().hour,
    val minute: Int = LocalTime.now().minute
)

val LocalDynamicIconTime = compositionLocalOf { DynamicIconTime() }

object DynamicIconLogic {
    fun detect(app: AppEntry): DynamicIconKind {
        val token = "${app.packageName.lowercase()} ${app.label.lowercase()}"
        return when {
            "calendar" in token || "تقویم" in token -> DynamicIconKind.CALENDAR
            "deskclock" in token || ".clock" in token || token.endsWith(" clock") || app.label.equals("Clock", ignoreCase = true) -> DynamicIconKind.CLOCK
            else -> DynamicIconKind.NONE
        }
    }
}

@Composable
fun DynamicCalendarIconContent(
    calendarMode: CalendarDisplayMode,
    size: Dp
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val today = LocalDynamicIconTime.current.date
    val dayNumber = if (calendarMode == CalendarDisplayMode.SHAMSI) {
        PersianCalendarLogic.fromGregorian(today).day
    } else {
        today.dayOfMonth
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding((size.value * 0.14f).dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height((size.value * 0.20f).coerceAtLeast(5f).dp)
                .background(palette.accent)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = String.format(Locale.US, "%02d", dayNumber),
                fontFamily = fonts.displayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp,
                color = palette.ink,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DynamicClockIconContent(size: Dp) {
    val palette = LocalLauncherPalette.current
    val clockTime = LocalDynamicIconTime.current
    val hourAngle = (((clockTime.hour % 12) + clockTime.minute / 60f) / 12f) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
    val minuteAngle = (clockTime.minute / 60f) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .padding((size.value * 0.14f).dp)
    ) {
        val cx = this.size.width * 0.5f
        val cy = this.size.height * 0.5f
        val radius = minOf(cx, cy) * 0.92f

        // 12 precision tick dots
        for (i in 0 until 12) {
            val a = (i / 12f) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
            val isCardinal = i % 3 == 0
            val rDot = if (isCardinal) radius * 0.095f else radius * 0.055f
            val px = cx + cos(a) * (radius * 0.88f)
            val py = cy + sin(a) * (radius * 0.88f)
            drawCircle(
                color = if (isCardinal) palette.ink else palette.inkMuted,
                radius = rDot.coerceAtLeast(1f),
                center = Offset(px, py)
            )
        }

        // Hour hand
        drawLine(
            color = palette.ink,
            start = Offset(cx, cy),
            end = Offset(cx + cos(hourAngle) * radius * 0.46f, cy + sin(hourAngle) * radius * 0.46f),
            strokeWidth = (radius * 0.13f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round
        )

        // Minute hand
        drawLine(
            color = palette.ink,
            start = Offset(cx, cy),
            end = Offset(cx + cos(minuteAngle) * radius * 0.70f, cy + sin(minuteAngle) * radius * 0.70f),
            strokeWidth = (radius * 0.09f).coerceAtLeast(1.4f),
            cap = StrokeCap.Round
        )

        // Signal Red / Accent center pin
        drawCircle(
            color = palette.accent,
            radius = (radius * 0.12f).coerceAtLeast(1.8f),
            center = Offset(cx, cy)
        )
    }
}
