package com.jarvis

import java.util.Locale

/** Parses spoken alarm times such as "subah 7 baje", "5:30 pm" or "raat 12 baje". */
object AlarmParser {
    data class Time(val hour: Int, val minute: Int)

    private const val DEVANAGARI_DIGITS = "०१२३४५६७८९"
    private val timePattern = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|baje|बजे)?")

    private fun hasAny(text: String, vararg words: String) = words.any { text.contains(it) }

    fun parse(spoken: String): Time? {
        val text = spoken.lowercase(Locale.ROOT).map { ch ->
            val index = DEVANAGARI_DIGITS.indexOf(ch)
            if (index >= 0) '0' + index else ch
        }.joinToString("")
        // A bare number is not a time; it needs a colon or am/pm/baje.
        val match = timePattern.findAll(text)
            .firstOrNull { it.groupValues[2].isNotEmpty() || it.groupValues[3].isNotEmpty() }
            ?: return null
        var hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].ifEmpty { "0" }.toInt()
        if (hour > 23 || minute > 59) return null
        val suffix = match.groupValues[3]
        val pm = suffix == "pm" || hasAny(text, "shaam", "sham", "शाम", "evening")
        val am = suffix == "am" || hasAny(text, "subah", "सुबह", "morning")
        val night = hasAny(text, "raat", "रात", "night")
        val noon = hasAny(text, "dopahar", "दोपहर", "afternoon")
        when {
            hour > 12 -> Unit
            pm || noon -> if (hour in 1..11) hour += 12
            night -> hour = when {
                hour == 12 -> 0
                hour in 6..11 -> hour + 12
                else -> hour
            }
            am -> if (hour == 12) hour = 0
        }
        return Time(hour, minute)
    }

    fun describe(time: Time): String = "%02d:%02d".format(Locale.ROOT, time.hour, time.minute)
}
