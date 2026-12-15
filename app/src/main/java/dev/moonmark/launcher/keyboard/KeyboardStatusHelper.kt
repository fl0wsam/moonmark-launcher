package dev.moonmark.launcher.keyboard

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager

data class KeyboardSystemStatus(
    val isEnabled: Boolean = false,
    val isSelectedDefault: Boolean = false
)

/**
 * Checks whether MOONMARK Keyboard is enabled/active in Android system IME settings
 * and launches the system enable/switch flows safely across Android 8.0–16.
 */
object KeyboardStatusHelper {

    fun queryStatus(context: Context): KeyboardSystemStatus {
        val appCtx = context.applicationContext
        val pkg = appCtx.packageName
        val serviceName = MoonmarkInputMethodService::class.java.name
        val shortId = "$pkg/.keyboard.MoonmarkInputMethodService"
        val fullId = "$pkg/$serviceName"

        val imm = appCtx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val enabled = runCatching {
            imm?.enabledInputMethodList?.any {
                it.packageName == pkg && (it.serviceName == serviceName || it.id == shortId || it.id == fullId)
            } ?: false
        }.getOrDefault(false)

        val currentDefault = runCatching {
            Settings.Secure.getString(appCtx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        }.getOrDefault("")

        val selected = currentDefault == shortId ||
            currentDefault == fullId ||
            (currentDefault.startsWith("$pkg/") && currentDefault.endsWith("MoonmarkInputMethodService"))

        return KeyboardSystemStatus(
            isEnabled = enabled,
            isSelectedDefault = selected
        )
    }

    fun openEnableKeyboardSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun showKeyboardPicker(context: Context): Boolean {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            ?: return false
        return runCatching {
            imm.showInputMethodPicker()
            true
        }.getOrDefault(false)
    }
}
