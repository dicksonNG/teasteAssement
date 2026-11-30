package com.example.teasteassement.fakes

import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier

/** Answers from a lookup table and records every query it was asked. */
class FakeAddressVerifier(
    private val answers: Map<String, GeoMatch> = emptyMap(),
    private val error: Throwable? = null,
) : AddressVerifier {
    val queries = mutableListOf<String>()

    override suspend fun geocode(query: String): GeoMatch? {
        queries += query
        error?.let { throw it }
        return answers[query]
    }
}
