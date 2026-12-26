package com.harismer.ai.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "characters")
data class CharacterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val shortDescription: String,
    val longDescription: String,
    val personality: String,
    val scenario: String,
    val greeting: String,
    val instructions: String,
    val categories: String, // comma-separated
    val avatarUrl: String? = null,
    val avatarColor: Long = 0xFF0EA5E9,
    val isFavorite: Boolean = false,
    val isUserCreated: Boolean = false,
    val visibility: String = "public", // public, private, unlisted
    val chatCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey val id: String,
    val characterId: String,
    val title: String,
    val lastMessage: String = "",
    val lastActivity: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
    val isArchived: Boolean = false
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val role: String, // user, assistant, system
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val isStreaming: Boolean = false
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey val id: String,
    val characterId: String,
    val content: String,
    val importance: Int = 1,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "conversation_summaries")
data class SummaryEntity(
    @PrimaryKey val chatId: String,
    val summary: String,
    val updatedAt: Long = System.currentTimeMillis()
)
