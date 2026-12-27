package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiModelPolicyTest {
    private val defaults = AiModelPolicy.Defaults(
        provider = AiProviders.CLAUDE,
        model = AiProviders.defaultModel(AiProviders.CLAUDE)
    )

    @Test fun temperatureIsClampedAndRounded() {
        assertEquals(AiModelPolicy.DEFAULT_TEMPERATURE, AiModelPolicy.coerceTemperature(Float.NaN), 0.001f)
        assertEquals(1.0f, AiModelPolicy.coerceTemperature(1.7f), 0.001f)
        assertEquals(0.0f, AiModelPolicy.coerceTemperature(-0.4f), 0.001f)
        assertEquals(0.7f, AiModelPolicy.coerceTemperature(0.66f), 0.001f)
        assertEquals(0.4f, AiModelPolicy.coerceTemperature(0.35f), 0.001f)
    }

    @Test fun tokensAreClampedToTheAllowedWindow() {
        assertEquals(AiModelPolicy.DEFAULT_TOKENS, AiModelPolicy.coerceTokens(0))
        assertEquals(AiModelPolicy.DEFAULT_TOKENS, AiModelPolicy.coerceTokens(-20))
        assertEquals(AiModelPolicy.MIN_TOKENS, AiModelPolicy.coerceTokens(5))
        assertEquals(AiModelPolicy.MAX_TOKENS, AiModelPolicy.coerceTokens(9_999))
        assertEquals(700, AiModelPolicy.coerceTokens(700))
    }

    @Test fun stepsNeverLeaveTheWindow() {
        assertEquals(0.0f, AiModelPolicy.stepTemperature(0.0f, false), 0.001f)
        assertEquals(1.0f, AiModelPolicy.stepTemperature(1.0f, true), 0.001f)
        assertEquals(0.8f, AiModelPolicy.stepTemperature(0.7f, true), 0.001f)
        assertEquals(AiModelPolicy.MIN_TOKENS, AiModelPolicy.stepTokens(AiModelPolicy.MIN_TOKENS, false))
        assertEquals(AiModelPolicy.MAX_TOKENS, AiModelPolicy.stepTokens(AiModelPolicy.MAX_TOKENS, true))
        assertEquals(600, AiModelPolicy.stepTokens(500, true))
    }

    @Test fun autoProviderFollowsTheGlobalSelection() {
        val profile = AiModelPolicy.profile(
            task = AiTaskPolicy.CHAT,
            selection = AiModelPolicy.Selection(),
            defaults = defaults
        )
        assertTrue(profile.autoProvider)
        assertEquals(AiProviders.CLAUDE, profile.provider)
        assertEquals(AiProviders.defaultModel(AiProviders.CLAUDE), profile.model)
        assertEquals(AiModelPolicy.DEFAULT_TEMPERATURE, profile.temperature, 0.001f)
        assertEquals(AiModelPolicy.DEFAULT_TOKENS, profile.maxTokens)
    }

    @Test fun explicitProviderUsesItsOwnDefaultModel() {
        val profile = AiModelPolicy.profile(
            task = AiTaskPolicy.ANALYSIS,
            selection = AiModelPolicy.Selection(provider = AiProviders.GEMINI),
            defaults = defaults
        )
        assertFalse(profile.autoProvider)
        assertEquals(AiProviders.GEMINI, profile.provider)
        assertEquals(AiProviders.defaultModel(AiProviders.GEMINI), profile.model)
    }

    @Test fun explicitModelWinsWhenItIsValid() {
        val profile = AiModelPolicy.profile(
            task = AiTaskPolicy.ENGINEERING,
            selection = AiModelPolicy.Selection(provider = AiProviders.OPENROUTER, model = "qwen/qwen3.6-plus-preview:free"),
            defaults = defaults
        )
        assertEquals(AiProviders.OPENROUTER, profile.provider)
        assertEquals("qwen/qwen3.6-plus-preview:free", profile.model)
    }

    @Test fun junkModelFallsBackToProviderDefault() {
        val profile = AiModelPolicy.profile(
            task = AiTaskPolicy.RESEARCH,
            selection = AiModelPolicy.Selection(provider = AiProviders.GEMINI, model = "bad model!!"),
            defaults = defaults
        )
        assertEquals(AiProviders.defaultModel(AiProviders.GEMINI), profile.model)
    }

    @Test fun outOfRangeProviderClampsInsteadOfCrashing() {
        val profile = AiModelPolicy.profile(
            task = 42,
            selection = AiModelPolicy.Selection(provider = 77, temperature = 5f, maxTokens = 100_000),
            defaults = defaults
        )
        assertEquals(AiProviders.COUNT - 1, profile.provider)
        assertEquals(AiTaskPolicy.RESEARCH, profile.task)
        assertEquals(1.0f, profile.temperature, 0.001f)
        assertEquals(AiModelPolicy.MAX_TOKENS, profile.maxTokens)
    }

    @Test fun describeShowsTheResolvedValues() {
        val profile = AiModelPolicy.profile(
            task = AiTaskPolicy.CHAT,
            selection = AiModelPolicy.Selection(temperature = 0.3f, maxTokens = 800),
            defaults = defaults
        )
        val text = AiModelPolicy.describe(profile)
        assertTrue(text.contains("Claude"))
        assertTrue(text.contains("0.3"))
        assertTrue(text.contains("800"))
        assertTrue(AiModelPolicy.describe().contains("AUTO"))
    }
}
