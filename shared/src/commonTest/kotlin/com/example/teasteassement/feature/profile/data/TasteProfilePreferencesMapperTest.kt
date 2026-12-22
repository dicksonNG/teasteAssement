package com.example.teasteassement.feature.profile.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.preferencesOf
import com.example.teasteassement.core.network.AppJson
import com.example.teasteassement.feature.profile.data.local.TasteProfileKeys
import com.example.teasteassement.feature.profile.data.local.toDomain
import com.example.teasteassement.feature.profile.data.local.writeFrom
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * Teaching note: DataStore is just a typed map. We test the mapper against in-memory Preferences objects,
 * so no file or platform is needed. Preferences saved before home areas existed have no key at all.
 */
class TasteProfilePreferencesMapperTest {

    @Test
    fun preferencesWithoutHomeAreaGiveNull() {
        assertNull(preferencesOf().toDomain(AppJson).homeAreaId)
    }

    @Test
    fun homeAreaIdRoundTrips() {
        val prefs = mutablePreferencesOf()

        prefs.writeFrom(TasteProfile(homeAreaId = "station_99941"), AppJson)

        assertEquals("station_99941", prefs[TasteProfileKeys.HOME_AREA_ID])
        assertEquals("station_99941", prefs.toDomain(AppJson).homeAreaId)
    }

    @Test
    fun nullClearsTheStoredKey() {
        val prefs = mutablePreferencesOf()
        prefs.writeFrom(TasteProfile(homeAreaId = "station_99941"), AppJson)

        prefs.writeFrom(TasteProfile(homeAreaId = null), AppJson)

        assertFalse(TasteProfileKeys.HOME_AREA_ID in prefs, "key must be removed, not left behind")
        assertNull(prefs.toDomain(AppJson).homeAreaId)
    }
}
