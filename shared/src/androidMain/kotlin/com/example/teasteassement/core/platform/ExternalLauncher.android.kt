package com.example.teasteassement.core.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

actual class ExternalLauncher(private val context: Context) {

    actual fun openUrl(url: String): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))

    // ACTION_DIAL only pre-fills the dialer, so no CALL_PHONE permission is needed.
    actual fun dialPhone(phoneNumber: String): Boolean =
        start(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneNumber")))

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
