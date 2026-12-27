package com.jarvis.core.data.conversation

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ConversationMessageEntity::class],
    version = 1,
    exportSchema = false
)
internal abstract class JarvisDatabase : RoomDatabase() {
    abstract fun conversationMessageDao(): ConversationMessageDao
}
