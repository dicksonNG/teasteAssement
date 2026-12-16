package com.example.teasteassement.feature.booking.presentation

import com.example.teasteassement.core.designsystem.ButtonIconLabel
import com.example.teasteassement.core.designsystem.IconText
import com.example.teasteassement.core.designsystem.AppIcons
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.teasteassement.feature.booking.domain.model.BookingCallState

/** Stateless sheet: everything comes from [state]; every user action goes to [onEvent]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceBookingBottomSheet(
    state: VoiceBookingUiState,
    onEvent: (VoiceBookingUiEvent) -> Unit,
) {
    // Keep the newest transcript line in view while the call is running.
    val scrollState = rememberScrollState()
    val liveLineCount = (state.callState as? BookingCallState.InProgress)?.liveTranscriptLines?.size ?: 0
    LaunchedEffect(liveLineCount) {
        if (liveLineCount > 0) scrollState.animateScrollTo(scrollState.maxValue)
    }

    ModalBottomSheet(
        onDismissRequest = { onEvent(VoiceBookingUiEvent.Dismiss) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SheetHeader(state)
            when (val call = state.callState) {
                BookingCallState.Idle -> BookingForm(state, onEvent)
                is BookingCallState.Dialing -> CallProgress(status = "撥緊號俾 ${state.restaurantName}…", lines = emptyList())
                is BookingCallState.InProgress -> CallProgress(status = call.liveStatus, lines = call.liveTranscriptLines)
                is BookingCallState.Completed -> CallResult(call, state, onEvent)
                is BookingCallState.Failed -> CallFailed(call.reason, onEvent)
            }
        }
    }

    if (state.showLiveCallConfirmation) {
        AlertDialog(
            onDismissRequest = { onEvent(VoiceBookingUiEvent.LiveCallCancelled) },
            title = { Text("確認叫 AI 打出去？") },
            text = {
                Text(
                    "AI 會打去 ${state.restaurantName}（${state.targetPhone}），表明自己係 AI 助手，" +
                        "用「${state.customerName}」名幫你訂 ${state.dateTimeText}、${state.partySize} 位。" +
                        "呢個係真實電話，可能會產生 Vapi 通話費用。",
                )
            },
            confirmButton = { TextButton(onClick = { onEvent(VoiceBookingUiEvent.LiveCallConfirmed) }) { Text("打出去") } },
            dismissButton = { TextButton(onClick = { onEvent(VoiceBookingUiEvent.LiveCallCancelled) }) { Text("取消") } },
        )
    }
}

@Composable
private fun SheetHeader(state: VoiceBookingUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        IconText(
            icon = AppIcons.AiAgent,
            text = "AI 代打訂位",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            iconSize = 24.dp,
            iconTint = MaterialTheme.colorScheme.primary,
        )
        Text(state.restaurantName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookingForm(state: VoiceBookingUiState, onEvent: (VoiceBookingUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Party size
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("人數", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            FilledTonalIconButton(
                onClick = { onEvent(VoiceBookingUiEvent.PartySizeChanged(state.partySize - 1)) },
                enabled = state.partySize > VoiceBookingUiState.MIN_PARTY,
            ) { Text("−") }
            Text(
                "${state.partySize} 位",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.widthIn(min = 56.dp).padding(horizontal = 8.dp),
            )
            FilledTonalIconButton(
                onClick = { onEvent(VoiceBookingUiEvent.PartySizeChanged(state.partySize + 1)) },
                enabled = state.partySize < VoiceBookingUiState.MAX_PARTY,
            ) { Text("+") }
        }

        // Date & time
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("日子同時間", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.dateTimeOptions.forEach { option ->
                    FilterChip(
                        selected = state.dateTimeText == option,
                        onClick = { onEvent(VoiceBookingUiEvent.DateTimeChanged(option)) },
                        label = { Text(option) },
                    )
                }
            }
            OutlinedTextField(
                value = state.dateTimeText,
                onValueChange = { onEvent(VoiceBookingUiEvent.DateTimeChanged(it)) },
                label = { Text("或者自己輸入，例如：12月20號 晏晝 1:00") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        OutlinedTextField(
            value = state.customerName,
            onValueChange = { onEvent(VoiceBookingUiEvent.CustomerNameChanged(it)) },
            label = { Text("訂位名稱（例如：陳生）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.callbackPhone,
            onValueChange = { onEvent(VoiceBookingUiEvent.CallbackPhoneChanged(it)) },
            label = { Text("你嘅聯絡電話") },
            placeholder = { Text("604-555-0123") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.targetPhone,
            onValueChange = { onEvent(VoiceBookingUiEvent.TargetPhoneChanged(it)) },
            label = { Text("餐廳電話") },
            supportingText = {
                Text("AI 會打去呢個號碼，請再核對一次")
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )

        // Special notes
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = state.specialNotes,
                onValueChange = { onEvent(VoiceBookingUiEvent.NotesChanged(it)) },
                label = { Text("特別要求（可選）") },
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.noteSuggestions.forEach { note ->
                    SuggestionChip(
                        onClick = { onEvent(VoiceBookingUiEvent.NoteSuggestionClicked(note)) },
                        label = { Text("＋ $note") },
                    )
                }
            }
        }

        state.formError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = { onEvent(VoiceBookingUiEvent.StartClicked) },
            enabled = state.canStart,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ButtonIconLabel(AppIcons.AiAgent, "叫 AI 幫我打去訂位")
        }
        Text(
            "AI 會表明自己係 AI 助手，只會訂你揀嘅時間，唔會答應任何按金或者付款。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CallProgress(status: String, lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(status, style = MaterialTheme.typography.titleSmall)
        }
        if (lines.isEmpty()) {
            IconText(AppIcons.PhoneInTalk, "等緊餐廳聽電話…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Transcript(lines)
        }
    }
}

@Composable
private fun Transcript(lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lines.forEach { line ->
            val isAi = line.startsWith("AI:")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (isAi) Arrangement.End else Arrangement.Start,
            ) {
                Surface(
                    color = if (isAi) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isAi) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.widthIn(max = 300.dp),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        IconText(
                            icon = if (isAi) AppIcons.AiAgent else AppIcons.Restaurant,
                            text = if (isAi) "AI" else "餐廳",
                            style = MaterialTheme.typography.labelSmall,
                            iconSize = 12.dp,
                        )
                        Text(line.substringAfter(":").trim(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun CallResult(
    result: BookingCallState.Completed,
    state: VoiceBookingUiState,
    onEvent: (VoiceBookingUiEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            color = if (result.isConfirmed) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
            contentColor = if (result.isConfirmed) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                IconText(
                    icon = if (result.isConfirmed) AppIcons.Verified else AppIcons.Warning,
                    text = if (result.isConfirmed) "訂位成功！" else "未能確認訂位",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    iconSize = 22.dp,
                )
                Text(result.summary, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (result.isConfirmed) {
            Button(
                onClick = { onEvent(VoiceBookingUiEvent.AddToCalendarClicked) },
                enabled = !state.isAddingToCalendar,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ButtonIconLabel(AppIcons.Event, "加入手機日曆")
            }
            state.calendarMessage?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                "已自動記低喺「我嘅訂位」。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        result.transcript?.let { transcript ->
            Text("通話內容", style = MaterialTheme.typography.titleSmall)
            Transcript(transcript.lines().filter { it.isNotBlank() })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onEvent(VoiceBookingUiEvent.StartOver) }, modifier = Modifier.weight(1f)) { Text("再訂多次") }
            Button(onClick = { onEvent(VoiceBookingUiEvent.Dismiss) }, modifier = Modifier.weight(1f)) { Text("完成") }
        }
    }
}

@Composable
private fun CallFailed(reason: String, onEvent: (VoiceBookingUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconText(AppIcons.Error, reason, modifier = Modifier.padding(16.dp), iconSize = 20.dp)
        }
        Button(onClick = { onEvent(VoiceBookingUiEvent.StartOver) }, modifier = Modifier.fillMaxWidth()) { Text("再試一次") }
    }
}
