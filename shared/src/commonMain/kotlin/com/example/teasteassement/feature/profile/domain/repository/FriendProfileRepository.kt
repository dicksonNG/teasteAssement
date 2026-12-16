package com.example.teasteassement.feature.profile.domain.repository

import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import kotlinx.coroutines.flow.Flow

/** Friends' taste cards saved on this device. */
interface FriendProfileRepository {
    /** All saved friends, alphabetical by nickname. */
    fun observeFriends(): Flow<List<FriendProfile>>

    /** Saves [profile]; a friend with the same nickname is updated instead of duplicated. */
    suspend fun saveFriend(profile: ShareableTasteProfile): FriendProfile

    suspend fun deleteFriend(id: Long)
}
