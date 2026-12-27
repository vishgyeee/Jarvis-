package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiUsageParserTest {
    @Test fun claudeUsageIsRead() {
        val raw = """{"content":[{"type":"text","text":"hi"}],"usage":{"input_tokens":120,"output_tokens":45}}"""
        val usage = AiUsageParser.parse(AiProviders.CLAUDE, raw)!!
        assertEquals(120, usage.inputTokens)
        assertEquals(45, usage.outputTokens)
    }

    @Test fun geminiUsageIsRead() {
        val raw = """{"candidates":[{"content":{"parts":[{"text":"hi"}]}}],"usageMetadata":{"promptTokenCount":88,"candidatesTokenCount":12}}"""
        val usage = AiUsageParser.parse(AiProviders.GEMINI, raw)!!
        assertEquals(88, usage.inputTokens)
        assertEquals(12, usage.outputTokens)
    }

    @Test fun openRouterUsageIsRead() {
        val raw = """{"choices":[{"message":{"content":"hi"}}],"usage":{"prompt_tokens":300,"completion_tokens":90}}"""
        val usage = AiUsageParser.parse(AiProviders.OPENROUTER, raw)!!
        assertEquals(300, usage.inputTokens)
        assertEquals(90, usage.outputTokens)
    }

    @Test fun missingOrEmptyUsageReturnsNull() {
        assertNull(AiUsageParser.parse(AiProviders.CLAUDE, """{"content":[]}"""))
        assertNull(AiUsageParser.parse(AiProviders.CLAUDE, """{"usage":{"input_tokens":0,"output_tokens":0}}"""))
        assertNull(AiUsageParser.parse(AiProviders.GEMINI, ""))
    }

    @Test fun unreadableJsonDoesNotThrow() {
        assertNull(AiUsageParser.parse(AiProviders.OPENROUTER, "not json at all"))
        assertNull(AiUsageParser.parse(AiProviders.OPENROUTER, "{\"usage\": 5}"))
    }

    @Test fun negativeCountsAreClampedToZero() {
        val raw = """{"usage":{"input_tokens":-5,"output_tokens":40}}"""
        val usage = AiUsageParser.parse(AiProviders.CLAUDE, raw)!!
        assertEquals(0, usage.inputTokens)
        assertEquals(40, usage.outputTokens)
    }
}
