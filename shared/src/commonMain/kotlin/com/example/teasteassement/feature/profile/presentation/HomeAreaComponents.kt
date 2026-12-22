package com.example.teasteassement.feature.profile.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.teasteassement.core.designsystem.AppIcons
import com.example.teasteassement.core.designsystem.AppTheme
import com.example.teasteassement.core.designsystem.ButtonIconLabel
import com.example.teasteassement.core.designsystem.IconText
import com.example.teasteassement.feature.transit.domain.model.TransitLinks

/** Current home area (or 「未設定」) with change / clear actions. */
@Composable
internal fun HomeAreaContent(homeAreaName: String?, onEvent: (ProfileUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IconText(
            icon = AppIcons.Place,
            text = homeAreaName ?: "未設定",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (homeAreaName == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { onEvent(ProfileUiEvent.HomeAreaClicked) }) {
                ButtonIconLabel(AppIcons.Map, if (homeAreaName == null) "揀區域" else "更改")
            }
            if (homeAreaName != null) {
                OutlinedButton(onClick = { onEvent(ProfileUiEvent.HomeAreaCleared) }) { Text("清除") }
            }
        }
    }
}

/** Searchable list of Metro Vancouver areas, plus a shortcut that snaps the current location to one. */
@Composable
internal fun HomeAreaPickerDialog(picker: HomeAreaPickerState, onEvent: (ProfileUiEvent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onEvent(ProfileUiEvent.HomeAreaPickerDismissed) },
        icon = { androidx.compose.material3.Icon(AppIcons.Place, contentDescription = null) },
        title = { Text("揀屋企所在區域") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = picker.query,
                    onValueChange = { onEvent(ProfileUiEvent.HomeAreaQueryChanged(it)) },
                    placeholder = { Text("搜尋車站、社區或城市，例如 Metrotown") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { onEvent(ProfileUiEvent.HomeAreaFromLocationClicked) },
                    enabled = !picker.isLocating,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (picker.isLocating) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Text("  搵緊你嘅位置…")
                    } else {
                        ButtonIconLabel(AppIcons.Place, "用目前位置揀最近")
                    }
                }
                Text(
                    "只會記住區域名，唔會儲存你嘅確切位置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (picker.areas.isEmpty()) {
                    Text("搵唔到呢個區域", style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(picker.areas, key = { it.id }) { area ->
                            val selected = area.id == picker.selectedId
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEvent(ProfileUiEvent.HomeAreaSelected(area.id)) }
                                    .padding(vertical = 12.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        area.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (selected) FontWeight.SemiBold else null,
                                    )
                                    Text(
                                        area.city,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (selected) {
                                    androidx.compose.material3.Icon(
                                        AppIcons.Check,
                                        contentDescription = "已揀",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onEvent(ProfileUiEvent.HomeAreaPickerDismissed) }) { Text("取消") } },
    )
}

/** 「關於資料來源」: the licence attribution required for the TransLink data. */
@Composable
internal fun DataSourcesContent() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        IconText(AppIcons.Info, "SkyTrain 路線同車站資料", style = MaterialTheme.typography.bodyMedium)
        Text(
            TransitLinks.ATTRIBUTION,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview
@Composable
private fun HomeAreaPickerPreview() {
    AppTheme {
        HomeAreaPickerDialog(
            picker = HomeAreaPickerState(
                areas = listOf(HomeAreaUi("metrotown", "Metrotown", "Burnaby"), HomeAreaUi("richmond-brighouse", "Brighouse", "Richmond")),
                selectedId = "richmond-brighouse",
            ),
            onEvent = {},
        )
    }
}

@Preview
@Composable
private fun HomeAreaContentPreview() {
    AppTheme { HomeAreaContent(homeAreaName = null, onEvent = {}) }
}
