package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores the voice passphrase as a salted PBKDF2 hash plus a short-lived unlock session.
 * Sensitive actions require a valid session when this gate is enabled.
 */
object VoiceAuthStore {
    private const val KEY_ENABLED = "voice_auth_enabled"
    private const val KEY_SALT = "voice_auth_salt"
    private const val KEY_HASH = "voice_auth_hash"
    private const val KEY_FAILED = "voice_auth_failed"
    private const val KEY_LOCKED_UNTIL = "voice_auth_locked_until"
    private const val KEY_SESSION_AT = "voice_auth_session_at"

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false) && hasPhrase(context)

    fun hasPhrase(context: Context): Boolean =
        prefs(context).getString(KEY_HASH, "").orEmpty().isNotEmpty()

    fun setPhrase(context: Context, phrase: String): Boolean {
        if (!VoiceAuthPolicy.isValidPhrase(phrase)) return false
        val salt = AppLockPolicy.newSalt()
        val hash = AppLockPolicy.hashSecret(VoiceAuthPolicy.normalize(phrase), salt)
        if (hash.isEmpty()) return false
        prefs(context).edit()
            .putString(KEY_SALT, salt)
            .putString(KEY_HASH, hash)
            .putBoolean(KEY_ENABLED, true)
            .putInt(KEY_FAILED, 0)
            .putLong(KEY_LOCKED_UNTIL, 0L)
            .putLong(KEY_SESSION_AT, 0L)
            .apply()
        SafetyCenter.record(context, "VOICE_AUTH_PHRASE_SET")
        return true
    }

    fun disable(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_ENABLED, false)
            .remove(KEY_SALT)
            .remove(KEY_HASH)
            .putLong(KEY_SESSION_AT, 0L)
            .apply()
        SafetyCenter.record(context, "VOICE_AUTH_DISABLED")
    }

    fun verify(context: Context, spoken: String): VoiceAuthPolicy.Result {
        val prefs = prefs(context)
        val salt = prefs.getString(KEY_SALT, "").orEmpty()
        val hash = prefs.getString(KEY_HASH, "").orEmpty()
        if (salt.isEmpty() || hash.isEmpty()) return VoiceAuthPolicy.Result.UNUSABLE_PHRASE
        val now = System.currentTimeMillis()
        val state = VoiceAuthPolicy.AttemptState(
            prefs.getInt(KEY_FAILED, 0),
            prefs.getLong(KEY_LOCKED_UNTIL, 0L)
        )
        if (state.lockedUntil > now) return VoiceAuthPolicy.Result.LOCKED_OUT

        val candidate = AppLockPolicy.hashSecret(VoiceAuthPolicy.normalize(spoken), salt)
        return if (candidate.isNotEmpty() && AppLockPolicy.verify(
                VoiceAuthPolicy.normalize(spoken), salt, hash
            )
        ) {
            prefs.edit()
                .putInt(KEY_FAILED, 0)
                .putLong(KEY_LOCKED_UNTIL, 0L)
                .putLong(KEY_SESSION_AT, now)
                .apply()
            SafetyCenter.record(context, "VOICE_AUTH_SUCCESS")
            VoiceAuthPolicy.Result.MATCHED
        } else {
            val failures = state.failedCount + 1
            val lockedUntil = if (failures >= VoiceAuthPolicy.MAX_ATTEMPTS) now + VoiceAuthPolicy.LOCKOUT_MS else 0L
            prefs.edit()
                .putInt(KEY_FAILED, if (failures >= VoiceAuthPolicy.MAX_ATTEMPTS) 0 else failures)
                .putLong(KEY_LOCKED_UNTIL, lockedUntil)
                .apply()
            SafetyCenter.record(context, "VOICE_AUTH_FAILED")
            if (lockedUntil > now) VoiceAuthPolicy.Result.LOCKED_OUT else VoiceAuthPolicy.Result.MISMATCH
        }
    }

    fun hasValidSession(context: Context): Boolean = VoiceAuthPolicy.sessionValid(
        prefs(context).getLong(KEY_SESSION_AT, 0L),
        System.currentTimeMillis()
    )

    fun grantSession(context: Context) {
        prefs(context).edit().putLong(KEY_SESSION_AT, System.currentTimeMillis()).apply()
    }

    fun clearSession(context: Context) {
        prefs(context).edit().putLong(KEY_SESSION_AT, 0L).apply()
        SafetyCenter.record(context, "VOICE_AUTH_SESSION_CLEARED")
    }

    fun attemptsRemaining(context: Context): Int = VoiceAuthPolicy.attemptsRemaining(
        VoiceAuthPolicy.AttemptState(
            prefs(context).getInt(KEY_FAILED, 0),
            prefs(context).getLong(KEY_LOCKED_UNTIL, 0L)
        )
    )

    fun lockoutRemainingMs(context: Context): Long = VoiceAuthPolicy.lockoutRemainingMs(
        VoiceAuthPolicy.AttemptState(
            prefs(context).getInt(KEY_FAILED, 0),
            prefs(context).getLong(KEY_LOCKED_UNTIL, 0L)
        ),
        System.currentTimeMillis()
    )

    /** True when a sensitive action must be refused until the owner speaks the passphrase. */
    fun blocksSensitiveAction(context: Context): Boolean =
        isEnabled(context) && !hasValidSession(context)

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}
