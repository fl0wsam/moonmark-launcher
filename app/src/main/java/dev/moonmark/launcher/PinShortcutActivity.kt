package dev.moonmark.launcher

import android.app.Activity
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Process
import android.os.UserManager
import android.widget.Toast
import dev.moonmark.launcher.data.SettingsRepository
import dev.moonmark.launcher.model.PinnedShortcutEntry
import kotlinx.coroutines.runBlocking

/**
 * Handles Android's ACTION_CONFIRM_PIN_SHORTCUT requests from browsers (Add to Home screen),
 * messaging apps (pinned chats), Maps, etc. and pins them straight into MOONMARK's Essentials Deck.
 */
class PinShortcutActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launcherApps = getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        val request = runCatching { launcherApps?.getPinItemRequest(intent) }.getOrNull()

        if (request == null || !request.isValid) {
            finish()
            return
        }

        if (request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) {
            val info = request.shortcutInfo
            if (info != null && runCatching { request.accept() }.getOrDefault(false)) {
                val userManager = getSystemService(Context.USER_SERVICE) as? UserManager
                val serial = if (info.userHandle == Process.myUserHandle()) {
                    0L
                } else {
                    runCatching { userManager?.getSerialNumberForUser(info.userHandle) ?: 0L }.getOrDefault(0L)
                }
                val label = (info.shortLabel ?: info.longLabel ?: info.id).toString().trim()
                val entry = PinnedShortcutEntry(
                    id = "${info.`package`}/${info.id}/$serial",
                    packageName = info.`package`,
                    shortcutId = info.id,
                    label = label.ifBlank { "SHORTCUT" },
                    userSerial = serial
                )
                runBlocking {
                    SettingsRepository(applicationContext).addPinnedShortcut(entry)
                }
                Toast.makeText(
                    applicationContext,
                    "MOONMARK // PINNED: ${entry.label.uppercase()}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        finish()
    }
}
