package com.jarvis

import android.content.Context

/**
 * Glue between the plain-data settings catalogue / backup allow-list and the Android preference
 * store. Every write goes through an existing [AppSettings] setter, so safety logging and clamping
 * behave exactly like a manual toggle.
 */
object SettingsBridge {
    const val MODULE_ANALYSIS = "module_analysis"
    const val MODULE_SIMULATION = "module_simulation"
    const val MODULE_ENGINEERING = "module_engineering"
    const val MODULE_TOOLS = "module_advanced_tools"

    fun moduleKeys(): List<String> =
        listOf(MODULE_ANALYSIS, MODULE_SIMULATION, MODULE_ENGINEERING, MODULE_TOOLS)

    fun isModuleEnabled(context: Context, moduleId: String): Boolean =
        AppSettings.isModuleEnabled(context, moduleId)

    fun setModuleEnabled(context: Context, moduleId: String, enabled: Boolean) {
        AppSettings.setModuleEnabled(context, moduleId, enabled)
    }

    /** Reads the allow-listed values from AppSettings as strings (for [SettingsBackup.export]). */
    fun readValues(context: Context): Map<String, String> = linkedMapOf(
        "theme_dark" to AppSettings.isDarkTheme(context).toString(),
        "proactive_greeting_enabled" to AppSettings.isGreetingEnabled(context).toString(),
        "dashboard_animations_enabled" to AppSettings.areAnimationsEnabled(context).toString(),
        "voice_language_mode" to AppSettings.languageMode(context).toString(),
        "voice_gender" to AppSettings.voiceGender(context).toString(),
        "voice_pitch" to AppSettings.voicePitch(context).toString(),
        "tts_enabled" to AppSettings.isTtsEnabled(context).toString(),
        "battery_saver_enabled" to AppSettings.isBatterySaverEnabled(context).toString(),
        "personality_profile" to AppSettings.personalityIndex(context).toString(),
        "conversation_context_enabled" to AppSettings.isConversationContextEnabled(context).toString(),
        "emotion_detection_enabled" to AppSettings.isEmotionDetectionEnabled(context).toString(),
        "feedback_learning_enabled" to AppSettings.isFeedbackEnabled(context).toString(),
        "dashboard_widget_order" to AppSettings.widgetOrder(context).joinToString(",") { it.id },
        "dashboard_widget_hidden" to AppSettings.hiddenWidgets(context).joinToString(",") { it.id },
        MODULE_ANALYSIS to isModuleEnabled(context, MODULE_ANALYSIS).toString(),
        MODULE_SIMULATION to isModuleEnabled(context, MODULE_SIMULATION).toString(),
        MODULE_ENGINEERING to isModuleEnabled(context, MODULE_ENGINEERING).toString(),
        MODULE_TOOLS to isModuleEnabled(context, MODULE_TOOLS).toString()
    )

    /** Applies validated backup values; returns how many keys were written. */
    fun writeValues(context: Context, values: Map<String, String>): Int {
        var written = 0
        values.forEach { (key, raw) ->
            val applied = when (key) {
                "theme_dark" -> setBool(raw) { AppSettings.setDarkTheme(context, it) }
                "proactive_greeting_enabled" -> setBool(raw) { AppSettings.setGreetingEnabled(context, it) }
                "dashboard_animations_enabled" -> setBool(raw) { AppSettings.setAnimationsEnabled(context, it) }
                "tts_enabled" -> setBool(raw) { AppSettings.setTtsEnabled(context, it) }
                "battery_saver_enabled" -> setBool(raw) { AppSettings.setBatterySaverEnabled(context, it) }
                "conversation_context_enabled" -> setBool(raw) { AppSettings.setConversationContextEnabled(context, it) }
                "emotion_detection_enabled" -> setBool(raw) { AppSettings.setEmotionDetectionEnabled(context, it) }
                "feedback_learning_enabled" -> setBool(raw) { AppSettings.setFeedbackEnabled(context, it) }
                MODULE_ANALYSIS, MODULE_SIMULATION, MODULE_ENGINEERING, MODULE_TOOLS ->
                    setBool(raw) { setModuleEnabled(context, key, it) }
                "voice_language_mode" -> setInt(raw) { AppSettings.setLanguageMode(context, it) }
                "voice_gender" -> setInt(raw) { AppSettings.setVoiceGender(context, it) }
                "personality_profile" -> setInt(raw) { AppSettings.setPersonalityIndex(context, it) }
                "voice_pitch" -> setFloat(raw) { AppSettings.setVoicePitch(context, it) }
                "dashboard_widget_order" -> {
                    AppSettings.setWidgetOrder(context, DashboardWidgets.parseOrder(raw))
                    true
                }
                "dashboard_widget_hidden" -> {
                    AppSettings.setHiddenWidgets(context, DashboardWidgets.parseHidden(raw))
                    true
                }
                else -> false
            }
            if (applied) written++
        }
        return written
    }

    private fun setBool(raw: String, apply: (Boolean) -> Unit): Boolean {
        val value = raw.toBooleanStrictOrNull() ?: return false
        apply(value)
        return true
    }

    private fun setInt(raw: String, apply: (Int) -> Unit): Boolean {
        val value = raw.toIntOrNull() ?: return false
        apply(value)
        return true
    }

    private fun setFloat(raw: String, apply: (Float) -> Unit): Boolean {
        val value = raw.toFloatOrNull() ?: return false
        apply(value)
        return true
    }
}
