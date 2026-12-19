package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiPricingTest {
    @Test fun defaultsAreNonNegativeAndProviderSpecific() {
        for (provider in 0 until AiProviders.COUNT) {
            assertTrue(AiPricing.defaultInput(provider) >= 0)
            assertTrue(AiPricing.defaultOutput(provider) >= 0)
        }
        assertTrue(AiPricing.defaultInput(AiProviders.CLAUDE) > AiPricing.defaultInput(AiProviders.GEMINI))
        assertEquals(0, AiPricing.defaultInput(AiProviders.OPENROUTER))
        assertEquals(0, AiPricing.defaultOutput(AiProviders.OPENROUTER))
    }

    @Test fun pricesAreClamped() {
        assertEquals(0, AiPricing.coerce(-5))
        assertEquals(0, AiPricing.coerce(0))
        assertEquals(AiPricing.MAX_PRICE_PER_MILLION, AiPricing.coerce(Int.MAX_VALUE))
        assertEquals(1_000_000, AiPricing.coerce(1_000_000))
    }

    @Test fun descriptionIsLabelledAsAnExample() {
        val text = AiPricing.describe(AiProviders.CLAUDE)
        assertTrue(text.contains("Claude"))
        assertTrue(text.contains("per 1M tokens"))
        assertTrue(text.contains("example"))
    }
}
