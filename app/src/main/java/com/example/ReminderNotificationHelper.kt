package com.example

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.model.ReminderSlot

object ReminderNotificationHelper {
    const val CHANNEL_ID = "ritmo_reminder_channel_v1"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_description)
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int,
        logId: Long,
        slot: ReminderSlot,
        title: String,
        message: String,
        isTest: Boolean = false,
        triggeredAtMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        ensureChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val doneIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_MARK_DONE
            data = "cicloagua://notification/$notificationId/done".toUri()
            putExtra(ReminderReceiver.EXTRA_LOG_ID, logId)
            putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(ReminderReceiver.EXTRA_SLOT_ID, slot.id)
            putExtra(ReminderReceiver.EXTRA_IS_TEST, isTest)
            putExtra(ReminderReceiver.EXTRA_TRIGGERED_AT_MILLIS, triggeredAtMillis)
        }
        val donePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SNOOZE_REMINDER
            data = "cicloagua://notification/$notificationId/snooze".toUri()
            putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(ReminderReceiver.EXTRA_SLOT_ID, slot.id)
            putExtra(ReminderReceiver.EXTRA_IS_TEST, isTest)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val doneLabel = context.getString(
            if (slot == ReminderSlot.MORNING) {
                R.string.notification_action_done_morning
            } else {
                R.string.notification_action_done_evening
            },
        )
        val subText = context.getString(
            if (slot == ReminderSlot.MORNING) {
                R.string.notification_subtext_morning
            } else {
                R.string.notification_subtext_evening
            },
        )
        val accentColor = if (slot == ReminderSlot.MORNING) {
            0xFFC45B28.toInt()
        } else {
            0xFF283A63.toInt()
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_ritmo)
            .setColor(accentColor)
            .setSubText(subText)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .addAction(
                R.drawable.ic_notification_check,
                doneLabel,
                donePendingIntent,
            )
            .addAction(
                R.drawable.ic_notification_ritmo,
                context.getString(R.string.notification_action_snooze),
                snoozePendingIntent,
            )
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
