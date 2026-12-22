package com.example.teasteassement.feature.booking.di

import com.example.teasteassement.BuildKonfig
import com.example.teasteassement.core.config.AppConfig
import com.example.teasteassement.core.database.AppDatabase
import com.example.teasteassement.feature.booking.data.remote.VapiConfig
import com.example.teasteassement.feature.booking.data.repository.VapiVoiceBookingRepositoryImpl
import com.example.teasteassement.feature.booking.domain.repository.VoiceBookingRepository
import com.example.teasteassement.feature.booking.domain.usecase.AddBookingToCalendarUseCase
import com.example.teasteassement.feature.booking.domain.usecase.AddVisitToCalendarUseCase
import com.example.teasteassement.feature.booking.domain.usecase.PlanDepartureUseCase
import com.example.teasteassement.feature.booking.domain.usecase.DeleteBookingRecordUseCase
import com.example.teasteassement.feature.booking.domain.usecase.ObserveBookingCallUseCase
import com.example.teasteassement.feature.booking.domain.usecase.ObserveBookingHistoryUseCase
import com.example.teasteassement.feature.booking.domain.usecase.SaveBookingRecordUseCase
import com.example.teasteassement.feature.booking.domain.usecase.StartVoiceBookingUseCase
import com.example.teasteassement.feature.booking.presentation.VoiceBookingViewModel
import com.example.teasteassement.feature.booking.presentation.history.BookingHistoryViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val bookingModule = module {
    single {
        // Feature flag off: blank keys make the Vapi path report itself as unavailable.
        if (get<AppConfig>().features.voiceBooking) {
            VapiConfig(apiKey = BuildKonfig.VAPI_API_KEY, phoneNumberId = BuildKonfig.VAPI_PHONE_NUMBER_ID)
        } else {
            VapiConfig(apiKey = "", phoneNumberId = "")
        }
    }
    single { get<AppDatabase>().bookingRecordDao() }
    single<VoiceBookingRepository> {
        VapiVoiceBookingRepositoryImpl(httpClient = get(), config = get(), bookingRecordDao = get(), clock = get())
    }
    factoryOf(::StartVoiceBookingUseCase)
    factoryOf(::ObserveBookingCallUseCase)
    factoryOf(::SaveBookingRecordUseCase)
    factoryOf(::ObserveBookingHistoryUseCase)
    factoryOf(::DeleteBookingRecordUseCase)
    // BookingCalendar comes from platformModule
    factory { AddBookingToCalendarUseCase(calendar = get(), clock = get(), timeZone = get()) }
    factory { AddVisitToCalendarUseCase(calendar = get(), timeZone = get()) }
    factory {
        PlanDepartureUseCase(
            planner = get(), locationProvider = get(), tasteProfiles = get(), areas = get(),
            clock = get(), timeZone = get(),
        )
    }
    viewModelOf(::VoiceBookingViewModel)
    viewModel { BookingHistoryViewModel(get(), get(), get(), clock = get()) }
}
