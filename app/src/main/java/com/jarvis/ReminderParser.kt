package com.jarvis

import java.util.Locale

/** Parses reminder requests such as "10 minute baad pani peene yaad dilana". Pure and unit-tested. */
object ReminderParser {
    enum class Kind { SECOND, MINUTE, HOUR }

    sealed class Outcome {
        object NeedsDuration : Outcome()
        object OutOfRange : Outcome()
        data class Ok(
            val amount: Long,
            val kind: Kind,
            val delayMillis: Long,
            val message: String
        ) : Outcome()
    }

    const val MAX_DELAY_MILLIS = 7L * 24L * 60L * 60L * 1000L
    const val DEFAULT_MESSAGE = "Aapka Jarvis reminder"

    private const val UNITS = "seconds?|secs?|minutes?|mins?|hours?|ghanta"
    private val prefixForm = Regex("\\b(?:in|after)\\s+(\\d+)\\s*($UNITS)\\b")
    private val suffixForm =
        Regex("\\b(\\d+)\\s*($UNITS)\\s+(?:ke\\s+)?(?:baad|bad|later|mein|me)\\b")
    private val noise = Regex(
        "\\b(?:remind me|remind|reminder|yaad dilana|yaad dila do|yaad dila dena|yaad dilao|mujhe|meko)\\b"
    )
    private val spaces = Regex("\\s+")
    private val connectors = setOf("to", "ko", "ki", "ke liye", "baad", "bad", "mein", "me", "later")
    private val devanagariBaad = wholeWord("बाद")
    private val devanagariMein = wholeWord("में")

    private fun wholeWord(word: String) =
        Regex("(?<![\\p{L}\\p{M}])" + Regex.escape(word) + "(?![\\p{L}\\p{M}])")

    fun parse(text: String): Outcome {
        val value = text.lowercase(Locale.ROOT)
            .replace(devanagariBaad, "baad")
            .replace(devanagariMein, "mein")
            .replace(spaces, " ")
            .trim()
        val match = prefixForm.find(value) ?: suffixForm.find(value)
            ?: return Outcome.NeedsDuration
        val amount = match.groupValues[1].toLongOrNull() ?: return Outcome.OutOfRange
        val unit = match.groupValues[2]
        val kind = when {
            unit.startsWith("hour") || unit == "ghanta" -> Kind.HOUR
            unit.startsWith("sec") -> Kind.SECOND
            else -> Kind.MINUTE
        }
        val unitMillis = when (kind) {
            Kind.HOUR -> 3_600_000L
            Kind.MINUTE -> 60_000L
            Kind.SECOND -> 1_000L
        }
        if (amount <= 0L || amount > MAX_DELAY_MILLIS / unitMillis) return Outcome.OutOfRange
        val before = value.substring(0, match.range.first)
        val after = value.substring(match.range.last + 1)
        val message = cleanMessage(after).ifBlank { cleanMessage(before) }
            .ifBlank { DEFAULT_MESSAGE }
        return Outcome.Ok(amount, kind, amount * unitMillis, message.take(200))
    }

    private fun cleanMessage(raw: String): String {
        var s = raw.replace(noise, " ").replace(spaces, " ").trim()
        s = s.replace(Regex("^(?:(?:to|ki|ke liye)\\s+)+"), "")
        s = s.replace(Regex("(?:\\s+(?:to|ko|ki|ke liye|baad|bad|mein|me))+$"), "")
        s = s.trim()
        return if (s in connectors) "" else s
    }
}
