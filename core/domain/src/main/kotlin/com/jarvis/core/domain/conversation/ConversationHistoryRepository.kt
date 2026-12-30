package com.jarvis.core.domain.conversation

import com.jarvis.core.common.AppResult

/** Read-only access to locally persisted messages for a conversation. */
fun interface ConversationHistoryRepository {
    suspend fun getMessages(conversationId: ConversationId): AppResult<List<ChatMessage>>

    /** IDs ordered by most recently updated; empty default keeps older test fakes source-compatible. */
    suspend fun getConversationIds(): AppResult<List<ConversationId>> = AppResult.Success(emptyList())
}
