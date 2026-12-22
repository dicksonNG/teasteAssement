package com.example.teasteassement.di

import com.example.teasteassement.core.deeplink.DeepLinkHandler
import com.example.teasteassement.core.config.AppConfig
import com.example.teasteassement.core.database.AppDatabase
import com.example.teasteassement.core.database.buildAppDatabase
import com.example.teasteassement.core.di.AppDispatcher
import com.example.teasteassement.core.network.AppJson
import com.example.teasteassement.core.network.createHttpClient
import com.example.teasteassement.feature.booking.di.bookingModule
import com.example.teasteassement.feature.booking.di.planVisitModule
import com.example.teasteassement.feature.chat.di.chatModule
import com.example.teasteassement.feature.menu.di.menuModule
import com.example.teasteassement.feature.profile.di.profileModule
import com.example.teasteassement.feature.transit.di.transitModule
import androidx.room.RoomDatabase
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import org.koin.core.qualifier.named
import org.koin.dsl.module
import kotlin.time.Clock

/** Shared infrastructure: dispatchers, serialization, clock, networking and database. */
val coreModule = module {
    single<CoroutineDispatcher>(named(AppDispatcher.IO)) { Dispatchers.IO }
    single<CoroutineDispatcher>(named(AppDispatcher.DEFAULT)) { Dispatchers.Default }
    single<Json> { AppJson }
    single<Clock> { Clock.System }
    single<TimeZone> { TimeZone.currentSystemDefault() }
    single { get<AppConfig>().features }
    single { DeepLinkHandler() }
    single {
        createHttpClient(engine = get<HttpClientEngine>(), json = get(), enableLogging = get<AppConfig>().debugLogging)
    }
    single<AppDatabase> {
        buildAppDatabase(
            builder = get<RoomDatabase.Builder<AppDatabase>>(),
            queryContext = get<CoroutineDispatcher>(named(AppDispatcher.IO)),
        )
    }
}

val appModule = module {
    includes(coreModule, profileModule, chatModule, bookingModule, planVisitModule, menuModule, transitModule)
}
