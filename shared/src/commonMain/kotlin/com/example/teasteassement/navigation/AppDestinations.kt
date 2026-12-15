package com.example.teasteassement.navigation

import kotlinx.serialization.Serializable

/*
 * Type-safe navigation destinations (Navigation Compose 2.8+).
 *
 * Each screen is a @Serializable class instead of a "route/{arg}" string, so arguments
 * are checked by the compiler and read back with `backStackEntry.toRoute<T>()`.
 * Named *Destination to avoid clashing with the screens' *Route composables.
 */

@Serializable
data object ChatDestination

@Serializable
data object ProfileDestination

@Serializable
data object BookingHistoryDestination

@Serializable
data class RestaurantDetailDestination(val messageId: Long, val index: Int)
