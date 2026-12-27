package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ReminderPreferences
import com.example.model.NextReminderInfo
import com.example.model.ReminderSlot
import com.example.model.SlotConfig
import com.example.ui.ReminderUiState
import com.example.ui.components.AndaraiDigitalClock
import com.example.ui.components.BannerArtwork
import com.example.ui.components.LiquidGlass26Surface
import com.example.ui.components.LiquidGlassBackdropState
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassIconBadge
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LiquidGlassWell
import com.example.ui.components.LocalGlassLocalBackdrop
import com.example.ui.components.LocalLiquidGlass26Enabled
import com.example.ui.components.StatusPill
import com.example.ui.components.formatClockTime
import com.example.ui.components.formatCountdown
import com.example.ui.components.formatDayMonthPtBr

@Composable
fun HomeScreen(
    state: ReminderUiState,
    onToggleSlot: (ReminderSlot, Boolean) -> Unit,
    onEditSlot: (ReminderSlot) -> Unit,
    onToggleTodayCompleted: (ReminderSlot) -> Unit,
    onResumeFromPause: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val morningPreview = state.morningPreview
    val eveningPreview = state.eveningPreview
    val isTravelPaused = state.preferences.isPaused(state.nowMillis)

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
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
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
                    AndaraiDigitalClock()
                }
            }

            item(key = "hero") {
                NextReminderHeroCard(
                    nextReminder = state.nextReminder,
                    nowMillis = state.nowMillis,
                    watchdogActive = state.health.watchdogEnqueued,
                    isTravelPaused = isTravelPaused,
                )
            }

            item(key = "travel_pause_banner") {
                AnimatedVisibility(
                    visible = isTravelPaused,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    ActionBanner(
                        icon = Icons.Rounded.PauseCircle,
                        title = stringResource(
                            R.string.home_pause_banner_title,
                            formatDayMonthPtBr(state.preferences.pausedUntilMillis),
                        ),
                        description = stringResource(R.string.home_pause_banner_desc),
                        actionLabel = stringResource(R.string.home_pause_resume_btn),
                        onClick = onResumeFromPause,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        testTag = "resume_travel_pause_banner_btn",
                    )
                }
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

            item(key = "today_quick_card") {
                TodayCycleSummaryCard(
                    morningConfig = state.preferences.morning,
                    eveningConfig = state.preferences.evening,
                    morningDone = state.morningCompletedToday,
                    eveningDone = state.eveningCompletedToday,
                    streakDays = state.currentStreakDays,
                    onToggleTodayCompleted = onToggleTodayCompleted,
                )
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
                    previewIsToday = state.morningPreviewIsToday,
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
                    previewIsToday = state.eveningPreviewIsToday,
                    alternatingEnabled = state.preferences.alternatingEnabled,
                    onToggle = { onToggleSlot(ReminderSlot.EVENING, it) },
                    onEdit = { onEditSlot(ReminderSlot.EVENING) },
                )
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(if (LocalLiquidGlass26Enabled.current) 104.dp else 12.dp))
            }
        }
    }
}

