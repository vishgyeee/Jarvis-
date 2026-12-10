package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class CommandParsingTest {
    @Test fun stopCommandAcceptsPunctuationAndWakeWordPrefix() {
        assertTrue(VoiceText.isStopCommand("Ruko."))
        assertTrue(VoiceText.isStopCommand("रुको।"))
        assertTrue(VoiceText.isStopCommand("Jarvis, stop"))
        assertTrue(VoiceText.isStopCommand("जार्विस रुको"))
        assertFalse(VoiceText.isStopCommand("torch band kar do"))
        assertFalse(VoiceText.isStopCommand("stop the music please"))
    }

    @Test fun wakeWordIsFoundInSpellingVariants() {
        assertEquals("torch chalu karo", VoiceText.commandAfterWakeWord("Jarvis, torch chalu karo"))
        assertEquals("", VoiceText.commandAfterWakeWord("jarvis"))
        assertNull(VoiceText.commandAfterWakeWord("hello there"))
        assertTrue(VoiceText.commandAfterWakeWord("जारविस टॉर्च चालू करो")!!.startsWith("टॉर्च"))
        assertEquals("torch on", VoiceText.firstCommand(listOf("service torch on", "jarvis torch on")))
        assertNull(VoiceText.firstCommand(listOf("hello", "jarvis")))
    }

    @Test fun openCommandNeedsAnAppName() {
        assertTrue(VoiceText.isOpenCommand("open whatsapp"))
        assertTrue(VoiceText.isOpenCommand("Jarvis, launch Chrome"))
        assertFalse(VoiceText.isOpenCommand("open"))
        assertFalse(VoiceText.isOpenCommand("opening hours of bank"))
        assertFalse(VoiceText.isOpenCommand("what does open source mean"))
    }

    @Test fun spokenNumbersBeforeDurationUnitsBecomeDigits() {
        assertEquals("5 minute baad", VoiceText.normalizeDurationWords("paanch minute baad"))
        assertEquals("2 ghanta ka timer", VoiceText.normalizeDurationWords("do ghante ka timer"))
        assertEquals("1 minute ruko", VoiceText.normalizeDurationWords("ek minute ruko"))
        assertEquals("15 minute ka timer", VoiceText.normalizeDurationWords("pandrah minute ka timer"))
        assertEquals("3 ghanta", VoiceText.normalizeDurationWords("3 ghante"))
        assertEquals("kar do", VoiceText.normalizeDurationWords("kar do"))
    }

    @Test fun reminderWithEnglishWordOrder() {
        val ok = ReminderParser.parse("in 10 minutes remind me to drink water") as ReminderParser.Outcome.Ok
        assertEquals(10L, ok.amount)
        assertEquals(ReminderParser.Kind.MINUTE, ok.kind)
        assertEquals(600_000L, ok.delayMillis)
        assertEquals("drink water", ok.message)
    }

    @Test fun reminderWithHinglishWordOrder() {
        val hours = ReminderParser.parse("2 ghanta baad meeting yaad dilana") as ReminderParser.Outcome.Ok
        assertEquals(ReminderParser.Kind.HOUR, hours.kind)
        assertEquals(7_200_000L, hours.delayMillis)
        assertEquals("meeting", hours.message)
        val first = ReminderParser.parse("pani peene yaad dilana 10 minute baad") as ReminderParser.Outcome.Ok
        assertEquals("pani peene", first.message)
        val mein = ReminderParser.parse("10 minute mein chai yaad dilana") as ReminderParser.Outcome.Ok
        assertEquals("chai", mein.message)
    }

    @Test fun reminderWithDevanagariBaad() {
        val ok = ReminderParser.parse("10 minute बाद पानी पीने remind") as ReminderParser.Outcome.Ok
        assertEquals(600_000L, ok.delayMillis)
        assertEquals("पानी पीने", ok.message)
    }

    @Test fun reminderRangeAppliesToEveryUnit() {
        assertEquals(ReminderParser.Outcome.OutOfRange, ReminderParser.parse("remind me in 500 hours"))
        assertEquals(ReminderParser.Outcome.OutOfRange, ReminderParser.parse("in 0 minutes remind me"))
        assertEquals(ReminderParser.Outcome.NeedsDuration, ReminderParser.parse("remind me later"))
        val ok = ReminderParser.parse("remind me in 90 seconds") as ReminderParser.Outcome.Ok
        assertEquals(90_000L, ok.delayMillis)
        assertEquals(ReminderParser.DEFAULT_MESSAGE, ok.message)
    }

    @Test fun chatHistoryAlwaysStartsWithUserTurn() {
        val even = (1..11).flatMap {
            listOf(ChatHistoryPolicy.Turn("user", "q$it"), ChatHistoryPolicy.Turn("assistant", "a$it"))
        }
        val trimmedEven = ChatHistoryPolicy.trim(even)
        assertEquals("user", trimmedEven.first().role)
        assertTrue(trimmedEven.size <= 20)
        val odd = listOf(ChatHistoryPolicy.Turn("user", "q1")) + (1..10).flatMap {
            listOf(ChatHistoryPolicy.Turn("assistant", "a$it"), ChatHistoryPolicy.Turn("user", "q${it + 1}"))
        }
        val trimmedOdd = ChatHistoryPolicy.trim(odd)
        assertEquals("q2", trimmedOdd.first().content)
        assertEquals("q11", trimmedOdd.last().content)
    }

    @Test fun chatHistoryDropsBlankAndUnknownTurns() {
        val result = ChatHistoryPolicy.trim(
            listOf(
                ChatHistoryPolicy.Turn("assistant", "hi"),
                ChatHistoryPolicy.Turn("user", "  "),
                ChatHistoryPolicy.Turn("system", "x"),
                ChatHistoryPolicy.Turn("user", "real")
            )
        )
        assertEquals(listOf(ChatHistoryPolicy.Turn("user", "real")), result)
    }

    @Test fun providerErrorsAreFriendly() {
        assertTrue(ProviderErrors.describe(401).contains("API key"))
        assertTrue(ProviderErrors.describe(429).contains("quota"))
        assertTrue(ProviderErrors.describe(503).contains("busy"))
        assertTrue(ProviderErrors.describe(404).contains("404"))
        assertTrue(ProviderErrors.describeNetwork(SocketTimeoutException("x")).contains("time par"))
        assertTrue(ProviderErrors.describeNetwork(UnknownHostException("h")).contains("Internet"))
        assertTrue(ProviderErrors.describeNetwork(IOException("boom")).contains("boom"))
    }

    @Test fun geminiModelIsNotTheShutDownOne() {
        assertFalse(AiModels.GEMINI.startsWith("gemini-2.0"))
        assertTrue(AiModels.GEMINI_URL.contains(AiModels.GEMINI))
    }
}
