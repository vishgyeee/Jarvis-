package com.jarvis

import android.app.Activity
import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import java.util.Locale

/**
 * Simulation System: savings goal, loan EMI, monthly-investment growth and projectile flight.
 * Every result prints the assumptions it used so it can never read like a guarantee.
 */
class SimulatorActivity : Activity() {

    private lateinit var resultView: TextView

    private lateinit var targetField: EditText
    private lateinit var monthlyField: EditText
    private lateinit var returnField: EditText

    private lateinit var principalField: EditText
    private lateinit var loanRateField: EditText
    private lateinit var loanMonthsField: EditText

    private lateinit var speedField: EditText
    private lateinit var angleField: EditText

    private lateinit var growthMonthlyField: EditText
    private lateinit var growthRateField: EditText
    private lateinit var growthMonthsField: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val context = this
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "SIMULATION"))
        column.addView(JarvisUi.caption(context, "WHAT-IF  •  ASSUMPTIONS ALWAYS SHOWN"))

        column.addView(JarvisUi.heading(context, "SAVINGS GOAL"))
        targetField = JarvisUi.field(context, "Target amount (₹)")
        monthlyField = JarvisUi.field(context, "Monthly saving (₹)")
        returnField = JarvisUi.field(context, "Annual return % (0 = none)")
        column.addView(targetField); column.addView(monthlyField); column.addView(returnField)
        column.addView(JarvisUi.actionButton(context, "RUN SAVINGS PLAN", null, 0xFF59E4B8.toInt()) {
            val target = InputParsing.parseNumber(targetField.text.toString())
            val monthly = InputParsing.parseNumber(monthlyField.text.toString())
            val rate = InputParsing.parseNumber(returnField.text.toString(), 0.0)
            if (target == null || monthly == null || rate == null) {
                resultView.text = "Teeno field bharo (return 0 bhi chalega)."
                return@actionButton
            }
            val plan = ScenarioSimulator.savingsGoal(target, monthly, rate)
            resultView.text = if (plan == null) {
                "Plan nahi bana. Target/mahina positive rakho, return 0-100% ke beech, " +
                    "aur target 100 saal se kam rakho."
            } else {
                ScenarioSimulator.describe(plan) + "\n\n" + plan.note + "\nQuarterly balance: " +
                    plan.quarterly.takeLast(6).joinToString(", ") { money(it) }
            }
        })

        column.addView(JarvisUi.heading(context, "LOAN / EMI"))
        principalField = JarvisUi.field(context, "Loan amount (₹)")
        loanRateField = JarvisUi.field(context, "Annual interest %")
        loanMonthsField = JarvisUi.field(context, "Tenure (months ya '2 saal')")
        column.addView(principalField); column.addView(loanRateField); column.addView(loanMonthsField)
        column.addView(JarvisUi.actionButton(context, "CALCULATE EMI", null, 0xFF7FD8F0.toInt()) {
            val principal = InputParsing.parseNumber(principalField.text.toString())
            val rate = InputParsing.parseNumber(loanRateField.text.toString())
            val months = parseTenure(loanMonthsField.text.toString())
            if (principal == null || rate == null || months == null) {
                resultView.text = "Loan amount, interest % aur tenure (months/साल) theek se likho."
                return@actionButton
            }
            val loan = ScenarioSimulator.loan(principal, rate, months)
            resultView.text = if (loan == null) {
                "EMI nahi bani. Amount positive, interest 0-60%, tenure 1-1200 mahine rakho."
            } else {
                "EMI: " + money(loan.monthlyEmi) + " / mahina\nTotal payable: " + money(loan.totalPayable) +
                    "\nInterest: " + money(loan.totalInterest) + "\nTenure: " + loan.months + " mahine\n\n" + loan.note
            }
        })

        column.addView(JarvisUi.heading(context, "PROJECTILE"))
        speedField = JarvisUi.field(context, "Speed (m/s)")
        angleField = JarvisUi.field(context, "Angle (degrees, 1-89)")
        column.addView(speedField); column.addView(angleField)
        column.addView(JarvisUi.actionButton(context, "SIMULATE FLIGHT", null, 0xFFFFC46B.toInt()) {
            val speed = InputParsing.parseNumber(speedField.text.toString())
            val angle = InputParsing.parseNumber(angleField.text.toString())
            resultView.text = when {
                speed == null || angle == null -> "Speed aur angle dono likho."
                else -> {
                    val trajectory = ScenarioSimulator.trajectory(speed, angle, samples = 8)
                    if (trajectory == null) {
                        "Speed > 0 aur angle 0 se 90 ke beech rakho (90 par range 0 hoti hai)."
                    } else {
                        "Range: " + num(trajectory.rangeMeters) + " m\nMax height: " +
                            num(trajectory.maxHeightMeters) + " m\nFlight time: " +
                            num(trajectory.flightSeconds) + " s\nSample points (t, x, y):\n" +
                            trajectory.points.joinToString("\n") {
                                num(it.timeSeconds) + "s, " + num(it.xMeters) + "m, " + num(it.yMeters) + "m"
                            } + "\n\n" + trajectory.note
                    }
                }
            }
        })

        column.addView(JarvisUi.heading(context, "MONTHLY INVESTMENT GROWTH"))
        growthMonthlyField = JarvisUi.field(context, "Monthly investment (₹)")
        growthRateField = JarvisUi.field(context, "Expected annual return %")
        growthMonthsField = JarvisUi.field(context, "Months")
        column.addView(growthMonthlyField); column.addView(growthRateField); column.addView(growthMonthsField)
        column.addView(JarvisUi.actionButton(context, "PROJECT GROWTH", null, 0xFFB78CFF.toInt()) {
            val monthly = InputParsing.parseNumber(growthMonthlyField.text.toString())
            val rate = InputParsing.parseNumber(growthRateField.text.toString())
            val months = InputParsing.parseCount(growthMonthsField.text.toString(), 1, 1200, 0)
            if (monthly == null || rate == null || months <= 0) {
                resultView.text = "Monthly amount, return % aur months (1-1200) theek se likho."
                return@actionButton
            }
            val growth = ScenarioSimulator.growth(monthly, rate, months)
            resultView.text = if (growth == null) {
                "Projection nahi bani. Return 0-40% aur months 1-1200 rakho."
            } else {
                "Invested: " + money(growth.contributed) + "\nFinal value: " + money(growth.finalBalance) +
                    "\nGain: " + money(growth.growth) + "\n\n" + growth.note
            }
        })

        column.addView(JarvisUi.heading(context, "RESULT"))
        resultView = JarvisUi.body(context, "Koi simulation abhi nahi chalayi.")
        column.addView(JarvisUi.panel(context).apply { addView(resultView) })

        column.addView(JarvisUi.heading(context, "HONEST LIMITS"))
        column.addView(JarvisUi.body(context,
            "Ye deterministic formulas hain, guess nahi: simple interest/compound monthly, fixed-rate EMI, " +
                "aur air-resistance-free projectile. Tax, fees, market crash ya inflation model mein nahi hai. " +
                "Koi data upload nahi hota."
        ))

        AiExplain.attach(this, column, AiTaskPolicy.SIMULATION, "SIMULATION AI SE SAMJHAO") {
            resultView.text.toString()
        }

        setContentView(JarvisUi.screen(context, column))
    }

    private fun parseTenure(text: String): Int? =
        InputParsing.parseDurationMonths(text)
            ?: InputParsing.parseNumber(text)?.toInt()?.takeIf { it in 1..ScenarioSimulator.MAX_MONTHS }

    private fun money(value: Double): String = "₹" + String.format(Locale.US, "%,.0f", value)

    private fun num(value: Double): String = String.format(Locale.US, "%.2f", value)
}
