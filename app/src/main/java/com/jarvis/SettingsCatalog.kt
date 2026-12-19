package com.jarvis

/**
 * The searchable settings catalogue.
 *
 * Every row of the central Settings screen is described here as plain data, which keeps the
 * screen itself thin and makes search unit-testable. Values are read/written by the Activity
 * through [SettingsBridge]; this file never touches Android.
 */
object SettingsCatalog {
    enum class Section(val id: String, val title: String, val keywords: List<String>) {
        DASHBOARD("dashboard", "DASHBOARD & SCREENS", listOf("dashboard", "widget", "theme", "screen", "module")),
        VOICE("voice", "VOICE & LANGUAGE", listOf("voice", "bolo", "language", "hindi", "english", "hinglish", "tts", "pitch")),
        CONVERSATION("conversation", "CONVERSATION & TONE", listOf("personality", "tone", "emotion", "context", "memory")),
        LEARNING("learning", "LEARNING", listOf("feedback", "learning", "ratings", "thumbs", "reset")),
        SECURITY("security", "SECURITY", listOf("lock", "pin", "voice auth", "permission", "app control", "security")),
        GMAIL("gmail", "GMAIL", listOf("gmail", "email", "inbox", "mail", "google", "oauth")),
        AI("ai", "AI MODEL", listOf(
            "ai", "model", "provider", "claude", "gemini", "openrouter", "api",
            "task", "temperature", "tokens", "cost", "usage", "fallback"
        )),
        PRIVACY("privacy", "PRIVACY & BACKUP", listOf("privacy", "backup", "export", "import", "log", "data", "reset")),
        ABOUT("about", "ABOUT", listOf("about", "version", "help", "info"))
    }

    enum class Kind { TOGGLE, CYCLE, ACTION, INFO }

    data class Entry(
        val id: String,
        val section: Section,
        val title: String,
        val summary: String = "",
        val kind: Kind = Kind.TOGGLE,
        val keywords: List<String> = emptyList()
    )

    // Stable ids used by SettingsActivity; kept as constants so typos fail fast in tests.
    const val THEME = "theme"
    const val GREETING = "greeting"
    const val ANIMATIONS = "animations"
    const val WIDGETS = "widgets"
    const val MODULE_ANALYSIS = "module_analysis"
    const val MODULE_SIMULATION = "module_simulation"
    const val MODULE_ENGINEERING = "module_engineering"
    const val MODULE_TOOLS = "module_advanced_tools"

    const val LANGUAGE = "language"
    const val VOICE_GENDER = "voice_gender"
    const val VOICE_CUSTOM = "voice_custom"
    const val VOICE_PREVIEW = "voice_preview"
    const val PITCH = "pitch"
    const val TTS = "tts"
    const val BATTERY_SAVER = "battery_saver"

    const val PERSONALITY = "personality"
    const val CONTEXT = "conversation_context"
    const val EMOTION = "emotion"

    const val FEEDBACK = "feedback"
    const val FEEDBACK_CLEAR = "feedback_clear"
    const val RESET_LEARNING = "reset_learning"

    const val AI_STATUS = "ai_status"
    const val AI_TEST = "ai_test"
    const val GMAIL_SETUP = "gmail_setup"
    const val GMAIL_STATUS = "gmail_status"
    const val GMAIL_SYNC = "gmail_sync"
    const val GMAIL_DISCONNECT = "gmail_disconnect"

    const val AI_TASKS = "ai_tasks"
    const val AI_FALLBACK = "ai_fallback"
    const val AI_USAGE = "ai_usage"
    const val AI_USAGE_RESET = "ai_usage_reset"

    const val APP_LOCK = "app_lock"
    const val LOCK_NOW = "lock_now"
    const val VOICE_AUTH = "voice_auth"
    const val PERMISSIONS = "permissions"
    const val APP_CONTROL = "app_control"
    const val LOG_EXPORT = "log_export"
    const val CLEAR_DATA = "clear_data"

    const val ACTIVITY_LOG = "activity_log"
    const val SETTINGS_SUMMARY = "settings_summary"
    const val BACKUP_EXPORT = "backup_export"
    const val BACKUP_IMPORT = "backup_import"
    const val RESET_ALL = "reset_all"

    const val ABOUT_TEXT = "about_text"

