package com.jarvis

import java.util.Locale

/** Wake-word and interruption parsing shared by the background service and tests. */
object VoiceCommands {
    data class Wake(val heardWake: Boolean, val command: String)

    private val wakeWords = listOf(
        "jarvis", "jarvish", "jar vis", "जार्विस", "जारविस", "जार्वीस", "जर्विस", "जार्विश", "जारवीस"
    )

    private val stopPhrases = setOf(
        "ruko", "रुको", "stop", "bas", "बस", "bas karo", "बस करो",
        "ruk jao", "रुक जाओ", "chup", "चुप", "chup ho jao", "चुप हो जाओ"
    )

    private fun normalize(text: String): String = text.lowercase(Locale.ROOT)
        .replace(Regex("[.,!?।]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    /** Finds the first wake word; the command is whatever follows it (or the whole text if none). */
    fun parseWake(heard: String): Wake {
        val text = normalize(heard)
        var bestStart = -1
        var bestEnd = -1
        for (word in wakeWords) {
            val start = text.indexOf(word)
            if (start >= 0 && (bestStart < 0 || start < bestStart)) {
                bestStart = start
                bestEnd = start + word.length
            }
        }
        if (bestStart < 0) return Wake(false, text)
        return Wake(true, text.substring(bestEnd).trim())
    }

    fun isStop(spoken: String): Boolean {
        var text = normalize(spoken)
        for (word in wakeWords) {
            if (text.startsWith(word)) {
                text = text.removePrefix(word).trim()
                break
            }
        }
        return text in stopPhrases
    }
}
