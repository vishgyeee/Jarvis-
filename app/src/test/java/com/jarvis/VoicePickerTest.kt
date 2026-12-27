package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoicePickerTest {
    private fun voice(name: String, locale: String = "hi-IN", quality: Int = 300, net: Boolean = false) =
        VoicePicker.VoiceInfo(name, locale, quality, net)

    @Test fun genderIsGuessedFromTheName() {
        assertEquals(VoicePicker.Gender.FEMALE, VoicePicker.guessGender("Google UK English Female"))
        assertEquals(VoicePicker.Gender.FEMALE, VoicePicker.guessGender("Samantha"))
        assertEquals(VoicePicker.Gender.MALE, VoicePicker.guessGender("Daniel"))
        assertEquals(VoicePicker.Gender.MALE, VoicePicker.guessGender("Rishi"))
        // Many engines expose opaque names like "hi-in-x-hie-network"; gender stays unknown.
        assertNull(VoicePicker.guessGender("hi-in-x-hie-network"))
        assertNull(VoicePicker.guessGender("Some Neutral Voice"))
    }

    @Test fun choosePrefersTheRequestedGenderOfflineAndHighQuality() {
        val voices = listOf(
            voice("Female Online", quality = 500, net = true),
            voice("Female Offline Low", quality = 200, net = false),
            voice("Male Offline", quality = 400)
        )
        val female = VoicePicker.choose(voices, VoicePicker.Gender.FEMALE, "hi")!!
        assertEquals("Female Offline Low", female.name)
        val male = VoicePicker.choose(voices, VoicePicker.Gender.MALE, "hi")!!
        assertEquals("Male Offline", male.name)
        // ANY does not filter gender, so the best offline voice wins on quality.
        assertEquals("Male Offline", VoicePicker.choose(voices, VoicePicker.Gender.ANY, "hi")!!.name)
    }

    @Test fun anyPrefersOfflineVoice() {
        val voices = listOf(
            voice("Neutral Online", quality = 500, net = true),
            voice("Neutral Offline", quality = 200, net = false)
        )
        assertEquals("Neutral Offline", VoicePicker.choose(voices, VoicePicker.Gender.ANY, "hi")!!.name)
    }

    @Test fun missingGenderReturnsNullInsteadOfWrongVoice() {
        val voices = listOf(voice("Male Offline", quality = 400))
        assertNull(VoicePicker.choose(voices, VoicePicker.Gender.FEMALE, "hi"))
        assertNull(VoicePicker.choose(emptyList(), VoicePicker.Gender.ANY, "hi"))
    }

    @Test fun localeFilterFallsBackWhenNothingMatches() {
        val voices = listOf(voice("English Male", locale = "en-IN", quality = 400))
        val picked = VoicePicker.choose(voices, VoicePicker.Gender.MALE, "hi")
        assertEquals("English Male", picked!!.name)
    }

    @Test fun savedVoiceWinsOverTheGenderPreference() {
        val voices = listOf(
            voice("Female Offline", quality = 400),
            voice("Custom Voice", quality = 100)
        )
        assertEquals(
            "Custom Voice",
            VoicePicker.resolve(voices, "Custom Voice", VoicePicker.Gender.FEMALE, "hi")!!.name
        )
        assertEquals(
            "Female Offline",
            VoicePicker.resolve(voices, "Deleted Voice", VoicePicker.Gender.FEMALE, "hi")!!.name
        )
        assertEquals(
            "Female Offline",
            VoicePicker.resolve(voices, "", VoicePicker.Gender.FEMALE, "hi")!!.name
        )
    }

    @Test fun labelsShowLocaleAndNetworkUse() {
        assertTrue(VoicePicker.label(voice("A", net = false)).contains("offline"))
        assertTrue(VoicePicker.label(voice("B", net = true)).contains("net"))
        assertTrue(VoicePicker.label(voice("C", locale = "en-GB")).contains("en-GB"))
    }

    @Test fun listDeduplicatesSortsAndCaps() {
        val many = (1..80).map { voice("Voice $it") }
        val list = VoicePicker.list(many, "hi")
        assertEquals(VoicePicker.MAX_VOICES, list.size)
        assertEquals(list.size, list.distinctBy { it.name }.size)
        val dupes = listOf(voice("Same"), voice("Same"))
        assertEquals(1, VoicePicker.list(dupes, null).size)
    }
}
