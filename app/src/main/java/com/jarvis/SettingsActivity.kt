package com.jarvis

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Complete feature settings. Safety-critical switches (cloud AI consent, kill switch) stay on
 * the main screen; this screen shows their state and only manages convenience preferences.
 */
class SettingsActivity : Activity() {

    private lateinit var personalityButton: Jarvis3DButton
    private lateinit var personalityHint: TextView
    private lateinit var feedbackSummary: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val context = this
        val animations = AppSettings.areAnimationsEnabled(context)
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "FEATURE SETTINGS"))
        column.addView(JarvisUi.caption(context, "PERSONALITY  •  LEARNING  •  UI"))

        column.addView(JarvisUi.heading(context, "PERSONALITY / HUMAN-LIKE BEHAVIOUR"))
        personalityHint = JarvisUi.body(context, "")
        personalityButton = JarvisUi.actionButton(
            context, personalityLabel(), personalityHintText(), AC, animations
        ) {
            val next = (AppSettings.personalityIndex(context) + 1) % Personality.COUNT
            AppSettings.setPersonalityIndex(context, next)
            personalityButton.setLabel(personalityLabel(), personalityHintText())
            personalityHint.text = personalityHintText()
            JarvisUi.toast(context, "Personality: " + Personality.fromIndex(next).label)
        }
        column.addView(personalityButton)
        personalityHint.text = personalityHintText()
        column.addView(personalityHint)

        column.addView(JarvisUi.heading(context, "FEATURES"))
        column.addView(toggle("Feedback learning (local thumbs)", AppSettings.isFeedbackEnabled(context)) { on ->
            AppSettings.setFeedbackEnabled(context, on)
            feedbackSummary.text = feedbackSummaryText()
        })
        column.addView(toggle("Speak answers aloud (TTS)", AppSettings.isTtsEnabled(context)) { on ->
            AppSettings.setTtsEnabled(context, on)
            JarvisUi.toast(context, if (on) "Jarvis bol kar jawab dega." else "Sirf text mein jawab aayega.")
        })
        column.addView(toggle("Conversation context for follow-ups", AppSettings.isConversationContextEnabled(context)) { on ->
            AppSettings.setConversationContextEnabled(context, on)
        })
        column.addView(toggle("Dashboard animations (radar, 3D pulse)", AppSettings.areAnimationsEnabled(context)) { on ->
            AppSettings.setAnimationsEnabled(context, on)
            JarvisUi.toast(context, "Dashboard par asar agle khulne par dikhega.")
        })
        column.addView(toggle("Proactive greeting on dashboard", AppSettings.isGreetingEnabled(context)) { on ->
            AppSettings.setGreetingEnabled(context, on)
        })

        column.addView(JarvisUi.heading(context, "FEEDBACK LEARNING"))
        feedbackSummary = JarvisUi.body(context, feedbackSummaryText())
        column.addView(JarvisUi.panel(context).apply { addView(feedbackSummary) })
        column.addView(JarvisUi.plainButton(context, "Feedback data clear karo") {
            FeedbackStore.clear(context)
            feedbackSummary.text = feedbackSummaryText()
            JarvisUi.toast(context, "Feedback data clear ho gaya.")
        })

        column.addView(JarvisUi.heading(context, "PRIVACY & DATA"))
        column.addView(JarvisUi.plainButton(context, "Meri settings ka summary dekho") {
            val memoryCount = LongTermMemory.all(context).size
            JarvisUi.dialog(
                context,
                "Local settings summary",
                AppSettings.summary(context) + "\nLong-term memory: $memoryCount facts\n" +
                    "Sab kuch encrypted SharedPreferences mein sirf is phone par hai."
            )
        })
        column.addView(JarvisUi.plainButton(context, "Learning data reset (personality + feedback)") {
            AppSettings.resetLearning(context)
            personalityButton.setLabel(personalityLabel(), personalityHintText())
            personalityHint.text = personalityHintText()
            feedbackSummary.text = feedbackSummaryText()
            JarvisUi.toast(context, "Learning data reset ho gaya. API keys aur safety consent chhue nahi.")
        })
        column.addView(JarvisUi.plainButton(context, "Activity log dekho") {
            val lines = SafetyCenter.activityLog(context)
            JarvisUi.dialog(
                context,
                "Jarvis Activity Log",
                if (lines.isEmpty()) "Abhi koi activity record nahi hai."
                else lines.takeLast(40).joinToString("\n")
            )
        })

        column.addView(JarvisUi.heading(context, "SAFETY STATUS (read-only)"))
        column.addView(JarvisUi.body(context, safetyText()))

        column.addView(JarvisUi.heading(context, "ABOUT"))
        column.addView(JarvisUi.body(context,
            "Jarvis — personal AI assistant.\n" +
                "UI: Canvas-drawn neon panels, radar sweep aur press-depth buttons (2D vector " +
                "rendering with depth shading). Koi 3D engine, model file ya GPU shader use nahi hota.\n" +
                "AI: local commands + optional cloud model, dono par approval gate aur kill switch.\n" +
                "Data: local-first; cloud AI sirf aapke consent par."
        ))

        setContentView(JarvisUi.screen(context, column))
    }

    private fun toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit): CheckBox =
        CheckBox(this).apply {
            text = label
            textSize = 13.5f
            setTextColor(Color.WHITE)
            isChecked = checked
            setPadding(JarvisUi.dp(context, 8), JarvisUi.dp(context, 8), JarvisUi.dp(context, 8), JarvisUi.dp(context, 8))
            background = JarvisUi.panel(context).background
            setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        }

    private fun personalityLabel(): String =
        "PERSONALITY: " + Personality.fromIndex(AppSettings.personalityIndex(this)).label.uppercase()

    private fun personalityHintText(): String =
        Personality.fromIndex(AppSettings.personalityIndex(this)).hint

    private fun feedbackSummaryText(): String {
        val summary = FeedbackStore.summary(this)
        return if (!AppSettings.isFeedbackEnabled(this)) {
            "Learning OFF hai. Purane " + summary.total + " ratings sirf summary ke liye rakhe hain; naye record nahi honge."
        } else if (summary.total == 0) {
            "Abhi 0 ratings. Jawab ke baad 👍 / 👎 dabao — pattern yahin, phone par banta hai."
        } else {
            summary.helpfulPercent.toString() + "% helpful (" + summary.total + " ratings). " + summary.note
        }
    }

    private fun safetyText(): String = buildString {
        appendLine("Cloud AI consent: " + if (SafetyCenter.isCloudAiAllowed(this@SettingsActivity)) "ON" else "OFF")
        appendLine("Kill switch: " + if (SafetyCenter.isKillSwitchActive(this@SettingsActivity)) "ACTIVE (sab band)" else "ready")
        val provider = AiProviders.selected(this@SettingsActivity)
        appendLine("Provider: " + AiProviders.name(provider) + " (" + AiProviders.model(this@SettingsActivity, provider) + ")")
        appendLine("Key saved: " + if (AiProviders.hasKey(this@SettingsActivity, provider)) "haan" else "nahi")
        appendLine("Ye switches main screen par hain taaki galti se enable na hon.")
    }.trim()

    private companion object {
        val AC = 0xFF7FD8F0.toInt()
    }
}
