package com.jarvis.core.common

/**
 * Explicit result type for operations that may fail for expected runtime reasons.
 *
 * Expected failures are represented as data; callers must handle them instead of
 * relying on swallowed exceptions or nullable success values.
 */
sealed interface AppResult<out T> {

    data class Success<T>(val value: T) : AppResult<T>

    data class Failure(val error: AppError) : AppResult<Nothing>

    inline fun <R> fold(
        onSuccess: (T) -> R,
        onFailure: (AppError) -> R
    ): R = when (this) {
        is Success -> onSuccess(value)
        is Failure -> onFailure(error)
    }

    inline fun <R> map(transform: (T) -> R): AppResult<R> = when (this) {
        is Success -> Success(transform(value))
        is Failure -> this
    }

    fun getOrNull(): T? = when (this) {
        is Success -> value
        is Failure -> null
    }
}

/**
 * Safe, user-displayable error metadata. Raw exception messages and stack traces
 * should be retained only in internal logs, never shown directly to users.
 */
sealed interface AppError {
    val userMessage: String
    val retryable: Boolean

    data class Validation(
        override val userMessage: String
    ) : AppError {
        override val retryable: Boolean = false
    }

    data class Network(
        override val userMessage: String,
        override val retryable: Boolean
    ) : AppError

    data class Storage(
        override val userMessage: String
    ) : AppError {
        override val retryable: Boolean = false
    }

    data class Unexpected(
        override val userMessage: String = "Something went wrong. Please try again."
    ) : AppError {
        override val retryable: Boolean = false
    }
}
