package com.jarvis

/**
 * Lenient parsing for the analysis and simulation screens. Kept free of Android imports so it
 * can be unit-tested. Nothing here touches the network or storage.
 */
object InputParsing {
    const val MAX_VALUES = 500
    const val MAX_INPUT_LENGTH = 4000

    /** Splits on commas, spaces, semicolons, newlines and tabs; returns null if nothing parses. */
    fun parseNumbers(text: String): List<Double>? {
        if (text.length > MAX_INPUT_LENGTH) return null
        val parts = text.split(Regex("[,;\\s]+")).filter { it.isNotBlank() }
        val values = ArrayList<Double>()
        for (part in parts) {
            val cleaned = part.replace("₹", "").replace("$", "").replace("%", "").replace("_", "")
            val value = cleaned.toDoubleOrNull() ?: return null
            if (!value.isFinite()) return null
            values.add(value)
            if (values.size >= MAX_VALUES) break
        }
        return values.takeIf { it.isNotEmpty() }
    }

    fun parseNumber(text: String, fallback: Double? = null): Double? {
        val cleaned = text.trim()
            .replace("₹", "")
            .replace("$", "")
            .replace("%", "")
            .replace(",", "")
            .replace("_", "")
        if (cleaned.isEmpty()) return fallback
        val value = cleaned.toDoubleOrNull() ?: return null
        return if (value.isFinite()) value else null
    }

    /** Whole number within [min]..[max], else the fallback. */
    fun parseCount(text: String, min: Int, max: Int, fallback: Int): Int {
        val value = parseNumber(text) ?: return fallback
        return value.toInt().coerceIn(min, max)
    }

    /** "12 months" / "12 mahine" / "2 saal" → months. Returns null when unreadable. */
    fun parseDurationMonths(text: String): Int? {
        val clean = text.trim().lowercase()
        if (clean.isEmpty()) return null
        val numberPart = clean.takeWhile { it.isDigit() || it == '.' }
        val amount = numberPart.toDoubleOrNull() ?: return null
        val months = when {
            clean.contains("saal") || clean.contains("year") -> amount * 12
            clean.contains("week") || clean.contains("hafte") -> amount / 4.345
            else -> amount
        }.toInt()
        return months.takeIf { it in 1..ScenarioSimulator.MAX_MONTHS }
    }

    /** Shortens long user text for display in cards. */
    fun abbreviate(text: String, maxChars: Int = 80): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.length <= maxChars) return clean
        return clean.take(maxChars).substringBeforeLast(' ') + "..."
    }
}
