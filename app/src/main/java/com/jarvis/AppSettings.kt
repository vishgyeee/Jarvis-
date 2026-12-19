package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Typed access to the settings that are specific to this app's newer features.
 * Provider, memory, quiet-hours and safety settings keep their existing owners.
 */
object AppSettings {
    const val KEY_FEEDBACK = "feedback_learning_enabled"
    const val KEY_PERSONALITY = "personality_profile"
    const val KEY_TTS = "tts_enabled"
    const val KEY_CONTEXT = "conversation_context_enabled"
    const val KEY_ANIMATIONS = "dashboard_animations_enabled"
    const val KEY_GREETING = "proactive_greeting_enabled"
    const val KEY_LANGUAGE_MODE = "voice_language_mode"
    const val KEY_VOICE_NAME = "voice_name"
    const val KEY_VOICE_GENDER = "voice_gender"
    const val KEY_VOICE_PITCH = "voice_pitch"
    const val KEY_BATTERY_SAVER = "battery_saver_enabled"
    const val KEY_EMOTION = "emotion_detection_enabled"
    const val KEY_THEME_DARK = "theme_dark"
    const val KEY_WIDGET_ORDER = "dashboard_widget_order"
    const val KEY_WIDGET_HIDDEN = "dashboard_widget_hidden"

