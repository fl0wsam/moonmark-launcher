package dev.moonmark.launcher

import android.app.Application
import dev.moonmark.launcher.data.LocalCrashHandler

class MoonmarkApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        LocalCrashHandler.install(this)
    }
}
