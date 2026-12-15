package com.example.teasteassement.feature.menu.data.remote

import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisResult
import com.example.teasteassement.feature.menu.domain.model.RecommendedDish
import kotlinx.serialization.Serializable

/** Structured-output payload; mirrors [MenuResponseSchema]. */
@Serializable
data class MenuAnalysisDto(
    val isMenu: Boolean = true,
    val restaurantOrCuisineGuess: String = "",
    val recommendedDishes: List<RecommendedDishDto> = emptyList(),
    val dishesToAvoidOrWarnings: List<String> = emptyList(),
    /** Only used when no individual dish price could be read. */
    val estimatedSubtotalCad: Double? = null,
    val orderingTipCantonese: String = "",
)

@Serializable
data class RecommendedDishDto(
    val originalName: String,
    val cantoneseName: String = "",
    val estimatedPriceCad: Double? = null,
    val reason: String = "",
    val dietaryTags: List<String> = emptyList(),
)

internal fun MenuAnalysisDto.toDomain() = MenuAnalysisResult(
    isMenu = isMenu,
    restaurantOrCuisineGuess = restaurantOrCuisineGuess,
    recommendedDishes = recommendedDishes
        .filter { it.originalName.isNotBlank() }
        .map {
            RecommendedDish(
                originalName = it.originalName.trim(),
                cantoneseName = it.cantoneseName.trim(),
                estimatedPriceCad = it.estimatedPriceCad?.takeIf { price -> price > 0 },
                reason = it.reason.trim(),
                dietaryTags = it.dietaryTags.map(String::trim).filter(String::isNotEmpty),
            )
        },
    dishesToAvoidOrWarnings = dishesToAvoidOrWarnings.map(String::trim).filter(String::isNotEmpty),
    estimatedSubtotalCad = estimatedSubtotalCad?.takeIf { it > 0 },
    estimatedTotalWithTaxAndTipCad = null, // computed by the use case
    orderingTipCantonese = orderingTipCantonese.trim(),
)
