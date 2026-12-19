package dev.moonmark.launcher.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import dev.moonmark.launcher.data.SettingsRepository
import dev.moonmark.launcher.domain.DeviceProfileLogic
import dev.moonmark.launcher.domain.FocusScheduleLogic
import dev.moonmark.launcher.model.LauncherSettings
import dev.moonmark.launcher.theme.PixelFontChoice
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

        private val powerManager by lazy {
            applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        }
        private var cachedTypefaceFont = PixelFontChoice.DOTO
        private var cachedTypeface: android.graphics.Typeface? = null
        private var lastOffsetDrawMs: Long = 0L
        private val rippleSnapshot = ArrayList<TouchRipple>(4)

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            setOffsetNotificationsEnabled(true)
        }

        private fun startSettingsObserver() {
            if (settingsJob?.isActive == true) return
            settingsJob = scope.launch {
                settingsRepo.wallpaperSettingsFlow.collectLatest { settings ->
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

        private fun stopSettingsObserver() {
            settingsJob?.cancel()
            settingsJob = null
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            if (visible) {
                drawFrame()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            surfaceWidth = 0
            surfaceHeight = 0
            handler.removeCallbacks(frameRunnable)
            unregisterTimeTickIfNeeded()
            stopSettingsObserver()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            this.visible = visible
            if (visible) {
                startSettingsObserver()
                registerTimeTickIfNeeded()
                refreshConfigFromSettings(latestSettings)
                handler.removeCallbacks(frameRunnable)
                drawFrame()
                scheduleNextFrame()
            } else {
                unregisterTimeTickIfNeeded()
                stopSettingsObserver()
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
            val nowMs = SystemClock.uptimeMillis()
            if (visible && currentConfig.interactiveRipples && (nowMs - lastOffsetDrawMs) >= 33L) {
                lastOffsetDrawMs = nowMs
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

            val canvas = runCatching { holder.lockHardwareCanvas() }.getOrNull()
                ?: runCatching { holder.lockCanvas() }.getOrNull()
                ?: return

            try {
                val density = resources.displayMetrics.density
                val typeface = cachedTypeface?.takeIf { cachedTypefaceFont == currentConfig.displayFont }
                    ?: PixelTypefaceCache.get(applicationContext, currentConfig.displayFont).also {
                        cachedTypefaceFont = currentConfig.displayFont
                        cachedTypeface = it
                    }
                rippleSnapshot.clear()
                rippleSnapshot.addAll(ripples)
                renderer.draw(
                    canvas = canvas,
                    width = surfaceWidth,
                    height = surfaceHeight,
                    density = density,
                    config = currentConfig,
                    timeSec = nowSec,
                    parallaxOffset = parallaxOffset,
                    ripples = rippleSnapshot,
                    typeface = typeface,
                    allowFrameMarks = currentConfig.showFrameMarks
                )
            } finally {
                runCatching { holder.unlockCanvasAndPost(canvas) }
            }
        }

        private fun scheduleNextFrame() {
            if (!visible) return
            val powerSave = powerManager?.isPowerSaveMode == true
            val interval = WallpaperMath.recommendedFrameIntervalMs(
                style = currentConfig.style,
                liteMode = currentConfig.liteMode || powerSave,
                hasActiveRipples = ripples.isNotEmpty()
            )
            if (interval > 0L) {
                handler.postDelayed(frameRunnable, interval)
            }
        }

        private fun registerTimeTickIfNeeded() {
            if (timeTickRegistered) return
            runCatching {
                ContextCompat.registerReceiver(
                    this@MoonmarkWallpaperService,
                    timeTickReceiver,
                    IntentFilter(Intent.ACTION_TIME_TICK),
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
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
