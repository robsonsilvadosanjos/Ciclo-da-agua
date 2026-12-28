package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.model.ReminderSlot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Short-lived foreground service (shortService) that keeps the CPU awake just long
 * enough for scheduled water alarms to speak the full soft female Portuguese message
 * — including engine fallback if the OEM TTS lacks pt-BR — without hitting the ~10s
 * BroadcastReceiver goAsync() timeout.
 */
class VoiceAlertService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val slot = ReminderSlot.fromId(intent?.getStringExtra(EXTRA_SLOT_ID))
        val isFollowUp = intent?.getBooleanExtra(EXTRA_IS_FOLLOW_UP, false) ?: false
        val isTest = intent?.getBooleanExtra(EXTRA_IS_TEST, false) ?: false

        ensureChannel(this)
        val notification = buildNotification(this, slot)
        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }.onFailure {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        acquireWakeLock()

        activeJob?.cancel()
        activeJob = serviceScope.launch {
            try {
                VoiceAlertSpeaker.speakSlotAlertDetailed(
                    context = applicationContext,
                    slot = slot,
                    isFollowUp = isFollowUp,
                    isTest = isTest,
                    isPreview = false,
                    allowEngineFallback = true,
                )
            } finally {
                releaseWakeLock()
                runCatching {
                    ServiceCompat.stopForeground(this@VoiceAlertService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                }
                stopSelf(startId)
            }
        }

        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        activeJob?.cancel()
        releaseWakeLock()
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf(startId)
    }

    override fun onDestroy() {
        activeJob?.cancel()
        serviceScope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            if (wakeLock == null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(MAX_WAKE_LOCK_MS)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.voice_service_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(context: Context, slot: ReminderSlot): Notification {
        val textRes = if (slot == ReminderSlot.MORNING) {
            R.string.voice_service_notif_text_morning
        } else {
            R.string.voice_service_notif_text_evening
        }
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_ritmo)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(textRes))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setSilent(true)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "ciclo_agua_voice_service_v1"
        private const val NOTIFICATION_ID = 94021
        private const val WAKE_LOCK_TAG = "CicloDaAgua:VoiceAlertWakeLock"
        private const val MAX_WAKE_LOCK_MS = 30_000L
        const val EXTRA_SLOT_ID = "slot_id"
        const val EXTRA_IS_FOLLOW_UP = "is_follow_up"
        const val EXTRA_IS_TEST = "is_test"

        /**
         * Attempts to start [VoiceAlertService] so TTS runs reliably even with the screen locked.
         * Returns false if the platform blocks starting the service from background.
         */
        fun start(
            context: Context,
            slot: ReminderSlot,
            isFollowUp: Boolean = false,
            isTest: Boolean = false,
        ): Boolean {
            val intent = Intent(context, VoiceAlertService::class.java).apply {
                putExtra(EXTRA_SLOT_ID, slot.id)
                putExtra(EXTRA_IS_FOLLOW_UP, isFollowUp)
                putExtra(EXTRA_IS_TEST, isTest)
            }
            return runCatching {
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrDefault(false)
        }
    }
}
