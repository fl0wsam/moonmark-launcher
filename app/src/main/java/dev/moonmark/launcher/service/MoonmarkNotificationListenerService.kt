package dev.moonmark.launcher.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Immutable
import dev.moonmark.launcher.model.AiProviderId
import dev.moonmark.launcher.model.AiQuotaHint
import dev.moonmark.launcher.model.AiQuotaLogic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class MediaPlaybackSnapshot(
    val title: String = "MEDIA // STANDBY",
    val artist: String = "TAP CONTROLS OR GRANT ACCESS",
    val isPlaying: Boolean = false,
    val hasActiveSession: Boolean = false,
    val hasNotificationAccess: Boolean = false
)

@Immutable
data class RawNotificationRecord(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val isOngoing: Boolean,
    val isGroupSummary: Boolean,
    val postedAtMs: Long,
    val notificationKey: String = ""
)

@Immutable
data class QuietNotificationSummary(
    val packageName: String,
    val appLabel: String,
    val count: Int,
    val latestTitle: String,
    val latestPreview: String,
    val latestPostedAtMs: Long,
    val notificationKeys: List<String> = emptyList()
)

@Immutable
data class NotificationDigestSnapshot(
    val countsByPackage: Map<String, Int> = emptyMap(),
    val summaries: List<QuietNotificationSummary> = emptyList(),
    val totalUnread: Int = 0,
    val isConnected: Boolean = false
)

object NotificationDigestAggregator {

    fun aggregate(
        records: List<RawNotificationRecord>,
        excludedPackage: String,
        excludedPackages: Set<String> = emptySet(),
        isConnected: Boolean = true
    ): NotificationDigestSnapshot {
        val eligible = records.filter { rec ->
            rec.packageName != excludedPackage &&
                rec.packageName !in excludedPackages &&
                !rec.isOngoing &&
                !rec.isGroupSummary
        }
        if (eligible.isEmpty()) {
            return NotificationDigestSnapshot(isConnected = isConnected)
        }

        val grouped = eligible.groupBy { it.packageName }
        val counts = LinkedHashMap<String, Int>()
        val summaries = grouped.entries
            .map { (pkg, list) ->
                counts[pkg] = list.size
                val newest = list.maxBy { it.postedAtMs }
                QuietNotificationSummary(
                    packageName = pkg,
                    appLabel = newest.appLabel,
                    count = list.size,
                    latestTitle = newest.title.ifBlank { newest.appLabel },
                    latestPreview = newest.text,
                    latestPostedAtMs = newest.postedAtMs,
                    notificationKeys = list.mapNotNull { it.notificationKey.takeIf(String::isNotBlank) }.distinct()
                )
            }
            .sortedByDescending { it.latestPostedAtMs }

        return NotificationDigestSnapshot(
            countsByPackage = counts,
            summaries = summaries,
            totalUnread = eligible.size,
            isConnected = isConnected
        )
    }
}

object MediaSessionBridge {
    private val _state = MutableStateFlow(MediaPlaybackSnapshot())
    val state: StateFlow<MediaPlaybackSnapshot> = _state.asStateFlow()

    internal fun update(snapshot: MediaPlaybackSnapshot) {
        _state.value = snapshot
    }
}

object NotificationDigestBridge {
    private val _state = MutableStateFlow(NotificationDigestSnapshot())
    val state: StateFlow<NotificationDigestSnapshot> = _state.asStateFlow()

    @Volatile
    private var vaultedPackages: Set<String> = emptySet()

    @Volatile
    private var refreshCallback: WeakReference<() -> Unit>? = null

    @Volatile
    private var dismissKeysCallback: WeakReference<(List<String>) -> Unit>? = null

    @Volatile
    private var clearAllCallback: WeakReference<() -> Unit>? = null

    internal fun attachRefreshCallback(cb: (() -> Unit)?) {
        refreshCallback = cb?.let { WeakReference(it) }
    }

    internal fun attachDismissCallbacks(
        onDismissKeys: ((List<String>) -> Unit)?,
        onClearAll: (() -> Unit)?
    ) {
        dismissKeysCallback = onDismissKeys?.let { WeakReference(it) }
        clearAllCallback = onClearAll?.let { WeakReference(it) }
    }

    fun dismissNotificationKeys(keys: List<String>): Boolean {
        if (keys.isEmpty()) return false
        val cb = dismissKeysCallback?.get() ?: return false
        cb.invoke(keys)
        return true
    }

    fun dismissAllNotifications(): Boolean {
        val cb = clearAllCallback?.get() ?: return false
        cb.invoke()
        return true
    }

    fun setVaultedPackages(packages: Set<String>) {
        val previous = vaultedPackages
        vaultedPackages = packages
        if (packages.isNotEmpty()) {
            _state.update { cur ->
                val filteredSummaries = cur.summaries.filterNot { it.packageName in packages }
                val filteredCounts = cur.countsByPackage.filterKeys { it !in packages }
                cur.copy(
                    countsByPackage = filteredCounts,
                    summaries = filteredSummaries,
                    totalUnread = filteredCounts.values.sum()
                )
            }
        }
        if (previous.any { it !in packages }) {
            refreshCallback?.get()?.invoke()
        }
    }

    internal fun getVaultedPackages(): Set<String> = vaultedPackages

    internal fun update(snapshot: NotificationDigestSnapshot) {
        _state.value = snapshot
    }

    internal fun clear() {
        _state.value = NotificationDigestSnapshot()
    }
}

