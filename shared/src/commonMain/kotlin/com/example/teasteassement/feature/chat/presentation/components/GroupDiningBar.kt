package com.example.teasteassement.feature.chat.presentation.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChipDefaults
import com.example.teasteassement.core.designsystem.ButtonIconLabel
import com.example.teasteassement.core.designsystem.IconText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.teasteassement.core.designsystem.AppIcons
import com.example.teasteassement.feature.chat.presentation.GroupFriendUi

/**
 * 「👥 飯局模式」 row above the input bar: the toggle chip ("我 + 2位朋友" when active) followed
 * by a compact chip per friend joining (tap ✕ to drop them).
 */
@Composable
fun GroupDiningBar(
    groupLabel: String,
    isGroupMode: Boolean,
    diningFriends: List<GroupFriendUi>,
    onOpenPicker: () -> Unit,
    onRemoveFriend: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = isGroupMode,
            onClick = onOpenPicker,
            label = { Text(groupLabel) },
            leadingIcon = { Icon(AppIcons.Group, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) },
        )
        diningFriends.forEach { friend ->
            InputChip(
                selected = false,
                onClick = { onRemoveFriend(friend.id) },
                label = { Text(friend.nickname) },
                trailingIcon = {
                    Icon(AppIcons.Close, contentDescription = "唔叫 ${friend.nickname}")
                },
                colors = InputChipDefaults.inputChipColors(),
            )
        }
    }
}

/** Pick which saved friends are joining this meal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupPickerSheet(
    friends: List<GroupFriendUi>,
    onToggle: (Long) -> Unit,
    onClearAll: () -> Unit,
    onImportFriends: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconText(AppIcons.Group, "今餐邊個一齊食？", style = MaterialTheme.typography.titleLarge, iconSize = 24.dp, iconTint = MaterialTheme.colorScheme.primary)
            Text(
                "AI 會合併大家嘅口味：全部人嘅戒口都會避開，辣度同預算以最保守嗰位為準。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (friends.isEmpty()) {
                Text(
                    "仲未有飯友。叫朋友分享佢嘅口味卡，再去「我嘅口味」匯入。",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                Button(onClick = onImportFriends, modifier = Modifier.fillMaxWidth()) { ButtonIconLabel(AppIcons.Import, "去匯入朋友口味") }
                return@Column
            }
            friends.forEach { friend ->
                Row(
                    Modifier.fillMaxWidth().clickable { onToggle(friend.id) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = friend.isSelected, onCheckedChange = { onToggle(friend.id) })
                    Text(friend.nickname, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onClearAll, enabled = friends.any { it.isSelected }) { Text("淨係我自己") }
                TextButton(onClick = onImportFriends) { Text("匯入更多飯友") }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                val count = friends.count { it.isSelected }
                Text(if (count == 0) "完成" else "完成（我 + ${count}位朋友）")
            }
        }
    }
}
