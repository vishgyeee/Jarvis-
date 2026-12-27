package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisEngineTest {
    @Test fun summarizesBasicStatistics() {
        val series = AnalysisEngine.summarize(listOf(10.0, 20.0, 30.0))!!
        assertEquals(3, series.count)
        assertEquals(10.0, series.minimum, 0.001)
        assertEquals(30.0, series.maximum, 0.001)
        assertEquals(20.0, series.mean, 0.001)
        assertEquals(20.0, series.median, 0.001)
        assertEquals(200.0, series.changePercent, 0.001)
        assertEquals("up", series.trend)
    }

    @Test fun medianHandlesEvenCountsAndFlatSeries() {
        val even = AnalysisEngine.summarize(listOf(10.0, 20.0, 30.0, 40.0))!!
        assertEquals(25.0, even.median, 0.001)
        val flat = AnalysisEngine.summarize(listOf(5.0, 5.0, 5.0))!!
        assertEquals("flat", flat.trend)
        assertEquals(0.0, flat.changePercent, 0.001)
    }

    @Test fun shortOrInvalidSeriesReturnNull() {
        assertNull(AnalysisEngine.summarize(emptyList()))
        assertNull(AnalysisEngine.summarize(listOf(1.0)))
        assertNull(AnalysisEngine.predict(listOf(1.0, 2.0)))
        val filtered = AnalysisEngine.summarize(listOf(1.0, Double.NaN, 3.0))!!
        assertEquals(2, filtered.count)
    }

    @Test fun predictsStraightLineTrend() {
        val prediction = AnalysisEngine.predict(listOf(10.0, 20.0, 30.0, 40.0))!!
        assertEquals(10.0, prediction.slopePerStep, 0.001)
        assertEquals(listOf(50.0, 60.0, 70.0), prediction.nextValues)
        assertEquals("rising", prediction.direction)
        assertEquals(100, prediction.fitPercent)
        assertTrue(prediction.assumption.contains("straight-line"))
    }

    @Test fun predictionReportsNoisyFitAndCapsSteps() {
        val noisy = AnalysisEngine.predict(listOf(10.0, 21.0, 29.0, 41.0))!!
        assertTrue(noisy.fitPercent >= 90)
        assertTrue(noisy.confidence.contains("strong"))
        assertEquals(6, AnalysisEngine.predict(listOf(1.0, 2.0, 3.0), steps = 20)!!.nextValues.size)
        assertEquals("falling", AnalysisEngine.predict(listOf(9.0, 8.0, 7.0))!!.direction)
    }

    @Test fun textInsightFindsSentimentKeywordsAndActionItems() {
        val insight = AnalysisEngine.analyzeText(
            "I love this tool, very helpful and easy. Todo: call the bank\nAction: pay the bill"
        )
        assertEquals("positive", insight.sentiment)
        assertTrue(insight.keywords.isNotEmpty())
        assertTrue(insight.keywords.none { it == "the" })
        assertTrue(insight.words >= 10)
        assertEquals(2, insight.actionItems.size)
        assertTrue(insight.sentences >= 2)
    }

    @Test fun negativeTextIsDetected() {
        val insight = AnalysisEngine.analyzeText("This app has a problem, it is expensive and confusing.")
        assertEquals("negative", insight.sentiment)
        assertTrue(insight.sentimentScore < 0)
    }

    @Test fun countsQuestionsAndHandlesShortText() {
        val insight = AnalysisEngine.analyzeText("Kya hai? Kaise karun?")
        assertEquals(2, insight.questions)
        val empty = AnalysisEngine.analyzeText("   ")
        assertEquals(0, empty.words)
        assertEquals("neutral", empty.sentiment)
    }

    @Test fun volatilityDescribesStability() {
        assertEquals(0.0, AnalysisEngine.volatilityPercent(listOf(10.0, 10.0, 10.0))!!, 0.001)
        assertNull(AnalysisEngine.volatilityPercent(listOf(0.0, 0.0)))
        assertNull(AnalysisEngine.volatilityPercent(listOf(5.0)))
        assertTrue(AnalysisEngine.volatilityPercent(listOf(10.0, 30.0))!! > 40.0)
    }
}
