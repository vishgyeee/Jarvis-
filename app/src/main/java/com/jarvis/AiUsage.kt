package com.jarvis

/**
 * Token + cost accounting maths. Pure functions so the numbers can be tested without Android.
 *
 * Money is kept in micro-dollars (1e-6 USD) as a Long, because floating point cents drift.
 */
object AiUsage {
    const val MAX_TOKENS_PER_REQUEST = 100_000

    data class Totals(
        val requests: Int = 0,
        val inputTokens: Long = 0L,
        val outputTokens: Long = 0L,
        val costMicros: Long = 0L
    )

    data class Delta(val inputTokens: Int, val outputTokens: Int, val costMicros: Long)

    /** Characters-to-tokens heuristic, used only when the provider does not report usage. */
    fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        return estimateTokensFromChars(text.length)
    }

    fun estimateTokensFromChars(chars: Int): Int {
        if (chars <= 0) return 0
        return ((chars + 3) / 4).coerceAtMost(MAX_TOKENS_PER_REQUEST)
    }

    fun costMicros(inputTokens: Long, outputTokens: Long, priceInPerMillion: Int, priceOutPerMillion: Int): Long {
        val safeIn = inputTokens.coerceAtLeast(0L)
        val safeOut = outputTokens.coerceAtLeast(0L)
        val inPrice = AiPricing.coerce(priceInPerMillion).toLong()
        val outPrice = AiPricing.coerce(priceOutPerMillion).toLong()
        return (safeIn * inPrice + safeOut * outPrice) / 1_000_000L
    }

    fun add(totals: Totals, delta: Delta): Totals = Totals(
        requests = totals.requests + 1,
        inputTokens = totals.inputTokens + delta.inputTokens.coerceIn(0, MAX_TOKENS_PER_REQUEST),
        outputTokens = totals.outputTokens + delta.outputTokens.coerceIn(0, MAX_TOKENS_PER_REQUEST),
        costMicros = totals.costMicros + delta.costMicros.coerceAtLeast(0L)
    )

    fun add(left: Totals, right: Totals): Totals = Totals(
        requests = left.requests + right.requests,
        inputTokens = left.inputTokens + right.inputTokens,
        outputTokens = left.outputTokens + right.outputTokens,
        costMicros = left.costMicros + right.costMicros
    )

    fun formatCost(micros: Long): String = when {
        micros <= 0L -> "$0.00"
        micros < 10_000L -> "<$0.01"
        else -> String.format(java.util.Locale.US, "$%.4f", micros / 1_000_000.0)
    }

    fun format(totals: Totals): String =
        totals.requests.toString() + " requests • " + totals.inputTokens + " in / " +
            totals.outputTokens + " out tokens • " + formatCost(totals.costMicros)

    fun describe(): String =
        "Usage counters phone par hi rehte hain. Provider ke response mein usage mile to wahi " +
            "count hota hai, warna 4 characters = 1 token ka andaza. Cost example price se " +
            "calculate hoti hai, isliye ye estimate hai — actual bill provider ke dashboard par dekho."
}
