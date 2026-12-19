package com.jarvis

/**
 * Voice passphrase gate for sensitive commands.
 *
 * Honest boundary: Android's speech recogniser returns text, so this checks **what was said**
 * (a secret passphrase, hashed locally) and grants a short session. It is not a voiceprint
 * biometric — an identical-sounding stranger reading the phrase would also pass. The UI says so.
 */
object VoiceAuthPolicy {
    const val MIN_WORDS = 3
    const val MAX_WORDS = 12
    const val MAX_CHARS = 120
    const val SESSION_MS = 3 * 60_000L
    const val MAX_ATTEMPTS = 3
    const val LOCKOUT_MS = 60_000L

    enum class Result { MATCHED, MISMATCH, UNUSABLE_PHRASE, LOCKED_OUT }

    data class AttemptState(val failedCount: Int, val lockedUntil: Long)

    fun normalize(text: String): String = text.lowercase()
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun words(text: String): List<String> = normalize(text).split(" ").filter { it.isNotBlank() }

    /** A usable passphrase: 3-12 words, at least 8 characters, letters included. */
    fun isValidPhrase(phrase: String): Boolean {
        val normalized = normalize(phrase)
        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        return tokens.size in MIN_WORDS..MAX_WORDS &&
            normalized.length in 8..MAX_CHARS &&
            tokens.any { token -> token.any { it.isLetter() } }
    }

    /**
     * Word-overlap score (0..100) between the spoken text and the stored phrase. Extra words are
     * tolerated, missing words are not.
     */
    fun matchScore(spoken: String, expected: String): Int {
        val expectedWords = words(expected)
        if (expectedWords.isEmpty()) return 0
        val spokenWords = words(spoken).toSet()
        val hits = expectedWords.count { it in spokenWords }
        return hits * 100 / expectedWords.size
    }

    fun evaluate(spoken: String, expected: String, state: AttemptState, now: Long): Pair<Result, AttemptState> {
        if (!isValidPhrase(expected)) return Result.UNUSABLE_PHRASE to state
        if (state.lockedUntil > now) return Result.LOCKED_OUT to state
        // A phrase must be spoken in full: every expected word present, order not enforced.
        val matched = matchScore(spoken, expected) == 100
        return if (matched) {
            Result.MATCHED to AttemptState(0, 0L)
        } else {
            val failures = state.failedCount + 1
            if (failures >= MAX_ATTEMPTS) Result.LOCKED_OUT to AttemptState(0, now + LOCKOUT_MS)
            else Result.MISMATCH to AttemptState(failures, state.lockedUntil)
        }
    }

    fun attemptsRemaining(state: AttemptState, now: Long = System.currentTimeMillis()): Int =
        if (state.lockedUntil > now) 0 else (MAX_ATTEMPTS - state.failedCount).coerceIn(0, MAX_ATTEMPTS)

    fun lockoutRemainingMs(state: AttemptState, now: Long): Long =
        (state.lockedUntil - now).coerceAtLeast(0L)

    fun sessionValid(grantedAt: Long, now: Long, timeoutMs: Long = SESSION_MS): Boolean {
        if (grantedAt <= 0L) return false
        val age = now - grantedAt
        return age >= 0 && age < timeoutMs
    }

    fun describe(): String =
        "Voice authentication ek secret passphrase par chalta hai (3-12 shabd), jiska hash phone par " +
            "rehta hai. Ye awaaz ka biometrics (voiceprint) nahi hai: sahi passphrase bolne wala koi " +
            "bhi vyakti pass kar sakta hai. Galat 3 koshishon par 1 minute ka lockout hai."
}
