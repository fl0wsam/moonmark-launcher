package dev.moonmark.launcher.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import dev.moonmark.launcher.R

/**
 * Lazy, low-latency retro UI sound engine using bundled synthesized hardware SFX samples.
 * Allocates SoundPool & decodes audio strictly on first playback when enabled,
 * keeping cold-start time and idle RAM usage at zero on low-RAM tablets.
 */
class RetroSoundEngine(context: Context) {

    private val appContext = context.applicationContext

    @Volatile
    private var soundPool: SoundPool? = null
    private var keyClickId: Int = 0
    private var confirmBeepId: Int = 0
    private var errorBeepId: Int = 0

    @Synchronized
    private fun ensureInitialized(): SoundPool? {
        soundPool?.let { return it }
        return runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val pool = SoundPool.Builder()
                .setMaxStreams(3)
                .setAudioAttributes(attrs)
                .build()

            keyClickId = runCatching { pool.load(appContext, R.raw.sfx_key_click, 1) }.getOrDefault(0)
            confirmBeepId = runCatching { pool.load(appContext, R.raw.sfx_confirm_beep, 1) }.getOrDefault(0)
            errorBeepId = runCatching { pool.load(appContext, R.raw.sfx_error_beep, 1) }.getOrDefault(0)
            soundPool = pool
            pool
        }.getOrNull()
    }

    fun playKeyClick(enabled: Boolean) {
        if (!enabled) return
        val pool = ensureInitialized() ?: return
        if (keyClickId != 0) pool.play(keyClickId, 0.55f, 0.55f, 1, 0, 1.0f)
    }

    fun playConfirm(enabled: Boolean) {
        if (!enabled) return
        val pool = ensureInitialized() ?: return
        if (confirmBeepId != 0) pool.play(confirmBeepId, 0.65f, 0.65f, 1, 0, 1.0f)
    }

    fun playError(enabled: Boolean) {
        if (!enabled) return
        val pool = ensureInitialized() ?: return
        if (errorBeepId != 0) pool.play(errorBeepId, 0.65f, 0.65f, 1, 0, 1.0f)
    }

    @Synchronized
    fun release() {
        runCatching { soundPool?.release() }
        soundPool = null
        keyClickId = 0
        confirmBeepId = 0
        errorBeepId = 0
    }
}
