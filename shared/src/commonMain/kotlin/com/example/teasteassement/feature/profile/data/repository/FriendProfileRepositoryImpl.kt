package com.example.teasteassement.feature.profile.data.repository

import com.example.teasteassement.feature.profile.data.local.FriendProfileDao
import com.example.teasteassement.feature.profile.data.local.toDomain
import com.example.teasteassement.feature.profile.data.local.toEntity
import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.repository.FriendProfileRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.time.Clock

class FriendProfileRepositoryImpl(
    private val dao: FriendProfileDao,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock = Clock.System,
) : FriendProfileRepository {

    override fun observeFriends(): Flow<List<FriendProfile>> =
        dao.observeAll().map { rows -> rows.mapNotNull { it.toDomain() } }

    override suspend fun saveFriend(profile: ShareableTasteProfile): FriendProfile = withContext(ioDispatcher) {
        val nickname = profile.nickname.trim()
        require(nickname.isNotEmpty()) { "A friend needs a nickname" }
        // Same nickname → update that friend instead of adding a duplicate.
        val existingId = dao.findByNickname(nickname)?.id ?: 0L
        val now = clock.now().toEpochMilliseconds()
        val entity = profile.copy(nickname = nickname).toEntity(id = existingId, updatedAtMillis = now)
        val insertedId = dao.upsert(entity)
        // @Upsert returns -1 when it updated an existing row.
        val id = if (existingId != 0L) existingId else insertedId
        FriendProfile(id = id, nickname = nickname, profile = profile.copy(nickname = nickname), updatedAtMillis = now)
    }

    override suspend fun deleteFriend(id: Long) = withContext(ioDispatcher) { dao.deleteById(id) }
}
