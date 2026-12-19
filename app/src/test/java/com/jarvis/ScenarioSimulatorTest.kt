package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenarioSimulatorTest {
    @Test fun savingsGoalWithoutInterest() {
        val plan = ScenarioSimulator.savingsGoal(120_000.0, 10_000.0)!!
        assertEquals(12, plan.months)
        assertEquals(120_000.0, plan.contributed, 0.001)
        assertEquals(0.0, plan.interestEarned, 0.001)
        assertEquals(120_000.0, plan.finalAmount, 0.001)
        assertTrue(plan.note.contains("no interest", ignoreCase = true))
    }

    @Test fun savingsGoalWithMonthlyCompounding() {
        val plan = ScenarioSimulator.savingsGoal(200_000.0, 10_000.0, 12.0)!!
        assertEquals(19, plan.months)
        assertEquals(190_000.0, plan.contributed, 0.001)
        assertTrue(plan.interestEarned > 18_000.0)
        assertTrue(plan.finalAmount >= 200_000.0)
        assertTrue(plan.quarterly.isNotEmpty())
    }

    @Test fun savingsGoalRejectsInvalidInput() {
        assertNull(ScenarioSimulator.savingsGoal(0.0, 100.0))
        assertNull(ScenarioSimulator.savingsGoal(1000.0, 0.0))
        assertNull(ScenarioSimulator.savingsGoal(1000.0, 100.0, -1.0))
        assertNull(ScenarioSimulator.savingsGoal(10_000_000_000.0, 1.0))
    }

    @Test fun loanEmiMatchesStandardFormula() {
        val loan = ScenarioSimulator.loan(100_000.0, 10.0, 12)!!
        assertEquals(8_791.6, loan.monthlyEmi, 2.0)
        assertEquals(12, loan.months)
        assertEquals(loan.monthlyEmi * 12, loan.totalPayable, 0.5)
        assertTrue(loan.totalInterest > 5_000.0)
        assertTrue(loan.note.contains("Fixed rate"))
    }

    @Test fun zeroInterestLoanIsSimpleDivision() {
        val loan = ScenarioSimulator.loan(120_000.0, 0.0, 12)!!
        assertEquals(10_000.0, loan.monthlyEmi, 0.001)
        assertEquals(0.0, loan.totalInterest, 0.001)
    }

    @Test fun loanRejectsInvalidTerms() {
        assertNull(ScenarioSimulator.loan(100_000.0, 10.0, 0))
        assertNull(ScenarioSimulator.loan(0.0, 10.0, 12))
        assertNull(ScenarioSimulator.loan(100_000.0, 99.0, 12))
    }

    @Test fun trajectorySamplesIdealFlight() {
        val trajectory = ScenarioSimulator.trajectory(20.0, 45.0, samples = 10)!!
        assertEquals(11, trajectory.points.size)
        assertEquals(0.0, trajectory.points.first().timeSeconds, 0.0001)
        assertEquals(0.0, trajectory.points.first().yMeters, 0.0001)
        assertEquals(0.0, trajectory.points.last().yMeters, 0.001)
        assertEquals(40.77, trajectory.rangeMeters, 0.05)
        assertEquals(10.19, trajectory.maxHeightMeters, 0.02)
        assertTrue(trajectory.note.contains("No air resistance"))
    }

    @Test fun trajectoryValidatesInputAndSamples() {
        assertNull(ScenarioSimulator.trajectory(0.0, 45.0))
        assertNull(ScenarioSimulator.trajectory(20.0, 0.0))
        assertEquals(4, ScenarioSimulator.trajectory(20.0, 45.0, samples = 2)!!.points.size)
        assertEquals(51, ScenarioSimulator.trajectory(20.0, 45.0, samples = 500)!!.points.size)
    }

    @Test fun growthCompoundsMonthlyContribution() {
        val growth = ScenarioSimulator.growth(5_000.0, 12.0, 12)!!
        assertEquals(4, growth.points.size)
        assertEquals(60_000.0, growth.contributed, 0.001)
        assertEquals(63_412.5, growth.finalBalance, 10.0)
        assertEquals(3_412.5, growth.growth, 10.0)
        assertEquals(12, growth.points.last().month)
        assertTrue(growth.note.contains("constant return"))
    }

    @Test fun growthRejectsInvalidRanges() {
        assertNull(ScenarioSimulator.growth(0.0, 12.0, 12))
        assertNull(ScenarioSimulator.growth(5000.0, 12.0, 0))
        assertNull(ScenarioSimulator.growth(5000.0, 80.0, 12))
    }

    @Test fun describeProducesAHumanSummary() {
        val plan = ScenarioSimulator.savingsGoal(1_200_000.0, 10_000.0)!!
        val text = ScenarioSimulator.describe(plan)
        assertTrue(text.contains("saal"))
        assertTrue(text.contains("Total") || text.contains("total"))
    }
}
