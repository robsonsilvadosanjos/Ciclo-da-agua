package com.example

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.data.ReminderDatabase
import com.example.data.ReminderPreferences
import com.example.model.ReminderSlot
import com.example.model.ReminderSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
            val appContext = context.applicationContext
            val prefs = ReminderPreferences(appContext)
            val now = System.currentTimeMillis()
            val todayKey = ReminderPreferences.dateKeyFor(now)
            val newCompleted = !prefs.isSlotCompletedForDate(slot, now)
            prefs.setSlotCompletedForDate(slot, newCompleted, now)
            if (newCompleted) {
                ReminderScheduler.cancelFollowUpReminder(appContext, slot)
                ReminderScheduler.cancelSnoozeReminder(appContext, slot)
            }
            requestUpdate(appContext)

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val dao = ReminderDatabase.getInstance(appContext).reminderLogDao()
                    dao.getAllOnce()
                        .filter {
                            it.slotId == slot.id &&
                                it.source != ReminderSource.TEST.code &&
                                ReminderPreferences.dateKeyFor(it.triggeredAtMillis) == todayKey
                        }
                        .forEach { entry ->
                            dao.updateCompleted(entry.id, newCompleted)
                        }
                } catch (_: Exception) {
                    // Best-effort sync with history DB.
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TODAY_SLOT = "com.example.widget.ACTION_TOGGLE_TODAY_SLOT"
        private const val EXTRA_SLOT_ID = "SLOT_ID"

        private val PT_BR_LOCALE: Locale = Locale.forLanguageTag("pt-BR")
        private val DAY_MONTH_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue() = SimpleDateFormat("dd/MM", PT_BR_LOCALE)
        }
        private val TIME_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue() = SimpleDateFormat("HH:mm", PT_BR_LOCALE)
        }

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

            val streakLabel = if (streak > 0) {
                context.resources.getQuantityString(R.plurals.streak_days_plural, streak, streak)
            } else {
                context.getString(R.string.widget_streak_zero)
            }
            views.setTextViewText(R.id.widget_streak, streakLabel)

            val nextText = when {
                state.isPaused(now) -> {
                    val formatted = DAY_MONTH_FORMATTER.get()!!.format(Date(state.pausedUntilMillis))
                    context.getString(R.string.widget_paused_until, formatted)
                }
                next == null -> context.getString(R.string.home_all_paused_title)
                else -> {
                    val dayWord = context.getString(
                        if (next.isToday) R.string.home_today_label else R.string.home_tomorrow_label,
                    )
                    val actionWord = context.getString(
                        if (next.slot == ReminderSlot.MORNING) R.string.widget_action_morning else R.string.widget_action_evening,
                    )
                    val timeText = TIME_FORMATTER.get()!!.format(Date(next.triggerAtMillis))
                    context.getString(R.string.widget_next_format, dayWord, timeText, actionWord)
                }
            }
            views.setTextViewText(R.id.widget_next_info, nextText)

            val morningText = context.getString(
                if (morningDone) R.string.widget_btn_morning_done else R.string.widget_btn_morning,
                state.morning.formattedTime,
            )
            val eveningText = context.getString(
                if (eveningDone) R.string.widget_btn_evening_done else R.string.widget_btn_evening,
                state.evening.formattedTime,
            )

            views.setTextViewText(R.id.widget_btn_morning, morningText)
            views.setInt(
                R.id.widget_btn_morning,
                "setBackgroundResource",
                if (morningDone) R.drawable.widget_pill_done else R.drawable.widget_pill_morning,
            )
            views.setTextColor(
                R.id.widget_btn_morning,
                ContextCompat.getColor(
                    context,
                    if (morningDone) R.color.widget_btn_done_text else R.color.widget_btn_morning_text,
                ),
            )

            views.setTextViewText(R.id.widget_btn_evening, eveningText)
            views.setInt(
                R.id.widget_btn_evening,
                "setBackgroundResource",
                if (eveningDone) R.drawable.widget_pill_done else R.drawable.widget_pill_evening,
            )
            views.setTextColor(
                R.id.widget_btn_evening,
                ContextCompat.getColor(
                    context,
                    if (eveningDone) R.color.widget_btn_done_text else R.color.widget_btn_evening_text,
                ),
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
