package com.jarvis

import java.util.Locale

/** Pure, unit-tested helpers for spoken text: wake word, interruption and spoken numbers. */
object VoiceText {
    private val wakeWords = listOf(
        "jarvis", "जार्विस", "जारविस", "जर्विस", "जार्विश", "जारवीस", "जार्वीस", "जर्वीस"
    )
    private val stopPhrases = setOf("ruko", "रुको", "ruk jao", "रुक जाओ", "stop")
    private val punctuation = Regex("[.,!?।]")
    private val spaces = Regex("\\s+")
    private val openCommand = Regex("(?:jarvis )?(?:open|launch) [\\p{L}\\p{N} ]{1,40}")

    private val durationUnits = setOf(
        "second", "seconds", "sec", "secs", "minute", "minutes", "min", "mins",
        "hour", "hours", "ghanta", "ghante", "ghantey"
    )

    private val numberWords: Map<String, Int> = mapOf(
        "ek" to 1, "एक" to 1,
        "do" to 2, "दो" to 2,
        "teen" to 3, "तीन" to 3,
        "char" to 4, "chaar" to 4, "चार" to 4,
        "paanch" to 5, "panch" to 5, "पांच" to 5, "पाँच" to 5,
        "chhe" to 6, "chhah" to 6, "छह" to 6, "छः" to 6,
        "saat" to 7, "सात" to 7,
        "aath" to 8, "आठ" to 8,
        "nau" to 9, "नौ" to 9,
        "das" to 10, "दस" to 10,
        "gyarah" to 11, "ग्यारह" to 11,
        "barah" to 12, "बारह" to 12,
        "terah" to 13, "तेरह" to 13,
        "chaudah" to 14, "चौदह" to 14,
        "pandrah" to 15, "पंद्रह" to 15, "पन्द्रह" to 15,
        "solah" to 16, "सोलह" to 16,
        "satrah" to 17, "सत्रह" to 17,
        "atharah" to 18, "अठारह" to 18,
        "unnis" to 19, "उन्नीस" to 19,
        "bees" to 20, "बीस" to 20,
        "pachchis" to 25, "पच्चीस" to 25,
        "tees" to 30, "तीस" to 30,
        "chalis" to 40, "चालीस" to 40,
        "pachas" to 50, "पचास" to 50,
        "saath" to 60, "साठ" to 60
    )

    private fun clean(text: String): String =
        text.lowercase(Locale.ROOT).replace(punctuation, " ").replace(spaces, " ").trim()

    /** True for "ruko", "stop" etc., optionally prefixed by the wake word. */
    fun isStopCommand(text: String): Boolean {
        var value = clean(text)
        for (wake in wakeWords) {
            if (value.startsWith("$wake ")) {
                value = value.removePrefix("$wake ").trim()
                break
            }
        }
        return value in stopPhrases
    }

    /** Text after the first wake word (possibly empty), or null when no wake word was heard. */
    fun commandAfterWakeWord(heard: String): String? {
        val value = clean(heard)
        var bestIndex = -1
        var bestLength = 0
        for (wake in wakeWords) {
            val at = value.indexOf(wake)
            if (at >= 0 && (bestIndex < 0 || at < bestIndex)) {
                bestIndex = at
                bestLength = wake.length
            }
        }
        if (bestIndex < 0) return null
        return value.substring(bestIndex + bestLength).trim()
    }

    /** First non-empty command found in any recognition hypothesis. */
    fun firstCommand(candidates: List<String>): String? {
        for (candidate in candidates) {
            val command = commandAfterWakeWord(candidate)
            if (!command.isNullOrBlank()) return command
        }
        return null
    }

    /** "open whatsapp" / "jarvis launch chrome" style requests. */
    fun isOpenCommand(text: String): Boolean = clean(text).matches(openCommand)

    /** Rewrites number words directly before a duration unit ("paanch minute" -> "5 minute"). */
    fun normalizeDurationWords(text: String): String {
        val tokens = text.trim().split(spaces)
        if (tokens.size < 2) return text.trim()
        val out = tokens.toMutableList()
        for (i in 0 until tokens.size - 1) {
            val unit = tokens[i + 1].lowercase(Locale.ROOT)
            if (unit !in durationUnits) continue
            val number = numberWords[tokens[i].lowercase(Locale.ROOT)]
            if (number != null) out[i] = number.toString()
        }
        return out.joinToString(" ") { if (it == "ghante" || it == "ghantey") "ghanta" else it }
    }
}
