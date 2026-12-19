package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Single source of truth for the supported cloud AI providers.
 *
 * Model IDs are defaults only. Providers retire models without notice, so the user can
 * override the model per provider from the main screen instead of waiting for an app update.
 */
object AiProviders {
    const val CLAUDE = 0
    const val GEMINI = 1
    const val OPENROUTER = 2
    const val COUNT = 3

    private val names = listOf("Claude", "Gemini", "OpenRouter")

    // Kept in one place so a retired model can be corrected quickly.
    private val defaultModels = listOf(
        "claude-opus-5-5",
        "gemini-3.6-flash",
        "qwen/qwen3.6-plus-preview:free"
    )

    fun normalize(index: Int): Int = index.coerceIn(0, COUNT - 1)

    fun name(index: Int): String = names[normalize(index)]

    fun defaultModel(index: Int): String = defaultModels[normalize(index)]

    fun selected(context: Context): Int = normalize(prefs(context).getInt("provider", CLAUDE))

    fun setSelected(context: Context, index: Int) {
        prefs(context).edit().putInt("provider", normalize(index)).apply()
    }

    fun model(context: Context, index: Int): String {
        val saved = prefs(context).getString(modelKey(index), null)
        return saved?.takeIf { it.isNotBlank() } ?: defaultModel(index)
    }

    fun isCustomModel(context: Context, index: Int): Boolean =
        prefs(context).getString(modelKey(index), null)?.isNotBlank() == true

    /** Stores a user-supplied model ID; blank or invalid values are rejected. */
    fun setModel(context: Context, index: Int, raw: String): Boolean {
        val clean = normalizeModelInput(raw) ?: return false
        prefs(context).edit().putString(modelKey(index), clean).apply()
        SafetyCenter.record(context, "AI_MODEL_CHANGED")
        return true
    }

    fun resetModel(context: Context, index: Int) {
        prefs(context).edit().remove(modelKey(index)).apply()
        SafetyCenter.record(context, "AI_MODEL_RESET_TO_DEFAULT")
    }

    fun key(context: Context, index: Int): String =
        prefs(context).getString("key_${normalize(index)}", "") ?: ""

    fun hasKey(context: Context, index: Int): Boolean = key(context, index).isNotBlank()

    fun saveKey(context: Context, index: Int, raw: String): Boolean {
        val clean = raw.trim()
        if (clean.isEmpty() || clean.length > 400 || clean.any { it.isWhitespace() }) return false
        prefs(context).edit().putString("key_${normalize(index)}", clean).apply()
        SafetyCenter.record(context, "AI_KEY_SAVED")
        return true
    }

    fun clearKey(context: Context, index: Int) {
        prefs(context).edit().remove("key_${normalize(index)}").apply()
        SafetyCenter.record(context, "AI_KEY_REMOVED")
    }

    /**
     * Model IDs are short, punctuation-limited strings such as
     * `claude-opus-5-5` or `qwen/qwen3.6-plus-preview:free`.
     */
    internal fun normalizeModelInput(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty() || clean.length > 120) return null
        val allowed = Regex("^[A-Za-z0-9._/:-]+$")
        if (!allowed.matches(clean)) return null
        if (!clean.any { it.isLetter() }) return null
        return clean
    }

    private fun modelKey(index: Int) = "model_${normalize(index)}"

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}
