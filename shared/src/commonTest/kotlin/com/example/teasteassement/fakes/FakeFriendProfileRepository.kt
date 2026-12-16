package com.example.teasteassement.fakes

import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.repository.FriendProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory friends list; same-nickname saves update in place, like the Room implementation. */
class FakeFriendProfileRepository(initial: List<FriendProfile> = emptyList()) : FriendProfileRepository {
    val friends = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1

    override fun observeFriends(): Flow<List<FriendProfile>> = friends

    override suspend fun saveFriend(profile: ShareableTasteProfile): FriendProfile {
        val existing = friends.value.firstOrNull { it.nickname == profile.nickname }
        val saved = FriendProfile(existing?.id ?: nextId++, profile.nickname, profile, updatedAtMillis = 0)
        friends.value = friends.value.filterNot { it.id == saved.id } + saved
        return saved
    }

    override suspend fun deleteFriend(id: Long) {
        friends.value = friends.value.filterNot { it.id == id }
    }
}
