package com.jarvis

/**
 * Turns local thumbs-up/down feedback into a small, transparent preference hint.
 *
 * This is deliberately simple statistics, not model training: it only reports what the user
 * rated helpful and never changes safety behaviour.
 */
object FeedbackPolicy {
    const val MAX_EVENTS = 200
    const val MIN_EVENTS_FOR_HINT = 5
    const val MIN_EVENTS_PER_STYLE = 3

    data class Event(
        val at: Long,
        val helpful: Boolean,
        val style: Int,
        val provider: Int,
        val tag: String
    )

    data class Summary(
        val total: Int,
        val helpful: Int,
        val helpfulPercent: Int,
        val bestStyle: Int?,
        val bestStylePercent: Int,
        val weakestStyle: Int?,
        val note: String
    )

    fun normalizeStyle(style: Int): Int = style.coerceIn(0, 2)

    fun normalize(event: Event): Event = event.copy(
        style = normalizeStyle(event.style),
        provider = AiProviders.normalize(event.provider),
        tag = event.tag.lowercase().take(20)
    )

    /** Adds an event and keeps only the newest [MAX_EVENTS]. */
    fun add(events: List<Event>, event: Event): List<Event> =
        (events + normalize(event)).takeLast(MAX_EVENTS)

    fun trim(events: List<Event>): List<Event> = events.takeLast(MAX_EVENTS)

    /** Coarse topic tag; used only for local statistics, never sent anywhere. */
    fun tagFor(question: String): String {
        val text = question.lowercase()
        return when {
            listOf("paisa", "paise", "budget", "emi", "loan", "invest", "sip", "kharch",
                "money", "salary", "tax", "bachat").any { text.contains(it) } -> "money"
            listOf("exam", "padhai", "study", "course", "college", "syllabus", "notes",
                "seekh", "learn").any { text.contains(it) } -> "study"
            listOf("health", "doctor", "dard", "exercise", "diet", "neend", "bimari",
                "workout", "protein").any { text.contains(it) } -> "health"
            listOf("code", "app", "error", "phone", "laptop", "android", "python",
                "java", "bug", "software").any { text.contains(it) } -> "tech"
            listOf("travel", "trip", "train", "flight", "hotel", "ghumna").any { text.contains(it) } -> "travel"
            else -> "general"
        }
    }

    fun summarize(events: List<Event>): Summary {
        val clean = trim(events).map(::normalize)
        if (clean.isEmpty()) {
            return Summary(0, 0, 0, null, 0, null, "Abhi koi feedback record nahi hai.")
        }
        val helpful = clean.count { it.helpful }
        val percent = (helpful * 100) / clean.size
        val perStyle = (0..2).map { style ->
            val forStyle = clean.filter { it.style == style }
            val styleHelpful = forStyle.count { it.helpful }
            style to (forStyle.size to if (forStyle.isEmpty()) 0 else (styleHelpful * 100) / forStyle.size)
        }
        val eligible = perStyle.filter { it.second.first >= MIN_EVENTS_PER_STYLE }
        val best = eligible.maxByOrNull { it.second.second }
        val weakest = eligible.minByOrNull { it.second.second }
        val bestStyle = best?.takeIf { it.second.second >= 60 }?.first
        val weakestStyle = weakest?.takeIf { it.second.second <= 40 && it.second.second < percent }?.first
        val note = when {
            bestStyle != null -> Personality.styleName(bestStyle) +
                " style ke jawab sabse zyada helpful lage (" + best!!.second.second + "%)."
            weakestStyle != null -> Personality.styleName(weakestStyle) +
                " style ke jawab kam helpful lage (" + weakest!!.second.second + "%)."
            clean.size < MIN_EVENTS_FOR_HINT ->
                "Thoda aur feedback do (" + (MIN_EVENTS_FOR_HINT - clean.size) + " aur) taaki pattern dikhe."
            else -> "Abhi koi clear pattern nahi hai."
        }
        return Summary(
            total = clean.size,
            helpful = helpful,
            helpfulPercent = percent,
            bestStyle = bestStyle,
            bestStylePercent = best?.second?.second ?: 0,
            weakestStyle = weakestStyle,
            note = note
        )
    }

    /**
     * Returns a short preference sentence for the system prompt, or null when there is not
     * enough evidence. Only the aggregate is used; individual questions are never included.
     */
    fun preferenceLine(events: List<Event>): String? {
        val clean = trim(events).map(::normalize).takeLast(50)
        if (clean.size < MIN_EVENTS_FOR_HINT) return null
        val summary = summarize(clean)
        val best = summary.bestStyle
        val weakest = summary.weakestStyle
        return when {
            best != null -> "User feedback (local ratings): " + Personality.styleName(best) +
                " style ke jawab zyada helpful lage. Default wahi style rakho, lekin user ki " +
                "request ko priority do."
            weakest != null -> "User feedback (local ratings): " + Personality.styleName(weakest) +
                " style ke jawab kam helpful lage. Us style ko tabhi use karo jab user maange."
            else -> null
        }
    }
}
