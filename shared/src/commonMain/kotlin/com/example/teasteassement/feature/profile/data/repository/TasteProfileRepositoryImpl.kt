package com.example.teasteassement.feature.profile.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.example.teasteassement.feature.profile.data.local.toDomain
import com.example.teasteassement.feature.profile.data.local.writeFrom
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.repository.TasteProfileRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class TasteProfileRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
    private val json: Json,
    private val ioDispatcher: CoroutineDispatcher,
) : TasteProfileRepository {

    override fun observeTasteProfile(): Flow<TasteProfile> =
        dataStore.data
            // A corrupt/unreadable file must not crash the app; fall back to defaults.
            .catch { emit(emptyPreferences()) }
            .map { it.toDomain(json) }
            .distinctUntilChanged()
            .flowOn(ioDispatcher)

    override suspend fun updateTasteProfile(transform: (TasteProfile) -> TasteProfile): TasteProfile =
        withContext(ioDispatcher) {
            dataStore.edit { prefs ->
                val updated = transform(prefs.toDomain(json))
                prefs.writeFrom(updated, json)
            }.toDomain(json)
        }
}
