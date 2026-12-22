package com.example.teasteassement.feature.profile.domain.model

/**
 * The single user's dining preferences. Pure domain model — no framework types.
 */
data class TasteProfile(
    /** How friends see you on a shared taste card, e.g. "阿明". Blank = not set yet. */
    val nickname: String = "",
    val dietaryRestrictions: Set<DietaryRestriction> = emptySet(),
    val spicyLevel: SpicyLevel = SpicyLevel.MILD,
    val budgetLevel: BudgetLevel = BudgetLevel.MODERATE,
    val preferredCuisines: List<String> = emptyList(),
    /** Free-form tags learnt over time from conversations, e.g. "鍾意打邊爐", "唔食香菜". */
    val dynamicTags: List<String> = emptyList(),
    /** Coarse Metro Vancouver area id (MetroArea.id) used as the departure origin; null = not set. */
    val homeAreaId: String? = null,
) {
    companion object {
        val Default = TasteProfile()
    }
}

enum class DietaryRestriction {
    VEGETARIAN,
    VEGAN,
    HALAL,
    KOSHER,
    GLUTEN_FREE,
    DAIRY_FREE,
    NUT_ALLERGY,
    SEAFOOD_ALLERGY,
    NO_BEEF,
    NO_PORK,
}

enum class SpicyLevel {
    NONE,
    MILD,
    MEDIUM,
    HOT,
    EXTRA_HOT,
}

/** Approximate spend per person in CAD (Metro Vancouver pricing). */
enum class BudgetLevel(val symbol: String, val minCad: Int, val maxCad: Int?) {
    BUDGET("$", 0, 15),
    MODERATE("$$", 15, 30),
    UPSCALE("$$$", 30, 60),
    FINE_DINING("$$$$", 60, null),
}
