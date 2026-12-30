package com.jarvis

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver as AndroidBroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

class ReminderReceiver : AndroidBroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // Opening encrypted storage can be slow right after boot; do it off the main thread.
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            Thread {
                try {
                    restoreScheduledReminders(appContext)
                } finally {
                    pendingResult.finish()
                }
            }.start()
            return
        }
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "Aapka Jarvis reminder"
        val reminderId = intent.getIntExtra(EXTRA_ID, -1)
        val deferredUntil = QuietHours.nextAllowedTime(context, System.currentTimeMillis())
        if (deferredUntil != null && reminderId >= 0) {
            schedule(context, reminderId, message, deferredUntil)
            updateSavedReminderTime(context, reminderId, deferredUntil)
            return
        }
        if (reminderId >= 0) removeSavedReminder(context, reminderId)
        showNotification(context, message, missed = false)
    }

    data class Saved(val id: Int, val at: Long, val message: String)

    companion object {
        const val EXTRA_MESSAGE = "reminder_message"
        const val EXTRA_ID = "reminder_id"
        private const val CHANNEL_ID = "jarvis_reminders"
        private const val PREF_KEY = "scheduled_reminders"

        private fun securePrefs(context: Context) =
            EncryptedSharedPreferences.create(
                context, "jarvis_secure",
                MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )

        private fun readReminders(context: Context): JSONArray = try {
            JSONArray(securePrefs(context).getString(PREF_KEY, "[]") ?: "[]")
        } catch (_: Exception) { JSONArray() }

        private fun schedule(context: Context, id: Int, message: String, at: Long) {
            val intent = Intent(context, ReminderReceiver::class.java)
                .putExtra(EXTRA_MESSAGE, message).putExtra(EXTRA_ID, id)
            val pending = PendingIntent.getBroadcast(
                context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }

        private fun updateSavedReminderTime(context: Context, id: Int, at: Long) {
            val saved = readReminders(context)
            for (i in 0 until saved.length()) {
                val item = saved.optJSONObject(i) ?: continue
                if (item.optInt("id", -1) == id) item.put("at", at)
            }
            securePrefs(context).edit().putString(PREF_KEY, saved.toString()).apply()
        }

        private fun removeSavedReminder(context: Context, id: Int) {
            val saved = readReminders(context)
            for (i in saved.length() - 1 downTo 0) {
                if (saved.optJSONObject(i)?.optInt("id", -1) == id) saved.remove(i)
            }
            securePrefs(context).edit().putString(PREF_KEY, saved.toString()).apply()
        }

        /** Pending reminders, soonest first. */
        fun listSaved(context: Context): List<Saved> {
            val saved = readReminders(context)
            return (0 until saved.length()).mapNotNull { i ->
                val item = saved.optJSONObject(i) ?: return@mapNotNull null
                val id = item.optInt("id", -1)
                if (id < 0) null else Saved(id, item.optLong("at", 0L), item.optString("message"))
            }.sortedBy { it.at }
        }

        /** Cancels the alarm and forgets the saved reminder. */
        fun cancel(context: Context, id: Int) {
            val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pending = PendingIntent.getBroadcast(
                context, id, Intent(context, ReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                manager.cancel(pending)
                pending.cancel()
            }
            removeSavedReminder(context, id)
            SafetyCenter.record(context, "REMINDER_CANCELLED")
        }

        fun showNotification(context: Context, message: String, missed: Boolean) {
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
            val title = if (missed) "Jarvis Reminder (phone band hone se miss hua)" else "Jarvis Reminder"
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build()
            try {
                NotificationManagerCompat.from(context).notify(
                    (System.nanoTime() and 0x7fffffff).toInt(), notification
                )
            } catch (_: SecurityException) {
                // Android 13+ may block notifications until the user grants permission.
            }
        }

        /**
         * Re-arms future reminders after a reboot. Reminders whose time passed while the phone was
         * off are delivered now (marked as missed) instead of being silently dropped, unless quiet
         * hours apply, in which case they wait for the end of the quiet window.
         */
        private fun restoreScheduledReminders(context: Context) {
            val saved = readReminders(context)
            val keep = JSONArray()
            val now = System.currentTimeMillis()
            for (i in 0 until saved.length()) {
                val item = saved.optJSONObject(i) ?: continue
                val id = item.optInt("id", -1)
                val at = item.optLong("at", 0L)
                val message = item.optString("message", "Aapka Jarvis reminder")
                if (id < 0) continue
                if (at > now) {
                    schedule(context, id, message, at)
                    keep.put(item)
                    continue
                }
                val deferredUntil = QuietHours.nextAllowedTime(context, now)
                if (deferredUntil != null) {
                    schedule(context, id, message, deferredUntil)
                    keep.put(JSONObject().put("id", id).put("at", deferredUntil).put("message", message))
                } else {
                    showNotification(context, message, missed = true)
                }
            }
            securePrefs(context).edit().putString(PREF_KEY, keep.toString()).apply()
        }
    }
}
