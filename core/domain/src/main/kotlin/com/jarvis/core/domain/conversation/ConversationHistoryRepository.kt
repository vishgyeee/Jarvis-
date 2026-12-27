package com.jarvis.core.domain.conversation

import com.jarvis.core.common.AppResult

/** Read-only access to locally persisted messages for a conversation. */
fun interface ConversationHistoryRepository {
    suspend fun getMessages(conversationId: ConversationId): AppResult<List<ChatMessage>>
}
