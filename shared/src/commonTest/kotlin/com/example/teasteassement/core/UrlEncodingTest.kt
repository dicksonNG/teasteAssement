package com.example.teasteassement.core

import com.example.teasteassement.core.common.encodeUrlQueryComponent
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 📘 LESSON 1 — Testing a pure function
 *
 * A "pure" function only depends on its input and has no side effects, so it is the
 * easiest thing to test: call it, compare the output. Every test follows
 * Arrange → Act → Assert (AAA):
 *   Arrange: prepare the input
 *   Act:     call the code under test
 *   Assert:  check the result
 *
 * Good test names describe the behaviour, not the implementation.
 * Kotlin lets you use backticks for readable names (fine on JVM; on iOS/Native the
 * names must be valid identifiers, so we use camelCase in commonTest).
 */
class UrlEncodingTest {

    @Test
    fun unreservedCharactersAreKeptAsIs() {
        // Arrange
        val input = "Abc-123_.~"
        // Act
        val result = input.encodeUrlQueryComponent()
        // Assert
        assertEquals("Abc-123_.~", result)
    }

    @Test
    fun spacesAndCommasArePercentEncoded() {
        assertEquals("Kintaro%20Ramen%2C%20Vancouver", "Kintaro Ramen, Vancouver".encodeUrlQueryComponent())
    }

    @Test
    fun chineseIsEncodedAsUtf8Bytes() {
        // "拉" is 3 bytes in UTF-8: E6 8B 89
        assertEquals("%E6%8B%89", "拉".encodeUrlQueryComponent())
    }

    @Test
    fun emptyStringStaysEmpty() {
        // 📘 Always test the edge cases: empty input, nulls, very long input…
        assertEquals("", "".encodeUrlQueryComponent())
    }
}
