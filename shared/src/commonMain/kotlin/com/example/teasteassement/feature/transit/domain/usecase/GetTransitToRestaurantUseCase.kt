package com.example.teasteassement.feature.transit.domain.usecase

import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.transit.domain.TransitOriginResolver
import com.example.teasteassement.feature.transit.domain.model.OriginChoice
import com.example.teasteassement.feature.transit.domain.model.ResolvedOrigin
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import com.example.teasteassement.feature.transit.domain.repository.TransitPlanner

data class TransitResult(val option: TransitOption, val origin: ResolvedOrigin)

/** Live (offline, instant) transit option from the chosen origin to a restaurant. */
class GetTransitToRestaurantUseCase(
    private val resolver: TransitOriginResolver,
    private val planner: TransitPlanner,
) {
    /** null = no origin available. Never throws. */
    suspend operator fun invoke(destination: GeoPoint, choice: OriginChoice): TransitResult? {
        val origin = resolver.resolve(choice) ?: return null
        return TransitResult(planner.plan(origin.point, destination), origin)
    }
}
