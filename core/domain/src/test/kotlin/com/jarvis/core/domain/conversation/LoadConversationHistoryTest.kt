package com.jarvis.core.domain.conversation

import com.jarvis.core.common.AppError
import com.jarvis.core.common.AppResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LoadConversationHistoryTest {
    @Test
    fun returnsPersistedMessages() = runBlocking {
        val conversationId = ConversationId("conversation-1")
        val expected = listOf(
            ChatMessage(
                id = MessageId("message-1"),
                conversationId = conversationId,
                role = MessageRole.USER,
                content = "Hello",
                createdAtEpochMillis = 10L
            )
        )
        val useCase = LoadConversationHistory(
            ConversationHistoryRepository { AppResult.Success(expected) }
        )
        assertEquals(AppResult.Success(expected), useCase(conversationId))
    }

    @Test
    fun propagatesStorageFailure() = runBlocking {
        val failure = AppError.Storage("History is unavailable.")
        val useCase = LoadConversationHistory(
            ConversationHistoryRepository { AppResult.Failure(failure) }
        )
        assertEquals(
            AppResult.Failure(failure),
            useCase(ConversationId("conversation-1"))
        )
    }
}
