package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ReminderLogEntity
import com.example.model.DayCycleSummary
import com.example.model.HistoryFilter
import com.example.model.ReminderSlot
import com.example.model.ReminderSource
import com.example.ui.ReminderUiState
import com.example.ui.components.LiquidGlassFloatingIconButton
import com.example.ui.components.LiquidGlassIconBadge
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LocalLiquidGlass26Enabled
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTimePtBr

@Composable
fun HistoryScreen(
    state: ReminderUiState,
    onSelectFilter: (HistoryFilter) -> Unit,
    onToggleCompleted: (Long, Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onExportPdf: () -> Unit,
    onSendFirstTest: () -> Unit,
    modifier: Modifier = Modifier,
    isExportingPdf: Boolean = false,
) {
    var showClearDialog by remember { mutableStateOf(false) }

    val realLogs = remember(state.logs) { state.logs.filter { it.source != ReminderSource.TEST.code } }
    val totalCount = state.logs.size
    val realTotalCount = realLogs.size
    val completedCount = remember(realLogs) { realLogs.count { it.completed } }
    val completionRate = if (realTotalCount == 0) 0 else (completedCount * 100) / realTotalCount

    val filteredLogs = remember(state.logs, state.filter) {
        when (state.filter) {
            HistoryFilter.ALL -> state.logs
            HistoryFilter.MORNING -> state.logs.filter { it.slotId == ReminderSlot.MORNING.id }
            HistoryFilter.EVENING -> state.logs.filter { it.slotId == ReminderSlot.EVENING.id }
            HistoryFilter.DONE -> state.logs.filter { it.completed }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "history_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.history_title),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = stringResource(R.string.history_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (LocalLiquidGlass26Enabled.current) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassFloatingIconButton(
                                icon = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.history_export_action),
                                onClick = onExportPdf,
                                preferContentBackdrop = false,
                                modifier = Modifier.testTag("export_pdf_button"),
                            )
                            if (totalCount > 0) {
                                LiquidGlassFloatingIconButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.history_clear_action),
                                    onClick = { showClearDialog = true },
                                    preferContentBackdrop = false,
                                    modifier = Modifier.testTag("clear_history_button"),
                                )
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = onExportPdf,
                                enabled = !isExportingPdf,
                                modifier = Modifier.testTag("export_pdf_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.history_export_action),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (totalCount > 0) {
                                IconButton(
                                    onClick = { showClearDialog = true },
                                    modifier = Modifier.testTag("clear_history_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.history_clear_action),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "stats_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatCard(
                        value = realTotalCount.toString(),
                        label = stringResource(R.string.history_stat_total),
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        value = completedCount.toString(),
                        label = stringResource(R.string.history_stat_done),
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        value = "$completionRate%",
                        label = stringResource(R.string.history_stat_rate),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item(key = "share_pdf_card") {
                SharePdfReportCard(
                    totalCount = totalCount,
                    isExporting = isExportingPdf,
                    onSharePdf = onExportPdf,
                )
            }

            if (state.last7Days.isNotEmpty()) {
                item(key = "week_overview") {
                    WeeklyConsistencyCard(days = state.last7Days)
                }
            }

            item(key = "filter_chips") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val chips = listOf(
                        HistoryFilter.ALL to R.string.history_filter_all,
                        HistoryFilter.MORNING to R.string.history_filter_morning,
                        HistoryFilter.EVENING to R.string.history_filter_evening,
                        HistoryFilter.DONE to R.string.history_filter_done,
                    )
                    items(chips, key = { it.first.name }) { (filter, labelRes) ->
                        FilterChip(
                            selected = state.filter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(stringResource(labelRes)) },
                            shape = RoundedCornerShape(50.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = state.filter == filter,
                                borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            ),
                            modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            if (filteredLogs.isEmpty()) {
                item(key = "empty_state") {
                    EmptyHistoryCard(onSendFirstTest = onSendFirstTest)
                }
            } else {
                items(filteredLogs, key = { it.id }) { log ->
                    HistoryLogCard(
                        log = log,
                        onToggleCompleted = { onToggleCompleted(log.id, !log.completed) },
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(if (LocalLiquidGlass26Enabled.current) 104.dp else 12.dp))
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            shape = RoundedCornerShape(26.dp),
            title = { Text(stringResource(R.string.history_clear_dialog_title)) },
            text = { Text(stringResource(R.string.history_clear_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button"),
                ) {
                    Text(
                        text = stringResource(R.string.history_confirm_clear),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.edit_cancel))
                }
            },
        )
    }
}

@Composable
private fun WeeklyConsistencyCard(days: List<DayCycleSummary>) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_weekly_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.history_week_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(
                        color = MaterialTheme.colorScheme.primary,
                        label = stringResource(R.string.history_week_legend_morning),
                    )
                    LegendDot(
                        color = MaterialTheme.colorScheme.secondary,
                        label = stringResource(R.string.history_week_legend_evening),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                days.forEach { day ->
                    val hasAnySlot = day.morningEnabledOnDay || day.eveningEnabledOnDay
                    val allDone = (!day.morningEnabledOnDay || day.morningCompleted) &&
                        (!day.eveningEnabledOnDay || day.eveningCompleted) &&
                        hasAnySlot
                    val dayStatusCd = when {
                        !hasAnySlot -> stringResource(R.string.history_week_day_off_cd, day.shortDayLabel)
                        allDone -> stringResource(R.string.history_week_day_done_cd, day.shortDayLabel)
                        else -> stringResource(R.string.history_week_day_pending_cd, day.shortDayLabel)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {
                                contentDescription = dayStatusCd
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (day.isToday) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = day.shortDayLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (day.isToday) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )

                        SlotDot(
                            completed = day.morningCompleted,
                            enabled = day.morningEnabledOnDay,
                            activeColor = MaterialTheme.colorScheme.primary,
                        )
                        SlotDot(
                            completed = day.eveningCompleted,
                            enabled = day.eveningEnabledOnDay,
                            activeColor = MaterialTheme.colorScheme.secondary,
                        )

                        if (allDone) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(13.dp),
                            )
                        } else {
                            Spacer(modifier = Modifier.height(13.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SlotDot(
    completed: Boolean,
    enabled: Boolean,
    activeColor: Color,
) {
    val fillColor = when {
        completed -> activeColor
        enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    }
    val strokeColor = when {
        completed -> activeColor
        enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        else -> Color.Transparent
    }
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(fillColor)
            .border(1.dp, strokeColor, CircleShape),
    )
}

@Composable
private fun StatCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SharePdfReportCard(
    totalCount: Int,
    isExporting: Boolean,
    onSharePdf: () -> Unit,
) {
    val subtitleText = if (totalCount == 0) {
        stringResource(R.string.history_share_pdf_desc_empty)
    } else {
        pluralStringResource(R.plurals.history_share_pdf_desc_plural, totalCount, totalCount)
    }
    val actionCd = stringResource(R.string.history_share_pdf_cd)

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        onClick = if (isExporting) null else onSharePdf,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = actionCd
            }
            .testTag("share_pdf_report_button"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LiquidGlassIconBadge(
                icon = Icons.Rounded.PictureAsPdf,
                tint = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                size = 44.dp,
                iconSize = 22.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.history_share_pdf_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LiquidGlassSurface(
                shape = RoundedCornerShape(50.dp),
                tint = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                fillAlpha = 0.58f,
                borderWidth = 0.75.dp,
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Text(
                        text = stringResource(
                            if (isExporting) {
                                R.string.history_share_pdf_generating
                            } else {
                                R.string.history_share_pdf_btn
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryLogCard(
    log: ReminderLogEntity,
    onToggleCompleted: () -> Unit,
) {
    val isMorning = log.slotId == ReminderSlot.MORNING.id
    val source = ReminderSource.fromCode(log.source)

    val sourceLabel = when (source) {
        ReminderSource.ALARM -> stringResource(R.string.history_source_alarm)
        ReminderSource.WORKER -> stringResource(R.string.history_source_worker)
        ReminderSource.TEST -> stringResource(R.string.history_source_test)
    }
    val sourceIcon = when (source) {
        ReminderSource.ALARM -> Icons.Rounded.Alarm
        ReminderSource.WORKER -> Icons.Rounded.Shield
        ReminderSource.TEST -> Icons.Rounded.Science
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_log_card_${log.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LiquidGlassIconBadge(
                icon = if (isMorning) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                tint = if (isMorning) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                iconTint = if (isMorning) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                size = 44.dp,
                iconSize = 22.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = log.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = log.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    val formattedDate = remember(log.triggeredAtMillis) {
                        formatDateTimePtBr(log.triggeredAtMillis)
                    }
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusPill(
                        label = sourceLabel,
                        icon = sourceIcon,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            IconButton(
                onClick = onToggleCompleted,
                modifier = Modifier.testTag("toggle_log_done_${log.id}"),
            ) {
                Icon(
                    imageVector = if (log.completed) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = stringResource(
                        if (log.completed) R.string.history_mark_undone_cd else R.string.history_mark_done_cd,
                    ),
                    tint = if (log.completed) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard(
    onSendFirstTest: () -> Unit,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LiquidGlassIconBadge(
                icon = Icons.Rounded.History,
                tint = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                size = 64.dp,
                iconSize = 32.dp,
            )
            Text(
                text = stringResource(R.string.history_empty_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.history_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            FilledTonalButton(
                onClick = onSendFirstTest,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.testTag("empty_history_test_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.history_empty_action))
            }
        }
    }
}
