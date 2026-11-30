package com.example.teasteassement.feature.chat.domain.repository

import com.example.teasteassement.feature.chat.domain.model.GeoMatch

/** Resolves a free-text place query to coordinates via the platform geocoder. */
interface AddressVerifier {
    /** @return the best match, or `null` when nothing matched or the geocoder is unavailable. */
    suspend fun geocode(query: String): GeoMatch?
}
