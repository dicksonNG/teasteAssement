package com.example.teasteassement.feature.chat.di

import com.example.teasteassement.BuildKonfig
import com.example.teasteassement.core.config.AppConfig
import com.example.teasteassement.core.database.AppDatabase
import com.example.teasteassement.core.di.AppDispatcher
import com.example.teasteassement.feature.chat.data.enrichment.PlaceDetailEnricher
import com.example.teasteassement.feature.chat.data.enrichment.RestaurantEnricherImpl
import com.example.teasteassement.feature.chat.domain.usecase.EnrichRestaurantDetailUseCase
import com.example.teasteassement.feature.transit.di.OfflineTransitPlanner
import com.example.teasteassement.feature.chat.data.geocoding.FallbackAddressVerifier
import com.example.teasteassement.feature.chat.data.geocoding.NominatimAddressVerifier
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier
import com.example.teasteassement.feature.chat.data.remote.GeminiApi
import com.example.teasteassement.feature.chat.data.remote.GeminiConfig
import com.example.teasteassement.feature.chat.data.remote.mock.MockAssistantReplies
import com.example.teasteassement.feature.chat.data.remote.places.GooglePlacesApi
import com.example.teasteassement.feature.chat.data.repository.ChatRepositoryImpl
import com.example.teasteassement.feature.chat.domain.repository.ChatRepository
import com.example.teasteassement.feature.chat.domain.repository.RestaurantEnricher
import com.example.teasteassement.feature.chat.domain.usecase.ClearChatHistoryUseCase
import com.example.teasteassement.feature.chat.domain.usecase.GetChatHistoryUseCase
import com.example.teasteassement.feature.chat.domain.usecase.GetRestaurantDetailUseCase
import com.example.teasteassement.feature.chat.domain.usecase.SendMessageUseCase
import com.example.teasteassement.feature.chat.presentation.ChatViewModel
import com.example.teasteassement.feature.chat.presentation.detail.RestaurantDetailViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

val chatModule = module {
    single {
        GeminiConfig(
            apiKey = BuildKonfig.GEMINI_API_KEY,
            model = BuildKonfig.GEMINI_MODEL,
            fallbackModel = BuildKonfig.GEMINI_FALLBACK_MODEL,
        )
    }
    single { GeminiApi(httpClient = get(), config = get()) }
    single {
        GooglePlacesApi(
            httpClient = get(),
            apiKey = BuildKonfig.PLACES_API_KEY.ifBlank { BuildKonfig.MAPS_API_KEY },
        )
    }
    single<RestaurantEnricher> {
        RestaurantEnricherImpl(
            addressVerifier = get<AddressVerifier>().let { platform -> // platformModule
                if (get<AppConfig>().useOsmGeocoderFallback) {
                    FallbackAddressVerifier(platform, NominatimAddressVerifier(httpClient = get(), clock = get()))
                } else {
                    platform
                }
            },
            offlinePlanner = get(OfflineTransitPlanner),
            ioDispatcher = get(named(AppDispatcher.IO)),
        )
    }
    single {
        PlaceDetailEnricher(
            placesApi = get(),
            ioDispatcher = get(named(AppDispatcher.IO)),
            clock = get(),
        )
    }
    single { get<AppDatabase>().chatMessageDao() }
    single<ChatRepository> {
        ChatRepositoryImpl(
            dao = get(),
            geminiApi = get(),
            restaurantEnricher = get(),
            placeDetailEnricher = get(),
            transitPlanner = get(OfflineTransitPlanner),
            json = get(),
            clock = get(),
            ioDispatcher = get(named(AppDispatcher.IO)),
            originResolver = get(),
            mockReplies = if (get<AppConfig>().useMockAiFallback) MockAssistantReplies() else null,
        )
    }
    factoryOf(::GetChatHistoryUseCase)
    factoryOf(::SendMessageUseCase)
    factoryOf(::ClearChatHistoryUseCase)
    factoryOf(::GetRestaurantDetailUseCase)
    factoryOf(::EnrichRestaurantDetailUseCase)
    viewModelOf(::ChatViewModel)
    viewModel { (messageId: Long, index: Int) ->
        RestaurantDetailViewModel(messageId = messageId, index = index, getRestaurantDetail = get(), enrichRestaurantDetail = get(),
            getTransitToRestaurant = get(), getTasteProfile = get(),
        )
    }
}
