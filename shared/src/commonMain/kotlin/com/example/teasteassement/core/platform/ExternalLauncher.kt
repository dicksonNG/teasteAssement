package com.example.teasteassement.core.platform

/**
 * Hands an action off to another app.
 * - Android: `Intent.ACTION_VIEW` (browser) / `Intent.ACTION_DIAL` (dialer, no call is placed)
 * - iOS: `UIApplication.openURL` with the web URL / a `tel:` URL
 */
expect class ExternalLauncher {
    /** Opens [url] in the system browser. @return `false` if no app could handle it. */
    fun openUrl(url: String): Boolean

    /** Opens the dialer pre-filled with [phoneNumber] (digits and optional leading '+'). */
    fun dialPhone(phoneNumber: String): Boolean
}
