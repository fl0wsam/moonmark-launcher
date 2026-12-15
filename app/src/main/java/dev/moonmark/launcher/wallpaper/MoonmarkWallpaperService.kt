package dev.moonmark.launcher.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import dev.moonmark.launcher.data.SettingsRepository
import dev.moonmark.launcher.domain.DeviceProfileLogic
import dev.moonmark.launcher.domain.FocusScheduleLogic
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.theme.PixelTypefaceCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * Interactive, battery-smart Android Live Wallpaper synced in real time with MOONMARK's
 * active theme, Work/Night scheduled profile, contrast, dot density, font, and Lite Mode.
 */
class MoonmarkWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = MoonmarkEngine()

    private inner class MoonmarkEngine : Engine() {

        private val renderer = MoonmarkWallpaperRenderer()
        private val handler = Handler(Looper.getMainLooper())
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val settingsRepo by lazy { SettingsRepository(applicationContext) }

        private var settingsJob: Job? = null
        private var latestSettings: LauncherSettings = LauncherSettings()
        private var currentConfig: WallpaperRenderConfig = WallpaperRenderConfig()

        private var visible = false
        private var surfaceWidth = 0
        private var surfaceHeight = 0
        private var parallaxOffset = 0.5f
        private val startElapsedMs = SystemClock.uptimeMillis()
        private val ripples = ArrayDeque<TouchRipple>(6)
        private var timeTickRegistered = false

        private val frameRunnable = Runnable {
            drawFrame()
            scheduleNextFrame()
        }

        private val timeTickReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                refreshConfigFromSettings(latestSettings)
                if (visible) drawFrame()
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            setOffsetNotificationsEnabled(true)

            settingsJob = scope.launch {
                settingsRepo.settingsFlow.collectLatest { settings ->
                    latestSettings = settings
                    refreshConfigFromSettings(settings)
                    if (visible) {
                        handler.removeCallbacks(frameRunnable)
                        drawFrame()
                        scheduleNextFrame()
                    }
                }
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            if (visible) {
                drawFrame()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            this.visible = visible
            if (visible) {
                registerTimeTickIfNeeded()
                refreshConfigFromSettings(latestSettings)
                handler.removeCallbacks(frameRunnable)
                drawFrame()
                scheduleNextFrame()
            } else {
                unregisterTimeTickIfNeeded()
                handler.removeCallbacks(frameRunnable)
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int
        ) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset)
            parallaxOffset = xOffset.coerceIn(0f, 1f)
            if (visible && currentConfig.interactiveRipples) {
                drawFrame()
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            super.onTouchEvent(event)
            if (!currentConfig.interactiveRipples || surfaceWidth <= 0 || surfaceHeight <= 0) return
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                val nowSec = currentTimeSec()
                if (ripples.size >= 4) ripples.removeFirst()
                ripples.addLast(
                    TouchRipple(
                        normX = (event.x / surfaceWidth.toFloat()).coerceIn(0f, 1f),
                        normY = (event.y / surfaceHeight.toFloat()).coerceIn(0f, 1f),
                        startTimeSec = nowSec
                    )
                )
                if (visible) {
                    handler.removeCallbacks(frameRunnable)
                    drawFrame()
                    scheduleNextFrame()
                }
            }
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(frameRunnable)
            unregisterTimeTickIfNeeded()
            settingsJob?.cancel()
            scope.cancel()
            super.onDestroy()
        }

        private fun refreshConfigFromSettings(settings: LauncherSettings) {
            val now = LocalTime.now()
            val policy = FocusScheduleLogic.resolveEffectivePolicy(
                settings = settings,
                minuteOfDay = now.hour * 60 + now.minute,
                isSystemDarkMode = DeviceProfileLogic.isSystemDarkMode(applicationContext)
            )
            currentConfig = WallpaperRenderConfig(
                themeId = policy.effectiveThemeId,
                contrast = settings.displayContrast,
                dotDensity = settings.dotGridDensity,
                displayFont = settings.displayFont,
                style = settings.wallpaperStyle,
                showFrameMarks = settings.wallpaperShowFrameMarks,
                interactiveRipples = settings.wallpaperInteractiveRipples,
                liteMode = settings.litePerformanceMode
            )
        }

        private fun currentTimeSec(): Float =
            (SystemClock.uptimeMillis() - startElapsedMs) / 1000f

        private fun pruneExpiredRipples(nowSec: Float) {
            while (ripples.isNotEmpty() && (nowSec - ripples.first().startTimeSec) > 1.3f) {
                ripples.removeFirst()
            }
        }

        private fun drawFrame() {
            if (!visible || surfaceWidth <= 0 || surfaceHeight <= 0) return
            val holder = surfaceHolder ?: return
            val nowSec = currentTimeSec()
            pruneExpiredRipples(nowSec)

            var canvas = try {
                holder.lockCanvas()
            } catch (_: Throwable) {
                null
            } ?: return

            try {
                val density = resources.displayMetrics.density
                val typeface = PixelTypefaceCache.get(applicationContext, currentConfig.displayFont)
                renderer.draw(
                    canvas = canvas,
                    width = surfaceWidth,
                    height = surfaceHeight,
                    density = density,
                    config = currentConfig,
                    timeSec = nowSec,
                    parallaxOffset = parallaxOffset,
                    ripples = ripples.toList(),
                    typeface = typeface,
                    allowFrameMarks = currentConfig.showFrameMarks
                )
            } finally {
                runCatching { holder.unlockCanvasAndPost(canvas) }
            }
        }

        private fun scheduleNextFrame() {
            if (!visible) return
            val interval = WallpaperMath.recommendedFrameIntervalMs(
                style = currentConfig.style,
                liteMode = currentConfig.liteMode,
                hasActiveRipples = ripples.isNotEmpty()
            )
            if (interval > 0L) {
                handler.postDelayed(frameRunnable, interval)
            }
        }

        private fun registerTimeTickIfNeeded() {
            if (timeTickRegistered) return
            runCatching {
                registerReceiver(timeTickReceiver, IntentFilter(Intent.ACTION_TIME_TICK))
                timeTickRegistered = true
            }
        }

        private fun unregisterTimeTickIfNeeded() {
            if (!timeTickRegistered) return
            runCatching { unregisterReceiver(timeTickReceiver) }
            timeTickRegistered = false
        }
    }
}