    fun isFeedbackEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_FEEDBACK, true)

    fun setFeedbackEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_FEEDBACK, enabled).apply()
        SafetyCenter.record(context, if (enabled) "FEEDBACK_LEARNING_ON" else "FEEDBACK_LEARNING_OFF")
    }

    fun personalityIndex(context: Context): Int =
        prefs(context).getInt(KEY_PERSONALITY, Personality.Profile.FRIENDLY.ordinal)
            .coerceIn(0, Personality.COUNT - 1)

    fun setPersonalityIndex(context: Context, index: Int) {
        prefs(context).edit()
            .putInt(KEY_PERSONALITY, index.coerceIn(0, Personality.COUNT - 1))
            .apply()
        SafetyCenter.record(context, "PERSONALITY_CHANGED")
    }

    fun isTtsEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_TTS, true)

    fun setTtsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TTS, enabled).apply()
    }

    fun isConversationContextEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CONTEXT, true)

    fun setConversationContextEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_CONTEXT, enabled).apply()
        SafetyCenter.record(context, if (enabled) "CONVERSATION_CONTEXT_ON" else "CONVERSATION_CONTEXT_OFF")
    }

    fun areAnimationsEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ANIMATIONS, true)

    fun setAnimationsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ANIMATIONS, enabled).apply()
    }

    fun isGreetingEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_GREETING, true)

    fun setGreetingEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_GREETING, enabled).apply()
    }

    /** 0 = Hindi, 1 = English, 2 = Hinglish. Falls back to the legacy `hindi` flag. */
    fun languageMode(context: Context): Int {
        val prefs = prefs(context)
        val fallback = if (prefs.getBoolean("hindi", true)) 0 else 1
        return prefs.getInt(KEY_LANGUAGE_MODE, fallback).coerceIn(0, LanguagePolicy.COUNT - 1)
    }

    fun setLanguageMode(context: Context, index: Int) {
        val mode = index.coerceIn(0, LanguagePolicy.COUNT - 1)
        prefs(context).edit()
            .putInt(KEY_LANGUAGE_MODE, mode)
            .putBoolean("hindi", mode != LanguagePolicy.indexOf(LanguagePolicy.Mode.ENGLISH))
            .apply()
        SafetyCenter.record(context, "VOICE_LANGUAGE_CHANGED")
    }

    fun voiceName(context: Context): String = prefs(context).getString(KEY_VOICE_NAME, "").orEmpty()

    fun setVoiceName(context: Context, name: String) {
        prefs(context).edit().putString(KEY_VOICE_NAME, name.take(120)).apply()
        SafetyCenter.record(context, "VOICE_SELECTED")
    }

    fun voiceGender(context: Context): Int =
        prefs(context).getInt(KEY_VOICE_GENDER, VoicePicker.Gender.ANY.ordinal).coerceIn(0, 2)

    fun setVoiceGender(context: Context, index: Int) {
        prefs(context).edit().putInt(KEY_VOICE_GENDER, index.coerceIn(0, 2)).apply()
    }

    fun voicePitch(context: Context): Float = prefs(context).getFloat(KEY_VOICE_PITCH, 1.0f).coerceIn(0.7f, 1.4f)

    fun setVoicePitch(context: Context, pitch: Float) {
        prefs(context).edit().putFloat(KEY_VOICE_PITCH, pitch.coerceIn(0.7f, 1.4f)).apply()
    }

    fun isBatterySaverEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_BATTERY_SAVER, true)

    fun setBatterySaverEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BATTERY_SAVER, enabled).apply()
        SafetyCenter.record(context, if (enabled) "BATTERY_SAVER_ON" else "BATTERY_SAVER_OFF")
    }

    fun isEmotionDetectionEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_EMOTION, true)

    fun setEmotionDetectionEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_EMOTION, enabled).apply()
        SafetyCenter.record(context, if (enabled) "EMOTION_DETECTION_ON" else "EMOTION_DETECTION_OFF")
    }

    fun isDarkTheme(context: Context): Boolean = prefs(context).getBoolean(KEY_THEME_DARK, true)

    fun setDarkTheme(context: Context, dark: Boolean) {
        prefs(context).edit().putBoolean(KEY_THEME_DARK, dark).apply()
        SafetyCenter.record(context, if (dark) "THEME_DARK" else "THEME_LIGHT")
    }

    fun widgetOrder(context: Context): List<DashboardWidgets.Widget> =
        DashboardWidgets.parseOrder(prefs(context).getString(KEY_WIDGET_ORDER, ""))

    fun setWidgetOrder(context: Context, order: List<DashboardWidgets.Widget>) {
        prefs(context).edit().putString(KEY_WIDGET_ORDER, DashboardWidgets.serializeOrder(order)).apply()
    }

    fun hiddenWidgets(context: Context): Set<DashboardWidgets.Widget> =
        DashboardWidgets.parseHidden(prefs(context).getString(KEY_WIDGET_HIDDEN, ""))

    fun setHiddenWidgets(context: Context, hidden: Set<DashboardWidgets.Widget>) {
        prefs(context).edit().putString(KEY_WIDGET_HIDDEN, DashboardWidgets.serializeHidden(hidden)).apply()
    }

    fun resetDashboardLayout(context: Context) {
        prefs(context).edit()
            .remove(KEY_WIDGET_ORDER)
            .remove(KEY_WIDGET_HIDDEN)
            .apply()
        SafetyCenter.record(context, "DASHBOARD_LAYOUT_RESET")
    }

    /** Feature-module switches used by the dashboard and the settings catalogue. */
    fun isModuleEnabled(context: Context, moduleId: String): Boolean =
        prefs(context).getBoolean("module_enabled_" + moduleId, true)

    fun setModuleEnabled(context: Context, moduleId: String, enabled: Boolean) {
        prefs(context).edit().putBoolean("module_enabled_" + moduleId, enabled).apply()
        SafetyCenter.record(context, "MODULE_" + moduleId.uppercase() + "_" + if (enabled) "ON" else "OFF")
    }

    /** Human-readable list of local preferences, used by the privacy export. */
    fun summary(context: Context): String = buildString {
        appendLine("Personality: " + Personality.fromIndex(personalityIndex(context)).label)
        appendLine("Speech output: " + if (isTtsEnabled(context)) "ON" else "OFF")
        appendLine("Conversation context: " + if (isConversationContextEnabled(context)) "ON" else "OFF")
        appendLine("Feedback learning: " + if (isFeedbackEnabled(context)) "ON (local only)" else "OFF")
        appendLine("Dashboard animations: " + if (areAnimationsEnabled(context)) "ON" else "OFF")
        appendLine("Proactive greeting: " + if (isGreetingEnabled(context)) "ON" else "OFF")
        appendLine("Voice language: " + LanguagePolicy.fromIndex(languageMode(context)).label)
        appendLine("Voice choice: " + voiceName(context).ifBlank { "auto (" + VoicePicker.Gender.entries[voiceGender(context)].label + ")" })
        appendLine("Voice pitch: " + String.format(java.util.Locale.US, "%.2f", voicePitch(context)))
        appendLine("Battery saver listening: " + if (isBatterySaverEnabled(context)) "ON" else "OFF")
        appendLine("Emotion-aware tone (text only): " + if (isEmotionDetectionEnabled(context)) "ON" else "OFF")
        appendLine("Theme: " + if (isDarkTheme(context)) "Dark" else "Light")
        appendLine("Dashboard widgets visible: " + DashboardWidgets.visibleInOrder(widgetOrder(context), hiddenWidgets(context)).size)
        appendLine("Feedback events stored: " + FeedbackStore.events(context).size)
    }

    /** Removes learned data but keeps API keys and safety consent untouched. */
    fun resetLearning(context: Context) {
        FeedbackStore.clear(context)
        prefs(context).edit()
            .remove(KEY_PERSONALITY)
            .apply()
        SafetyCenter.record(context, "LEARNING_DATA_RESET")
    }

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}
