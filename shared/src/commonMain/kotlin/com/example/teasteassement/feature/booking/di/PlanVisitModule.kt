package com.example.teasteassement.feature.booking.di

import com.example.teasteassement.feature.booking.presentation.visit.PlanVisitViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** 「加入日曆／計出門時間」 sheet; the restaurant is addressed by (messageId, index). */
val planVisitModule = module {
    viewModel { (messageId: Long, index: Int) ->
        PlanVisitViewModel(
            messageId = messageId,
            index = index,
            getRestaurantDetail = get(),
            getTasteProfile = get(),
            planDeparture = get(),
            addVisitToCalendar = get(),
            clock = get(),
            timeZone = get(),
        )
    }
}
