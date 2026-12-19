package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockPolicyTest {
    private val salt = "c2FsdHNhbHRzYWx0MTI="

    @Test fun pinFormatIsStrict() {
        assertTrue(AppLockPolicy.isValidPin("1234"))
        assertTrue(AppLockPolicy.isValidPin("12345678"))
        assertFalse(AppLockPolicy.isValidPin("123"))
        assertFalse(AppLockPolicy.isValidPin("123456789"))
        assertFalse(AppLockPolicy.isValidPin("12a4"))
        assertFalse(AppLockPolicy.isValidPin(""))
        assertFalse(AppLockPolicy.isValidPin("  1234"))
    }

    @Test fun saltsAreUniqueAndHashesAreSalted() {
        val first = AppLockPolicy.newSalt()
        val second = AppLockPolicy.newSalt()
        assertTrue(first.isNotEmpty())
        assertNotEquals(first, second)

        val hashA = AppLockPolicy.hashPin("1234", first)
        val hashB = AppLockPolicy.hashPin("1234", second)
        assertTrue(hashA.isNotEmpty())
        assertNotEquals(hashA, hashB)
        assertEquals(hashA, AppLockPolicy.hashPin("1234", first))
    }

    @Test fun invalidPinHasNoHash() {
        assertEquals("", AppLockPolicy.hashPin("12", salt))
        assertEquals("", AppLockPolicy.hashPin("abcd", salt))
        assertEquals("", AppLockPolicy.hashPin("1234", ""))
    }

    @Test fun verifyAcceptsOnlyTheRightSecret() {
        val hash = AppLockPolicy.hashPin("1234", salt)
        assertTrue(AppLockPolicy.verify("1234", salt, hash))
        assertFalse(AppLockPolicy.verify("1235", salt, hash))
        assertFalse(AppLockPolicy.verify("", salt, hash))
        assertFalse(AppLockPolicy.verify("1234", salt, ""))
        assertFalse(AppLockPolicy.verify("1234", "", hash))
    }

    @Test fun nonNumericSecretsAreHashedToo() {
        val phraseHash = AppLockPolicy.hashSecret("mera raaz teen shabd", salt)
        assertTrue(phraseHash.isNotEmpty())
        assertTrue(AppLockPolicy.verify("mera raaz teen shabd", salt, phraseHash))
        assertFalse(AppLockPolicy.verify("mera raaz do shabd", salt, phraseHash))
    }

    @Test fun failuresAccumulateAndThenLockOut() {
        var state = AppLockPolicy.AttemptState(0, 0L)
        val now = 1_000_000L
        state = AppLockPolicy.registerFailure(state, now)
        assertEquals(1, state.failedCount)
        assertEquals(0L, state.lockedUntil)
        repeat(AppLockPolicy.MAX_ATTEMPTS - 2) { state = AppLockPolicy.registerFailure(state, now) }
        assertEquals(AppLockPolicy.MAX_ATTEMPTS - 1, state.failedCount)
        state = AppLockPolicy.registerFailure(state, now)
        assertEquals(0, state.failedCount)
        assertEquals(now + AppLockPolicy.LOCKOUT_MS, state.lockedUntil)
        assertTrue(AppLockPolicy.isLockedOut(state, now))
        assertFalse(AppLockPolicy.isLockedOut(state, now + AppLockPolicy.LOCKOUT_MS))
    }

    @Test fun attemptsAndRemainingLockoutAreBounded() {
        assertEquals(AppLockPolicy.MAX_ATTEMPTS, AppLockPolicy.attemptsRemaining(AppLockPolicy.AttemptState(0, 0L)))
        assertEquals(1, AppLockPolicy.attemptsRemaining(AppLockPolicy.AttemptState(4, 0L)))
        assertEquals(0, AppLockPolicy.attemptsRemaining(AppLockPolicy.AttemptState(9, 0L)))
        val locked = AppLockPolicy.AttemptState(0, 5_000L)
        assertEquals(3_000L, AppLockPolicy.lockoutRemainingMs(locked, 2_000L))
        assertEquals(0L, AppLockPolicy.lockoutRemainingMs(locked, 9_000L))
    }

    @Test fun sessionsExpire() {
        val now = 10_000_000L
        assertFalse(AppLockPolicy.sessionValid(0L, now))
        assertTrue(AppLockPolicy.sessionValid(now - 1_000L, now))
        assertFalse(AppLockPolicy.sessionValid(now - AppLockPolicy.SESSION_TIMEOUT_MS, now))
        assertFalse(AppLockPolicy.sessionValid(now + 5_000L, now))
    }

    @Test fun descriptionMentionsHashingAndTimeout() {
        val text = AppLockPolicy.describe()
        assertTrue(text.contains("PBKDF2"))
        assertTrue(text.contains("hash"))
        assertTrue(text.contains("fingerprint") || text.contains("face"))
    }
}
