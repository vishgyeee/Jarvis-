package com.jarvis.core.data.conversation

import com.jarvis.core.common.AppError
import com.jarvis.core.common.AppResult
import com.jarvis.core.domain.conversation.ChatMessage
import com.jarvis.core.domain.conversation.ConversationId
import com.jarvis.core.domain.conversation.ConversationHistoryRepository
import com.jarvis.core.domain.conversation.ConversationRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomConversationRepository @Inject constructor(
    private val database: JarvisDatabase
) : ConversationRepository, ConversationHistoryRepository {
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

    override suspend fun deleteConversation(
        conversationId: ConversationId
    ): AppResult<Unit> {
        return try {
            database.conversationMessageDao().deleteForConversation(conversationId.value)
            AppResult.Success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            AppResult.Failure(
                AppError.Storage("Jarvis could not clear this conversation history.")
            )
        }
    }

    override suspend fun getConversationIds(): AppResult<List<ConversationId>> {
        return try {
            AppResult.Success(database.conversationMessageDao().getConversationIds().map(::ConversationId))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            AppResult.Failure(AppError.Storage("Jarvis could not list saved conversations."))
        }
    }

    override suspend fun getMessages(
        conversationId: ConversationId
    ): AppResult<List<ChatMessage>> {
        return try {
            val messages = database.conversationMessageDao()
                .getForConversation(conversationId.value)
                .map(ConversationMessageEntity::toDomain)
            AppResult.Success(messages)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            AppResult.Failure(
                AppError.Storage("Jarvis could not load this conversation history.")
            )
        }
    }
}
