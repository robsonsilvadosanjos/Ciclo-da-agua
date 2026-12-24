package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppUpdateChecker
import com.example.ReminderScheduler
import com.example.UpdateCheckState
import com.example.data.ReminderDatabase
import com.example.data.ReminderLogEntity
import com.example.data.ReminderPreferences
import com.example.model.HistoryFilter
import com.example.model.NextReminderInfo
import com.example.model.ReminderPreferencesState
import com.example.model.ReminderSlot
import com.example.model.SlotConfig
import com.example.model.SystemHealthState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReminderUiState(
    val preferences: ReminderPreferencesState,
    val health: SystemHealthState,
    val logs: List<ReminderLogEntity>,
    val filter: HistoryFilter,
    val nowMillis: Long,
    val nextReminder: NextReminderInfo?,
    val morningPreview: Pair<String, Boolean>,
    val eveningPreview: Pair<String, Boolean>,
    val editingSlot: SlotConfig? = null,
    val updateState: UpdateCheckState = UpdateCheckState.Idle,
    val showUpdateDialog: Boolean = false,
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

    private val logsFlow = dao.observeAll()

    val uiState: StateFlow<ReminderUiState> = combine(
        preferencesFlow,
        healthFlow,
        logsFlow,
        filterFlow,
        combine(
            nowFlow,
            editingSlotFlow,
            combine(updateStateFlow, showUpdateDialogFlow) { update, showDialog -> update to showDialog },
        ) { now, editing, updatePair -> Triple(now, editing, updatePair) },
    ) { prefState, healthState, logs, filter, (now, editing, updatePair) ->
        ReminderUiState(
            preferences = prefState,
            health = healthState,
            logs = logs,
            filter = filter,
            nowMillis = now,
            nextReminder = ReminderScheduler.findNextReminder(appContext, prefState, now),
            morningPreview = computePreview(prefState, ReminderSlot.MORNING, now),
            eveningPreview = computePreview(prefState, ReminderSlot.EVENING, now),
            editingSlot = editing,
            updateState = updatePair.first,
            showUpdateDialog = updatePair.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = buildInitialState(),
    )

    init {
        refreshSystemHealth()
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                nowFlow.value = System.currentTimeMillis()
                preferencesFlow.value = prefs.load()
            }
        }
    }

    private fun buildInitialState(): ReminderUiState {
        val prefState = preferencesFlow.value
        val now = nowFlow.value
        return ReminderUiState(
            preferences = prefState,
            health = healthFlow.value,
            logs = emptyList(),
            filter = HistoryFilter.ALL,
            nowMillis = now,
            nextReminder = ReminderScheduler.findNextReminder(appContext, prefState, now),
            morningPreview = computePreview(prefState, ReminderSlot.MORNING, now),
            eveningPreview = computePreview(prefState, ReminderSlot.EVENING, now),
        )
    }

    private fun computePreview(
        state: ReminderPreferencesState,
        slot: ReminderSlot,
        nowMillis: Long,
    ): Pair<String, Boolean> {
        val config = state.configFor(slot)
        val nextTrigger = ReminderScheduler.calculateNextTriggerMillis(
            hour = config.hour,
            minute = config.minute,
            nowMillis = nowMillis,
        )
        return prefs.resolveMessage(config, state.alternatingEnabled, nextTrigger)
    }

    fun refreshSystemHealth() {
        viewModelScope.launch(Dispatchers.IO) {
            val health = ReminderScheduler.inspectSystemHealth(appContext)
            healthFlow.value = health
            preferencesFlow.value = prefs.load()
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
        prefs.setSlotEnabled(slot, enabled)
        val updated = prefs.load()
        preferencesFlow.value = updated
        if (enabled) {
            ReminderScheduler.scheduleSlotAlarm(
                context = appContext,
                config = updated.configFor(slot),
                alternatingEnabled = updated.alternatingEnabled,
            )
        } else {
            ReminderScheduler.cancelSlotAlarm(appContext, slot)
        }
        nowFlow.value = System.currentTimeMillis()
        refreshSystemHealth()
    }

    fun openEditSlot(slot: ReminderSlot) {
        editingSlotFlow.value = preferencesFlow.value.configFor(slot)
    }

    fun dismissEditSlot() {
        editingSlotFlow.value = null
    }

    fun saveSlot(
        slot: ReminderSlot,
        minute: Int,
        title: String,
        messageA: String,
        messageB: String,
    ) {
        prefs.updateSlotConfig(slot, minute, title, messageA, messageB)
        val updated = prefs.load()
        preferencesFlow.value = updated
        if (updated.configFor(slot).enabled) {
            ReminderScheduler.scheduleSlotAlarm(
                context = appContext,
                config = updated.configFor(slot),
                alternatingEnabled = updated.alternatingEnabled,
            )
        }
        editingSlotFlow.value = null
        nowFlow.value = System.currentTimeMillis()
    }

    fun toggleAlternating(enabled: Boolean) {
        prefs.setAlternatingEnabled(enabled)
        val updated = prefs.load()
        preferencesFlow.value = updated
        ReminderScheduler.scheduleAllEnabled(appContext)
    }

    fun rescheduleAll() {
        ReminderScheduler.scheduleAllEnabled(appContext)
        preferencesFlow.value = prefs.load()
        nowFlow.value = System.currentTimeMillis()
        refreshSystemHealth()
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
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteAll()
        }
    }

    fun resetDefaults() {
        prefs.resetDefaults()
        val updated = prefs.load()
        preferencesFlow.value = updated
        ReminderScheduler.scheduleAllEnabled(appContext)
        nowFlow.value = System.currentTimeMillis()
        refreshSystemHealth()
    }

    fun checkForAppUpdates(openDialogOnResult: Boolean = true) {
        val current = updateStateFlow.value
        if (current is UpdateCheckState.Checking || current is UpdateCheckState.Downloading) {
            if (openDialogOnResult) showUpdateDialogFlow.value = true
            return
        }
        if (current is UpdateCheckState.ReadyToInstall && java.io.File(current.apkPath).exists()) {
            refreshInstallPermission()
            if (openDialogOnResult) showUpdateDialogFlow.value = true
            return
        }
        viewModelScope.launch {
            updateStateFlow.value = UpdateCheckState.Checking
            val result = AppUpdateChecker.checkLatestRelease()
            updateStateFlow.value = result
            if (openDialogOnResult) {
                showUpdateDialogFlow.value = true
            }
        }
    }

    fun startInAppUpdateDownload(onReadyToLaunchInstaller: (java.io.File) -> Unit) {
        val current = updateStateFlow.value as? UpdateCheckState.UpdateAvailable ?: return
        showUpdateDialogFlow.value = true
        viewModelScope.launch {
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
            ) { downloaded, total ->
                updateStateFlow.value = UpdateCheckState.Downloading(
                    latestTag = current.latestTag,
                    downloadedBytes = downloaded,
                    totalBytes = total,
                )
            }
            updateStateFlow.value = result
            if (result is UpdateCheckState.ReadyToInstall && !result.needsUnknownSourcePermission) {
                onReadyToLaunchInstaller(java.io.File(result.apkPath))
            }
        }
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
}
