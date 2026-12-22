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
    /** How friends see me on my shared taste card. */
    val nickname: String = "",
    val friends: List<FriendUi> = emptyList(),
    /** Non-null while the 「匯入朋友口味」 dialog is open. */
    val importDialog: ImportDialogState? = null,
    /** Non-null while asking to confirm removing this friend. */
    val friendPendingDelete: FriendUi? = null,
    /** Name of the chosen home area; null = 「未設定」. */
    val homeAreaName: String? = null,
    /** Non-null while the home-area picker is open. */
    val homeAreaPicker: HomeAreaPickerState? = null,
) {
    val canAddTag: Boolean get() = tagInput.isNotBlank()
    val canShare: Boolean get() = nickname.isNotBlank()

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

/** A saved friend in the 「飯友口味名單」 list. */
@Immutable
data class FriendUi(val id: Long, val nickname: String, val summaryLines: List<TasteLine>)

enum class TasteLineKind { SPICE, BUDGET, FAVORITE, DIETARY, DISLIKE }

/** One line of a taste card, e.g. (SPICE, "食辣：唔辣"); the icon comes from [kind]. */
@Immutable
data class TasteLine(val kind: TasteLineKind, val text: String)

/** What a decoded taste card looks like before the user saves it. */
@Immutable
data class TasteCardPreviewUi(val nickname: String, val lines: List<TasteLine>)

@Immutable
data class ImportDialogState(
    val input: String = "",
    val preview: TasteCardPreviewUi? = null,
    /** The pasted text contains no valid taste card (only shown once something was entered). */
    val isInvalid: Boolean = false,
    /** A friend with the same nickname exists and will be updated. */
    val updatesExisting: Boolean = false,
    val isSaving: Boolean = false,
) {
    val canSave: Boolean get() = preview != null && !isSaving
}

@Immutable
data class HomeAreaUi(val id: String, val name: String, val city: String)

@Immutable
data class HomeAreaPickerState(
    val query: String = "",
    /** Areas matching [query]. */
    val areas: List<HomeAreaUi> = emptyList(),
    val selectedId: String? = null,
    /** Looking up the current location to snap to the nearest area. */
    val isLocating: Boolean = false,
)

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

    // Sharing & group dining
    data class NicknameChanged(val text: String) : ProfileUiEvent
    data object ShareCardClicked : ProfileUiEvent
    data object ImportClicked : ProfileUiEvent
    data class ImportInputChanged(val text: String) : ProfileUiEvent
    /** [text] is the clipboard's content, read by the UI; `null` when the clipboard is empty. */
    data class ImportPasted(val text: String?) : ProfileUiEvent
    data object ImportConfirmed : ProfileUiEvent
    data object ImportDismissed : ProfileUiEvent
    data class DeleteFriendClicked(val friend: FriendUi) : ProfileUiEvent
    data object DeleteFriendConfirmed : ProfileUiEvent
    data object DeleteFriendDismissed : ProfileUiEvent

    // Home area (departure origin; only the coarse area id is stored)
    data object HomeAreaClicked : ProfileUiEvent
    data class HomeAreaQueryChanged(val text: String) : ProfileUiEvent
    data class HomeAreaSelected(val id: String) : ProfileUiEvent
    data object HomeAreaFromLocationClicked : ProfileUiEvent
    data object HomeAreaCleared : ProfileUiEvent
    data object HomeAreaPickerDismissed : ProfileUiEvent
}

sealed interface ProfileUiEffect {
    data object NavigateBack : ProfileUiEffect
    data class ShowSnackbar(val message: String) : ProfileUiEffect
    data class ShareText(val title: String, val text: String) : ProfileUiEffect
}
