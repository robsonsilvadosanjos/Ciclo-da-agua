package com.example.model

enum class ReminderSlot(
    val id: String,
    val defaultHour: Int,
    val requestCode: Int,
) {
    MORNING(id = "morning", defaultHour = 9, requestCode = 9),
    EVENING(id = "evening", defaultHour = 18, requestCode = 18);

    companion object {
        fun fromId(id: String?): ReminderSlot =
            entries.firstOrNull { it.id == id } ?: MORNING
    }
}

enum class ReminderSource(val code: String) {
    ALARM("alarm"),
    WORKER("worker"),
    TEST("test");

    companion object {
        fun fromCode(code: String): ReminderSource =
            entries.firstOrNull { it.code == code } ?: ALARM
    }
}

enum class HistoryFilter {
    ALL,
    MORNING,
    EVENING,
    DONE,
}

data class SlotConfig(
    val slot: ReminderSlot,
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val title: String,
    val messageA: String,
    val messageB: String,
) {
    val formattedTime: String
        get() = "%02d:%02d".format(hour, minute)
}

data class ReminderPreferencesState(
    val morning: SlotConfig,
    val evening: SlotConfig,
    val alternatingEnabled: Boolean,
    val lastWatchdogCheckMillis: Long,
    val lastDeliveredKey: String,
) {
    fun configFor(slot: ReminderSlot): SlotConfig =
        when (slot) {
            ReminderSlot.MORNING -> morning
            ReminderSlot.EVENING -> evening
        }
}

data class SystemHealthState(
    val notificationsGranted: Boolean,
    val exactAlarmsGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val watchdogEnqueued: Boolean,
)

data class NextReminderInfo(
    val slot: ReminderSlot,
    val triggerAtMillis: Long,
    val isToday: Boolean,
    val messagePreview: String,
    val usingVariantB: Boolean,
)
