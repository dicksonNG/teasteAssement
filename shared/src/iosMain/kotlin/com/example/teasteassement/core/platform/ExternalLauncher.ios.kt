package com.example.teasteassement.core.platform

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual class ExternalLauncher {

    actual fun openUrl(url: String): Boolean = open(url)

    // Shows the system "Call …?" prompt; the simulator has no phone, so nothing happens there.
    actual fun dialPhone(phoneNumber: String): Boolean = open("tel:$phoneNumber")

    private fun open(url: String): Boolean {
        val nsUrl = NSURL.URLWithString(url) ?: return false
        UIApplication.sharedApplication.openURL(nsUrl, options = emptyMap<Any?, Any?>(), completionHandler = null)
        return true
    }
}
