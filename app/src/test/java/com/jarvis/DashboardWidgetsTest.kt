package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardWidgetsTest {
    private val all = DashboardWidgets.defaultOrder()

    @Test fun defaultLayoutHasEveryWidgetOnce() {
        assertEquals(DashboardWidgets.Widget.entries.size, all.size)
        assertEquals(all.size, all.distinct().size)
        assertEquals(DashboardWidgets.Widget.TASKS, all.first())
    }

    @Test fun idsAndSectionsResolveBothWays() {
        assertEquals(DashboardWidgets.Widget.TASKS, DashboardWidgets.fromId("tasks"))
        assertEquals(DashboardWidgets.Widget.SYSTEM, DashboardWidgets.fromId("SYSTEM"))
        assertNull(DashboardWidgets.fromId("nope"))
        assertNull(DashboardWidgets.fromId(null))
        assertEquals(DashboardWidgets.Widget.CALENDAR, DashboardWidgets.fromSection("calendar"))
        assertNull(DashboardWidgets.fromSection(null))
    }

    @Test fun parseOrderKeepsSavedOrderAndAppendsMissing() {
        assertEquals(all, DashboardWidgets.parseOrder(null))
        assertEquals(all, DashboardWidgets.parseOrder(""))
        val parsed = DashboardWidgets.parseOrder("system, tasks, junk, system")
        assertEquals(DashboardWidgets.Widget.SYSTEM, parsed.first())
        assertEquals(DashboardWidgets.Widget.TASKS, parsed[1])
        assertEquals(all.size, parsed.size)
        assertEquals(parsed.size, parsed.distinct().size)
    }

    @Test fun orderRoundTripsThroughCsv() {
        val custom = listOf(
            DashboardWidgets.Widget.JARVIS, DashboardWidgets.Widget.TASKS, DashboardWidgets.Widget.SYSTEM
        )
        val csv = DashboardWidgets.serializeOrder(custom)
        assertTrue(csv.startsWith("jarvis,tasks,system"))
        val parsed = DashboardWidgets.parseOrder(csv)
        assertEquals(custom, parsed.take(custom.size))
    }

    @Test fun hiddenSetRoundTripsAndIgnoresJunk() {
        val hidden = setOf(DashboardWidgets.Widget.WEATHER, DashboardWidgets.Widget.EMAIL)
        val csv = DashboardWidgets.serializeHidden(hidden)
        assertEquals(hidden, DashboardWidgets.parseHidden(csv))
        assertEquals(hidden, DashboardWidgets.parseHidden(csv + ",junk"))
        assertTrue(DashboardWidgets.parseHidden(null).isEmpty())
    }

    @Test fun hidingAndShowingIsReversible() {
        var hidden = emptySet<DashboardWidgets.Widget>()
        hidden = DashboardWidgets.setVisible(DashboardWidgets.Widget.WEATHER, false, hidden, all)
        assertTrue(DashboardWidgets.Widget.WEATHER in hidden)
        hidden = DashboardWidgets.setVisible(DashboardWidgets.Widget.WEATHER, true, hidden, all)
        assertTrue(DashboardWidgets.Widget.WEATHER !in hidden)
    }

    @Test fun theLastVisibleWidgetCannotBeHidden() {
        var hidden = emptySet<DashboardWidgets.Widget>()
        all.drop(1).forEach { hidden = DashboardWidgets.setVisible(it, false, hidden, all) }
        assertEquals(1, DashboardWidgets.visibleInOrder(all, hidden).size)
        val stillHidden = DashboardWidgets.setVisible(DashboardWidgets.Widget.TASKS, false, hidden, all)
        assertEquals(1, DashboardWidgets.visibleInOrder(all, stillHidden).size)
    }

    @Test fun visibleOrderFiltersHiddenWidgets() {
        val hidden = setOf(DashboardWidgets.Widget.EMAIL, DashboardWidgets.Widget.WEATHER)
        val visible = DashboardWidgets.visibleInOrder(all, hidden)
        assertEquals(all.size - 2, visible.size)
        assertTrue(visible.none { it == DashboardWidgets.Widget.EMAIL })
    }

    @Test fun moveUpAndDownKeepsEveryWidget() {
        val moved = DashboardWidgets.move(all, DashboardWidgets.Widget.SYSTEM, up = true)
        assertEquals(DashboardWidgets.Widget.SYSTEM, moved[all.indexOf(DashboardWidgets.Widget.SYSTEM) - 1])
        assertEquals(all.size, moved.size)
        val back = DashboardWidgets.move(moved, DashboardWidgets.Widget.SYSTEM, up = false)
        assertEquals(all, back)
    }

    @Test fun moveAtTheEdgesOrForUnknownWidgetsIsSafe() {
        assertEquals(all, DashboardWidgets.move(all, DashboardWidgets.Widget.TASKS, up = true))
        assertEquals(all, DashboardWidgets.move(all, all.last(), up = false))
    }
}
