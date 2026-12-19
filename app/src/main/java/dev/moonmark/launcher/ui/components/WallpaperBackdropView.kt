package dev.moonmark.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.moonmark.launcher.theme.PixelTypefaceCache
import dev.moonmark.launcher.wallpaper.MoonmarkWallpaperRenderer
import dev.moonmark.launcher.wallpaper.TouchRipple
import dev.moonmark.launcher.wallpaper.WallpaperMath
import dev.moonmark.launcher.wallpaper.WallpaperRenderConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

/**
 * Renders the exact same procedural Moonmark wallpaper engine inside Compose:
 * - Used for the interactive preview card in Wallpaper Studio (with tap-to-ripple!)
 * - Used as the HomeScreen backdrop when HomeBackdropMode.MOONMARK_WALLPAPER is active
 * Pauses automatically when the lifecycle is not RESUMED to avoid background battery drain.
 */
@Composable
fun MoonmarkWallpaperCanvas(
    config: WallpaperRenderConfig,
    animate: Boolean,
    allowTouchRipples: Boolean,
    allowFrameMarks: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current.density
    val renderer = remember { MoonmarkWallpaperRenderer() }
    val typeface = remember(config.displayFont) {
        PixelTypefaceCache.get(context, config.displayFont)
    }

    var timeSec by remember { mutableFloatStateOf(1.6f) }
    val ripples = remember { mutableStateListOf<TouchRipple>() }
    val hasRipples = ripples.isNotEmpty()

    LaunchedEffect(lifecycleOwner, animate, config.style, config.liteMode, hasRipples) {
        if (!animate && !hasRipples) return@LaunchedEffect
        val rawStep = WallpaperMath.recommendedFrameIntervalMs(
            style = config.style,
            liteMode = config.liteMode,
            hasActiveRipples = hasRipples
        )
        if (rawStep <= 0L) return@LaunchedEffect
        val stepMs = rawStep.coerceAtLeast(36L)
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNs = System.nanoTime()
            while (isActive) {
                delay(stepMs)
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.25f)
                lastNs = nowNs
                timeSec += dt
                while (ripples.isNotEmpty() && (timeSec - ripples.first().startTimeSec) > 1.3f) {
                    ripples.removeAt(0)
                }
                if (!animate && ripples.isEmpty()) break
            }
        }
    }

    val touchModifier = if (allowTouchRipples && config.interactiveRipples) {
        Modifier.pointerInput(config.interactiveRipples) {
            detectTapGestures { offset ->
                val w = size.width.coerceAtLeast(1).toFloat()
                val h = size.height.coerceAtLeast(1).toFloat()
                if (ripples.size >= 4) ripples.removeAt(0)
                ripples.add(
                    TouchRipple(
                        normX = (offset.x / w).coerceIn(0f, 1f),
                        normY = (offset.y / h).coerceIn(0f, 1f),
                        startTimeSec = timeSec
                    )
                )
            }
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(touchModifier)
    ) {
        val w = size.width.roundToInt()
        val h = size.height.roundToInt()
        if (w <= 0 || h <= 0) return@Canvas
        drawIntoCanvas { canvas ->
            renderer.draw(
                canvas = canvas.nativeCanvas,
                width = w,
                height = h,
                density = density,
                config = config,
                timeSec = timeSec,
                parallaxOffset = 0.5f,
                ripples = ripples,
                typeface = typeface,
                allowFrameMarks = allowFrameMarks
            )
        }
    }
}
