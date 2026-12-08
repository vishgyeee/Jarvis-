package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.Calendar

object QuietHours {
    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context, "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean("quiet_hours_enabled", false)

    fun startMinute(context: Context): Int = prefs(context).getInt("quiet_hours_start", 22 * 60)

    fun endMinute(context: Context): Int = prefs(context).getInt("quiet_hours_end", 7 * 60)

    fun set(context: Context, enabled: Boolean, startMinute: Int, endMinute: Int) {
        require(startMinute in 0..1439 && endMinute in 0..1439 && startMinute != endMinute)
        prefs(context).edit()
            .putBoolean("quiet_hours_enabled", enabled)
            .putInt("quiet_hours_start", startMinute)
            .putInt("quiet_hours_end", endMinute)
            .apply()
        SafetyCenter.record(context, if (enabled) "QUIET_HOURS_ENABLED" else "QUIET_HOURS_DISABLED")
    }

    internal fun isQuietMinute(minute: Int, start: Int, end: Int): Boolean {
        if (minute !in 0..1439 || start !in 0..1439 || end !in 0..1439 || start == end) return false
        return if (start < end) minute >= start && minute < end
            else minute >= start || minute < end
    }

    fun nextAllowedTime(context: Context, nowMillis: Long): Long? {
        if (!isEnabled(context)) return null
        val p = prefs(context)
        val start = p.getInt("quiet_hours_start", 22 * 60)
        val end = p.getInt("quiet_hours_end", 7 * 60)
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val quiet = isQuietMinute(minute, start, end)
        if (!quiet) return null
        val target = now.clone() as Calendar
        target.set(Calendar.HOUR_OF_DAY, end / 60)
        target.set(Calendar.MINUTE, end % 60)
        target.set(Calendar.SECOND, 0)
        target.set(Calendar.MILLISECOND, 0)
        if (target.timeInMillis <= nowMillis) target.add(Calendar.DAY_OF_YEAR, 1)
        return target.timeInMillis
    }
}
