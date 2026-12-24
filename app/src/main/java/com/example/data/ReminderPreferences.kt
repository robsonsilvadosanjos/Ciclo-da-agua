package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.R
import com.example.model.ReminderPreferencesState
import com.example.model.ReminderSlot
import com.example.model.SlotConfig
import java.util.Calendar

class ReminderPreferences(private val context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ReminderPreferencesState {
        return ReminderPreferencesState(
            morning = loadSlot(ReminderSlot.MORNING),
            evening = loadSlot(ReminderSlot.EVENING),
            alternatingEnabled = prefs.getBoolean(KEY_ALTERNATING_ENABLED, true),
            lastWatchdogCheckMillis = prefs.getLong(KEY_LAST_WATCHDOG_CHECK, 0L),
        )
    }

    private fun loadSlot(slot: ReminderSlot): SlotConfig {
        val prefix = slot.id
        val defaultTitle = context.getString(
            if (slot == ReminderSlot.MORNING) {
                R.string.notification_default_title_morning
            } else {
                R.string.notification_default_title_evening
            },
        )
        val defaultMsgA = context.getString(
            if (slot == ReminderSlot.MORNING) {
                R.string.notification_default_message_morning_a
            } else {
                R.string.notification_default_message_evening_a
            },
        )
        val defaultMsgB = context.getString(
            if (slot == ReminderSlot.MORNING) {
                R.string.notification_default_message_morning_b
            } else {
                R.string.notification_default_message_evening_b
            },
        )
        val storedTitle = prefs.getString("${prefix}_title", defaultTitle).orEmpty()
        val storedMsgA = prefs.getString("${prefix}_msg_a", defaultMsgA).orEmpty()
        val storedMsgB = prefs.getString("${prefix}_msg_b", defaultMsgB).orEmpty()

        return SlotConfig(
            slot = slot,
            enabled = prefs.getBoolean("${prefix}_enabled", true),
            hour = slot.defaultHour,
            minute = prefs.getInt("${prefix}_minute", 0).coerceIn(0, 59),
            title = storedTitle.takeUnless { it.isBlank() || it in LEGACY_DEFAULT_STRINGS } ?: defaultTitle,
            messageA = storedMsgA.takeUnless { it.isBlank() || it in LEGACY_DEFAULT_STRINGS } ?: defaultMsgA,
            messageB = storedMsgB.takeUnless { it.isBlank() || it in LEGACY_DEFAULT_STRINGS } ?: defaultMsgB,
        )
    }

    fun setSlotEnabled(slot: ReminderSlot, enabled: Boolean) {
        prefs.edit { putBoolean("${slot.id}_enabled", enabled) }
    }

    fun updateSlotConfig(
        slot: ReminderSlot,
        minute: Int,
        title: String,
        messageA: String,
        messageB: String,
    ) {
        val safeMinute = minute.coerceIn(0, 59)
        prefs.edit {
            putInt("${slot.id}_minute", safeMinute)
            putString("${slot.id}_title", title.trim())
            putString("${slot.id}_msg_a", messageA.trim())
            putString("${slot.id}_msg_b", messageB.trim())
        }
    }

    fun setAlternatingEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ALTERNATING_ENABLED, enabled) }
    }

    fun recordWatchdogCheck(timestampMillis: Long = System.currentTimeMillis()) {
        prefs.edit { putLong(KEY_LAST_WATCHDOG_CHECK, timestampMillis) }
    }

    fun recordDeliveredKey(slot: ReminderSlot, key: String) {
        prefs.edit { putString("${slot.id}_last_delivered_key", key) }
    }

    fun getLastDeliveredKey(slot: ReminderSlot): String {
        return prefs.getString("${slot.id}_last_delivered_key", "").orEmpty()
    }

    fun resetDefaults() {
        prefs.edit {
            listOf(ReminderSlot.MORNING, ReminderSlot.EVENING).forEach { slot ->
                remove("${slot.id}_minute")
                remove("${slot.id}_title")
                remove("${slot.id}_msg_a")
                remove("${slot.id}_msg_b")
                putBoolean("${slot.id}_enabled", true)
            }
            putBoolean(KEY_ALTERNATING_ENABLED, true)
        }
    }

    fun buildDeliveryKey(slot: ReminderSlot, timeMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}-${slot.id}"
    }

    fun resolveMessage(
        config: SlotConfig,
        alternatingEnabled: Boolean,
        targetMillis: Long = System.currentTimeMillis(),
    ): Pair<String, Boolean> {
        if (!alternatingEnabled || config.messageB.isBlank()) {
            return config.messageA to false
        }
        val cal = Calendar.getInstance().apply { timeInMillis = targetMillis }
        val useB = cal.get(Calendar.DAY_OF_YEAR) % 2 == 0
        return if (useB) config.messageB to true else config.messageA to false
    }

    companion object {
        private const val PREFS_NAME = "ritmo_reminder_prefs"
        private const val KEY_ALTERNATING_ENABLED = "alternating_enabled"
        private const val KEY_LAST_WATCHDOG_CHECK = "last_watchdog_check"
        private val LEGACY_DEFAULT_STRINGS = setOf(
            "Lembrete das 09:00",
            "Lembrete das 18:00",
            "Bom dia! Comece sua rotina com foco nas prioridades de hoje.",
            "Manhã de consistência: revise seu objetivo principal do dia.",
            "Fim de tarde! Hora de encerrar pendências e registrar seu progresso.",
            "Pausa das 18h: faça uma revisão rápida antes de descansar.",
        )
    }
}
