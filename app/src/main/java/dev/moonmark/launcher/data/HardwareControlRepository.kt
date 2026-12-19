package dev.moonmark.launcher.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import dev.moonmark.launcher.model.HardwareControlSnapshot
import dev.moonmark.launcher.model.RingerProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

class HardwareControlRepository(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    @Volatile
    private var torchCameraId: String? = null
    private val torchLock = Any()
    private var torchRegistered: Boolean = false
    private var audioReceiverRegistered: Boolean = false
    private val released = AtomicBoolean(false)

    private val _state = MutableStateFlow(HardwareControlSnapshot())
    val state: StateFlow<HardwareControlSnapshot> = _state.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _state.update { it.copy(torchOn = enabled) }
            }
        }
    }

    private val audioStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (!released.get()) {
                refresh()
            }
        }
    }

    /**
     * Performs Camera2 HAL torch probing and initial AudioManager IPC off the main thread so
     * launcher cold-start is never stalled, and guards registration against concurrent release().
     */
    fun initializeAsync(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            if (released.get()) return@launch
            val found = findBackTorchCameraId()
            torchCameraId = found
            synchronized(torchLock) {
                if (!released.get() && found != null && !torchRegistered) {
                    runCatching {
                        cameraManager?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
                    }.onSuccess {
                        torchRegistered = true
                    }
                }
                if (!released.get() && !audioReceiverRegistered) {
                    val filter = IntentFilter().apply {
                        addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                        addAction("android.media.VOLUME_CHANGED_ACTION")
                    }
                    runCatching {
                        ContextCompat.registerReceiver(
                            context,
                            audioStateReceiver,
                            filter,
                            ContextCompat.RECEIVER_NOT_EXPORTED
                        )
                    }.onSuccess {
                        audioReceiverRegistered = true
                    }
                }
            }
            if (!released.get()) {
                refresh()
            }
        }
    }

    fun refresh() {
        _state.update { current ->
            readCurrentSnapshot(torchOn = current.torchOn)
        }
    }

    fun refreshAsync(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            if (!released.get()) refresh()
        }
    }

    suspend fun toggleTorch(): Boolean = withContext(Dispatchers.IO) {
        val camId = torchCameraId ?: return@withContext false
        val next = !_state.value.torchOn
        runCatching {
            cameraManager?.setTorchMode(camId, next)
            _state.update { it.copy(torchOn = next) }
            true
        }.getOrDefault(false)
    }

    fun cycleRingerProfileAsync(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            val am = audioManager ?: return@launch
            val nextMode = when (am.ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            runCatching {
                am.ringerMode = nextMode
            }.onFailure {
                val fallback = if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                    AudioManager.RINGER_MODE_VIBRATE
                } else {
                    AudioManager.RINGER_MODE_NORMAL
                }
                runCatching { am.ringerMode = fallback }
            }
            refresh()
        }
    }

    fun stepMediaVolumeAsync(scope: CoroutineScope, delta: Int) {
        scope.launch(Dispatchers.IO) {
            val am = audioManager ?: return@launch
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val next = (cur + delta).coerceIn(0, max)
            runCatching {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
            }
            refresh()
        }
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
        released.set(true)
        synchronized(torchLock) {
            if (torchRegistered) {
                torchRegistered = false
                runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
            }
            if (audioReceiverRegistered) {
                audioReceiverRegistered = false
                runCatching { context.unregisterReceiver(audioStateReceiver) }
            }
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
