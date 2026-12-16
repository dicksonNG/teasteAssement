package com.example.teasteassement.feature.menu.presentation

import com.example.teasteassement.core.designsystem.ButtonIconLabel
import com.example.teasteassement.core.designsystem.IconText
import com.example.teasteassement.core.designsystem.AppIcons
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.teasteassement.core.media.rememberImagePickerLauncher
import com.example.teasteassement.core.presentation.ObserveAsEffects
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * Connects the platform image picker and clipboard to [MenuScannerViewModel] and shows the
 * sheet when open. Place it once in any screen that offers 「影 Menu」.
 */
@Composable
fun MenuScannerHost(viewModel: MenuScannerViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val picker = rememberImagePickerLauncher { jpeg -> viewModel.onEvent(MenuScannerUiEvent.ImageSelected(jpeg)) }
    @Suppress("DEPRECATION") // LocalClipboard (suspend, platform ClipEntry) has no simple common text API yet.
    val clipboard = LocalClipboardManager.current

    ObserveAsEffects(viewModel.effects) { effect ->
        when (effect) {
            is MenuScannerUiEffect.CopyToClipboard -> clipboard.setText(AnnotatedString(effect.text))
        }
    }

    if (state.isSheetOpen) {
        MenuScannerSheet(
            state = state,
            onEvent = viewModel::onEvent,
            isCameraAvailable = picker.isCameraAvailable,
            onTakePhoto = picker::captureWithCamera,
            onPickPhoto = picker::pickFromGallery,
        )
    }
}

