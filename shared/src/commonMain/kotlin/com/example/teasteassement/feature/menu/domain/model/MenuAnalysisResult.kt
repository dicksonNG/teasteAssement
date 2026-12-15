package com.example.teasteassement.feature.menu.domain.model

/** What the AI read off a photographed menu, personalised for the user. */
data class MenuAnalysisResult(
    /** False when the photo doesn't look like a menu (the UI then asks for another photo). */
    val isMenu: Boolean = true,
    val restaurantOrCuisineGuess: String,
    val recommendedDishes: List<RecommendedDish>,
    /** Dishes to avoid / allergy warnings based on the TasteProfile. */
    val dishesToAvoidOrWarnings: List<String>,
    /** Computed in Kotlin from dish prices (never trusted from the AI's own arithmetic). */
    val estimatedSubtotalCad: Double?,
    /** e.g. "$70.35 – $72.45（已計 5% GST + 15–18% 小費）". */
    val estimatedTotalWithTaxAndTipCad: String?,
    val orderingTipCantonese: String,
    val bill: BillEstimate? = null,
)

data class RecommendedDish(
    /** Exactly as printed on the menu, so the server recognises it. */
    val originalName: String,
    val cantoneseName: String,
    val estimatedPriceCad: Double?,
    val reason: String,
    /** e.g. "辣", "含花生", "素食". */
    val dietaryTags: List<String>,
)
