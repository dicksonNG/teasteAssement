package com.example.teasteassement.di

import org.koin.core.module.Module

/**
 * Platform bindings required by [appModule]:
 * - `HttpClientEngine` (OkHttp / Darwin)
 * - `DataStore<Preferences>` for the taste profile
 * - `RoomDatabase.Builder<AppDatabase>`
 * - `MapNavigator`
 * - `ExternalLauncher` (browser / dialer)
 * - `BookingCalendar` (CalendarLauncher: Intent / EventKit)
 * - `LocationProvider` (Fused location / CoreLocation)
 * - `AddressVerifier` (Geocoder / CLGeocoder)
 */
expect val platformModule: Module
