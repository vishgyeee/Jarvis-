package com.jarvis.core.domain.conversation

import com.jarvis.core.common.AppResult

/** Domain-facing persistence contract; platform and database details stay outside. */
fun interface ConversationRepository {
    suspend fun addMessage(message: ChatMessage): AppResult<Unit>

    /** Removes locally stored messages for the selected conversation. */
    suspend fun deleteConversation(conversationId: ConversationId): AppResult<Unit> =
        AppResult.Success(Unit)
}

fun interface MessageIdGenerator { fun nextId(): MessageId }
fun interface EpochMillisClock { fun now(): Long }
