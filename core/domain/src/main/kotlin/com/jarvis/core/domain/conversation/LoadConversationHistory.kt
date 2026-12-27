package com.jarvis.core.domain.conversation

import com.jarvis.core.common.AppResult

/** Loads the persisted conversation history without inventing missing messages. */
class LoadConversationHistory(
    private val repository: ConversationHistoryRepository
) {
    suspend operator fun invoke(
        conversationId: ConversationId
    ): AppResult<List<ChatMessage>> = repository.getMessages(conversationId)
}