/** Stateless sheet: picking a photo is a platform UI action, so it's passed in as lambdas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScannerSheet(
    state: MenuScannerUiState,
    onEvent: (MenuScannerUiEvent) -> Unit,
    isCameraAvailable: Boolean,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(MenuScannerUiEvent.Dismiss) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                IconText(
                    icon = AppIcons.Camera,
                    text = "影 Menu 幫手點菜",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    iconSize = 24.dp,
                    iconTint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    state.restaurantName ?: "影低餐牌，AI 按你口味揀菜、計埋稅同小費",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val image = state.imageBytes
            if (image == null) {
                PhotoSourceButtons(isCameraAvailable, onTakePhoto, onPickPhoto)
            } else {
                MenuPhotoPreview(image)
                when (val status = state.status) {
                    MenuScanStatus.Idle -> AnalyzeOptions(state, onEvent, onTakePhoto, onPickPhoto)
                    MenuScanStatus.Analyzing -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("AI 睇緊 menu，大約 10–20 秒…", style = MaterialTheme.typography.titleSmall)
                    }
                    is MenuScanStatus.Success -> AnalysisResult(status.analysis, state, onEvent)
                    is MenuScanStatus.Error -> ErrorBox(status.message, onEvent)
                }
            }
        }
    }
}

@Composable
private fun PhotoSourceButtons(isCameraAvailable: Boolean, onTakePhoto: () -> Unit, onPickPhoto: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isCameraAvailable) {
            Button(onClick = onTakePhoto, modifier = Modifier.fillMaxWidth()) { ButtonIconLabel(AppIcons.Camera, "影低餐牌") }
        }
        OutlinedButton(onClick = onPickPhoto, modifier = Modifier.fillMaxWidth()) { ButtonIconLabel(AppIcons.PhotoLibrary, "由相簿揀相") }
        Text(
            "提示：影平啲、光啲，價錢要清楚，AI 先讀得準。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalResourceApi::class)
@Composable
private fun MenuPhotoPreview(jpeg: ByteArray) {
    val bitmap: ImageBitmap? = remember(jpeg) { runCatching { jpeg.decodeToImageBitmap() }.getOrNull() }
    if (bitmap == null) {
        Text("（預覽唔到相片，但仍然可以分析）", style = MaterialTheme.typography.bodySmall)
        return
    }
    Image(
        bitmap = bitmap,
        contentDescription = "餐牌相片",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).clip(RoundedCornerShape(16.dp)),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalyzeOptions(
    state: MenuScannerUiState,
    onEvent: (MenuScannerUiEvent) -> Unit,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("幾多位食？", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            FilledTonalIconButton(
                onClick = { onEvent(MenuScannerUiEvent.PartySizeChanged(state.partySize - 1)) },
                enabled = state.partySize > MenuScannerUiState.MIN_PARTY,
            ) { Text("−") }
            Text("${state.partySize} 位", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(min = 56.dp).padding(horizontal = 8.dp))
            FilledTonalIconButton(
                onClick = { onEvent(MenuScannerUiEvent.PartySizeChanged(state.partySize + 1)) },
                enabled = state.partySize < MenuScannerUiState.MAX_PARTY,
            ) { Text("+") }
        }
        OutlinedTextField(
            value = state.extraPrompt,
            onValueChange = { onEvent(MenuScannerUiEvent.ExtraPromptChanged(it)) },
            label = { Text("有咩要求？（可選）例如：想清淡啲") },
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.quickPrompts.forEach { prompt ->
                SuggestionChip(onClick = { onEvent(MenuScannerUiEvent.QuickPromptClicked(prompt)) }, label = { Text(prompt) })
            }
        }
        Button(onClick = { onEvent(MenuScannerUiEvent.AnalyzeClicked) }, enabled = state.canAnalyze, modifier = Modifier.fillMaxWidth()) {
            ButtonIconLabel(AppIcons.Sparkle, "幫我睇 Menu 揀菜")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onTakePhoto, modifier = Modifier.weight(1f)) { Text("重新影過") }
            OutlinedButton(onClick = onPickPhoto, modifier = Modifier.weight(1f)) { Text("揀過張相") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalysisResult(analysis: MenuAnalysisUi, state: MenuScannerUiState, onEvent: (MenuScannerUiEvent) -> Unit) {
    if (!analysis.isMenu) {
        ErrorBox("呢張相好似唔係餐牌，試下影返張 menu？", onEvent)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        IconText(
            icon = AppIcons.Menu,
            text = analysis.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            iconSize = 20.dp,
            iconTint = MaterialTheme.colorScheme.primary,
        )

        analysis.dishes.forEachIndexed { index, dish ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            "${index + 1}. ${dish.cantoneseName.ifBlank { dish.originalName }}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        dish.priceLabel?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                    }
                    if (dish.cantoneseName.isNotBlank() && dish.cantoneseName != dish.originalName) {
                        Text(dish.originalName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(dish.reason, style = MaterialTheme.typography.bodyMedium)
                    if (dish.tags.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            dish.tags.forEach { tag ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(tag, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (analysis.warnings.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconText(AppIcons.Warning, "要小心", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    analysis.warnings.forEach {
                        Text("• $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        analysis.bill?.let { BillCard(it) }

        if (analysis.orderingTip.isNotBlank()) {
            IconText(AppIcons.Tip, analysis.orderingTip, style = MaterialTheme.typography.bodyMedium, iconTint = MaterialTheme.colorScheme.primary)
        }

        Button(onClick = { onEvent(MenuScannerUiEvent.CopyOrderClicked) }, modifier = Modifier.fillMaxWidth()) {
            ButtonIconLabel(AppIcons.Copy, "一鍵複製點菜清單")
        }
        state.copiedMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
        Text(
            "價錢由 AI 讀相估計，可能有出入；以餐廳單據為準。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = { onEvent(MenuScannerUiEvent.RetakeClicked) }, modifier = Modifier.fillMaxWidth()) { Text("再影另一張 menu") }
    }
}

@Composable
private fun BillCard(bill: BillUi) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            IconText(AppIcons.Bill, "估計埋單（加幣）", style = MaterialTheme.typography.titleSmall)
            BillLine("小計", bill.subtotal)
            BillLine("GST 5%", bill.gst)
            BillLine("小費 15% / 18%", "${bill.tip15} / ${bill.tip18}")
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            BillLine("合共", bill.totalRange, bold = true)
            Text(
                "BC 餐廳食物只收 5% GST；酒精飲品另加 10% PST。小費通常按稅前金額計。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BillLine(label: String, value: String, bold: Boolean = false) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.SemiBold else null)
    }
}

@Composable
private fun ErrorBox(message: String, onEvent: (MenuScannerUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            IconText(AppIcons.Error, message, modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer, iconSize = 20.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { onEvent(MenuScannerUiEvent.AnalyzeClicked) }, modifier = Modifier.weight(1f)) { Text("再試一次") }
            OutlinedButton(onClick = { onEvent(MenuScannerUiEvent.RetakeClicked) }, modifier = Modifier.weight(1f)) { Text("換過張相") }
        }
    }
}
