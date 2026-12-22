package com.example.teasteassement.feature.chat.presentation

import com.example.teasteassement.feature.chat.presentation.components.OffTopicNotice
import androidx.compose.foundation.layout.size
import com.example.teasteassement.feature.chat.presentation.components.GroupPickerSheet
import com.example.teasteassement.feature.chat.presentation.components.GroupDiningBar
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.teasteassement.core.designsystem.AppIcons
import com.example.teasteassement.core.designsystem.AppTheme
import com.example.teasteassement.core.location.RequestLocationPermission
import com.example.teasteassement.core.platform.ExternalLauncher
import com.example.teasteassement.core.platform.MapNavigator
import com.example.teasteassement.core.presentation.ObserveAsEffects
import com.example.teasteassement.feature.menu.presentation.MenuScannerHost
import com.example.teasteassement.feature.menu.presentation.MenuScannerUiEvent
import com.example.teasteassement.feature.menu.presentation.MenuScannerViewModel
import com.example.teasteassement.feature.chat.presentation.components.AiBubble
import com.example.teasteassement.feature.chat.presentation.components.AiTypingBubble
import com.example.teasteassement.feature.chat.presentation.components.ChatInputBar
import com.example.teasteassement.feature.chat.presentation.components.ErrorBanner
import com.example.teasteassement.feature.chat.presentation.components.QuickPromptChips
import com.example.teasteassement.feature.chat.presentation.components.UserBubble
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** Stateful entry point: wires the ViewModel, effects and platform map launcher. */
@Composable
fun ChatRoute(
    onOpenProfile: () -> Unit,
    onOpenRestaurant: (messageId: Long, index: Int) -> Unit,
    onOpenBookingHistory: () -> Unit,
    viewModel: ChatViewModel = koinViewModel(),
    mapNavigator: MapNavigator = koinInject(),
    externalLauncher: ExternalLauncher = koinInject(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Ask once for "while in use" location so 附近 questions and distances work; denying is fine.
    RequestLocationPermission()

    ObserveAsEffects(viewModel.effects) { effect ->
        when (effect) {
            is ChatUiEffect.OpenMap -> {
                if (!mapNavigator.openRestaurant(effect.name, effect.location)) {
                    snackbarHostState.showSnackbar("搵唔到可以開地圖嘅 App")
                }
            }
            ChatUiEffect.NavigateToProfile -> onOpenProfile()
            ChatUiEffect.NavigateToBookingHistory -> onOpenBookingHistory()
            is ChatUiEffect.NavigateToRestaurant -> onOpenRestaurant(effect.messageId, effect.index)
            is ChatUiEffect.OpenUrl -> {
                if (!externalLauncher.openUrl(effect.url)) {
                    snackbarHostState.showSnackbar("搵唔到可以打開網頁嘅 App")
                }
            }
            is ChatUiEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message)
        }
    }

    val menuScanner: MenuScannerViewModel = koinViewModel()
    ChatScreen(
        state = state,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        onScanMenu = { menuScanner.onEvent(MenuScannerUiEvent.Open(restaurantName = null)) },
    )
    MenuScannerHost(menuScanner)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    state: ChatUiState,
    onEvent: (ChatUiEvent) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    onScanMenu: (() -> Unit)? = null,
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("食乜好？") },
                navigationIcon = {
                    IconButton(onClick = { onEvent(ChatUiEvent.OpenProfileClicked) }) {
                        Icon(AppIcons.Person, contentDescription = "口味設定")
                    }
                },
                actions = {
                    if (state.showBookingHistory) {
                        IconButton(onClick = { onEvent(ChatUiEvent.OpenBookingHistoryClicked) }) {
                            Icon(AppIcons.Event, contentDescription = "我嘅訂位")
                        }
                    }
                    IconButton(
                        onClick = { onEvent(ChatUiEvent.ClearChatClicked) },
                        enabled = state.canClear,
                    ) {
                        Icon(AppIcons.Delete, contentDescription = "清除對話")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            AnimatedVisibility(visible = state.errorMessage != null) {
                ErrorBanner(
                    message = state.errorMessage.orEmpty(),
                    onDismiss = { onEvent(ChatUiEvent.ErrorDismissed) },
                    onRetry = if (state.canRetry) ({ onEvent(ChatUiEvent.RetryClicked) }) else null,
                )
            }

            Box(Modifier.weight(1f)) {
                when {
                    state.isLoadingHistory -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    state.messages.isEmpty() && !state.isSending -> WelcomeContent(Modifier.align(Alignment.Center))
                    else -> MessageList(state = state, onEvent = onEvent)
                }
            }

            state.offTopicNotice?.let { notice ->
                OffTopicNotice(
                    notice = notice,
                    onSuggestionClick = { onEvent(ChatUiEvent.OffTopicSuggestionClicked(it)) },
                    onDismiss = { onEvent(ChatUiEvent.OffTopicDismissed) },
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            GroupDiningBar(
                groupLabel = state.groupLabel,
                isGroupMode = state.isGroupMode,
                diningFriends = state.diningFriends,
                onOpenPicker = { onEvent(ChatUiEvent.GroupModeClicked) },
                onRemoveFriend = { onEvent(ChatUiEvent.GroupFriendToggled(it)) },
                modifier = Modifier.padding(top = 4.dp),
            )
            QuickPromptChips(
                prompts = state.quickPrompts,
                enabled = !state.isSending,
                onPromptClick = { onEvent(ChatUiEvent.QuickPromptClicked(it)) },
                modifier = Modifier.padding(vertical = 4.dp),
            )
            ChatInputBar(
                onScanMenu = onScanMenu,
                maxLength = state.maxInputLength,
                text = state.inputText,
                canSend = state.canSend,
                isSending = state.isSending,
                onTextChange = { onEvent(ChatUiEvent.InputChanged(it)) },
                onSend = { onEvent(ChatUiEvent.SendClicked) },
            )
        }
    }

    if (state.showGroupPicker) {
        GroupPickerSheet(
            friends = state.groupFriends,
            onToggle = { onEvent(ChatUiEvent.GroupFriendToggled(it)) },
            onClearAll = { onEvent(ChatUiEvent.GroupModeCleared) },
            onImportFriends = { onEvent(ChatUiEvent.ImportFriendsClicked) },
            onDismiss = { onEvent(ChatUiEvent.GroupPickerDismissed) },
        )
    }

    if (state.showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { onEvent(ChatUiEvent.ClearChatDismissed) },
            title = { Text("清除對話？") },
            text = { Text("所有對話同推介都會刪除，冇得復原㗎。") },
            confirmButton = {
                TextButton(onClick = { onEvent(ChatUiEvent.ClearChatConfirmed) }) { Text("清除") }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(ChatUiEvent.ClearChatDismissed) }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun MessageList(state: ChatUiState, onEvent: (ChatUiEvent) -> Unit) {
    val listState = rememberLazyListState()
    val itemCount = state.messages.size + if (state.isSending) 1 else 0

    LaunchedEffect(itemCount) {
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.messages, key = { it.id }) { message ->
            if (message.isFromUser) {
                UserBubble(message.text)
            } else {
                AiBubble(
                    message = message,
                    expandedCardKeys = state.expandedCardKeys,
                    onToggleCard = { onEvent(ChatUiEvent.RestaurantCardToggled(it)) },
                    onOpenMap = { onEvent(ChatUiEvent.OpenMapClicked(it)) },
                    onOpenDetail = { onEvent(ChatUiEvent.RestaurantClicked(it)) },
                    onBook = { onEvent(ChatUiEvent.BookTableClicked(it)) },
                )
            }
        }
        if (state.isSending) {
            item(key = "typing") { AiTypingBubble() }
        }
    }
}

@Composable
private fun WelcomeContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = AppIcons.Restaurant,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Text("你好呀！今日想食咩？", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "話我知你嘅心情、想去邊區同預算，我幫你喺大溫搵間啱心水嘅餐廳。\n記得去左上角設定埋你嘅口味喇！",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview
@Composable
private fun ChatScreenPreview() {
    AppTheme {
        ChatScreen(
            state = ChatUiState(
                messages = listOf(
                    ChatMessageUi(1, true, "Coquitlam 有咩高質日本嘢？", emptyList()),
                    ChatMessageUi(
                        id = 2,
                        isFromUser = false,
                        text = "Coquitlam 都有幾間唔錯㗎！我揀咗間你可能會鍾意嘅：",
                        restaurants = listOf(
                            RestaurantCardUi(
                                key = "2-0",
                                messageId = 2,
                                index = 0,
                                name = "Sample Sushi",
                                cuisine = "日本菜",
                                district = "Coquitlam",
                                address = "123 Sample St, Coquitlam, BC",
                                isAddressVerified = true,
                                priceRange = "$20–$35 CAD",
                                ratingLabel = "4.5",
                                signatureDishes = listOf("三文魚刺身", "炙燒壽司", "烏冬"),
                                reviewSummary = "食客最讚魚生新鮮、份量足。",
                                reason = "刺身新鮮，價錢合理，啱你嘅預算。",
                                thumbnailUrl = null,
                                mapsLocation = "123 Sample St, Coquitlam, BC",
                                bookingUrl = "https://www.opentable.ca/s?term=Sample%20Sushi",
                            ),
                        ),
                    ),
                ),
                sendStatus = SendStatus.Sending,
                expandedCardKeys = setOf("2-0"),
            ),
            onEvent = {},
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}
