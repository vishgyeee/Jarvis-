package com.jarvis

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.widget.CheckBox
import android.widget.TextView
import java.util.Locale

/**
 * Complete feature settings. Safety-critical switches (cloud AI consent, kill switch) stay on
 * the main screen; this screen shows their state and only manages convenience preferences.
 */
class SettingsActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var personalityButton: Jarvis3DButton
    private lateinit var personalityHint: TextView
    private lateinit var feedbackSummary: TextView
    private lateinit var languageButton: Jarvis3DButton
    private lateinit var genderButton: Jarvis3DButton
    private lateinit var voiceButton: Jarvis3DButton
    private lateinit var pitchButton: Jarvis3DButton
    private lateinit var voiceStatus: TextView
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val context = this
        val animations = AppSettings.areAnimationsEnabled(context)
        tts = TextToSpeech(this, this)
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

        column.addView(JarvisUi.heading(context, "VOICE: HINDI / ENGLISH / HINGLISH"))
        languageButton = JarvisUi.actionButton(context, languageLabel(), LanguagePolicy.hint(
            LanguagePolicy.fromIndex(AppSettings.languageMode(context))
        ), AC, animations) {
            AppSettings.setLanguageMode(context, (AppSettings.languageMode(context) + 1) % LanguagePolicy.COUNT)
            languageButton.setLabel(
                languageLabel(),
                LanguagePolicy.hint(LanguagePolicy.fromIndex(AppSettings.languageMode(context)))
            )
            applyVoice()
            voiceStatus.text = voiceStatusText()
        }
        column.addView(languageButton)

        genderButton = JarvisUi.actionButton(context, genderLabel(), "Device voices se best match", AC, animations) {
            val next = (AppSettings.voiceGender(context) + 1) % 3
            AppSettings.setVoiceGender(context, next)
            val picked = VoicePicker.choose(
                voiceInfos(), VoicePicker.Gender.entries[next], localePrefix()
            )
            if (picked == null) {
                JarvisUi.toast(context, "Is gender ka installed voice nahi mila — custom list try karo.")
            } else {
                AppSettings.setVoiceName(context, picked.name)
                applyVoice()
                JarvisUi.toast(context, "Voice set: " + picked.name)
            }
            genderButton.setLabel(genderLabel(), picked?.let { VoicePicker.label(it) } ?: "koi match nahi")
            voiceStatus.text = voiceStatusText()
        }
        column.addView(genderButton)

        voiceButton = JarvisUi.actionButton(context, voiceLabel(), "Installed voices ki list", AC, animations) {
            chooseCustomVoice()
        }
        column.addView(voiceButton)

        pitchButton = JarvisUi.actionButton(context, pitchLabel(), "Awaaz ki motai (pitch)", AC, animations) {
            val next = when {
                AppSettings.voicePitch(context) < 0.95f -> 1.0f
                AppSettings.voicePitch(context) < 1.05f -> 1.15f
                else -> 0.85f
            }
            AppSettings.setVoicePitch(context, next)
            pitchButton.setLabel(pitchLabel(), "Awaaz ki motai (pitch)")
            applyVoice()
            previewVoice()
        }
        column.addView(pitchButton)
        column.addView(JarvisUi.plainButton(context, "Voice sun kar dekho (preview)") { previewVoice() })
        column.addView(JarvisUi.plainButton(context, "Voice selection reset (auto)") {
            AppSettings.setVoiceName(context, "")
            AppSettings.setVoiceGender(context, 0)
            genderButton.setLabel(genderLabel(), "Best available voice")
            applyVoice()
            voiceStatus.text = voiceStatusText()
        })
        voiceStatus = JarvisUi.body(context, "")
        column.addView(voiceStatus)
        voiceStatus.text = voiceStatusText()

        column.addView(JarvisUi.heading(context, "EMOTION & BATTERY"))
        column.addView(toggle(
            "Emotion-aware tone (sirf text se andaza, awaaz ka tone nahi)",
            AppSettings.isEmotionDetectionEnabled(context)
        ) { on -> AppSettings.setEmotionDetectionEnabled(context, on) })
        column.addView(toggle(
            "Low battery background optimization (20% se dheema, 10% par band)",
            AppSettings.isBatterySaverEnabled(context)
        ) { on -> AppSettings.setBatterySaverEnabled(context, on) })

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

    private fun localePrefix(): String =
        if (AppSettings.languageMode(this) == LanguagePolicy.indexOf(LanguagePolicy.Mode.ENGLISH)) "en" else "hi"

    private fun languageLabel(): String =
        "LANGUAGE: " + LanguagePolicy.fromIndex(AppSettings.languageMode(this)).label.uppercase()

    private fun genderLabel(): String =
        "VOICE PREFERENCE: " + VoicePicker.Gender.entries[AppSettings.voiceGender(this)].label.uppercase()

    private fun voiceLabel(): String {
        val saved = AppSettings.voiceName(this)
        return if (saved.isBlank()) "CUSTOM VOICE: AUTO" else "CUSTOM VOICE: " + saved.take(28).uppercase()
    }

    private fun pitchLabel(): String =
        "PITCH: " + String.format(Locale.US, "%.2f", AppSettings.voicePitch(this))

    private fun voiceInfos(): List<VoicePicker.VoiceInfo> {
        val engine = tts ?: return emptyList()
        return try {
            engine.voices.map { voice ->
                VoicePicker.VoiceInfo(
                    name = voice.name,
                    localeTag = voice.locale.toLanguageTag(),
                    quality = voice.quality,
                    needsNetwork = voice.isNetworkConnectionRequired
                )
            }.take(VoicePicker.MAX_VOICES)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun chooseCustomVoice() {
        val voices = VoicePicker.list(voiceInfos(), localePrefix())
        if (voices.isEmpty()) {
            JarvisUi.toast(this, "TTS engine se voice list nahi mili. Phone settings mein voice data install karo.")
            return
        }
        val labels = voices.map { VoicePicker.label(it) }.toTypedArray()
        android.app.AlertDialog.Builder(this)
            .setTitle("Voice chuno (" + voices.size + ")")
            .setItems(labels) { _, index ->
                val picked = voices.getOrNull(index) ?: return@setItems
                AppSettings.setVoiceName(this, picked.name)
                voiceButton.setLabel(voiceLabel(), "Installed voices ki list")
                applyVoice()
                voiceStatus.text = voiceStatusText()
                previewVoice()
            }
            .setNegativeButton("CANCEL", null)
            .showJarvis3D()
    }

    /** Applies the saved/auto voice and the current language to the TTS engine. */
    private fun applyVoice() {
        val engine = tts ?: return
        if (!ttsReady) return
        val mode = LanguagePolicy.fromIndex(AppSettings.languageMode(this))
        val language = if (mode == LanguagePolicy.Mode.ENGLISH) Locale("en", "IN") else Locale("hi", "IN")
        val result = engine.setLanguage(language)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
        val voice = VoicePicker.resolve(voiceInfos(), AppSettings.voiceName(this),
            VoicePicker.Gender.entries[AppSettings.voiceGender(this)], localePrefix())
        if (voice != null) {
            try {
                engine.voices.firstOrNull { it.name.equals(voice.name, ignoreCase = true) }
                    ?.let { engine.setVoice(it) }
            } catch (_: Exception) {
                // Ignore engines that reject voice changes while loading.
            }
        }
        engine.setPitch(AppSettings.voicePitch(this))
    }

    private fun previewVoice() {
        val engine = tts ?: run {
            JarvisUi.toast(this, "Speech engine load ho raha hai, ek second baad try karo.")
            return
        }
        if (!ttsReady) {
            JarvisUi.toast(this, "Speech engine abhi ready nahi hai.")
            return
        }
        applyVoice()
        val sample = "Namaste Boss. Main Jarvis hoon. Aapki voice setting test ho rahi hai."
        val parts = LanguagePolicy.script(sample, LanguagePolicy.fromIndex(AppSettings.languageMode(this)))
        var first = true
        for (part in parts) {
            val result = engine.setLanguage(
                if (part.languageTag.lowercase(Locale.ROOT).startsWith("en")) Locale("en", "IN")
                else Locale("hi", "IN")
            )
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
            engine.speak(
                part.text,
                if (first) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                null,
                "jarvis_preview"
            )
            first = false
        }
    }

    private fun voiceStatusText(): String {
        val gender = VoicePicker.Gender.entries[AppSettings.voiceGender(this)].label
        val saved = AppSettings.voiceName(this)
        val instances = voiceInfos().size
        return "Language: " + LanguagePolicy.fromIndex(AppSettings.languageMode(this)).label +
            " • Preference: " + gender +
            " • Selected: " + saved.ifBlank { "auto" } +
            " • Device voices: " + instances + "\n" +
            "Gender naam se andaza lagta hai (Android gender field nahi deta). " +
            "Aap custom list se exact voice chun sakte ho."
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            applyVoice()
            if (::voiceStatus.isInitialized) voiceStatus.text = voiceStatusText()
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        tts = null
        super.onDestroy()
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
