package com.example.teasteassement.feature.profile.presentation

import androidx.compose.ui.graphics.vector.ImageVector
import com.example.teasteassement.core.designsystem.AppIcons
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.model.BudgetLevel
import com.example.teasteassement.feature.profile.domain.model.DietaryRestriction
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel

internal val DietaryRestriction.label: String
    get() = when (this) {
        DietaryRestriction.VEGETARIAN -> "素食"
        DietaryRestriction.VEGAN -> "純素"
        DietaryRestriction.HALAL -> "清真"
        DietaryRestriction.KOSHER -> "猶太潔食"
        DietaryRestriction.GLUTEN_FREE -> "無麩質"
        DietaryRestriction.DAIRY_FREE -> "唔食奶類"
        DietaryRestriction.NUT_ALLERGY -> "果仁敏感"
        DietaryRestriction.SEAFOOD_ALLERGY -> "海鮮敏感"
        DietaryRestriction.NO_BEEF -> "唔食牛"
        DietaryRestriction.NO_PORK -> "唔食豬"
    }

internal val SpicyLevel.label: String
    get() = when (this) {
        SpicyLevel.NONE -> "唔辣"
        SpicyLevel.MILD -> "小辣"
        SpicyLevel.MEDIUM -> "中辣"
        SpicyLevel.HOT -> "大辣"
        SpicyLevel.EXTRA_HOT -> "爆辣"
    }

internal val BudgetLevel.description: String
    get() = maxCad?.let { "每位大約 CAD \$$minCad – \$$it" } ?: "每位 CAD \$$minCad 以上，食好啲！"

/** Cantonese lines describing a taste card: the UI draws [TasteLine.kind] as an icon. */
internal fun ShareableTasteProfile.summaryLines(): List<TasteLine> = buildList {
    add(TasteLine(TasteLineKind.SPICE, "食辣：${maxSpiceLevel.label}"))
    add(TasteLine(TasteLineKind.BUDGET, "預算：" + (budgetPerPersonCad?.let { "每位 \$$it 以內" } ?: "冇上限")))
    if (favoriteCuisines.isNotEmpty()) add(TasteLine(TasteLineKind.FAVORITE, "鍾意：${favoriteCuisines.joinToString("、")}"))
    if (dietaryRestrictions.isNotEmpty()) {
        add(TasteLine(TasteLineKind.DIETARY, "戒口：${dietaryRestrictions.joinToString("、") { it.label }}"))
    }
    if (dislikes.isNotEmpty()) add(TasteLine(TasteLineKind.DISLIKE, "唔食：${dislikes.joinToString("、")}"))
}

internal val TasteLineKind.icon: ImageVector
    get() = when (this) {
        TasteLineKind.SPICE -> AppIcons.Spice
        TasteLineKind.BUDGET -> AppIcons.Budget
        TasteLineKind.FAVORITE -> AppIcons.Favorite
        TasteLineKind.DIETARY -> AppIcons.Warning
        TasteLineKind.DISLIKE -> AppIcons.Avoid
    }
