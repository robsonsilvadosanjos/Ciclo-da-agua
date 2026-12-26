package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ALL_WEEKDAYS
import com.example.model.ReminderSlot
import com.example.model.SlotConfig
import java.util.Calendar

private data class WeekdayOption(
    val dayConst: Int,
    val shortLetter: String,
    val fullName: String,
)

private val WEEKDAY_OPTIONS = listOf(
    WeekdayOption(Calendar.SUNDAY, "D", "Domingo"),
    WeekdayOption(Calendar.MONDAY, "S", "Segunda-feira"),
    WeekdayOption(Calendar.TUESDAY, "T", "Terça-feira"),
    WeekdayOption(Calendar.WEDNESDAY, "Q", "Quarta-feira"),
    WeekdayOption(Calendar.THURSDAY, "Q", "Quinta-feira"),
    WeekdayOption(Calendar.FRIDAY, "S", "Sexta-feira"),
    WeekdayOption(Calendar.SATURDAY, "S", "Sábado"),
)

private val MON_TO_FRI = setOf(
    Calendar.MONDAY,
    Calendar.TUESDAY,
    Calendar.WEDNESDAY,
    Calendar.THURSDAY,
    Calendar.FRIDAY,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditSlotSheet(
    config: SlotConfig,
    alternatingEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        hour: Int,
        minute: Int,
        title: String,
        messageA: String,
        messageB: String,
        daysOfWeek: Set<Int>,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var hour by remember(config) { mutableIntStateOf(config.hour) }
    var minute by remember(config) { mutableIntStateOf(config.minute) }
    var title by remember(config) { mutableStateOf(config.title) }
    var messageA by remember(config) { mutableStateOf(config.messageA) }
    var messageB by remember(config) { mutableStateOf(config.messageB) }
    var selectedDays by remember(config) { mutableStateOf(config.daysOfWeek) }
    var showExactTimePicker by remember { mutableStateOf(false) }

    val isMorning = config.slot == ReminderSlot.MORNING
    val accentContainer = if (isMorning) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val accentContent = if (isMorning) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LiquidGlassIconBadge(
                    icon = if (isMorning) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                    tint = accentContainer,
                    iconTint = accentContent,
                    size = 44.dp,
                    iconSize = 22.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (isMorning) R.string.edit_sheet_title_morning else R.string.edit_sheet_title_evening,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "%02d:%02d".format(hour, minute),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Full hour + minute stepper + exact clock picker button
            LiquidGlassWell(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.edit_field_time),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accentContainer.copy(alpha = 0.85f),
                            contentColor = accentContent,
                            onClick = { showExactTimePicker = true },
                            modifier = Modifier.testTag("open_exact_time_picker"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "%02d:%02d".format(hour, minute),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TimeUnitStepper(
                            label = stringResource(R.string.edit_field_hour),
                            valueText = "%02dh".format(hour),
                            onMinus = { hour = (hour + 23) % 24 },
                            onPlus = { hour = (hour + 1) % 24 },
                            minusTag = "hour_minus_button",
                            plusTag = "hour_plus_button",
                            modifier = Modifier.weight(1f),
                        )
                        TimeUnitStepper(
                            label = stringResource(R.string.edit_field_minute),
                            valueText = "%02dm".format(minute),
                            onMinus = { minute = if (minute < 5) 55 else minute - 5 },
                            onPlus = { minute = if (minute >= 55) 0 else minute + 5 },
                            minusTag = "minute_minus_button",
                            plusTag = "minute_plus_button",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Weekdays selector
            LiquidGlassWell(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.edit_field_days),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = selectedDays.size == ALL_WEEKDAYS.size,
                                onClick = { selectedDays = ALL_WEEKDAYS },
                                label = { Text(stringResource(R.string.edit_days_everyday)) },
                            )
                            FilterChip(
                                selected = selectedDays == MON_TO_FRI,
                                onClick = { selectedDays = MON_TO_FRI },
                                label = { Text(stringResource(R.string.edit_days_weekdays)) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        WEEKDAY_OPTIONS.forEach { option ->
                            val selected = option.dayConst in selectedDays
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (selected && selectedDays.size > 1) {
                                            selectedDays = selectedDays - option.dayConst
                                        } else if (!selected) {
                                            selectedDays = selectedDays + option.dayConst
                                        }
                                    }
                                    .semantics {
                                        contentDescription = option.fullName
                                    }
                                    .testTag("weekday_chip_${option.dayConst}"),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) {
                                        accentContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f)
                                    },
                                    contentColor = if (selected) {
                                        accentContent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        },
                                    ),
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = option.shortLetter,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.edit_field_title)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_title_input"),
            )

            OutlinedTextField(
                value = messageA,
                onValueChange = { messageA = it },
                label = { Text(stringResource(R.string.edit_field_message_a)) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_message_a_input"),
            )

            if (alternatingEnabled) {
                OutlinedTextField(
                    value = messageB,
                    onValueChange = { messageB = it },
                    label = { Text(stringResource(R.string.edit_field_message_b)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_message_b_input"),
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("edit_cancel_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(stringResource(R.string.edit_cancel))
                }
                Button(
                    onClick = {
                        onSave(hour, minute, title, messageA, messageB, selectedDays)
                    },
                    enabled = title.isNotBlank() && messageA.isNotBlank(),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("edit_save_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(stringResource(R.string.edit_save))
                }
            }
        }
    }

    if (showExactTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = hour,
            initialMinute = minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showExactTimePicker = false },
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
            shape = RoundedCornerShape(26.dp),
            title = { Text(stringResource(R.string.edit_field_time)) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                Button(
                    onClick = {
                        hour = timePickerState.hour
                        minute = timePickerState.minute
                        showExactTimePicker = false
                    },
                ) {
                    Text(stringResource(R.string.edit_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExactTimePicker = false }) {
                    Text(stringResource(R.string.edit_cancel))
                }
            },
        )
    }
}

@Composable
private fun TimeUnitStepper(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    minusTag: String,
    plusTag: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilledTonalIconButton(
                onClick = onMinus,
                modifier = Modifier.testTag(minusTag),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = stringResource(R.string.edit_decrease_cd, label),
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            FilledTonalIconButton(
                onClick = onPlus,
                modifier = Modifier.testTag(plusTag),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.edit_increase_cd, label),
                )
            }
        }
    }
}
