package com.example.teasteassement.di

import com.example.teasteassement.core.platform.ShareLauncher
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.teasteassement.core.database.APP_DATABASE_NAME
import com.example.teasteassement.core.database.AppDatabase
import com.example.teasteassement.core.datastore.TASTE_PROFILE_DATASTORE_FILE
import com.example.teasteassement.core.datastore.createPreferencesDataStore
import com.example.teasteassement.core.location.IosLocationProvider
import com.example.teasteassement.core.platform.ExternalLauncher
import com.example.teasteassement.core.platform.MapNavigator
import com.example.teasteassement.feature.booking.domain.repository.BookingCalendar
import com.example.teasteassement.feature.booking.platform.CalendarLauncher
import com.example.teasteassement.feature.chat.data.geocoding.PlatformAddressVerifier
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier
import com.example.teasteassement.feature.chat.domain.repository.LocationProvider
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.dsl.module
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

actual val platformModule = module {
    single<HttpClientEngine> { Darwin.create() }
    single { MapNavigator() }
    single { ExternalLauncher() }
    single { ShareLauncher() }
    single<BookingCalendar> { CalendarLauncher() }
    single<LocationProvider> { IosLocationProvider() }
    single<AddressVerifier> { PlatformAddressVerifier() }
    single<DataStore<Preferences>> {
        createPreferencesDataStore { "${documentDirectory()}/$TASTE_PROFILE_DATASTORE_FILE" }
    }
    single<RoomDatabase.Builder<AppDatabase>> {
        Room.databaseBuilder<AppDatabase>(name = "${documentDirectory()}/$APP_DATABASE_NAME")
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun documentDirectory(): String {
    val url = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = false,
        error = null,
    )
    return requireNotNull(url?.path) { "Unable to resolve iOS documents directory" }
}
