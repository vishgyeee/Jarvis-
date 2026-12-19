package com.jarvis

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Deterministic "what-if" simulations. Each result carries the assumptions that were used,
 * so the numbers can be checked by hand and are never presented as a forecast.
 */
object ScenarioSimulator {
    const val MAX_MONTHS = 1200

    data class SavingsPlan(
        val months: Int,
        val contributed: Double,
        val interestEarned: Double,
        val finalAmount: Double,
        val quarterly: List<Double>,
        val note: String
    )

    data class Loan(
        val monthlyEmi: Double,
        val totalPayable: Double,
        val totalInterest: Double,
        val months: Int,
        val note: String
    )

    data class TrajectoryPoint(val timeSeconds: Double, val xMeters: Double, val yMeters: Double)

    data class Trajectory(
        val points: List<TrajectoryPoint>,
        val flightSeconds: Double,
        val maxHeightMeters: Double,
        val rangeMeters: Double,
        val note: String
    )

    data class GrowthPoint(val month: Int, val balance: Double, val contributed: Double)

    data class Growth(
        val points: List<GrowthPoint>,
        val finalBalance: Double,
        val contributed: Double,
        val growth: Double,
        val note: String
    )

    /** Months needed to reach [target] by saving [monthly] with optional monthly compounding. */
    fun savingsGoal(
        target: Double,
        monthly: Double,
        annualRatePercent: Double = 0.0
    ): SavingsPlan? {
        if (!target.isFinite() || !monthly.isFinite() || !annualRatePercent.isFinite()) return null
        if (target <= 0 || monthly <= 0 || annualRatePercent < 0 || annualRatePercent > 100) return null
        val monthlyRate = annualRatePercent / 100.0 / 12.0
        var balance = 0.0
        var contributed = 0.0
        var months = 0
        val quarterly = mutableListOf<Double>()
        while (balance < target) {
            months++
            if (months > MAX_MONTHS) return null
            balance = balance * (1 + monthlyRate) + monthly
            contributed += monthly
            if (months % 3 == 0) quarterly.add(balance)
            if (quarterly.size > 40) quarterly.removeAt(0)
        }
        val note = if (annualRatePercent == 0.0) {
            "Simple saving with no interest. Assumes you save the same amount every month."
        } else {
            "Assumes " + String.format(java.util.Locale.US, "%.1f", annualRatePercent) +
                "% annual return compounded monthly and no withdrawals. Real returns vary and can be negative."
        }
        return SavingsPlan(
            months = months,
            contributed = contributed,
            interestEarned = balance - contributed,
            finalAmount = balance,
            quarterly = quarterly,
            note = note
        )
    }

    /** Equated monthly instalment for a fixed-rate loan. */
    fun loan(principal: Double, annualRatePercent: Double, months: Int): Loan? {
        if (!principal.isFinite() || !annualRatePercent.isFinite()) return null
        if (principal <= 0 || months <= 0 || months > MAX_MONTHS) return null
        if (annualRatePercent < 0 || annualRatePercent > 60) return null
        val rate = annualRatePercent / 100.0 / 12.0
        val emi = if (rate == 0.0) {
            principal / months
        } else {
            val factor = (1 + rate).pow(months)
            principal * rate * factor / (factor - 1)
        }
        val total = emi * months
        return Loan(
            monthlyEmi = emi,
            totalPayable = total,
            totalInterest = total - principal,
            months = months,
            note = "Fixed rate, equal monthly instalments, no prepayment or fees."
        )
    }

    /** Ideal projectile sampled over time, for charts or step-by-step teaching. */
    fun trajectory(speedMps: Double, angleDegrees: Double, samples: Int = 10): Trajectory? {
        if (!speedMps.isFinite() || !angleDegrees.isFinite()) return null
        if (speedMps <= 0 || angleDegrees <= 0 || angleDegrees >= 90) return null
        val g = 9.81
        val radians = angleDegrees * PI / 180.0
        val vx = speedMps * cos(radians)
        val vy = speedMps * sin(radians)
        val flight = 2 * vy / g
        val count = samples.coerceIn(3, 50)
        val points = (0..count).map { index ->
            val t = flight * index / count
            TrajectoryPoint(t, vx * t, vy * t - 0.5 * g * t * t)
        }
        return Trajectory(
            points = points,
            flightSeconds = flight,
            maxHeightMeters = vy * vy / (2 * g),
            rangeMeters = vx * flight,
            note = "No air resistance, flat ground, g = 9.81 m/s². Points are sampled evenly over the flight."
        )
    }

    /** Month-by-month growth of a recurring investment, capped for memory safety. */
    fun growth(monthly: Double, annualRatePercent: Double, months: Int): Growth? {
        if (!monthly.isFinite() || !annualRatePercent.isFinite()) return null
        if (monthly <= 0 || months <= 0 || months > MAX_MONTHS) return null
        if (annualRatePercent < 0 || annualRatePercent > 40) return null
        val rate = annualRatePercent / 100.0 / 12.0
        var balance = 0.0
        var contributed = 0.0
        val points = mutableListOf<GrowthPoint>()
        for (month in 1..months) {
            balance = balance * (1 + rate) + monthly
            contributed += monthly
            if (month % 3 == 0 || month == months) {
                points.add(GrowthPoint(month, balance, contributed))
            }
        }
        return Growth(
            points = points,
            finalBalance = balance,
            contributed = contributed,
            growth = balance - contributed,
            note = "Assumes the same monthly amount and a constant return. Markets do not move in straight lines."
        )
    }

    /** A short, human-readable explanation of a savings plan for dialogs and speech. */
    fun describe(plan: SavingsPlan): String {
        val years = plan.months / 12
        val remaining = plan.months % 12
        val duration = if (years > 0) "$years saal $remaining mahine" else "${plan.months} mahine"
        return "Target $duration mein pura hoga. Aap daalenge " +
            String.format(java.util.Locale.US, "%.0f", plan.contributed) + ", interest " +
            String.format(java.util.Locale.US, "%.0f", plan.interestEarned) + ", total " +
            String.format(java.util.Locale.US, "%.0f", plan.finalAmount) + "."
    }
}
