package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardVoiceTest {
    private fun action(text: String) = DashboardVoice.match(text)?.action

    @Test fun dashboardCommandsOpenTheRightSection() {
        assertEquals(DashboardVoice.Action.OPEN_DASHBOARD, action("dashboard kholo"))
        assertEquals(DashboardVoice.Action.OPEN_DASHBOARD, action("control deck dikhao"))
        assertEquals(DashboardVoice.Action.OPEN_TASKS, action("aaj ke tasks dikhao"))
        assertEquals(DashboardVoice.Action.OPEN_CALENDAR, action("calendar dikhao"))
        assertEquals(DashboardVoice.Action.OPEN_EMAIL, action("gmail kholo"))
        assertEquals(DashboardVoice.Action.OPEN_WEATHER, action("weather kholo"))
        assertEquals(DashboardVoice.Action.OPEN_SYSTEM, action("storage status dikhao"))
    }

    @Test fun hindiPhrasesWork() {
        assertEquals(DashboardVoice.Action.OPEN_DASHBOARD, action("डैशबोर्ड खोलो"))
        assertEquals(DashboardVoice.Action.OPEN_CALENDAR, action("कैलेंडर दिखाओ"))
        assertEquals(DashboardVoice.Action.OPEN_WEATHER, action("मौसम बताओ"))
    }

    @Test fun statusReadsTheDeviceInsteadOfOpeningAScreen() {
        assertEquals(DashboardVoice.Action.READ_STATUS, action("status batao"))
        assertEquals(DashboardVoice.Action.READ_STATUS, action("system status batao"))
    }

    @Test fun themeCommandsCarryTheTargetMode() {
        val toggle = DashboardVoice.match("theme badlo")!!
        assertEquals(DashboardVoice.Action.TOGGLE_THEME, toggle.action)
        assertNull(toggle.toDark)
        assertEquals(true, DashboardVoice.match("dark mode karo")!!.toDark)
        assertEquals(false, DashboardVoice.match("light theme lagao")!!.toDark)
    }

    @Test fun widgetAndToolCommands() {
        assertEquals(DashboardVoice.Action.CUSTOMIZE_WIDGETS, action("widget badlo"))
        assertEquals(DashboardVoice.Action.CUSTOMIZE_WIDGETS, action("customize dashboard"))
        assertEquals(DashboardVoice.Action.OPEN_ANALYSIS, action("analysis kholo"))
        assertEquals(DashboardVoice.Action.OPEN_SIMULATOR, action("simulation open karo"))
        assertEquals(DashboardVoice.Action.OPEN_ENGINEERING, action("engineering kholo"))
    }

    @Test fun unrelatedSentencesAreNotHijacked() {
        assertNull(action("email bhejo"))
        assertNull(action("what is inflation"))
        assertNull(action(""))
        assertNull(action("instagram kholo"))
    }

    @Test fun everyMatchCarriesAShortReply() {
        listOf("dashboard kholo", "calendar dikhao", "gmail kholo", "theme badlo", "status batao")
            .forEach { text ->
                val match = DashboardVoice.match(text)!!
                assertTrue(match.reply.isNotBlank())
                assertTrue(match.reply.length < 200)
            }
    }

    @Test fun normalisationLowercasesAndStripsPunctuation() {
        assertEquals("dashboard kholo", DashboardVoice.normalize("  Dashboard, kholo!  "))
        assertTrue(DashboardVoice.isDashboardCommand("Dashboard kholo"))
    }
}
