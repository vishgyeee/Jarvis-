package com.jarvis

import org.json.JSONObject

/**
 * Settings backup and restore.
 *
 * Only an explicit allow-list of preference keys can be exported. API keys, chat history, memory
 * facts, reminders, feedback events and vault data are deliberately **not** part of a backup, and
 * an import can never write an unknown or secret key.
 */
object SettingsBackup {
    const val VERSION = 1
    const val MAX_JSON_LENGTH = 20_000

    enum class Type { BOOLEAN, INT, FLOAT, STRING }

    data class Field(val key: String, val type: Type, val default: String, val min: Double = 0.0, val max: Double = 0.0)

    private val fields = listOf(
        Field("theme_dark", Type.BOOLEAN, "true"),
        Field("proactive_greeting_enabled", Type.BOOLEAN, "true"),
        Field("dashboard_animations_enabled", Type.BOOLEAN, "true"),
        Field("voice_language_mode", Type.INT, "0", 0.0, 2.0),
        Field("voice_gender", Type.INT, "0", 0.0, 2.0),
        Field("voice_pitch", Type.FLOAT, "1.0", 0.7, 1.4),
        Field("tts_enabled", Type.BOOLEAN, "true"),
        Field("battery_saver_enabled", Type.BOOLEAN, "true"),
        Field("personality_profile", Type.INT, "1", 0.0, 3.0),
        Field("conversation_context_enabled", Type.BOOLEAN, "true"),
        Field("emotion_detection_enabled", Type.BOOLEAN, "true"),
        Field("feedback_learning_enabled", Type.BOOLEAN, "true"),
        Field("dashboard_widget_order", Type.STRING, ""),
        Field("dashboard_widget_hidden", Type.STRING, ""),
        Field("module_analysis", Type.BOOLEAN, "true"),
        Field("module_simulation", Type.BOOLEAN, "true"),
        Field("module_engineering", Type.BOOLEAN, "true"),
        Field("module_advanced_tools", Type.BOOLEAN, "true")
    )

    data class ParseResult(
        val values: Map<String, String>,
        val rejected: List<String>,
        val error: String?
    ) {
        val ok: Boolean get() = error == null
    }

    fun fieldKeys(): List<String> = fields.map { it.key }

    fun field(key: String): Field? = fields.firstOrNull { it.key == key }

    fun defaults(): Map<String, String> = fields.associate { it.key to it.default }

    /** Serialises only allow-listed keys; null values are skipped. */
    fun export(values: Map<String, String>): String {
        val json = JSONObject()
        json.put("version", VERSION)
        val body = JSONObject()
        fields.forEach { field ->
            val value = values[field.key]
            if (value != null) body.put(field.key, value)
        }
        json.put("settings", body)
        return json.toString()
    }

    /** Validates and coerces an imported JSON document. Never throws. */
    fun parse(json: String): ParseResult {
        val clean = json.trim()
        if (clean.isEmpty()) return ParseResult(emptyMap(), emptyList(), "Backup khaali hai.")
        if (clean.length > MAX_JSON_LENGTH) return ParseResult(emptyMap(), emptyList(), "Backup bahut bada hai.")
        val root = try {
            JSONObject(clean)
        } catch (_: Exception) {
            return ParseResult(emptyMap(), emptyList(), "JSON padha nahi ja saka.")
        }
        if (root.optInt("version", 0) !in 1..VERSION) {
            return ParseResult(emptyMap(), emptyList(), "Backup version samarthit nahi hai.")
        }
        val body = root.optJSONObject("settings")
            ?: return ParseResult(emptyMap(), emptyList(), "\"settings\" block nahi mila.")
        val accepted = LinkedHashMap<String, String>()
        val rejected = ArrayList<String>()
        body.keys().forEach { key ->
            val field = field(key)
            if (field == null) {
                rejected.add(key)
                return@forEach
            }
            val raw = body.optString(key, "")
            val coerced = coerce(field, raw)
            if (coerced == null) rejected.add(key) else accepted[key] = coerced
        }
        return ParseResult(accepted, rejected, null)
    }

    /** Returns the validated value, or null when it cannot be trusted. */
    fun coerce(field: Field, raw: String): String? {
        val value = raw.trim()
        return when (field.type) {
            Type.BOOLEAN -> when (value.lowercase()) {
                "true", "1" -> "true"
                "false", "0" -> "false"
                else -> null
            }
            Type.INT -> {
                val number = value.toIntOrNull() ?: return null
                if (number < field.min || number > field.max) null else number.toString()
            }
            Type.FLOAT -> {
                val number = value.toFloatOrNull() ?: return null
                if (!number.isFinite() || number < field.min || number > field.max) null
                else number.toString()
            }
            Type.STRING -> when {
                value.length > 1000 -> null
                value.contains("api_key", ignoreCase = true) -> null
                value.contains("password", ignoreCase = true) -> null
                else -> value
            }
        }
    }

    fun describe(result: ParseResult): String = when {
        !result.ok -> result.error ?: "Backup padha nahi ja saka."
        result.values.isEmpty() -> "Backup mein koi valid setting nahi mili."
        result.rejected.isEmpty() -> result.values.size.toString() + " settings restore ho gayi."
        else -> result.values.size.toString() + " settings restore hui, " +
            result.rejected.size + " keys chhod di gayi (allowed list mein nahi)."
    }
}
