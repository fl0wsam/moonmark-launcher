package dev.moonmark.launcher

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Lightweight settings trampoline referenced by Android Live Wallpaper picker and
 * Android System Keyboard settings so tapping "Settings" opens MOONMARK's SYS // CONFIG directly.
 */
class MoonmarkConfigBridgeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launch = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_OPEN_SETTINGS, true)
        }
        startActivity(launch)
        finish()
    }
}
