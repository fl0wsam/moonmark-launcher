package dev.moonmark.launcher.audio

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import dev.moonmark.launcher.R

/**
 * Lazy, thread-safe, low-latency retro UI sound engine using bundled synthesized mono PCM WAV tones.
 * Respects ringer mode & DND with a short TTL cache (avoiding per-keystroke Binder IPC), never
 * invokes SoundPool native calls while holding its own monitor (avoiding AB-BA lock inversion),
 * and plays the first sample as soon as SoundPool finishes loading.
 */
class RetroSoundEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    @Volatile
    private var soundPool: SoundPool? = null
    @Volatile
    private var keyClickId: Int = 0
    @Volatile
    private var confirmBeepId: Int = 0
    @Volatile
    private var errorBeepId: Int = 0

    @Volatile
    private var lastPolicyCheckElapsedMs: Long = -POLICY_CACHE_MS
    @Volatile
    private var cachedCanPlay: Boolean = true

    private val loadedSampleIds = HashSet<Int>()
    private val pendingPlayVolume = HashMap<Int, Float>()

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

            pool.setOnLoadCompleteListener { sp, sampleId, status ->
                if (status != 0) return@setOnLoadCompleteListener
                val vol = synchronized(this@RetroSoundEngine) {
                    if (soundPool !== sp) return@setOnLoadCompleteListener
                    loadedSampleIds.add(sampleId)
                    pendingPlayVolume.remove(sampleId)
                }
                if (vol != null && canPlayUiSounds()) {
                    runCatching { sp.play(sampleId, vol, vol, 1, 0, 1.0f) }
                }
            }

            keyClickId = runCatching { pool.load(appContext, R.raw.sfx_key_click, 1) }.getOrDefault(0)
            confirmBeepId = runCatching { pool.load(appContext, R.raw.sfx_confirm_beep, 1) }.getOrDefault(0)
            errorBeepId = runCatching { pool.load(appContext, R.raw.sfx_error_beep, 1) }.getOrDefault(0)
            soundPool = pool
            pool
        }.getOrNull()
    }

    private fun canPlayUiSounds(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPolicyCheckElapsedMs < POLICY_CACHE_MS) {
            return cachedCanPlay
        }
        val ringer = runCatching { audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL }
            .getOrDefault(AudioManager.RINGER_MODE_NORMAL)
        val allowed = if (ringer != AudioManager.RINGER_MODE_NORMAL) {
            false
        } else {
            val dnd = runCatching { notificationManager?.currentInterruptionFilter }
                .getOrDefault(NotificationManager.INTERRUPTION_FILTER_ALL)
            dnd != NotificationManager.INTERRUPTION_FILTER_NONE
        }
        cachedCanPlay = allowed
        lastPolicyCheckElapsedMs = now
        return allowed
    }

    private fun playSample(enabled: Boolean, sampleSelector: () -> Int, volume: Float) {
        if (!enabled || !canPlayUiSounds()) return
        var readyPool: SoundPool? = null
        var readyId = 0
        synchronized(this) {
            val pool = ensureInitialized() ?: return
            val id = sampleSelector()
            if (id == 0) return
            if (id in loadedSampleIds) {
                readyPool = pool
                readyId = id
            } else {
                pendingPlayVolume[id] = volume
            }
        }
        // Invoke SoundPool.play outside this@RetroSoundEngine monitor to avoid AB-BA lock inversion.
        if (readyPool != null && readyId != 0) {
            runCatching { readyPool?.play(readyId, volume, volume, 1, 0, 1.0f) }
        }
    }

    fun playKeyClick(enabled: Boolean) {
        playSample(enabled, { keyClickId }, 0.50f)
    }

    fun playConfirm(enabled: Boolean) {
        playSample(enabled, { confirmBeepId }, 0.60f)
    }

    fun playError(enabled: Boolean) {
        playSample(enabled, { errorBeepId }, 0.60f)
    }

    fun release() {
        val poolToRelease: SoundPool?
        synchronized(this) {
            poolToRelease = soundPool
            soundPool = null
            keyClickId = 0
            confirmBeepId = 0
            errorBeepId = 0
            loadedSampleIds.clear()
            pendingPlayVolume.clear()
        }
        // Release outside monitor so an in-flight OnLoadCompleteListener cannot deadlock.
        runCatching { poolToRelease?.release() }
    }

    companion object {
        private const val POLICY_CACHE_MS = 1_200L
    }
}
