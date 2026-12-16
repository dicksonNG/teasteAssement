package com.example.teasteassement.feature.profile.data.local

import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.share.TasteProfileShareCodec

/** @return `null` for a row whose token can no longer be read (it is skipped, not crashed on). */
internal fun FriendProfileEntity.toDomain(): FriendProfile? =
    TasteProfileShareCodec.decode(profileToken)?.let { profile ->
        FriendProfile(id = id, nickname = nickname, profile = profile.copy(nickname = nickname), updatedAtMillis = updatedAtMillis)
    }

internal fun ShareableTasteProfile.toEntity(id: Long, updatedAtMillis: Long): FriendProfileEntity =
    FriendProfileEntity(
        id = id,
        nickname = nickname,
        profileToken = TasteProfileShareCodec.encode(this),
        updatedAtMillis = updatedAtMillis,
    )
