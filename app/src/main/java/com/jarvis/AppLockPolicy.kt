package com.jarvis

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Pure app-lock rules: PIN format, PBKDF2 hashing, failed-attempt lockout and session expiry.
 *
 * The PIN itself is never stored — only a salted PBKDF2 hash. All time values are injected so the
 * behaviour can be unit-tested without waiting.
 */
object AppLockPolicy {
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 8
    const val MAX_ATTEMPTS = 5
    const val LOCKOUT_MS = 30_000L
    const val SESSION_TIMEOUT_MS = 5 * 60_000L
    private const val ITERATIONS = 40_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    data class AttemptState(val failedCount: Int, val lockedUntil: Long)

    fun isValidPin(pin: String): Boolean =
        pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it.isDigit() }

    fun newSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    /** PBKDF2-HMAC-SHA1 hash of the PIN, base64 encoded. Empty string when input is invalid. */
    fun hashSecret(secret: String, saltBase64: String): String {
        if (secret.isEmpty() || saltBase64.isEmpty()) return ""
        return try {
            val salt = Base64.getDecoder().decode(saltBase64)
            val spec = PBEKeySpec(secret.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            Base64.getEncoder().encodeToString(factory.generateSecret(spec).encoded)
        } catch (_: Exception) {
            ""
        }
    }

    fun hashPin(pin: String, saltBase64: String): String {
        if (!isValidPin(pin)) return ""
        return hashSecret(pin, saltBase64)
    }

    /** Constant-time comparison of two hashes. */
    fun verify(pin: String, saltBase64: String, expectedHash: String): Boolean {
        if (pin.isEmpty() || saltBase64.isEmpty() || expectedHash.isEmpty()) return false
        val actual = if (isValidPin(pin)) hashPin(pin, saltBase64) else hashSecret(pin, saltBase64)
        if (actual.isEmpty()) return false
        return MessageDigest.isEqual(actual.toByteArray(), expectedHash.toByteArray())
    }

    fun registerFailure(current: AttemptState, now: Long): AttemptState {
        val failures = current.failedCount + 1
        return if (failures >= MAX_ATTEMPTS) {
            AttemptState(0, now + LOCKOUT_MS)
        } else {
            AttemptState(failures, current.lockedUntil)
        }
    }

    fun isLockedOut(state: AttemptState, now: Long): Boolean = state.lockedUntil > now

    fun lockoutRemainingMs(state: AttemptState, now: Long): Long =
        (state.lockedUntil - now).coerceAtLeast(0L)

    fun attemptsRemaining(state: AttemptState): Int =
        (MAX_ATTEMPTS - state.failedCount).coerceIn(0, MAX_ATTEMPTS)

    /** A session is valid for [timeoutMs] after the last successful unlock. */
    fun sessionValid(unlockedAt: Long, now: Long, timeoutMs: Long = SESSION_TIMEOUT_MS): Boolean {
        if (unlockedAt <= 0L) return false
        val age = now - unlockedAt
        return age >= 0 && age < timeoutMs
    }

    /** Short, honest description of what the lock protects. */
    fun describe(): String =
        "App lock sirf is phone par chalta hai: 4-8 digit PIN ka salted PBKDF2 hash store hota hai, " +
            "PIN kabhi plain text mein save nahi hota. Session " + (SESSION_TIMEOUT_MS / 60_000) +
            " minute tak valid rehta hai; phone ke fingerprint/face/PIN se bhi unlock kar sakte ho."
}
