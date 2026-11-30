package com.example.teasteassement.feature.profile.presentation

import androidx.compose.runtime.Immutable
import com.example.teasteassement.feature.profile.domain.model.BudgetLevel
import com.example.teasteassement.feature.profile.domain.model.DietaryRestriction
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel

@Immutable
data class ProfileUiState(
    val isLoading: Boolean = true,
    val dietaryRestrictions: Set<DietaryRestriction> = emptySet(),
    val spicyLevel: SpicyLevel = SpicyLevel.MILD,
    val budgetLevel: BudgetLevel = BudgetLevel.MODERATE,
    val preferredCuisines: List<String> = emptyList(),
    val cuisineOptions: List<String> = DefaultCuisineOptions,
    val dynamicTags: List<String> = emptyList(),
    val tagSuggestions: List<String> = DefaultTagSuggestions,
    val tagInput: String = "",
    val saveStatus: SaveStatus = SaveStatus.Idle,
) {
    val canAddTag: Boolean get() = tagInput.isNotBlank()

    companion object {
        val DefaultCuisineOptions = listOf(
            "港式", "粵菜", "點心", "日本菜", "韓國菜", "台灣菜", "川菜",
            "越南菜", "泰國菜", "印度菜", "意大利菜", "西餐", "火鍋", "海鮮", "Brunch", "甜品",
        )
        val DefaultTagSuggestions = listOf(
            "唔鍾意排隊", "鍾意坐得舒服", "唔食香菜", "鍾意打邊爐", "要有泊車位", "啱一個人食",
        )
    }
}

@Immutable
sealed interface SaveStatus {
    data object Idle : SaveStatus
    data object Saving : SaveStatus
    data object Saved : SaveStatus
    data object Failed : SaveStatus
}

sealed interface ProfileUiEvent {
    data class DietaryToggled(val restriction: DietaryRestriction) : ProfileUiEvent
    data class SpicyLevelSelected(val level: SpicyLevel) : ProfileUiEvent
    data class BudgetLevelSelected(val level: BudgetLevel) : ProfileUiEvent
    data class CuisineToggled(val cuisine: String) : ProfileUiEvent
    data class TagInputChanged(val text: String) : ProfileUiEvent
    data object AddTagClicked : ProfileUiEvent
    data class SuggestedTagClicked(val tag: String) : ProfileUiEvent
    data class TagRemoved(val tag: String) : ProfileUiEvent
    data object BackClicked : ProfileUiEvent
}

sealed interface ProfileUiEffect {
    data object NavigateBack : ProfileUiEffect
    data class ShowSnackbar(val message: String) : ProfileUiEffect
}
