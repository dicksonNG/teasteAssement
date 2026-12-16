package com.example.teasteassement.core.platform

/**
 * Opens the native share sheet.
 * - Android: `Intent.ACTION_SEND` (text/plain) inside a chooser
 * - iOS: `UIActivityViewController`
 */
expect class ShareLauncher {
    /** @return `false` if the share sheet couldn't be shown. */
    fun shareText(title: String, text: String): Boolean
}
