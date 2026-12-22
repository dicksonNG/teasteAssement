package com.example.teasteassement.feature.booking.presentation.visit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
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
import com.example.teasteassement.feature.booking.domain.model.DepartureOrigin
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Stateless sheet: date, time, party size, origin, live departure preview and the add button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanVisitBottomSheet(
    state: PlanVisitUiState,
    onEvent: (PlanVisitUiEvent) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = { onEvent(PlanVisitUiEvent.Dismiss) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PlanVisitForm(state, onEvent)
        }
    }

    if (state.showDatePicker) DatePickerDialogHost(state.date, onEvent)
    if (state.showTimePicker) TimePickerDialogHost(state.hour, state.minute, onEvent)
}

@Composable
internal fun PlanVisitForm(state: PlanVisitUiState, onEvent: (PlanVisitUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        IconText(
            icon = AppIcons.CalendarAddOn,
            text = "加入日曆／計出門時間",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            iconSize = 24.dp,
            iconTint = MaterialTheme.colorScheme.primary,
        )
        Text(state.restaurantName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    // Date & time
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("幾時去", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { onEvent(PlanVisitUiEvent.DateClicked) }, modifier = Modifier.weight(1f)) {
                ButtonIconLabel(AppIcons.Event, state.dateLabel)
            }
            OutlinedButton(onClick = { onEvent(PlanVisitUiEvent.TimeClicked) }) { Text(state.timeLabel) }
        }
    }

    // Party size
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("人數", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        FilledTonalIconButton(
            onClick = { onEvent(PlanVisitUiEvent.PartySizeChanged(state.partySize - 1)) },
            enabled = state.partySize > PlanVisitUiState.MIN_PARTY,
        ) { Text("−") }
        Text(
            "${state.partySize} 位",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.widthIn(min = 56.dp).padding(horizontal = 8.dp),
        )
        FilledTonalIconButton(
            onClick = { onEvent(PlanVisitUiEvent.PartySizeChanged(state.partySize + 1)) },
            enabled = state.partySize < PlanVisitUiState.MAX_PARTY,
        ) { Text("+") }
    }

    // Origin
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("由邊度出發", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = state.origin == DepartureOrigin.HOME_AREA,
                onClick = { onEvent(PlanVisitUiEvent.OriginSelected(DepartureOrigin.HOME_AREA)) },
                enabled = state.hasHomeArea,
                label = { Text("屋企") },
            )
            FilterChip(
                selected = state.origin == DepartureOrigin.CURRENT_LOCATION,
                onClick = { onEvent(PlanVisitUiEvent.OriginSelected(DepartureOrigin.CURRENT_LOCATION)) },
                label = { Text("目前位置") },
            )
            if (!state.hasHomeArea) {
                TextButton(onClick = { onEvent(PlanVisitUiEvent.SetHomeAreaClicked) }) { Text("去設定") }
            }
        }
    }

    DeparturePreviewCard(state.preview)

    state.errorMessage?.let {
        IconText(AppIcons.Error, it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }

    Button(
        onClick = { onEvent(PlanVisitUiEvent.ConfirmClicked) },
        enabled = state.canConfirm,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (state.isSaving) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
            ButtonIconLabel(AppIcons.CalendarAddOn, "加入日曆")
        }
    }
}

@Composable
private fun DeparturePreviewCard(preview: DeparturePreview) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when (preview) {
                DeparturePreview.Idle, DeparturePreview.Loading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Text("計緊出門時間…", style = MaterialTheme.typography.bodyMedium)
                }
                is DeparturePreview.Ready -> IconText(
                    AppIcons.Train, preview.text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                )
                DeparturePreview.Unavailable -> IconText(
                    AppIcons.Info, "計唔到車程，會照樣加入日曆", style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                "SkyTrain 估算，出發前請 check TransLink 最新情況",
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerDialogHost(date: LocalDate, onEvent: (PlanVisitUiEvent) -> Unit) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds())
    DatePickerDialog(
        onDismissRequest = { onEvent(PlanVisitUiEvent.DatePickerDismissed) },
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = pickerState.selectedDateMillis
                        ?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date }
                    if (picked != null) onEvent(PlanVisitUiEvent.DateSelected(picked)) else onEvent(PlanVisitUiEvent.DatePickerDismissed)
                },
            ) { Text("確定") }
        },
        dismissButton = { TextButton(onClick = { onEvent(PlanVisitUiEvent.DatePickerDismissed) }) { Text("取消") } },
    ) { DatePicker(state = pickerState) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialogHost(hour: Int, minute: Int, onEvent: (PlanVisitUiEvent) -> Unit) {
    val pickerState = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = { onEvent(PlanVisitUiEvent.TimePickerDismissed) },
        title = { Text("揀時間") },
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(onClick = { onEvent(PlanVisitUiEvent.TimeSelected(pickerState.hour, pickerState.minute)) }) { Text("確定") }
        },
        dismissButton = { TextButton(onClick = { onEvent(PlanVisitUiEvent.TimePickerDismissed) }) { Text("取消") } },
    )
}

@Preview
@Composable
private fun PlanVisitFormPreview() {
    AppTheme {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PlanVisitForm(
                state = PlanVisitUiState(
                    isOpen = true,
                    restaurantName = "Sample Ramen House",
                    date = LocalDate(2026, 12, 24),
                    hasHomeArea = false,
                    preview = DeparturePreview.Ready("6:25 出門搭 Expo Line（約 35 分鐘）"),
                ),
                onEvent = {},
            )
        }
    }
}
