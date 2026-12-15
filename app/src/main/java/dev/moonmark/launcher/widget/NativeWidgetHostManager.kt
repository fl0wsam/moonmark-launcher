package dev.moonmark.launcher.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent

/**
 * Manages a native Android [AppWidgetHost] so third-party widgets can live cleanly
 * inside MOONMARK's Swipeable Widget Bay.
 */
class NativeWidgetHostManager(private val appContext: Context) {

    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    private val appWidgetHost: AppWidgetHost = AppWidgetHost(appContext, HOST_ID)

    fun startListening() {
        runCatching { appWidgetHost.startListening() }
    }

    fun stopListening() {
        runCatching { appWidgetHost.stopListening() }
    }

    fun allocateWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteWidgetId(widgetId: Int) {
        if (widgetId >= 0) {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
        }
    }

    fun getWidgetInfo(widgetId: Int): AppWidgetProviderInfo? {
        if (widgetId < 0) return null
        return runCatching { appWidgetManager.getAppWidgetInfo(widgetId) }.getOrNull()
    }

    fun getWidgetLabel(widgetId: Int): String {
        val info = getWidgetInfo(widgetId) ?: return "ANDROID WIDGET"
        return runCatching {
            info.loadLabel(appContext.packageManager)?.toString()?.trim()
        }.getOrNull().takeUnless { it.isNullOrEmpty() } ?: "ANDROID WIDGET"
    }

    fun createPickIntent(widgetId: Int): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
    }

    fun createConfigureIntentIfNeeded(widgetId: Int): Intent? {
        val info = getWidgetInfo(widgetId) ?: return null
        val configureComponent = info.configure ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configureComponent
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
    }

    fun createHostView(context: Context, widgetId: Int): AppWidgetHostView? {
        val info = getWidgetInfo(widgetId) ?: return null
        return runCatching {
            val hostView = appWidgetHost.createView(context, widgetId, info)
            hostView.setAppWidget(widgetId, info)
            hostView
        }.getOrNull()
    }

    companion object {
        private const val HOST_ID = 0x4D4F4E4F // "MONO"
    }
}
