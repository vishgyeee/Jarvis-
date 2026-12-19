package com.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

/** Encrypted, local-only storage for thumbs up/down feedback. Nothing is uploaded. */
object FeedbackStore {
    private const val KEY = "jarvis_feedback_events"

    private fun prefs(context: Context) = EncryptedSharedPreferences.create(
        context,
        "jarvis_secure",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun events(context: Context): List<FeedbackPolicy.Event> {
        val array = try {
            JSONArray(prefs(context).getString(KEY, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            FeedbackPolicy.Event(
                at = item.optLong("at", 0L),
                helpful = item.optBoolean("helpful", false),
                style = item.optInt("style", 0),
                provider = item.optInt("provider", 0),
                tag = item.optString("tag", "general")
            )
        }
    }

    /** Records one rating when the user has feedback learning enabled. */
    fun record(
        context: Context,
        helpful: Boolean,
        style: Int,
        provider: Int,
        question: String
    ): Boolean {
        if (!AppSettings.isFeedbackEnabled(context)) return false
        val event = FeedbackPolicy.Event(
            at = System.currentTimeMillis(),
            helpful = helpful,
            style = FeedbackPolicy.normalizeStyle(style),
            provider = provider,
            tag = FeedbackPolicy.tagFor(question)
        )
        val updated = FeedbackPolicy.add(events(context), event)
        val array = JSONArray()
        updated.forEach {
            array.put(
                JSONObject()
                    .put("at", it.at)
                    .put("helpful", it.helpful)
                    .put("style", it.style)
                    .put("provider", it.provider)
                    .put("tag", it.tag)
            )
        }
        prefs(context).edit().putString(KEY, array.toString()).apply()
        SafetyCenter.record(context, if (helpful) "FEEDBACK_HELPFUL" else "FEEDBACK_NOT_HELPFUL")
        return true
    }

    fun summary(context: Context): FeedbackPolicy.Summary =
        FeedbackPolicy.summarize(events(context))

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY).apply()
        SafetyCenter.record(context, "FEEDBACK_CLEARED")
    }
}
