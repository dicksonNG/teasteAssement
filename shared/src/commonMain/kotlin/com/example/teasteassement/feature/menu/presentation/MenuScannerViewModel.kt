package com.example.teasteassement.feature.menu.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisError
import com.example.teasteassement.feature.menu.domain.model.MenuAnalysisResult
import com.example.teasteassement.feature.menu.domain.model.formatCad
import com.example.teasteassement.feature.menu.domain.model.toOrderListText
import com.example.teasteassement.feature.menu.domain.usecase.AnalyzeMenuImageUseCase
import com.example.teasteassement.feature.profile.domain.usecase.GetTasteProfileUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MenuScannerViewModel(
    private val analyzeMenuImage: AnalyzeMenuImageUseCase,
    private val getTasteProfile: GetTasteProfileUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MenuScannerUiState())
    val uiState: StateFlow<MenuScannerUiState> = _uiState.asStateFlow()

    private val _effects = Channel<MenuScannerUiEffect>(Channel.BUFFERED)
    val effects: Flow<MenuScannerUiEffect> = _effects.receiveAsFlow()

    private var analysisJob: Job? = null

    fun onEvent(event: MenuScannerUiEvent) {
        when (event) {
            is MenuScannerUiEvent.Open -> _uiState.update {
                it.copy(isSheetOpen = true, restaurantName = event.restaurantName ?: it.restaurantName)
            }
            MenuScannerUiEvent.Dismiss -> _uiState.update { it.copy(isSheetOpen = false) }
            is MenuScannerUiEvent.ImageSelected -> {
                val jpeg = event.jpeg ?: return // cancelled: keep whatever was there
                analysisJob?.cancel()
                _uiState.update { it.copy(imageBytes = jpeg, status = MenuScanStatus.Idle, copiedMessage = null) }
            }
            is MenuScannerUiEvent.PartySizeChanged -> _uiState.update {
                it.copy(partySize = event.partySize.coerceIn(MenuScannerUiState.MIN_PARTY, MenuScannerUiState.MAX_PARTY))
            }
            is MenuScannerUiEvent.ExtraPromptChanged -> _uiState.update { it.copy(extraPrompt = event.text) }
            is MenuScannerUiEvent.QuickPromptClicked -> _uiState.update { state ->
                val current = state.extraPrompt.trim()
                if (event.prompt in current) state
                else state.copy(extraPrompt = if (current.isEmpty()) event.prompt else "$current，${event.prompt}")
            }
            MenuScannerUiEvent.AnalyzeClicked -> analyze()
            MenuScannerUiEvent.RetakeClicked -> {
                analysisJob?.cancel()
                _uiState.update { it.copy(imageBytes = null, status = MenuScanStatus.Idle, copiedMessage = null) }
            }
            MenuScannerUiEvent.CopyOrderClicked -> {
                val analysis = (_uiState.value.status as? MenuScanStatus.Success)?.analysis ?: return
                _uiState.update { it.copy(copiedMessage = "📋 已複製點菜清單，可以直接俾侍應睇！") }
                viewModelScope.launch { _effects.send(MenuScannerUiEffect.CopyToClipboard(analysis.orderListText)) }
            }
        }
    }

    private fun analyze() {
        val state = _uiState.value
        val image = state.imageBytes ?: return
        if (state.status is MenuScanStatus.Analyzing) return

        _uiState.update { it.copy(status = MenuScanStatus.Analyzing, copiedMessage = null) }
        analysisJob = viewModelScope.launch {
            val profile = getTasteProfile().first()
            val status = analyzeMenuImage(
                imageBytes = image,
                diningPartySize = state.partySize,
                extraPrompt = state.extraPrompt,
                tasteProfile = profile,
                restaurantName = state.restaurantName,
            ).fold(
                onSuccess = { MenuScanStatus.Success(it.toUi(state.partySize)) },
                onFailure = { MenuScanStatus.Error((it as? MenuAnalysisError)?.userMessage ?: "出咗啲意外，請再試一次。") },
            )
            _uiState.update { it.copy(status = status) }
        }
    }
}

private fun MenuAnalysisResult.toUi(partySize: Int) = MenuAnalysisUi(
    isMenu = isMenu,
    title = restaurantOrCuisineGuess.ifBlank { "餐牌分析" },
    dishes = recommendedDishes.map {
        DishUi(
            originalName = it.originalName,
            cantoneseName = it.cantoneseName,
            priceLabel = it.estimatedPriceCad?.let(::formatCad),
            reason = it.reason,
            tags = it.dietaryTags,
        )
    },
    warnings = dishesToAvoidOrWarnings,
    bill = bill?.let {
        BillUi(
            subtotal = formatCad(it.subtotalCad),
            gst = formatCad(it.gstCad),
            tip15 = formatCad(it.tipLowCad),
            tip18 = formatCad(it.tipHighCad),
            totalRange = "${formatCad(it.totalLowCad)} – ${formatCad(it.totalHighCad)}",
        )
    },
    orderingTip = orderingTipCantonese,
    orderListText = toOrderListText(partySize),
)
