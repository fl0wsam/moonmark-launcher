package dev.moonmark.launcher.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

data class UpdateInstallResult(
    val id: Long,
    val success: Boolean,
    val aborted: Boolean,
    val message: String
)

/**
 * In-process bridge between [UpdateInstallReceiver] and the foreground Activity / ViewModel.
 * Ensures PackageInstaller user-confirmation intents are only launched while Moonmark is in
 * the foreground (avoiding Android 10+ Background Activity Launch restrictions).
 */
object AppUpdateInstallBridge {
    private val seq = AtomicLong(0L)

    private val _pendingConfirmIntent = MutableStateFlow<Intent?>(null)
    val pendingConfirmIntent: StateFlow<Intent?> = _pendingConfirmIntent.asStateFlow()

    private val _lastResult = MutableStateFlow<UpdateInstallResult?>(null)
    val lastResult: StateFlow<UpdateInstallResult?> = _lastResult.asStateFlow()

    fun postConfirmIntent(intent: Intent) {
        _pendingConfirmIntent.value = intent
    }

    fun consumeConfirmIntent(): Intent? {
        val current = _pendingConfirmIntent.value
        _pendingConfirmIntent.value = null
        return current
    }

    fun postResult(success: Boolean, aborted: Boolean, message: String) {
        _lastResult.value = UpdateInstallResult(
            id = seq.incrementAndGet(),
            success = success,
            aborted = aborted,
            message = message
        )
    }

    fun consumeResult(id: Long) {
        if (_lastResult.value?.id == id) {
            _lastResult.value = null
        }
    }
}

/**
 * Receives commit results from Android's [PackageInstaller.Session] during Moonmark self-updates.
 * Declared `android:exported="false"` so only the system installer can invoke it via PendingIntent.
 */
class UpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent == null || intent.action != ACTION_INSTALL_RESULT) return
        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE
        )
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    AppUpdateInstallBridge.postConfirmIntent(confirmIntent)
                } else {
                    AppUpdateInstallBridge.postResult(
                        success = false,
                        aborted = false,
                        message = "INSTALLER PROMPT UNAVAILABLE"
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                AppUpdateInstallBridge.postResult(
                    success = true,
                    aborted = false,
                    message = "MOONMARK UPDATED"
                )
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                AppUpdateInstallBridge.postResult(
                    success = false,
                    aborted = true,
                    message = "UPDATE CANCELLED"
                )
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                AppUpdateInstallBridge.postResult(
                    success = false,
                    aborted = false,
                    message = "SIGNING KEY MISMATCH // REINSTALL RELEASE APK"
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                AppUpdateInstallBridge.postResult(
                    success = false,
                    aborted = false,
                    message = "INSUFFICIENT STORAGE FOR UPDATE"
                )
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                AppUpdateInstallBridge.postResult(
                    success = false,
                    aborted = false,
                    message = "APK INCOMPATIBLE WITH DEVICE"
                )
            }

            PackageInstaller.STATUS_FAILURE_INVALID -> {
                AppUpdateInstallBridge.postResult(
                    success = false,
                    aborted = false,
                    message = "INVALID UPDATE PACKAGE"
                )
            }

            else -> {
                val rawMsg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    ?.trim()
                    ?.take(48)
                    ?.uppercase()
                AppUpdateInstallBridge.postResult(
                    success = false,
                    aborted = false,
                    message = rawMsg?.takeIf { it.isNotEmpty() } ?: "UPDATE INSTALL FAILED"
                )
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "dev.moonmark.launcher.action.UPDATE_INSTALL_RESULT"
    }
}
