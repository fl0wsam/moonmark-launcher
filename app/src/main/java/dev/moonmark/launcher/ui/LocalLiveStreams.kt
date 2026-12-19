package dev.moonmark.launcher.ui

import androidx.compose.runtime.staticCompositionLocalOf
import dev.moonmark.launcher.data.TelemetrySnapshot
import dev.moonmark.launcher.model.CompassSnapshot
import dev.moonmark.launcher.model.FocusTimerSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * High-frequency live state streams isolated from root [LauncherUiState] so 1 Hz telemetry/timer
 * ticks and 11 Hz compass sensor updates recompose only the exact leaf cards that render them.
 */
val LocalTelemetryFlow = staticCompositionLocalOf<StateFlow<TelemetrySnapshot>> {
    MutableStateFlow(TelemetrySnapshot())
}

val LocalCompassFlow = staticCompositionLocalOf<StateFlow<CompassSnapshot>> {
    MutableStateFlow(CompassSnapshot())
}

val LocalFocusTimerFlow = staticCompositionLocalOf<StateFlow<FocusTimerSnapshot>> {
    MutableStateFlow(FocusTimerSnapshot())
}