@Composable
private fun TodayCycleSummaryCard(
    morningConfig: SlotConfig,
    eveningConfig: SlotConfig,
    morningDone: Boolean,
    eveningDone: Boolean,
    streakDays: Int,
    onToggleTodayCompleted: (ReminderSlot) -> Unit,
) {
    val streakLabel = if (streakDays > 0) {
        pluralStringResource(R.plurals.streak_days_plural, streakDays, streakDays)
    } else {
        stringResource(R.string.home_streak_zero)
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_today_summary_card"),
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
                    text = stringResource(R.string.home_section_today),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                StatusPill(
                    label = streakLabel,
                    icon = if (streakDays > 0) Icons.Rounded.LocalFireDepartment else Icons.Rounded.Verified,
                    containerColor = if (streakDays > 0) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (streakDays > 0) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TodayQuickActionTile(
                    timeText = morningConfig.formattedTime,
                    title = if (morningDone) {
                        stringResource(R.string.notification_action_done_morning)
                    } else {
                        stringResource(R.string.home_today_morning_action)
                    },
                    done = morningDone,
                    accentContainer = MaterialTheme.colorScheme.primaryContainer,
                    accentContent = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { onToggleTodayCompleted(ReminderSlot.MORNING) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("today_toggle_morning"),
                )
                TodayQuickActionTile(
                    timeText = eveningConfig.formattedTime,
                    title = if (eveningDone) {
                        stringResource(R.string.notification_action_done_evening)
                    } else {
                        stringResource(R.string.home_today_evening_action)
                    },
                    done = eveningDone,
                    accentContainer = MaterialTheme.colorScheme.secondaryContainer,
                    accentContent = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { onToggleTodayCompleted(ReminderSlot.EVENING) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("today_toggle_evening"),
                )
            }
        }
    }
}

@Composable
private fun TodayQuickActionTile(
    timeText: String,
    title: String,
    done: Boolean,
    accentContainer: Color,
    accentContent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileTint = if (done) MaterialTheme.colorScheme.tertiaryContainer else accentContainer
    val tileContent = if (done) MaterialTheme.colorScheme.onTertiaryContainer else accentContent

    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        tint = tileTint,
        contentColor = tileContent,
        fillAlpha = if (done) 0.56f else 0.42f,
        borderWidth = 0.9.dp,
        shadowElevation = 0.dp,
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = tileContent,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = tileContent.copy(alpha = 0.88f),
                    maxLines = 1,
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 18.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(if (done) R.string.home_today_done_badge else R.string.home_today_pending_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = tileContent.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NextReminderHeroCard(
    nextReminder: NextReminderInfo?,
    nowMillis: Long,
    watchdogActive: Boolean,
    isTravelPaused: Boolean,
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
    val heroShape = RoundedCornerShape(28.dp)
    val secondaryTint = MaterialTheme.colorScheme.secondary
    val heroRimBrush = remember(secondaryTint) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f),
                Color.White.copy(alpha = 0.14f),
                secondaryTint.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.56f),
            ),
        )
    }
    val scrimBrush = if (isMorning) HeroMorningScrimBrush else HeroEveningScrimBrush

    val ios26Preview = LocalLiquidGlass26Enabled.current
    val heroLayer = rememberGraphicsLayer()
    val heroBackdrop = remember(heroLayer) {
        LiquidGlassBackdropState(layer = heroLayer, baseLuminance = 0.09f)
    }

    Card(
        shape = heroShape,
        elevation = CardDefaults.cardElevation(defaultElevation = if (ios26Preview) 14.dp else 0.dp),
        border = BorderStroke(1.dp, heroRimBrush),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_next_reminder_card"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(
                        if (ios26Preview) {
                            Modifier
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInWindow()
                                    if (pos != heroBackdrop.originInWindow) {
                                        heroBackdrop.originInWindow = pos
                                    }
                                }
                                .drawWithCache {
                                    onDrawWithContent {
                                        heroLayer.record {
                                            this@onDrawWithContent.drawContent()
                                        }
                                        drawLayer(heroLayer)
                                    }
                                }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                BannerArtwork(
                    drawableRes = bannerRes,
                    contentDescription = bannerCd,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(scrimBrush),
                )
                // Cached crystal glass refraction sheen, meniscus bloom, and inner top lip
                Spacer(
                    modifier = Modifier
                        .matchParentSize()
                        .drawWithCache {
                            val sheenBrush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.24f),
                                    Color.White.copy(alpha = 0.02f),
                                    Color.White.copy(alpha = 0.09f),
                                ),
                            )
                            val bloomCenter = Offset(size.width * 0.14f, 0f)
                            val bloomRadius = (size.width * 0.62f).coerceAtLeast(1f)
                            val bloomBrush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.30f),
                                    Color.Transparent,
                                ),
                                center = bloomCenter,
                                radius = bloomRadius,
                            )
                            val lipBrush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.28f),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = (size.height * 0.16f).coerceAtLeast(20f),
                            )
                            onDrawBehind {
                                drawRect(brush = sheenBrush)
                                drawCircle(brush = bloomBrush, radius = bloomRadius, center = bloomCenter)
                                drawRect(brush = lipBrush)
                            }
                        },
                )
            }

            CompositionLocalProvider(
                LocalGlassLocalBackdrop provides if (ios26Preview) heroBackdrop else null,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 216.dp)
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            label = stringResource(R.string.home_next_reminder_label),
                            icon = if (nextReminder == null || isTravelPaused) {
                                Icons.Rounded.AlarmOff
                            } else if (isMorning) {
                                Icons.Rounded.WbSunny
                            } else {
                                Icons.Rounded.NightsStay
                            },
                            containerColor = Color.White.copy(alpha = 0.20f),
                            contentColor = Color.White,
                            underlyingLuminanceHint = 0.09f,
                        )

                        if (watchdogActive) {
                            StatusPill(
                                label = stringResource(R.string.home_badge_watchdog),
                                icon = Icons.Rounded.Shield,
                                containerColor = Color.White.copy(alpha = 0.18f),
                                contentColor = Color.White,
                                underlyingLuminanceHint = 0.09f,
                            )
                        }
                    }

                    if (nextReminder != null) {
                        val nowMinute = nowMillis / 60_000L
                        val isTomorrow = remember(nextReminder.triggerAtMillis, nowMinute, nextReminder.isToday) {
                            !nextReminder.isToday && formatDateIsTomorrow(nextReminder.triggerAtMillis, nowMillis)
                        }
                        val formattedTargetDate = remember(nextReminder.triggerAtMillis) {
                            formatDayMonthPtBr(nextReminder.triggerAtMillis)
                        }
                        val dayText = when {
                            nextReminder.isToday -> stringResource(R.string.home_today_label)
                            isTomorrow -> stringResource(R.string.home_tomorrow_label)
                            else -> formattedTargetDate
                        }
                        val countdown = remember(nextReminder.triggerAtMillis, nowMinute) {
                            formatCountdown(nextReminder.triggerAtMillis, nowMillis)
                        }
                        val formattedClock = remember(nextReminder.triggerAtMillis) {
                            formatClockTime(nextReminder.triggerAtMillis)
                        }
                        val countdownBadgeText = if (countdown == "agora") {
                            stringResource(R.string.home_countdown_now_format, dayText)
                        } else {
                            stringResource(R.string.home_countdown_format, dayText, countdown)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = formattedClock,
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = 52.sp,
                                        lineHeight = 54.sp,
                                    ),
                                    color = Color.White,
                                )
                                if (ios26Preview) {
                                    LiquidGlass26Surface(
                                        shape = RoundedCornerShape(50.dp),
                                        tint = Color.White,
                                        fillAlpha = 0.22f,
                                        borderWidth = 1.dp,
                                        shadowElevation = 6.dp,
                                        blurRadiusPx = 21f,
                                        underlyingLuminanceHint = 0.09f,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    ) {
                                        Text(
                                            text = countdownBadgeText,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(50.dp),
                                        color = Color.White.copy(alpha = 0.24f),
                                        border = HeroCountdownPillBorder,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    ) {
                                        Text(
                                            text = countdownBadgeText,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        )
                                    }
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
}

private fun formatDateIsTomorrow(targetMillis: Long, nowMillis: Long): Boolean {
    val tomorrowCal = java.util.Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(java.util.Calendar.DAY_OF_YEAR, 1)
    }
    val targetCal = java.util.Calendar.getInstance().apply { timeInMillis = targetMillis }
    return tomorrowCal.get(java.util.Calendar.YEAR) == targetCal.get(java.util.Calendar.YEAR) &&
        tomorrowCal.get(java.util.Calendar.DAY_OF_YEAR) == targetCal.get(java.util.Calendar.DAY_OF_YEAR)
}

