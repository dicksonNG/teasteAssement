package com.example.teasteassement.feature.menu.di

import com.example.teasteassement.core.di.AppDispatcher
import com.example.teasteassement.feature.menu.data.repository.GeminiMenuAnalysisRepository
import com.example.teasteassement.feature.menu.domain.repository.MenuAnalysisRepository
import com.example.teasteassement.feature.menu.domain.usecase.AnalyzeMenuImageUseCase
import com.example.teasteassement.feature.menu.presentation.MenuScannerViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

val menuModule = module {
    single<MenuAnalysisRepository> {
        GeminiMenuAnalysisRepository(geminiApi = get(), json = get(), ioDispatcher = get(named(AppDispatcher.IO)))
    }
    factoryOf(::AnalyzeMenuImageUseCase)
    viewModelOf(::MenuScannerViewModel)
}
