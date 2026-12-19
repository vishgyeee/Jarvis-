package com.jarvis

/**
 * Dashboard widget model: which widgets exist, their order and which ones are hidden.
 *
 * The layout is plain data so it can be saved in settings, changed by voice and unit-tested
 * without an Activity.
 */
object DashboardWidgets {
    enum class Widget(val id: String, val label: String, val section: String) {
        TASKS("tasks", "Aaj ke tasks / reminders", "tasks"),
        CALENDAR("calendar", "Calendar (aaj)", "calendar"),
        EMAIL("email", "Email / Gmail", "email"),
        WEATHER("weather", "Weather", "weather"),
        SYSTEM("system", "System status", "system"),
        JARVIS("jarvis", "Jarvis live status", "jarvis"),
        VOICE("voice", "Voice & language", "voice"),
        ACTIONS("actions", "Quick actions", "actions"),
        FEEDBACK("feedback", "Feedback learning", "feedback"),
        ACTIVITY("activity", "Recent activity", "activity")
    }

    val DEFAULT_ORDER: List<Widget> = listOf(
        Widget.TASKS, Widget.CALENDAR, Widget.EMAIL, Widget.WEATHER, Widget.SYSTEM,
        Widget.JARVIS, Widget.VOICE, Widget.ACTIONS, Widget.FEEDBACK, Widget.ACTIVITY
    )

    fun defaultOrder(): List<Widget> = DEFAULT_ORDER

    fun fromId(id: String?): Widget? =
        Widget.entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }

    fun fromSection(section: String?): Widget? =
        Widget.entries.firstOrNull { it.section.equals(section?.trim(), ignoreCase = true) }

    /** Parses a saved order, dropping unknown/duplicate ids and appending anything missing. */
    fun parseOrder(csv: String?): List<Widget> {
        val parsed = csv.orEmpty().split(",")
            .mapNotNull { fromId(it) }
            .distinct()
        val result = parsed.toMutableList()
        DEFAULT_ORDER.forEach { if (it !in result) result.add(it) }
        return result
    }

    fun serializeOrder(order: List<Widget>): String =
        order.distinct().joinToString(",") { it.id }

    fun parseHidden(csv: String?): Set<Widget> =
        csv.orEmpty().split(",").mapNotNull { fromId(it) }.toSet()

    fun serializeHidden(hidden: Set<Widget>): String =
        hidden.joinToString(",") { it.id }

    /** Adds or removes a widget from the hidden set (never hides every widget). */
    fun setVisible(widget: Widget, visible: Boolean, hidden: Set<Widget>, order: List<Widget>): Set<Widget> {
        val next = if (visible) hidden - widget else hidden + widget
        val visibleCount = order.count { it !in next }
        return if (visibleCount == 0) hidden else next
    }

    fun visibleInOrder(order: List<Widget>, hidden: Set<Widget>): List<Widget> =
        order.distinct().filter { it !in hidden }

    /** Moves a widget one slot up or down, keeping the rest of the order intact. */
    fun move(order: List<Widget>, widget: Widget, up: Boolean): List<Widget> {
        val current = order.distinct().toMutableList()
        val index = current.indexOf(widget)
        if (index < 0) return current
        val target = if (up) index - 1 else index + 1
        if (target < 0 || target >= current.size) return current
        val item = current.removeAt(index)
        current.add(target, item)
        return current
    }

    fun isHidden(widget: Widget, hidden: Set<Widget>): Boolean = widget in hidden
}
