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

        // Grace-window recovery: if a slot passed within the last 45 minutes and wasn't delivered yet.
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        ReminderSlot.entries.forEach { slot ->
            val config = state.configFor(slot)
            if (!config.enabled) return@forEach

            val slotCal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, config.hour)
                set(Calendar.MINUTE, config.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val elapsedMillis = cal.timeInMillis - slotCal.timeInMillis
            val deliveryKey = prefs.buildDeliveryKey(slot, now)

            if (
                elapsedMillis in 0L..GRACE_WINDOW_MILLIS &&
                prefs.getLastDeliveredKey(slot) != deliveryKey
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
                    notificationId = ((now / 1_000L) % 1_000_000L).toInt().coerceAtLeast(1),
                    logId = logId,
                    slot = slot,
                    title = config.title,
                    message = message,
                )
            }
        }

        prefs.recordWatchdogCheck(now)
        return Result.success()
    }

    companion object {
        private const val GRACE_WINDOW_MILLIS = 45L * 60L * 1000L
    }
}
