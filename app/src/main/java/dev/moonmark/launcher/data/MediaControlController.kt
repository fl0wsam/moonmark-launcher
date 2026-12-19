package dev.moonmark.launcher.data

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import dev.moonmark.launcher.service.MediaPlaybackSnapshot
import dev.moonmark.launcher.service.MediaSessionBridge
import kotlinx.coroutines.flow.StateFlow

class MediaControlController(private val context: Context) {

    val mediaState: StateFlow<MediaPlaybackSnapshot> = MediaSessionBridge.state

    fun playPause() = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)

    fun nextTrack() = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)

    fun previousTrack() = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    fun isNotificationAccessGranted(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        if (enabled.isBlank()) return false
        return enabled.split(':').any { flat ->
            android.content.ComponentName.unflattenFromString(flat)?.packageName == context.packageName
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val now = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }
}
