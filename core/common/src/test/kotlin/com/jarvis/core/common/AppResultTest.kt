package com.jarvis.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppResultTest {

    @Test
    fun mapTransformsSuccessfulValues() {
        val result = AppResult.Success(21).map { it * 2 }

        assertEquals(AppResult.Success(42), result)
    }

    @Test
    fun mapPreservesFailureWithoutRunningTransform() {
        val expected = AppError.Network("Connection unavailable", retryable = true)
        var transformed = false

        val result = AppResult.Failure(expected).map {
            transformed = true
            it.toString()
        }

        assertEquals(AppResult.Failure(expected), result)
        assertTrue(!transformed)
    }

    @Test
    fun foldCallsFailureHandlerForFailure() {
        val result = AppResult.Failure(AppError.Validation("Invalid input"))
        val message = result.fold(
            onSuccess = { "success" },
            onFailure = { it.userMessage }
        )

        assertEquals("Invalid input", message)
    }

    @Test
    fun getOrNullDoesNotExposeFailureAsValue() {
        assertNull(AppResult.Failure(AppError.Unexpected()).getOrNull())
    }
}
