package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.UpdateCheckState
import com.example.model.AppThemeStyle
import com.example.model.ReminderSlot
import com.example.ui.ReminderUiState
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassIconBadge
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LocalLiquidGlass26Enabled
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTimePtBr
import com.example.ui.components.formatDayMonthPtBr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: ReminderUiState,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    onToggleAlternating: (Boolean) -> Unit,
    onToggleFollowUp: (Boolean) -> Unit,
    onSelectFollowUpDelay: (Int) -> Unit,
    onPauseDays: (Int) -> Unit,
    onResumeFromPause: () -> Unit,
    onSelectThemeStyle: (AppThemeStyle) -> Unit,
    onToggleVoiceAlert: (Boolean) -> Unit,
    onPreviewVoice: (ReminderSlot) -> Unit,
    onSendTest: (ReminderSlot) -> Unit,
    onRescheduleAll: () -> Unit,
    onRunWatchdogNow: () -> Unit,
    onResetDefaults: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenSocialX: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val health = state.health
    val isPaused = state.preferences.isPaused(state.nowMillis)
    var showResetDialog by remember { mutableStateOf(false) }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LiquidGlassIconBadge(
                        icon = Icons.Rounded.Settings,
                        tint = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        size = 44.dp,
                        iconSize = 24.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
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
            }

            item(key = "section_system") {
                SectionLabel(stringResource(R.string.settings_section_system))
                Spacer(modifier = Modifier.height(8.dp))
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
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
                            isHealthy = health.watchdogEnqueued,
                            statusLabel = stringResource(
                                if (health.watchdogEnqueued) R.string.settings_status_ok else R.string.settings_status_missing,
                            ),
                        )
                    }
                }
            }

            item(key = "battery_tip") {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    tint = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    fillAlpha = 0.62f,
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
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            IconBadge(Icons.Rounded.Palette)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_theme_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.settings_theme_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AppThemeStyle.entries.forEach { style ->
                                val selected = state.preferences.themeStyle == style
                                val labelRes = when (style) {
                                    AppThemeStyle.SUNSET -> R.string.settings_theme_sunset
                                    AppThemeStyle.OCEAN -> R.string.settings_theme_ocean
                                    AppThemeStyle.FOREST -> R.string.settings_theme_forest
                                    AppThemeStyle.WINTER -> R.string.settings_theme_winter
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectThemeStyle(style) },
                                    label = { Text(stringResource(labelRes)) },
                                    modifier = Modifier.testTag("theme_style_${style.code}"),
                                )
                            }
                        }

                        RowDivider()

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

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                IconBadge(Icons.Rounded.NotificationsActive)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_followup_title),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.settings_followup_desc,
                                            state.preferences.followUpDelayMinutes,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.preferences.followUpEnabled,
                                    onCheckedChange = onToggleFollowUp,
                                    modifier = Modifier.testTag("toggle_follow_up_mode"),
                                )
                            }
                            if (state.preferences.followUpEnabled) {
                                FlowRow(
                                    modifier = Modifier.padding(start = 54.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    listOf(15, 20, 30).forEach { minutes ->
                                        FilterChip(
                                            selected = state.preferences.followUpDelayMinutes == minutes,
                                            onClick = { onSelectFollowUpDelay(minutes) },
                                            label = { Text("$minutes min") },
                                            modifier = Modifier.testTag("followup_delay_$minutes"),
                                        )
                                    }
                                }
                            }
                        }

                        RowDivider()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                IconBadge(Icons.Rounded.PauseCircle)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_pause_title),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = if (isPaused) {
                                            stringResource(
                                                R.string.settings_pause_desc_active,
                                                formatDayMonthPtBr(state.preferences.pausedUntilMillis),
                                            )
                                        } else {
                                            stringResource(R.string.settings_pause_desc_idle)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            FlowRow(
                                modifier = Modifier.padding(start = 54.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (isPaused) {
                                    FilterChip(
                                        selected = true,
                                        onClick = onResumeFromPause,
                                        label = { Text(stringResource(R.string.settings_pause_resume_btn)) },
                                        modifier = Modifier.testTag("settings_resume_pause_btn"),
                                    )
                                } else {
                                    FilterChip(
                                        selected = false,
                                        onClick = { onPauseDays(1) },
                                        label = { Text(stringResource(R.string.settings_pause_today_btn)) },
                                        modifier = Modifier.testTag("settings_pause_today_btn"),
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = { onPauseDays(3) },
                                        label = { Text(stringResource(R.string.settings_pause_3days_btn)) },
                                        modifier = Modifier.testTag("settings_pause_3days_btn"),
                                    )
                                }
                            }
                        }

                        RowDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                IconBadge(Icons.Rounded.RecordVoiceOver)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_voice_title),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_voice_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = state.preferences.voiceAlertEnabled,
                                    onCheckedChange = onToggleVoiceAlert,
                                    modifier = Modifier.testTag("toggle_voice_alert"),
                                )
                            }
                            FlowRow(
                                modifier = Modifier.padding(start = 54.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val morningPlaying = state.previewingVoiceSlot == ReminderSlot.MORNING
                                val eveningPlaying = state.previewingVoiceSlot == ReminderSlot.EVENING
                                LiquidGlassButton(
                                    onClick = { onPreviewVoice(ReminderSlot.MORNING) },
                                    shape = RoundedCornerShape(50.dp),
                                    tint = MaterialTheme.colorScheme.primaryContainer,
                                    fillAlpha = 0.56f,
                                    shadowElevation = 3.dp,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                                    modifier = Modifier.testTag("preview_voice_morning_btn"),
                                ) {
                                    if (morningPlaying) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.settings_voice_preview_morning),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                }
                                LiquidGlassButton(
                                    onClick = { onPreviewVoice(ReminderSlot.EVENING) },
                                    shape = RoundedCornerShape(50.dp),
                                    tint = MaterialTheme.colorScheme.secondaryContainer,
                                    fillAlpha = 0.56f,
                                    shadowElevation = 3.dp,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                                    modifier = Modifier.testTag("preview_voice_evening_btn"),
                                ) {
                                    if (eveningPlaying) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.settings_voice_preview_evening),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                }
                            }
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
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ActionRow(
                            icon = Icons.Rounded.WbSunny,
                            title = "${stringResource(R.string.settings_test_morning_btn)} (${state.preferences.morning.formattedTime})",
                            description = stringResource(R.string.settings_test_morning_desc),
                            actionLabelRes = R.string.settings_action_test,
                            onClick = { onSendTest(ReminderSlot.MORNING) },
                            testTag = "send_test_morning_button",
                        )
                        RowDivider()
                        ActionRow(
                            icon = Icons.Rounded.NightsStay,
                            title = "${stringResource(R.string.settings_test_evening_btn)} (${state.preferences.evening.formattedTime})",
                            description = stringResource(R.string.settings_test_evening_desc),
                            actionLabelRes = R.string.settings_action_test,
                            onClick = { onSendTest(ReminderSlot.EVENING) },
                            testTag = "send_test_evening_button",
                        )
                        RowDivider()
                        ActionRow(
                            icon = Icons.Rounded.Refresh,
                            title = stringResource(R.string.settings_reschedule_btn),
                            description = stringResource(R.string.settings_reschedule_desc),
                            actionLabelRes = R.string.settings_action_run,
                            onClick = onRescheduleAll,
                            testTag = "reschedule_alarms_row",
                        )
                        RowDivider()
                        ActionRow(
                            icon = Icons.Rounded.Shield,
                            title = stringResource(R.string.settings_verify_worker_btn),
                            description = stringResource(R.string.settings_verify_worker_desc),
                            actionLabelRes = R.string.settings_action_run,
                            onClick = onRunWatchdogNow,
                            testTag = "verify_worker_row",
                        )
                        RowDivider()
                        ActionRow(
                            icon = Icons.Rounded.Restore,
                            title = stringResource(R.string.settings_reset_defaults_btn),
                            description = stringResource(R.string.settings_reset_defaults_desc),
                            actionLabelRes = R.string.settings_action_restore,
                            onClick = { showResetDialog = true },
                            testTag = "reset_defaults_row",
                        )
                    }
                }
            }

            item(key = "section_updates") {
                SectionLabel(stringResource(R.string.settings_section_updates))
                Spacer(modifier = Modifier.height(8.dp))
                val updateState = state.updateState
                val isChecking = updateState is UpdateCheckState.Checking || updateState is UpdateCheckState.Downloading
                val updateDescription = when (updateState) {
                    is UpdateCheckState.UpdateAvailable ->
                        stringResource(R.string.updates_home_available_format, updateState.latestTag)
                    is UpdateCheckState.Downloading ->
                        stringResource(R.string.updates_dialog_downloading_title)
                    is UpdateCheckState.ReadyToInstall ->
                        stringResource(R.string.updates_dialog_ready_row_desc, updateState.latestTag)
                    is UpdateCheckState.UpToDate ->
                        stringResource(R.string.updates_home_uptodate_format, updateState.currentVersion)
                    is UpdateCheckState.Error -> updateState.message
                    is UpdateCheckState.Checking -> stringResource(R.string.updates_status_checking)
                    is UpdateCheckState.Idle ->
                        stringResource(
                            R.string.updates_current_version_format,
                            BuildConfig.VERSION_NAME,
                        )
                }

                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isChecking, onClick = onCheckForUpdates)
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("check_updates_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            IconBadge(Icons.Rounded.SystemUpdate)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.updates_check_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = updateDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                val highlightUpdate = updateState is UpdateCheckState.UpdateAvailable ||
                                    updateState is UpdateCheckState.ReadyToInstall
                                StatusPill(
                                    label = when (updateState) {
                                        is UpdateCheckState.UpdateAvailable ->
                                            stringResource(R.string.updates_status_available)
                                        is UpdateCheckState.ReadyToInstall ->
                                            stringResource(R.string.updates_dialog_install_now_btn)
                                        is UpdateCheckState.UpToDate ->
                                            stringResource(R.string.updates_status_uptodate)
                                        is UpdateCheckState.Error ->
                                            stringResource(R.string.updates_status_error)
                                        else -> stringResource(R.string.updates_status_check)
                                    },
                                    containerColor = if (highlightUpdate) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (highlightUpdate) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "app_version_footer_card") {
                val socialXCd = stringResource(R.string.settings_social_x_cd)
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_version_footer_card"),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LiquidGlassIconBadge(
                                icon = Icons.Rounded.WaterDrop,
                                tint = MaterialTheme.colorScheme.primaryContainer,
                                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                                size = 40.dp,
                                iconSize = 20.dp,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.settings_footer_developer),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        RowDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenSocialX)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .semantics { contentDescription = socialXCd }
                                .testTag("settings_social_x_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LiquidGlassSurface(
                                shape = CircleShape,
                                tint = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                fillAlpha = 0.72f,
                                borderWidth = 0.85.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_social_x),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_social_x_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.settings_social_x_handle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(if (LocalLiquidGlass26Enabled.current) 104.dp else 12.dp))
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            shape = RoundedCornerShape(26.dp),
            title = { Text(stringResource(R.string.settings_reset_dialog_title)) },
            text = { Text(stringResource(R.string.settings_reset_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetDefaults()
                    },
                    modifier = Modifier.testTag("confirm_reset_defaults_button"),
                ) {
                    Text(
                        text = stringResource(R.string.settings_reset_dialog_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.edit_cancel))
                }
            },
        )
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
    LiquidGlassIconBadge(
        icon = icon,
        tint = MaterialTheme.colorScheme.surfaceContainer,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        size = 40.dp,
        iconSize = 20.dp,
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f),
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
    isHealthy: Boolean = true,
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
private fun ActionRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    testTag: String,
    trailingIcon: ImageVector? = null,
    actionLabelRes: Int = R.string.settings_action_run,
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
        } else if (LocalLiquidGlass26Enabled.current) {
            LiquidGlassButton(
                onClick = onClick,
                shape = RoundedCornerShape(50.dp),
                tint = MaterialTheme.colorScheme.primaryContainer,
                fillAlpha = 0.56f,
                shadowElevation = 4.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(stringResource(actionLabelRes), style = MaterialTheme.typography.labelLarge)
            }
        } else {
            TextButton(onClick = onClick) {
                Text(stringResource(actionLabelRes))
            }
        }
    }
}
