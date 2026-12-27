package com.jarvis.core.data.conversation

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.jarvis.core.domain.conversation.ChatMessage
import com.jarvis.core.domain.conversation.ConversationId
import com.jarvis.core.domain.conversation.MessageId
import com.jarvis.core.domain.conversation.MessageRole

@Entity(tableName = "conversation_messages")
internal data class ConversationMessageEntity(
    @PrimaryKey
    @ColumnInfo(name = "message_id")
    val messageId: String,
    @ColumnInfo(name = "conversation_id", index = true)
    val conversationId: String,
    val role: String,
    val content: String,
    @ColumnInfo(name = "created_at_epoch_millis", index = true)
    val createdAtEpochMillis: Long
)

internal fun ChatMessage.toEntity() = ConversationMessageEntity(
    messageId = id.value,
    conversationId = conversationId.value,
    role = role.name,
    content = content,
    createdAtEpochMillis = createdAtEpochMillis
)

internal fun ConversationMessageEntity.toDomain() = ChatMessage(
    id = MessageId(messageId),
    conversationId = ConversationId(conversationId),
    role = MessageRole.valueOf(role),
    content = content,
    createdAtEpochMillis = createdAtEpochMillis
)
