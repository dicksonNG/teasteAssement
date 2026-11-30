package com.example.teasteassement.feature.profile.presentation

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
