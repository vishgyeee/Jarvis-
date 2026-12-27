package com.jarvis

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Offline analysis and prediction helpers.
 *
 * Everything here is transparent arithmetic over numbers the user typed. Predictions are
 * straight-line extrapolations, never guarantees, and the wording says so.
 */
object AnalysisEngine {
    data class Series(
        val count: Int,
        val minimum: Double,
        val maximum: Double,
        val mean: Double,
        val median: Double,
        val changePercent: Double,
        val trend: String
    )

    data class Prediction(
        val nextValues: List<Double>,
        val slopePerStep: Double,
        val direction: String,
        val fitPercent: Int,
        val confidence: String,
        val assumption: String
    )

    data class TextInsight(
        val words: Int,
        val sentences: Int,
        val questions: Int,
        val sentiment: String,
        val sentimentScore: Int,
        val keywords: List<String>,
        val actionItems: List<String>
    )

    private val positiveWords = setOf(
        "good", "great", "accha", "achha", "badhiya", "mast", "happy", "khush", "love",
        "pasand", "success", "safal", "improve", "better", "behtar", "helpful", "easy",
        "profit", "labh", "win", "jeet", "thanks", "dhanyavad", "excellent", "nice"
    )
    private val negativeWords = setOf(
        "bad", "worst", "ganda", "kharab", "sad", "dukhi", "problem", "samasya", "fail",
        "loss", "nuksan", "hard", "mushkil", "confused", "pareshan", "angry", "gussa",
        "expensive", "mehnga", "risk", "danger", "error", "galat", "wrong"
    )
    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "have", "has", "are", "was", "were",
        "will", "would", "should", "could", "from", "into", "about", "there", "their",
        "your", "you", "our", "but", "not", "all", "any", "can", "how", "why", "what",
        "when", "where", "who", "which", "then", "than", "them", "they", "his", "her",
        "its", "its", "aur", "hai", "hain", "kya", "kar", "karo", "ka", "ki", "ke",
        "ko", "se", "mein", "main", "tha", "thi", "nahi", "bhi", "par", "ek", "yeh",
        "woh", "liye", "raha", "rahi", "hota", "hoga", "mujhe", "mera", "meri"
    )

    /** Returns basic statistics for at least two values, or null for shorter input. */
    fun summarize(values: List<Double>): Series? {
        val clean = values.filter { it.isFinite() }
        if (clean.size < 2) return null
        val sorted = clean.sorted()
        val mean = clean.average()
        val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2]
        else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        val first = clean.first()
        val change = if (first == 0.0) 0.0 else (clean.last() - first) / abs(first) * 100.0
        val trend = when {
            first == 0.0 && clean.last() == 0.0 -> "flat"
            change > 2.0 -> "up"
            change < -2.0 -> "down"
            else -> "flat"
        }
        return Series(
            count = clean.size,
            minimum = sorted.first(),
            maximum = sorted.last(),
            mean = mean,
            median = median,
            changePercent = change,
            trend = trend
        )
    }

    /**
     * Fits a least-squares straight line and projects [steps] values ahead.
     * Returns null when there are fewer than three points.
     */
    fun predict(values: List<Double>, steps: Int = 3): Prediction? {
        val clean = values.filter { it.isFinite() }
        if (clean.size < 3) return null
        val boundedSteps = steps.coerceIn(1, 6)
        val n = clean.size
        val meanX = (n - 1) / 2.0
        val meanY = clean.average()
        var numerator = 0.0
        var denominator = 0.0
        for (i in 0 until n) {
            numerator += (i - meanX) * (clean[i] - meanY)
            denominator += (i - meanX) * (i - meanX)
        }
        if (denominator == 0.0) return null
        val slope = numerator / denominator
        val intercept = meanY - slope * meanX

        var totalVariation = 0.0
        var residual = 0.0
        for (i in 0 until n) {
            val fitted = slope * i + intercept
            totalVariation += (clean[i] - meanY) * (clean[i] - meanY)
            residual += (clean[i] - fitted) * (clean[i] - fitted)
        }
        val fit = if (totalVariation == 0.0) 1.0 else (1.0 - residual / totalVariation).coerceIn(0.0, 1.0)
        val projections = (1..boundedSteps).map { step -> slope * (n - 1 + step) + intercept }
        val direction = when {
            abs(slope) < 1e-9 -> "flat"
            slope > 0 -> "rising"
            else -> "falling"
        }
        val confidence = when {
            fit >= 0.8 -> "strong straight-line pattern (still not a guarantee)"
            fit >= 0.5 -> "moderate pattern with visible noise"
            else -> "weak pattern; treat this as a rough indication only"
        }
        return Prediction(
            nextValues = projections,
            slopePerStep = slope,
            direction = direction,
            fitPercent = (fit * 100).toInt(),
            confidence = confidence,
            assumption = "Assumes the same straight-line trend continues, ignores outside events, " +
                "and uses only the " + n + " values you entered."
        )
    }

    /** Words, sentiment and keywords for a pasted note or message. Never uploads the text. */
    fun analyzeText(text: String, maxKeywords: Int = 5): TextInsight {
        val clean = text.trim()
        val tokens = Regex("[\\p{L}\\p{N}']+").findAll(clean.lowercase())
            .map { it.value }
            .filter { it.isNotBlank() }
            .toList()
        val sentenceCount = clean.split(Regex("[.!?।]+"))
            .count { it.trim().isNotEmpty() }
        var score = 0
        tokens.forEach {
            if (it in positiveWords) score++
            if (it in negativeWords) score--
        }
        val sentiment = when {
            score > 0 -> "positive"
            score < 0 -> "negative"
            else -> "neutral"
        }
        val frequencies = LinkedHashMap<String, Int>()
        tokens.filter { it.length >= 4 && it !in stopWords && !it.all { ch -> ch.isDigit() } }
            .forEach { frequencies[it] = (frequencies[it] ?: 0) + 1 }
        val keywords = frequencies.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(maxKeywords.coerceIn(1, 10))
            .map { it.key }
        val actionItems = AdvancedFeatureEngine.meetingActionItems(text).take(5)
        return TextInsight(
            words = tokens.size,
            sentences = sentenceCount,
            questions = clean.count { it == '?' },
            sentiment = sentiment,
            sentimentScore = score,
            keywords = keywords,
            actionItems = actionItems
        )
    }

    /** Coefficient of variation, useful as a simple "how stable is this?" signal. */
    fun volatilityPercent(values: List<Double>): Double? {
        val clean = values.filter { it.isFinite() }
        if (clean.size < 2) return null
        val mean = clean.average()
        if (mean == 0.0) return null
        val variance = clean.sumOf { (it - mean) * (it - mean) } / clean.size
        return sqrt(variance) / abs(mean) * 100.0
    }
}
