package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRouterTest {
    @Test fun primaryComesFirst() {
        val plan = AiRouter.plan(AiProviders.GEMINI, AiModelPolicy.AUTO_PROVIDER) { true }
        assertEquals(listOf(AiProviders.GEMINI), plan)
    }

    @Test fun fallbackIsAddedWhenItHasAKeyAndDiffers() {
        val plan = AiRouter.plan(AiProviders.CLAUDE, AiProviders.OPENROUTER) { it == AiProviders.OPENROUTER }
        assertEquals(listOf(AiProviders.CLAUDE, AiProviders.OPENROUTER), plan)
    }

    @Test fun fallbackWithoutAKeyIsNeverTried() {
        val plan = AiRouter.plan(AiProviders.CLAUDE, AiProviders.GEMINI) { it == AiProviders.CLAUDE }
        assertEquals(listOf(AiProviders.CLAUDE), plan)
    }

    @Test fun duplicateFallbackIsSkipped() {
        val plan = AiRouter.plan(AiProviders.GEMINI, AiProviders.GEMINI) { true }
        assertEquals(listOf(AiProviders.GEMINI), plan)
    }

    @Test fun outOfRangeValuesAreNormalised() {
        assertEquals(listOf(AiProviders.COUNT - 1), AiRouter.plan(99, AiModelPolicy.AUTO_PROVIDER) { true })
        // A nonsense fallback index still clamps to a real provider instead of crashing.
        assertEquals(listOf(AiProviders.COUNT - 1, 0), AiRouter.plan(99, -7) { true })
    }

    @Test fun descriptionMentionsTheFallbackProviderWhenThereIsOne() {
        val profile = AiModelPolicy.Profile(
            task = AiTaskPolicy.CHAT,
            provider = AiProviders.CLAUDE,
            model = "claude-opus-5-5",
            temperature = 0.5f,
            maxTokens = 500,
            autoProvider = true
        )
        val withFallback = AiRouter.describe(AiRouter.Route(AiTaskPolicy.CHAT, profile, listOf(0, 1)))
        assertTrue(withFallback.contains("fallback"))
        assertTrue(withFallback.contains("Gemini"))
        val alone = AiRouter.describe(AiRouter.Route(AiTaskPolicy.CHAT, profile, listOf(0)))
        assertFalse(alone.contains("fallback"))
        assertTrue(AiRouter.describe().contains("consent"))
    }
}
