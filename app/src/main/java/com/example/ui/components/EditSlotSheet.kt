package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ReminderSlot
import com.example.model.SlotConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSlotSheet(
    config: SlotConfig,
    alternatingEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (minute: Int, title: String, messageA: String, messageB: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var minute by remember(config) { mutableIntStateOf(config.minute) }
    var title by remember(config) { mutableStateOf(config.title) }
    var messageA by remember(config) { mutableStateOf(config.messageA) }
    var messageB by remember(config) { mutableStateOf(config.messageB) }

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
        containerColor = MaterialTheme.colorScheme.surface,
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
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentContainer,
                    contentColor = accentContent,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = if (isMorning) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                        contentDescription = null,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                Column {
                    Text(
                        text = stringResource(
                            if (isMorning) R.string.edit_sheet_title_morning else R.string.edit_sheet_title_evening,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "%02d:%02d".format(config.hour, minute),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Minute picker stepper
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.edit_field_minute),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = "Base fixa: %02dh".format(config.hour),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalIconButton(
                            onClick = { minute = if (minute == 0) 55 else (minute - 5).coerceAtLeast(0) },
                            modifier = Modifier.testTag("minute_minus_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Diminuir 5 minutos",
                            )
                        }
                        Text(
                            text = "%02d:%02d".format(config.hour, minute),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        FilledTonalIconButton(
                            onClick = { minute = if (minute >= 55) 0 else (minute + 5).coerceAtMost(59) },
                            modifier = Modifier.testTag("minute_plus_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Aumentar 5 minutos",
                            )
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
                        onSave(minute, title, messageA, messageB)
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
            Spacer(modifier = Modifier.width(1.dp))
        }
    }
}
