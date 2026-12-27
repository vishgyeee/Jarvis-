package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiProvidersTest {
    @Test fun providerNamesAndDefaultsAreNormalized() {
        assertEquals("Claude", AiProviders.name(AiProviders.CLAUDE))
        assertEquals("Gemini", AiProviders.name(AiProviders.GEMINI))
        assertEquals("OpenRouter", AiProviders.name(AiProviders.OPENROUTER))
        assertEquals("Claude", AiProviders.name(-5))
        assertEquals("OpenRouter", AiProviders.name(99))
        assertEquals(AiProviders.defaultModel(0), AiProviders.defaultModel(-1))
    }

    @Test fun defaultModelsAreNotPlaceholders() {
        assertTrue(AiProviders.defaultModel(AiProviders.CLAUDE).isNotBlank())
        assertTrue(AiProviders.defaultModel(AiProviders.GEMINI).isNotBlank())
        assertTrue(AiProviders.defaultModel(AiProviders.OPENROUTER).isNotBlank())
        // The shut-down Gemini 2.0 ID must not come back.
        assertTrue(!AiProviders.defaultModel(AiProviders.GEMINI).contains("2.0-flash"))
    }

    @Test fun modelIdsAreValidated() {
        assertEquals("claude-opus-5-5", AiProviders.normalizeModelInput("  claude-opus-5-5  "))
        assertEquals(
            "qwen/qwen3.6-plus-preview:free",
            AiProviders.normalizeModelInput("qwen/qwen3.6-plus-preview:free")
        )
        assertEquals("gemini-3.6-flash", AiProviders.normalizeModelInput("gemini-3.6-flash"))
        assertNull(AiProviders.normalizeModelInput(""))
        assertNull(AiProviders.normalizeModelInput("   "))
        assertNull(AiProviders.normalizeModelInput("two words"))
        assertNull(AiProviders.normalizeModelInput("model;drop table"))
        assertNull(AiProviders.normalizeModelInput("12345"))
        assertNull(AiProviders.normalizeModelInput("a".repeat(200)))
    }
}
