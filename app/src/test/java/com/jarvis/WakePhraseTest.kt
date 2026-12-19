package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakePhraseTest {
    @Test fun extractsCommandsAfterEveryVariant() {
        assertEquals("kholo whatsapp", WakePhrase.extractCommand("Jarvis kholo whatsapp"))
        assertEquals("what is the time", WakePhrase.extractCommand("hey jarvis, what is the time"))
        assertEquals("torch on", WakePhrase.extractCommand("OK JARVIS torch on"))
        assertEquals("समय क्या है", WakePhrase.extractCommand("जार्विस समय क्या है"))
    }

    @Test fun wakePhraseAloneHasNoCommand() {
        assertNull(WakePhrase.extractCommand("jarvis"))
        assertNull(WakePhrase.extractCommand("hey jarvis   "))
        assertNull(WakePhrase.extractCommand("jarvis, "))
    }

    @Test fun sentencesWithoutWakePhraseAreIgnored() {
        assertNull(WakePhrase.extractCommand("play some music"))
        assertFalse(WakePhrase.containsWakePhrase("play some music"))
        assertTrue(WakePhrase.containsWakePhrase("ok jarvis play music"))
    }

    @Test fun emptyAndNoisyInputIsSafe() {
        assertNull(WakePhrase.extractCommand(""))
        assertNull(WakePhrase.extractCommand("   "))
        assertEquals("", WakePhrase.normalize("   "))
        assertEquals("hello jarvis", WakePhrase.normalize("Hello   Jarvis"))
    }
}
