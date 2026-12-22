package com.example.teasteassement.feature.chat.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp_millis ASC, id ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    /** The most recent [limit] messages, returned oldest first (for AI context). */
    @Query(
        """
        SELECT * FROM (
            SELECT * FROM chat_messages ORDER BY timestamp_millis DESC, id DESC LIMIT :limit
        ) ORDER BY timestamp_millis ASC, id ASC
        """
    )
    suspend fun getRecent(limit: Int): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE id = :id")
    fun observeById(id: Long): Flow<ChatMessageEntity?>

    @Insert
    suspend fun insert(entity: ChatMessageEntity): Long

    @Query("SELECT * FROM chat_messages WHERE id = :id")
    suspend fun getById(id: Long): ChatMessageEntity?

    @Query("UPDATE chat_messages SET restaurants_json = :restaurantsJson WHERE id = :id")
    suspend fun updateRestaurantsJson(id: Long, restaurantsJson: String)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}
