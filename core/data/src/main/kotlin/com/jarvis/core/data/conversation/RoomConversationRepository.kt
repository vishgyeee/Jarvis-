package com.jarvis.core.data.conversation

import com.jarvis.core.common.AppError
import com.jarvis.core.common.AppResult
import com.jarvis.core.domain.conversation.ChatMessage
import com.jarvis.core.domain.conversation.ConversationRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class RoomConversationRepository @Inject constructor(
    private val database: JarvisDatabase
) : ConversationRepository {
    override suspend fun addMessage(message: ChatMessage): AppResult<Unit> {
        return try {
            database.conversationMessageDao().insert(message.toEntity())
            AppResult.Success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            AppResult.Failure(
                AppError.Storage("Jarvis could not save this conversation message.")
            )
        }
    }
}
