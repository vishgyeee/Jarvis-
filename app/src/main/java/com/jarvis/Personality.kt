package com.jarvis

/**
 * Personality profiles and human-like phrasing. All wording is generated locally and is
 * deterministic for a given seed, which keeps it unit-testable.
 */
object Personality {
    enum class Profile(val label: String, val hint: String) {
        PROFESSIONAL("Professional", "Seedha, formal aur respectful"),
        FRIENDLY("Friendly", "Warm, helpful dost jaisa"),
        WITTY("Witty", "Halka humour, serious baaton mein nahi"),
        MENTOR("Mentor", "Sikhaane wala, step-by-step")
    }

    const val COUNT = 4

    fun fromIndex(index: Int): Profile = Profile.entries.getOrElse(index.coerceIn(0, COUNT - 1)) { Profile.FRIENDLY }

    fun indexOf(profile: Profile): Int = profile.ordinal

    /** Extra behaviour guidance appended to the system instruction. */
    fun instruction(profile: Profile): String = when (profile) {
        Profile.PROFESSIONAL ->
            "Tone: professional and crisp. No slang, no jokes, no filler. Respectful and to the point."
        Profile.FRIENDLY ->
            "Tone: warm and friendly, like a helpful friend. Short encouraging words are fine; never over-familiar."
        Profile.WITTY ->
            "Tone: lightly witty, at most one dry joke per reply and never at the user's expense. " +
                "Skip humour entirely for safety, money, health or emergency topics."
        Profile.MENTOR ->
            "Tone: patient mentor. Explain the reasoning briefly, then give one clear next step to try."
    }

    /** Time-of-day greeting that matches the chosen personality. */
    fun greeting(profile: Profile, hourOfDay: Int, userName: String? = null, seed: Int = 0): String {
        val part = when (hourOfDay.coerceIn(0, 23)) {
            in 5..11 -> "subah"
            in 12..16 -> "dopahar"
            in 17..20 -> "shaam"
            else -> "raat"
        }
        val name = userName?.trim()?.take(24)?.takeIf { it.isNotEmpty() }
        val suffix = if (name != null) ", $name" else ", Boss"
        val options = when (profile) {
            Profile.PROFESSIONAL -> listOf(
                "Namaste$suffix. $part ke liye ready hoon — kya karna hai?",
                "Good to see you$suffix. Aaj ka kaam batao.",
                "Jarvis online hai$suffix. Kaam se shuru karein?"
            )
            Profile.FRIENDLY -> listOf(
                "Hey$suffix! $part ho gayi — aaj kya plan hai?",
                "Namaste$suffix! Main ready hoon, bolo kya karna hai.",
                "Hi$suffix, aaj kya banate hain?"
            )
            Profile.WITTY -> listOf(
                "Lo$suffix, main phir se online hoon. Aaj kya mushkil hai?",
                "Namaste$suffix. Chai ho gayi? Chalo kaam shuru karein.",
                "Hello$suffix. Main bilkul sun raha hoon — sach mein."
            )
            Profile.MENTOR -> listOf(
                "Namaste$suffix. $part ka ek chhota target chuno, hum saath mein shuru karte hain.",
                "Swagat hai$suffix. Aaj kya seekhna ya solve karna hai?",
                "Chalo$suffix, ek kaam se shuru karte hain — batao kya."
            )
        }
        return options[Math.floorMod(seed, options.size)]
    }

    /** Short acknowledgement shown before a cloud reply arrives. */
    fun acknowledgement(profile: Profile, seed: Int): String {
        val options = when (profile) {
            Profile.PROFESSIONAL -> listOf("Theek hai, dekh raha hoon.", "Samajh gaya.", "Process kar raha hoon.")
            Profile.FRIENDLY -> listOf("Theek hai Boss, dekhte hain.", "Haan bilkul, ek second.", "Chalo, dekh raha hoon.")
            Profile.WITTY -> listOf("Ek second, dimaag garam kar raha hoon.", "Ruko, soch raha hoon.", "Chalo dekhte hain kya hota hai.")
            Profile.MENTOR -> listOf("Achha sawaal. Step by step dekhte hain.", "Chalo isko todte hain.", "Pehle samajh lein, phir jawab.")
        }
        return options[Math.floorMod(seed, options.size)]
    }

    fun styleName(style: Int): String = when (style.coerceIn(0, 2)) {
        1 -> "Short"
        2 -> "Detailed"
        else -> "Balanced"
    }
}
