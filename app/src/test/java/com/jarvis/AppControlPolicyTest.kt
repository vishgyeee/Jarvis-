package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppControlPolicyTest {
    @Test fun moneyAppsAreAlwaysSensitive() {
        assertTrue(AppControlPolicy.isSensitivePackage("com.phonepe.app"))
        assertTrue(AppControlPolicy.isSensitivePackage("com.google.android.apps.nbu.paisa.user"))
        assertTrue(AppControlPolicy.isSensitivePackage("com.icicibank.app"))
        assertTrue(AppControlPolicy.isSensitivePackage("com.sbi.yono"))
        assertTrue(AppControlPolicy.isSensitivePackage(""))
        assertTrue(AppControlPolicy.isSensitivePackage("com.mobikwik.app"))
        assertTrue(AppControlPolicy.isSensitivePackage("com.paypal.android.p2pmobile"))
        assertTrue(AppControlPolicy.isSensitivePackage("com.amazon.mShop.android.payments"))
        assertFalse(AppControlPolicy.isSensitivePackage("com.whatsapp"))
        assertFalse(AppControlPolicy.isSensitivePackage("com.instagram.android"))
    }

    @Test fun allowAllCoversNormalAppsOnly() {
        assertTrue(AppControlPolicy.canControl("com.whatsapp", emptySet(), allowAll = true))
        assertFalse(AppControlPolicy.canControl("com.phonepe.app", emptySet(), allowAll = true))
        assertFalse(AppControlPolicy.canControl("", emptySet(), allowAll = true))
        assertFalse(AppControlPolicy.canControl("com.google.android.apps.nbu.paisa.user", emptySet(), allowAll = true))
    }

    @Test fun selectedModeRequiresThePackageOnTheList() {
        val allowed = setOf("com.whatsapp")
        assertTrue(AppControlPolicy.canControl("com.whatsapp", allowed, allowAll = false))
        assertFalse(AppControlPolicy.canControl("com.instagram.android", allowed, allowAll = false))
        assertTrue(AppControlPolicy.canControl("COM.WHATSAPP", allowed, allowAll = false))
        assertFalse(AppControlPolicy.canControl("com.phonepe.app", setOf("com.phonepe.app"), allowAll = false))
    }

    @Test fun reasonsExplainDenials() {
        assertTrue(AppControlPolicy.reason("com.phonepe.app", emptySet(), true).contains("banking"))
        assertTrue(AppControlPolicy.reason("com.whatsapp", emptySet(), true).contains("allowed"))
        assertTrue(AppControlPolicy.reason("com.slack", emptySet(), false).contains("allow-list"))
        assertTrue(AppControlPolicy.reason("", emptySet(), true).contains("khaali"))
    }

    @Test fun allowListAddsRemovesAndNormalises() {
        var allowed = emptySet<String>()
        allowed = AppControlPolicy.setAllowed(allowed, " COM.WhatsApp ", true)
        assertEquals(setOf("com.whatsapp"), allowed)
        allowed = AppControlPolicy.setAllowed(allowed, "com.slack", true)
        assertEquals(2, allowed.size)
        allowed = AppControlPolicy.setAllowed(allowed, "com.slack", false)
        assertEquals(setOf("com.whatsapp"), allowed)
        assertEquals(allowed, AppControlPolicy.setAllowed(allowed, "  ", true))
    }

    @Test fun allowListIsBounded() {
        var allowed = emptySet<String>()
        repeat(AppControlPolicy.MAX_ALLOWED + 25) { index ->
            allowed = AppControlPolicy.setAllowed(allowed, "com.app$index", true)
        }
        assertTrue(allowed.size <= AppControlPolicy.MAX_ALLOWED)
    }

    @Test fun csvRoundTripDropsJunk() {
        val csv = AppControlPolicy.serializeAllowed(setOf("com.b", "com.a"))
        assertEquals("com.a,com.b", csv)
        assertEquals(setOf("com.a", "com.b"), AppControlPolicy.parseAllowed(csv))
        assertEquals(setOf("com.a"), AppControlPolicy.parseAllowed(" COM.A , ,"))
        assertTrue(AppControlPolicy.parseAllowed(null).isEmpty())
    }
}
