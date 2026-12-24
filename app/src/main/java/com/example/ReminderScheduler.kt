package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.ReminderPreferences
import com.example.model.NextReminderInfo
import com.example.model.ReminderPreferencesState
import com.example.model.ReminderSlot
import com.example.model.SlotConfig
import com.example.model.SystemHealthState
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val WATCHDOG_WORK_NAME = "ritmo_reminder_watchdog"

    fun scheduleAllEnabled(context: Context) {
        val prefs = ReminderPreferences(context)
        val state = prefs.load()
        ReminderNotificationHelper.ensureChannel(context)

        ReminderSlot.entries.forEach { slot ->
            val config = state.configFor(slot)
            if (config.enabled) {
                scheduleSlotAlarm(context, config, state.alternatingEnabled)
            } else {
                cancelSlotAlarm(context, slot)
            }
        }
        ensureWatchdogScheduled(context)
    }

    fun scheduleSlotAlarm(
        context: Context,
        config: SlotConfig,
        alternatingEnabled: Boolean,
        forceNextDay: Boolean = false,
    ): Long {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = calculateNextTriggerMillis(
            hour = config.hour,
            minute = config.minute,
            forceNextDay = forceNextDay,
        )

        val prefs = ReminderPreferences(context)
        val (message, _) = prefs.resolveMessage(config, alternatingEnabled, triggerAt)

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIRE_REMINDER
            putExtra(ReminderReceiver.EXTRA_SLOT_ID, config.slot.id)
            putExtra(ReminderReceiver.EXTRA_TITLE, config.title)
            putExtra(ReminderReceiver.EXTRA_MESSAGE, message)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            config.slot.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()

        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent,
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent,
            )
        }

        return triggerAt
    }

    fun cancelSlotAlarm(context: Context, slot: ReminderSlot) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIRE_REMINDER
        }
        val existing = PendingIntent.getBroadcast(
            context,
            slot.requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    fun ensureWatchdogScheduled(context: Context) {
        runCatching {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(12, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WATCHDOG_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    fun enqueueImmediateWatchdog(context: Context) {
        runCatching {
            val request = OneTimeWorkRequestBuilder<ReminderWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }

    fun triggerTestReminder(context: Context, slot: ReminderSlot) {
        val prefs = ReminderPreferences(context)
        val state = prefs.load()
        val config = state.configFor(slot)
        val (message, _) = prefs.resolveMessage(config, state.alternatingEnabled)

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TEST_REMINDER
            putExtra(ReminderReceiver.EXTRA_SLOT_ID, slot.id)
            putExtra(ReminderReceiver.EXTRA_TITLE, "${config.title} (Teste)")
            putExtra(ReminderReceiver.EXTRA_MESSAGE, message)
        }
        context.sendBroadcast(intent)
    }

    fun scheduleSnoozeReminder(
        context: Context,
        slot: ReminderSlot,
        delayMinutes: Int = 15,
    ): Long {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SNOOZE_FIRE
            putExtra(ReminderReceiver.EXTRA_SLOT_ID, slot.id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            slot.requestCode + 100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()

        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent,
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent,
            )
        }
        return triggerAt
    }

    fun calculateNextTriggerMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis(),
        forceNextDay: Boolean = false,
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (forceNextDay || timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    fun findNextReminder(
        context: Context,
        state: ReminderPreferencesState,
        nowMillis: Long = System.currentTimeMillis(),
    ): NextReminderInfo? {
        val prefs = ReminderPreferences(context)
        val candidates = listOf(state.morning, state.evening)
            .filter { it.enabled }
            .map { config ->
                val triggerAt = calculateNextTriggerMillis(config.hour, config.minute, nowMillis)
                val (msg, usingB) = prefs.resolveMessage(config, state.alternatingEnabled, triggerAt)
                val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
                val trigCal = Calendar.getInstance().apply { timeInMillis = triggerAt }
                val isToday = nowCal.get(Calendar.YEAR) == trigCal.get(Calendar.YEAR) &&
                    nowCal.get(Calendar.DAY_OF_YEAR) == trigCal.get(Calendar.DAY_OF_YEAR)
                NextReminderInfo(
                    slot = config.slot,
                    triggerAtMillis = triggerAt,
                    isToday = isToday,
                    messagePreview = msg,
                    usingVariantB = usingB,
                )
            }
        return candidates.minByOrNull { it.triggerAtMillis }
    }

    fun inspectSystemHealth(context: Context): SystemHealthState {
        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val exactAlarmsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val ignoringBattery = powerManager.isIgnoringBatteryOptimizations(context.packageName)

        val workInfos = try {
            WorkManager.getInstance(context).getWorkInfosForUniqueWork(WATCHDOG_WORK_NAME).get()
        } catch (_: Exception) {
            emptyList()
        }
        val watchdogEnqueued = workInfos.any { !it.state.isFinished }

        return SystemHealthState(
            notificationsGranted = notificationsGranted,
            exactAlarmsGranted = exactAlarmsGranted,
            ignoringBatteryOptimizations = ignoringBattery,
            watchdogEnqueued = watchdogEnqueued,
        )
    }
}
