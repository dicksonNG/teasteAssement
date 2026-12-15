package com.example.teasteassement.feature.menu.presentation

import androidx.compose.runtime.Immutable

@Immutable
data class MenuScannerUiState(
    val isSheetOpen: Boolean = false,
    /** Set when opened from a restaurant's detail screen; helps the AI. */
    val restaurantName: String? = null,
    /** Compressed JPEG of the menu photo, or null before one is picked. */
    val imageBytes: ByteArray? = null,
    val partySize: Int = 2,
    val extraPrompt: String = "",
    val quickPrompts: List<String> = DefaultQuickPrompts,
    val status: MenuScanStatus = MenuScanStatus.Idle,
    val copiedMessage: String? = null,
) {
    val canAnalyze: Boolean get() = imageBytes != null && status !is MenuScanStatus.Analyzing

    // ByteArray uses identity equality; compare by size+identity is fine for UI diffing.
    override fun equals(other: Any?): Boolean = other is MenuScannerUiState &&
        isSheetOpen == other.isSheetOpen && restaurantName == other.restaurantName &&
        imageBytes === other.imageBytes && partySize == other.partySize && extraPrompt == other.extraPrompt &&
        quickPrompts == other.quickPrompts && status == other.status && copiedMessage == other.copiedMessage

    override fun hashCode(): Int = listOf(isSheetOpen, restaurantName, imageBytes?.size, partySize, extraPrompt, status, copiedMessage).hashCode()

    companion object {
        const val MIN_PARTY = 1
        const val MAX_PARTY = 20
        val DefaultQuickPrompts = listOf("想清淡啲", "想試招牌菜", "唔食得辣", "每位 \$30 以內", "要啱分享")
    }
}

@Immutable
sealed interface MenuScanStatus {
    data object Idle : MenuScanStatus
    data object Analyzing : MenuScanStatus
    data class Success(val analysis: MenuAnalysisUi) : MenuScanStatus
    data class Error(val message: String) : MenuScanStatus
}

@Immutable
data class MenuAnalysisUi(
    val isMenu: Boolean,
    val title: String,
    val dishes: List<DishUi>,
    val warnings: List<String>,
    val bill: BillUi?,
    val orderingTip: String,
    val orderListText: String,
)

@Immutable
data class DishUi(
    val originalName: String,
    val cantoneseName: String,
    val priceLabel: String?,
    val reason: String,
    val tags: List<String>,
)

@Immutable
data class BillUi(
    val subtotal: String,
    val gst: String,
    val tip15: String,
    val tip18: String,
    val totalRange: String,
)

sealed interface MenuScannerUiEvent {
    data class Open(val restaurantName: String?) : MenuScannerUiEvent
    data object Dismiss : MenuScannerUiEvent
    data class ImageSelected(val jpeg: ByteArray?) : MenuScannerUiEvent
    data class PartySizeChanged(val partySize: Int) : MenuScannerUiEvent
    data class ExtraPromptChanged(val text: String) : MenuScannerUiEvent
    data class QuickPromptClicked(val prompt: String) : MenuScannerUiEvent
    data object AnalyzeClicked : MenuScannerUiEvent
    data object RetakeClicked : MenuScannerUiEvent
    data object CopyOrderClicked : MenuScannerUiEvent
}

sealed interface MenuScannerUiEffect {
    data class CopyToClipboard(val text: String) : MenuScannerUiEffect
}
