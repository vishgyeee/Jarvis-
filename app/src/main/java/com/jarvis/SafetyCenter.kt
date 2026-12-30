package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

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
    private const val KEY_APPROVALS = "one_time_action_approvals"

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
        val editor = prefs(context).edit().putBoolean(KEY_KILL_SWITCH, active)
        if (active) editor.remove(KEY_APPROVALS)
        editor.apply()
        record(context, if (active) "KILL_SWITCH_ON" else "KILL_SWITCH_OFF")
    }

    fun isCloudAiAllowed(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CLOUD_AI, false)

    fun setCloudAiAllowed(context: Context, allowed: Boolean) {
        prefs(context).edit().putBoolean(KEY_CLOUD_AI, allowed).apply()
        record(context, if (allowed) "CLOUD_AI_CONSENT_ON" else "CLOUD_AI_CONSENT_OFF")
    }

    internal fun requiresApproval(action: String): Boolean {
        // Normalize punctuation and whitespace so variants such as
        // "send-message:contact", "SEND MESSAGE" and "send_message" share one policy.
        val lowered = action.trim().lowercase()
        // Hindi/Hinglish consequential commands need the same approval gate.
        val sensitiveHindiPhrases = listOf(
            "भेजो", "भेज दो", "भेज दें", "मैसेज भेज", "संदेश भेज",
            "कॉल करो", "फोन लगाओ", "मिटाओ", "हटा दो", "डिलीट करो",
            "खरीदो", "खरीद लो", "भुगतान करो", "पैसे ट्रांसफर",
            "दरवाजा खोल", "दरवाज़ा खोल", "गाड़ी चलाओ", "अनुमति दो"
        )
        if (sensitiveHindiPhrases.any { lowered.contains(it) }) return true
        val normalized = lowered
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        if (normalized.isBlank()) return true
        val protectedActions = listOf(
            "send_message", "send_sms", "send_whatsapp", "send_email", "place_call",
            "delete_file", "delete_account", "write_file", "upload_file", "share_file",
            "share_document", "share_location", "grant_permission", "revoke_permission",
            "install_app", "uninstall_app", "execute_shell", "remote_access",
            "github_merge", "publish_release", "purchase", "pay", "transfer_funds",
            "trade", "unlock_door", "control_vehicle", "factory_reset",
            "accessibility_tap", "accessibility_long_press"
        )
        return protectedActions.any { normalized == it || normalized.startsWith("${it}_") }
    }

    /** Classifies actions without Android state; unknown keys are denied by default. */
    internal fun classifyAction(action: String): Decision {
        if (action.isBlank()) return Decision.DENY
        if (requiresApproval(action)) return Decision.REQUIRE_APPROVAL
        val normalized = action.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "_").trim('_')
        val explicitlySafeActions = setOf(
            "open_calendar", "open_settings", "open_clock", "open_browser",
            "open_maps", "open_calculator", "show_weather", "show_news"
        )
        return if (normalized in explicitlySafeActions) Decision.ALLOW else Decision.DENY
    }

    fun evaluate(context: Context, action: String): Decision {
        if (isKillSwitchActive(context)) return Decision.DENY
        val decision = classifyAction(action)
        // Optional voice-authentication gate: when the owner enabled it, sensitive actions need a
        // recent passphrase session. It never loosens the base policy, only tightens it.
        if (decision == Decision.REQUIRE_APPROVAL && VoiceAuthStore.blocksSensitiveAction(context)) {
            record(context, "SENSITIVE_ACTION_BLOCKED_VOICE_AUTH")
            return Decision.DENY
        }
        return decision
    }

    fun issueOneTimeApproval(context: Context, exactAction: String, userConfirmed: Boolean): String? {
        if (!userConfirmed || exactAction.isBlank() ||
            evaluate(context, exactAction) != Decision.REQUIRE_APPROVAL) return null
        val token = UUID.randomUUID().toString()
        val approvals = try { JSONArray(prefs(context).getString(KEY_APPROVALS, "[]") ?: "[]") }
            catch (_: Exception) { JSONArray() }
        approvals.put(JSONObject().put("action", exactAction).put("token", token)
            .put("expires", System.currentTimeMillis() + 60_000L))
        while (approvals.length() > 20) approvals.remove(0)
        prefs(context).edit().putString(KEY_APPROVALS, approvals.toString()).apply()
        record(context, "EXACT_ACTION_APPROVAL_ISSUED")
        return token
    }

    fun consumeOneTimeApproval(context: Context, exactAction: String, token: String): Boolean {
        if (isKillSwitchActive(context) || exactAction.isBlank() || token.isBlank()) return false
        val approvals = try { JSONArray(prefs(context).getString(KEY_APPROVALS, "[]") ?: "[]") }
            catch (_: Exception) { JSONArray() }
        var accepted = false
        val now = System.currentTimeMillis()
        for (i in approvals.length() - 1 downTo 0) {
            val item = approvals.optJSONObject(i) ?: continue
            val match = item.optString("action") == exactAction &&
                item.optString("token") == token && item.optLong("expires") >= now
            if (match && !accepted) accepted = true
            if (match || item.optLong("expires") < now) approvals.remove(i)
        }
        prefs(context).edit().putString(KEY_APPROVALS, approvals.toString()).apply()
        if (accepted) record(context, "EXACT_ACTION_APPROVAL_CONSUMED")
        return accepted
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
