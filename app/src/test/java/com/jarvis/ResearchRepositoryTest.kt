package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResearchRepositoryTest {
    @Test fun blankResearchQuestionIsRejectedBeforeNetworkAccess() {
        try {
            ResearchRepository.search("   ")
            throw AssertionError("Expected blank question to be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("empty"))
        }
    }

    @Test fun researchPlanExplainsSourceReviewAndCitationRequirements() {
        val plan = AdvancedFeatureEngine.researchPlan("Compare renewable energy")
        assertEquals(5, plan.size)
        assertTrue(plan.any { it.contains("primary sources") })
        assertTrue(plan.any { it.contains("cite every factual claim") })
    }
}
