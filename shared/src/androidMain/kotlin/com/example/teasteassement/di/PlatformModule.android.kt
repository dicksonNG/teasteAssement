package com.example.teasteassement.di

import com.example.teasteassement.core.platform.ShareLauncher
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.teasteassement.core.database.APP_DATABASE_NAME
import com.example.teasteassement.core.database.AppDatabase
import com.example.teasteassement.core.datastore.TASTE_PROFILE_DATASTORE_FILE
import com.example.teasteassement.core.datastore.createPreferencesDataStore
import com.example.teasteassement.core.di.AppDispatcher
import com.example.teasteassement.core.location.AndroidLocationProvider
import com.example.teasteassement.core.platform.ExternalLauncher
import com.example.teasteassement.core.platform.MapNavigator
import com.example.teasteassement.feature.booking.domain.repository.BookingCalendar
import com.example.teasteassement.feature.booking.platform.CalendarLauncher
import com.example.teasteassement.feature.chat.data.geocoding.PlatformAddressVerifier
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier
import com.example.teasteassement.feature.chat.domain.repository.LocationProvider
import org.koin.core.qualifier.named
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.dsl.module

actual val platformModule = module {
    single<HttpClientEngine> { OkHttp.create() }
    single { MapNavigator(get<Context>().applicationContext) }
    single { ExternalLauncher(get<Context>().applicationContext) }
    single { ShareLauncher(get<Context>().applicationContext) }
    single<BookingCalendar> { CalendarLauncher(get<Context>().applicationContext) }
    single<LocationProvider> { AndroidLocationProvider(get<Context>().applicationContext) }
    single<AddressVerifier> { PlatformAddressVerifier(get<Context>(), get(named(AppDispatcher.IO))) }
    single<DataStore<Preferences>> {
        val context = get<Context>()
        createPreferencesDataStore {
            context.filesDir.resolve(TASTE_PROFILE_DATASTORE_FILE).absolutePath
        }
    }
    single<RoomDatabase.Builder<AppDatabase>> {
        val context = get<Context>().applicationContext
        Room.databaseBuilder<AppDatabase>(
            context = context,
            name = context.getDatabasePath(APP_DATABASE_NAME).absolutePath,
        )
    }
}
