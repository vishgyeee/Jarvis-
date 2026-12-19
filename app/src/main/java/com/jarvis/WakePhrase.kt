package com.jarvis

/**
 * Wake-phrase handling for the background listener. Kept pure so every variant can be tested
 * without a microphone. This is a speech-recognition wake phrase, not a low-power wake-word chip.
 */
object WakePhrase {
    val variants = listOf(
        "hey jarvis", "ok jarvis", "okay jarvis", "hi jarvis", "jarvis",
        "जार्विस", "जर्विस", "हे जार्विस", "ओके जार्विस"
    )

    fun normalize(text: String): String = text.lowercase()
        .replace(Regex("[\\u0964\\u0965]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun containsWakePhrase(text: String): Boolean = firstMatchIndex(normalize(text)) >= 0

    /** Returns the command after the wake phrase, or null when there is no usable command. */
    fun extractCommand(spoken: String): String? {
        val normalized = normalize(spoken)
        if (normalized.isEmpty()) return null
        val index = firstMatchIndex(normalized)
        if (index < 0) return null
        val variant = variants
            .filter { normalized.indexOf(it) == index }
            .maxByOrNull { it.length }
            ?: return null
        val remainder = normalized.substring(index + variant.length)
            .trim()
            .trim(',', '.', '!', '?', ':', ';', '-', '।')
            .trim()
        return remainder.takeIf { it.isNotEmpty() }
    }

    /** Finds the earliest wake-phrase position, preferring the longest variant at that spot. */
    private fun firstMatchIndex(text: String): Int {
        var best = -1
        for (variant in variants) {
            val at = text.indexOf(variant)
            if (at >= 0 && (best < 0 || at < best)) best = at
        }
        return best
    }
}
