package com.example.teasteassement.core.platform

import com.example.teasteassement.core.common.encodeUrlQueryComponent
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual class MapNavigator {

    actual fun openRestaurant(name: String, location: String): Boolean {
        val query = mapSearchQuery(name, location).encodeUrlQueryComponent()
        val app = UIApplication.sharedApplication

        // Requires `comgooglemaps` in LSApplicationQueriesSchemes (Info.plist).
        val googleMaps = NSURL.URLWithString("comgooglemaps://?q=$query")
        if (googleMaps != null && app.canOpenURL(googleMaps)) {
            app.openURL(googleMaps, options = emptyMap<Any?, Any?>(), completionHandler = null)
            return true
        }

        val appleMaps = NSURL.URLWithString("http://maps.apple.com/?q=$query") ?: return false
        app.openURL(appleMaps, options = emptyMap<Any?, Any?>(), completionHandler = null)
        return true
    }

    actual fun navigateTo(name: String, latitude: Double, longitude: Double): Boolean {
        val coords = "$latitude,$longitude"
        return open("comgooglemaps://?daddr=$coords&directionsmode=driving", requireCanOpen = true) ||
            open("http://maps.apple.com/?daddr=$coords&q=${name.encodeUrlQueryComponent()}", requireCanOpen = false)
    }

    private fun open(url: String, requireCanOpen: Boolean): Boolean {
        val nsUrl = NSURL.URLWithString(url) ?: return false
        val app = UIApplication.sharedApplication
        if (requireCanOpen && !app.canOpenURL(nsUrl)) return false
        app.openURL(nsUrl, options = emptyMap<Any?, Any?>(), completionHandler = null)
        return true
    }
}
