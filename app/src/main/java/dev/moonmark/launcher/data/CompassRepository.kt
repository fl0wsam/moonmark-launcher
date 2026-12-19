package dev.moonmark.launcher.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import dev.moonmark.launcher.model.CompassSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs

class CompassRepository(private val context: Context) {

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager: DisplayManager? =
        context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager

    fun observeCompass(liteMode: Boolean = false): Flow<CompassSnapshot> = callbackFlow {
        val sm = sensorManager
        val rotSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (sm == null || (rotSensor == null && (accelSensor == null || magSensor == null))) {
            trySend(CompassSnapshot(azimuthDegrees = 0f, hasSensor = false))
            awaitClose {}
            return@callbackFlow
        }

        val minEmitIntervalMs = if (liteMode) 250L else 90L
        val sensorDelay = if (liteMode) SensorManager.SENSOR_DELAY_NORMAL else SensorManager.SENSOR_DELAY_UI

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasMag = false
        var smoothedDeg = 0f
        var initialized = false
        var lastEmitMs = 0L

        fun currentDisplayRotation(): Int {
            return runCatching {
                displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
            }.getOrDefault(Surface.ROTATION_0)
        }

        fun publishFromRotationMatrix() {
            val (axisX, axisY) = when (currentDisplayRotation()) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            val source = if (axisX == SensorManager.AXIS_X && axisY == SensorManager.AXIS_Y) {
                rotationMatrix
            } else {
                SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
                remappedMatrix
            }
            SensorManager.getOrientation(source, orientation)
            val rawDeg = Math.toDegrees(orientation[0].toDouble()).toFloat()

            val nowMs = SystemClock.elapsedRealtime()
            if (initialized && (nowMs - lastEmitMs) < minEmitIntervalMs) return
            val normalized = ((rawDeg % 360f) + 360f) % 360f
            if (!initialized) {
                smoothedDeg = normalized
                initialized = true
            } else {
                // Shortest-arc low-pass smoothing to prevent 359° -> 0° jitter
                var delta = normalized - smoothedDeg
                if (delta > 180f) delta -= 360f
                if (delta < -180f) delta += 360f
                if (abs(delta) < 1.5f) return
                smoothedDeg = ((smoothedDeg + delta * 0.28f) % 360f + 360f) % 360f
            }
            lastEmitMs = nowMs
            trySend(CompassSnapshot(azimuthDegrees = smoothedDeg, hasSensor = true))
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event ?: return
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        publishFromRotationMatrix()
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasGravity = true
                        if (hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                            publishFromRotationMatrix()
                        }
                    }

                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        hasMag = true
                        if (hasGravity && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                            publishFromRotationMatrix()
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        trySend(CompassSnapshot(azimuthDegrees = 0f, hasSensor = true))

        if (rotSensor != null) {
            sm.registerListener(listener, rotSensor, sensorDelay)
        } else {
            sm.registerListener(listener, accelSensor, sensorDelay)
            sm.registerListener(listener, magSensor, sensorDelay)
        }

        awaitClose {
            runCatching { sm.unregisterListener(listener) }
        }
    }
}
