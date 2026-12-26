package com.harismer.ai.data.repository

import com.harismer.ai.data.local.dao.*
import com.harismer.ai.data.local.entity.*
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepository @Inject constructor(
    private val chatDao: ChatDao,
    private val messageDao: MessageDao,
    private val memoryDao: MemoryDao,
    private val summaryDao: SummaryDao
) {
    fun getActiveChats(): Flow<List<ChatEntity>> = chatDao.getActive()
    fun getMessages(chatId: String): Flow<List<MessageEntity>> = messageDao.getByChat(chatId)
    fun getMemories(characterId: String): Flow<List<MemoryEntity>> = memoryDao.getByCharacter(characterId)

    suspend fun getOrCreateChat(characterId: String, characterName: String): ChatEntity {
        val existing = chatDao.getLatestForCharacter(characterId)
        if (existing != null && !existing.isArchived) return existing
        val chat = ChatEntity(
            id = UUID.randomUUID().toString(),
            characterId = characterId,
            title = characterName
        )
        chatDao.insert(chat)
        return chat
    }

    suspend fun addMessage(message: MessageEntity) = messageDao.insert(message)

    suspend fun updateMessageContent(id: String, content: String, streaming: Boolean) =
        messageDao.updateContent(id, content, streaming)

    suspend fun updateChatLastMessage(chatId: String, msg: String) =
        chatDao.updateLastMessage(chatId, msg.take(120), System.currentTimeMillis())

    suspend fun getRecentMessages(chatId: String, limit: Int = 20) =
        messageDao.getRecent(chatId, limit).reversed()

    suspend fun getTopMemories(characterId: String, limit: Int = 8) =
        memoryDao.getTop(characterId, limit)

    suspend fun getSummary(chatId: String) = summaryDao.get(chatId)

    suspend fun saveMemory(memory: MemoryEntity) = memoryDao.insert(memory)
    suspend fun deleteMemory(id: String) = memoryDao.deleteById(id)

    suspend fun clearMessages(chatId: String) = messageDao.deleteByChat(chatId)

    suspend fun deleteChat(chatId: String) {
        messageDao.deleteByChat(chatId)
        chatDao.deleteById(chatId)
    }

    suspend fun setPinned(id: String, pinned: Boolean) = chatDao.setPinned(id, pinned)
    suspend fun setArchived(id: String, archived: Boolean) = chatDao.setArchived(id, archived)
}
