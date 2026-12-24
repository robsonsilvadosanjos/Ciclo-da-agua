package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.ReminderUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTimePtBr

@Composable
fun SettingsScreen(
    state: ReminderUiState,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    onToggleAlternating: (Boolean) -> Unit,
    onRescheduleAll: () -> Unit,
    onRunWatchdogNow: () -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val health = state.health

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "settings_header") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "section_system") {
                SectionLabel(stringResource(R.string.settings_section_system))
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HealthRow(
                            icon = Icons.Rounded.Notifications,
                            title = stringResource(R.string.settings_notif_title),
                            description = stringResource(
                                if (health.notificationsGranted) {
                                    R.string.settings_notif_desc_ok
                                } else {
                                    R.string.settings_notif_desc_missing
                                },
                            ),
                            isHealthy = health.notificationsGranted,
                            statusLabel = stringResource(
                                if (health.notificationsGranted) R.string.settings_status_ok else R.string.settings_status_missing,
                            ),
                            onClick = onRequestNotifications,
                            testTag = "settings_notif_row",
                        )
                        RowDivider()
                        HealthRow(
                            icon = Icons.Rounded.Alarm,
                            title = stringResource(R.string.settings_exact_title),
                            description = stringResource(
                                if (health.exactAlarmsGranted) {
                                    R.string.settings_exact_desc_ok
                                } else {
                                    R.string.settings_exact_desc_missing
                                },
                            ),
                            isHealthy = health.exactAlarmsGranted,
                            statusLabel = stringResource(
                                if (health.exactAlarmsGranted) R.string.settings_status_ok else R.string.settings_status_action,
                            ),
                            onClick = onOpenExactAlarmSettings,
                            testTag = "settings_exact_alarm_row",
                        )
                        RowDivider()
                        HealthRow(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = stringResource(R.string.settings_battery_title),
                            description = stringResource(
                                if (health.ignoringBatteryOptimizations) {
                                    R.string.settings_battery_desc_ok
                                } else {
                                    R.string.settings_battery_desc_restricted
                                },
                            ),
                            isHealthy = health.ignoringBatteryOptimizations,
                            statusLabel = stringResource(
                                if (health.ignoringBatteryOptimizations) {
                                    R.string.settings_status_ok
                                } else {
                                    R.string.settings_status_restricted
                                },
                            ),
                            onClick = onOpenBatterySettings,
                            testTag = "settings_battery_row",
                        )
                        RowDivider()
                        StaticInfoRow(
                            icon = Icons.Rounded.PowerSettingsNew,
                            title = stringResource(R.string.settings_boot_title),
                            description = stringResource(R.string.settings_boot_desc),
                            statusLabel = stringResource(R.string.settings_status_ok),
                        )
                        RowDivider()
                        val lastCheckText = if (state.preferences.lastWatchdogCheckMillis > 0L) {
                            "${stringResource(R.string.settings_last_check_prefix)} ${formatDateTimePtBr(state.preferences.lastWatchdogCheckMillis)}"
                        } else {
                            "${stringResource(R.string.settings_last_check_prefix)} ${stringResource(R.string.settings_last_check_never)}"
                        }
                        StaticInfoRow(
                            icon = Icons.Rounded.Shield,
                            title = stringResource(R.string.settings_worker_title),
                            description = "${stringResource(R.string.settings_worker_desc)}\n$lastCheckText",
                            statusLabel = stringResource(
                                if (health.watchdogEnqueued) R.string.settings_status_ok else R.string.settings_status_missing,
                            ),
                        )
                    }
                }
            }

            item(key = "battery_tip") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.settings_battery_tip),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            item(key = "section_behavior") {
                SectionLabel(stringResource(R.string.settings_section_behavior))
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            IconBadge(Icons.Rounded.Autorenew)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_alternating_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.settings_alternating_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.preferences.alternatingEnabled,
                                onCheckedChange = onToggleAlternating,
                                modifier = Modifier.testTag("toggle_alternating_mode"),
                            )
                        }
                        RowDivider()
                        ActionRow(
                            icon = Icons.Rounded.Tune,
                            title = stringResource(R.string.settings_sound_title),
                            description = stringResource(R.string.settings_sound_desc),
                            trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                            onClick = onOpenChannelSettings,
                            testTag = "open_channel_settings_row",
                        )
                    }
                }
            }

            item(key = "section_diagnostics") {
                SectionLabel(stringResource(R.string.settings_section_diagnostics))
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ActionRow(
                            icon = Icons.Rounded.Refresh,
                            title = stringResource(R.string.settings_reschedule_btn),
                            description = "Atualiza 09:00 e 18:00 no AlarmManager",
                            onClick = onRescheduleAll,
                            testTag = "reschedule_alarms_row",
                        )
                        RowDivider()
                        ActionRow(
                            icon = Icons.Rounded.Shield,
                            title = stringResource(R.string.settings_verify_worker_btn),
                            description = "Executa checagem imediata de redundância",
                            onClick = onRunWatchdogNow,
                            testTag = "verify_worker_row",
                        )
                        RowDivider()
                        ActionRow(
                            icon = Icons.Rounded.Restore,
                            title = stringResource(R.string.settings_reset_defaults_btn),
                            description = "Reinicia horários para :00 e textos iniciais",
                            onClick = onResetDefaults,
                            testTag = "reset_defaults_row",
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun IconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )
}

@Composable
private fun HealthRow(
    icon: ImageVector,
    title: String,
    description: String,
    isHealthy: Boolean,
    statusLabel: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(icon)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusPill(
            label = statusLabel,
            icon = if (isHealthy) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            containerColor = if (isHealthy) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            contentColor = if (isHealthy) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            },
        )
    }
}

@Composable
private fun StaticInfoRow(
    icon: ImageVector,
    title: String,
    description: String,
    statusLabel: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(icon)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusPill(
            label = statusLabel,
            icon = Icons.Rounded.CheckCircle,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    testTag: String,
    trailingIcon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(icon)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        } else {
            TextButton(onClick = onClick) {
                Text(stringResource(R.string.settings_status_action))
            }
        }
    }
}
