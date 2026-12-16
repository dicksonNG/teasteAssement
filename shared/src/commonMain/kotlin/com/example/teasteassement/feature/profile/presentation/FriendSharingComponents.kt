package com.example.teasteassement.feature.profile.presentation

import com.example.teasteassement.core.designsystem.ButtonIconLabel
import com.example.teasteassement.core.designsystem.IconText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.teasteassement.core.designsystem.AppIcons

/** 「分享我嘅口味卡」: nickname + share button. */
@Composable
internal fun ShareMyCardContent(state: ProfileUiState, onEvent: (ProfileUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.nickname,
            onValueChange = { onEvent(ProfileUiEvent.NicknameChanged(it)) },
            label = { Text("朋友點叫你？") },
            placeholder = { Text("例如：阿明") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onEvent(ProfileUiEvent.ShareCardClicked) },
            enabled = state.canShare,
            modifier = Modifier.fillMaxWidth(),
        ) { ButtonIconLabel(AppIcons.Share, "分享我嘅口味卡") }
        if (!state.canShare) {
            Text(
                "填咗稱呼先可以分享",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 「飯友口味名單」 + import button. */
@Composable
internal fun FriendsContent(friends: List<FriendUi>, onEvent: (ProfileUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = { onEvent(ProfileUiEvent.ImportClicked) },
            modifier = Modifier.fillMaxWidth(),
        ) { ButtonIconLabel(AppIcons.Import, "匯入朋友口味") }

        if (friends.isEmpty()) {
            Text(
                "未有飯友。叫朋友喺佢個 App 撳「分享我嘅口味卡」，再將訊息貼過嚟就得。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        friends.forEach { friend -> FriendCard(friend, onDelete = { onEvent(ProfileUiEvent.DeleteFriendClicked(friend)) }) }
    }
}

@Composable
private fun FriendCard(friend: FriendUi, onDelete: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                IconText(AppIcons.Person, friend.nickname, style = MaterialTheme.typography.titleSmall, iconTint = MaterialTheme.colorScheme.primary)
                friend.summaryLines.forEach { line ->
                    IconText(
                        icon = line.kind.icon,
                        text = line.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        iconSize = 14.dp,
                        maxLines = 2,
                    )
                }
            }
            IconButton(onClick = onDelete) { Icon(AppIcons.Delete, contentDescription = "刪除 ${friend.nickname}") }
        }
    }
}

/** Paste a friend's share message/link, preview the decoded card, then save. */
@Suppress("DEPRECATION") // LocalClipboardManager: the replacement Clipboard API is suspend + platform-typed.
@Composable
internal fun ImportFriendDialog(dialog: ImportDialogState, onEvent: (ProfileUiEvent) -> Unit) {
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = { onEvent(ProfileUiEvent.ImportDismissed) },
        icon = { Icon(AppIcons.Import, contentDescription = null) },
        title = { Text("匯入朋友口味") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("貼上朋友分享嘅訊息或者 link", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = dialog.input,
                    onValueChange = { onEvent(ProfileUiEvent.ImportInputChanged(it)) },
                    placeholder = { Text("vancitydine://profile?p=…") },
                    isError = dialog.isInvalid,
                    supportingText = if (dialog.isInvalid) {
                        { Text("搵唔到有效嘅口味卡，記得連條 link 一齊複製") }
                    } else null,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                )
                OutlinedButton(
                    onClick = { onEvent(ProfileUiEvent.ImportPasted(clipboard.getText()?.text)) },
                    modifier = Modifier.fillMaxWidth(),
                ) { ButtonIconLabel(AppIcons.Paste, "貼上剪貼簿內容") }

                dialog.preview?.let { preview ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconText(AppIcons.Person, preview.nickname, style = MaterialTheme.typography.titleSmall)
                            preview.lines.forEach {
                                IconText(it.kind.icon, it.text, style = MaterialTheme.typography.bodySmall, iconSize = 14.dp)
                            }
                            if (dialog.updatesExisting) {
                                Text(
                                    "已經有「${preview.nickname}」，儲存會更新佢嘅口味",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onEvent(ProfileUiEvent.ImportConfirmed) }, enabled = dialog.canSave) {
                if (dialog.isSaving) CircularProgressIndicator(Modifier.padding(end = 8.dp).heightIn(max = 16.dp), strokeWidth = 2.dp)
                Text(if (dialog.updatesExisting) "更新飯友" else "加做飯友")
            }
        },
        dismissButton = { TextButton(onClick = { onEvent(ProfileUiEvent.ImportDismissed) }) { Text("取消") } },
    )
}

@Composable
internal fun DeleteFriendDialog(friend: FriendUi, onEvent: (ProfileUiEvent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onEvent(ProfileUiEvent.DeleteFriendDismissed) },
        title = { Text("刪除「${friend.nickname}」？") },
        text = { Text("佢嘅口味會由飯友名單移除，之後要佢再分享先加得返。") },
        confirmButton = { TextButton(onClick = { onEvent(ProfileUiEvent.DeleteFriendConfirmed) }) { Text("刪除") } },
        dismissButton = { TextButton(onClick = { onEvent(ProfileUiEvent.DeleteFriendDismissed) }) { Text("取消") } },
    )
}
