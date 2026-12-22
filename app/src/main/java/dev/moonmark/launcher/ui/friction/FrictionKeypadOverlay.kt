package dev.moonmark.launcher.ui.friction

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.moonmark.launcher.icon.AppIconCache
import dev.moonmark.launcher.model.DotGridDensity
import dev.moonmark.launcher.model.LauncherIconStyle
import dev.moonmark.launcher.theme.LocalAppStrings
import dev.moonmark.launcher.theme.LocalLauncherFonts
import dev.moonmark.launcher.theme.LocalLauncherPalette
import dev.moonmark.launcher.theme.forBilingualText
import dev.moonmark.launcher.ui.FrictionChallenge
import dev.moonmark.launcher.ui.components.DotMatrixBackdrop
import dev.moonmark.launcher.ui.components.DotStatusIndicator
import dev.moonmark.launcher.ui.components.MonoCard
import dev.moonmark.launcher.ui.components.MonoHardwareKey
import dev.moonmark.launcher.ui.components.PixelAppIcon
import dev.moonmark.launcher.ui.components.PixelDivider
import dev.moonmark.launcher.ui.components.PixelProgressBar
import kotlin.math.roundToInt

@Composable
fun FrictionKeypadOverlay(
    challenge: FrictionChallenge,
    iconStyle: LauncherIconStyle,
    iconCache: AppIconCache?,
    cooldownTotalSeconds: Int,
    intentBudgetEnabled: Boolean,
    resistedTodayCount: Int,
    hapticsEnabled: Boolean,
    showGridOverlay: Boolean,
    dotGridDensity: DotGridDensity = DotGridDensity.NORMAL,
    pixelGridSize: Int = 18,
    customGlyphName: String? = null,
    onSelectBudgetMinutes: (Int) -> Unit,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onAbort: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val strings = LocalAppStrings.current
    val haptics = LocalHapticFeedback.current
    val shakeOffset = remember { Animatable(0f) }
    val effectiveTotalCooldown = maxOf(cooldownTotalSeconds, challenge.cooldownTotalSeconds)

    LaunchedEffect(challenge.mismatchCount) {
        if (challenge.mismatchCount > 0) {
            if (hapticsEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            val offsets = listOf(-18f, 18f, -12f, 12f, -6f, 0f)
            offsets.forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 36))
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .pointerInput(Unit) { detectTapGestures {} }
    ) {
        DotMatrixBackdrop(enabled = showGridOverlay, density = dotGridDensity)

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header + Target App
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DotStatusIndicator(active = true, size = 9.dp)
                        Text(
                            text = strings.frictionHeader,
                            style = MaterialTheme.typography.labelLarge.forBilingualText(strings.frictionHeader),
                            color = palette.accent
                        )
                    }
                    Text(
                        text = "${strings.resistedTodayLabel} $resistedTodayCount",
                        style = MaterialTheme.typography.labelSmall.forBilingualText(strings.resistedTodayLabel),
                        color = palette.inkMuted
                    )
                }

                MonoCard(
                    modifier = Modifier.fillMaxWidth(),
                    emphasized = true,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PixelAppIcon(
                            app = challenge.app,
                            iconStyle = iconStyle,
                            iconCache = iconCache,
                            pixelGridSize = pixelGridSize,
                            customGlyphName = customGlyphName,
                            size = 44.dp,
                            showGuardedDot = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val titleText = "${strings.openAppPromptPrefix} ${challenge.app.label.uppercase()}?"
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleMedium.forBilingualText(titleText),
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val subText = if (challenge.isDailyLimitExceeded && challenge.dailyLimitMinutes > 0) {
                                "${strings.dailyLimitReachedPrefix} (${challenge.dailyLimitMinutes}M)"
                            } else {
                                strings.pauseDeliberateSub
                            }
                            Text(
                                text = subText,
                                style = MaterialTheme.typography.labelSmall.forBilingualText(subText),
                                color = if (challenge.isDailyLimitExceeded) palette.accentText else palette.inkMuted
                            )
                        }
                    }

                    if (intentBudgetEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        PixelDivider()
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.timeBudgetLabel,
                                style = MaterialTheme.typography.labelSmall.forBilingualText(strings.timeBudgetLabel),
                                color = palette.inkMuted
                            )
                            Text(
                                text = if (challenge.selectedBudgetMinutes > 0) {
                                    "NUDGE IN ${challenge.selectedBudgetMinutes}M"
                                } else {
                                    strings.noTimerLabel
                                },
                                style = MaterialTheme.typography.labelSmall.forBilingualText(strings.noTimerLabel),
                                color = if (challenge.selectedBudgetMinutes > 0) palette.accent else palette.inkMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(2 to "2M", 5 to "5M", 15 to "15M", 0 to "FREE").forEach { (mins, lbl) ->
                                MonoHardwareKey(
                                    label = lbl,
                                    onClick = { onSelectBudgetMinutes(mins) },
                                    filled = challenge.selectedBudgetMinutes == mins,
                                    compact = true,
                                    hapticsEnabled = hapticsEnabled,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Code Display + Input Slots
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MonoCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 14.dp)
                ) {
                    val promptText = if (challenge.remainingCooldownSeconds > 0) {
                        "BREATHE... UNLOCKS IN ${challenge.remainingCooldownSeconds}S"
                    } else {
                        strings.typeAccessCodePrompt
                    }
                    Text(
                        text = promptText,
                        style = MaterialTheme.typography.labelMedium.forBilingualText(promptText),
                        color = if (challenge.remainingCooldownSeconds > 0) palette.accent else palette.inkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = challenge.expectedCode.toCharArray().joinToString(" "),
                        fontFamily = fonts.displayFamily,
                        style = MaterialTheme.typography.displayMedium,
                        color = palette.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (challenge.remainingCooldownSeconds > 0 && effectiveTotalCooldown > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val progress = 1f - (challenge.remainingCooldownSeconds.toFloat() / effectiveTotalCooldown.toFloat())
                        PixelProgressBar(
                            progress = progress,
                            segments = 14,
                            accentFill = true
                        )
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        PixelDivider()
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            val slotShape = RoundedCornerShape(palette.iconCornerRadius)
                            for (i in challenge.expectedCode.indices) {
                                val enteredChar = challenge.enteredDigits.getOrNull(i)
                                val isCurrent = i == challenge.enteredDigits.length
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(slotShape)
                                        .background(
                                            if (enteredChar != null) palette.ink
                                            else palette.surfaceElevated
                                        )
                                        .border(
                                            width = if (isCurrent) 2.dp else 1.dp,
                                            color = if (isCurrent) palette.accent else palette.borderStrong,
                                            shape = slotShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = enteredChar?.toString() ?: "_",
                                        fontFamily = fonts.displayFamily,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = if (enteredChar != null) palette.background else palette.inkMuted
                                    )
                                }
                            }
                        }
                    }

                    if (challenge.mismatchCount > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "MISMATCH // RESET (${challenge.mismatchCount})",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Tactile 3x4 Retro Keypad + Abort
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                val keypadEnabled = challenge.remainingCooldownSeconds == 0
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("CLR", "0", "DEL")
                )

                rows.forEach { rowKeys ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowKeys.forEach { key ->
                            val isDigit = key.length == 1 && key[0].isDigit()
                            KeypadButton(
                                label = key,
                                enabled = keypadEnabled,
                                isAction = !isDigit,
                                hapticsEnabled = hapticsEnabled,
                                onClick = {
                                    when (key) {
                                        "CLR" -> onClear()
                                        "DEL" -> onBackspace()
                                        else -> onDigit(key[0])
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                MonoHardwareKey(
                    label = strings.abortResistImpulse,
                    onClick = onAbort,
                    modifier = Modifier.fillMaxWidth(),
                    accent = true,
                    hapticsEnabled = hapticsEnabled
                )
            }
        }
    }
}

@Composable
private fun KeypadButton(
    label: String,
    enabled: Boolean,
    isAction: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val fonts = LocalLauncherFonts.current
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(if (palette.isRetroSquare) 4.dp else 14.dp)

    Box(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(if (isAction) palette.surface else palette.surfaceElevated)
            .border(
                width = if (palette.isRetroSquare) 1.5.dp else 1.dp,
                color = if (enabled) palette.borderStrong else palette.border,
                shape = shape
            )
            .clickable(enabled = enabled) {
                if (hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = if (isAction) fonts.bodyFamily else fonts.displayFamily,
            style = if (isAction) MaterialTheme.typography.labelLarge else MaterialTheme.typography.headlineMedium,
            color = when {
                !enabled -> palette.inkMuted
                isAction -> palette.inkMuted
                else -> palette.ink
            }
        )
    }
}
