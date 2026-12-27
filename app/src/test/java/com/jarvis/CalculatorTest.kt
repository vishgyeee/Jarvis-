package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorTest {
    @Test fun addsSpokenNumbers() {
        assertEquals("42", Calculator.evaluate("25 plus 17"))
        assertEquals("17", Calculator.evaluate("kitna hota hai 8 plus 9"))
        assertEquals("1001", Calculator.evaluate("1,000 plus 1"))
    }

    @Test fun subtractsMultipliesAndDivides() {
        assertEquals("55", Calculator.evaluate("100 minus 45"))
        assertEquals("48", Calculator.evaluate("12 times 4"))
        assertEquals("12", Calculator.evaluate("144 divided by 12"))
    }

    @Test fun supportsHinglishOperators() {
        assertEquals("25", Calculator.evaluate("20 jod 5"))
        assertEquals("100", Calculator.evaluate("50 guna 2"))
        assertEquals("25", Calculator.evaluate("100 bhag 4"))
        assertEquals("45", Calculator.evaluate("15 into 3"))
    }

    @Test fun respectsPrecedenceAndBrackets() {
        assertEquals("14", Calculator.evaluate("2+3*4"))
        assertEquals("20", Calculator.evaluate("(2+3)*4"))
    }

    @Test fun supportsPercentagesAndDecimals() {
        assertEquals("25", Calculator.evaluate("10 percent of 250"))
        assertEquals("10", Calculator.evaluate("7.5 plus 2.5"))
        assertEquals("2.5", Calculator.evaluate("10 divided by 4"))
    }

    @Test fun nonArithmeticTextIsNotAnswered() {
        assertNull(Calculator.evaluate("hello jarvis"))
        assertNull(Calculator.evaluate("call mom"))
        assertNull(Calculator.evaluate("torch on"))
        assertNull(Calculator.evaluate("open whatsapp"))
    }

    @Test fun invalidOrOverflowingCalculationsReturnNull() {
        assertNull(Calculator.evaluate("5 divided by 0"))
        assertNull(Calculator.evaluate("1000000000 times 1000000000"))
        assertNull(Calculator.evaluate("2 plus plus plus"))
        assertNull(Calculator.evaluate("(2+3"))
    }
}
