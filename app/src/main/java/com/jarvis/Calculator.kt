package com.jarvis

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Offline spoken-arithmetic helper for English, Hindi and Hinglish.
 * Pure Kotlin (no Android APIs, no network) so it is unit-testable on the JVM.
 */
object Calculator {
    /** Either [value] or [error] is set. */
    data class Outcome(val value: Double?, val error: String?)

    private const val MAX_LENGTH = 160
    private const val DEVANAGARI_DIGITS = "०१२३४५६७८९"

    private val operatorWords = mapOf(
        "plus" to "+", "add" to "+", "jod" to "+", "jodo" to "+",
        "प्लस" to "+", "जोड़" to "+", "जोड़ो" to "+", "जोड़ें" to "+",
        "minus" to "-", "subtract" to "-", "ghata" to "-", "ghatao" to "-",
        "माइनस" to "-", "घटा" to "-", "घटाओ" to "-",
        "times" to "*", "multiply" to "*", "into" to "*", "guna" to "*", "gunaa" to "*",
        "x" to "*", "गुना" to "*", "टाइम्स" to "*",
        "divide" to "/", "bhaag" to "/", "bhag" to "/", "भाग" to "/"
    )

    private val numberWords = mapOf(
        "zero" to "0", "one" to "1", "two" to "2", "three" to "3", "four" to "4",
        "five" to "5", "six" to "6", "seven" to "7", "eight" to "8", "nine" to "9", "ten" to "10",
        "ek" to "1", "do" to "2", "teen" to "3", "char" to "4", "chaar" to "4",
        "paanch" to "5", "panch" to "5", "chhe" to "6", "saat" to "7", "aath" to "8",
        "nau" to "9", "das" to "10",
        "एक" to "1", "दो" to "2", "तीन" to "3", "चार" to "4", "पांच" to "5", "पाँच" to "5",
        "छह" to "6", "सात" to "7", "आठ" to "8", "नौ" to "9", "दस" to "10"
    )

    private val triggerWords = listOf(
        "calculate", "calculator", "hisab", "hisaab", "हिसाब", "kitna hota", "kitne hote",
        "कितना होता", "equals", "percent", "pratishat", "प्रतिशत"
    )

    private val percentOf = Regex(
        "(\\d+(?:\\.\\d+)?)\\s*(?:percent|pratishat|प्रतिशत|%)\\s*(?:of|ka|ki|ke|का|की|के)\\s*(\\d+(?:\\.\\d+)?)"
    )

    /**
     * Returns null when the speech is not arithmetic (so other commands/AI can handle it),
     * otherwise the computed value or a friendly error such as division by zero.
     */
    fun fromSpeech(spoken: String): Outcome? {
        if (spoken.isBlank() || spoken.length > MAX_LENGTH) return null
        var text = spoken.lowercase(Locale.ROOT)
        text = text.map { ch ->
            val index = DEVANAGARI_DIGITS.indexOf(ch)
            if (index >= 0) '0' + index else ch
        }.joinToString("")
        // Dates such as 10/12/2026 are not division problems.
        if (Regex("\\d+/\\d+/\\d+").containsMatchIn(text)) return null
        text = text.replace("per cent", "percent")
        text = percentOf.replace(text, "($1/100)*$2")
        text = text.replace("multiplied by", "times")
            .replace("divided by", "divide")
            .replace("divide by", "divide")

        var hasOperatorWord = false
        val rebuilt = text.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ") { token ->
            val bare = token.trim('?', '!', ',', ':', ';')
            val op = operatorWords[bare]
            if (op != null) hasOperatorWord = true
            op ?: numberWords[bare] ?: token
        }
        val hasSymbol = rebuilt.any { it == '+' || it == '*' || it == '/' } || rebuilt.contains(" - ")
        val hasTrigger = triggerWords.any { text.contains(it) }
        if (!hasOperatorWord && !hasSymbol && !hasTrigger) return null

        val expression = rebuilt.filter { it.isDigit() || it in "+-*/(). " }.trim()
        if (expression.none { it.isDigit() } || expression.length > MAX_LENGTH) return null
        return try {
            val value = Parser(expression).parse()
            if (value.isNaN() || value.isInfinite()) Outcome(null, "Result bahut bada hai, Boss.")
            else Outcome(value, null)
        } catch (_: ArithmeticException) {
            Outcome(null, "Zero se bhaag nahi ho sakta, Boss.")
        } catch (_: Exception) {
            null
        }
    }

    /** Plain, locale-independent number text with at most four decimals. */
    fun format(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "?"
        return BigDecimal(value).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun parse(): Double {
            val value = expression()
            skip()
            if (pos != s.length) throw IllegalArgumentException("Unexpected input")
            return value
        }

        private fun skip() {
            while (pos < s.length && s[pos] == ' ') pos++
        }

        private fun accept(c: Char): Boolean {
            skip()
            if (pos < s.length && s[pos] == c) {
                pos++
                return true
            }
            return false
        }

        private fun expression(): Double {
            var value = term()
            while (true) {
                value = when {
                    accept('+') -> value + term()
                    accept('-') -> value - term()
                    else -> return value
                }
            }
        }

        private fun term(): Double {
            var value = factor()
            while (true) {
                value = when {
                    accept('*') -> value * factor()
                    accept('/') -> {
                        val divisor = factor()
                        if (divisor == 0.0) throw ArithmeticException("Division by zero")
                        value / divisor
                    }
                    else -> return value
                }
            }
        }

        private fun factor(): Double {
            if (accept('-')) return -factor()
            if (accept('+')) return factor()
            if (accept('(')) {
                val inner = expression()
                if (!accept(')')) throw IllegalArgumentException("Missing )")
                return inner
            }
            return number()
        }

        private fun number(): Double {
            skip()
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (start == pos) throw IllegalArgumentException("Number expected")
            return s.substring(start, pos).toDouble()
        }
    }
}
