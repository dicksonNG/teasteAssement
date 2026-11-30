package com.example.teasteassement.fakes

import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.repository.TasteProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet

/**
 * 📘 FAKES vs MOCKS
 * A *fake* is a tiny, working, in-memory implementation of an interface. Because our
 * domain layer only depends on interfaces (Clean Architecture!), tests can swap the
 * real DataStore/Room implementation for a fake — no Android, no disk, no network.
 * Fakes are usually clearer than mocking libraries and work on every KMP target.
 */
class FakeTasteProfileRepository(initial: TasteProfile = TasteProfile.Default) : TasteProfileRepository {
    val profile = MutableStateFlow(initial)

    override fun observeTasteProfile(): Flow<TasteProfile> = profile

    override suspend fun updateTasteProfile(transform: (TasteProfile) -> TasteProfile): TasteProfile =
        profile.updateAndGet(transform)
}
