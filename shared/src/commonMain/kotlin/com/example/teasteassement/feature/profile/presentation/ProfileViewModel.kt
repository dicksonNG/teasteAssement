package com.example.teasteassement.feature.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.UpdateTasteProfileUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Every change is auto-saved immediately; [SaveStatus] drives the Cantonese feedback. */
class ProfileViewModel(
    getTasteProfile: GetTasteProfileUseCase,
    private val updateTasteProfile: UpdateTasteProfileUseCase,
) : ViewModel() {

    private data class LocalState(
        val tagInput: String = "",
        val pendingSaves: Int = 0,
        val lastSaveFailed: Boolean = false,
        val hasSaved: Boolean = false,
    ) {
        val saveStatus: SaveStatus
            get() = when {
                pendingSaves > 0 -> SaveStatus.Saving
                lastSaveFailed -> SaveStatus.Failed
                hasSaved -> SaveStatus.Saved
                else -> SaveStatus.Idle
            }
    }

    private val localState = MutableStateFlow(LocalState())

    private val _effects = Channel<ProfileUiEffect>(Channel.BUFFERED)
    val effects: Flow<ProfileUiEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<ProfileUiState> = combine(getTasteProfile(), localState) { profile, local ->
        ProfileUiState(
            isLoading = false,
            dietaryRestrictions = profile.dietaryRestrictions,
            spicyLevel = profile.spicyLevel,
            budgetLevel = profile.budgetLevel,
            preferredCuisines = profile.preferredCuisines,
            // Keep any custom cuisines the AI/user stored that aren't in the defaults.
            cuisineOptions = (ProfileUiState.DefaultCuisineOptions + profile.preferredCuisines).distinct(),
            dynamicTags = profile.dynamicTags,
            tagSuggestions = ProfileUiState.DefaultTagSuggestions - profile.dynamicTags.toSet(),
            tagInput = local.tagInput,
            saveStatus = local.saveStatus,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(isLoading = true),
    )

    fun onEvent(event: ProfileUiEvent) {
        when (event) {
            is ProfileUiEvent.DietaryToggled -> save {
                it.copy(dietaryRestrictions = it.dietaryRestrictions.toggle(event.restriction))
            }
            is ProfileUiEvent.SpicyLevelSelected -> save { it.copy(spicyLevel = event.level) }
            is ProfileUiEvent.BudgetLevelSelected -> save { it.copy(budgetLevel = event.level) }
            is ProfileUiEvent.CuisineToggled -> save {
                val list = it.preferredCuisines
                it.copy(preferredCuisines = if (event.cuisine in list) list - event.cuisine else list + event.cuisine)
            }
            is ProfileUiEvent.TagInputChanged -> localState.update { it.copy(tagInput = event.text) }
            ProfileUiEvent.AddTagClicked -> {
                val tag = localState.value.tagInput.trim()
                if (tag.isEmpty()) return
                localState.update { it.copy(tagInput = "") }
                save { it.copy(dynamicTags = it.dynamicTags + tag) }
            }
            is ProfileUiEvent.SuggestedTagClicked -> save { it.copy(dynamicTags = it.dynamicTags + event.tag) }
            is ProfileUiEvent.TagRemoved -> save { it.copy(dynamicTags = it.dynamicTags - event.tag) }
            ProfileUiEvent.BackClicked -> viewModelScope.launch { _effects.send(ProfileUiEffect.NavigateBack) }
        }
    }

    private fun save(transform: (TasteProfile) -> TasteProfile) {
        localState.update { it.copy(pendingSaves = it.pendingSaves + 1) }
        viewModelScope.launch {
            val failed = try {
                updateTasteProfile(transform)
                false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                true
            }
            localState.update {
                it.copy(pendingSaves = it.pendingSaves - 1, lastSaveFailed = failed, hasSaved = true)
            }
            if (failed) _effects.send(ProfileUiEffect.ShowSnackbar("儲存唔到，麻煩再試一次 🙏"))
        }
    }

    private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item
}
