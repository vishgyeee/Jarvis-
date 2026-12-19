package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackPolicyTest {
    private fun event(helpful: Boolean, style: Int, tag: String = "general"): FeedbackPolicy.Event =
        FeedbackPolicy.Event(at = 1_000L, helpful = helpful, style = style, provider = 0, tag = tag)

    @Test fun summaryOfEmptyHistory() {
        val summary = FeedbackPolicy.summarize(emptyList())
        assertEquals(0, summary.total)
        assertEquals(0, summary.helpfulPercent)
        assertNull(summary.bestStyle)
        assertTrue(summary.note.contains("koi feedback record nahi"))
    }

    @Test fun helpfulStyleIsRecognised() {
        val events = listOf(
            event(true, 1), event(true, 1), event(true, 1), event(true, 1), event(true, 1)
        )
        val summary = FeedbackPolicy.summarize(events)
        assertEquals(5, summary.total)
        assertEquals(100, summary.helpfulPercent)
        assertEquals(1, summary.bestStyle)
        assertEquals(100, summary.bestStylePercent)
        assertTrue(summary.note.contains("Short"))
    }

    @Test fun weakStyleIsCalledOut() {
        val events = listOf(
            event(false, 2), event(false, 2), event(false, 2), event(true, 0), event(true, 0)
        )
        val summary = FeedbackPolicy.summarize(events)
        assertEquals(5, summary.total)
        assertEquals(40, summary.helpfulPercent)
        assertNull(summary.bestStyle)
        assertEquals(2, summary.weakestStyle)
        assertTrue(summary.note.contains("kam helpful"))
    }

    @Test fun hintNeedsEnoughEvidence() {
        val few = listOf(event(true, 1), event(true, 1), event(true, 1), event(true, 1))
        assertNull(FeedbackPolicy.preferenceLine(few))
        val enough = few + listOf(event(true, 1))
        val line = FeedbackPolicy.preferenceLine(enough)!!
        assertTrue(line.contains("Short"))
        assertTrue(line.contains("local ratings"))
    }

    @Test fun preferenceLineStaysNullWithoutSignal() {
        val mixed = (0 until 6).map { event(it % 2 == 0, it % 3) }
        assertNull(FeedbackPolicy.preferenceLine(mixed))
    }

    @Test fun historyIsCappedAndNormalised() {
        var events = emptyList<FeedbackPolicy.Event>()
        repeat(FeedbackPolicy.MAX_EVENTS + 25) {
            events = FeedbackPolicy.add(events, event(it % 2 == 0, 7, tag = "TECH"))
        }
        assertEquals(FeedbackPolicy.MAX_EVENTS, events.size)
        assertTrue(events.all { it.style == 2 && it.tag == "tech" })
        assertEquals(FeedbackPolicy.MAX_EVENTS, FeedbackPolicy.trim(events + events.take(10)).size)
    }

    @Test fun topicTagsAreCoarseAndLocal() {
        assertEquals("money", FeedbackPolicy.tagFor("EMI kaise kam karun?"))
        assertEquals("study", FeedbackPolicy.tagFor("exam ki padhai plan"))
        assertEquals("health", FeedbackPolicy.tagFor("doctor ke paas kab jana chahiye"))
        assertEquals("tech", FeedbackPolicy.tagFor("python error aa raha hai"))
        assertEquals("travel", FeedbackPolicy.tagFor("train se trip plan"))
        assertEquals("general", FeedbackPolicy.tagFor("hello there"))
    }

    @Test fun styleAndProviderAreClamped() {
        assertEquals(0, FeedbackPolicy.normalizeStyle(-3))
        assertEquals(2, FeedbackPolicy.normalizeStyle(9))
        assertEquals(0, FeedbackPolicy.normalize(event(true, 5)).provider)
    }
}
