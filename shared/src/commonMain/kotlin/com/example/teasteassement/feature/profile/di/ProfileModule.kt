package com.example.teasteassement.feature.profile.di

import com.example.teasteassement.core.database.AppDatabase
import com.example.teasteassement.feature.profile.data.repository.FriendProfileRepositoryImpl
import com.example.teasteassement.feature.profile.domain.repository.FriendProfileRepository
import com.example.teasteassement.feature.profile.domain.usecase.BuildMyTasteCardUseCase
import com.example.teasteassement.feature.profile.domain.usecase.DeleteFriendProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.ObserveFriendProfilesUseCase
import com.example.teasteassement.feature.profile.domain.usecase.ParseSharedTasteProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.SaveFriendProfileUseCase
import com.example.teasteassement.core.di.AppDispatcher
import com.example.teasteassement.feature.profile.data.repository.TasteProfileRepositoryImpl
import com.example.teasteassement.feature.profile.domain.repository.TasteProfileRepository
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.UpdateTasteProfileUseCase
import com.example.teasteassement.feature.profile.presentation.ProfileViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

val profileModule = module {
    single<TasteProfileRepository> {
        TasteProfileRepositoryImpl(
            dataStore = get(),
            json = get(),
            ioDispatcher = get(named(AppDispatcher.IO)),
        )
    }
    single { get<AppDatabase>().friendProfileDao() }
    single<FriendProfileRepository> { FriendProfileRepositoryImpl(get(), get(named(AppDispatcher.IO))) }
    factoryOf(::ObserveFriendProfilesUseCase)
    factoryOf(::SaveFriendProfileUseCase)
    factoryOf(::DeleteFriendProfileUseCase)
    factoryOf(::ParseSharedTasteProfileUseCase)
    factoryOf(::BuildMyTasteCardUseCase)
    factoryOf(::GetTasteProfileUseCase)
    factoryOf(::UpdateTasteProfileUseCase)
    viewModelOf(::ProfileViewModel)
}
