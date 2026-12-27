package com.jarvis

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiClientTest {
    private fun messages(vararg pairs: Pair<String, String>) =
        pairs.map { AiClient.Message(it.first, it.second) }

    private fun body(provider: Int, history: List<AiClient.Message>, system: String = "SYS") =
        JSONObject(
            AiClient.buildRequestBody(
                provider = provider,
                model = "test-model",
                systemPrompt = system,
                messages = history,
                maxTokens = 300
            )
        )

    @Test fun claudeBodyCarriesSystemPromptAndHistory() {
        val json = body(AiProviders.CLAUDE, messages("user" to "hi", "assistant" to "hello", "user" to "how are you"))
        assertEquals("test-model", json.getString("model"))
        assertEquals("SYS", json.getString("system"))
        val history = json.getJSONArray("messages")
        assertEquals(3, history.length())
        assertEquals("user", history.getJSONObject(0).getString("role"))
        assertEquals("assistant", history.getJSONObject(1).getString("role"))
        assertEquals("how are you", history.getJSONObject(2).getString("content"))
    }

    @Test fun geminiUsesSystemInstructionInsteadOfPrefilledTurns() {
        val json = body(AiProviders.GEMINI, messages("user" to "hi"))
        assertEquals(
            "SYS",
            json.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text")
        )
        val contents = json.getJSONArray("contents")
        assertEquals(1, contents.length())
        assertEquals("user", contents.getJSONObject(0).getString("role"))
        assertEquals("hi",
            contents.getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text"))
    }

    @Test fun geminiHistoryMapsAssistantRoleToModel() {
        val json = body(AiProviders.GEMINI, messages("user" to "hi", "assistant" to "hello", "user" to "bye"))
        val contents = json.getJSONArray("contents")
        assertEquals(3, contents.length())
        assertEquals("model", contents.getJSONObject(1).getString("role"))
        assertEquals("user", contents.getJSONObject(2).getString("role"))
    }

    @Test fun openRouterStartsWithSystemMessage() {
        val json = body(AiProviders.OPENROUTER, messages("user" to "hi"))
        val list = json.getJSONArray("messages")
        assertEquals("system", list.getJSONObject(0).getString("role"))
        assertEquals("SYS", list.getJSONObject(0).getString("content"))
        assertEquals("user", list.getJSONObject(1).getString("role"))
    }

    @Test fun historyIsBoundedAndBlankEntriesAreDropped() {
        val longHistory = (1..40).map { AiClient.Message("user", "message $it") }
        val json = body(AiProviders.CLAUDE, longHistory)
        val list = json.getJSONArray("messages")
        assertEquals(AiClient.MAX_HISTORY_MESSAGES, list.length())
        assertEquals("message 21", list.getJSONObject(0).getString("content"))

        val withBlank = body(AiProviders.CLAUDE, messages("user" to "hi", "assistant" to "   "))
        assertEquals(1, withBlank.getJSONArray("messages").length())
    }

    @Test fun parsesClaudeReplies() {
        val raw = """{"content":[{"type":"text","text":"Namaste Boss."}]}"""
        assertEquals("Namaste Boss.", AiClient.parseReply(AiProviders.CLAUDE, raw))
    }

    @Test fun parsesGeminiReplies() {
        val raw = """{"candidates":[{"content":{"parts":[{"text":"Jawab "},{"text":"taiyaar"}]}}]}"""
        assertEquals("Jawab taiyaar", AiClient.parseReply(AiProviders.GEMINI, raw))
    }

    @Test fun parsesOpenRouterReplies() {
        val raw = """{"choices":[{"message":{"role":"assistant","content":"Theek hai"}}]}"""
        assertEquals("Theek hai", AiClient.parseReply(AiProviders.OPENROUTER, raw))
    }

    @Test fun providerErrorMessagesAreSurfacedWithoutKeys() {
        val raw = """{"error":{"message":"invalid x-api-key"}}"""
        val failure = runCatching { AiClient.parseReply(AiProviders.CLAUDE, raw) }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertTrue(failure!!.message!!.contains("invalid x-api-key"))
        assertTrue(!failure.message!!.contains("sk-"))
    }

    @Test fun emptyOrBlockedRepliesFailClearly() {
        assertTrue(runCatching { AiClient.parseReply(AiProviders.CLAUDE, "") }.exceptionOrNull() is IllegalStateException)
        assertTrue(runCatching { AiClient.parseReply(AiProviders.OPENROUTER, "{}") }.exceptionOrNull() is IllegalStateException)
        val blocked = """{"candidates":[{"finishReason":"SAFETY"}]}"""
        val failure = runCatching { AiClient.parseReply(AiProviders.GEMINI, blocked) }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertTrue(failure!!.message!!.contains("SAFETY"))
    }
}
