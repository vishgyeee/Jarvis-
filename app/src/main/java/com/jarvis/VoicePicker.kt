package com.jarvis

/**
 * Chooses a device TTS voice for a "male / female / any" preference.
 *
 * Android does not expose a reliable gender field, so gender is a *guess* from the voice name.
 * The custom picker in Settings always wins over the guess, and the UI says so.
 */
object VoicePicker {
    const val MAX_VOICES = 60

    enum class Gender(val label: String) {
        ANY("Koi bhi"),
        MALE("Male"),
        FEMALE("Female")
    }

    data class VoiceInfo(
        val name: String,
        val localeTag: String,
        val quality: Int,
        val needsNetwork: Boolean
    )

    private val femaleHints = listOf(
        "female", "woman", "samantha", "karen", "moira", "tessa", "fiona", "veena", "zira",
        "susan", "kate", "serena", "allison", "ava", "aria", "jenny", "neerja", "heera",
        "kalpana", "swara", "priya", "ananya", "sonia", "salli", "joanna", "amy", "emma"
    )
    private val maleHints = listOf(
        "male", "man", "daniel", "alex", "fred", "rishi", "david", "mark", "george", "arthur",
        "oliver", "ravi", "hemant", "madhur", "karan", "arjun", "rahul", "thomas", "james",
        "brian", "eric", "guy", "joey", "matthew"
    )

    fun guessGender(name: String): Gender? {
        val lower = name.lowercase()
        if (femaleHints.any { lower.contains(it) }) return Gender.FEMALE
        if (maleHints.any { lower.contains(it) }) return Gender.MALE
        return null
    }

    /**
     * Picks the best voice for [gender] in [localePrefix]. Returns null when no voice matches,
     * so the caller can honestly say "is gender ka installed voice nahi mila".
     */
    fun choose(voices: List<VoiceInfo>, gender: Gender, localePrefix: String): VoiceInfo? {
        if (voices.isEmpty()) return null
        val local = voices.filter { it.localeTag.startsWith(localePrefix, ignoreCase = true) }
        val pool = if (local.isNotEmpty()) local else voices
        val matching = when (gender) {
            Gender.ANY -> pool
            else -> pool.filter { guessGender(it.name) == gender }
        }
        if (matching.isEmpty()) return null
        return matching
            .sortedWith(
                compareBy<VoiceInfo> { it.needsNetwork }        // offline voices first
                    .thenByDescending { it.quality }            // better quality first
                    .thenBy { it.name }
            )
            .first()
    }

    /** Best existing choice for a saved voice name, else the gender preference. */
    fun resolve(voices: List<VoiceInfo>, savedName: String?, gender: Gender, localePrefix: String): VoiceInfo? {
        if (savedName != null && savedName.isNotBlank()) {
            voices.firstOrNull { it.name.equals(savedName, ignoreCase = true) }?.let { return it }
        }
        return choose(voices, gender, localePrefix)
    }

    fun label(info: VoiceInfo): String =
        info.name + " • " + info.localeTag + (if (info.needsNetwork) " • net" else " • offline")

    /** Short list for the picker dialog, de-duplicated and capped. */
    fun list(voices: List<VoiceInfo>, localePrefix: String?): List<VoiceInfo> {
        val filtered = if (localePrefix == null) voices
        else voices.filter { it.localeTag.startsWith(localePrefix, ignoreCase = true) }
        val pool = if (filtered.isEmpty()) voices else filtered
        return pool.distinctBy { it.name }.take(MAX_VOICES)
            .sortedWith(compareBy<VoiceInfo> { it.needsNetwork }.thenBy { it.name })
    }
}
