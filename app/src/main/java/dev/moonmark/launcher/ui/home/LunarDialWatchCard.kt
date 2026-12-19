package dev.moonmark.launcher.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.moonmark.launcher.domain.LunarDialMath
import dev.moonmark.launcher.domain.MoonPhaseLogic
import dev.moonmark.launcher.model.LunarDialComplication
import dev.moonmark.launcher.model.LunarDialFaceMode
import dev.moonmark.launcher.theme.OrbitalStripeColors
import dev.moonmark.launcher.theme.LauncherPalette
import dev.moonmark.launcher.theme.LocalLauncherFonts
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.ui.LauncherUiState
import dev.moonmark.launcher.ui.LocalFocusTimerFlow
import dev.moonmark.launcher.ui.LocalTelemetryFlow
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Signature 4-band Moonmark orbital telemetry stripe (Blue / Gold / Orange / Red).
 */
@Composable
fun OrbitalStripeBar(
    modifier: Modifier = Modifier,
    height: Dp = 3.dp
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        OrbitalStripeColors.Stripe.forEach { bandColor ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .background(bandColor)
            )
        }
    }
}

/**
 * Interactive Lunar Orbital Watch Instrument for MOONMARK Home.
 * Features:
 * - Precision analog hands (White Hour, Orbital Blue Minute, Crimson Red Second)
 * - Dual curved O2/PWR & STEP/DAY telemetry arcs along the circular bezel
 * - 3 tap-to-cycle faces: INSTRUMENT DIAL, ORBITAL SCANNER, and MOONMARK EMBLEM
 * - Flanking telemetry deck readouts (LOCAL, UT, PWR, DATE/SHAMSI, TEMP, STEPS)
 */
