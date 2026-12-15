package com.example.teasteassement.feature.chat.data.geocoding

import com.example.teasteassement.core.common.AppLog
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.annotation.RequiresApi
import com.example.teasteassement.feature.chat.data.geocoding.MetroVancouverBounds.EAST
import com.example.teasteassement.feature.chat.data.geocoding.MetroVancouverBounds.NORTH
import com.example.teasteassement.feature.chat.data.geocoding.MetroVancouverBounds.SOUTH
import com.example.teasteassement.feature.chat.data.geocoding.MetroVancouverBounds.WEST
import com.example.teasteassement.feature.chat.domain.model.GeoMatch
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.repository.AddressVerifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume

actual class PlatformAddressVerifier(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) : AddressVerifier {

    private val geocoder = Geocoder(context.applicationContext, Locale.CANADA)

    actual override suspend fun geocode(query: String): GeoMatch? {
        if (!Geocoder.isPresent()) {
            AppLog.d("AddressVerifier: Geocoder not present on this device")
            return null
        }
        return try {
            val results = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                geocodeAsync(query)
            } else {
                withContext(ioDispatcher) {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocationName(query, MAX_RESULTS, SOUTH, WEST, NORTH, EAST).orEmpty()
                }
            }
            AppLog.d("AddressVerifier: '$query' -> ${results.size} result(s)")
            results.firstOrNull()?.let {
                // thoroughfare (street name) is null for city/area-level matches.
                GeoMatch(GeoPoint(it.latitude, it.longitude), isStreetLevel = !it.thoroughfare.isNullOrBlank())
            }
        } catch (e: IOException) {
            AppLog.d("AddressVerifier: geocoder IO error: ${e.message}")
            null // No network / geocoder backend unavailable.
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun geocodeAsync(query: String): List<Address> = suspendCancellableCoroutine { cont ->
        geocoder.getFromLocationName(
            query, MAX_RESULTS, SOUTH, WEST, NORTH, EAST,
            object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    if (cont.isActive) cont.resume(addresses)
                }

                override fun onError(errorMessage: String?) {
                    AppLog.d("AddressVerifier: geocoder error: $errorMessage")
                    if (cont.isActive) cont.resume(emptyList())
                }
            },
        )
    }

    private companion object {
        const val MAX_RESULTS = 1
    }
}
