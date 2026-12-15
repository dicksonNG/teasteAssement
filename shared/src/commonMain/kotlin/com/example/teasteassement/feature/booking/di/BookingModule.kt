package com.example.teasteassement.feature.booking.di

import com.example.teasteassement.BuildKonfig
import com.example.teasteassement.feature.booking.data.remote.VapiConfig
import com.example.teasteassement.feature.booking.data.repository.VapiVoiceBookingRepositoryImpl
import com.example.teasteassement.feature.booking.domain.repository.VoiceBookingRepository
import com.example.teasteassement.feature.booking.domain.usecase.ObserveBookingCallUseCase
import com.example.teasteassement.feature.booking.domain.usecase.StartVoiceBookingUseCase
import com.example.teasteassement.feature.booking.presentation.VoiceBookingViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val bookingModule = module {
    single { VapiConfig(apiKey = BuildKonfig.VAPI_API_KEY, phoneNumberId = BuildKonfig.VAPI_PHONE_NUMBER_ID) }
    single<VoiceBookingRepository> {
        VapiVoiceBookingRepositoryImpl(httpClient = get(), config = get())
    }
    factoryOf(::StartVoiceBookingUseCase)
    factoryOf(::ObserveBookingCallUseCase)
    viewModelOf(::VoiceBookingViewModel)
}
