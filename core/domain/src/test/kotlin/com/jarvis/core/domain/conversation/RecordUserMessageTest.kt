package com.jarvis.core.domain.conversation

import com.jarvis.core.common.AppError
import com.jarvis.core.common.AppResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordUserMessageTest {
    private val conversationId = ConversationId("conversation-1")
    private val generatedId = MessageId("message-1")

    @Test
    fun recordsUserMessageWithInjectedIdAndTimestamp() = runBlocking {
        var saved: ChatMessage? = null
        val useCase = RecordUserMessage(
            repository = ConversationRepository { message ->
                saved = message
                AppResult.Success(Unit)
            },
            idGenerator = MessageIdGenerator { generatedId },
            clock = EpochMillisClock { 1234L }
        )
        val result = useCase(conversationId, "Hello Jarvis")
        assertTrue(result is AppResult.Success)
        assertEquals(generatedId, saved?.id)
        assertEquals(conversationId, saved?.conversationId)
        assertEquals(MessageRole.USER, saved?.role)
        assertEquals("Hello Jarvis", saved?.content)
        assertEquals(1234L, saved?.createdAtEpochMillis)
    }

    @Test
    fun rejectsBlankMessageWithoutWriting() = runBlocking {
        var writeAttempted = false
        val useCase = RecordUserMessage(
            repository = ConversationRepository {
                writeAttempted = true
                AppResult.Success(Unit)
            },
            idGenerator = MessageIdGenerator { generatedId },
            clock = EpochMillisClock { 1234L }
        )
        val result = useCase(conversationId, "   ")
        assertTrue(result is AppResult.Failure)
        assertTrue((result as AppResult.Failure).error is AppError.Validation)
        assertEquals(false, writeAttempted)
    }

    @Test
    fun propagatesRepositoryFailure() = runBlocking {
        val failure = AppError.Storage("Could not save the message.")
        val useCase = RecordUserMessage(
            repository = ConversationRepository { AppResult.Failure(failure) },
            idGenerator = MessageIdGenerator { generatedId },
            clock = EpochMillisClock { 1234L }
        )
        val result = useCase(conversationId, "Hello")
        assertEquals(AppResult.Failure(failure), result)
    }
}
