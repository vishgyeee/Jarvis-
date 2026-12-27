package com.jarvis.core.domain.conversation

@JvmInline
value class ConversationId(val value: String) {
    init { require(value.isNotBlank()) { "Conversation ID must not be blank." } }
}

@JvmInline
value class MessageId(val value: String) {
    init { require(value.isNotBlank()) { "Message ID must not be blank." } }
}

enum class MessageRole { USER, ASSISTANT, SYSTEM }

/** Immutable domain message; timestamps are Unix epoch milliseconds. */
data class ChatMessage(
    val id: MessageId,
    val conversationId: ConversationId,
    val role: MessageRole,
    val content: String,
    val createdAtEpochMillis: Long
) {
    init {
        require(content.isNotBlank()) { "Message content must not be blank." }
        require(createdAtEpochMillis >= 0L) { "Message timestamp cannot be negative." }
    }
}
