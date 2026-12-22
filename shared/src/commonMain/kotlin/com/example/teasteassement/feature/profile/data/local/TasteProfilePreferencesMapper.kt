package com.example.teasteassement.feature.profile.data.local

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.teasteassement.feature.profile.domain.model.BudgetLevel
import com.example.teasteassement.feature.profile.domain.model.DietaryRestriction
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** DataStore keys for [TasteProfile]. Lists are JSON-encoded to preserve ordering. */
internal object TasteProfileKeys {
    val DIETARY_RESTRICTIONS = stringSetPreferencesKey("dietary_restrictions")
    val SPICY_LEVEL = stringPreferencesKey("spicy_level")
    val BUDGET_LEVEL = stringPreferencesKey("budget_level")
    val PREFERRED_CUISINES = stringPreferencesKey("preferred_cuisines_json")
    val DYNAMIC_TAGS = stringPreferencesKey("dynamic_tags_json")
    val NICKNAME = stringPreferencesKey("nickname")
    val HOME_AREA_ID = stringPreferencesKey("home_area_id")
}

private val stringListSerializer = ListSerializer(String.serializer())

internal fun Preferences.toDomain(json: Json): TasteProfile {
    val default = TasteProfile.Default
    return TasteProfile(
        nickname = this[TasteProfileKeys.NICKNAME] ?: default.nickname,
        dietaryRestrictions = this[TasteProfileKeys.DIETARY_RESTRICTIONS]
            ?.mapNotNull { enumValueOrNull<DietaryRestriction>(it) }
            ?.toSet()
            ?: default.dietaryRestrictions,
        spicyLevel = this[TasteProfileKeys.SPICY_LEVEL]
            ?.let { enumValueOrNull<SpicyLevel>(it) }
            ?: default.spicyLevel,
        budgetLevel = this[TasteProfileKeys.BUDGET_LEVEL]
            ?.let { enumValueOrNull<BudgetLevel>(it) }
            ?: default.budgetLevel,
        preferredCuisines = this[TasteProfileKeys.PREFERRED_CUISINES]
            ?.let { json.decodeListOrNull(it) }
            ?: default.preferredCuisines,
        dynamicTags = this[TasteProfileKeys.DYNAMIC_TAGS]
            ?.let { json.decodeListOrNull(it) }
            ?: default.dynamicTags,
        homeAreaId = this[TasteProfileKeys.HOME_AREA_ID],
    )
}

internal fun MutablePreferences.writeFrom(profile: TasteProfile, json: Json) {
    this[TasteProfileKeys.DIETARY_RESTRICTIONS] = profile.dietaryRestrictions.mapTo(mutableSetOf()) { it.name }
    this[TasteProfileKeys.NICKNAME] = profile.nickname
    this[TasteProfileKeys.SPICY_LEVEL] = profile.spicyLevel.name
    this[TasteProfileKeys.BUDGET_LEVEL] = profile.budgetLevel.name
    this[TasteProfileKeys.PREFERRED_CUISINES] = json.encodeToString(stringListSerializer, profile.preferredCuisines)
    this[TasteProfileKeys.DYNAMIC_TAGS] = json.encodeToString(stringListSerializer, profile.dynamicTags)
    val homeAreaId = profile.homeAreaId
    if (homeAreaId.isNullOrBlank()) remove(TasteProfileKeys.HOME_AREA_ID) else this[TasteProfileKeys.HOME_AREA_ID] = homeAreaId
}

private inline fun <reified E : Enum<E>> enumValueOrNull(name: String): E? =
    enumValues<E>().firstOrNull { it.name == name }

private fun Json.decodeListOrNull(raw: String): List<String>? =
    runCatching { decodeFromString(stringListSerializer, raw) }.getOrNull()
