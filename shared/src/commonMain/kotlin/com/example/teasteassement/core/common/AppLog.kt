package com.example.teasteassement.core.common

/**
 * Tiny debug logger. Disabled by default; [enabled] is switched on only for debug builds
 * (see initKoin), so release builds never print request details or addresses to the console.
 * Output goes to stdout → logcat (Android) / Xcode console (iOS).
 */
object AppLog {
    var enabled: Boolean = false

    fun d(message: String) {
        if (enabled) println(message)
    }
}
