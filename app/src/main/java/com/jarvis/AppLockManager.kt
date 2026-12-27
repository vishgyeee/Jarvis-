package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Encrypted storage for the app lock: salted PBKDF2 hash, attempt counters and the unlock session.
 * The PIN never leaves the device and is never written in plain text.
 */
object AppLockManager {
    private const val KEY_ENABLED = "app_lock_enabled"
    private const val KEY_SALT = "app_lock_salt"
    private const val KEY_HASH = "app_lock_hash"
    private const val KEY_FAILED = "app_lock_failed"
    private const val KEY_LOCKED_UNTIL = "app_lock_locked_until"
    private const val KEY_SESSION_AT = "app_lock_session_at"

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false) && hasPin(context)

    fun hasPin(context: Context): Boolean =
        prefs(context).getString(KEY_HASH, "").orEmpty().isNotEmpty()

    /** Sets (or replaces) the PIN; also enables the lock. */
    fun setPin(context: Context, pin: String): Boolean {
        if (!AppLockPolicy.isValidPin(pin)) return false
        val salt = AppLockPolicy.newSalt()
        val hash = AppLockPolicy.hashPin(pin, salt)
        if (hash.isEmpty()) return false
        prefs(context).edit()
            .putString(KEY_SALT, salt)
            .putString(KEY_HASH, hash)
            .putBoolean(KEY_ENABLED, true)
            .putInt(KEY_FAILED, 0)
            .putLong(KEY_LOCKED_UNTIL, 0L)
            .putLong(KEY_SESSION_AT, System.currentTimeMillis())
            .apply()
        SafetyCenter.record(context, "APP_LOCK_PIN_SET")
        return true
    }

    fun disable(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_ENABLED, false)
            .remove(KEY_SALT)
            .remove(KEY_HASH)
            .putInt(KEY_FAILED, 0)
            .putLong(KEY_LOCKED_UNTIL, 0L)
            .putLong(KEY_SESSION_AT, 0L)
            .apply()
        SafetyCenter.record(context, "APP_LOCK_DISABLED")
    }

    fun verify(context: Context, pin: String): Boolean {
        val prefs = prefs(context)
        val salt = prefs.getString(KEY_SALT, "").orEmpty()
        val hash = prefs.getString(KEY_HASH, "").orEmpty()
        if (salt.isEmpty() || hash.isEmpty()) return false
        val state = AppLockPolicy.AttemptState(
            prefs.getInt(KEY_FAILED, 0),
            prefs.getLong(KEY_LOCKED_UNTIL, 0L)
        )
        val now = System.currentTimeMillis()
        if (AppLockPolicy.isLockedOut(state, now)) {
            SafetyCenter.record(context, "APP_LOCK_LOCKED_OUT")
            return false
        }
        return if (AppLockPolicy.verify(pin, salt, hash)) {
            prefs.edit()
                .putInt(KEY_FAILED, 0)
                .putLong(KEY_LOCKED_UNTIL, 0L)
                .putLong(KEY_SESSION_AT, now)
                .apply()
            SafetyCenter.record(context, "APP_UNLOCKED")
            true
        } else {
            val next = AppLockPolicy.registerFailure(state, now)
            prefs.edit()
                .putInt(KEY_FAILED, next.failedCount)
                .putLong(KEY_LOCKED_UNTIL, next.lockedUntil)
                .apply()
            SafetyCenter.record(context, "APP_UNLOCK_FAILED")
            false
        }
    }

    fun isSessionValid(context: Context): Boolean = AppLockPolicy.sessionValid(
        prefs(context).getLong(KEY_SESSION_AT, 0L),
        System.currentTimeMillis()
    )

    fun markUnlocked(context: Context) {
        prefs(context).edit().putLong(KEY_SESSION_AT, System.currentTimeMillis()).apply()
    }

    fun lockNow(context: Context) {
        prefs(context).edit().putLong(KEY_SESSION_AT, 0L).apply()
        SafetyCenter.record(context, "APP_LOCKED_MANUALLY")
    }

    /** True when the app must show the lock screen before the UI. */
    fun isLockRequired(context: Context): Boolean = isEnabled(context) && !isSessionValid(context)

    fun attemptsRemaining(context: Context): Int = AppLockPolicy.attemptsRemaining(
        AppLockPolicy.AttemptState(
            prefs(context).getInt(KEY_FAILED, 0),
            prefs(context).getLong(KEY_LOCKED_UNTIL, 0L)
        )
    )

    fun lockoutRemainingMs(context: Context): Long = AppLockPolicy.lockoutRemainingMs(
        AppLockPolicy.AttemptState(
            prefs(context).getInt(KEY_FAILED, 0),
            prefs(context).getLong(KEY_LOCKED_UNTIL, 0L)
        ),
        System.currentTimeMillis()
    )

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}