@Composable
fun LunarDialWatchCard(
    state: LauncherUiState,
    onCycleWatchFace: () -> Unit,
    onCycleComplication: () -> Unit = {},
    onToggleClockStyle: () -> Unit,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val haptics = LocalHapticFeedback.current
    val settings = state.settings
    val t by LocalTelemetryFlow.current.collectAsStateWithLifecycle()
    val faceMode = settings.lunarDialFaceMode
    val complication = settings.lunarDialComplication

    val utString = remember(t.hoursMinutes) { LunarDialMath.formatUniversalTime() }
    val moonPhase = remember(t.dayOfYearLabel, t.currentHour) { MoonPhaseLogic.compute() }
    val secondInt = t.seconds.toIntOrNull() ?: 0
    val handAngles = remember(t.currentHour, t.currentMinute, secondInt) {
        LunarDialMath.computeHandAngles(t.currentHour, t.currentMinute, secondInt)
    }
    val orbitAngles = remember(t.currentHour, t.currentMinute, t.dayProgress) {
        LunarDialMath.computeOrbitAngles(t.currentHour, t.currentMinute, t.dayProgress)
    }

    val batteryFraction = (t.batteryPercent / 100f).coerceIn(0f, 1f)
    val stepFraction = if (state.healthUsage.stepsToday > 0 && settings.dailyStepGoal > 0) {
        (state.healthUsage.stepsToday.toFloat() / settings.dailyStepGoal.toFloat()).coerceIn(0f, 1f)
    } else {
        t.dayProgress
    }
    val tempLabel = if (state.weather.isLoaded) {
        val temp = if (settings.weatherUseFahrenheit) {
            ((state.weather.tempCelsius * 9.0 / 5.0) + 32.0).roundToInt()
        } else {
            state.weather.tempCelsius.roundToInt()
        }
        val unit = if (settings.weatherUseFahrenheit) "F" else "C"
        "$temp°$unit // ${settings.weatherCity}"
    } else {
        "1.00G // O2 OK"
    }
    val activityLabel = if (state.healthUsage.stepsToday > 0) {
        "${state.healthUsage.stepsToday} STP"
    } else {
        "${settings.impulsesResistedToday} RES"
    }

    var dragX by remember { mutableFloatStateOf(0f) }
    val currentSwipeLeft by rememberUpdatedState(onSwipeLeft)
    val currentSwipeRight by rememberUpdatedState(onSwipeRight)
    val swipeThresholdPx = with(LocalDensity.current) { 42.dp.toPx() }
    val cachedTriPath = remember { Path() }
    val cachedStarPath = remember { Path() }

    MonoCard(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(swipeThresholdPx) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onHorizontalDrag = { _, amount -> dragX += amount },
                    onDragEnd = {
                        if (abs(dragX) > swipeThresholdPx) {
                            if (dragX < 0f) currentSwipeLeft() else currentSwipeRight()
                        }
                    }
                )
            },
        emphasized = true,
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)
    ) {
        // Header telemetry bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Mini 4-color orbital badge block
                Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                    OrbitalStripeColors.Stripe.forEach { c ->
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(10.dp)
                                .background(c)
                        )
                    }
                }
                Text(
                    text = "MOONMARK // ${faceMode.displayName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Subtle face-cycle indicator dots (DIAL / ORB / MRK)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(end = 2.dp)
                ) {
                    LunarDialFaceMode.entries.forEach { m ->
                        Box(
                            modifier = Modifier
                                .size(if (m == faceMode) 6.dp else 4.dp)
                                .clip(CircleShape)
                                .background(if (m == faceMode) palette.accent else palette.borderStrong)
                        )
                    }
                }
                MonoHardwareKey(
                    label = "FACE",
                    onClick = onCycleWatchFace,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
                MonoHardwareKey(
                    label = "DIG",
                    onClick = onToggleClockStyle,
                    compact = true,
                    hapticsEnabled = settings.hapticsEnabled
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        // Main Instrument Cluster: Left Flight Readouts | Center Lunar Watch Dial | Right Telemetry
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Readout Stack (LOCAL / UT / O2-PWR)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Column {
                    Text(
                        text = "LOCAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = t.hoursMinutes,
                            fontFamily = fonts.displayFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.ink,
                            maxLines = 1
                        )
                        if (t.seconds.isNotEmpty()) {
                            Text(
                                text = ":${t.seconds}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.telemetryRedText,
                                modifier = Modifier.padding(bottom = 3.dp, start = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = utString,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 1
                    )
                }

                Column {
                    Text(
                        text = if (t.isCharging) "O2 // CHG" else "O2 // PWR",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (t.batteryPercent <= 20) palette.telemetryRedText else palette.telemetryBlueText
                    )
                    Text(
                        text = "${t.batteryPercent}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.ink
                    )
                }
            }

            // Center Interactive Lunar Watch Dial (drawBehind keeps ripple visible on top)
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(118.dp)
                    .clip(CircleShape)
                    .drawBehind {
                        drawLunarDial(
                            palette = palette,
                            faceMode = faceMode,
                            hourDeg = handAngles.hourDeg,
                            minuteDeg = handAngles.minuteDeg,
                            secondDeg = handAngles.secondDeg,
                            showSeconds = t.seconds.isNotEmpty() && !settings.litePerformanceMode,
                            batteryFraction = batteryFraction,
                            isCharging = t.isCharging,
                            activityFraction = stepFraction,
                            hourOrbitDeg = orbitAngles.hourOrbitDeg,
                            minuteOrbitDeg = orbitAngles.minuteOrbitDeg,
                            dayOrbitDeg = orbitAngles.dayOrbitDeg,
                            triPath = cachedTriPath,
                            starPath = cachedStarPath
                        )
                    }
                    .semantics {
                        role = Role.Button
                        contentDescription = "Lunar watch face ${faceMode.displayName}. Tap to switch face."
                    }
                    .clickable {
                        if (settings.hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onCycleWatchFace()
                    }
            )

            // Right Readout Stack (DATE / ENV / STEP)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = t.dayOfWeekShort,
                        fontFamily = fonts.displayFamily,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                        maxLines = 1
                    )
                    Text(
                        text = t.dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = t.dayOfYearLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                        .semantics {
                            role = Role.Button
                            contentDescription = "Lunar Dial complication: ${complication.displayName}. Tap to switch."
                        }
                        .clickable {
                            if (settings.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onCycleComplication()
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    when (complication) {
                        LunarDialComplication.WEATHER -> {
                            Text(
                                text = tempLabel,
                                style = MaterialTheme.typography.labelSmall.forBilingualText(tempLabel),
                                color = palette.telemetryGoldText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activityLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink,
                                maxLines = 1
                            )
                        }
                        LunarDialComplication.MOON_PHASE -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                DotMatrixMoonBadge(
                                    cycleFraction = moonPhase.cycleFraction,
                                    size = 14.dp
                                )
                                Text(
                                    text = "${moonPhase.shortCode} ${moonPhase.illuminationPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.telemetryGoldText,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = String.format(java.util.Locale.US, "AGE %.1fD", moonPhase.ageDays),
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink,
                                maxLines = 1
                            )
                        }
                        LunarDialComplication.STEPS -> {
                            val pct = (stepFraction * 100f).roundToInt().coerceIn(0, 100)
                            Text(
                                text = "STEPS // $pct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.telemetryBlueText,
                                maxLines = 1
                            )
                            Text(
                                text = "${state.healthUsage.stepsToday}/${settings.dailyStepGoal / 1000}K",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink,
                                maxLines = 1
                            )
                        }
                        LunarDialComplication.AGENDA -> {
                            val nextEvt = state.agenda.events.firstOrNull()
                            val evtTitle = nextEvt?.title?.uppercase() ?: "AGENDA CLEAR"
                            Text(
                                text = nextEvt?.timeLabel ?: "CAL // NEXT",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.telemetryGoldText,
                                maxLines = 1
                            )
                            Text(
                                text = evtTitle,
                                style = MaterialTheme.typography.labelMedium.forBilingualText(evtTitle),
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LunarDialComplication.FOCUS -> {
                            val focusTimer by LocalFocusTimerFlow.current.collectAsStateWithLifecycle()
                            Text(
                                text = when {
                                    focusTimer.isRunning && focusTimer.isBreakPhase -> "BREAK LIVE"
                                    focusTimer.isRunning -> "FOCUS LIVE"
                                    else -> "FOCUS READY"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (focusTimer.isRunning) palette.telemetryRedText else palette.telemetryBlueText,
                                maxLines = 1
                            )
                            Text(
                                text = focusTimer.formattedRemaining,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.ink,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(7.dp))
        OrbitalStripeBar(height = 2.5.dp)
    }
}

private fun DrawScope.drawLunarDial(
    palette: LauncherPalette,
    faceMode: LunarDialFaceMode,
    hourDeg: Float,
    minuteDeg: Float,
    secondDeg: Float,
    showSeconds: Boolean,
    batteryFraction: Float,
    isCharging: Boolean,
    activityFraction: Float,
    hourOrbitDeg: Float,
    minuteOrbitDeg: Float,
    dayOrbitDeg: Float,
    triPath: Path,
    starPath: Path
) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val r = (minOf(size.width, size.height) * 0.5f) - 2.dp.toPx()

    // 1. Deep instrument housing disc + outer machined bezel
    drawCircle(color = palette.background, radius = r, center = Offset(cx, cy))
    drawCircle(
        color = palette.borderStrong,
        radius = r,
        center = Offset(cx, cy),
        style = Stroke(width = 1.6.dp.toPx())
    )

    // 2. Curved O2/PWR (left) and STEP/DAY (right) side gauge tracks + fills
    val arcR = r - 4.5.dp.toPx()
    val arcTopLeft = Offset(cx - arcR, cy - arcR)
    val arcSize = Size(arcR * 2f, arcR * 2f)
    val arcStroke = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Butt)

    // Left track (128..232 deg = 104 deg span)
    drawArc(
        color = palette.border,
        startAngle = 128f,
        sweepAngle = 104f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = arcStroke
    )
    val pwrSweep = LunarDialMath.gaugeArcSweepDeg(batteryFraction, 104f)
    val pwrColor = when {
        batteryFraction <= 0.20f -> OrbitalStripeColors.Red
        isCharging -> OrbitalStripeColors.Gold
        else -> OrbitalStripeColors.Blue
    }
    drawArc(
        color = pwrColor,
        startAngle = 232f - pwrSweep,
        sweepAngle = pwrSweep,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = arcStroke
    )

    // Right track (-52..+52 deg = 104 deg span)
    drawArc(
        color = palette.border,
        startAngle = -52f,
        sweepAngle = 104f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = arcStroke
    )
    val actSweep = LunarDialMath.gaugeArcSweepDeg(activityFraction, 104f)
    drawArc(
        color = OrbitalStripeColors.Orange,
        startAngle = 52f - actSweep,
        sweepAngle = actSweep,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = arcStroke
    )

    // 3. Graduated 60-tick aerospace bezel inside the O2/STEP ring
    val innerBezelR = r - 9.5.dp.toPx()
    drawCircle(
        color = palette.border,
        radius = innerBezelR,
        center = Offset(cx, cy),
        style = Stroke(width = 0.8.dp.toPx())
    )
    for (i in 0 until 60) {
        val rad = (i * 6f - 90f) * (PI.toFloat() / 180f)
        val isCardinal = i % 15 == 0
        val isHour = i % 5 == 0
        if (!isHour && i % 2 != 0) continue // Clean 30-tick aerospace ring without clutter
        val len = when {
            isCardinal -> 6.5.dp.toPx()
            isHour -> 4.2.dp.toPx()
            else -> 2.2.dp.toPx()
        }
        val tickColor = when {
            i == 0 -> OrbitalStripeColors.Red
            isCardinal -> palette.ink
            isHour -> palette.inkMuted
            else -> palette.borderStrong
        }
        val startR = innerBezelR - len
        drawLine(
            color = tickColor,
            start = Offset(cx + cos(rad) * startR, cy + sin(rad) * startR),
            end = Offset(cx + cos(rad) * innerBezelR, cy + sin(rad) * innerBezelR),
            strokeWidth = if (isCardinal) 1.8.dp.toPx() else 1.dp.toPx()
        )
    }

    // 12-o'clock Crimson triangle index marker (signature lunar bezel detail)
    val triY = cy - r + 2.5.dp.toPx()
    triPath.reset()
    triPath.moveTo(cx, triY + 4.5.dp.toPx())
    triPath.lineTo(cx - 3.dp.toPx(), triY)
    triPath.lineTo(cx + 3.dp.toPx(), triY)
    triPath.close()
    drawPath(triPath, color = OrbitalStripeColors.Red)

    // 4. Face-Specific Center Instrument
    val faceR = innerBezelR - 8.dp.toPx()
    when (faceMode) {
        LunarDialFaceMode.INSTRUMENT -> {
            // Subtle inner telemetry ring + crosshair
            drawCircle(
                color = palette.border.copy(alpha = 0.6f),
                radius = faceR * 0.56f,
                center = Offset(cx, cy),
                style = Stroke(width = 0.8.dp.toPx())
            )
            // Precision Analog Hands:
            // Thick white/ink Hour Hand
            rotate(degrees = hourDeg, pivot = Offset(cx, cy)) {
                drawLine(
                    color = palette.ink,
                    start = Offset(cx, cy + faceR * 0.14f),
                    end = Offset(cx, cy - faceR * 0.58f),
                    strokeWidth = 3.6.dp.toPx(),
                    cap = StrokeCap.Square
                )
            }
            // Medium Orbital Blue Minute Hand
            rotate(degrees = minuteDeg, pivot = Offset(cx, cy)) {
                drawLine(
                    color = OrbitalStripeColors.Blue,
                    start = Offset(cx, cy + faceR * 0.16f),
                    end = Offset(cx, cy - faceR * 0.86f),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Square
                )
            }
            // Stark Crimson Red Second Hand
            if (showSeconds) {
                rotate(degrees = secondDeg, pivot = Offset(cx, cy)) {
                    drawLine(
                        color = OrbitalStripeColors.Red,
                        start = Offset(cx, cy + faceR * 0.24f),
                        end = Offset(cx, cy - faceR * 0.94f),
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Square
                    )
                }
            }
            // Machined Center Cap
            drawCircle(color = palette.ink, radius = 3.2.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = OrbitalStripeColors.Red, radius = 1.5.dp.toPx(), center = Offset(cx, cy))
        }

        LunarDialFaceMode.ORBITAL -> {
            // Concentric orbital rings + tilted ellipse + live planetary nodes
            drawCircle(
                color = palette.borderStrong.copy(alpha = 0.55f),
                radius = faceR * 0.90f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = palette.border.copy(alpha = 0.75f),
                radius = faceR * 0.54f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
            rotate(degrees = -28f, pivot = Offset(cx, cy)) {
                drawOval(
                    color = OrbitalStripeColors.Blue.copy(alpha = 0.55f),
                    topLeft = Offset(cx - faceR * 0.88f, cy - faceR * 0.38f),
                    size = Size(faceR * 1.76f, faceR * 0.76f),
                    style = Stroke(width = 1.1.dp.toPx())
                )
            }
            // Crosshair axis
            drawLine(
                color = palette.border.copy(alpha = 0.45f),
                start = Offset(cx - faceR * 0.9f, cy),
                end = Offset(cx + faceR * 0.9f, cy),
                strokeWidth = 0.8.dp.toPx()
            )
            drawLine(
                color = palette.border.copy(alpha = 0.45f),
                start = Offset(cx, cy - faceR * 0.9f),
                end = Offset(cx, cy + faceR * 0.9f),
                strokeWidth = 0.8.dp.toPx()
            )

            // Outer orbit planet (Day Progress - Orange)
            val dRad = (dayOrbitDeg - 90f) * (PI.toFloat() / 180f)
            drawCircle(
                color = OrbitalStripeColors.Orange,
                radius = 3.5.dp.toPx(),
                center = Offset(cx + cos(dRad) * faceR * 0.90f, cy + sin(dRad) * faceR * 0.90f)
            )
            // Mid orbit planet (Hour - Blue)
            val hRad = (hourOrbitDeg - 90f) * (PI.toFloat() / 180f)
            drawCircle(
                color = OrbitalStripeColors.Blue,
                radius = 4.2.dp.toPx(),
                center = Offset(cx + cos(hRad) * faceR * 0.54f, cy + sin(hRad) * faceR * 0.54f)
            )
            // Inner moon (Minute - Gold)
            val mRad = (minuteOrbitDeg - 90f) * (PI.toFloat() / 180f)
            drawCircle(
                color = OrbitalStripeColors.Gold,
                radius = 2.6.dp.toPx(),
                center = Offset(cx + cos(mRad) * faceR * 0.28f, cy + sin(mRad) * faceR * 0.28f)
            )
            // Central sun beacon
            drawCircle(color = palette.ink, radius = 4.dp.toPx(), center = Offset(cx, cy))
        }

        LunarDialFaceMode.EMBLEM -> {
            // 4-color orbital concentric ribbon arcs
            OrbitalStripeColors.Stripe.forEachIndexed { idx, bandColor ->
                val bandR = faceR * (0.90f - idx * 0.14f)
                drawArc(
                    color = bandColor,
                    startAngle = -140f + idx * 14f,
                    sweepAngle = 215f,
                    useCenter = false,
                    topLeft = Offset(cx - bandR, cy - bandR),
                    size = Size(bandR * 2f, bandR * 2f),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Butt)
                )
            }
            // Crisp 4-point Moonmark explorer starburst in center
            val starR = faceR * 0.38f
            val innerStar = starR * 0.26f
            starPath.reset()
            starPath.moveTo(cx, cy - starR)
            starPath.lineTo(cx + innerStar, cy - innerStar)
            starPath.lineTo(cx + starR, cy)
            starPath.lineTo(cx + innerStar, cy + innerStar)
            starPath.lineTo(cx, cy + starR)
            starPath.lineTo(cx - innerStar, cy + innerStar)
            starPath.lineTo(cx - starR, cy)
            starPath.lineTo(cx - innerStar, cy - innerStar)
            starPath.close()
            drawPath(starPath, color = palette.ink)
            drawCircle(color = OrbitalStripeColors.Red, radius = 2.dp.toPx(), center = Offset(cx, cy))
        }
    }
}

/**
 * Compact 7x7 dot-matrix Moon Phase disc for the Lunar Dial complication slot.
 */
@Composable
fun DotMatrixMoonBadge(
    cycleFraction: Float,
    size: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Canvas(modifier = modifier.size(size)) {
        val grid = 7
        val cell = this.size.minDimension / grid
        val dotR = (cell * 0.38f).coerceAtLeast(0.8f)
        val half = (grid - 1) * 0.5f
        for (row in 0 until grid) {
            val ny = (row - half) / (half + 0.35f)
            for (col in 0 until grid) {
                val nx = (col - half) / (half + 0.35f)
                if (nx * nx + ny * ny > 1f) continue
                val lit = MoonPhaseLogic.isLitAtNormalized(nx, ny, cycleFraction)
                drawCircle(
                    color = if (lit) palette.ink else palette.borderStrong.copy(alpha = 0.45f),
                    radius = if (lit) dotR else dotR * 0.55f,
                    center = Offset((col + 0.5f) * cell, (row + 0.5f) * cell)
                )
            }
        }
    }
}
