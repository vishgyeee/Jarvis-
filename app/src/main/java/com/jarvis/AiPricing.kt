package com.jarvis

/**
 * Example list prices, expressed in micro-dollars (1e-6 USD) per 1,000,000 tokens.
 *
 * Providers change prices without notice, so these are only a starting point: the user can edit
 * both numbers in AI model settings, and every shown cost is labelled an estimate.
 */
object AiPricing {
    const val MAX_PRICE_PER_MILLION = 50_000_000 // $50 per 1M tokens, a sane ceiling

    private val defaultInput = listOf(15_000_000, 300_000, 0) // Claude, Gemini, OpenRouter (free model)
    private val defaultOutput = listOf(75_000_000, 2_500_000, 0)

    fun defaultInput(provider: Int): Int = defaultInput[AiProviders.normalize(provider)]

    fun defaultOutput(provider: Int): Int = defaultOutput[AiProviders.normalize(provider)]

    fun coerce(raw: Int): Int = if (raw <= 0) 0 else raw.coerceAtMost(MAX_PRICE_PER_MILLION)

    fun describe(provider: Int): String =
        AiProviders.name(provider) + ": $" + dollars(defaultInput(provider)) + " input / $" +
            dollars(defaultOutput(provider)) + " output per 1M tokens (example list price, editable)"

    private fun dollars(micros: Int): String =
        String.format(java.util.Locale.US, "%.2f", micros / 1_000_000.0)
}
