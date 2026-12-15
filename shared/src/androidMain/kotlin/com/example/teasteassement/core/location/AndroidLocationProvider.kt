package com.example.teasteassement.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.repository.LocationProvider
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume

/** FusedLocationProviderClient-based provider; returns null instead of crashing. */
class AndroidLocationProvider(private val context: Context) : LocationProvider {

    private val client by lazy { LocationServices.getFusedLocationProviderClient(context) }

    @SuppressLint("MissingPermission") // checked in hasPermission()
    override suspend fun getCurrentLocation(): GeoPoint? {
        if (!hasPermission()) return null
        return try {
            val last = client.lastLocation.awaitOrNull()
            val recent = last?.takeIf { System.currentTimeMillis() - it.time < MAX_AGE_MILLIS }
            // Balanced uses Wi-Fi/cell; if that has nothing (no network location), try one GPS fix.
            val location = recent
                ?: currentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
                ?: (if (hasFinePermission()) currentLocation(Priority.PRIORITY_HIGH_ACCURACY) else null)
                ?: last
            location?.let { GeoPoint(it.latitude, it.longitude) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null // no Google Play services, location off, SecurityException…
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(priority: Int): Location? {
        val cancellation = CancellationTokenSource()
        return try {
            client.getCurrentLocation(priority, cancellation.token).awaitOrNull()
        } finally {
            cancellation.cancel()
        }
    }

    private fun hasFinePermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun hasPermission(): Boolean = listOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ).any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private suspend fun <T> Task<T>.awaitOrNull(): T? = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { if (cont.isActive) cont.resume(it) }
        addOnFailureListener { if (cont.isActive) cont.resume(null) }
        addOnCanceledListener { if (cont.isActive) cont.resume(null) }
    }

    private companion object {
        const val MAX_AGE_MILLIS = 5 * 60 * 1000L
    }
}