object AiQuotaNotificationBridge {
    private val _hints = MutableStateFlow<Map<AiProviderId, AiQuotaHint>>(emptyMap())
    val hints: StateFlow<Map<AiProviderId, AiQuotaHint>> = _hints.asStateFlow()

    internal fun recordHint(provider: AiProviderId, hint: AiQuotaHint) {
        _hints.update { it + (provider to hint) }
    }

    internal fun clear() {
        _hints.value = emptyMap()
    }
}

class MoonmarkNotificationListenerService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private val appLabelCache = ConcurrentHashMap<String, String>()

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(controllers.orEmpty())
        }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishCurrentMedia()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishCurrentMedia()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        val component = ComponentName(this, MoonmarkNotificationListenerService::class.java)
        runCatching {
            sessionManager?.addOnActiveSessionsChangedListener(sessionsChangedListener, component)
            val current = sessionManager?.getActiveSessions(component).orEmpty()
            bindBestController(current)
        }.onFailure {
            MediaSessionBridge.update(MediaPlaybackSnapshot(hasNotificationAccess = true))
        }
        NotificationDigestBridge.attachRefreshCallback { publishActiveNotifications() }
        NotificationDigestBridge.attachDismissCallbacks(
            onDismissKeys = { keys ->
                keys.forEach { key -> runCatching { cancelNotification(key) } }
                publishActiveNotifications()
            },
            onClearAll = {
                val vaulted = NotificationDigestBridge.getVaultedPackages()
                val active = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
                active.forEach { sbn ->
                    val flags = sbn.notification?.flags ?: 0
                    val ongoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                        (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
                    if (!ongoing && sbn.packageName != packageName && sbn.packageName !in vaulted && sbn.isClearable) {
                        runCatching { cancelNotification(sbn.key) }
                    }
                }
                publishActiveNotifications()
            }
        )
        publishActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationDigestBridge.attachRefreshCallback(null)
        NotificationDigestBridge.attachDismissCallbacks(null, null)
        cleanupController()
        runCatching {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        }
        MediaSessionBridge.update(MediaPlaybackSnapshot(hasNotificationAccess = false))
        NotificationDigestBridge.update(NotificationDigestSnapshot(isConnected = false))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn != null) {
            val extras = sbn.notification?.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            AiQuotaLogic.parseNotificationQuotaHint(
                packageName = sbn.packageName,
                title = title,
                text = text,
                nowMs = System.currentTimeMillis()
            )?.let { (provider, hint) ->
                AiQuotaNotificationBridge.recordHint(provider, hint)
            }
        }
        publishActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        publishActiveNotifications()
    }

    override fun onDestroy() {
        cleanupController()
        runCatching {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        }
        MediaSessionBridge.update(MediaPlaybackSnapshot(hasNotificationAccess = false))
        NotificationDigestBridge.attachRefreshCallback(null)
        NotificationDigestBridge.attachDismissCallbacks(null, null)
        NotificationDigestBridge.clear()
        AiQuotaNotificationBridge.clear()
        appLabelCache.clear()
        super.onDestroy()
    }

    private fun publishActiveNotifications() {
        val active = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val pm = packageManager
        val vaulted = NotificationDigestBridge.getVaultedPackages()
        val records = active.mapNotNull { sbn ->
            if (sbn.packageName in vaulted) return@mapNotNull null
            val notif = sbn.notification
            val visibility = notif?.visibility ?: Notification.VISIBILITY_PUBLIC
            if (visibility == Notification.VISIBILITY_SECRET) return@mapNotNull null
            val flags = notif?.flags ?: 0
            val extras = notif?.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val appLabel = appLabelCache.computeIfAbsent(sbn.packageName) {
                runCatching {
                    val info = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(sbn.packageName.substringAfterLast('.'))
            }

            RawNotificationRecord(
                packageName = sbn.packageName,
                appLabel = appLabel,
                title = title,
                text = text,
                isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                    (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0,
                isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0,
                postedAtMs = sbn.postTime,
                notificationKey = if (sbn.isClearable) sbn.key.orEmpty() else ""
            )
        }
        NotificationDigestBridge.update(
            NotificationDigestAggregator.aggregate(
                records = records,
                excludedPackage = packageName,
                excludedPackages = vaulted,
                isConnected = true
            )
        )
    }

    private fun bindBestController(controllers: List<MediaController>) {
        cleanupController()
        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()

        activeController = chosen
        runCatching { chosen?.registerCallback(controllerCallback) }
        publishCurrentMedia()
    }

    private fun cleanupController() {
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = null
    }

    private fun publishCurrentMedia() {
        val ctrl = activeController
        if (ctrl == null) {
            MediaSessionBridge.update(
                MediaPlaybackSnapshot(
                    title = "NO ACTIVE MEDIA",
                    artist = "READY FOR PLAYBACK",
                    isPlaying = false,
                    hasActiveSession = false,
                    hasNotificationAccess = true
                )
            )
            return
        }

        val meta = ctrl.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() } ?: "AUDIO STREAM"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?.takeIf { it.isNotBlank() }
            ?: ctrl.packageName.substringAfterLast('.').uppercase()
        val playing = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING

        MediaSessionBridge.update(
            MediaPlaybackSnapshot(
                title = title,
                artist = artist,
                isPlaying = playing,
                hasActiveSession = true,
                hasNotificationAccess = true
            )
        )
    }
}
