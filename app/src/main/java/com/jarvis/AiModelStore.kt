package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Local storage for per-task AI settings and the usage counters.
 *
 * Nothing here ever leaves the phone: no analytics, no server, and the counters are reset by the
 * user from AI model settings.
 */
object AiModelStore {

    fun selection(context: Context, task: Int): AiModelPolicy.Selection {
        val key = AiTaskPolicy.normalize(task)
        val prefs = prefs(context)
        return AiModelPolicy.Selection(
            provider = AiModelPolicy.coerceProvider(prefs.getInt("ai_task_${key}_provider", AiModelPolicy.AUTO_PROVIDER)),
            model = prefs.getString("ai_task_${key}_model", "").orEmpty(),
            temperature = AiModelPolicy.coerceTemperature(
                prefs.getFloat("ai_task_${key}_temp", AiModelPolicy.DEFAULT_TEMPERATURE)
            ),
            maxTokens = AiModelPolicy.coerceTokens(
                prefs.getInt("ai_task_${key}_tokens", AiModelPolicy.DEFAULT_TOKENS)
            )
        )
    }

    fun defaults(context: Context): AiModelPolicy.Defaults {
        val provider = AiProviders.selected(context)
        return AiModelPolicy.Defaults(provider, AiProviders.model(context, provider))
    }

    fun setProvider(context: Context, task: Int, provider: Int) {
        val key = AiTaskPolicy.normalize(task)
        prefs(context).edit()
            .putInt("ai_task_${key}_provider", AiModelPolicy.coerceProvider(provider))
            .apply()
        SafetyCenter.record(context, "AI_TASK_PROVIDER_CHANGED")
    }

    /** Rejects unusable model IDs instead of storing them. */
    fun setModel(context: Context, task: Int, raw: String): Boolean {
        val key = AiTaskPolicy.normalize(task)
        val clean = raw.trim()
        if (clean.isEmpty()) {
            prefs(context).edit().remove("ai_task_${key}_model").apply()
            SafetyCenter.record(context, "AI_TASK_MODEL_CLEARED")
            return true
        }
        val normalized = AiProviders.normalizeModelInput(clean) ?: return false
        prefs(context).edit().putString("ai_task_${key}_model", normalized).apply()
        SafetyCenter.record(context, "AI_TASK_MODEL_CHANGED")
        return true
    }

    fun setTemperature(context: Context, task: Int, value: Float) {
        val key = AiTaskPolicy.normalize(task)
        prefs(context).edit()
            .putFloat("ai_task_${key}_temp", AiModelPolicy.coerceTemperature(value))
            .apply()
    }

    fun setMaxTokens(context: Context, task: Int, value: Int) {
        val key = AiTaskPolicy.normalize(task)
        prefs(context).edit()
            .putInt("ai_task_${key}_tokens", AiModelPolicy.coerceTokens(value))
            .apply()
    }

    fun resetTask(context: Context, task: Int) {
        val key = AiTaskPolicy.normalize(task)
        prefs(context).edit()
            .remove("ai_task_${key}_provider")
            .remove("ai_task_${key}_model")
            .remove("ai_task_${key}_temp")
            .remove("ai_task_${key}_tokens")
            .apply()
        SafetyCenter.record(context, "AI_TASK_SETTINGS_RESET")
    }

    // ------------------------------------------------------------------ fallback

    fun fallback(context: Context): Int =
        prefs(context).getInt("ai_fallback", AiModelPolicy.AUTO_PROVIDER)

    fun setFallback(context: Context, provider: Int) {
        prefs(context).edit().putInt("ai_fallback", AiModelPolicy.coerceProvider(provider)).apply()
        SafetyCenter.record(context, "AI_FALLBACK_CHANGED")
    }

    // ------------------------------------------------------------------- usage

    fun usage(context: Context, task: Int): AiUsage.Totals {
        val key = AiTaskPolicy.normalize(task)
        val prefs = prefs(context)
        return AiUsage.Totals(
            requests = prefs.getInt("ai_usage_${key}_requests", 0),
            inputTokens = prefs.getLong("ai_usage_${key}_in", 0L),
            outputTokens = prefs.getLong("ai_usage_${key}_out", 0L),
            costMicros = prefs.getLong("ai_usage_${key}_cost", 0L)
        )
    }

    fun totalUsage(context: Context): AiUsage.Totals =
        (0 until AiTaskPolicy.COUNT).fold(AiUsage.Totals()) { sum, task -> AiUsage.add(sum, usage(context, task)) }

    fun recordUsage(context: Context, task: Int, delta: AiUsage.Delta) {
        val key = AiTaskPolicy.normalize(task)
        val next = AiUsage.add(usage(context, task), delta)
        prefs(context).edit()
            .putInt("ai_usage_${key}_requests", next.requests)
            .putLong("ai_usage_${key}_in", next.inputTokens)
            .putLong("ai_usage_${key}_out", next.outputTokens)
            .putLong("ai_usage_${key}_cost", next.costMicros)
            .apply()
    }

    fun resetUsage(context: Context) {
        val editor = prefs(context).edit()
        for (task in 0 until AiTaskPolicy.COUNT) {
            val key = AiTaskPolicy.normalize(task)
            editor.remove("ai_usage_${key}_requests")
                .remove("ai_usage_${key}_in")
                .remove("ai_usage_${key}_out")
                .remove("ai_usage_${key}_cost")
        }
        editor.apply()
        SafetyCenter.record(context, "AI_USAGE_RESET")
    }

    // ------------------------------------------------------------------ pricing

    fun priceIn(context: Context, provider: Int): Int = prefs(context)
        .getInt("ai_price_in_${AiProviders.normalize(provider)}", AiPricing.defaultInput(provider))

    fun priceOut(context: Context, provider: Int): Int = prefs(context)
        .getInt("ai_price_out_${AiProviders.normalize(provider)}", AiPricing.defaultOutput(provider))

    fun setPrice(context: Context, provider: Int, input: Int, output: Int) {
        val index = AiProviders.normalize(provider)
        prefs(context).edit()
            .putInt("ai_price_in_$index", AiPricing.coerce(input))
            .putInt("ai_price_out_$index", AiPricing.coerce(output))
            .apply()
        SafetyCenter.record(context, "AI_PRICE_CHANGED")
    }

    fun resetPrices(context: Context) {
        val editor = prefs(context).edit()
        for (provider in 0 until AiProviders.COUNT) {
            editor.remove("ai_price_in_$provider").remove("ai_price_out_$provider")
        }
        editor.apply()
        SafetyCenter.record(context, "AI_PRICES_RESET")
    }

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}
