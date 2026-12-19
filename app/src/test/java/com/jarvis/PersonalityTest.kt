package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalityTest {
    @Test fun profilesAreClampedIntoRange() {
        assertEquals(Personality.Profile.PROFESSIONAL, Personality.fromIndex(-5))
        assertEquals(Personality.Profile.MENTOR, Personality.fromIndex(99))
        assertEquals(Personality.Profile.WITTY, Personality.fromIndex(2))
        assertEquals(0, Personality.indexOf(Personality.Profile.PROFESSIONAL))
    }

    @Test fun eachProfileHasItsOwnInstruction() {
        val instructions = Personality.Profile.entries.map { Personality.instruction(it) }
        assertEquals(instructions.size, instructions.distinct().size)
        assertTrue(Personality.instruction(Personality.Profile.PROFESSIONAL).contains("No slang"))
        assertTrue(Personality.instruction(Personality.Profile.WITTY).contains("joke"))
        assertTrue(Personality.instruction(Personality.Profile.MENTOR).contains("next step"))
    }

    @Test fun greetingIsTimeAware() {
        assertTrue(Personality.greeting(Personality.Profile.FRIENDLY, 9, null, 0).contains("subah"))
        assertTrue(Personality.greeting(Personality.Profile.FRIENDLY, 14, null, 0).contains("dopahar"))
        assertTrue(Personality.greeting(Personality.Profile.FRIENDLY, 19, null, 0).contains("shaam"))
        assertTrue(Personality.greeting(Personality.Profile.FRIENDLY, 2, null, 0).contains("raat"))
    }

    @Test fun greetingUsesTheNameAndStaysDeterministic() {
        val named = Personality.greeting(Personality.Profile.FRIENDLY, 10, "Ravi", 1)
        assertTrue(named.contains("Ravi"))
        assertEquals(
            Personality.greeting(Personality.Profile.PROFESSIONAL, 10, null, 2),
            Personality.greeting(Personality.Profile.PROFESSIONAL, 10, null, 2)
        )
        assertNotEquals(
            Personality.greeting(Personality.Profile.FRIENDLY, 10, null, 0),
            Personality.greeting(Personality.Profile.FRIENDLY, 10, null, 1)
        )
    }

    @Test fun acknowledgementsRotateButStayStable() {
        assertNotEquals(
            Personality.acknowledgement(Personality.Profile.FRIENDLY, 0),
            Personality.acknowledgement(Personality.Profile.FRIENDLY, 1)
        )
        assertEquals(
            Personality.acknowledgement(Personality.Profile.WITTY, 5),
            Personality.acknowledgement(Personality.Profile.WITTY, 5)
        )
    }

    @Test fun styleNamesMatchSettings() {
        assertEquals("Balanced", Personality.styleName(0))
        assertEquals("Short", Personality.styleName(1))
        assertEquals("Detailed", Personality.styleName(2))
        assertEquals("Detailed", Personality.styleName(9))
        assertEquals("Balanced", Personality.styleName(-4))
    }
}
