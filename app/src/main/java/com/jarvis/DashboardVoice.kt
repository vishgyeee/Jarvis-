package com.jarvis

/**
 * Maps a spoken/typed sentence to a dashboard action. Pure logic: the caller opens the screen,
 * speaks the reply and records the safety-log entry.
 */
object DashboardVoice {
    enum class Action(val section: String?) {
        OPEN_DASHBOARD("dashboard"),
        OPEN_TASKS("tasks"),
        OPEN_CALENDAR("calendar"),
        OPEN_EMAIL("email"),
        OPEN_WEATHER("weather"),
        OPEN_SYSTEM("system"),
        OPEN_ANALYSIS(null),
        OPEN_SIMULATOR(null),
        OPEN_ENGINEERING(null),
        CUSTOMIZE_WIDGETS(null),
        TOGGLE_THEME(null),
        READ_STATUS("system")
    }

    /** [toDark] is only set for TOGGLE_THEME: true = dark, false = light, null = flip current. */
    data class Match(val action: Action, val reply: String, val toDark: Boolean? = null)

    private val openVerbs = listOf(
        "kholo", "khol", "open", "dikhao", "dikha", "batao", "bata", "show",
        "खोलो", "खोल", "दिखाओ", "बताओ"
    )
    private val hindi = listOf(
        "कैलेंडर" to "calendar", "मौसम" to "weather", "ईमेल" to "email", "जीमेल" to "gmail",
        "डैशबोर्ड" to "dashboard", "सिस्टम" to "system", "स्टेटस" to "status", "टास्क" to "task",
        "रिमाइंडर" to "reminder", "थीम" to "theme", "विजेट" to "widget", "एनालिसिस" to "analysis"
    )

    fun normalize(text: String): String {
        var t = text.lowercase()
        hindi.forEach { (from, to) -> t = t.replace(from, to) }
        return t.replace(Regex("[.,!?।]"), " ").replace(Regex("\\s+"), " ").trim()
    }

    fun match(text: String): Match? {
        val t = normalize(text)
        if (t.isEmpty()) return null

        fun hasAny(vararg words: String) = words.any { t.contains(it) }
        fun hasVerb() = openVerbs.any { t.contains(it) }

        return when {
            hasAny("customize", "customise") && hasAny("dashboard", "widget", "layout") ->
                Match(Action.CUSTOMIZE_WIDGETS, "Dashboard customize khol raha hoon.")

            hasAny("dashboard", "control deck", "control panel") ->
                Match(Action.OPEN_DASHBOARD, "Dashboard khol raha hoon, Boss.")

            hasAny("widget") && (hasVerb() || hasAny("badlo", "change", "customize", "set karo")) ->
                Match(Action.CUSTOMIZE_WIDGETS, "Dashboard customize khol raha hoon. Widgets on/off aur upar-neeche kar sakte ho.")

            hasAny("theme", "dark mode", "light mode") -> {
                val toDark = when {
                    hasAny("light mode", "light theme", "ujala") -> false
                    hasAny("dark mode", "dark theme", "andhera") -> true
                    else -> null
                }
                val reply = when (toDark) {
                    true -> "Dark theme laga diya."
                    false -> "Light theme laga diya."
                    null -> "Theme badal diya."
                }
                Match(Action.TOGGLE_THEME, reply, toDark)
            }

            hasAny("analysis") && hasVerb() ->
                Match(Action.OPEN_ANALYSIS, "Analysis lab khol raha hoon.")

            hasAny("simulation", "simulator") && hasVerb() ->
                Match(Action.OPEN_SIMULATOR, "Simulation screen khol raha hoon.")

            hasAny("engineering") && hasVerb() ->
                Match(Action.OPEN_ENGINEERING, "Engineering assistant khol raha hoon.")

            hasAny("task", "reminder", "todo") &&
                (hasVerb() || hasAny("aaj", "today", "list")) ->
                Match(Action.OPEN_TASKS, "Aaj ke tasks dashboard par dikha raha hoon.")

            hasAny("calendar", "schedule", "meeting") ->
                Match(Action.OPEN_CALENDAR, "Aaj ka calendar dikha raha hoon.")

            hasAny("gmail", "inbox") ||
                (hasAny("email", "mail") && (hasVerb() || hasAny("check", "padho", "summary"))) ->
                Match(Action.OPEN_EMAIL, "Email section khol raha hoon, Boss.")

            hasAny("weather", "mausam") && (hasVerb() || hasAny("aaj", "today")) ->
                Match(Action.OPEN_WEATHER, "Weather section dikha raha hoon.")

            hasAny("status batao", "jarvis status", "system status", "phone status") ->
                Match(Action.READ_STATUS, "Status padh raha hoon.")

            hasAny("system", "storage", "network", "battery status") && hasVerb() ->
                Match(Action.OPEN_SYSTEM, "System status dikha raha hoon.")

            else -> null
        }
    }

    fun isDashboardCommand(text: String): Boolean = match(text) != null
}