    val entries: List<Entry> = listOf(
        Entry(THEME, Section.DASHBOARD, "Theme (dark / light)", "Dashboard aur naye screens ka look"),
        Entry(GREETING, Section.DASHBOARD, "Proactive greeting", "Dashboard par time-based greeting"),
        Entry(ANIMATIONS, Section.DASHBOARD, "Animations (radar, 3D pulse)", "Battery bachane ke liye off kar sakte ho"),
        Entry(WIDGETS, Section.DASHBOARD, "Dashboard widgets", "Widget on/off aur order", Kind.ACTION),
        Entry(MODULE_ANALYSIS, Section.DASHBOARD, "Analysis & predictions module", "Dashboard se hide/show"),
        Entry(MODULE_SIMULATION, Section.DASHBOARD, "Simulation module", "Savings, EMI, trajectory"),
        Entry(MODULE_ENGINEERING, Section.DASHBOARD, "Engineering module", "Ohm, gears, RC, units"),
        Entry(MODULE_TOOLS, Section.DASHBOARD, "All tools module", "Advanced tools screen"),

        Entry(LANGUAGE, Section.VOICE, "Language (Hindi / English / Hinglish)", "Recognition + reply language"),
        Entry(VOICE_GENDER, Section.VOICE, "Voice preference (male / female)", "Naam se andaza, custom override"),
        Entry(VOICE_CUSTOM, Section.VOICE, "Custom voice", "Installed voices ki list", Kind.ACTION),
        Entry(PITCH, Section.VOICE, "Pitch", "Awaaz ki motai"),
        Entry(TTS, Section.VOICE, "Speak answers aloud", "Text-to-speech on/off"),
        Entry(VOICE_PREVIEW, Section.VOICE, "Preview voice", "Sample sun kar dekho", Kind.ACTION),
        Entry(BATTERY_SAVER, Section.VOICE, "Low battery listening saver", "20% par dheema, 10% par band"),

        Entry(PERSONALITY, Section.CONVERSATION, "Personality", "Professional / Friendly / Witty / Mentor"),
        Entry(CONTEXT, Section.CONVERSATION, "Follow-up context", "\"aur batao\" jaise sawaal"),
        Entry(EMOTION, Section.CONVERSATION, "Emotion-aware tone", "Sirf text se andaza"),

        Entry(FEEDBACK, Section.LEARNING, "Feedback learning", "👍 / 👎 ratings se style hint"),
        Entry(FEEDBACK_CLEAR, Section.LEARNING, "Clear feedback data", "Sabhi ratings hatao", Kind.ACTION),
        Entry(RESET_LEARNING, Section.LEARNING, "Reset learning (personality + feedback)", "API keys chhue bina", Kind.ACTION),

        Entry(AI_STATUS, Section.AI, "Provider & model", "Selected provider, model, key status", Kind.INFO),
        Entry(AI_TEST, Section.AI, "AI connection test / key manage", "Main screen par", Kind.ACTION),
        Entry(AI_TASKS, Section.AI, "Per-task model settings", "Chat, analysis, engineering, simulation, research", Kind.ACTION),
        Entry(AI_FALLBACK, Section.AI, "Fallback provider", "Primary fail ho to doosra provider", Kind.CYCLE),
        Entry(AI_USAGE, Section.AI, "Token usage & cost (local)", "Estimate — provider ke response se", Kind.INFO),
        Entry(AI_USAGE_RESET, Section.AI, "Reset usage counters", "Sirf local counters", Kind.ACTION),

        Entry(APP_LOCK, Section.SECURITY, "App lock (PIN)", "4-8 digit PIN, salted hash", Kind.ACTION),
        Entry(LOCK_NOW, Section.SECURITY, "Lock Jarvis now", "Turant lock karo", Kind.ACTION),
        Entry(VOICE_AUTH, Section.SECURITY, "Voice authentication", "Sensitive actions ke liye passphrase", Kind.TOGGLE),
        Entry(PERMISSIONS, Section.SECURITY, "Permission manager", "Mic, contacts, calendar, accessibility, overlay", Kind.ACTION),
        Entry(APP_CONTROL, Section.SECURITY, "Per-app control list", "Kaun sa app Jarvis chala sakta hai", Kind.ACTION),

        Entry(GMAIL_SETUP, Section.GMAIL, "Gmail connect (client ID + OAuth)", "Aapka apna Google Cloud project", Kind.ACTION),
        Entry(GMAIL_STATUS, Section.GMAIL, "Gmail status", "Account, unread, last sync", Kind.INFO),
        Entry(GMAIL_SYNC, Section.GMAIL, "Sync inbox now", "Unread count + latest subjects", Kind.ACTION),
        Entry(GMAIL_DISCONNECT, Section.GMAIL, "Disconnect Gmail", "Tokens phone se delete", Kind.ACTION),

        Entry(ACTIVITY_LOG, Section.PRIVACY, "Activity log", "Local event labels", Kind.ACTION),
        Entry(LOG_EXPORT, Section.PRIVACY, "Export activity log", "Clipboard mein copy karo", Kind.ACTION),
        Entry(CLEAR_DATA, Section.PRIVACY, "Clear data (memory + history + feedback)", "Delete karo, keys safe", Kind.ACTION),
        Entry(SETTINGS_SUMMARY, Section.PRIVACY, "My settings summary", "Export ke liye text", Kind.ACTION),
        Entry(BACKUP_EXPORT, Section.PRIVACY, "Export settings backup", "JSON — API keys kabhi nahi", Kind.ACTION),
        Entry(BACKUP_IMPORT, Section.PRIVACY, "Import settings backup", "Paste JSON aur apply karo", Kind.ACTION),
        Entry(RESET_ALL, Section.PRIVACY, "Reset to defaults", "Sirf settings, keys aur data safe", Kind.ACTION),

        Entry(ABOUT_TEXT, Section.ABOUT, "About Jarvis", "Local-first, limits, 3D note", Kind.INFO)
    )

    fun entry(id: String): Entry? = entries.firstOrNull { it.id == id }

    /** All entries whose title/summary/keywords contain every query token. */
    fun search(query: String): List<Entry> {
        val tokens = query.lowercase().trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return entries
        return entries.filter { entry ->
            val haystack = (entry.title + " " + entry.summary + " " +
                entry.section.title + " " + entry.section.keywords.joinToString(" ") + " " +
                entry.keywords.joinToString(" ")).lowercase()
            tokens.all { haystack.contains(it) }
        }
    }

    /** Search results grouped by section, in catalogue order. */
    fun groupedSearch(query: String): List<Pair<Section, List<Entry>>> {
        val found = search(query)
        return Section.entries.mapNotNull { section ->
            val rows = found.filter { it.section == section }
            if (rows.isEmpty()) null else section to rows
        }
    }
}
