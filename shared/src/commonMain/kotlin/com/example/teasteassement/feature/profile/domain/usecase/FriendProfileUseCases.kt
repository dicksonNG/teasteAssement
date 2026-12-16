package com.example.teasteassement.feature.profile.domain.usecase

import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.repository.FriendProfileRepository
import com.example.teasteassement.feature.profile.domain.share.TasteProfileShareCodec
import kotlinx.coroutines.flow.Flow

class ObserveFriendProfilesUseCase(private val repository: FriendProfileRepository) {
    operator fun invoke(): Flow<List<FriendProfile>> = repository.observeFriends()
}

class SaveFriendProfileUseCase(private val repository: FriendProfileRepository) {
    suspend operator fun invoke(profile: ShareableTasteProfile): FriendProfile = repository.saveFriend(profile)
}

class DeleteFriendProfileUseCase(private val repository: FriendProfileRepository) {
    suspend operator fun invoke(id: Long) = repository.deleteFriend(id)
}

/** Finds a friend's taste card in pasted text (whole message, link or bare token). */
class ParseSharedTasteProfileUseCase {
    operator fun invoke(text: String): ShareableTasteProfile? = TasteProfileShareCodec.extract(text)
}

/** Builds the user's own shareable card and its `vancitydine://` link. */
class BuildMyTasteCardUseCase {
    data class TasteCard(val profile: ShareableTasteProfile, val link: String)

    operator fun invoke(me: TasteProfile, nickname: String): TasteCard {
        val card = ShareableTasteProfile.from(me, nickname)
        return TasteCard(card, TasteProfileShareCodec.toLink(card))
    }
}
