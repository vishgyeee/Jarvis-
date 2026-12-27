package com.jarvis.core.domain.conversation

import com.jarvis.core.common.AppError
import com.jarvis.core.common.AppResult

/** Records a validated user message; AI response generation is a separate operation. */
class RecordUserMessage(
    private val repository: ConversationRepository,
    private val idGenerator: MessageIdGenerator,
    private val clock: EpochMillisClock
) {
    suspend operator fun invoke(
        conversationId: ConversationId,
        content: String
    ): AppResult<ChatMessage> {
        if (content.isBlank()) {
            return AppResult.Failure(AppError.Validation("Message cannot be empty."))
        }
        if (content.length > MAX_MESSAGE_LENGTH) {
            return AppResult.Failure(
                AppError.Validation("Message is too long. The limit is $MAX_MESSAGE_LENGTH characters.")
            )
        }
        val timestamp = clock.now()
        if (timestamp < 0L) {
            return AppResult.Failure(AppError.Unexpected("The device clock returned an invalid time."))
        }
        val message = ChatMessage(
            id = idGenerator.nextId(),
            conversationId = conversationId,
            role = MessageRole.USER,
            content = content,
            createdAtEpochMillis = timestamp
        )
        return when (val result = repository.addMessage(message)) {
            is AppResult.Success -> AppResult.Success(message)
            is AppResult.Failure -> AppResult.Failure(result.error)
        }
    }

    private companion object { const val MAX_MESSAGE_LENGTH = 10_000 }
}
