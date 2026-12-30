package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class SafetyCenterActionPolicyTest {
    @Test
    fun accessibilityLongPressRequiresExactApproval() {
        assertEquals(
            SafetyCenter.Decision.REQUIRE_APPROVAL,
            SafetyCenter.classifyAction("accessibility_long_press:delete")
        )
        assertEquals(
            SafetyCenter.Decision.REQUIRE_APPROVAL,
            SafetyCenter.classifyAction("ACCESSIBILITY LONG PRESS: archive")
        )
    }

    @Test
    fun unknownActionsRemainDenied() {
        assertEquals(SafetyCenter.Decision.DENY, SafetyCenter.classifyAction("arbitrary_action"))
        assertEquals(SafetyCenter.Decision.DENY, SafetyCenter.classifyAction(""))
    }

    @Test
    fun explicitlySafeActionsRemainAllowed() {
        assertEquals(SafetyCenter.Decision.ALLOW, SafetyCenter.classifyAction("open_calendar"))
    }
}
