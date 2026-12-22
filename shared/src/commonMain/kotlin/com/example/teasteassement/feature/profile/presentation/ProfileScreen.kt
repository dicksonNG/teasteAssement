package com.example.teasteassement.feature.profile.presentation

import com.example.teasteassement.core.designsystem.IconText
import org.koin.compose.koinInject
import com.example.teasteassement.core.platform.ShareLauncher
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.teasteassement.core.designsystem.AppIcons
import com.example.teasteassement.core.designsystem.AppTheme
import com.example.teasteassement.core.location.RequestLocationPermission
import com.example.teasteassement.core.presentation.ObserveAsEffects
import com.example.teasteassement.feature.profile.domain.model.BudgetLevel
import com.example.teasteassement.feature.profile.domain.model.DietaryRestriction
import com.example.teasteassement.feature.profile.domain.model.SpicyLevel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ProfileRoute(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = koinViewModel(),
    shareLauncher: ShareLauncher = koinInject(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    RequestLocationPermission()

    ObserveAsEffects(viewModel.effects) { effect ->
        when (effect) {
            ProfileUiEffect.NavigateBack -> onBack()
            is ProfileUiEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message)
            is ProfileUiEffect.ShareText ->
                if (!shareLauncher.shareText(effect.title, effect.text)) {
                    snackbarHostState.showSnackbar("開唔到分享功能")
                }
        }
    }

    ProfileScreen(state = state, onEvent = viewModel::onEvent, snackbarHostState = snackbarHostState)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onEvent: (ProfileUiEvent) -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("我嘅口味") },
                navigationIcon = {
                    IconButton(onClick = { onEvent(ProfileUiEvent.BackClicked) }) {
                        Icon(AppIcons.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = { SaveStatusIndicator(state.saveStatus, Modifier.padding(end = 16.dp)) },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            ProfileSection("飲食限制", "揀晒你唔食得或者唔想食嘅，AI 會幫你避開") {
                DietaryChips(state.dietaryRestrictions) { onEvent(ProfileUiEvent.DietaryToggled(it)) }
            }
            ProfileSection("食辣程度") {
                SpicySelector(state.spicyLevel) { onEvent(ProfileUiEvent.SpicyLevelSelected(it)) }
            }
            ProfileSection("預算（每位，加幣）", state.budgetLevel.description) {
                BudgetSelector(state.budgetLevel) { onEvent(ProfileUiEvent.BudgetLevelSelected(it)) }
            }
            ProfileSection("鍾意嘅菜系", "可以揀多個") {
                CuisineChips(state.cuisineOptions, state.preferredCuisines) {
                    onEvent(ProfileUiEvent.CuisineToggled(it))
                }
            }
            ProfileSection("我嘅小習慣", "講多啲你嘅喜好，AI 推介時會記住") {
                DynamicTagsEditor(state, onEvent)
            }
            ProfileSection("分享我嘅口味卡", "傳俾朋友，佢哋約飯局時 AI 就會照顧埋你口味（只會分享辣度、預算、菜系同戒口）") {
                ShareMyCardContent(state, onEvent)
            }
            ProfileSection("屋企所在區域", "計出門時間會用嚟做起點（只儲存喺呢部機，唔會分享）") {
                HomeAreaContent(state.homeAreaName, onEvent)
            }
            ProfileSection("飯友口味名單", "匯入朋友嘅口味卡，喺傾偈頁開「飯局模式」就可以一齊揀餐廳") {
                FriendsContent(state.friends, onEvent)
            }
            ProfileSection("關於資料來源") { DataSourcesContent() }
            Text(
                text = "所有改動都會自動儲存",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp),
            )
        }
        state.importDialog?.let { ImportFriendDialog(it, onEvent) }
        state.friendPendingDelete?.let { DeleteFriendDialog(it, onEvent) }
        state.homeAreaPicker?.let { HomeAreaPickerDialog(it, onEvent) }
    }
}

