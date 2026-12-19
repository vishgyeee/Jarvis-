package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceAuthPolicyTest {
    private val phrase = "mera raaz teen shabd"

    @Test fun normaliseStripsPunctuationAndCase() {
        assertEquals("mera raaz", VoiceAuthPolicy.normalize("  Mera, Raaz!  "))
        assertEquals(listOf("mera", "raaz", "teen"), VoiceAuthPolicy.words("Mera raaz teen."))
        assertEquals(emptyList<String>(), VoiceAuthPolicy.words("!!!"))
    }

    @Test fun phraseRulesAreEnforced() {
        assertTrue(VoiceAuthPolicy.isValidPhrase("mera raaz teen shabd"))
        assertTrue(VoiceAuthPolicy.isValidPhrase("alpha beta gamma delta"))
        assertFalse(VoiceAuthPolicy.isValidPhrase("alpha beta"))
        assertFalse(VoiceAuthPolicy.isValidPhrase("a b c"))
        assertFalse(VoiceAuthPolicy.isValidPhrase(""))
        assertFalse(VoiceAuthPolicy.isValidPhrase("1234 1234 1234"))
        val tooLong = (1..15).joinToString(" ") { "word$it" }
        assertFalse(VoiceAuthPolicy.isValidPhrase(tooLong))
    }

    @Test fun matchScoreCountsCoveredWords() {
        assertEquals(100, VoiceAuthPolicy.matchScore(phrase, phrase))
        assertEquals(0, VoiceAuthPolicy.matchScore("kuch aur hi bol diya", phrase))
        assertEquals(50, VoiceAuthPolicy.matchScore("mera raaz", phrase))
        assertEquals(0, VoiceAuthPolicy.matchScore("mera raaz", ""))
    }

    @Test fun speakingTheWholePhraseGrantsAccess() {
        val (result, state) = VoiceAuthPolicy.evaluate(
            "Mera raaz teen shabd!", phrase, VoiceAuthPolicy.AttemptState(0, 0L), 1_000L
        )
        assertEquals(VoiceAuthPolicy.Result.MATCHED, result)
        assertEquals(0, state.failedCount)
        assertEquals(0L, state.lockedUntil)
    }

    @Test fun wrongPhraseCountsAsFailure() {
        val (result, state) = VoiceAuthPolicy.evaluate(
            "galat phrase bol diya", phrase, VoiceAuthPolicy.AttemptState(0, 0L), 1_000L
        )
        assertEquals(VoiceAuthPolicy.Result.MISMATCH, result)
        assertEquals(1, state.failedCount)
    }

    @Test fun threeFailuresLockTheGate() {
        var state = VoiceAuthPolicy.AttemptState(0, 0L)
        val now = 50_000L
        repeat(VoiceAuthPolicy.MAX_ATTEMPTS - 1) {
            val (_, next) = VoiceAuthPolicy.evaluate("galat", phrase, state, now)
            state = next
        }
        val (result, locked) = VoiceAuthPolicy.evaluate("galat", phrase, state, now)
        assertEquals(VoiceAuthPolicy.Result.LOCKED_OUT, result)
        assertEquals(now + VoiceAuthPolicy.LOCKOUT_MS, locked.lockedUntil)

        val (again, _) = VoiceAuthPolicy.evaluate(phrase, phrase, locked, now + 1)
        assertEquals(VoiceAuthPolicy.Result.LOCKED_OUT, again)
    }

    @Test fun unusableStoredPhraseIsReported() {
        val (result, _) = VoiceAuthPolicy.evaluate("kuch bhi", "abc", VoiceAuthPolicy.AttemptState(0, 0L), 1L)
        assertEquals(VoiceAuthPolicy.Result.UNUSABLE_PHRASE, result)
    }

    @Test fun sessionsExpireQuickly() {
        val now = 9_000_000L
        assertTrue(VoiceAuthPolicy.sessionValid(now - 1_000L, now))
        assertFalse(VoiceAuthPolicy.sessionValid(now - VoiceAuthPolicy.SESSION_MS, now))
        assertFalse(VoiceAuthPolicy.sessionValid(0L, now))
    }

    @Test fun attemptsAndLockoutAreExposed() {
        assertEquals(3, VoiceAuthPolicy.attemptsRemaining(VoiceAuthPolicy.AttemptState(0, 0L), 10L))
        assertEquals(1, VoiceAuthPolicy.attemptsRemaining(VoiceAuthPolicy.AttemptState(2, 0L), 10L))
        assertEquals(0, VoiceAuthPolicy.attemptsRemaining(VoiceAuthPolicy.AttemptState(0, 5_000L), 10L))
        assertEquals(5_000L, VoiceAuthPolicy.lockoutRemainingMs(VoiceAuthPolicy.AttemptState(0, 15_000L), 10_000L))
        assertEquals(0L, VoiceAuthPolicy.lockoutRemainingMs(VoiceAuthPolicy.AttemptState(0, 0L), 10_000L))
    }

    @Test fun descriptionIsHonestAboutVoiceprint() {
        val text = VoiceAuthPolicy.describe()
        assertTrue(text.contains("passphrase"))
        assertTrue(text.contains("voiceprint"))
        assertTrue(text.contains("nahi") || text.contains("not"))
    }
}