@Composable
private fun ScheduleSlotCard(
    config: SlotConfig,
    previewMessage: String,
    usingVariantB: Boolean,
    previewIsToday: Boolean,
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
    val baseCycleNote = when {
        !alternatingEnabled -> stringResource(R.string.home_cycle_note_fixed)
        usingVariantB && previewIsToday -> stringResource(R.string.home_cycle_note_b)
        usingVariantB -> stringResource(R.string.home_cycle_note_b_tomorrow)
        previewIsToday -> stringResource(R.string.home_cycle_note_morning)
        else -> stringResource(R.string.home_cycle_note_a_tomorrow)
    }
    val cycleNote = if (config.isEveryDay) {
        baseCycleNote
    } else {
        val daysSummary = remember(config.daysOfWeek) {
            config.daysOfWeek.sorted()
                .joinToString("·") { ReminderPreferences.shortWeekdayLabel(it) }
        }
        "$daysSummary • $baseCycleNote"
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
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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

                if (LocalLiquidGlass26Enabled.current) {
                    LiquidGlassButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(50.dp),
                        tint = MaterialTheme.colorScheme.surfaceContainerHigh,
                        fillAlpha = 0.34f,
                        shadowElevation = 6.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("edit_slot_${config.slot.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(stringResource(R.string.home_edit_slot), style = MaterialTheme.typography.labelLarge)
                    }
                } else {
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
        fillAlpha = 0.56f,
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
            if (LocalLiquidGlass26Enabled.current) {
                LiquidGlassButton(
                    onClick = onClick,
                    shape = RoundedCornerShape(14.dp),
                    tint = MaterialTheme.colorScheme.primaryContainer,
                    fillAlpha = 0.42f,
                    shadowElevation = 8.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag(testTag),
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            } else {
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
}

private val HeroMorningScrimBrush = Brush.verticalGradient(
    listOf(
        Color(0xFF3E1905).copy(alpha = 0.80f),
        Color(0xFF7D340C).copy(alpha = 0.45f),
        Color(0xFF3E1905).copy(alpha = 0.15f),
    ),
)

private val HeroEveningScrimBrush = Brush.verticalGradient(
    listOf(
        Color(0xFF0D1730).copy(alpha = 0.84f),
        Color(0xFF1E3058).copy(alpha = 0.50f),
        Color(0xFF0D1730).copy(alpha = 0.18f),
    ),
)

private val HeroCountdownPillBorder = BorderStroke(
    0.9.dp,
    Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.85f),
            Color.White.copy(alpha = 0.26f),
        ),
    ),
)
