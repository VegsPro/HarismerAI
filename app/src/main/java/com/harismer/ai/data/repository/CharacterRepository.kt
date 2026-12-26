package com.harismer.ai.data.repository

import com.harismer.ai.data.SeedData
import com.harismer.ai.data.local.dao.CharacterDao
import com.harismer.ai.data.local.entity.CharacterEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CharacterRepository @Inject constructor(
    private val dao: CharacterDao
) {
    fun getAll(): Flow<List<CharacterEntity>> = dao.getAll()
    fun getFavorites(): Flow<List<CharacterEntity>> = dao.getFavorites()
    fun getUserCreated(): Flow<List<CharacterEntity>> = dao.getUserCreated()
    fun getByCategory(category: String): Flow<List<CharacterEntity>> = dao.getByCategory(category)
    fun search(query: String): Flow<List<CharacterEntity>> = dao.search(query)
    suspend fun getById(id: String): CharacterEntity? = dao.getById(id)

    suspend fun ensureSeeded() {
        val existing = dao.getAll().first()
        if (existing.isEmpty()) {
            dao.insertAll(SeedData.defaultCharacters())
        } else {
            // Refresh stock characters (avatars, copy) without wiping user-created ones
            SeedData.defaultCharacters().forEach { seed ->
                val cur = dao.getById(seed.id)
                if (cur == null) {
                    dao.insert(seed)
                } else if (!cur.isUserCreated && (cur.avatarUrl.isNullOrBlank() || cur.avatarUrl != seed.avatarUrl)) {
                    dao.insert(seed.copy(isFavorite = cur.isFavorite, chatCount = cur.chatCount))
                }
            }
        }
    }

    suspend fun save(character: CharacterEntity) = dao.insert(character)
    suspend fun setFavorite(id: String, fav: Boolean) = dao.setFavorite(id, fav)
    suspend fun incrementChatCount(id: String) = dao.incrementChatCount(id)
    suspend fun delete(character: CharacterEntity) = dao.delete(character)
}