@Composable
private fun SaveStatusIndicator(status: SaveStatus, modifier: Modifier = Modifier) {
    AnimatedContent(targetState = status, modifier = modifier, label = "saveStatus") { current ->
        val style = MaterialTheme.typography.labelLarge
        when (current) {
            SaveStatus.Idle -> Text("自動儲存", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SaveStatus.Saving -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text("儲存緊…", style = style)
            }
            SaveStatus.Saved -> IconText(AppIcons.Check, "已儲存", style = style, color = MaterialTheme.colorScheme.primary, iconSize = 16.dp)
            SaveStatus.Failed -> Text("儲存失敗", style = style, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ProfileSection(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DietaryChips(selected: Set<DietaryRestriction>, onToggle: (DietaryRestriction) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DietaryRestriction.entries.forEach { restriction ->
            SelectableChip(
                label = restriction.label,
                selected = restriction in selected,
                onClick = { onToggle(restriction) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CuisineChips(options: List<String>, selected: List<String>, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { cuisine ->
            SelectableChip(label = cuisine, selected = cuisine in selected, onClick = { onToggle(cuisine) })
        }
    }
}

@Composable
private fun SelectableChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            { Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
    )
}

@Composable
private fun SpicySelector(selected: SpicyLevel, onSelect: (SpicyLevel) -> Unit) {
    val levels = SpicyLevel.entries
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        levels.forEachIndexed { index, level ->
            SegmentedButton(
                selected = level == selected,
                onClick = { onSelect(level) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = levels.size),
                icon = {},
            ) {
                Text(level.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
            }
        }
    }
}

@Composable
private fun BudgetSelector(selected: BudgetLevel, onSelect: (BudgetLevel) -> Unit) {
    val levels = BudgetLevel.entries
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        levels.forEachIndexed { index, level ->
            SegmentedButton(
                selected = level == selected,
                onClick = { onSelect(level) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = levels.size),
                icon = {},
            ) {
                Text(level.symbol, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DynamicTagsEditor(state: ProfileUiState, onEvent: (ProfileUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.tagInput,
                onValueChange = { onEvent(ProfileUiEvent.TagInputChanged(it)) },
                placeholder = { Text("例如：唔鍾意排隊") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onEvent(ProfileUiEvent.AddTagClicked) }),
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(onClick = { onEvent(ProfileUiEvent.AddTagClicked) }, enabled = state.canAddTag) {
                Text("加入")
            }
        }

        if (state.dynamicTags.isEmpty()) {
            Text(
                "未有任何標籤",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.dynamicTags.forEach { tag ->
                    InputChip(
                        selected = true,
                        onClick = { onEvent(ProfileUiEvent.TagRemoved(tag)) },
                        label = { Text(tag) },
                        trailingIcon = {
                            Icon(AppIcons.Close, contentDescription = "刪除 $tag", modifier = Modifier.size(16.dp))
                        },
                    )
                }
            }
        }

        if (state.tagSuggestions.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("建議", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.tagSuggestions.forEach { tag ->
                    SuggestionChip(
                        onClick = { onEvent(ProfileUiEvent.SuggestedTagClicked(tag)) },
                        label = { Text("＋ $tag") },
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun ProfileScreenPreview() {
    AppTheme {
        ProfileScreen(
            state = ProfileUiState(
                isLoading = false,
                dietaryRestrictions = setOf(DietaryRestriction.NO_BEEF),
                spicyLevel = SpicyLevel.MEDIUM,
                preferredCuisines = listOf("日本菜", "港式"),
                dynamicTags = listOf("唔鍾意排隊"),
                saveStatus = SaveStatus.Saved,
                nickname = "阿明",
                homeAreaName = "Burnaby",
                friends = listOf(FriendUi(1, "Karen", listOf(TasteLine(TasteLineKind.SPICE, "食辣：唔辣"), TasteLine(TasteLineKind.FAVORITE, "鍾意：粵菜、點心")))),
            ),
            onEvent = {},
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}
