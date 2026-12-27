package com.jarvis

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Offline engineering formulas with the formula and assumptions shown next to every answer.
 * Every input is validated; invalid input returns null instead of a made-up number.
 */
object EngineeringAssistant {
    data class Result(
        val label: String,
        val value: Double,
        val unit: String,
        val formula: String,
        val assumption: String
    )

    data class Pair2(val first: Double, val second: Double)

    private fun finite(vararg values: Double) = values.all { it.isFinite() }

    /** Exactly two of voltage (V), current (A) or resistance (Ω) must be supplied. */
    fun ohmsLaw(voltage: Double?, current: Double?, resistance: Double?): Result? {
        val given = listOf(voltage, current, resistance).filterNotNull()
        if (given.size != 2) return null
        if (!finite(*given.toDoubleArray())) return null
        return when {
            voltage == null && current != null && resistance != null -> {
                if (current < 0 || resistance < 0) return null
                Result("Voltage", current * resistance, "V", "V = I × R", "Ideal resistor, no temperature effects.")
            }
            current == null && voltage != null && resistance != null -> {
                if (resistance <= 0) return null
                Result("Current", voltage / resistance, "A", "I = V ÷ R", "Ideal resistor, resistance constant.")
            }
            resistance == null && voltage != null && current != null -> {
                if (current == 0.0) return null
                Result("Resistance", voltage / current, "Ω", "R = V ÷ I", "Measured at steady DC current.")
            }
            else -> null
        }
    }

    fun electricalPower(voltage: Double, current: Double): Result? {
        if (!finite(voltage, current) || voltage < 0 || current < 0) return null
        return Result("Power", voltage * current, "W", "P = V × I", "DC or purely resistive AC load.")
    }

    fun voltageDivider(vin: Double, r1: Double, r2: Double): Result? {
        if (!finite(vin, r1, r2) || r1 < 0 || r2 < 0 || r1 + r2 == 0.0) return null
        return Result(
            "Output voltage",
            vin * r2 / (r1 + r2),
            "V",
            "Vout = Vin × R2 ÷ (R1 + R2)",
            "Unloaded divider; any load resistor changes the result."
        )
    }

    fun voltageDividerCurrent(vin: Double, r1: Double, r2: Double): Result? {
        if (!finite(vin, r1, r2) || r1 + r2 <= 0) return null
        return Result(
            "Divider current",
            vin / (r1 + r2),
            "A",
            "I = Vin ÷ (R1 + R2)",
            "Assumes a light load; heavy loads draw extra current."
        )
    }

    /** RC charging: time constant τ = R × C, plus 5τ (~99.3%) and half-charge time. */
    fun rcTimeConstant(resistanceOhms: Double, capacitanceMicroFarads: Double): GeometryTime? {
        if (!finite(resistanceOhms, capacitanceMicroFarads) ||
            resistanceOhms <= 0 || capacitanceMicroFarads <= 0
        ) return null
        val farads = capacitanceMicroFarads / 1_000_000.0
        val tau = resistanceOhms * farads
        return GeometryTime(
            tauSeconds = tau,
            fullChargeSeconds = 5 * tau,
            halfChargeSeconds = tau * 0.6931,
            formula = "τ = R × C; 5τ ≈ 99.3% charge; t½ = 0.693 × τ",
            assumption = "Ideal resistor and capacitor, constant DC source, no leakage."
        )
    }

    data class GeometryTime(
        val tauSeconds: Double,
        val fullChargeSeconds: Double,
        val halfChargeSeconds: Double,
        val formula: String,
        val assumption: String
    )

    /** Gear pair: output RPM and torque multiplier. */
    fun gearPair(driverTeeth: Int, drivenTeeth: Int, inputRpm: Double): Pair2? {
        if (driverTeeth <= 0 || drivenTeeth <= 0) return null
        if (!finite(inputRpm) || inputRpm <= 0) return null
        val ratio = drivenTeeth.toDouble() / driverTeeth
        return Pair2(first = inputRpm / ratio, second = ratio)
    }

    /** Ideal projectile: range, apex height and flight time on flat ground. */
    fun projectile(speedMps: Double, angleDegrees: Double): Projectile? {
        if (!finite(speedMps, angleDegrees)) return null
        if (speedMps <= 0 || angleDegrees <= 0 || angleDegrees >= 90) return null
        val radians = angleDegrees * PI / 180.0
        val g = 9.81
        val flight = 2 * speedMps * sin(radians) / g
        val apex = (speedMps * sin(radians)).pow(2) / (2 * g)
        val range = speedMps * speedMps * sin(2 * radians) / g
        return Projectile(flight, apex, range)
    }

    data class Projectile(val flightSeconds: Double, val apexHeightMeters: Double, val rangeMeters: Double) {
        val formula = "t = 2·v·sinθ ÷ g; h = (v·sinθ)² ÷ 2g; R = v²·sin2θ ÷ g"
        val assumption = "No air resistance, flat ground, g = 9.81 m/s²."
    }

    /** Unit conversion for the lengths, masses and temperatures people ask about most. */
    fun convertTemperature(value: Double, from: String, to: String): Result? {
        if (!value.isFinite()) return null
        val f = from.trim().uppercase()
        val t = to.trim().uppercase()
        if (f == t) return Result("Temperature", value, t, "Same unit", "No conversion applied.")
        val celsius = when (f) {
            "C" -> value
            "F" -> (value - 32.0) * 5.0 / 9.0
            "K" -> value - 273.15
            else -> return null
        }
        if (celsius < -273.15) return null
        val out = when (t) {
            "C" -> celsius
            "F" -> celsius * 9.0 / 5.0 + 32.0
            "K" -> celsius + 273.15
            else -> return null
        }
        return Result("Temperature", out, t, "°F = °C×9/5+32; K = °C+273.15", "Exact conversion, no rounding inside.")
    }

    /** Converts length in metres, mass in kilograms, or speed in m/s between common units. */
    fun convertMeasure(value: Double, category: String, from: String, to: String): Result? {
        if (!value.isFinite()) return null
        val factors = when (category.lowercase()) {
            "length" -> mapOf(
                "mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0,
                "inch" to 0.0254, "ft" to 0.3048, "mile" to 1609.344
            )
            "mass" -> mapOf(
                "g" to 0.001, "kg" to 1.0, "ton" to 1000.0, "lb" to 0.45359237, "oz" to 0.028349523
            )
            "speed" -> mapOf(
                "m/s" to 1.0, "km/h" to (1000.0 / 3600.0), "mph" to 0.44704, "knot" to 0.514444
            )
            else -> return null
        }
        val fromFactor = factors[from.trim().lowercase()] ?: return null
        val toFactor = factors[to.trim().lowercase()] ?: return null
        val base = value * fromFactor
        return Result(
            "Converted value", base / toFactor, to.trim(),
            "value × (from factor ÷ to factor)", "Standard unit definitions."
        )
    }

    /** Formats a result in a compact, readable way for dialogs and speech. */
    fun format(value: Double, unit: String): String {
        val rounded = if (kotlin.math.abs(value) >= 1000) {
            String.format(java.util.Locale.US, "%.1f", value)
        } else {
            String.format(java.util.Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
        return "$rounded $unit"
    }
}
