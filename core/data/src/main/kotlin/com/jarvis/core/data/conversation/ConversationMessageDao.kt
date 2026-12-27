package com.jarvis.core.data.conversation

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ConversationMessageDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(message: ConversationMessageEntity)

    @Query(
        """
        SELECT * FROM conversation_messages
        WHERE conversation_id = :conversationId
        ORDER BY created_at_epoch_millis ASC, message_id ASC
        """
    )
    suspend fun getForConversation(conversationId: String): List<ConversationMessageEntity>

    @Query("SELECT conversation_id FROM conversation_messages GROUP BY conversation_id ORDER BY MAX(created_at_epoch_millis) DESC")
    suspend fun getConversationIds(): List<String>

    @Query("DELETE FROM conversation_messages WHERE conversation_id = :conversationId")
    suspend fun deleteForConversation(conversationId: String)

    @Query("DELETE FROM conversation_messages")
    suspend fun deleteAll()
}
