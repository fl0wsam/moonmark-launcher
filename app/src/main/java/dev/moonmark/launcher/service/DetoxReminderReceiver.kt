package dev.moonmark.launcher.service

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import dev.moonmark.launcher.MainActivity
import dev.moonmark.launcher.R

class DetoxReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty().ifBlank { "APP" }
        val budgetMin = intent.getIntExtra(EXTRA_BUDGET_MINUTES, 5)
        postMindfulNudge(context, appLabel, budgetMin)
    }

    companion object {
        const val CHANNEL_ID = "moonmark_detox_nudges"
        const val EXTRA_APP_LABEL = "extra_app_label"
        const val EXTRA_BUDGET_MINUTES = "extra_budget_minutes"
        private const val BASE_NOTIF_ID = 4091

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "MOONMARK Mindful Nudges",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Gentle reminders when your intentional app time budget ends."
            }
            nm.createNotificationChannel(channel)
        }

        fun postMindfulNudge(context: Context, appLabel: String, budgetMinutes: Int) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            ensureChannel(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val returnIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val notifId = (appLabel.hashCode() and 0x0FFFFFFF) + BASE_NOTIF_ID
            val pi = PendingIntent.getActivity(
                context,
                notifId,
                returnIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle("MOONMARK // ${budgetMinutes}M BUDGET COMPLETE")
                .setContentText("Still intentional on ${appLabel.uppercase()}? Tap to return Home.")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()

            nm.notify(notifId, notification)
        }
    }
}

object DetoxReminderScheduler {

    private const val REQUEST_CODE = 4092

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun requestCodeFor(appLabel: String): Int =
        (appLabel.hashCode() and 0x0FFFFFFF) + REQUEST_CODE

    fun scheduleBudgetNudge(
        context: Context,
        appLabel: String,
        budgetMinutes: Int
    ) {
        if (budgetMinutes <= 0) return
        DetoxReminderReceiver.ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val intent = Intent(context, DetoxReminderReceiver::class.java).apply {
            putExtra(DetoxReminderReceiver.EXTRA_APP_LABEL, appLabel)
            putExtra(DetoxReminderReceiver.EXTRA_BUDGET_MINUTES, budgetMinutes)
        }
        val requestCode = requestCodeFor(appLabel)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val triggerAtMs = System.currentTimeMillis() + budgetMinutes * 60_000L
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
        }
    }

    fun cancelPendingNudge(context: Context, appLabel: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DetoxReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeFor(appLabel),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        runCatching { alarmManager.cancel(pi) }
    }
}
