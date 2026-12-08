package com.jarvis

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver as AndroidBroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

class ReminderReceiver : AndroidBroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            restoreScheduledReminders(context)
            return
        }
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "Aapka Jarvis reminder"
        val reminderId = intent.getIntExtra(EXTRA_ID, -1)
        if (reminderId >= 0) removeSavedReminder(context, reminderId)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Jarvis Reminders", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val openApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Jarvis Reminder")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(
                (System.currentTimeMillis() and 0x7fffffff).toInt(), notification
            )
        } catch (_: SecurityException) {
            // Android 13+ may block notifications until the user grants permission.
        }
    }

    private fun removeSavedReminder(context: Context, id: Int) {
        val saved = readReminders(context)
        for (i in saved.length() - 1 downTo 0) {
            if (saved.optJSONObject(i)?.optInt("id", -1) == id) saved.remove(i)
        }
        securePrefs(context).edit().putString("scheduled_reminders", saved.toString()).apply()
    }

    companion object {
        const val EXTRA_MESSAGE = "reminder_message"
        const val EXTRA_ID = "reminder_id"
        private const val CHANNEL_ID = "jarvis_reminders"

        private fun securePrefs(context: Context) =
            androidx.security.crypto.EncryptedSharedPreferences.create(
                context, "jarvis_secure",
                androidx.security.crypto.MasterKey.Builder(context)
                    .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM).build(),
                androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )

        private fun readReminders(context: Context): org.json.JSONArray = try {
            org.json.JSONArray(securePrefs(context).getString("scheduled_reminders", "[]") ?: "[]")
        } catch (_: Exception) { org.json.JSONArray() }

        private fun restoreScheduledReminders(context: Context) {
            val saved = readReminders(context)
            val manager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
            val now = System.currentTimeMillis()
            for (i in 0 until saved.length()) {
                val item = saved.optJSONObject(i) ?: continue
                val id = item.optInt("id", -1)
                val at = item.optLong("at", 0L)
                val message = item.optString("message", "Aapka Jarvis reminder")
                if (id < 0 || at <= now) continue
                val reminderIntent = Intent(context, ReminderReceiver::class.java)
                    .putExtra(EXTRA_MESSAGE, message).putExtra(EXTRA_ID, id)
                val pending = PendingIntent.getBroadcast(
                    context, id, reminderIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                manager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pending)
            }
        }
    }
}
