package com.example.teasteassement.feature.transit.di

import com.example.teasteassement.feature.transit.data.CompositeTransitPlanner
import com.example.teasteassement.feature.transit.data.OfflineSkyTrainPlanner
import com.example.teasteassement.feature.transit.data.StaticMetroAreaDirectory
import com.example.teasteassement.feature.transit.domain.TransitOriginResolver
import com.example.teasteassement.feature.transit.domain.repository.MetroAreaDirectory
import com.example.teasteassement.feature.transit.domain.repository.TransitPlanner
import com.example.teasteassement.feature.transit.domain.usecase.GetTransitToRestaurantUseCase
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Qualifier for the SkyTrain-only planner that works with no network. */
val OfflineTransitPlanner = named("offline")

val transitModule = module {
    single<TransitPlanner>(OfflineTransitPlanner) { OfflineSkyTrainPlanner() }
    // M1: no live routing provider yet; the composite adds caching and single-flight on top of offline.
    single<TransitPlanner> { CompositeTransitPlanner(offline = get(OfflineTransitPlanner), live = null, clock = get()) }
    single<MetroAreaDirectory> { StaticMetroAreaDirectory() }
    single { TransitOriginResolver(locationProvider = get(), tasteProfiles = get(), areas = get()) }
    factory { GetTransitToRestaurantUseCase(resolver = get(), planner = get()) }
}
