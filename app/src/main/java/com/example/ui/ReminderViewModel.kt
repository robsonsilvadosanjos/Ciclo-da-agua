package com.example.ui

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppUpdateChecker
import com.example.CycleAppWidgetProvider
import com.example.ReminderScheduler
import com.example.UpdateCheckState
import com.example.VoiceAlertSpeaker
import com.example.data.HistoryPdfExporter
import com.example.data.ReminderDatabase
import com.example.data.ReminderLogEntity
import com.example.data.ReminderPreferences
import com.example.model.AppThemeStyle
import com.example.model.DayCycleSummary
import com.example.model.HistoryFilter
import com.example.model.NextReminderInfo
import com.example.model.ReminderPreferencesState
import com.example.model.ReminderSlot
import com.example.model.ReminderSource
import com.example.model.SlotConfig
import com.example.model.SystemHealthState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

@Immutable
data class ReminderUiState(
    val preferences: ReminderPreferencesState,
    val health: SystemHealthState,
    val logs: List<ReminderLogEntity>,
    val filter: HistoryFilter,
    val nowMillis: Long,
    val nextReminder: NextReminderInfo?,
    val morningPreview: Pair<String, Boolean>,
    val eveningPreview: Pair<String, Boolean>,
    val morningPreviewIsToday: Boolean = true,
    val eveningPreviewIsToday: Boolean = true,
    val editingSlot: SlotConfig? = null,
    val updateState: UpdateCheckState = UpdateCheckState.Idle,
    val showUpdateDialog: Boolean = false,
    val morningCompletedToday: Boolean = false,
    val eveningCompletedToday: Boolean = false,
    val currentStreakDays: Int = 0,
    val last7Days: List<DayCycleSummary> = emptyList(),
    val previewingVoiceSlot: ReminderSlot? = null,
)

class ReminderViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = ReminderPreferences(appContext)
    private val dao = ReminderDatabase.getInstance(appContext).reminderLogDao()

    private val preferencesFlow = MutableStateFlow(prefs.load())
    private val healthFlow = MutableStateFlow(
        SystemHealthState(
            notificationsGranted = true,
            exactAlarmsGranted = true,
            ignoringBatteryOptimizations = false,
            watchdogEnqueued = true,
        ),
    )
    private val filterFlow = MutableStateFlow(HistoryFilter.ALL)
    private val nowFlow = MutableStateFlow(System.currentTimeMillis())
    private val editingSlotFlow = MutableStateFlow<SlotConfig?>(null)
    private val updateStateFlow = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    private val showUpdateDialogFlow = MutableStateFlow(false)
    private val completedDaysFlow = MutableStateFlow(prefs.getCompletedDayKeys())
    private val previewingVoiceSlotFlow = MutableStateFlow<ReminderSlot?>(null)
    private var downloadJob: Job? = null
    private var voicePreviewJob: Job? = null
    private var lastAvailableUpdate: UpdateCheckState.UpdateAvailable? = null
    private val sharedPrefs = appContext.getSharedPreferences(
        ReminderPreferences.PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )
    private val prefsChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        preferencesFlow.value = prefs.load()
        completedDaysFlow.value = prefs.getCompletedDayKeys()
    }

    private val logsFlow = dao.observeAll()

    private data class ExtraUiTuple(
        val now: Long,
        val editing: SlotConfig?,
        val updateState: UpdateCheckState,
        val showUpdateDialog: Boolean,
        val completedDayKeys: Set<String>,
        val previewingVoiceSlot: ReminderSlot?,
    )

    private val extraFlow = combine(
        combine(nowFlow, editingSlotFlow, updateStateFlow) { now, editing, updateState ->
            Triple(now, editing, updateState)
        },
        combine(showUpdateDialogFlow, completedDaysFlow, previewingVoiceSlotFlow) { showDialog, completedDays, previewSlot ->
            Triple(showDialog, completedDays, previewSlot)
        },
    ) { (now, editing, updateState), (showDialog, completedDays, previewSlot) ->
        ExtraUiTuple(
            now = now,
            editing = editing,
            updateState = updateState,
            showUpdateDialog = showDialog,
            completedDayKeys = completedDays,
            previewingVoiceSlot = previewSlot,
        )
    }

    val uiState: StateFlow<ReminderUiState> = combine(
        preferencesFlow,
        healthFlow,
        logsFlow,
        filterFlow,
        extraFlow,
    ) { prefState, healthState, logs, filter, extra ->
        val todayKey = ReminderPreferences.dateKeyFor(extra.now)
        val morningDone = "$todayKey:${ReminderSlot.MORNING.id}" in extra.completedDayKeys
        val eveningDone = "$todayKey:${ReminderSlot.EVENING.id}" in extra.completedDayKeys
        val morningPreviewInfo = computePreview(prefState, ReminderSlot.MORNING, extra.now)
        val eveningPreviewInfo = computePreview(prefState, ReminderSlot.EVENING, extra.now)
        ReminderUiState(
            preferences = prefState,
            health = healthState,
            logs = logs,
            filter = filter,
            nowMillis = extra.now,
            nextReminder = ReminderScheduler.findNextReminder(appContext, prefState, extra.now),
            morningPreview = morningPreviewInfo.message to morningPreviewInfo.usingVariantB,
            eveningPreview = eveningPreviewInfo.message to eveningPreviewInfo.usingVariantB,
            morningPreviewIsToday = morningPreviewInfo.isToday,
            eveningPreviewIsToday = eveningPreviewInfo.isToday,
            editingSlot = extra.editing,
            updateState = extra.updateState,
            showUpdateDialog = extra.showUpdateDialog,
            morningCompletedToday = morningDone,
            eveningCompletedToday = eveningDone,
            currentStreakDays = prefs.calculateCurrentStreak(prefState, extra.now, extra.completedDayKeys),
            last7Days = prefs.buildLast7DaysSummary(prefState, extra.now, extra.completedDayKeys),
            previewingVoiceSlot = extra.previewingVoiceSlot,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = buildInitialState(),
        )

    init {
        sharedPrefs.registerOnSharedPreferenceChangeListener(prefsChangeListener)
        refreshSystemHealth()
        viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                delay(15_000L)
                if (nowFlow.subscriptionCount.value > 0) {
                    val now = System.currentTimeMillis()
                    val previousMinute = nowFlow.value / 60_000L
                    val currentMinute = now / 60_000L
                    if (currentMinute != previousMinute) {
                        nowFlow.value = now
                    }
                }
            }
        }
    }

    override fun onCleared() {
        voicePreviewJob?.cancel()
        voicePreviewJob = null
        sharedPrefs.unregisterOnSharedPreferenceChangeListener(prefsChangeListener)
        super.onCleared()
    }

    private fun buildInitialState(): ReminderUiState {
        val prefState = preferencesFlow.value
        val now = nowFlow.value
        val completedKeys = completedDaysFlow.value
        val todayKey = ReminderPreferences.dateKeyFor(now)
        val morningPreviewInfo = computePreview(prefState, ReminderSlot.MORNING, now)
        val eveningPreviewInfo = computePreview(prefState, ReminderSlot.EVENING, now)
        return ReminderUiState(
            preferences = prefState,
            health = healthFlow.value,
            logs = emptyList(),
            filter = HistoryFilter.ALL,
            nowMillis = now,
            nextReminder = ReminderScheduler.findNextReminder(appContext, prefState, now),
            morningPreview = morningPreviewInfo.message to morningPreviewInfo.usingVariantB,
            eveningPreview = eveningPreviewInfo.message to eveningPreviewInfo.usingVariantB,
            morningPreviewIsToday = morningPreviewInfo.isToday,
            eveningPreviewIsToday = eveningPreviewInfo.isToday,
            morningCompletedToday = "$todayKey:${ReminderSlot.MORNING.id}" in completedKeys,
            eveningCompletedToday = "$todayKey:${ReminderSlot.EVENING.id}" in completedKeys,
            currentStreakDays = prefs.calculateCurrentStreak(prefState, now, completedKeys),
            last7Days = prefs.buildLast7DaysSummary(prefState, now, completedKeys),
        )
    }

    private data class SlotPreview(
        val message: String,
        val usingVariantB: Boolean,
        val isToday: Boolean,
    )

    private fun computePreview(
        state: ReminderPreferencesState,
        slot: ReminderSlot,
        nowMillis: Long,
    ): SlotPreview {
        val config = state.configFor(slot)
        val nextTrigger = ReminderScheduler.calculateNextTriggerMillis(
            hour = config.hour,
            minute = config.minute,
            nowMillis = nowMillis,
            daysOfWeek = config.daysOfWeek,
            notBeforeMillis = state.pausedUntilMillis,
        )
        val (message, usingB) = prefs.resolveMessage(config, state.alternatingEnabled, nextTrigger)
        val isToday = ReminderPreferences.dateKeyFor(nextTrigger) == ReminderPreferences.dateKeyFor(nowMillis)
        return SlotPreview(message = message, usingVariantB = usingB, isToday = isToday)
    }

    fun refreshSystemHealth() {
        viewModelScope.launch(Dispatchers.IO) {
            val health = ReminderScheduler.inspectSystemHealth(appContext)
            healthFlow.value = health
            preferencesFlow.value = prefs.load()
            completedDaysFlow.value = prefs.getCompletedDayKeys()
            nowFlow.value = System.currentTimeMillis()
        }
    }

    fun onPermissionUpdated(granted: Boolean) {
        if (granted) {
            ReminderScheduler.scheduleAllEnabled(appContext)
        }
        refreshSystemHealth()
    }

    fun toggleSlot(slot: ReminderSlot, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.setSlotEnabled(slot, enabled)
            val updated = prefs.load()
            preferencesFlow.value = updated
            if (enabled) {
                ReminderScheduler.scheduleSlotAlarm(
                    context = appContext,
                    config = updated.configFor(slot),
                    alternatingEnabled = updated.alternatingEnabled,
                    notBeforeMillis = updated.pausedUntilMillis,
                )
            } else {
                ReminderScheduler.cancelSlotAlarm(appContext, slot)
                ReminderScheduler.cancelSnoozeReminder(appContext, slot)
                ReminderScheduler.cancelFollowUpReminder(appContext, slot)
            }
            nowFlow.value = System.currentTimeMillis()
            CycleAppWidgetProvider.requestUpdate(appContext)
            healthFlow.value = ReminderScheduler.inspectSystemHealth(appContext)
        }
    }

    fun toggleTodaySlotCompleted(slot: ReminderSlot) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val (dayStart, dayEnd) = ReminderPreferences.dayBoundsFor(now)
            val newCompleted = !prefs.isSlotCompletedForDate(slot, now)
            prefs.setSlotCompletedForDate(slot, newCompleted, now)
            if (newCompleted) {
                ReminderScheduler.cancelFollowUpReminder(appContext, slot)
                ReminderScheduler.cancelSnoozeReminder(appContext, slot)
            }
            val matchingLogs = dao.getBySlotInRange(
                slotId = slot.id,
                excludedSource = ReminderSource.TEST.code,
                startMillis = dayStart,
                endMillis = dayEnd,
            )
            matchingLogs.forEach { entry ->
                dao.updateCompleted(entry.id, newCompleted)
            }
            completedDaysFlow.value = prefs.getCompletedDayKeys()
            CycleAppWidgetProvider.requestUpdate(appContext)
        }
    }

    fun pauseForDays(days: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val untilMillis = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, days.coerceAtLeast(1))
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            prefs.setPausedUntil(untilMillis)
            ReminderSlot.entries.forEach { slot ->
                ReminderScheduler.cancelSnoozeReminder(appContext, slot)
                ReminderScheduler.cancelFollowUpReminder(appContext, slot)
            }
            ReminderScheduler.scheduleAllEnabled(appContext)
            preferencesFlow.value = prefs.load()
            nowFlow.value = System.currentTimeMillis()
            CycleAppWidgetProvider.requestUpdate(appContext)
        }
    }

    fun resumeFromPause() {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.setPausedUntil(0L)
            ReminderScheduler.scheduleAllEnabled(appContext)
            preferencesFlow.value = prefs.load()
            nowFlow.value = System.currentTimeMillis()
            CycleAppWidgetProvider.requestUpdate(appContext)
        }
    }

    fun toggleFollowUp(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.setFollowUpConfig(enabled = enabled)
            preferencesFlow.value = prefs.load()
            if (!enabled) {
                ReminderSlot.entries.forEach { ReminderScheduler.cancelFollowUpReminder(appContext, it) }
            }
        }
    }

    fun setFollowUpDelayMinutes(minutes: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = preferencesFlow.value
            prefs.setFollowUpConfig(enabled = current.followUpEnabled, delayMinutes = minutes)
            preferencesFlow.value = prefs.load()
        }
    }

    fun setThemeStyle(style: AppThemeStyle) {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.setThemeStyle(style)
            preferencesFlow.value = prefs.load()
        }
    }

    fun toggleVoiceAlert(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.setVoiceAlertEnabled(enabled)
            preferencesFlow.value = prefs.load()
        }
    }

    fun previewVoiceAlert(
        slot: ReminderSlot,
        onFailure: (VoiceAlertSpeaker.VoiceSpeakResult) -> Unit = {},
    ) {
        voicePreviewJob?.cancel()
        previewingVoiceSlotFlow.value = slot
        voicePreviewJob = viewModelScope.launch {
            try {
                val result = VoiceAlertSpeaker.speakSlotAlertDetailed(
                    context = appContext,
                    slot = slot,
                    isPreview = true,
                )
                if (!result.isSuccess) {
                    onFailure(result)
                }
            } finally {
                if (previewingVoiceSlotFlow.value == slot) {
                    previewingVoiceSlotFlow.value = null
                }
            }
        }
    }

    fun openEditSlot(slot: ReminderSlot) {
        editingSlotFlow.value = preferencesFlow.value.configFor(slot)
    }

    fun dismissEditSlot() {
        editingSlotFlow.value = null
    }

    fun saveSlot(
        slot: ReminderSlot,
        hour: Int,
        minute: Int,
        title: String,
        messageA: String,
        messageB: String,
        daysOfWeek: Set<Int>,
    ) {
        editingSlotFlow.value = null
        viewModelScope.launch(Dispatchers.IO) {
            prefs.updateSlotConfig(slot, hour, minute, title, messageA, messageB, daysOfWeek)
            val updated = prefs.load()
            preferencesFlow.value = updated
            if (updated.configFor(slot).enabled) {
                ReminderScheduler.scheduleSlotAlarm(
                    context = appContext,
                    config = updated.configFor(slot),
                    alternatingEnabled = updated.alternatingEnabled,
                    notBeforeMillis = updated.pausedUntilMillis,
                )
            }
            nowFlow.value = System.currentTimeMillis()
            CycleAppWidgetProvider.requestUpdate(appContext)
        }
    }

    fun toggleAlternating(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.setAlternatingEnabled(enabled)
            preferencesFlow.value = prefs.load()
            ReminderScheduler.scheduleAllEnabled(appContext)
        }
    }

    fun rescheduleAll() {
        viewModelScope.launch(Dispatchers.IO) {
            ReminderScheduler.scheduleAllEnabled(appContext)
            preferencesFlow.value = prefs.load()
            nowFlow.value = System.currentTimeMillis()
            CycleAppWidgetProvider.requestUpdate(appContext)
            healthFlow.value = ReminderScheduler.inspectSystemHealth(appContext)
        }
    }

    fun runWatchdogNow() {
        ReminderScheduler.enqueueImmediateWatchdog(appContext)
        viewModelScope.launch {
            delay(800L)
            refreshSystemHealth()
        }
    }

    fun sendTestNotification(slot: ReminderSlot) {
        ReminderScheduler.triggerTestReminder(appContext, slot)
    }

    fun setFilter(filter: HistoryFilter) {
        filterFlow.update { filter }
    }

    fun toggleLogCompleted(id: Long, completed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.updateCompleted(id, completed)
            val entry = dao.getById(id)
            if (entry != null && entry.source != ReminderSource.TEST.code) {
                val slot = ReminderSlot.fromId(entry.slotId)
                val (dayStart, dayEnd) = ReminderPreferences.dayBoundsFor(entry.triggeredAtMillis)
                val sameDayLogs = dao.getBySlotInRange(
                    slotId = entry.slotId,
                    excludedSource = ReminderSource.TEST.code,
                    startMillis = dayStart,
                    endMillis = dayEnd,
                )
                val anyCompletedOnDate = sameDayLogs.any { it.completed }
                prefs.setSlotCompletedForDate(slot, anyCompletedOnDate, entry.triggeredAtMillis)
                if (anyCompletedOnDate) {
                    ReminderScheduler.cancelFollowUpReminder(appContext, slot)
                }
                completedDaysFlow.value = prefs.getCompletedDayKeys()
                CycleAppWidgetProvider.requestUpdate(appContext)
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteAll()
            prefs.clearCompletedHistory()
            completedDaysFlow.value = emptySet()
            CycleAppWidgetProvider.requestUpdate(appContext)
        }
    }

    suspend fun exportHistoryCsv(): File = withContext(Dispatchers.IO) {
        val logs = dao.getAllOnce()
        prefs.exportHistoryCsv(appContext, logs)
    }

    suspend fun exportHistoryPdf(): File = withContext(Dispatchers.IO) {
        val logs = dao.getAllOnce()
        HistoryPdfExporter.export(appContext, logs)
    }

    fun resetDefaults() {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.resetDefaults()
            preferencesFlow.value = prefs.load()
            ReminderScheduler.scheduleAllEnabled(appContext)
            nowFlow.value = System.currentTimeMillis()
            CycleAppWidgetProvider.requestUpdate(appContext)
            healthFlow.value = ReminderScheduler.inspectSystemHealth(appContext)
        }
    }

    fun checkForAppUpdatesIfDue() {
        val now = System.currentTimeMillis()
        val lastCheck = prefs.load().lastAutoUpdateCheckMillis
        if (now - lastCheck < AUTO_UPDATE_INTERVAL_MILLIS) return
        if (updateStateFlow.value !is UpdateCheckState.Idle) return

        viewModelScope.launch {
            when (val result = AppUpdateChecker.checkLatestRelease()) {
                is UpdateCheckState.UpdateAvailable -> {
                    lastAvailableUpdate = result
                    prefs.recordAutoUpdateCheck(System.currentTimeMillis())
                    preferencesFlow.value = prefs.load()
                    updateStateFlow.value = result
                }
                is UpdateCheckState.UpToDate -> {
                    lastAvailableUpdate = null
                    prefs.recordAutoUpdateCheck(System.currentTimeMillis())
                    preferencesFlow.value = prefs.load()
                    updateStateFlow.value = result
                }
                else -> Unit
            }
        }
    }

    fun checkForAppUpdates(openDialogOnResult: Boolean = true) {
        val current = updateStateFlow.value
        if (current is UpdateCheckState.Checking || current is UpdateCheckState.Downloading) {
            if (openDialogOnResult) showUpdateDialogFlow.value = true
            return
        }
        val cachedReady = (current as? UpdateCheckState.ReadyToInstall)
            ?.takeIf { File(it.apkPath).exists() }
        if (cachedReady != null) {
            refreshInstallPermission()
        } else if (current is UpdateCheckState.ReadyToInstall) {
            updateStateFlow.value = UpdateCheckState.Idle
        }
        viewModelScope.launch {
            updateStateFlow.value = UpdateCheckState.Checking
            val result = AppUpdateChecker.checkLatestRelease()
            val finalState = when {
                cachedReady != null && result is UpdateCheckState.UpdateAvailable && result.latestTag == cachedReady.latestTag ->
                    cachedReady.copy(needsUnknownSourcePermission = !AppUpdateChecker.canInstallUnknownApps(appContext))
                cachedReady != null && result is UpdateCheckState.Error ->
                    cachedReady.copy(needsUnknownSourcePermission = !AppUpdateChecker.canInstallUnknownApps(appContext))
                else -> result
            }
            updateStateFlow.value = finalState
            if (result is UpdateCheckState.UpdateAvailable) {
                lastAvailableUpdate = result
                prefs.recordAutoUpdateCheck(System.currentTimeMillis())
                preferencesFlow.value = prefs.load()
            } else if (result is UpdateCheckState.UpToDate) {
                lastAvailableUpdate = null
                prefs.recordAutoUpdateCheck(System.currentTimeMillis())
                preferencesFlow.value = prefs.load()
            }
            if (openDialogOnResult) {
                showUpdateDialogFlow.value = true
            }
        }
    }

    fun startInAppUpdateDownload(onReadyToLaunchInstaller: (java.io.File) -> Unit) {
        val current = updateStateFlow.value as? UpdateCheckState.UpdateAvailable ?: return
        lastAvailableUpdate = current
        downloadJob?.cancel()
        showUpdateDialogFlow.value = true
        downloadJob = viewModelScope.launch {
            try {
                updateStateFlow.value = UpdateCheckState.Downloading(
                    latestTag = current.latestTag,
                    downloadedBytes = 0L,
                    totalBytes = current.apkSizeBytes ?: -1L,
                )
                val result = AppUpdateChecker.downloadApk(
                    context = appContext,
                    downloadUrl = current.downloadUrl,
                    latestTag = current.latestTag,
                    expectedSizeBytes = current.apkSizeBytes,
                    expectedSha256 = current.sha256Digest,
                ) { downloaded, total ->
                    updateStateFlow.update { currentState ->
                        if (currentState is UpdateCheckState.Downloading) {
                            UpdateCheckState.Downloading(
                                latestTag = current.latestTag,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                            )
                        } else {
                            currentState
                        }
                    }
                }
                var shouldInstall = false
                updateStateFlow.update { currentState ->
                    if (currentState is UpdateCheckState.Downloading) {
                        shouldInstall = result is UpdateCheckState.ReadyToInstall && !result.needsUnknownSourcePermission
                        result
                    } else {
                        currentState
                    }
                }
                if (shouldInstall && result is UpdateCheckState.ReadyToInstall) {
                    onReadyToLaunchInstaller(java.io.File(result.apkPath))
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                downloadJob = null
            }
        }
    }

    fun cancelInAppUpdateDownload() {
        downloadJob?.cancel()
        downloadJob = null
        updateStateFlow.value = lastAvailableUpdate ?: UpdateCheckState.Idle
        showUpdateDialogFlow.value = false
    }

    fun refreshInstallPermission() {
        val current = updateStateFlow.value
        if (current is UpdateCheckState.ReadyToInstall) {
            val canInstall = AppUpdateChecker.canInstallUnknownApps(appContext)
            if (current.needsUnknownSourcePermission != !canInstall) {
                updateStateFlow.value = current.copy(needsUnknownSourcePermission = !canInstall)
            }
        }
    }

    fun dismissUpdateDialog() {
        showUpdateDialogFlow.value = false
    }

    companion object {
        private const val AUTO_UPDATE_INTERVAL_MILLIS = 24L * 60L * 60L * 1000L
    }
}
