package com.example.teasteassement.feature.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teasteassement.core.deeplink.DeepLinkHandler
import com.example.teasteassement.feature.chat.domain.repository.LocationProvider
import com.example.teasteassement.feature.transit.domain.repository.MetroAreaDirectory
import com.example.teasteassement.feature.profile.domain.model.FriendProfile
import com.example.teasteassement.feature.profile.domain.model.ShareableTasteProfile
import com.example.teasteassement.feature.profile.domain.model.TasteProfile
import com.example.teasteassement.feature.profile.domain.usecase.BuildMyTasteCardUseCase
import com.example.teasteassement.feature.profile.domain.usecase.DeleteFriendProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.ObserveFriendProfilesUseCase
import com.example.teasteassement.feature.profile.domain.usecase.ParseSharedTasteProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.SaveFriendProfileUseCase
import com.example.teasteassement.feature.profile.domain.usecase.UpdateTasteProfileUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Every change is auto-saved immediately; [SaveStatus] drives the Cantonese feedback.
 * Also owns sharing my taste card and importing / removing friends' cards (飯局).
 */
class ProfileViewModel(
    getTasteProfile: GetTasteProfileUseCase,
    private val updateTasteProfile: UpdateTasteProfileUseCase,
    observeFriends: ObserveFriendProfilesUseCase,
    private val saveFriend: SaveFriendProfileUseCase,
    private val deleteFriend: DeleteFriendProfileUseCase,
    private val parseSharedProfile: ParseSharedTasteProfileUseCase,
    private val buildMyTasteCard: BuildMyTasteCardUseCase,
    private val deepLinkHandler: DeepLinkHandler,
    private val areas: MetroAreaDirectory,
    private val locationProvider: LocationProvider,
) : ViewModel() {

    private data class LocalState(
        val tagInput: String = "",
        val pendingSaves: Int = 0,
        val lastSaveFailed: Boolean = false,
        val hasSaved: Boolean = false,
        /** What the user is typing; `null` = show the saved nickname. Avoids cursor jumps while saving. */
        val nicknameDraft: String? = null,
        val importInput: String? = null,
        val importParsed: ShareableTasteProfile? = null,
        val importSaving: Boolean = false,
        val friendPendingDelete: FriendUi? = null,
        /** Non-null while the home-area picker is open. */
        val areaQuery: String? = null,
        val isLocatingArea: Boolean = false,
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

    private val profile = getTasteProfile()
    private val friends = observeFriends()

    val uiState: StateFlow<ProfileUiState> = combine(profile, friends, localState) { profile, friends, local ->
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
            nickname = local.nicknameDraft ?: profile.nickname,
            friends = friends.map { it.toUi() },
            importDialog = local.importInput?.let { input ->
                ImportDialogState(
                    input = input,
                    preview = local.importParsed?.let { TasteCardPreviewUi(it.nickname, it.summaryLines()) },
                    isInvalid = input.isNotBlank() && local.importParsed == null,
                    updatesExisting = local.importParsed?.let { parsed ->
                        friends.any { it.nickname == parsed.nickname }
                    } ?: false,
                    isSaving = local.importSaving,
                )
            },
            friendPendingDelete = local.friendPendingDelete,
            homeAreaName = profile.homeAreaId?.let { areas.byId(it)?.name },
            homeAreaPicker = local.areaQuery?.let { query ->
                HomeAreaPickerState(
                    query = query,
                    areas = areas.all
                        .filter {
                            query.isBlank() ||
                                it.name.contains(query.trim(), ignoreCase = true) ||
                                it.city.contains(query.trim(), ignoreCase = true)
                        }
                        .map { HomeAreaUi(it.id, it.name, it.city) },
                    selectedId = profile.homeAreaId,
                    isLocating = local.isLocatingArea,
                )
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(isLoading = true),
    )

    init {
        // A tapped vancitydine://profile link opens the import dialog, pre-filled for confirmation.
        viewModelScope.launch {
            deepLinkHandler.pendingProfileLink.filterNotNull().collect { link ->
                deepLinkHandler.consume()
                openImport(link)
            }
        }
    }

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
            ProfileUiEvent.BackClicked -> emit(ProfileUiEffect.NavigateBack)

            is ProfileUiEvent.NicknameChanged -> {
                val nickname = event.text.take(MAX_NICKNAME_LENGTH)
                localState.update { it.copy(nicknameDraft = nickname) }
                save { it.copy(nickname = nickname.trim()) }
            }
            ProfileUiEvent.ShareCardClicked -> shareMyCard()
            ProfileUiEvent.ImportClicked -> openImport("")
            is ProfileUiEvent.ImportInputChanged -> openImport(event.text)
            is ProfileUiEvent.ImportPasted ->
                if (event.text.isNullOrBlank()) emit(ProfileUiEffect.ShowSnackbar("剪貼簿入面冇嘢喎，先去複製朋友嘅訊息啦"))
                else openImport(event.text)
            ProfileUiEvent.ImportConfirmed -> confirmImport()
            ProfileUiEvent.ImportDismissed -> closeImport()
            is ProfileUiEvent.DeleteFriendClicked -> localState.update { it.copy(friendPendingDelete = event.friend) }
            ProfileUiEvent.DeleteFriendDismissed -> localState.update { it.copy(friendPendingDelete = null) }
            ProfileUiEvent.DeleteFriendConfirmed -> confirmDelete()

            ProfileUiEvent.HomeAreaClicked -> localState.update { it.copy(areaQuery = "") }
            is ProfileUiEvent.HomeAreaQueryChanged -> localState.update { it.copy(areaQuery = event.text) }
            is ProfileUiEvent.HomeAreaSelected -> {
                if (areas.byId(event.id) == null) return
                closeAreaPicker()
                save { it.copy(homeAreaId = event.id) }
            }
            ProfileUiEvent.HomeAreaCleared -> {
                closeAreaPicker()
                save { it.copy(homeAreaId = null) }
            }
            ProfileUiEvent.HomeAreaPickerDismissed -> closeAreaPicker()
            ProfileUiEvent.HomeAreaFromLocationClicked -> pickAreaFromLocation()
        }
    }

    private fun closeAreaPicker() {
        localState.update { it.copy(areaQuery = null, isLocatingArea = false) }
    }

    /** Snaps the current location to the nearest area; the coordinates are discarded right away. */
    private fun pickAreaFromLocation() {
        if (localState.value.isLocatingArea) return
        localState.update { it.copy(isLocatingArea = true) }
        viewModelScope.launch {
            val point = try {
                locationProvider.getCurrentLocation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (point == null) {
                localState.update { it.copy(isLocatingArea = false) }
                _effects.send(ProfileUiEffect.ShowSnackbar("搵唔到你而家嘅位置，可以手動揀區域"))
                return@launch
            }
            val area = areas.nearest(point)
            closeAreaPicker()
            save { it.copy(homeAreaId = area.id) }
            _effects.send(ProfileUiEffect.ShowSnackbar("已經設定為「${area.name}」"))
        }
    }

    private fun shareMyCard() {
        viewModelScope.launch {
            val me = profile.first()
            val nickname = localState.value.nicknameDraft ?: me.nickname
            if (nickname.isBlank()) {
                _effects.send(ProfileUiEffect.ShowSnackbar("幫自己改個稱呼先，朋友先知張卡係邊個嘅"))
                return@launch
            }
            val card = buildMyTasteCard(me, nickname)
            val text = buildString {
                appendLine("【${card.profile.nickname} 嘅食物口味卡】")
                card.profile.summaryLines().forEach { appendLine(it.text) }
                appendLine()
                appendLine("喺「食乜好？」App 撳呢條 link，或者複製成段訊息去「匯入朋友口味」，就可以加我做飯友。夾飯局嗰陣，AI 會照顧埋我口味。")
                append(card.link)
            }
            _effects.send(ProfileUiEffect.ShareText(title = "分享我嘅口味卡", text = text))
        }
    }

    private fun openImport(input: String) {
        localState.update { it.copy(importInput = input, importParsed = parseSharedProfile(input)) }
    }

    private fun closeImport() {
        localState.update { it.copy(importInput = null, importParsed = null, importSaving = false) }
    }

    private fun confirmImport() {
        val parsed = localState.value.importParsed ?: return
        if (localState.value.importSaving) return
        localState.update { it.copy(importSaving = true) }
        viewModelScope.launch {
            val saved = try {
                saveFriend(parsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (saved == null) {
                localState.update { it.copy(importSaving = false) }
                _effects.send(ProfileUiEffect.ShowSnackbar("儲存唔到朋友口味，麻煩再試一次"))
            } else {
                closeImport()
                _effects.send(ProfileUiEffect.ShowSnackbar("已經加咗「${saved.nickname}」做飯友！喺傾偈頁撳「飯局模式」就揀到佢"))
            }
        }
    }

    private fun confirmDelete() {
        val friend = localState.value.friendPendingDelete ?: return
        localState.update { it.copy(friendPendingDelete = null) }
        viewModelScope.launch {
            runCatching { deleteFriend(friend.id) }
                .onSuccess { _effects.send(ProfileUiEffect.ShowSnackbar("已經刪除「${friend.nickname}」")) }
                .onFailure {
                    if (it is CancellationException) throw it
                    _effects.send(ProfileUiEffect.ShowSnackbar("刪除唔到，麻煩再試一次"))
                }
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
            if (failed) _effects.send(ProfileUiEffect.ShowSnackbar("儲存唔到，麻煩再試一次"))
        }
    }

    private fun emit(effect: ProfileUiEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun FriendProfile.toUi() = FriendUi(id = id, nickname = nickname, summaryLines = profile.summaryLines())

    private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

    private companion object {
        const val MAX_NICKNAME_LENGTH = 20
    }
}
