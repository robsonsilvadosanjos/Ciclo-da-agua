package com.example

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.data.ReminderPreferences
import com.example.model.ReminderSlot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CycleAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { widgetId ->
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_TODAY_SLOT) {
            val slot = ReminderSlot.fromId(intent.getStringExtra(EXTRA_SLOT_ID))
            val prefs = ReminderPreferences(context)
            val now = System.currentTimeMillis()
            val newCompleted = !prefs.isSlotCompletedForDate(slot, now)
            prefs.setSlotCompletedForDate(slot, newCompleted, now)
            if (newCompleted) {
                ReminderScheduler.cancelFollowUpReminder(context, slot)
                ReminderScheduler.cancelSnoozeReminder(context, slot)
            }
            requestUpdate(context)
        }
    }

    companion object {
        const val ACTION_TOGGLE_TODAY_SLOT = "com.example.widget.ACTION_TOGGLE_TODAY_SLOT"
        private const val EXTRA_SLOT_ID = "SLOT_ID"

        fun requestUpdate(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext)
                val component = ComponentName(appContext, CycleAppWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                ids.forEach { widgetId ->
                    updateSingleWidget(appContext, manager, widgetId)
                }
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val prefs = ReminderPreferences(context)
            val state = prefs.load()
            val now = System.currentTimeMillis()
            val completedKeys = prefs.getCompletedDayKeys()
            val streak = prefs.calculateCurrentStreak(state, now, completedKeys)
            val morningDone = prefs.isSlotCompletedForDate(ReminderSlot.MORNING, now)
            val eveningDone = prefs.isSlotCompletedForDate(ReminderSlot.EVENING, now)
            val next = ReminderScheduler.findNextReminder(context, state, now)

            val views = RemoteViews(context.packageName, R.layout.widget_cycle_status)

            val streakLabel = when {
                streak >= 2 -> "$streak dias seguidos"
                streak == 1 -> "1 dia concluído"
                else -> "Hoje"
            }
            views.setTextViewText(R.id.widget_streak, streakLabel)

            val nextText = when {
                state.isPaused(now) -> {
                    val fmt = SimpleDateFormat("dd/MM", Locale.forLanguageTag("pt-BR"))
                    "Em pausa até ${fmt.format(Date(state.pausedUntilMillis))}"
                }
                next == null -> context.getString(R.string.home_all_paused_title)
                else -> {
                    val timeFmt = SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR"))
                    val dayWord = if (next.isToday) "Hoje" else "Amanhã"
                    val actionWord = if (next.slot == ReminderSlot.MORNING) "Ligar água" else "Desligar água"
                    "Próximo: $dayWord ${timeFmt.format(Date(next.triggerAtMillis))} • $actionWord"
                }
            }
            views.setTextViewText(R.id.widget_next_info, nextText)

            val morningText = if (morningDone) {
                "✓ Ligar ${state.morning.formattedTime}"
            } else {
                "Ligar ${state.morning.formattedTime}"
            }
            val eveningText = if (eveningDone) {
                "✓ Desligar ${state.evening.formattedTime}"
            } else {
                "Desligar ${state.evening.formattedTime}"
            }

            views.setTextViewText(R.id.widget_btn_morning, morningText)
            views.setInt(
                R.id.widget_btn_morning,
                "setBackgroundResource",
                if (morningDone) R.drawable.widget_pill_done else R.drawable.widget_pill_morning,
            )
            views.setTextColor(
                R.id.widget_btn_morning,
                if (morningDone) 0xFF0B291B.toInt() else 0xFF3D1500.toInt(),
            )

            views.setTextViewText(R.id.widget_btn_evening, eveningText)
            views.setInt(
                R.id.widget_btn_evening,
                "setBackgroundResource",
                if (eveningDone) R.drawable.widget_pill_done else R.drawable.widget_pill_evening,
            )
            views.setTextColor(
                R.id.widget_btn_evening,
                if (eveningDone) 0xFF0B291B.toInt() else 0xFF0F1F40.toInt(),
            )

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                900,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPendingIntent)
            views.setOnClickPendingIntent(
                R.id.widget_btn_morning,
                buildTogglePendingIntent(context, ReminderSlot.MORNING, 901),
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_evening,
                buildTogglePendingIntent(context, ReminderSlot.EVENING, 902),
            )

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun buildTogglePendingIntent(
            context: Context,
            slot: ReminderSlot,
            requestCode: Int,
        ): PendingIntent {
            val intent = Intent(context, CycleAppWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_TODAY_SLOT
                putExtra(EXTRA_SLOT_ID, slot.id)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
