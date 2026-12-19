package com.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.Locale

/**
 * One central, searchable settings screen.
 *
 * Rows come from [SettingsCatalog] as data; this Activity only renders them and maps each id to an
 * existing [AppSettings] getter/setter, so every change applies immediately (no restart).
 * Backup export/import uses the allow-list in [SettingsBackup] — API keys and private data are
 * never part of a backup.
 */
class SettingsActivity : Activity(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private lateinit var searchField: EditText
    private lateinit var listBox: LinearLayout
    private var query: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        tts = TextToSpeech(this, this)
        val context = this
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "SETTINGS"))
        column.addView(JarvisUi.caption(context, "EVERY MODULE  •  SEARCH  •  BACKUP"))

        searchField = JarvisUi.field(context, "Search settings (voice, backup, theme...)").apply {
            inputType = InputType.TYPE_CLASS_TEXT
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    query = s?.toString().orEmpty()
                    renderList()
                }
            })
        }
        column.addView(searchField)

        listBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(listBox)

        setContentView(JarvisUi.screen(context, column))
        renderList()
    }

    override fun onResume() {
        super.onResume()
        if (::listBox.isInitialized) renderList()
    }

    // ------------------------------------------------------------- rendering

    private fun renderList() {
        val context = this
        listBox.removeAllViews()
        val grouped = SettingsCatalog.groupedSearch(query)
        if (grouped.isEmpty()) {
            listBox.addView(JarvisUi.body(context, "\"" + query + "\" ke liye koi setting nahi mili."))
            return
        }
        grouped.forEach { (section, entries) ->
            listBox.addView(JarvisUi.heading(context, section.title))
            entries.forEach { entry -> listBox.addView(row(entry)) }
            sectionNote(section)?.let { note ->
                if (note.isNotBlank()) listBox.addView(JarvisUi.body(context, note))
            }
        }
        listBox.addView(JarvisUi.gap(context, 12))
        listBox.addView(JarvisUi.body(context,
            "Sab settings turant lagti hain. Backup mein API keys, chat history, memory aur " +
                "reminders kabhi nahi jaate."
        ))
    }

    private fun row(entry: SettingsCatalog.Entry): ViewGroup {
        val context = this
        return when (entry.kind) {
            SettingsCatalog.Kind.TOGGLE -> {
                val box = CheckBox(context).apply {
                    text = entry.title
                    textSize = 13.5f
                    setTextColor(JarvisUi.TEXT)
                    isChecked = readToggle(entry.id)
                    setPadding(JarvisUi.dp(context, 6), JarvisUi.dp(context, 10),
                        JarvisUi.dp(context, 6), JarvisUi.dp(context, 10))
                    setOnCheckedChangeListener { _, checked -> setToggle(entry.id, checked) }
                }
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(box, LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                    if (entry.summary.isNotBlank()) {
                        addView(JarvisUi.body(context, entry.summary))
                    }
                }
            }
            SettingsCatalog.Kind.CYCLE -> {
                val button = JarvisUi.actionButton(context, cycleLabel(entry.id), entry.summary) {
                    cycle(entry.id)
                    renderList()
                }
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(button)
                }
            }
            SettingsCatalog.Kind.ACTION ->
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(JarvisUi.plainButton(context, entry.title) { handleAction(entry.id) })
                    if (entry.summary.isNotBlank()) addView(JarvisUi.body(context, entry.summary))
                }
            SettingsCatalog.Kind.INFO ->
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(JarvisUi.body(context, infoText(entry.id)))
                }
        }
    }

    private fun sectionNote(section: SettingsCatalog.Section): String? = when (section) {
        SettingsCatalog.Section.VOICE -> voiceStatusText()
        SettingsCatalog.Section.LEARNING -> {
            val summary = FeedbackStore.summary(this)
            if (summary.total == 0) "Abhi 0 ratings."
            else summary.helpfulPercent.toString() + "% helpful (" + summary.total + " ratings). " + summary.note
        }
        SettingsCatalog.Section.CONVERSATION ->
            "Emotion detection sirf shabdon se andaza lagata hai; awaaz ka tone ya chehra " +
                "nahi padha jaata."
        SettingsCatalog.Section.SECURITY -> buildString {
            append("App lock: ").append(if (AppLockManager.isEnabled(this@SettingsActivity)) "ON" else "OFF")
            append(" • Voice auth: ").append(if (VoiceAuthStore.isEnabled(this@SettingsActivity)) "ON" else "OFF")
            append(" • Apps Jarvis chala sakta hai: ")
            if (AppControlStore.allowAll(this@SettingsActivity)) {
                append("sab (banking/UPI chhod kar)")
            } else {
                append(AppControlStore.allowed(this@SettingsActivity).size).append(" chune hue")
            }
        }
        SettingsCatalog.Section.GMAIL -> buildString {
            val snapshot = GmailAuth.snapshot(this@SettingsActivity)
            when {
                !snapshot.clientIdSaved -> append("Client ID save nahi hai — Gmail connect nahi hoga.")
                !snapshot.connected -> append("Client ID saved. CONNECT GMAIL dabao.")
                else -> {
                    append("Connected").append(if (snapshot.account.isBlank()) "" else " (" + snapshot.account + ")")
                    append(" • unread ").append(snapshot.unread)
                }
            }
        }
        SettingsCatalog.Section.AI -> buildString {
            val provider = AiProviders.selected(this@SettingsActivity)
            append(AiProviders.name(provider)).append(" • ").append(AiProviders.model(this@SettingsActivity, provider))
            append(" • key ").append(if (AiProviders.hasKey(this@SettingsActivity, provider)) "saved" else "nahi")
            append(" • fallback ")
            val fallback = AiModelStore.fallback(this@SettingsActivity)
            append(if (fallback == AiModelPolicy.AUTO_PROVIDER) "OFF" else AiProviders.name(fallback))
            append(" • usage ").append(AiUsage.format(AiModelStore.totalUsage(this@SettingsActivity)))
        }
        SettingsCatalog.Section.PRIVACY ->
            "Settings summary, activity log aur backup sab local hain. Import sirf allowed keys likhta hai."
        else -> null
    }

    // ------------------------------------------------------- toggle mapping

    private fun readToggle(id: String): Boolean = when (id) {
        SettingsCatalog.THEME -> AppSettings.isDarkTheme(this)
        SettingsCatalog.GREETING -> AppSettings.isGreetingEnabled(this)
        SettingsCatalog.ANIMATIONS -> AppSettings.areAnimationsEnabled(this)
        SettingsCatalog.TTS -> AppSettings.isTtsEnabled(this)
        SettingsCatalog.BATTERY_SAVER -> AppSettings.isBatterySaverEnabled(this)
        SettingsCatalog.CONTEXT -> AppSettings.isConversationContextEnabled(this)
        SettingsCatalog.EMOTION -> AppSettings.isEmotionDetectionEnabled(this)
        SettingsCatalog.FEEDBACK -> AppSettings.isFeedbackEnabled(this)
        SettingsCatalog.VOICE_AUTH -> VoiceAuthStore.isEnabled(this)
        SettingsCatalog.MODULE_ANALYSIS -> SettingsBridge.isModuleEnabled(this, SettingsBridge.MODULE_ANALYSIS)
        SettingsCatalog.MODULE_SIMULATION -> SettingsBridge.isModuleEnabled(this, SettingsBridge.MODULE_SIMULATION)
        SettingsCatalog.MODULE_ENGINEERING -> SettingsBridge.isModuleEnabled(this, SettingsBridge.MODULE_ENGINEERING)
        SettingsCatalog.MODULE_TOOLS -> SettingsBridge.isModuleEnabled(this, SettingsBridge.MODULE_TOOLS)
        else -> false
    }

    private fun setToggle(id: String, checked: Boolean) {
        when (id) {
            SettingsCatalog.THEME -> {
                AppSettings.setDarkTheme(this, checked)
                // Theme change repaints every screen, so rebuild this one immediately.
                recreate()
            }
            SettingsCatalog.GREETING -> AppSettings.setGreetingEnabled(this, checked)
            SettingsCatalog.ANIMATIONS -> AppSettings.setAnimationsEnabled(this, checked)
            SettingsCatalog.TTS -> {
                AppSettings.setTtsEnabled(this, checked)
                if (!checked) tts?.stop()
            }
            SettingsCatalog.BATTERY_SAVER -> AppSettings.setBatterySaverEnabled(this, checked)
            SettingsCatalog.CONTEXT -> AppSettings.setConversationContextEnabled(this, checked)
            SettingsCatalog.EMOTION -> AppSettings.setEmotionDetectionEnabled(this, checked)
            SettingsCatalog.FEEDBACK -> {
                AppSettings.setFeedbackEnabled(this, checked)
                renderList()
            }
            SettingsCatalog.VOICE_AUTH -> {
                if (checked) {
                    setVoicePassphrase()
                } else {
                    VoiceAuthStore.disable(this)
                    JarvisUi.toast(this, "Voice authentication off ho gayi.")
                }
            }
            SettingsCatalog.MODULE_ANALYSIS -> SettingsBridge.setModuleEnabled(this, SettingsBridge.MODULE_ANALYSIS, checked)
            SettingsCatalog.MODULE_SIMULATION -> SettingsBridge.setModuleEnabled(this, SettingsBridge.MODULE_SIMULATION, checked)
            SettingsCatalog.MODULE_ENGINEERING -> SettingsBridge.setModuleEnabled(this, SettingsBridge.MODULE_ENGINEERING, checked)
            SettingsCatalog.MODULE_TOOLS -> SettingsBridge.setModuleEnabled(this, SettingsBridge.MODULE_TOOLS, checked)
        }
        if (id != SettingsCatalog.THEME) renderList()
    }

    // -------------------------------------------------------- cycle mapping

    private fun cycleLabel(id: String): String = when (id) {
        SettingsCatalog.LANGUAGE ->
            "LANGUAGE: " + LanguagePolicy.fromIndex(AppSettings.languageMode(this)).label.uppercase()
        SettingsCatalog.VOICE_GENDER ->
            "VOICE: " + VoicePicker.Gender.entries[AppSettings.voiceGender(this)].label.uppercase()
        SettingsCatalog.PITCH ->
            "PITCH: " + String.format(Locale.US, "%.2f", AppSettings.voicePitch(this))
        SettingsCatalog.PERSONALITY ->
            "PERSONALITY: " + Personality.fromIndex(AppSettings.personalityIndex(this)).label.uppercase()
        SettingsCatalog.AI_FALLBACK -> {
            val fallback = AiModelStore.fallback(this)
            "FALLBACK: " + if (fallback == AiModelPolicy.AUTO_PROVIDER) "OFF" else AiProviders.name(fallback).uppercase()
        }
        else -> "—"
    }

    private fun cycle(id: String) {
        when (id) {
            SettingsCatalog.LANGUAGE -> {
                AppSettings.setLanguageMode(this, (AppSettings.languageMode(this) + 1) % LanguagePolicy.COUNT)
                applyVoice()
            }
            SettingsCatalog.VOICE_GENDER -> {
                val next = (AppSettings.voiceGender(this) + 1) % 3
                AppSettings.setVoiceGender(this, next)
                val picked = VoicePicker.choose(
                    voiceInfos(), VoicePicker.Gender.entries[next], localePrefix()
                )
                if (picked == null) {
                    JarvisUi.toast(this, "Is gender ka installed voice nahi mila — custom list try karo.")
                } else {
                    AppSettings.setVoiceName(this, picked.name)
                    applyVoice()
                    JarvisUi.toast(this, "Voice: " + picked.name)
                }
            }
            SettingsCatalog.PITCH -> {
                val next = when {
                    AppSettings.voicePitch(this) < 0.95f -> 1.0f
                    AppSettings.voicePitch(this) < 1.05f -> 1.15f
                    else -> 0.85f
                }
                AppSettings.setVoicePitch(this, next)
                applyVoice()
            }
            SettingsCatalog.PERSONALITY ->
                AppSettings.setPersonalityIndex(this, (AppSettings.personalityIndex(this) + 1) % Personality.COUNT)
            SettingsCatalog.AI_FALLBACK -> {
                val current = AiModelStore.fallback(this)
                val next = when {
                    current == AiModelPolicy.AUTO_PROVIDER -> 0
                    current + 1 >= AiProviders.COUNT -> AiModelPolicy.AUTO_PROVIDER
                    else -> current + 1
                }
                AiModelStore.setFallback(this, next)
                JarvisUi.toast(this,
                    if (next == AiModelPolicy.AUTO_PROVIDER) "Fallback OFF."
                    else "Fallback: " + AiProviders.name(next) + " (key honi chahiye)."
                )
            }
        }
    }

    // ------------------------------------------------------- action mapping

    private fun handleAction(id: String) {
        when (id) {
            SettingsCatalog.WIDGETS -> startActivity(Intent(this, DashboardActivity::class.java))
            SettingsCatalog.VOICE_CUSTOM -> chooseCustomVoice()
            SettingsCatalog.VOICE_PREVIEW -> previewVoice()
            SettingsCatalog.FEEDBACK_CLEAR -> confirm(
                "Feedback data clear karna hai?",
                "Sabhi 👍 / 👎 ratings delete ho jayengi. API keys aur memory safe rahenge."
            ) {
                FeedbackStore.clear(this)
                renderList()
                JarvisUi.toast(this, "Feedback data clear ho gaya.")
            }
            SettingsCatalog.RESET_LEARNING -> confirm(
                "Learning reset karna hai?",
                "Personality default par chali jayegi aur feedback data hat jayega. API keys aur safety consent nahi chhuenge."
            ) {
                AppSettings.resetLearning(this)
                renderList()
                JarvisUi.toast(this, "Learning data reset ho gaya.")
            }
            SettingsCatalog.AI_TEST -> startActivity(Intent(this, MainActivity::class.java))
            SettingsCatalog.AI_TASKS -> startActivity(Intent(this, AiSettingsActivity::class.java))
            SettingsCatalog.GMAIL_SETUP -> startActivity(Intent(this, GmailActivity::class.java))
            SettingsCatalog.GMAIL_SYNC -> syncGmail()
            SettingsCatalog.GMAIL_DISCONNECT -> confirm(
                "Gmail disconnect karna hai?",
                "Access token aur cached subject list phone se delete ho jayenge. Client ID reh " +
                    "jayega, taaki dobara connect aasaan ho."
            ) {
                GmailAuth.disconnect(this)
                renderList()
                JarvisUi.toast(this, "Gmail disconnect ho gaya.")
            }
            SettingsCatalog.AI_USAGE_RESET -> confirm(
                "Usage counters reset karna hai?",
                "Sirf local request/token/cost counters zero honge. API keys, model settings aur " +
                    "provider ka actual bill nahi badlega."
            ) {
                AiModelStore.resetUsage(this)
                renderList()
                JarvisUi.toast(this, "Usage counters reset ho gaye.")
            }
            SettingsCatalog.APP_LOCK -> setupAppLock()
            SettingsCatalog.LOCK_NOW -> {
                AppLockManager.lockNow(this)
                VoiceAuthStore.clearSession(this)
                if (!AppLockManager.hasPin(this)) {
                    JarvisUi.toast(this, "PIN set nahi hai — pehle App lock se PIN banao.")
                } else {
                    startActivity(Intent(this, LockActivity::class.java))
                }
            }
            SettingsCatalog.PERMISSIONS -> startActivity(Intent(this, PermissionManagerActivity::class.java))
            SettingsCatalog.APP_CONTROL -> startActivity(Intent(this, AppControlActivity::class.java))
            SettingsCatalog.LOG_EXPORT -> exportActivityLog()
            SettingsCatalog.CLEAR_DATA -> confirm(
                "Data delete karna hai?",
                "Local memory facts, chat history aur feedback ratings delete ho jayenge. " +
                    "API keys, reminders aur vault safe rahenge."
            ) {
                LongTermMemory.clear(this)
                FeedbackStore.clear(this)
                try {
                    securePrefs().edit().remove("chat_history").apply()
                } catch (_: Exception) {
                    // Nothing to delete.
                }
                SafetyCenter.record(this, "USER_DATA_CLEARED")
                renderList()
                JarvisUi.toast(this, "Memory, chat history aur feedback delete ho gaya.")
            }
            SettingsCatalog.ACTIVITY_LOG -> {
                val lines = SafetyCenter.activityLog(this)
                JarvisUi.dialog(
                    this, "Jarvis Activity Log",
                    if (lines.isEmpty()) "Abhi koi activity record nahi hai."
                    else lines.takeLast(40).joinToString("\n")
                )
            }
            SettingsCatalog.SETTINGS_SUMMARY ->
                JarvisUi.dialog(this, "My settings", AppSettings.summary(this))
            SettingsCatalog.BACKUP_EXPORT -> exportBackup()
            SettingsCatalog.BACKUP_IMPORT -> importBackup()
            SettingsCatalog.RESET_ALL -> confirm(
                "Sab settings default par le jaane hain?",
                "Theme, voice, personality, widgets aur module toggles reset honge. API keys, chat history, " +
                    "memory, reminders aur feedback data safe rahenge."
            ) {
                val defaults = SettingsBackup.defaults()
                val applied = SettingsBridge.writeValues(this, defaults)
                AppSettings.resetDashboardLayout(this)
                renderList()
                JarvisUi.toast(this, applied.toString() + " settings default par reset ho gayi.")
            }
        }
    }

    private fun infoText(id: String): String = when (id) {
        SettingsCatalog.GMAIL_STATUS -> {
            val snapshot = GmailAuth.snapshot(this)
            val lines = listOf(
                "Client ID saved: " + if (snapshot.clientIdSaved) "haan" else "nahi",
                "Connected: " + if (snapshot.connected) "haan" else "nahi",
                "Account: " + snapshot.account.ifBlank { "—" },
                "Unread: " + snapshot.unread,
                "Last sync: " + if (snapshot.syncedAt == 0L) "kabhi nahi" else "haan",
                "Scope: sirf inbox padhna + compose/send"
            )
            lines.joinToString("\n") + "\n\n" + GmailPolicy.describe()
        }
        SettingsCatalog.AI_USAGE -> {
            val lines = (0 until AiTaskPolicy.COUNT).map { task ->
                AiTaskPolicy.label(task) + ": " + AiUsage.format(AiModelStore.usage(this, task))
            } + "TOTAL: " + AiUsage.format(AiModelStore.totalUsage(this))
            lines.joinToString("\n") + "\n\n" + AiUsage.describe()
        }
        SettingsCatalog.AI_STATUS -> {
            val provider = AiProviders.selected(this)
            "Provider: " + AiProviders.name(provider) +
                "\nModel: " + AiProviders.model(this, provider) +
                "\nAPI key saved: " + if (AiProviders.hasKey(this, provider)) "haan" else "nahi" +
                "\nCloud AI consent: " + if (SafetyCenter.isCloudAiAllowed(this)) "ON" else "OFF" +
                "\nKill switch: " + if (SafetyCenter.isKillSwitchActive(this)) "ACTIVE" else "ready" +
                "\n\nKey, model aur consent main screen par manage hote hain (safety ke liye)."
        }
        SettingsCatalog.ABOUT_TEXT ->
            "Jarvis — local-first personal AI assistant.\n" +
                "UI: Canvas neon panels, radar sweep aur press-depth buttons (2D vector + depth shading, " +
                "koi 3D engine nahi).\n" +
                "AI: offline commands + optional cloud AI, dono par approval gate, prompt-injection shield " +
                "aur kill switch.\n" +
                "Data: encrypted local storage. Cloud AI sirf aapke consent par, backup mein secrets nahi."
        else -> ""
    }

    // -------------------------------------------------------------- security

    private fun securePrefs() = EncryptedSharedPreferences.create(
        this,
        "jarvis_secure",
        MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private fun setupAppLock() {
        val context = this
        val field = JarvisUi.field(context, "Naya PIN (4-8 digit)").apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            maxLines = 1
        }
        AlertDialog.Builder(context)
            .setTitle("App lock PIN")
            .setMessage(AppLockPolicy.describe())
            .setView(field)
            .setPositiveButton("SET PIN") { _, _ ->
                val pin = field.text?.toString().orEmpty()
                if (!AppLockManager.setPin(context, pin)) {
                    JarvisUi.toast(context, "PIN 4-8 digits ka hona chahiye.")
                } else {
                    JarvisUi.toast(context, "App lock on ho gaya. Agli baar PIN maangega.")
                    renderList()
                }
            }
            .setNeutralButton("REMOVE LOCK") { _, _ ->
                AppLockManager.disable(context)
                JarvisUi.toast(context, "App lock hata diya.")
                renderList()
            }
            .setNegativeButton("CANCEL", null)
            .showJarvis3D()
    }

    private fun setVoicePassphrase() {
        val context = this
        val field = JarvisUi.field(context, "Secret passphrase (3-12 shabd)", multiline = false)
        AlertDialog.Builder(context)
            .setTitle("Voice authentication")
            .setMessage(VoiceAuthPolicy.describe())
            .setView(field)
            .setPositiveButton("SET") { _, _ ->
                val phrase = field.text?.toString().orEmpty()
                if (!VoiceAuthStore.setPhrase(context, phrase)) {
                    JarvisUi.toast(context, "Passphrase 3-12 shabd ka hona chahiye (8+ characters).")
                } else {
                    JarvisUi.toast(context, "Voice authentication on. Sensitive action se pehle passphrase bolo.")
                }
                renderList()
            }
            .setNegativeButton("CANCEL", null)
            .showJarvis3D()
    }

    private fun exportActivityLog() {
        val context = this
        val log = SafetyCenter.activityLog(context)
        val text = if (log.isEmpty()) "Abhi koi activity record nahi hai." else log.joinToString("\n")
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Jarvis activity log", text))
        JarvisUi.dialog(context, "Activity log copied", text.take(3000))
    }

    // ---------------------------------------------------------------- backup

    private fun exportBackup() {
        val context = this
        val json = SettingsBackup.export(SettingsBridge.readValues(context))
        val view = JarvisUi.field(context, "Backup JSON", multiline = true).apply {
            setText(json)
            setTextIsSelectable(true)
        }
        AlertDialog.Builder(context)
            .setTitle("Settings backup")
            .setView(ScrollView(context).apply { addView(view) })
            .setPositiveButton("COPY") { _, _ ->
                val clipboard = getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("Jarvis settings backup", json))
                JarvisUi.toast(context, "Backup clipboard mein copy ho gaya.")
            }
            .setNegativeButton("CLOSE", null)
            .showJarvis3D()
    }

    private fun importBackup() {
        val context = this
        val field = JarvisUi.field(context, "Backup JSON yahan paste karo", multiline = true)
        AlertDialog.Builder(context)
            .setTitle("Settings import")
            .setView(ScrollView(context).apply { addView(field) })
            .setPositiveButton("IMPORT") { _, _ ->
                val result = SettingsBackup.parse(field.text?.toString().orEmpty())
                if (!result.ok) {
                    JarvisUi.toast(context, result.error ?: "Backup valid nahi hai.")
                    return@setPositiveButton
                }
                val written = SettingsBridge.writeValues(context, result.values)
                JarvisUi.applyTheme(AppSettings.isDarkTheme(context))
                renderList()
                JarvisUi.toast(context, written.toString() + " settings apply hui. " + SettingsBackup.describe(result))
            }
            .setNegativeButton("CANCEL", null)
            .showJarvis3D()
    }

    private fun confirm(title: String, message: String, onConfirm: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("HAAN") { _, _ -> onConfirm() }
            .setNegativeButton("NAHI", null)
            .showJarvis3D()
    }

    // ----------------------------------------------------------------- voice

    private fun localePrefix(): String =
        if (AppSettings.languageMode(this) == LanguagePolicy.indexOf(LanguagePolicy.Mode.ENGLISH)) "en" else "hi"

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

    private fun voiceStatusText(): String {
        val gender = VoicePicker.Gender.entries[AppSettings.voiceGender(this)].label
        val saved = AppSettings.voiceName(this)
        return "Language: " + LanguagePolicy.fromIndex(AppSettings.languageMode(this)).label +
            " • Preference: " + gender +
            " • Selected: " + saved.ifBlank { "auto" } +
            " • Device voices: " + voiceInfos().size +
            "\nGender naam se andaza lagta hai (Android gender field nahi deta); custom list se exact voice chuno."
    }

    private fun chooseCustomVoice() {
        val voices = VoicePicker.list(voiceInfos(), localePrefix())
        if (voices.isEmpty()) {
            JarvisUi.toast(this, "TTS engine se voice list nahi mili. Phone settings mein voice data install karo.")
            return
        }
        val labels = voices.map { VoicePicker.label(it) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Voice chuno (" + voices.size + ")")
            .setItems(labels) { _, index ->
                val picked = voices.getOrNull(index) ?: return@setItems
                AppSettings.setVoiceName(this, picked.name)
                applyVoice()
                renderList()
                previewVoice()
            }
            .setNegativeButton("CANCEL", null)
            .showJarvis3D()
    }

    private fun applyVoice() {
        val engine = tts ?: return
        if (!ttsReady) return
        val mode = LanguagePolicy.fromIndex(AppSettings.languageMode(this))
        val language = if (mode == LanguagePolicy.Mode.ENGLISH) Locale("en", "IN") else Locale("hi", "IN")
        val result = engine.setLanguage(language)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
        VoicePicker.resolve(
            voiceInfos(), AppSettings.voiceName(this),
            VoicePicker.Gender.entries[AppSettings.voiceGender(this)], localePrefix()
        )?.let { voice ->
            try {
                engine.voices.firstOrNull { it.name.equals(voice.name, ignoreCase = true) }
                    ?.let { engine.setVoice(it) }
            } catch (_: Exception) {
                // Some engines reject setVoice while loading; the language default still works.
            }
        }
        engine.setPitch(AppSettings.voicePitch(this))
    }

    private fun previewVoice() {
        val engine = tts
        if (engine == null || !ttsReady) {
            JarvisUi.toast(this, "Speech engine abhi ready nahi hai, ek second baad try karo.")
            return
        }
        applyVoice()
        val sample = "Namaste Boss. Main Jarvis hoon. Aapki voice setting test ho rahi hai."
        val parts = LanguagePolicy.script(sample, LanguagePolicy.fromIndex(AppSettings.languageMode(this)))
        var first = true
        parts.forEach { part ->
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

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            applyVoice()
            if (::listBox.isInitialized) renderList()
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
    /** Manual inbox sync from Settings; network work stays off the UI thread. */
    private fun syncGmail() {
        if (!GmailAuth.isConnected(this)) {
            JarvisUi.toast(this, "Pehle Gmail connect karo (Settings → Gmail connect).")
            return
        }
        JarvisUi.toast(this, "Inbox sync ho rahi hai…")
        Thread {
            try {
                GmailClient.sync(this)
                runOnUiThread {
                    renderList()
                    JarvisUi.toast(this, "Inbox sync ho gaya.")
                }
            } catch (error: Exception) {
                runOnUiThread { JarvisUi.toast(this, error.message ?: "Sync fail ho gaya.") }
            }
        }.start()
    }
}
