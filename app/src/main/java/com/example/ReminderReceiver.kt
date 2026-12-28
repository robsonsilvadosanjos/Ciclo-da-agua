package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.data.ReminderDatabase
import com.example.data.ReminderLogEntity
import com.example.data.ReminderPreferences
import com.example.model.ReminderSlot
import com.example.model.ReminderSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val action = intent.action ?: ACTION_FIRE_REMINDER
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_MARK_DONE -> handleMarkDone(appContext, intent)
                    ACTION_SNOOZE_REMINDER -> handleSnooze(appContext, intent)
                    ACTION_SNOOZE_FIRE -> handleFireReminder(
                        context = appContext,
                        intent = intent,
                        source = ReminderSource.ALARM,
                        reschedule = false,
                        isSnoozeFire = true,
                        isFollowUpFire = false,
                    )
                    ACTION_FOLLOW_UP_FIRE -> handleFireReminder(
                        context = appContext,
                        intent = intent,
                        source = ReminderSource.ALARM,
                        reschedule = false,
                        isSnoozeFire = false,
                        isFollowUpFire = true,
                    )
                    ACTION_TEST_REMINDER -> handleFireReminder(
                        context = appContext,
                        intent = intent,
                        source = ReminderSource.TEST,
                        reschedule = false,
                        isSnoozeFire = false,
                        isFollowUpFire = false,
                    )
                    else -> handleFireReminder(
                        context = appContext,
                        intent = intent,
                        source = ReminderSource.ALARM,
                        reschedule = true,
                        isSnoozeFire = false,
                        isFollowUpFire = false,
                    )
                }
            } catch (_: Exception) {
                // Keep receiver process safe if database/scheduler throws unexpectedly.
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleMarkDone(context: Context, intent: Intent) {
        val logId = intent.getLongExtra(EXTRA_LOG_ID, -1L)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val slot = ReminderSlot.fromId(intent.getStringExtra(EXTRA_SLOT_ID))
        val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)
        val triggeredAtMillis = intent.getLongExtra(EXTRA_TRIGGERED_AT_MILLIS, 0L)
            .takeIf { it > 0L } ?: System.currentTimeMillis()

        if (logId > 0L) {
            ReminderDatabase.getInstance(context).reminderLogDao().updateCompleted(logId, true)
        }
        if (!isTest) {
            ReminderPreferences(context).setSlotCompletedForDate(slot, true, triggeredAtMillis)
            ReminderScheduler.cancelFollowUpReminder(context, slot)
            ReminderScheduler.cancelSnoozeReminder(context, slot)
            CycleAppWidgetProvider.requestUpdate(context)
        }
        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
    }

    private fun handleSnooze(context: Context, intent: Intent) {
        val slot = ReminderSlot.fromId(intent.getStringExtra(EXTRA_SLOT_ID))
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)
        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
        if (!isTest) {
            ReminderScheduler.cancelFollowUpReminder(context, slot)
            ReminderScheduler.scheduleSnoozeReminder(context, slot)
        }
    }

    private suspend fun handleFireReminder(
        context: Context,
        intent: Intent,
        source: ReminderSource,
        reschedule: Boolean,
        isSnoozeFire: Boolean,
        isFollowUpFire: Boolean,
    ) {
        val slot = ReminderSlot.fromId(intent.getStringExtra(EXTRA_SLOT_ID))
        val prefs = ReminderPreferences(context)
        val state = prefs.load()
        val config = state.configFor(slot)
        val now = System.currentTimeMillis()

        if (source == ReminderSource.ALARM && !isSnoozeFire) {
            if (!config.enabled) return
            if (isFollowUpFire && prefs.isSlotCompletedForDate(slot, now)) return

            val dayOfWeek = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.DAY_OF_WEEK)
            val paused = state.isPaused(now)
            val wrongDay = !isFollowUpFire && dayOfWeek !in config.daysOfWeek
            if (paused || wrongDay) {
                if (reschedule) {
                    ReminderScheduler.scheduleSlotAlarm(
                        context = context,
                        config = config,
                        alternatingEnabled = state.alternatingEnabled,
                        forceNextDay = !paused,
                        notBeforeMillis = state.pausedUntilMillis,
                    )
                }
                return
            }
        }

        if (source == ReminderSource.ALARM && !isSnoozeFire && !isFollowUpFire) {
            val deliveryKey = prefs.buildDeliveryKey(slot, now, config.hour, config.minute)
            if (prefs.getLastDeliveredKey(slot) == deliveryKey) {
                ReminderScheduler.scheduleSlotAlarm(
                    context = context,
                    config = config,
                    alternatingEnabled = state.alternatingEnabled,
                    forceNextDay = true,
                    notBeforeMillis = state.pausedUntilMillis,
                )
                return
            }
            prefs.recordDeliveredKey(slot, deliveryKey)
        }

        val (resolvedMsg, _) = prefs.resolveMessage(config, state.alternatingEnabled, now)
        val title = when {
            source == ReminderSource.TEST -> intent.getStringExtra(EXTRA_TITLE) ?: config.title
            isFollowUpFire -> "⏰ ${config.title} (${context.getString(R.string.notification_followup_suffix)})"
            else -> config.title
        }
        val message = if (source == ReminderSource.TEST) {
            intent.getStringExtra(EXTRA_MESSAGE) ?: resolvedMsg
        } else {
            resolvedMsg
        }

        val logId = ReminderDatabase.getInstance(context).reminderLogDao().insert(
            ReminderLogEntity(
                slotId = slot.id,
                title = title,
                message = message,
                triggeredAtMillis = now,
                source = source.code,
                completed = false,
            ),
        )

        val notificationId = (slot.requestCode * 1_000_000) + ((now / 1_000L) % 1_000_000L).toInt().coerceAtLeast(1)
        ReminderNotificationHelper.showReminderNotification(
            context = context,
            notificationId = notificationId,
            logId = logId,
            slot = slot,
            title = title,
            message = message,
            isTest = source == ReminderSource.TEST,
            triggeredAtMillis = now,
        )

        if (
            source == ReminderSource.ALARM &&
            !isFollowUpFire &&
            !isSnoozeFire &&
            state.followUpEnabled &&
            !prefs.isSlotCompletedForDate(slot, now)
        ) {
            ReminderScheduler.scheduleFollowUpReminder(
                context = context,
                slot = slot,
                delayMinutes = state.followUpDelayMinutes,
            )
        }

        if (reschedule) {
            ReminderScheduler.scheduleSlotAlarm(
                context = context,
                config = config,
                alternatingEnabled = state.alternatingEnabled,
                forceNextDay = true,
                notBeforeMillis = state.pausedUntilMillis,
            )
            ReminderScheduler.ensureWatchdogScheduled(context)
        }

        CycleAppWidgetProvider.requestUpdate(context)

        if (state.voiceAlertEnabled) {
            val started = VoiceAlertService.start(
                context = context,
                slot = slot,
                isFollowUp = isFollowUpFire,
                isTest = source == ReminderSource.TEST,
            )
            if (!started) {
                VoiceAlertSpeaker.speakSlotAlert(
                    context = context,
                    slot = slot,
                    isFollowUp = isFollowUpFire,
                    isTest = source == ReminderSource.TEST,
                )
            }
        }
    }

    companion object {
        const val ACTION_FIRE_REMINDER = "com.example.action.FIRE_REMINDER"
        const val ACTION_TEST_REMINDER = "com.example.action.TEST_REMINDER"
        const val ACTION_MARK_DONE = "com.example.action.MARK_DONE"
        const val ACTION_SNOOZE_REMINDER = "com.example.action.SNOOZE_REMINDER"
        const val ACTION_SNOOZE_FIRE = "com.example.action.SNOOZE_FIRE"
        const val ACTION_FOLLOW_UP_FIRE = "com.example.action.FOLLOW_UP_FIRE"
        const val EXTRA_SLOT_ID = "SLOT_ID"
        const val EXTRA_TITLE = "TITLE"
        const val EXTRA_MESSAGE = "MESSAGE"
        const val EXTRA_LOG_ID = "LOG_ID"
        const val EXTRA_NOTIFICATION_ID = "NOTIFICATION_ID"
        const val EXTRA_IS_TEST = "IS_TEST"
        const val EXTRA_TRIGGERED_AT_MILLIS = "TRIGGERED_AT_MILLIS"
    }
}
