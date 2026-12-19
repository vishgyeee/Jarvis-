package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagePolicyTest {
    @Test fun modesAreClampedAndIndexed() {
        assertEquals(LanguagePolicy.Mode.HINDI, LanguagePolicy.fromIndex(-2))
        assertEquals(LanguagePolicy.Mode.HINGLISH, LanguagePolicy.fromIndex(9))
        assertEquals(1, LanguagePolicy.indexOf(LanguagePolicy.Mode.ENGLISH))
        assertEquals(3, LanguagePolicy.COUNT)
    }

    @Test fun recognitionTagsFollowTheMode() {
        assertEquals("hi-IN", LanguagePolicy.recognitionTag(LanguagePolicy.Mode.HINDI))
        assertEquals("en-IN", LanguagePolicy.recognitionTag(LanguagePolicy.Mode.ENGLISH))
        assertEquals("hi-IN", LanguagePolicy.recognitionTag(LanguagePolicy.Mode.HINGLISH))
    }

    @Test fun detectDistinguishesScripts() {
        assertEquals(LanguagePolicy.Detected.DEVANAGARI, LanguagePolicy.detect("नमस्ते कैसे हो"))
        assertEquals(LanguagePolicy.Detected.ENGLISH, LanguagePolicy.detect("hello how are you today"))
        assertEquals(LanguagePolicy.Detected.HINDI_LATIN, LanguagePolicy.detect("bhai kal kaam karna hai"))
        assertEquals(LanguagePolicy.Detected.MIXED, LanguagePolicy.detect("hello कैसे हो"))
        assertEquals(LanguagePolicy.Detected.UNKNOWN, LanguagePolicy.detect(""))
        assertEquals(LanguagePolicy.Detected.UNKNOWN, LanguagePolicy.detect("12345"))
    }

    @Test fun hinglishRepliesUseTwoEngines() {
        val hindi = LanguagePolicy.utteranceLanguage("Main theek hoon, kaam karna hai.", LanguagePolicy.Mode.HINGLISH)
        val english = LanguagePolicy.utteranceLanguage("I am fine, thanks.", LanguagePolicy.Mode.HINGLISH)
        assertEquals("hi-IN", hindi)
        assertEquals("en-IN", english)
        assertEquals("hi-IN", LanguagePolicy.utteranceLanguage("I am fine.", LanguagePolicy.Mode.HINDI))
        assertEquals("en-IN", LanguagePolicy.utteranceLanguage("नमस्ते", LanguagePolicy.Mode.ENGLISH))
    }

    @Test fun sentencesSplitOnRealPunctuation() {
        val parts = LanguagePolicy.sentences("Pehle ye karo. Phir wo karo! Aur ye?")
        assertEquals(3, parts.size)
        assertEquals("Pehle ye karo.", parts.first())
        assertTrue(LanguagePolicy.sentences("   ").isEmpty())
        assertEquals(2, LanguagePolicy.sentences("ek. do. teen.", maxParts = 2).size)
    }

    @Test fun scriptTagsEveryUtterance() {
        val script = LanguagePolicy.script(
            "Ye kaam ho gaya. Now open the file. Dhanyavad.",
            LanguagePolicy.Mode.HINGLISH
        )
        assertEquals(3, script.size)
        assertEquals("hi-IN", script[0].languageTag)
        assertEquals("en-IN", script[1].languageTag)
        assertEquals("hi-IN", script[2].languageTag)
        assertTrue(LanguagePolicy.script("", LanguagePolicy.Mode.HINDI).isEmpty())
    }

    @Test fun everyModeHasAHint() {
        LanguagePolicy.Mode.entries.forEach { assertTrue(LanguagePolicy.hint(it).isNotBlank()) }
        assertTrue(LanguagePolicy.hint(LanguagePolicy.Mode.HINGLISH).contains("sentence"))
    }

    @Test fun devanagariDetectionHelper() {
        assertTrue(LanguagePolicy.looksDevanagari("नमस्ते"))
        assertTrue(!LanguagePolicy.looksDevanagari("hello"))
    }
}
