package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmotionEngineTest {
    @Test fun emptyTextIsNeutral() {
        val reading = EmotionEngine.read("   ")
        assertEquals(EmotionEngine.Emotion.NEUTRAL, reading.emotion)
        assertEquals(0, reading.confidencePercent)
        assertEquals("", reading.toneInstruction)
    }

    @Test fun plainTextStaysNeutral() {
        val reading = EmotionEngine.read("Please open the settings menu")
        assertEquals(EmotionEngine.Emotion.NEUTRAL, reading.emotion)
        assertNull(EmotionEngine.guidance("Please open the settings menu"))
    }

    @Test fun happinessIsDetected() {
        val reading = EmotionEngine.read("I am so happy today, thanks a lot!")
        assertEquals(EmotionEngine.Emotion.HAPPY, reading.emotion)
        assertTrue(reading.confidencePercent in 30..95)
        assertTrue(reading.toneInstruction.contains("positive"))
    }

    @Test fun stressInHinglishIsDetected() {
        val reading = EmotionEngine.read("Main bahut pareshan hoon, tension ho rahi hai")
        assertEquals(EmotionEngine.Emotion.STRESSED, reading.emotion)
        assertTrue(reading.cue.contains("text"))
        assertTrue(EmotionEngine.isNegative(reading.emotion))
    }

    @Test fun shoutingAndAngerWordsWin() {
        val reading = EmotionEngine.read("THIS IS BAKWAS!!! I HATE IT!!!")
        assertEquals(EmotionEngine.Emotion.ANGRY, reading.emotion)
        assertTrue(reading.toneInstruction.contains("Shaant") || reading.toneInstruction.contains("shaant"))
    }

    @Test fun sadnessAndNegatedHappiness() {
        assertEquals(
            EmotionEngine.Emotion.SAD,
            EmotionEngine.read("yaar main udaas hoon, akela feel ho raha hai").emotion
        )
        assertEquals(
            EmotionEngine.Emotion.SAD,
            EmotionEngine.read("I am not happy").emotion
        )
    }

    @Test fun excitementUsesPunctuation() {
        val reading = EmotionEngine.read("wow!! finally!!")
        assertEquals(EmotionEngine.Emotion.EXCITED, reading.emotion)
    }

    @Test fun prefixesAreShortAndProfileAware() {
        assertNull(EmotionEngine.prefixFor(EmotionEngine.Emotion.NEUTRAL, Personality.Profile.FRIENDLY))
        assertTrue(
            EmotionEngine.prefixFor(EmotionEngine.Emotion.SAD, Personality.Profile.WITTY)!!.contains("joke")
        )
        assertTrue(
            EmotionEngine.prefixFor(EmotionEngine.Emotion.SAD, Personality.Profile.MENTOR)!!.contains("samajh")
        )
        EmotionEngine.Emotion.entries.forEach {
            if (it != EmotionEngine.Emotion.NEUTRAL) assertTrue(EmotionEngine.toneInstruction(it).isNotBlank())
        }
    }

    @Test fun guidanceIsOnlyForEmotionalText() {
        assertNull(EmotionEngine.guidance("what is the time"))
        assertTrue(EmotionEngine.guidance("I am very stressed about the deadline")!!.isNotBlank())
    }
}
