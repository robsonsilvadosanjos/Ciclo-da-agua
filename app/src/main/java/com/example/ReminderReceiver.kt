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
                    )
                    ACTION_TEST_REMINDER -> handleFireReminder(
                        context = appContext,
                        intent = intent,
                        source = ReminderSource.TEST,
                        reschedule = false,
                        isSnoozeFire = false,
                    )
                    else -> handleFireReminder(
                        context = appContext,
                        intent = intent,
                        source = ReminderSource.ALARM,
                        reschedule = true,
                        isSnoozeFire = false,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleMarkDone(context: Context, intent: Intent) {
        val logId = intent.getLongExtra(EXTRA_LOG_ID, -1L)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (logId > 0L) {
            ReminderDatabase.getInstance(context).reminderLogDao().updateCompleted(logId, true)
        }
        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
    }

    private fun handleSnooze(context: Context, intent: Intent) {
        val slot = ReminderSlot.fromId(intent.getStringExtra(EXTRA_SLOT_ID))
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (notificationId != -1) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
        ReminderScheduler.scheduleSnoozeReminder(context, slot)
    }

    private suspend fun handleFireReminder(
        context: Context,
        intent: Intent,
        source: ReminderSource,
        reschedule: Boolean,
        isSnoozeFire: Boolean,
    ) {
        val slot = ReminderSlot.fromId(intent.getStringExtra(EXTRA_SLOT_ID))
        val prefs = ReminderPreferences(context)
        val state = prefs.load()
        val config = state.configFor(slot)

        if (source == ReminderSource.ALARM && !isSnoozeFire && !config.enabled) {
            return
        }

        val now = System.currentTimeMillis()
        if (source == ReminderSource.ALARM && !isSnoozeFire) {
            val deliveryKey = prefs.buildDeliveryKey(slot, now)
            if (prefs.getLastDeliveredKey(slot) == deliveryKey) {
                ReminderScheduler.scheduleSlotAlarm(
                    context = context,
                    config = config,
                    alternatingEnabled = state.alternatingEnabled,
                    forceNextDay = true,
                )
                return
            }
            prefs.recordDeliveredKey(slot, deliveryKey)
        }

        val (resolvedMsg, _) = prefs.resolveMessage(config, state.alternatingEnabled, now)
        val title = if (source == ReminderSource.TEST) {
            intent.getStringExtra(EXTRA_TITLE) ?: config.title
        } else {
            config.title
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

        val notificationId = ((now / 1_000L) % 1_000_000L).toInt().coerceAtLeast(1)
        ReminderNotificationHelper.showReminderNotification(
            context = context,
            notificationId = notificationId,
            logId = logId,
            slot = slot,
            title = title,
            message = message,
        )

        if (reschedule) {
            ReminderScheduler.scheduleSlotAlarm(
                context = context,
                config = config,
                alternatingEnabled = state.alternatingEnabled,
                forceNextDay = true,
            )
            ReminderScheduler.ensureWatchdogScheduled(context)
        }
    }

    companion object {
        const val ACTION_FIRE_REMINDER = "com.example.action.FIRE_REMINDER"
        const val ACTION_TEST_REMINDER = "com.example.action.TEST_REMINDER"
        const val ACTION_MARK_DONE = "com.example.action.MARK_DONE"
        const val ACTION_SNOOZE_REMINDER = "com.example.action.SNOOZE_REMINDER"
        const val ACTION_SNOOZE_FIRE = "com.example.action.SNOOZE_FIRE"
        const val EXTRA_SLOT_ID = "SLOT_ID"
        const val EXTRA_TITLE = "TITLE"
        const val EXTRA_MESSAGE = "MESSAGE"
        const val EXTRA_LOG_ID = "LOG_ID"
        const val EXTRA_NOTIFICATION_ID = "NOTIFICATION_ID"
    }
}
