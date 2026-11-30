package com.example.teasteassement.feature.profile.domain.repository

import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import kotlinx.coroutines.flow.Flow

interface TasteProfileRepository {
    /** Emits the current profile, falling back to [TasteProfile.Default] when nothing is stored. */
    fun observeTasteProfile(): Flow<TasteProfile>

    /** Atomically reads, transforms and persists the profile. Returns the saved profile. */
    suspend fun updateTasteProfile(transform: (TasteProfile) -> TasteProfile): TasteProfile
}
