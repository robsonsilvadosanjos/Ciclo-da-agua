package com.example.model

import androidx.compose.runtime.Immutable
import java.util.Calendar

val ALL_WEEKDAYS: Set<Int> = setOf(
    Calendar.SUNDAY,
    Calendar.MONDAY,
    Calendar.TUESDAY,
    Calendar.WEDNESDAY,
    Calendar.THURSDAY,
    Calendar.FRIDAY,
    Calendar.SATURDAY,
)

enum class ReminderSlot(
    val id: String,
    val defaultHour: Int,
    val defaultMinute: Int,
    val requestCode: Int,
) {
    MORNING(id = "morning", defaultHour = 9, defaultMinute = 0, requestCode = 9),
    EVENING(id = "evening", defaultHour = 18, defaultMinute = 30, requestCode = 18);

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

enum class AppThemeStyle(val code: String) {
    SUNSET("sunset"),
    OCEAN("ocean"),
    FOREST("forest"),
    WINTER("winter");

    companion object {
        fun fromCode(code: String?): AppThemeStyle =
            entries.firstOrNull { it.code == code } ?: SUNSET
    }
}

@Immutable
data class SlotConfig(
    val slot: ReminderSlot,
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val title: String,
    val messageA: String,
    val messageB: String,
    val daysOfWeek: Set<Int> = ALL_WEEKDAYS,
) {
    val formattedTime: String
        get() = "%02d:%02d".format(hour, minute)

    val isEveryDay: Boolean
        get() = daysOfWeek.size >= ALL_WEEKDAYS.size
}

@Immutable
data class ReminderPreferencesState(
    val morning: SlotConfig,
    val evening: SlotConfig,
    val alternatingEnabled: Boolean,
    val lastWatchdogCheckMillis: Long,
    val pausedUntilMillis: Long = 0L,
    val followUpEnabled: Boolean = true,
    val followUpDelayMinutes: Int = 20,
    val lastAutoUpdateCheckMillis: Long = 0L,
    val themeStyle: AppThemeStyle = AppThemeStyle.SUNSET,
    val voiceAlertEnabled: Boolean = true,
) {
    fun configFor(slot: ReminderSlot): SlotConfig =
        when (slot) {
            ReminderSlot.MORNING -> morning
            ReminderSlot.EVENING -> evening
        }

    fun isPaused(nowMillis: Long = System.currentTimeMillis()): Boolean =
        pausedUntilMillis > nowMillis
}

@Immutable
data class SystemHealthState(
    val notificationsGranted: Boolean,
    val exactAlarmsGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val watchdogEnqueued: Boolean,
)

@Immutable
data class NextReminderInfo(
    val slot: ReminderSlot,
    val triggerAtMillis: Long,
    val isToday: Boolean,
    val messagePreview: String,
    val usingVariantB: Boolean,
)

@Immutable
data class DayCycleSummary(
    val dateKey: String,
    val shortDayLabel: String,
    val isToday: Boolean,
    val morningEnabledOnDay: Boolean,
    val eveningEnabledOnDay: Boolean,
    val morningCompleted: Boolean,
    val eveningCompleted: Boolean,
)
