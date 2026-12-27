package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputParsingTest {
    @Test fun parsesCommasSpacesAndNewlines() {
        assertEquals(listOf(10.0, 20.0, 30.0), InputParsing.parseNumbers("10, 20\n30"))
        assertEquals(listOf(1.5, 2.5), InputParsing.parseNumbers("1.5;2.5"))
        assertEquals(listOf(100.0), InputParsing.parseNumbers("₹100"))
    }

    @Test fun rejectsGarbageAndOverlongInput() {
        assertNull(InputParsing.parseNumbers(""))
        assertNull(InputParsing.parseNumbers("abc"))
        assertNull(InputParsing.parseNumbers("10, foo"))
        assertNull(InputParsing.parseNumbers("x".repeat(InputParsing.MAX_INPUT_LENGTH + 5)))
    }

    @Test fun capsTheNumberOfValues() {
        val many = (1..800).joinToString(",")
        assertEquals(InputParsing.MAX_VALUES, InputParsing.parseNumbers(many)!!.size)
    }

    @Test fun parsesSingleNumbersWithCurrencyAndCommas() {
        assertEquals(1500.0, InputParsing.parseNumber("₹1,500")!!, 0.001)
        assertEquals(-20.0, InputParsing.parseNumber("-20")!!, 0.001)
        assertNull(InputParsing.parseNumber("twenty"))
        assertEquals(7.0, InputParsing.parseNumber("   ", 7.0)!!, 0.001)
    }

    @Test fun countsAreClamped() {
        assertEquals(5, InputParsing.parseCount("5", 1, 10, 3))
        assertEquals(1, InputParsing.parseCount("0", 1, 10, 3))
        assertEquals(10, InputParsing.parseCount("99", 1, 10, 3))
        assertEquals(3, InputParsing.parseCount("", 1, 10, 3))
    }

    @Test fun durationUnderstandsMonthsAndYears() {
        assertEquals(12, InputParsing.parseDurationMonths("12"))
        assertEquals(24, InputParsing.parseDurationMonths("2 saal"))
        assertEquals(36, InputParsing.parseDurationMonths("3 years"))
        assertNull(InputParsing.parseDurationMonths(""))
        assertNull(InputParsing.parseDurationMonths("bahut saal"))
        assertNull(InputParsing.parseDurationMonths("0"))
    }

    @Test fun abbreviateKeepsShortTextIntact() {
        assertEquals("short note", InputParsing.abbreviate("short note"))
        val long = InputParsing.abbreviate("word ".repeat(40), 30)
        assertTrue(long.length <= 34)
        assertTrue(long.endsWith("..."))
    }
}
