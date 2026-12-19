package dev.moonmark.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Process
import android.os.UserManager
import android.widget.Toast
import dev.moonmark.launcher.data.SettingsRepository
import dev.moonmark.launcher.model.PinnedShortcutEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Handles Android's ACTION_CONFIRM_PIN_SHORTCUT requests from browsers, messaging apps, Maps, etc.
 * Always asks explicit user confirmation before accepting and saves asynchronously off the main thread.
 */
class PinShortcutActivity : Activity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var dialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launcherApps = getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val request = runCatching { launcherApps?.getPinItemRequest(intent) }.getOrNull()

        if (request == null || !request.isValid || request.requestType != LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) {
            finish()
            return
        }

        val info = request.shortcutInfo
        if (info == null) {
            finish()
            return
        }

        val userManager = getSystemService(Context.USER_SERVICE) as? UserManager
        val serial = if (info.userHandle == Process.myUserHandle()) {
            0L
        } else {
            runCatching { userManager?.getSerialNumberForUser(info.userHandle) ?: 0L }.getOrDefault(0L)
        }
        val label = (info.shortLabel ?: info.longLabel ?: info.id).toString().trim().ifBlank { "SHORTCUT" }
        val pkgName = info.`package`
        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(pkgName, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkgName)

        dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("PIN SHORTCUT // MOONMARK")
            .setMessage("Add \"$label\" from $appLabel to your Essentials Deck?")
            .setPositiveButton("PIN") { _, _ ->
                if (runCatching { request.accept() }.getOrDefault(false)) {
                    val entry = PinnedShortcutEntry(
                        id = "$pkgName/${info.id}/$serial",
                        packageName = pkgName,
                        shortcutId = info.id,
                        label = label,
                        userSerial = serial
                    )
                    val appCtx = applicationContext
                    scope.launch {
                        try {
                            val saved = withContext(Dispatchers.IO + NonCancellable) {
                                runCatching {
                                    SettingsRepository(appCtx).addPinnedShortcut(entry)
                                    true
                                }.getOrDefault(false)
                            }
                            if (saved) {
                                Toast.makeText(
                                    appCtx,
                                    "MOONMARK // PINNED: ${entry.label.uppercase()}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } finally {
                            if (!isFinishing && !isDestroyed) finish()
                        }
                    }
                } else {
                    finish()
                }
            }
            .setNegativeButton("CANCEL") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    override fun onDestroy() {
        dialog?.dismiss()
        dialog = null
        scope.cancel()
        super.onDestroy()
    }
}
