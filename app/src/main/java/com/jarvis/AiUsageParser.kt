package com.jarvis

import org.json.JSONObject

/**
 * Reads the `usage` block each provider returns so token counts are real, not guessed.
 *
 * Returns null when the provider said nothing (or the JSON is unreadable); callers then fall back
 * to [AiUsage.estimateTokens].
 */
object AiUsageParser {
    data class Usage(val inputTokens: Int, val outputTokens: Int)

    fun parse(provider: Int, raw: String): Usage? {
        if (raw.isBlank()) return null
        val json = try {
            JSONObject(raw)
        } catch (_: Exception) {
            return null
        }
        val usage = when (AiProviders.normalize(provider)) {
            AiProviders.CLAUDE -> json.optJSONObject("usage")?.let {
                Usage(it.optInt("input_tokens", 0), it.optInt("output_tokens", 0))
            }
            AiProviders.GEMINI -> json.optJSONObject("usageMetadata")?.let {
                Usage(it.optInt("promptTokenCount", 0), it.optInt("candidatesTokenCount", 0))
            }
            else -> json.optJSONObject("usage")?.let {
                Usage(it.optInt("prompt_tokens", 0), it.optInt("completion_tokens", 0))
            }
        } ?: return null
        val input = usage.inputTokens.coerceIn(0, AiUsage.MAX_TOKENS_PER_REQUEST)
        val output = usage.outputTokens.coerceIn(0, AiUsage.MAX_TOKENS_PER_REQUEST)
        if (input == 0 && output == 0) return null
        return Usage(input, output)
    }
}
