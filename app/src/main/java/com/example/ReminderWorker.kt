package com.example

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.ReminderDatabase
import com.example.data.ReminderLogEntity
import com.example.data.ReminderPreferences
import com.example.model.ReminderSlot
import com.example.model.ReminderSource
import java.util.Calendar

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val prefs = ReminderPreferences(context)
        val state = prefs.load()
        val now = System.currentTimeMillis()

        // Ensure alarms remain registered even after system process kills.
        ReminderScheduler.scheduleAllEnabled(context)

        if (!state.isPaused(now)) {
            // Grace-window recovery: if a slot passed within the last 45 minutes and wasn't delivered yet.
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val todayDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            ReminderSlot.entries.forEach { slot ->
                val config = state.configFor(slot)
                if (!config.enabled || todayDayOfWeek !in config.daysOfWeek) return@forEach

                val slotCal = Calendar.getInstance().apply {
                    timeInMillis = now
                    set(Calendar.HOUR_OF_DAY, config.hour)
                    set(Calendar.MINUTE, config.minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val elapsedMillis = cal.timeInMillis - slotCal.timeInMillis
                val deliveryKey = prefs.buildDeliveryKey(slot, now, config.hour, config.minute)

                if (
                    elapsedMillis in 0L..GRACE_WINDOW_MILLIS &&
                    prefs.getLastDeliveredKey(slot) != deliveryKey &&
                    !prefs.isSlotCompletedForDate(slot, now)
                ) {
                    prefs.recordDeliveredKey(slot, deliveryKey)
                    val (message, _) = prefs.resolveMessage(config, state.alternatingEnabled, now)
                    val logId = ReminderDatabase.getInstance(context).reminderLogDao().insert(
                        ReminderLogEntity(
                            slotId = slot.id,
                            title = config.title,
                            message = message,
                            triggeredAtMillis = now,
                            source = ReminderSource.WORKER.code,
                            completed = false,
                        ),
                    )
                    ReminderNotificationHelper.showReminderNotification(
                        context = context,
                        notificationId = (slot.requestCode * 1_000_000) + ((now / 1_000L) % 1_000_000L).toInt().coerceAtLeast(1),
                        logId = logId,
                        slot = slot,
                        title = config.title,
                        message = message,
                        isTest = false,
                        triggeredAtMillis = now,
                    )
                    if (state.followUpEnabled && !prefs.isSlotCompletedForDate(slot, now)) {
                        ReminderScheduler.scheduleFollowUpReminder(
                            context = context,
                            slot = slot,
                            delayMinutes = state.followUpDelayMinutes,
                        )
                    }
                    if (state.voiceAlertEnabled) {
                        val started = VoiceAlertService.start(
                            context = context,
                            slot = slot,
                            isFollowUp = false,
                            isTest = false,
                        )
                        if (!started) {
                            VoiceAlertSpeaker.speakSlotAlert(
                                context = context,
                                slot = slot,
                                isFollowUp = false,
                                isTest = false,
                            )
                        }
                    }
                }
            }
        }

        prefs.recordWatchdogCheck(now)
        CycleAppWidgetProvider.requestUpdate(context)
        return Result.success()
    }

    companion object {
        private const val GRACE_WINDOW_MILLIS = 45L * 60L * 1000L
    }
}
