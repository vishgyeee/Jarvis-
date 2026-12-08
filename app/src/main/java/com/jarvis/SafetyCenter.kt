package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

/**
 * Central trust controls for Jarvis.
 * The log intentionally stores event labels only, never message bodies or API keys.
 */
object SafetyCenter {
    enum class Decision { ALLOW, REQUIRE_APPROVAL, DENY }

    private const val PREFS = "jarvis_secure"
    private const val KEY_KILL_SWITCH = "global_kill_switch"
    private const val KEY_CLOUD_AI = "allow_cloud_ai"
    private const val KEY_ACTIVITY_LOG = "activity_log"
    private const val MAX_LOG_ENTRIES = 100

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        PREFS,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun isKillSwitchActive(context: Context): Boolean =
        prefs(context).getBoolean(KEY_KILL_SWITCH, false)

    fun setKillSwitch(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean(KEY_KILL_SWITCH, active).apply()
        record(context, if (active) "KILL_SWITCH_ON" else "KILL_SWITCH_OFF")
    }

    fun isCloudAiAllowed(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CLOUD_AI, false)

    fun setCloudAiAllowed(context: Context, allowed: Boolean) {
        prefs(context).edit().putBoolean(KEY_CLOUD_AI, allowed).apply()
        record(context, if (allowed) "CLOUD_AI_CONSENT_ON" else "CLOUD_AI_CONSENT_OFF")
    }

    fun evaluate(context: Context, action: String): Decision {
        if (isKillSwitchActive(context)) return Decision.DENY
        return when (action.lowercase()) {
            "send_message", "send_email", "place_call", "accessibility_tap",
            "delete_file", "write_file", "github_merge", "publish_release",
            "purchase", "trade", "unlock_door", "control_vehicle" ->
                Decision.REQUIRE_APPROVAL
            else -> Decision.ALLOW
        }
    }

    fun record(context: Context, event: String) {
        synchronized(this) {
            val entries = try {
                JSONArray(prefs(context).getString(KEY_ACTIVITY_LOG, "[]") ?: "[]")
            } catch (_: Exception) {
                JSONArray()
            }
            entries.put(JSONObject()
                .put("time", System.currentTimeMillis())
                .put("event", event.take(64)))
            while (entries.length() > MAX_LOG_ENTRIES) entries.remove(0)
            prefs(context).edit().putString(KEY_ACTIVITY_LOG, entries.toString()).apply()
        }
    }

    fun activityLog(context: Context): List<String> {
        val entries = try {
            JSONArray(prefs(context).getString(KEY_ACTIVITY_LOG, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        return (0 until entries.length()).mapNotNull { index ->
            val item = entries.optJSONObject(index) ?: return@mapNotNull null
            val time = item.optLong("time")
            val event = item.optString("event", "UNKNOWN")
            "$time — $event"
        }.reversed()
    }

    fun clearActivityLog(context: Context) {
        prefs(context).edit().remove(KEY_ACTIVITY_LOG).apply()
        record(context, "ACTIVITY_LOG_CLEARED")
    }
}
