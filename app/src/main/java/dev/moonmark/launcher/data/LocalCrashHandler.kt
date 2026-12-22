package dev.moonmark.launcher.data

import android.content.Context
import android.os.Build
import dev.moonmark.launcher.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Fully offline, zero-telemetry local crash logger.
 * Writes only the most recent uncaught exception stacktrace (bounded to 16 KB) into
 * private app storage (`filesDir/last_crash.txt`) so users can copy and share a bug
 * report manually in GitHub Issues if desired. Never transmitted over the network.
 */
object LocalCrashHandler {

    private const val CRASH_FILE_NAME = "last_crash.txt"
    const val MAX_REPORT_CHARS = 16_384

    private val installed = AtomicBoolean(false)

    fun install(context: Context) {
        if (!installed.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val report = formatCrashReport(
                    threadName = thread.name,
                    throwable = throwable,
                    versionName = BuildConfig.VERSION_NAME,
                    versionCode = BuildConfig.VERSION_CODE,
                    apiLevel = Build.VERSION.SDK_INT,
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
                    timestampIso = DateTimeFormatter.ISO_INSTANT.format(Instant.now().atOffset(ZoneOffset.UTC))
                )
                val target = File(appContext.filesDir, CRASH_FILE_NAME)
                val tmp = File(appContext.filesDir, "$CRASH_FILE_NAME.tmp")
                tmp.writeText(report, Charsets.UTF_8)
                if (!tmp.renameTo(target)) {
                    target.writeText(report, Charsets.UTF_8)
                    tmp.delete()
                }
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun readCrashLog(context: Context): String? = runCatching {
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        if (!file.isFile || file.length() <= 0L) return null
        file.readText(Charsets.UTF_8).take(MAX_REPORT_CHARS).trim().ifEmpty { null }
    }.getOrNull()

    fun clearCrashLog(context: Context): Boolean = runCatching {
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        !file.exists() || file.delete()
    }.getOrDefault(false)

    fun formatCrashReport(
        threadName: String,
        throwable: Throwable,
        versionName: String,
        versionCode: Int,
        apiLevel: Int,
        deviceModel: String,
        timestampIso: String
    ): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val safeModel = deviceModel.replace(Regex("[^A-Za-z0-9 ._/-]"), "").trim().take(64)
        val safeThread = threadName.replace(Regex("[\\r\\n]+"), " ").trim().take(64)
        val header = buildString {
            appendLine("MOONMARK CRASH REPORT (OFFLINE)")
            appendLine("TIME: $timestampIso")
            appendLine("VERSION: $versionName ($versionCode)")
            appendLine("ANDROID API: $apiLevel // DEVICE: ${safeModel.ifEmpty { "UNKNOWN" }}")
            appendLine("THREAD: ${safeThread.ifEmpty { "UNKNOWN" }}")
            appendLine("----------------------------------------")
        }
        val combined = header + sw.toString()
        return if (combined.length > MAX_REPORT_CHARS) {
            combined.take(MAX_REPORT_CHARS - 20) + "\n... [TRUNCATED]"
        } else {
            combined
        }
    }
}
