package com.jarvis

/**
 * Language handling for voice input and spoken replies.
 *
 * Recognition uses the Android speech service, which only accepts one BCP-47 tag per request.
 * "Hinglish" therefore maps to Hindi recognition (it handles romanised Hindi best) while spoken
 * replies are split sentence by sentence and each sentence is read with the matching engine.
 */
object LanguagePolicy {
    enum class Mode(val label: String, val hint: String) {
        HINDI("Hindi", "हिंदी में बोलो और जवाब सुनो"),
        ENGLISH("English", "Speak and hear English"),
        HINGLISH("Hinglish", "Hindi + English mix, sentence-wise")
    }

    enum class Detected { DEVANAGARI, HINDI_LATIN, ENGLISH, MIXED, UNKNOWN }

    const val COUNT = 3
    private const val HINDI_TAG = "hi-IN"
    private const val ENGLISH_TAG = "en-IN"

    /** Romanised Hindi words that make a Latin-script sentence "Hinglish". */
    private val romanHindi = setOf(
        "hai", "hain", "kya", "kar", "karo", "karna", "kijiye", "mujhe", "mera", "meri", "tum",
        "tumhara", "aap", "aapka", "batao", "bata", "bataiye", "achha", "accha", "badhiya", "nahi",
        "nahin", "haan", "theek", "thik", "kaise", "kyun", "kyu", "kahan", "kab", "abhi", "baad",
        "pehle", "chahiye", "chaiye", "bhai", "yaar", "matlab", "samajh", "bolo", "bol", "dekh",
        "dekho", "kholo", "khol", "band", "chalu", "kaam", "paisa", "paise", "ghar", "kal", "aaj",
        "bahut", "thoda", "zyada", "sab", "kuch", "kyunki", "lekin", "phir", "wala", "wali", "raha",
        "rahi", "hoga", "hogi", "hota", "hoti", "rahe", "gaya", "gayi", "diya", "liya", "dena",
        "lena", "bhejo", "bhej", "karlo", "chal", "chalo", "ruk", "ruko", "sunao", "suno",
        "dhanyavad", "dhanyawad", "shukriya", "namaste", "namaskar", "swagat", "ho", "honge",
        "dikhao", "dikha", "lagta", "lagti", "mila", "mili", "pucho", "poocho", "zaroor", "zarurat"
    )

    fun fromIndex(index: Int): Mode = Mode.entries.getOrElse(index.coerceIn(0, COUNT - 1)) { Mode.HINDI }

    fun indexOf(mode: Mode): Int = mode.ordinal

    /** BCP-47 tag used for SpeechRecognizer. */
    fun recognitionTag(mode: Mode): String = when (mode) {
        Mode.ENGLISH -> ENGLISH_TAG
        Mode.HINDI, Mode.HINGLISH -> HINDI_TAG
    }

    /** BCP-47 tag used for one sentence of a spoken reply. */
    fun utteranceLanguage(sentence: String, mode: Mode): String = when (mode) {
        Mode.HINDI -> HINDI_TAG
        Mode.ENGLISH -> ENGLISH_TAG
        Mode.HINGLISH -> when (detect(sentence)) {
            Detected.DEVANAGARI, Detected.MIXED, Detected.HINDI_LATIN -> HINDI_TAG
            Detected.ENGLISH -> ENGLISH_TAG
            Detected.UNKNOWN -> HINDI_TAG
        }
    }

    fun detect(text: String): Detected {
        val clean = text.trim()
        if (clean.isEmpty()) return Detected.UNKNOWN
        var devanagari = 0
        var latin = 0
        for (ch in clean) {
            when {
                ch.code in 0x0900..0x097F -> devanagari++
                ch in 'a'..'z' || ch in 'A'..'Z' -> latin++
            }
        }
        if (devanagari > 0 && latin > 0) return Detected.MIXED
        if (devanagari > 0) return Detected.DEVANAGARI
        if (latin == 0) return Detected.UNKNOWN
        val tokens = clean.lowercase().split(Regex("[^a-z]+")).filter { it.length > 1 }
        if (tokens.isEmpty()) return Detected.UNKNOWN
        val hits = tokens.count { it in romanHindi }
        return if (hits * 100 / tokens.size >= 25) Detected.HINDI_LATIN else Detected.ENGLISH
    }

    /** Short pieces of a reply so each can be spoken with the right language. */
    fun sentences(text: String, maxParts: Int = 14): List<String> {
        if (text.isBlank()) return emptyList()
        return text.split(Regex("(?<=[.!?।])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(maxParts.coerceIn(1, 30))
    }

    data class Utterance(val text: String, val languageTag: String)

    /** Splits a reply into utterances, each tagged with the language it should be spoken in. */
    fun script(text: String, mode: Mode, maxParts: Int = 14): List<Utterance> {
        if (text.isBlank()) return emptyList()
        return sentences(text, maxParts).map { Utterance(it, utteranceLanguage(it, mode)) }
    }

    fun hint(mode: Mode): String = when (mode) {
        Mode.HINDI -> "Recognition: hi-IN. Jawab Hindi engine se bolega."
        Mode.ENGLISH -> "Recognition: en-IN. Replies use the English engine."
        Mode.HINGLISH ->
            "Recognition: hi-IN (Hinglish ke liye best effort). Jawab sentence-wise Hindi ya " +
                "English engine se bolega — isliye tone thoda badal sakta hai. Device par jo " +
                "engine na ho, wahan default voice use hoti hai."
    }

    /** True when the recognised text looks like a language switch request. */
    fun looksDevanagari(text: String): Boolean = text.any { it.code in 0x0900..0x097F }
}
