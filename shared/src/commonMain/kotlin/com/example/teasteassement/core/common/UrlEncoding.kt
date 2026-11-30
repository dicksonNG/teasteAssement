package com.example.teasteassement.core.common

private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
private const val HEX = "0123456789ABCDEF"

/** RFC 3986 percent-encoding of a query value (UTF-8; spaces become %20). */
fun String.encodeUrlQueryComponent(): String = buildString {
    for (byte in this@encodeUrlQueryComponent.encodeToByteArray()) {
        val b = byte.toInt() and 0xFF
        val c = b.toChar()
        if (b < 0x80 && c in UNRESERVED) {
            append(c)
        } else {
            append('%').append(HEX[b shr 4]).append(HEX[b and 0x0F])
        }
    }
}
