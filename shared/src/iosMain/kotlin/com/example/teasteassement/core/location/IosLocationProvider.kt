package com.example.teasteassement.core.location

import com.example.teasteassement.feature.chat.domain.model.GeoPoint
import com.example.teasteassement.feature.chat.domain.repository.LocationProvider
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLLocationAccuracyHundredMeters
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.timeIntervalSinceDate
import platform.darwin.NSObject
import kotlin.coroutines.resume

/** CoreLocation-based provider; returns null when denied, disabled or too slow. */
class IosLocationProvider : LocationProvider {

    private val delegate = Delegate()
    private val manager by lazy {
        CLLocationManager().apply {
            desiredAccuracy = kCLLocationAccuracyHundredMeters
            setDelegate(this@IosLocationProvider.delegate)
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    override suspend fun getCurrentLocation(): GeoPoint? = withContext(Dispatchers.Main) {
        withTimeoutOrNull(TIMEOUT_MILLIS) {
            if (manager.authorizationStatus == kCLAuthorizationStatusNotDetermined) {
                suspendCancellableCoroutine { cont ->
                    delegate.onAuthorizationChange = { if (cont.isActive) cont.resume(Unit) }
                    manager.requestWhenInUseAuthorization()
                }
            }
            val status = manager.authorizationStatus
            if (status != kCLAuthorizationStatusAuthorizedWhenInUse && status != kCLAuthorizationStatusAuthorizedAlways) {
                return@withTimeoutOrNull null
            }

            val cached = manager.location?.takeIf { it.timestamp.timeIntervalSinceDate(NSDate()) > -MAX_AGE_SECONDS }
            val location = cached ?: suspendCancellableCoroutine<CLLocation?> { cont ->
                delegate.onLocation = { if (cont.isActive) cont.resume(it) }
                manager.requestLocation()
            }
            location?.coordinate?.useContents { GeoPoint(latitude, longitude) }
        }
    }

    private class Delegate : NSObject(), CLLocationManagerDelegateProtocol {
        var onLocation: ((CLLocation?) -> Unit)? = null
        var onAuthorizationChange: (() -> Unit)? = null

        override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
            onLocation?.invoke(didUpdateLocations.lastOrNull() as? CLLocation)
            onLocation = null
        }

        override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
            onLocation?.invoke(null)
            onLocation = null
        }

        override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
            if (manager.authorizationStatus != kCLAuthorizationStatusNotDetermined) {
                onAuthorizationChange?.invoke()
                onAuthorizationChange = null
            }
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 8_000L
        const val MAX_AGE_SECONDS = 300.0
    }
}
