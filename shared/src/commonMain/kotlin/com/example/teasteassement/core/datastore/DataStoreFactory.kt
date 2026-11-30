package com.example.teasteassement.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import okio.Path.Companion.toPath

const val TASTE_PROFILE_DATASTORE_FILE = "taste_profile.preferences_pb"

/** Creates a Preferences DataStore at the platform-provided absolute [producePath]. */
fun createPreferencesDataStore(producePath: () -> String): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(
        produceFile = { producePath().toPath() },
    )
