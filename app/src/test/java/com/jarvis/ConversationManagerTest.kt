package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationManagerTest {
    @Test fun detectsPureSmallTalk() {
        assertEquals(ConversationManager.Intent.GREETING, ConversationManager.localIntent("Hi"))
        assertEquals(ConversationManager.Intent.GREETING, ConversationManager.localIntent("hello jarvis"))
        assertEquals(ConversationManager.Intent.THANKS, ConversationManager.localIntent("thank you"))
        assertEquals(ConversationManager.Intent.GOODBYE, ConversationManager.localIntent("bye"))
        assertEquals(ConversationManager.Intent.HOW_ARE_YOU, ConversationManager.localIntent("kaise ho"))
        assertEquals(ConversationManager.Intent.WHO_ARE_YOU, ConversationManager.localIntent("kaun ho"))
    }

    @Test fun realQuestionsAreNotSmallTalk() {
        assertNull(ConversationManager.localIntent("what is inflation"))
        assertNull(ConversationManager.localIntent("hi, what is inflation"))
        assertNull(ConversationManager.localIntent("open whatsapp please"))
        assertNull(ConversationManager.localIntent(""))
    }

    @Test fun followUpDetectionCoversHindiAndEnglish() {
        assertTrue(ConversationManager.isFollowUp("aur batao"))
        assertTrue(ConversationManager.isFollowUp("is it safe"))
        assertTrue(ConversationManager.isFollowUp("kyun hota hai"))
        assertFalse(ConversationManager.isFollowUp("what is GST"))
        assertFalse(ConversationManager.isFollowUp(""))
    }

    @Test fun followUpIsRewrittenWithContext() {
        val rewrite = ConversationManager.rewrite(
            "aur batao",
            "What is inflation?",
            "Inflation is a rise in prices."
        )
        assertTrue(rewrite.usedContext)
        assertTrue(rewrite.text.contains("Pichla sawaal: What is inflation?"))
        assertTrue(rewrite.text.contains("Follow-up: aur batao"))
        assertTrue(rewrite.text.contains("reference data only"))
        assertEquals("pichle sawaal ke context ke saath", rewrite.reason)
    }

    @Test fun newQuestionPassesThroughUnchanged() {
        val rewrite = ConversationManager.rewrite("What is GST?", "What is inflation?", "Prices rise.")
        assertFalse(rewrite.usedContext)
        assertEquals("What is GST?", rewrite.text)
        assertEquals("naya sawaal", rewrite.reason)
    }

    @Test fun firstQuestionHasNoContext() {
        val rewrite = ConversationManager.rewrite("aur batao", null, null)
        assertFalse(rewrite.usedContext)
        assertEquals("aur batao", rewrite.text)
    }

    @Test fun contextIsTruncatedToKeepPromptsSmall() {
        val longQuestion = "x".repeat(1000)
        val rewrite = ConversationManager.rewrite("aur batao", longQuestion, "y".repeat(5000))
        assertTrue(rewrite.text.length < 1200)
    }

    @Test fun historyIsCapped() {
        var history = emptyList<ConversationManager.Turn>()
        repeat(12) { history = ConversationManager.remember(history, "q$it", "a$it") }
        assertEquals(ConversationManager.MAX_TURNS, history.size)
        assertEquals("q11", history.last().question)
        assertEquals(history, ConversationManager.remember(history, "  ", "ignored"))
    }

    @Test fun everyIntentHasALocalReply() {
        for (profile in Personality.Profile.entries) {
            for (intent in ConversationManager.Intent.entries) {
                val reply = ConversationManager.localReply(intent, profile, 9, 0)
                assertTrue(reply.isNotBlank())
            }
        }
    }
}
