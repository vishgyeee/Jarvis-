package com.jarvis.core.data.di

import android.content.Context
import androidx.room.Room
import com.jarvis.core.data.conversation.JarvisDatabase
import com.jarvis.core.data.conversation.RoomConversationRepository
import com.jarvis.core.domain.conversation.ConversationRepository
import com.jarvis.core.domain.conversation.ConversationHistoryRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ConversationRepositoryBindingModule {
    @Binds
    @Singleton
    abstract fun bindConversationRepository(
        implementation: RoomConversationRepository
    ): ConversationRepository

    @Binds
    @Singleton
    abstract fun bindConversationHistoryRepository(
        implementation: RoomConversationRepository
    ): ConversationHistoryRepository
}

@Module
@InstallIn(SingletonComponent::class)
object ConversationDatabaseModule {
    @Provides
    @Singleton
    fun provideJarvisDatabase(
        @ApplicationContext context: Context
    ): JarvisDatabase = Room.databaseBuilder(
        context,
        JarvisDatabase::class.java,
        "jarvis-conversations.db"
    ).build()
}
