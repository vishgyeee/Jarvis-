package com.jarvis

import android.app.Activity
import android.os.Bundle
import android.widget.EditText
import android.widget.TextView

/**
 * Engineering Assistance screen: Ohm's law, power, dividers, RC timing, gears, projectile and
 * unit conversion. Every answer shows the formula and the assumption behind it.
 */
class EngineeringActivity : Activity() {

    private lateinit var resultView: TextView

    private lateinit var voltageField: EditText
    private lateinit var currentField: EditText
    private lateinit var resistanceField: EditText

    private lateinit var vinField: EditText
    private lateinit var r1Field: EditText
    private lateinit var r2Field: EditText

    private lateinit var rcResistanceField: EditText
    private lateinit var rcCapField: EditText

    private lateinit var driverTeethField: EditText
    private lateinit var drivenTeethField: EditText
    private lateinit var rpmField: EditText

    private lateinit var speedField: EditText
    private lateinit var angleField: EditText

    private lateinit var tempValueField: EditText
    private lateinit var tempFromField: EditText
    private lateinit var tempToField: EditText

    private lateinit var measureValueField: EditText
    private lateinit var measureCategoryField: EditText
    private lateinit var measureFromField: EditText
    private lateinit var measureToField: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val context = this
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "ENGINEERING"))
        column.addView(JarvisUi.caption(context, "FORMULAS + ASSUMPTIONS  •  OFFLINE"))

        column.addView(JarvisUi.heading(context, "OHM'S LAW (do value bharo, teesri khali chhodo)"))
        voltageField = JarvisUi.field(context, "Voltage V (volt)")
        currentField = JarvisUi.field(context, "Current I (ampere)")
        resistanceField = JarvisUi.field(context, "Resistance R (ohm)")
        column.addView(voltageField); column.addView(currentField); column.addView(resistanceField)
        column.addView(JarvisUi.actionButton(context, "SOLVE V / I / R", null, 0xFF59E4B8.toInt()) {
            val voltage = InputParsing.parseNumber(voltageField.text.toString())
            val current = InputParsing.parseNumber(currentField.text.toString())
            val resistance = InputParsing.parseNumber(resistanceField.text.toString())
            val result = EngineeringAssistant.ohmsLaw(voltage, current, resistance)
            show(result, "Do value bharo (jaise V=12, R=6) aur jo chahiye wo khali chhodo. Current 0 nahi ho sakta.")
        })

        column.addView(JarvisUi.heading(context, "DC POWER"))
        column.addView(JarvisUi.actionButton(context, "POWER = V × I", null, 0xFF7FD8F0.toInt()) {
            val voltage = InputParsing.parseNumber(voltageField.text.toString())
            val current = InputParsing.parseNumber(currentField.text.toString())
            val result = if (voltage == null || current == null) null
            else EngineeringAssistant.electricalPower(voltage, current)
            show(result, "Voltage aur Current field bharo (upar wale V aur I).")
        })

        column.addView(JarvisUi.heading(context, "VOLTAGE DIVIDER"))
        vinField = JarvisUi.field(context, "Vin (volt)")
        r1Field = JarvisUi.field(context, "R1 (ohm)")
        r2Field = JarvisUi.field(context, "R2 (ohm)")
        column.addView(vinField); column.addView(r1Field); column.addView(r2Field)
        column.addView(JarvisUi.actionButton(context, "SOLVE DIVIDER", null, 0xFFB78CFF.toInt()) {
            val vin = InputParsing.parseNumber(vinField.text.toString())
            val r1 = InputParsing.parseNumber(r1Field.text.toString())
            val r2 = InputParsing.parseNumber(r2Field.text.toString())
            if (vin == null || r1 == null || r2 == null) {
                resultView.text = "Vin, R1 aur R2 teeno bharo."
                return@actionButton
            }
            val vout = EngineeringAssistant.voltageDivider(vin, r1, r2)
            val current = EngineeringAssistant.voltageDividerCurrent(vin, r1, r2)
            resultView.text = if (vout == null || current == null) {
                "R1 + R2 zero nahi ho sakta. Resistances positive rakho."
            } else {
                block(listOf(vout, current))
            }
        })

        column.addView(JarvisUi.heading(context, "RC TIME CONSTANT"))
        rcResistanceField = JarvisUi.field(context, "R (ohm)")
        rcCapField = JarvisUi.field(context, "C (microfarad)")
        column.addView(rcResistanceField); column.addView(rcCapField)
        column.addView(JarvisUi.actionButton(context, "SOLVE τ", null, 0xFFFFC46B.toInt()) {
            val resistance = InputParsing.parseNumber(rcResistanceField.text.toString())
            val capacitance = InputParsing.parseNumber(rcCapField.text.toString())
            if (resistance == null || capacitance == null) {
                resultView.text = "R (ohm) aur C (microfarad) dono bharo."
                return@actionButton
            }
            val rc = EngineeringAssistant.rcTimeConstant(resistance, capacitance)
            resultView.text = if (rc == null) {
                "R aur C positive hone chahiye."
            } else {
                "τ = ${EngineeringAssistant.format(rc.tauSeconds, "s")}\n" +
                    "5τ (≈99.3% charge) = ${EngineeringAssistant.format(rc.fullChargeSeconds, "s")}\n" +
                    "Half charge = ${EngineeringAssistant.format(rc.halfChargeSeconds, "s")}\n\n" +
                    rc.formula + "\nAssumption: " + rc.assumption
            }
        })

        column.addView(JarvisUi.heading(context, "GEAR PAIR"))
        driverTeethField = JarvisUi.field(context, "Driver teeth")
        drivenTeethField = JarvisUi.field(context, "Driven teeth")
        rpmField = JarvisUi.field(context, "Input RPM")
        column.addView(driverTeethField); column.addView(drivenTeethField); column.addView(rpmField)
        column.addView(JarvisUi.actionButton(context, "SOLVE GEARS", null, 0xFF59E4B8.toInt()) {
            val driver = InputParsing.parseNumber(driverTeethField.text.toString())?.toInt()
            val driven = InputParsing.parseNumber(drivenTeethField.text.toString())?.toInt()
            val rpm = InputParsing.parseNumber(rpmField.text.toString())
            val gears = if (driver == null || driven == null || rpm == null) null
            else EngineeringAssistant.gearPair(driver, driven, rpm)
            resultView.text = if (gears == null) {
                "Teeth aur RPM positive poore number mein likho."
            } else {
                "Output RPM: ${EngineeringAssistant.format(gears.first, "rpm")}\n" +
                    "Gear ratio: ${EngineeringAssistant.format(gears.second, ":1")}\n" +
                    "Torque roughly ${EngineeringAssistant.format(gears.second, "×")} badhta hai (loss ignore).\n" +
                    "Formula: RPMout = RPMin ÷ (driven ÷ driver)"
            }
        })

        column.addView(JarvisUi.heading(context, "PROJECTILE (formula only)"))
        speedField = JarvisUi.field(context, "Speed (m/s)")
        angleField = JarvisUi.field(context, "Angle (degrees)")
        column.addView(speedField); column.addView(angleField)
        column.addView(JarvisUi.actionButton(context, "SOLVE RANGE", null, 0xFF7FD8F0.toInt()) {
            val speed = InputParsing.parseNumber(speedField.text.toString())
            val angle = InputParsing.parseNumber(angleField.text.toString())
            val shot = if (speed == null || angle == null) null
            else EngineeringAssistant.projectile(speed, angle)
            resultView.text = if (shot == null) {
                "Speed > 0 aur angle 0-90 ke beech (90 se kam) rakho."
            } else {
                "Range: ${EngineeringAssistant.format(shot.rangeMeters, "m")}\n" +
                    "Max height: ${EngineeringAssistant.format(shot.apexHeightMeters, "m")}\n" +
                    "Flight time: ${EngineeringAssistant.format(shot.flightSeconds, "s")}\n\n" +
                    shot.formula + "\nAssumption: " + shot.assumption
            }
        })

        column.addView(JarvisUi.heading(context, "TEMPERATURE"))
        tempValueField = JarvisUi.field(context, "Value (jaise 100)")
        tempFromField = JarvisUi.field(context, "From unit: C / F / K")
        tempToField = JarvisUi.field(context, "To unit: C / F / K")
        column.addView(tempValueField); column.addView(tempFromField); column.addView(tempToField)
        column.addView(JarvisUi.actionButton(context, "CONVERT TEMPERATURE", null, 0xFFB78CFF.toInt()) {
            val value = InputParsing.parseNumber(tempValueField.text.toString())
            val from = tempFromField.text.toString().trim()
            val to = tempToField.text.toString().trim()
            val result = if (value == null || from.isEmpty() || to.isEmpty()) null
            else EngineeringAssistant.convertTemperature(value, from, to)
            show(result, "Value aur units C, F ya K mein likho. Absolute zero se neeche allowed nahi.")
        })

        column.addView(JarvisUi.heading(context, "UNIT CONVERSION"))
        measureValueField = JarvisUi.field(context, "Value (jaise 1)")
        measureCategoryField = JarvisUi.field(context, "Category: length / mass / speed")
        measureFromField = JarvisUi.field(context, "From (km, m, kg, m/s...)")
        measureToField = JarvisUi.field(context, "To (m, cm, lb, km/h...)")
        column.addView(measureValueField); column.addView(measureCategoryField)
        column.addView(measureFromField); column.addView(measureToField)
        column.addView(JarvisUi.actionButton(context, "CONVERT UNITS", null, 0xFF59E4B8.toInt()) {
            val value = InputParsing.parseNumber(measureValueField.text.toString())
            val category = measureCategoryField.text.toString().trim()
            val from = measureFromField.text.toString().trim()
            val to = measureToField.text.toString().trim()
            val result = if (value == null || category.isEmpty() || from.isEmpty() || to.isEmpty()) null
            else EngineeringAssistant.convertMeasure(value, category, from, to)
            show(result, "Category length/mass/speed chuno aur valid units likho (mm, cm, m, km, inch, ft, mile, g, kg, ton, lb, oz, m/s, km/h, mph, knot).")
        })

        column.addView(JarvisUi.heading(context, "RESULT"))
        resultView = JarvisUi.body(context, "Koi calculation abhi nahi hui.")
        column.addView(JarvisUi.panel(context).apply { addView(resultView) })

        column.addView(JarvisUi.heading(context, "NOTE"))
        column.addView(JarvisUi.body(context,
            "Ye ideal textbook formulas hain. Real circuits mein tolerance, temperature, load aur " +
                "losses hote hain — final design ke liye datasheet aur safety margin check karo."
        ))

        AiExplain.attach(this, column, AiTaskPolicy.ENGINEERING, "CALCULATION AI SE SAMJHAO") {
            resultView.text.toString()
        }

        setContentView(JarvisUi.screen(context, column))
    }

    private fun show(result: EngineeringAssistant.Result?, fallback: String) {
        resultView.text = if (result == null) fallback else block(listOf(result))
    }

    private fun block(results: List<EngineeringAssistant.Result>): String = buildString {
        results.forEach { result ->
            appendLine(result.label + ": " + EngineeringAssistant.format(result.value, result.unit))
            appendLine("Formula: " + result.formula)
            appendLine("Assumption: " + result.assumption)
            appendLine()
        }
    }.trim()
}
