package com.example.teasteassement.fakes

import com.example.teasteassement.feature.chat.data.local.ChatMessageDao
import com.example.teasteassement.feature.chat.data.local.ChatMessageEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory Room DAO stand-in for repository tests. */
class FakeChatMessageDao : ChatMessageDao {
    val rows = MutableStateFlow<List<ChatMessageEntity>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<ChatMessageEntity>> = rows

    override suspend fun getRecent(limit: Int): List<ChatMessageEntity> = rows.value.takeLast(limit)

    override fun observeById(id: Long): Flow<ChatMessageEntity?> = rows.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun insert(entity: ChatMessageEntity): Long {
        val id = nextId++
        rows.value = rows.value + entity.copy(id = id)
        return id
    }

    override suspend fun getById(id: Long): ChatMessageEntity? = rows.value.firstOrNull { it.id == id }

    override suspend fun updateRestaurantsJson(id: Long, restaurantsJson: String) {
        rows.value = rows.value.map { if (it.id == id) it.copy(restaurantsJson = restaurantsJson) else it }
    }

    override suspend fun deleteById(id: Long) {
        rows.value = rows.value.filterNot { it.id == id }
    }

    override suspend fun clearAll() {
        rows.value = emptyList()
    }
}

/** A clock the test moves by hand (for cooldowns). */
class FakeClock(var nowValue: kotlin.time.Instant = TestTime.now) : kotlin.time.Clock {
    override fun now(): kotlin.time.Instant = nowValue
    fun advanceBy(duration: kotlin.time.Duration) {
        nowValue += duration
    }
}
