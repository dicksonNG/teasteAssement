package com.example.teasteassement.feature.profile.domain.model

/**
 * The part of a taste profile that is safe and useful to share with friends for group meals.
 * Pure domain model — encoded into a link by
 * [com.example.teasteassement.feature.profile.domain.share.TasteProfileShareCodec].
 *
 * @param budgetPerPersonCad most this diner wants to spend per person; `null` = no upper limit.
 */
data class ShareableTasteProfile(
    val nickname: String,
    val favoriteCuisines: List<String> = emptyList(),
    val maxSpiceLevel: SpicyLevel = SpicyLevel.MILD,
    val dietaryRestrictions: Set<DietaryRestriction> = emptySet(),
    val dislikes: List<String> = emptyList(),
    val budgetPerPersonCad: Int? = null,
) {
    companion object {
        /** Free-form tags that express something to avoid ("唔食香菜", "怕腥") become dislikes. */
        private val DislikePrefixes = listOf("唔", "冇", "戒", "怕", "走", "不", "no ", "No ", "NO ")

        fun isDislikeTag(tag: String): Boolean = DislikePrefixes.any { tag.trim().startsWith(it) }

        /** Builds the card the user shares. Positive tags ("鍾意坐得舒服") stay private. */
        fun from(profile: TasteProfile, nickname: String = profile.nickname): ShareableTasteProfile =
            ShareableTasteProfile(
                nickname = nickname.trim(),
                favoriteCuisines = profile.preferredCuisines,
                maxSpiceLevel = profile.spicyLevel,
                dietaryRestrictions = profile.dietaryRestrictions,
                dislikes = profile.dynamicTags.filter(::isDislikeTag).map(String::trim),
                budgetPerPersonCad = profile.budgetLevel.maxCad,
            )
    }
}

/** A friend's taste card saved on this device for group meals (飯局). */
data class FriendProfile(
    val id: Long = 0,
    val nickname: String,
    val profile: ShareableTasteProfile,
    val updatedAtMillis: Long,
)
