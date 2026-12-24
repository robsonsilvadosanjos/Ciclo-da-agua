package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.NextReminderInfo
import com.example.model.ReminderSlot
import com.example.model.SlotConfig
import com.example.ui.ReminderUiState
import com.example.ui.components.BannerArtwork
import com.example.ui.components.LiquidGlassIconBadge
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LiquidGlassWell
import com.example.ui.components.StatusPill
import com.example.ui.components.formatClockTime
import com.example.ui.components.formatCountdown

@Composable
fun HomeScreen(
    state: ReminderUiState,
    onToggleSlot: (ReminderSlot, Boolean) -> Unit,
    onEditSlot: (ReminderSlot) -> Unit,
    onSendTest: (ReminderSlot) -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val morningPreview = state.morningPreview
    val eveningPreview = state.eveningPreview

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
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.home_greeting),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusPill(
                        label = stringResource(
                            if (state.health.exactAlarmsGranted) R.string.home_badge_exact else R.string.home_badge_standard,
                        ),
                        icon = if (state.health.exactAlarmsGranted) Icons.Rounded.Verified else Icons.Rounded.Schedule,
                        containerColor = if (state.health.exactAlarmsGranted) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (state.health.exactAlarmsGranted) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            item(key = "hero") {
                NextReminderHeroCard(
                    nextReminder = state.nextReminder,
                    nowMillis = state.nowMillis,
                    watchdogActive = state.health.watchdogEnqueued,
                )
            }

            item(key = "permission_banner") {
                AnimatedVisibility(
                    visible = !state.health.notificationsGranted || !state.health.exactAlarmsGranted,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    if (!state.health.notificationsGranted) {
                        ActionBanner(
                            icon = Icons.Rounded.NotificationsOff,
                            title = stringResource(R.string.home_permission_banner_title),
                            description = stringResource(R.string.home_permission_banner_desc),
                            actionLabel = stringResource(R.string.home_permission_banner_action),
                            onClick = onRequestNotifications,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            testTag = "request_notifications_banner_btn",
                        )
                    } else if (!state.health.exactAlarmsGranted) {
                        ActionBanner(
                            icon = Icons.Rounded.Alarm,
                            title = stringResource(R.string.home_exact_alarm_banner_title),
                            description = stringResource(R.string.home_exact_alarm_banner_desc),
                            actionLabel = stringResource(R.string.home_exact_alarm_banner_action),
                            onClick = onOpenExactAlarmSettings,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            testTag = "request_exact_alarm_banner_btn",
                        )
                    }
                }
            }

            item(key = "schedules_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_section_schedules),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (state.preferences.alternatingEnabled) {
                        StatusPill(
                            label = stringResource(R.string.home_alternating_active),
                            icon = Icons.Rounded.Autorenew,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "morning_card") {
                ScheduleSlotCard(
                    config = state.preferences.morning,
                    previewMessage = morningPreview.first,
                    usingVariantB = morningPreview.second,
                    alternatingEnabled = state.preferences.alternatingEnabled,
                    onToggle = { onToggleSlot(ReminderSlot.MORNING, it) },
                    onEdit = { onEditSlot(ReminderSlot.MORNING) },
                )
            }

            item(key = "evening_card") {
                ScheduleSlotCard(
                    config = state.preferences.evening,
                    previewMessage = eveningPreview.first,
                    usingVariantB = eveningPreview.second,
                    alternatingEnabled = state.preferences.alternatingEnabled,
                    onToggle = { onToggleSlot(ReminderSlot.EVENING, it) },
                    onEdit = { onEditSlot(ReminderSlot.EVENING) },
                )
            }

            item(key = "quick_test") {
                val testSlot = state.nextReminder?.slot ?: ReminderSlot.MORNING
                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    tint = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = { onSendTest(testSlot) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .semantics { role = Role.Button }
                        .testTag("send_test_notification_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 15.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            text = stringResource(R.string.home_send_test),
                            style = MaterialTheme.typography.labelLarge,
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
private fun NextReminderHeroCard(
    nextReminder: NextReminderInfo?,
    nowMillis: Long,
    watchdogActive: Boolean,
) {
    val isMorning = nextReminder?.slot != ReminderSlot.EVENING
    val bannerRes = if (isMorning) {
        R.drawable.img_morning_banner_clean_1798117858267
    } else {
        R.drawable.img_evening_banner_1798117841274
    }
    val bannerCd = stringResource(
        if (isMorning) R.string.cd_banner_morning else R.string.cd_banner_evening,
    )
    val scrimColors = if (isMorning) {
        listOf(
            Color(0xFF3E1905).copy(alpha = 0.80f),
            Color(0xFF7D340C).copy(alpha = 0.45f),
            Color(0xFF3E1905).copy(alpha = 0.15f),
        )
    } else {
        listOf(
            Color(0xFF0D1730).copy(alpha = 0.84f),
            Color(0xFF1E3058).copy(alpha = 0.50f),
            Color(0xFF0D1730).copy(alpha = 0.18f),
        )
    }

    val heroShape = RoundedCornerShape(28.dp)
    val heroRimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.55f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.28f),
        ),
    )

    Card(
        shape = heroShape,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, heroRimBrush),
        modifier = Modifier
            .fillMaxWidth()
            .height(216.dp)
            .testTag("hero_next_reminder_card"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            BannerArtwork(
                drawableRes = bannerRes,
                contentDescription = bannerCd,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(scrimColors)),
            )
            // Soft top-edge glass sheen overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.05f),
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        label = stringResource(R.string.home_next_reminder_label),
                        icon = if (nextReminder == null) {
                            Icons.Rounded.AlarmOff
                        } else if (isMorning) {
                            Icons.Rounded.WbSunny
                        } else {
                            Icons.Rounded.NightsStay
                        },
                        containerColor = Color.White.copy(alpha = 0.20f),
                        contentColor = Color.White,
                    )

                    if (watchdogActive) {
                        StatusPill(
                            label = stringResource(R.string.home_badge_watchdog),
                            icon = Icons.Rounded.Shield,
                            containerColor = Color.White.copy(alpha = 0.18f),
                            contentColor = Color.White,
                        )
                    }
                }

                if (nextReminder != null) {
                    val dayText = stringResource(
                        if (nextReminder.isToday) R.string.home_today_label else R.string.home_tomorrow_label,
                    )
                    val countdown = formatCountdown(nextReminder.triggerAtMillis, nowMillis)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = formatClockTime(nextReminder.triggerAtMillis),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 52.sp,
                                    lineHeight = 54.sp,
                                ),
                                color = Color.White,
                            )
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = Color.White.copy(alpha = 0.22f),
                                border = BorderStroke(
                                    0.75.dp,
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.65f),
                                            Color.White.copy(alpha = 0.18f),
                                        ),
                                    ),
                                ),
                                modifier = Modifier.padding(bottom = 8.dp),
                            ) {
                                Text(
                                    text = "$dayText • ${stringResource(R.string.home_countdown_prefix)} $countdown",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                        Text(
                            text = nextReminder.messagePreview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.home_all_paused_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Text(
                            text = stringResource(R.string.home_all_paused_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.90f),
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleSlotCard(
    config: SlotConfig,
    previewMessage: String,
    usingVariantB: Boolean,
    alternatingEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    val isMorning = config.slot == ReminderSlot.MORNING
    val iconContainer = if (isMorning) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val iconColor = if (isMorning) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val activeAccent = if (isMorning) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val slotLabel = stringResource(
        if (isMorning) R.string.home_slot_morning else R.string.home_slot_evening,
    )
    val cycleNote = when {
        !alternatingEnabled -> stringResource(R.string.home_cycle_note_fixed)
        usingVariantB -> stringResource(R.string.home_cycle_note_b)
        else -> stringResource(R.string.home_cycle_note_morning)
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        tint = if (config.enabled) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        fillAlpha = if (config.enabled) null else 0.48f,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("slot_card_${config.slot.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    LiquidGlassIconBadge(
                        icon = if (isMorning) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                        tint = iconContainer,
                        iconTint = iconColor,
                        size = 48.dp,
                        iconSize = 24.dp,
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = config.formattedTime,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (config.enabled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                text = slotLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (config.enabled) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if (config.enabled) config.title else stringResource(R.string.home_slot_paused),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                val toggleCd = stringResource(
                    if (isMorning) R.string.cd_toggle_morning else R.string.cd_toggle_evening,
                )
                Switch(
                    checked = config.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = activeAccent,
                        checkedThumbColor = Color.White,
                    ),
                    modifier = Modifier
                        .semantics { contentDescription = toggleCd }
                        .testTag("toggle_slot_${config.slot.id}"),
                )
            }

            LiquidGlassWell(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = previewMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(
                        alpha = if (config.enabled) 0.9f else 0.55f,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (alternatingEnabled) Icons.Rounded.Autorenew else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = cycleNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                TextButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_slot_${config.slot.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.home_edit_slot))
                }
            }
        }
    }
}

@Composable
private fun ActionBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    testTag: String,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        tint = containerColor,
        contentColor = contentColor,
        fillAlpha = 0.72f,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.85f),
                )
            }
            Button(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag(testTag),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
