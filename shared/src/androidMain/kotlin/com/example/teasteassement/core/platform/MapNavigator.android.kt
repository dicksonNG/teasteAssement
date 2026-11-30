package com.example.teasteassement.core.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.teasteassement.core.common.encodeUrlQueryComponent

actual class MapNavigator(private val context: Context) {

    actual fun openRestaurant(name: String, location: String): Boolean {
        val query = mapSearchQuery(name, location).encodeUrlQueryComponent()
        val geoUri = Uri.parse("geo:0,0?q=$query")
        val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$query")

        return tryStart(Intent(Intent.ACTION_VIEW, geoUri).setPackage(GOOGLE_MAPS_PACKAGE)) ||
            tryStart(Intent(Intent.ACTION_VIEW, geoUri)) ||
            tryStart(Intent(Intent.ACTION_VIEW, webUri))
    }

    actual fun navigateTo(name: String, latitude: Double, longitude: Double): Boolean {
        val coords = "$latitude,$longitude"
        val label = name.encodeUrlQueryComponent()
        return tryStart(
            Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$coords")).setPackage(GOOGLE_MAPS_PACKAGE),
        ) ||
            tryStart(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$coords?q=$coords($label)"))) ||
            tryStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$coords")))
    }

    private fun tryStart(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    private companion object {
        const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
    }
}
