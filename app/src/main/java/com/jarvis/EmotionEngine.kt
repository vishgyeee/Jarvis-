package com.jarvis

/**
 * Emotion detection from the *words* the user typed or dictated.
 *
 * Honest boundary: Android's SpeechRecognizer returns text only, so Jarvis cannot analyse voice
 * pitch, loudness or facial expression. This reads word choice, capitalisation and punctuation
 * and adapts the reply tone. It never guesses a medical condition.
 */
object EmotionEngine {
    enum class Emotion(val label: String) {
        NEUTRAL("Neutral"),
        HAPPY("Khush"),
        EXCITED("Utsahit"),
        SAD("Udaas"),
        ANGRY("Gussa"),
        STRESSED("Tension")
    }

    data class Reading(
        val emotion: Emotion,
        val confidencePercent: Int,
        val cue: String,
        val toneInstruction: String
    )

    private val happyWords = setOf(
        "khush", "happy", "great", "accha", "achha", "badhiya", "mast", "shukriya", "thanks",
        "thank", "love", "pasand", "maza", "mazaa", "jeet", "success", "congrats", "badhai",
        "awesome", "nice", "good", "kya baat"
    )
    private val excitedWords = setOf(
        "wow", "amazing", "zabardast", "shandar", "excited", "yaay", "yay", "finally", "hurry",
        "jaldi", "turant", "abhi"
    )
    private val sadWords = setOf(
        "sad", "dukhi", "udaas", "rona", "ro", "akela", "lonely", "miss", "hopeless", "nirash",
        "nirasha", "bura", "buraa", "bura lag", "depress", "tired", "thak", "thaka", "haar"
    )
    private val angryWords = setOf(
        "gussa", "angry", "bakwas", "bakwaas", "pagal", "hate", "nafrat", "stupid", "idiot",
        "irritating", "frustrated", "frustration", "chup", "useless", "faltu", "bekar", "kharab",
        "worst", "dhoka"
    )
    private val stressedWords = setOf(
        "tension", "stress", "pareshan", "preshan", "worried", "chinta", "anxious", "pressure",
        "deadline", "dar", "afraid", "nervous", "ghabra", "problem", "samasya", "confus",
        "confused", "jaldi", "late"
    )
    private val negationWords = setOf("nahi", "nahin", "not", "no", "mat", "bilkul nahi")

    fun read(text: String): Reading {
        val clean = text.trim()
        if (clean.isEmpty()) return Reading(Emotion.NEUTRAL, 0, "koi text nahi", "")

        val tokens = clean.lowercase().split(Regex("[^a-z\\u0900-\\u097F]+"))
            .filter { it.isNotBlank() }
        val joined = tokens.joinToString(" ")
        val negated = negationWords.any { joined.contains("$it ") || joined.endsWith(" $it") }

        val scores = linkedMapOf(
            Emotion.HAPPY to tokens.count { it in happyWords },
            Emotion.EXCITED to tokens.count { it in excitedWords },
            Emotion.SAD to tokens.count { it in sadWords },
            Emotion.ANGRY to tokens.count { it in angryWords },
            Emotion.STRESSED to tokens.count { it in stressedWords }
        )

        val exclamations = clean.count { it == '!' }
        val questions = clean.count { it == '?' }
        val letters = clean.count { it.isLetter() }
        val upper = clean.count { it.isUpperCase() }
        val shouting = letters >= 6 && upper * 100 / letters >= 60

        val mutable = scores.toMutableMap()
        if (exclamations >= 2) mutable[Emotion.EXCITED] = (mutable[Emotion.EXCITED] ?: 0) + 2
        if (questions >= 2) mutable[Emotion.STRESSED] = (mutable[Emotion.STRESSED] ?: 0) + 1
        if (shouting) mutable[Emotion.ANGRY] = (mutable[Emotion.ANGRY] ?: 0) + 2
        if (exclamations >= 3) mutable[Emotion.ANGRY] = (mutable[Emotion.ANGRY] ?: 0) + 1

        val best = mutable.entries.filter { it.value > 0 }.maxByOrNull { it.value }
        if (best == null) {
            return Reading(Emotion.NEUTRAL, 30, "koi clear emotional word nahi mila", "")
        }
        var emotion = best.key
        var hits = best.value
        if (negated && (emotion == Emotion.HAPPY || emotion == Emotion.EXCITED)) {
            // "khush nahi hoon" is not happiness.
            emotion = Emotion.SAD
            hits = (mutable[Emotion.SAD] ?: 0) + 1
        }
        val confidence = (35 + hits * 12 + exclamations * 2 + if (shouting) 6 else 0)
            .coerceIn(30, 95)
        val cue = when {
            shouting -> "capital letters + " + hits + " emotional shabd"
            exclamations >= 2 -> hits.toString() + " emotional shabd + !!"
            else -> hits.toString() + " emotional shabd"
        } + " (sirf text se andaza, awaaz ka tone nahi)"
        return Reading(emotion, confidence, cue, toneInstruction(emotion))
    }

    fun toneInstruction(emotion: Emotion): String = when (emotion) {
        Emotion.NEUTRAL -> ""
        Emotion.HAPPY ->
            "User khush lag raha hai. Tone positive rakho, ek chhoti badhai do, par over-act mat karo."
        Emotion.EXCITED ->
            "User excited hai. Tezi se chhota jawab do, energy match karo, par facts sahi rakho."
        Emotion.SAD ->
            "User udaas lag raha hai. Pehle ek line ki empathy, phir ek chhota practical step. " +
                "Advice ki lambi list mat do, medical diagnosis mat do."
        Emotion.ANGRY ->
            "User gusse mein lag raha hai. Shaant, chhota, blame-free jawab. Pehle baat accept karo, " +
                "phir ek solution. Defensive ya lecturing tone mat use karo."
        Emotion.STRESSED ->
            "User stressed lag raha hai. Ek saath ek hi step do, jawab chhota aur calm rakho."
    }

    /** One short empathetic opener; null when nothing is needed. */
    fun prefixFor(emotion: Emotion, profile: Personality.Profile): String? = when (emotion) {
        Emotion.NEUTRAL -> null
        Emotion.HAPPY -> "Wah, acchi baat hai."
        Emotion.EXCITED -> "Chalo, shuru karte hain."
        Emotion.SAD -> if (profile == Personality.Profile.WITTY) {
            "Main yahin hoon — bina joke ke."
        } else {
            "Main samajh sakta hoon, ye mushkil lagta hai."
        }
        Emotion.ANGRY -> "Theek hai, shaant hoke dekhte hain."
        Emotion.STRESSED -> "Tension mat lo, ek-ek karke dekhte hain."
    }

    fun isNegative(emotion: Emotion): Boolean =
        emotion == Emotion.SAD || emotion == Emotion.ANGRY || emotion == Emotion.STRESSED

    /** Extra guidance line for the system prompt, empty for neutral text. */
    fun guidance(text: String): String? {
        val reading = read(text)
        return if (reading.emotion == Emotion.NEUTRAL) null else reading.toneInstruction
    }
}
