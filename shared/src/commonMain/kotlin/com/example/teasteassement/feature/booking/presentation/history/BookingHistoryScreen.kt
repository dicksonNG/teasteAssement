package com.example.teasteassement.feature.booking.presentation.history

import androidx.compose.foundation.layout.size
import com.example.teasteassement.core.designsystem.ButtonIconLabel
import com.example.teasteassement.core.designsystem.IconText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.teasteassement.core.designsystem.AppIcons
import com.example.teasteassement.core.designsystem.AppTheme
import com.example.teasteassement.core.presentation.ObserveAsEffects
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun BookingHistoryRoute(
    onBack: () -> Unit,
    viewModel: BookingHistoryViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    ObserveAsEffects(viewModel.effects) { effect ->
        when (effect) {
            BookingHistoryUiEffect.NavigateBack -> onBack()
            is BookingHistoryUiEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
        }
    }

    BookingHistoryScreen(state = state, onEvent = viewModel::onEvent, snackbarHostState = snackbarHostState)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingHistoryScreen(
    state: BookingHistoryUiState,
    onEvent: (BookingHistoryUiEvent) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("我嘅訂位") },
                navigationIcon = {
                    IconButton(onClick = { onEvent(BookingHistoryUiEvent.BackClicked) }) {
                        Icon(AppIcons.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.items.isEmpty() -> EmptyHistory(Modifier.align(Alignment.Center))
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.items, key = { it.id }) { item ->
                        BookingHistoryCard(item, expanded = item.id in state.expandedIds, onEvent = onEvent)
                    }
                }
            }
        }
    }

    state.pendingDeleteName?.let { name ->
        AlertDialog(
            onDismissRequest = { onEvent(BookingHistoryUiEvent.DeleteDismissed) },
            title = { Text("刪除訂位紀錄？") },
            text = { Text("只會刪除 App 入面「$name」嘅紀錄，唔會幫你取消餐廳嗰邊嘅訂位。") },
            confirmButton = { TextButton(onClick = { onEvent(BookingHistoryUiEvent.DeleteConfirmed) }) { Text("刪除") } },
            dismissButton = { TextButton(onClick = { onEvent(BookingHistoryUiEvent.DeleteDismissed) }) { Text("取消") } },
        )
    }
}

@Composable
private fun EmptyHistory(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(AppIcons.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
        Text("未有訂位紀錄", style = MaterialTheme.typography.titleLarge)
        Text(
            "叫 AI 幫你打電話訂到位之後，就會自動記錄喺度，仲可以一撳加入日曆。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BookingHistoryCard(
    item: BookingHistoryItemUi,
    expanded: Boolean,
    onEvent: (BookingHistoryUiEvent) -> Unit,
) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.restaurantName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                StatusBadge(if (item.isPast) "已過期" else "已確認", highlight = !item.isPast)
            }
            IconText(AppIcons.Event, "${item.whenLabel} · ${item.partyLabel}", style = MaterialTheme.typography.bodyLarge, iconTint = MaterialTheme.colorScheme.primary)
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            item.address?.let { IconText(AppIcons.Place, it, style = MaterialTheme.typography.bodySmall, color = muted, iconSize = 16.dp) }
            IconText(AppIcons.Person, item.customerName, style = MaterialTheme.typography.bodySmall, color = muted, iconSize = 16.dp)
            item.specialNotes?.let { IconText(AppIcons.Note, it, style = MaterialTheme.typography.bodySmall, iconSize = 16.dp) }
            Text(item.summary, style = MaterialTheme.typography.bodyMedium)

            if (item.transcriptLines.isNotEmpty()) {
                TextButton(onClick = { onEvent(BookingHistoryUiEvent.TranscriptToggled(item.id)) }) {
                    Text(if (expanded) "收埋通話內容" else "睇通話內容")
                }
                AnimatedVisibility(visible = expanded) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            item.transcriptLines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = { onEvent(BookingHistoryUiEvent.AddToCalendarClicked(item.id)) },
                    modifier = Modifier.weight(1f),
                ) { ButtonIconLabel(AppIcons.Event, "加入日曆") }
                IconButton(onClick = { onEvent(BookingHistoryUiEvent.DeleteClicked(item.id)) }) {
                    Icon(AppIcons.Delete, contentDescription = "刪除紀錄")
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(text: String, highlight: Boolean) {
    Surface(
        color = if (highlight) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (highlight) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

@Preview
@Composable
private fun BookingHistoryPreview() {
    AppTheme {
        BookingHistoryScreen(
            state = BookingHistoryUiState(
                isLoading = false,
                items = listOf(
                    BookingHistoryItemUi(
                        id = 1,
                        restaurantName = "Sample Sushi",
                        whenLabel = "12月15日（一）19:30",
                        partyLabel = "4 位",
                        address = "123 Sample St, Coquitlam, BC",
                        customerName = "陳生",
                        specialNotes = "要BB凳",
                        summary = "Booked for 4 at 7:30 pm under Chan.",
                        transcriptLines = listOf("AI: Hi, I'm an AI assistant…", "店員: Sure!"),
                        isPast = false,
                    ),
                ),
                expandedIds = setOf(1),
            ),
            onEvent = {},
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}
