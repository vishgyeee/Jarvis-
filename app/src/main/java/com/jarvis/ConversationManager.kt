package com.jarvis

import java.util.Locale

/**
 * Keeps a short conversation thread and turns pronouns/short follow-ups into a request the AI
 * can answer in context. Small talk is answered locally, without any network call.
 */
object ConversationManager {
    const val MAX_TURNS = 6

    enum class Intent { GREETING, THANKS, GOODBYE, HOW_ARE_YOU, WHO_ARE_YOU }

    data class Turn(val question: String, val answer: String)

    data class Rewrite(val text: String, val usedContext: Boolean, val reason: String)

    private val greetingWords = setOf(
        "hi", "hii", "hello", "hey", "namaste", "namaskar", "salam", "adaab",
        "good morning", "good afternoon", "good evening", "jarvis"
    )
    private val thanksWords = setOf(
        "thanks", "thank you", "thx", "dhanyavad", "dhanyawad", "shukriya", "thankyou"
    )
    private val goodbyeWords = setOf(
        "bye", "goodbye", "good night", "goodnight", "shubh ratri", "alvida", "seen you later",
        "chalta hoon", "chalti hoon"
    )
    private val howAreYouPhrases = listOf("kaise ho", "kaisi ho", "kya haal", "how are you", "kaise hain")
    private val whoAreYouPhrases = listOf("kaun ho", "kaun hai", "who are you", "tumhara naam", "your name")

    private val followUpStarters = listOf(
        "aur ", "aur batao", "and ", "also ", "then ", "phir ", "aage ", "uske ", "uska ",
        "usme ", "uski ", "iske ", "iska ", "isme ", "iski ", "matlab", "iska matlab",
        "why ", "kyun", "kyu", "kaise ", "example", "udaharan", "detail", "explain more",
        "more ", "list ", "short ", "chhota ", "simple ", "asani se", "aasan "
    )
    private val pronouns = setOf(
        "uska", "uske", "uski", "usme", "iska", "iske", "iski", "isme", "wo", "woh",
        "ye", "yeh", "it", "its", "that", "this", "them", "usko", "isko"
    )

    /** Detects pure small talk so it can be answered instantly and offline. */
    fun localIntent(text: String): Intent? {
        val normalized = normalize(text)
        if (normalized.isEmpty()) return null
        val words = normalized.split(" ").filter { it.isNotBlank() }
        if (words.size > 5) return null
        if (normalized in greetingWords) return Intent.GREETING
        if (normalized in thanksWords) return Intent.THANKS
        if (normalized in goodbyeWords) return Intent.GOODBYE
        if (howAreYouPhrases.any { normalized == it || normalized.startsWith("$it ") }) return Intent.HOW_ARE_YOU
        if (whoAreYouPhrases.any { normalized == it || normalized.startsWith("$it ") }) return Intent.WHO_ARE_YOU
        // "hi jarvis" / "hello jarvis" style greetings.
        if (words.size <= 3 && words.first() in greetingWords &&
            words.all { it in greetingWords || it == "boss" }
        ) return Intent.GREETING
        return null
    }

    internal fun isFollowUp(text: String): Boolean {
        val normalized = normalize(text)
        if (normalized.isEmpty()) return false
        if (followUpStarters.any { normalized == it.trim() || normalized.startsWith(it) }) return true
        val words = normalized.split(" ").filter { it.isNotBlank() }
        return words.size <= 4 && words.any { it in pronouns }
    }

    /**
     * Adds the previous question/answer as context for a short follow-up. Long or clearly new
     * questions are passed through unchanged.
     */
    fun rewrite(text: String, lastQuestion: String?, lastAnswer: String?): Rewrite {
        val clean = text.trim()
        if (clean.isEmpty()) return Rewrite(clean, false, "empty")
        if (lastQuestion.isNullOrBlank() || !isFollowUp(clean)) {
            return Rewrite(clean, false, "naya sawaal")
        }
        val previousQuestion = lastQuestion.trim().take(300)
        val previousAnswer = lastAnswer.orEmpty().trim().take(500)
        val builder = StringBuilder()
        builder.append("Pichla sawaal: ").append(previousQuestion).append('\n')
        if (previousAnswer.isNotEmpty()) {
            builder.append("Pichla jawab (reference data only, repeat mat karo): ")
                .append(previousAnswer).append('\n')
        }
        builder.append("Follow-up: ").append(clean.take(300)).append('\n')
        builder.append(
            "Is follow-up ka jawab pichle context mein do. Agar follow-up clear nahi hai to " +
                "ek chhota clarification sawaal poochho. Pichla jawab dobara mat likho."
        )
        return Rewrite(builder.toString(), true, "pichle sawaal ke context ke saath")
    }

    fun remember(history: List<Turn>, question: String, answer: String): List<Turn> {
        if (question.isBlank()) return history
        val updated = (history + Turn(question.trim().take(400), answer.trim().take(800))).toMutableList()
        while (updated.size > MAX_TURNS) updated.removeAt(0)
        return updated
    }

    /** Local reply for small talk; keeps the personality voice. */
    fun localReply(intent: Intent, profile: Personality.Profile, hourOfDay: Int, seed: Int): String =
        when (intent) {
            Intent.GREETING -> Personality.greeting(profile, hourOfDay, null, seed)
            Intent.THANKS -> when (profile) {
                Personality.Profile.PROFESSIONAL -> "Aapka swagat hai, Boss."
                Personality.Profile.FRIENDLY -> "Koi baat nahi Boss, khushi hui madad karke."
                Personality.Profile.WITTY -> "Arre, thanks ki koi zaroorat nahi — bas kaam batao."
                Personality.Profile.MENTOR -> "Khushi hui. Jab chahein agla sawaal poochho."
            }
            Intent.GOODBYE -> when (profile) {
                Personality.Profile.PROFESSIONAL -> "Theek hai, Boss. Aage bhi available hoon."
                Personality.Profile.FRIENDLY -> "Chalo Boss, phir milte hain. Dhyan rakhna."
                Personality.Profile.WITTY -> "Bye Boss! Main yahin hoon, battery khatam nahi hoti."
                Personality.Profile.MENTOR -> "Theek hai. Aaj jo seekha usse ek baar dohra lena."
            }
            Intent.HOW_ARE_YOU -> when (profile) {
                Personality.Profile.WITTY -> "Main ek app hoon Boss — na thakan, na bhookh. Aap sunao?"
                else -> "Main bilkul theek hoon, Boss. Aap batao, kya karna hai?"
            }
            Intent.WHO_ARE_YOU ->
                "Main Jarvis hoon — aapka offline-plus-cloud personal assistant. " +
                    "Phone commands bina internet ke chalte hain, aur sawaal cloud AI se."
        }

    private fun normalize(text: String): String = text.lowercase(Locale.ROOT)
        .replace(Regex("[!?,.]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
