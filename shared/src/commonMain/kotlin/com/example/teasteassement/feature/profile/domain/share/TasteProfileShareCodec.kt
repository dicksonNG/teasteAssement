package com.example.teasteassement.feature.profile.domain.share

import com.example.teasteassement.feature.profile.domain.model.DietaryRestriction
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Encodes a [ShareableTasteProfile] into a compact, URL-safe link and back:
 *
 *     vancitydine://profile?p=<base64url, no padding>
 *
 * Payload (before Base64), fields separated by RS (\u001E), list items by US (\u001F):
 *
 *     v1 RS nickname RS cuisines RS spice RS diets RS dislikes RS budget
 *
 * - **Deterministic:** the same profile always gives the same link (diets sorted, no timestamps).
 * - **Forward compatible:** unknown diet names or extra trailing fields from a newer app are ignored.
 * - **Defensive:** links come from other people, so sizes are capped and malformed input
 *   decodes to `null` instead of throwing.
 */
@OptIn(ExperimentalEncodingApi::class)
object TasteProfileShareCodec {
    const val SCHEME = "vancitydine"
    const val LINK_PREFIX = "$SCHEME://profile?p="

    private const val VERSION = "v1"
    private const val FIELD_SEPARATOR = '\u001E'
    private const val ITEM_SEPARATOR = '\u001F'

    private const val MAX_TOKEN_LENGTH = 4_000
    private const val MAX_ITEMS = 20
    private const val MAX_TEXT_LENGTH = 40

    private val base64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
    private val linkRegex = Regex("""vancitydine://profile\?p=([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    private val bareTokenRegex = Regex("""^[A-Za-z0-9_-]{8,}$""")

    fun toLink(profile: ShareableTasteProfile): String = LINK_PREFIX + encode(profile)

    fun encode(profile: ShareableTasteProfile): String {
        val payload = listOf(
            VERSION,
            profile.nickname.clean(),
            profile.favoriteCuisines.joinItems(),
            profile.maxSpiceLevel.name,
            profile.dietaryRestrictions.sortedBy { it.ordinal }.joinToString(ITEM_SEPARATOR.toString()) { it.name },
            profile.dislikes.joinItems(),
            profile.budgetPerPersonCad?.toString().orEmpty(),
        ).joinToString(FIELD_SEPARATOR.toString())
        return base64.encode(payload.encodeToByteArray())
    }

    /** @return the profile, or `null` if [token] isn't a valid taste card. */
    fun decode(token: String): ShareableTasteProfile? {
        if (token.isEmpty() || token.length > MAX_TOKEN_LENGTH) return null
        val payload = runCatching { base64.decode(token).decodeToString(throwOnInvalidSequence = true) }
            .getOrNull() ?: return null
        val fields = payload.split(FIELD_SEPARATOR)
        if (fields.size < 7 || fields[0] != VERSION) return null

        val nickname = fields[1].clean()
        if (nickname.isEmpty()) return null
        return ShareableTasteProfile(
            nickname = nickname,
            favoriteCuisines = fields[2].splitItems(),
            maxSpiceLevel = SpicyLevel.entries.firstOrNull { it.name == fields[3] } ?: return null,
            dietaryRestrictions = fields[4].split(ITEM_SEPARATOR)
                .mapNotNull { name -> DietaryRestriction.entries.firstOrNull { it.name == name } }
                .toSet(),
            dislikes = fields[5].splitItems(),
            budgetPerPersonCad = fields[6].takeIf { it.isNotEmpty() }
                ?.let { it.toIntOrNull()?.takeIf { cad -> cad in 1..10_000 } ?: return null },
        )
    }

    /**
     * Finds a taste card inside anything the user pastes: the whole share message, the bare link,
     * or just the token. @return `null` if nothing valid is found.
     */
    fun extract(text: String): ShareableTasteProfile? {
        linkRegex.findAll(text).forEach { match -> decode(match.groupValues[1])?.let { return it } }
        val trimmed = text.trim()
        return if (bareTokenRegex.matches(trimmed)) decode(trimmed) else null
    }

    private fun String.clean(): String =
        filterNot { it == FIELD_SEPARATOR || it == ITEM_SEPARATOR || it.isISOControl() }.trim().take(MAX_TEXT_LENGTH)

    private fun List<String>.joinItems(): String =
        map { it.clean() }.filter { it.isNotEmpty() }.distinct().take(MAX_ITEMS).joinToString(ITEM_SEPARATOR.toString())

    private fun String.splitItems(): List<String> =
        split(ITEM_SEPARATOR).map { it.clean() }.filter { it.isNotEmpty() }.distinct().take(MAX_ITEMS)
}
