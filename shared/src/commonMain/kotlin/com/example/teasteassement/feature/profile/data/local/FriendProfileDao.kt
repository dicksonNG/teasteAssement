package com.example.teasteassement.feature.profile.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FriendProfileDao {
    /** Inserts, or replaces the row with the same id. */
    @Upsert
    suspend fun upsert(entity: FriendProfileEntity): Long

    @Query("SELECT * FROM friend_profiles ORDER BY nickname COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<FriendProfileEntity>>

    @Query("SELECT * FROM friend_profiles WHERE nickname = :nickname LIMIT 1")
    suspend fun findByNickname(nickname: String): FriendProfileEntity?

    @Query("DELETE FROM friend_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}
