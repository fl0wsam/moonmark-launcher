package dev.moonmark.launcher.data

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import dev.moonmark.launcher.model.HardwareControlSnapshot
import dev.moonmark.launcher.model.RingerProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HardwareControlRepository(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    @Volatile
    private var torchCameraId: String? = null
    @Volatile
    private var torchRegistered: Boolean = false

    private val _state = MutableStateFlow(readCurrentSnapshot(torchOn = false))
    val state: StateFlow<HardwareControlSnapshot> = _state.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _state.update { it.copy(torchOn = enabled) }
            }
        }
    }

    /**
     * Performs Camera2 HAL torch probing off the main thread so launcher cold-start
     * is never stalled on budget MediaTek / low-RAM devices.
     */
    fun initializeAsync(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            val found = findBackTorchCameraId()
            torchCameraId = found
            if (found != null && !torchRegistered) {
                torchRegistered = true
                runCatching {
                    cameraManager?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
                }
            }
            refresh()
        }
    }

    fun refresh() {
        _state.update { current ->
            readCurrentSnapshot(torchOn = current.torchOn)
        }
    }

    fun toggleTorch(): Boolean {
        val camId = torchCameraId ?: return false
        val next = !_state.value.torchOn
        return runCatching {
            cameraManager?.setTorchMode(camId, next)
            _state.update { it.copy(torchOn = next) }
            true
        }.getOrDefault(false)
    }

    fun cycleRingerProfile() {
        val am = audioManager ?: return
        val nextMode = when (am.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        runCatching {
            am.ringerMode = nextMode
        }.onFailure {
            // If DND policy blocks SILENT, toggle between NORMAL and VIBRATE
            val fallback = if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                AudioManager.RINGER_MODE_VIBRATE
            } else {
                AudioManager.RINGER_MODE_NORMAL
            }
            runCatching { am.ringerMode = fallback }
        }
        refresh()
    }

    fun stepMediaVolume(delta: Int) {
        val am = audioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val next = (cur + delta).coerceIn(0, max)
        runCatching {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
        }
        refresh()
    }

    fun openNetworkPanel() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun openBluetoothSettings() {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun release() {
        if (torchRegistered) {
            torchRegistered = false
            runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        }
    }

    private fun readCurrentSnapshot(torchOn: Boolean): HardwareControlSnapshot {
        val am = audioManager
        val ringer = when (am?.ringerMode) {
            AudioManager.RINGER_MODE_VIBRATE -> RingerProfile.VIBRATE
            AudioManager.RINGER_MODE_SILENT -> RingerProfile.SILENT
            else -> RingerProfile.RING
        }
        val maxVol = am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
        val curVol = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 7
        val pct = ((curVol * 100f) / maxVol).toInt().coerceIn(0, 100)

        return HardwareControlSnapshot(
            torchAvailable = torchCameraId != null,
            torchOn = torchOn,
            ringerProfile = ringer,
            mediaVolumePercent = pct
        )
    }

    private fun findBackTorchCameraId(): String? {
        val cm = cameraManager ?: return null
        return runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
}
