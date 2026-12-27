package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiUsageTest {
    @Test fun tokenEstimateIsAQuarterOfTheCharacters() {
        assertEquals(0, AiUsage.estimateTokens(""))
        assertEquals(0, AiUsage.estimateTokens("   "))
        assertEquals(1, AiUsage.estimateTokens("abcd"))
        assertEquals(1, AiUsage.estimateTokens("abc"))
        assertEquals(25, AiUsage.estimateTokens("a".repeat(100)))
        assertEquals(0, AiUsage.estimateTokensFromChars(0))
        assertEquals(0, AiUsage.estimateTokensFromChars(-10))
    }

    @Test fun costUsesMicroDollars() {
        // $1 per million in and out, 500 tokens each way = $0.001 = 1000 micro-dollars.
        assertEquals(1_000L, AiUsage.costMicros(500, 500, 1_000_000, 1_000_000))
        assertEquals(0L, AiUsage.costMicros(1_000, 1_000, 0, 0))
        assertEquals(0L, AiUsage.costMicros(-50, -50, 15_000_000, 75_000_000))
    }

    @Test fun freeModelsCostNothing() {
        val cost = AiUsage.costMicros(
            4_000,
            1_000,
            AiPricing.defaultInput(AiProviders.OPENROUTER),
            AiPricing.defaultOutput(AiProviders.OPENROUTER)
        )
        assertEquals(0L, cost)
    }

    @Test fun addingADeltaCountsTheRequest() {
        val first = AiUsage.add(AiUsage.Totals(), AiUsage.Delta(100, 50, 25))
        assertEquals(1, first.requests)
        assertEquals(100L, first.inputTokens)
        assertEquals(50L, first.outputTokens)
        assertEquals(25L, first.costMicros)

        val second = AiUsage.add(first, AiUsage.Delta(10, 5, 5))
        assertEquals(2, second.requests)
        assertEquals(110L, second.inputTokens)
        assertEquals(55L, second.outputTokens)
        assertEquals(30L, second.costMicros)
    }

    @Test fun absurdDeltasCannotPoisonTheCounters() {
        val totals = AiUsage.add(
            AiUsage.Totals(),
            AiUsage.Delta(500_000, -20, -1_000)
        )
        assertEquals(AiUsage.MAX_TOKENS_PER_REQUEST.toLong(), totals.inputTokens)
        assertEquals(0L, totals.outputTokens)
        assertEquals(0L, totals.costMicros)
    }

    @Test fun totalsMerge() {
        val left = AiUsage.Totals(2, 100, 50, 10)
        val right = AiUsage.Totals(3, 200, 60, 40)
        val sum = AiUsage.add(left, right)
        assertEquals(5, sum.requests)
        assertEquals(300L, sum.inputTokens)
        assertEquals(110L, sum.outputTokens)
        assertEquals(50L, sum.costMicros)
    }

    @Test fun costFormattingStaysReadable() {
        assertEquals("$0.00", AiUsage.formatCost(0))
        assertEquals("<$0.01", AiUsage.formatCost(5_000))
        assertEquals("$0.0150", AiUsage.formatCost(15_000))
        assertEquals("$1.2500", AiUsage.formatCost(1_250_000))
    }

    @Test fun summaryMentionsRequestsAndTokens() {
        val text = AiUsage.format(AiUsage.Totals(4, 1_200, 300, 20_000))
        assertTrue(text.contains("4 requests"))
        assertTrue(text.contains("1200"))
        assertTrue(text.contains("300"))
        assertTrue(AiUsage.describe().contains("estimate"))
    }
}
