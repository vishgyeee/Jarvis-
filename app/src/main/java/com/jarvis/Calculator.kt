package com.jarvis

import kotlin.math.abs
import kotlin.math.round

/**
 * Small, offline arithmetic helper for spoken English/Hinglish commands.
 *
 * Only plain arithmetic is accepted; text that is not a calculation returns `null` so the
 * caller can hand the sentence to the AI instead of answering nonsense.
 */
object Calculator {
    private const val MAX_ABS_RESULT = 1.0e12

    private val phraseOperators = listOf(
        "divided by" to "/",
        "divide by" to "/",
        "multiplied by" to "*",
        "multiply by" to "*",
        "percent of" to "*0.01*",
        "percent" to "*0.01",
        "pratishat" to "*0.01",
        "into" to "*",
        "times" to "*",
        "guna" to "*",
        "गुणा" to "*",
        "plus" to "+",
        "jod" to "+",
        "जोड़" to "+",
        "add" to "+",
        "minus" to "-",
        "ghata" to "-",
        "घटा" to "-",
        "subtract" to "-",
        "bhag" to "/",
        "भाग" to "/"
    )

    private val fillerWords = listOf(
        "kitna", "kitne", "kitni", "hota", "hoti", "hoga", "hai", "hain", "calculate",
        "calculation", "karo", "kardo", "batao", "bata", "jawab", "answer", "equals",
        "equal", "to", "barabar", "total", "what", "whats", "is", "the", "please", "jarvis",
        "boss", "of", "result", "value", "kya"
    )

    /** Returns a formatted answer for a spoken calculation, or `null` when it is not arithmetic. */
    fun evaluate(spoken: String): String? {
        if (spoken.none { it.isDigit() }) return null
        var text = spoken.lowercase()
            .replace(",", "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (text.isEmpty()) return null

        for ((phrase, symbol) in phraseOperators) {
            text = text.replace(Regex("\\b" + Regex.escape(phrase) + "\\b"), " $symbol ")
        }
        text = text.replace(Regex("\\bx\\b"), " * ")
        for (word in fillerWords) {
            text = text.replace(Regex("\\b" + Regex.escape(word) + "\\b"), " ")
        }
        text = text.replace(Regex("\\s+"), " ").trim()

        if (text.any { it.isLetter() }) return null
        if (text.none { it in "+-*/" }) return null
        if (text.any { it !in "0123456789.+-*/() " }) return null

        val value = try {
            Parser(text).parse()
        } catch (_: IllegalArgumentException) {
            return null
        } catch (_: ArithmeticException) {
            return null
        }
        if (!value.isFinite() || abs(value) > MAX_ABS_RESULT) return null
        return format(value)
    }

    internal fun format(value: Double): String {
        val rounded = round(value)
        if (abs(value - rounded) < 1e-9 && abs(rounded) < 1e15) {
            return rounded.toLong().toString()
        }
        return String.format(java.util.Locale.US, "%.6f", value)
            .trimEnd('0')
            .trimEnd('.')
    }

    /** Recursive-descent parser for +, -, *, / and parentheses with normal precedence. */
    private class Parser(private val input: String) {
        private var index = 0

        fun parse(): Double {
            val value = expression()
            skipSpaces()
            if (index != input.length) throw IllegalArgumentException("Unexpected input")
            return value
        }

        private fun expression(): Double {
            var value = term()
            while (true) {
                skipSpaces()
                val operator = peek() ?: return value
                if (operator != '+' && operator != '-') return value
                index++
                val right = term()
                value = if (operator == '+') value + right else value - right
            }
        }

        private fun term(): Double {
            var value = factor()
            while (true) {
                skipSpaces()
                val operator = peek() ?: return value
                if (operator != '*' && operator != '/') return value
                index++
                val right = factor()
                if (operator == '/' && right == 0.0) throw ArithmeticException("Division by zero")
                value = if (operator == '*') value * right else value / right
            }
        }

        private fun factor(): Double {
            skipSpaces()
            val current = peek() ?: throw IllegalArgumentException("Missing value")
            when (current) {
                '(' -> {
                    index++
                    val value = expression()
                    skipSpaces()
                    if (peek() != ')') throw IllegalArgumentException("Missing closing bracket")
                    index++
                    return value
                }
                '-' -> {
                    index++
                    return -factor()
                }
                '+' -> {
                    index++
                    return factor()
                }
            }
            return number()
        }

        private fun number(): Double {
            skipSpaces()
            val start = index
            while (index < input.length && (input[index].isDigit() || input[index] == '.')) index++
            if (start == index) throw IllegalArgumentException("Expected a number")
            return input.substring(start, index).toDouble()
        }

        private fun peek(): Char? = if (index < input.length) input[index] else null

        private fun skipSpaces() {
            while (index < input.length && input[index] == ' ') index++
        }
    }
}
