package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.R
import com.example.model.ALL_WEEKDAYS
import com.example.model.AppThemeStyle
import com.example.model.DayCycleSummary
import com.example.model.ReminderPreferencesState
import com.example.model.ReminderSlot
import com.example.model.SlotConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ReminderPreferences(private val context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ReminderPreferencesState {
        return ReminderPreferencesState(
            morning = loadSlot(ReminderSlot.MORNING),
            evening = loadSlot(ReminderSlot.EVENING),
            alternatingEnabled = prefs.getBoolean(KEY_ALTERNATING_ENABLED, true),
            lastWatchdogCheckMillis = prefs.getLong(KEY_LAST_WATCHDOG_CHECK, 0L),
            pausedUntilMillis = prefs.getLong(KEY_PAUSED_UNTIL, 0L),
            followUpEnabled = prefs.getBoolean(KEY_FOLLOW_UP_ENABLED, true),
            followUpDelayMinutes = prefs.getInt(KEY_FOLLOW_UP_DELAY_MINUTES, DEFAULT_FOLLOW_UP_MINUTES)
                .coerceIn(10, 60),
            lastAutoUpdateCheckMillis = prefs.getLong(KEY_LAST_AUTO_UPDATE_CHECK, 0L),
            themeStyle = AppThemeStyle.fromCode(prefs.getString(KEY_THEME_STYLE, AppThemeStyle.SUNSET.code)),
            voiceAlertEnabled = prefs.getBoolean(KEY_VOICE_ALERT_ENABLED, true),
        )
    }

    private val defaultMorningTitle by lazy(LazyThreadSafetyMode.NONE) {
        context.getString(R.string.notification_default_title_morning)
    }
    private val defaultEveningTitle by lazy(LazyThreadSafetyMode.NONE) {
        context.getString(R.string.notification_default_title_evening)
    }
    private val defaultMorningMsgA by lazy(LazyThreadSafetyMode.NONE) {
        context.getString(R.string.notification_default_message_morning_a)
    }
    private val defaultEveningMsgA by lazy(LazyThreadSafetyMode.NONE) {
        context.getString(R.string.notification_default_message_evening_a)
    }
    private val defaultMorningMsgB by lazy(LazyThreadSafetyMode.NONE) {
        context.getString(R.string.notification_default_message_morning_b)
    }
    private val defaultEveningMsgB by lazy(LazyThreadSafetyMode.NONE) {
        context.getString(R.string.notification_default_message_evening_b)
    }

    private fun loadSlot(slot: ReminderSlot): SlotConfig {
        val prefix = slot.id
        val isMorning = slot == ReminderSlot.MORNING
        val defaultTitle = if (isMorning) defaultMorningTitle else defaultEveningTitle
        val defaultMsgA = if (isMorning) defaultMorningMsgA else defaultEveningMsgA
        val defaultMsgB = if (isMorning) defaultMorningMsgB else defaultEveningMsgB
        val storedTitle = prefs.getString("${prefix}_title", defaultTitle).orEmpty()
        val storedMsgA = prefs.getString("${prefix}_msg_a", defaultMsgA).orEmpty()
        val storedMsgB = prefs.getString("${prefix}_msg_b", defaultMsgB).orEmpty()

        if (slot == ReminderSlot.EVENING && !prefs.getBoolean(KEY_MIGRATED_EVENING_1830, false)) {
            val savedHour = prefs.getInt("${prefix}_hour", slot.defaultHour)
            val savedMinute = prefs.getInt("${prefix}_minute", slot.defaultMinute)
            prefs.edit {
                if (savedHour == 18 && savedMinute == 0) {
                    putInt("${prefix}_minute", 30)
                }
                putBoolean(KEY_MIGRATED_EVENING_1830, true)
            }
        }

        return SlotConfig(
            slot = slot,
            enabled = prefs.getBoolean("${prefix}_enabled", true),
            hour = prefs.getInt("${prefix}_hour", slot.defaultHour).coerceIn(0, 23),
            minute = prefs.getInt("${prefix}_minute", slot.defaultMinute).coerceIn(0, 59),
            title = storedTitle.takeUnless { it.isBlank() || it in LEGACY_DEFAULT_STRINGS } ?: defaultTitle,
            messageA = storedMsgA.takeUnless { it.isBlank() || it in LEGACY_DEFAULT_STRINGS } ?: defaultMsgA,
            messageB = storedMsgB.takeUnless { it.isBlank() || it in LEGACY_DEFAULT_STRINGS } ?: defaultMsgB,
            daysOfWeek = parseDaysOfWeek(prefs.getString("${prefix}_days", null)),
        )
    }

    private fun parseDaysOfWeek(raw: String?): Set<Int> {
        if (raw.isNullOrBlank()) return ALL_WEEKDAYS
        val parsed = raw.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in ALL_WEEKDAYS }
            .toSet()
        return parsed.ifEmpty { ALL_WEEKDAYS }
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
        updateSlotConfig(
            slot = slot,
            hour = loadSlot(slot).hour,
            minute = minute,
            title = title,
            messageA = messageA,
            messageB = messageB,
            daysOfWeek = loadSlot(slot).daysOfWeek,
        )
    }

    fun updateSlotConfig(
        slot: ReminderSlot,
        hour: Int,
        minute: Int,
        title: String,
        messageA: String,
        messageB: String,
        daysOfWeek: Set<Int>,
    ) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val safeDays = daysOfWeek.filter { it in ALL_WEEKDAYS }.ifEmpty { ALL_WEEKDAYS }
        prefs.edit {
            putInt("${slot.id}_hour", safeHour)
            putInt("${slot.id}_minute", safeMinute)
            putString("${slot.id}_title", title.trim())
            putString("${slot.id}_msg_a", messageA.trim())
            putString("${slot.id}_msg_b", messageB.trim())
            putString("${slot.id}_days", safeDays.sorted().joinToString(","))
        }
    }

    fun setAlternatingEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ALTERNATING_ENABLED, enabled) }
    }

    fun setPausedUntil(timestampMillis: Long) {
        prefs.edit { putLong(KEY_PAUSED_UNTIL, timestampMillis.coerceAtLeast(0L)) }
    }

    fun setFollowUpConfig(enabled: Boolean, delayMinutes: Int = load().followUpDelayMinutes) {
        prefs.edit {
            putBoolean(KEY_FOLLOW_UP_ENABLED, enabled)
            putInt(KEY_FOLLOW_UP_DELAY_MINUTES, delayMinutes.coerceIn(10, 60))
        }
    }

    fun setThemeStyle(style: AppThemeStyle) {
        prefs.edit { putString(KEY_THEME_STYLE, style.code) }
    }

    fun setVoiceAlertEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_VOICE_ALERT_ENABLED, enabled) }
    }

    fun recordAutoUpdateCheck(timestampMillis: Long = System.currentTimeMillis()) {
        prefs.edit { putLong(KEY_LAST_AUTO_UPDATE_CHECK, timestampMillis) }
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

    fun setSlotCompletedForDate(
        slot: ReminderSlot,
        completed: Boolean,
        timeMillis: Long = System.currentTimeMillis(),
    ) {
        val key = slotCompletionKey(slot, timeMillis)
        val cutoffKey = dateKeyFor(timeMillis - COMPLETED_HISTORY_RETENTION_MILLIS)
        synchronized(COMPLETED_SLOTS_LOCK) {
            val current = getCompletedDayKeys()
                .filterTo(mutableSetOf()) { entry ->
                    val datePart = entry.substringBefore(':')
                    datePart.length == 10 && datePart >= cutoffKey
                }
            if (completed) {
                current.add(key)
            } else {
                current.remove(key)
            }
            prefs.edit { putStringSet(KEY_COMPLETED_DAY_SLOTS, current) }
        }
    }

    fun isSlotCompletedForDate(
        slot: ReminderSlot,
        timeMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        return slotCompletionKey(slot, timeMillis) in getCompletedDayKeys()
    }

    fun getCompletedDayKeys(): Set<String> {
        return prefs.getStringSet(KEY_COMPLETED_DAY_SLOTS, emptySet())?.toSet() ?: emptySet()
    }

    fun clearCompletedHistory() {
        prefs.edit { remove(KEY_COMPLETED_DAY_SLOTS) }
    }

    fun exportHistoryCsv(context: Context, logs: List<ReminderLogEntity>): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val csvFile = File(exportDir, "ciclo-da-agua-historico.csv")
        csvFile.printWriter(Charsets.UTF_8).use { writer ->
            // UTF-8 BOM ensures Excel opens pt-BR accents properly.
            writer.write('\uFEFF'.code)
            writer.println("ID,Período,Título,Mensagem,DataHora,Origem,Concluído")
            logs.forEach { log ->
                val dateStr = formatDateTimePtBrForCsv(log.triggeredAtMillis)
                val slotName = if (log.slotId == ReminderSlot.MORNING.id) "Manhã" else "Fim de tarde"
                val sourceLabel = when (log.source) {
                    "alarm" -> "Alarme"
                    "worker" -> "Segundo plano"
                    "test" -> "Teste"
                    else -> log.source
                }
                val completedLabel = if (log.completed) "Sim" else "Não"
                val cleanTitle = sanitizeCsvCell(log.title)
                val cleanMsg = sanitizeCsvCell(log.message)
                writer.println("${log.id},\"$slotName\",\"$cleanTitle\",\"$cleanMsg\",\"$dateStr\",\"$sourceLabel\",\"$completedLabel\"")
            }
        }
        return csvFile
    }

    private fun sanitizeCsvCell(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.isNotEmpty() && escaped[0] in listOf('=', '+', '-', '@', '\t', '\r')) {
            "'$escaped"
        } else {
            escaped
        }
    }

    private fun formatDateTimePtBrForCsv(timestampMillis: Long): String {
        return CSV_DATE_TIME_FORMATTER.get()!!.format(Date(timestampMillis))
    }

    fun resetDefaults() {
        prefs.edit {
            listOf(ReminderSlot.MORNING, ReminderSlot.EVENING).forEach { slot ->
                remove("${slot.id}_hour")
                remove("${slot.id}_minute")
                remove("${slot.id}_title")
                remove("${slot.id}_msg_a")
                remove("${slot.id}_msg_b")
                remove("${slot.id}_days")
                putBoolean("${slot.id}_enabled", true)
            }
            putBoolean(KEY_ALTERNATING_ENABLED, true)
            putLong(KEY_PAUSED_UNTIL, 0L)
            putBoolean(KEY_FOLLOW_UP_ENABLED, true)
            putInt(KEY_FOLLOW_UP_DELAY_MINUTES, DEFAULT_FOLLOW_UP_MINUTES)
            putString(KEY_THEME_STYLE, AppThemeStyle.SUNSET.code)
            putBoolean(KEY_VOICE_ALERT_ENABLED, true)
            putBoolean(KEY_MIGRATED_EVENING_1830, true)
        }
    }

    fun buildDeliveryKey(
        slot: ReminderSlot,
        timeMillis: Long = System.currentTimeMillis(),
        hour: Int = -1,
        minute: Int = -1,
    ): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val base = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}-${slot.id}"
        return if (hour in 0..23 && minute in 0..59) {
            "$base-%02d:%02d".format(hour, minute)
        } else {
            base
        }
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

    fun calculateCurrentStreak(
        state: ReminderPreferencesState,
        nowMillis: Long = System.currentTimeMillis(),
        completedKeys: Set<String> = getCompletedDayKeys(),
    ): Int {
        if (!state.morning.enabled && !state.evening.enabled) return 0
        var streak = 0
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        for (offset in 0..365) {
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            val dateKey = dateKeyFromCalendar(cal)
            val morningReq = state.morning.enabled && dayOfWeek in state.morning.daysOfWeek
            val eveningReq = state.evening.enabled && dayOfWeek in state.evening.daysOfWeek

            if (morningReq || eveningReq) {
                val morningDone = !morningReq || "$dateKey:${ReminderSlot.MORNING.id}" in completedKeys
                val eveningDone = !eveningReq || "$dateKey:${ReminderSlot.EVENING.id}" in completedKeys
                if (morningDone && eveningDone) {
                    streak++
                } else if (offset > 0) {
                    break
                }
            }
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    fun buildLast7DaysSummary(
        state: ReminderPreferencesState,
        nowMillis: Long = System.currentTimeMillis(),
        completedKeys: Set<String> = getCompletedDayKeys(),
    ): List<DayCycleSummary> {
        val result = ArrayList<DayCycleSummary>(7)
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -6)
        }
        for (daysAgo in 6 downTo 0) {
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            val dateKey = dateKeyFromCalendar(cal)
            result.add(
                DayCycleSummary(
                    dateKey = dateKey,
                    shortDayLabel = if (daysAgo == 0) "Hoje" else shortWeekdayLabel(dayOfWeek),
                    isToday = daysAgo == 0,
                    morningEnabledOnDay = state.morning.enabled && dayOfWeek in state.morning.daysOfWeek,
                    eveningEnabledOnDay = state.evening.enabled && dayOfWeek in state.evening.daysOfWeek,
                    morningCompleted = "$dateKey:${ReminderSlot.MORNING.id}" in completedKeys,
                    eveningCompleted = "$dateKey:${ReminderSlot.EVENING.id}" in completedKeys,
                ),
            )
            if (daysAgo > 0) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return result
    }

    companion object {
        private const val PREFS_NAME = "ritmo_reminder_prefs"
        private const val KEY_ALTERNATING_ENABLED = "alternating_enabled"
        private const val KEY_LAST_WATCHDOG_CHECK = "last_watchdog_check"
        private const val KEY_PAUSED_UNTIL = "paused_until_millis"
        private const val KEY_FOLLOW_UP_ENABLED = "follow_up_enabled"
        private const val KEY_FOLLOW_UP_DELAY_MINUTES = "follow_up_delay_minutes"
        private const val KEY_LAST_AUTO_UPDATE_CHECK = "last_auto_update_check"
        private const val KEY_COMPLETED_DAY_SLOTS = "completed_day_slots"
        private const val KEY_THEME_STYLE = "theme_style"
        private const val KEY_VOICE_ALERT_ENABLED = "voice_alert_enabled"
        private const val KEY_MIGRATED_EVENING_1830 = "migrated_evening_1830"
        private const val DEFAULT_FOLLOW_UP_MINUTES = 20
        private const val COMPLETED_HISTORY_RETENTION_MILLIS = 400L * 24L * 60L * 60L * 1000L
        private val COMPLETED_SLOTS_LOCK = Any()
        const val PREFERENCES_NAME = PREFS_NAME

        private val LEGACY_DEFAULT_STRINGS = setOf(
            "Lembrete das 09:00",
            "Lembrete das 18:00",
            "Bom dia! Comece sua rotina com foco nas prioridades de hoje.",
            "Manhã de consistência: revise seu objetivo principal do dia.",
            "Fim de tarde! Hora de encerrar pendências e registrar seu progresso.",
            "Pausa das 18h: faça uma revisão rápida antes de descansar.",
        )

        private val PT_BR_LOCALE: Locale = Locale.forLanguageTag("pt-BR")
        private val DATE_KEY_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        }
        private val CSV_DATE_TIME_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue() = SimpleDateFormat("dd/MM/yyyy HH:mm", PT_BR_LOCALE)
        }

        fun dateKeyFor(timeMillis: Long): String {
            return DATE_KEY_FORMATTER.get()!!.format(Date(timeMillis))
        }

        fun dayBoundsFor(timeMillis: Long): Pair<Long, Long> {
            val cal = Calendar.getInstance().apply {
                timeInMillis = timeMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            return start to (cal.timeInMillis - 1L)
        }

        private fun dateKeyFromCalendar(cal: Calendar): String {
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val day = cal.get(Calendar.DAY_OF_MONTH)
            return buildString(10) {
                append(year)
                append('-')
                if (month < 10) append('0')
                append(month)
                append('-')
                if (day < 10) append('0')
                append(day)
            }
        }

        fun slotCompletionKey(slot: ReminderSlot, timeMillis: Long): String {
            return "${dateKeyFor(timeMillis)}:${slot.id}"
        }

        fun shortWeekdayLabel(dayOfWeek: Int): String = when (dayOfWeek) {
            Calendar.SUNDAY -> "Dom"
            Calendar.MONDAY -> "Seg"
            Calendar.TUESDAY -> "Ter"
            Calendar.WEDNESDAY -> "Qua"
            Calendar.THURSDAY -> "Qui"
            Calendar.FRIDAY -> "Sex"
            Calendar.SATURDAY -> "Sáb"
            else -> ""
        }
    }
}
