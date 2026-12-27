package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import java.io.File
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ReminderSlot
import com.example.ui.ReminderViewModel
import com.example.ui.components.AmbientLiquidBackground
import com.example.ui.components.EditSlotSheet
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class AppDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(
        route = "home",
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    HISTORY(
        route = "history",
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContext = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            ReminderNotificationHelper.ensureChannel(appContext)
            ReminderScheduler.scheduleAllEnabled(appContext)
        }

        setContent {
            val viewModel: ReminderViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            MyApplicationTheme(themeStyle = uiState.preferences.themeStyle) {
                RitmoApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun RitmoApp(
    viewModel: ReminderViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var askedInitialPermission by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = currentDestination != AppDestination.HOME) {
        currentDestination = AppDestination.HOME
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionUpdated(granted)
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val alreadyGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (alreadyGranted) {
                viewModel.onPermissionUpdated(true)
            } else {
                val activity = context as? ComponentActivity
                val shouldShowRationale = activity != null &&
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
                if (askedInitialPermission && !shouldShowRationale) {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    runCatching { context.startActivity(intent) }
                } else {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            runCatching { context.startActivity(intent) }
        } else {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:${context.packageName}".toUri()
            }
            runCatching { context.startActivity(intent) }
        }
    }

    val openExactAlarmSettings: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = "package:${context.packageName}".toUri()
            }
            runCatching { context.startActivity(intent) }
                .onFailure {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = "package:${context.packageName}".toUri()
                            },
                        )
                    }
                }
        } else {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:${context.packageName}".toUri()
            }
            runCatching { context.startActivity(intent) }
        }
    }

    val openBatterySettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        runCatching { context.startActivity(intent) }
    }

    val openChannelSettings: () -> Unit = {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, ReminderNotificationHelper.CHANNEL_ID)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:${context.packageName}".toUri()
            }
        }
        runCatching { context.startActivity(intent) }
    }

    val openExternalUrl: (String) -> Unit = { url ->
        AppUpdateChecker.sanitizeHttpsUrl(url)?.let { safeUrl ->
            val intent = Intent(Intent.ACTION_VIEW, safeUrl.toUri())
            runCatching { context.startActivity(intent) }
        }
    }

    val openUnknownSourcesSettings: () -> Unit = {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = "package:${context.packageName}".toUri()
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:${context.packageName}".toUri()
            }
        }
        runCatching { context.startActivity(intent) }
    }

    LaunchedEffect(Unit) {
        if (!askedInitialPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedInitialPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.checkForAppUpdatesIfDue()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemHealth()
                viewModel.refreshInstallPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val testSnackbarMsg = stringResource(R.string.home_test_scheduled_snackbar)
    val rescheduledSnackbarMsg = stringResource(R.string.home_rescheduled_snackbar)
    val savedSnackbarMsg = stringResource(R.string.edit_saved_snackbar)
    val workerSnackbarMsg = stringResource(R.string.settings_worker_enqueued_snackbar)
    val resetSnackbarMsg = stringResource(R.string.settings_reset_snackbar)
    val pauseEnabledSnackbarMsg = stringResource(R.string.home_pause_enabled_snackbar)
    val pauseResumedSnackbarMsg = stringResource(R.string.home_pause_resumed_snackbar)
    val exportCsvSnackbar = stringResource(R.string.history_export_snackbar)
    val exportCsvErrorSnackbar = stringResource(R.string.history_export_error_snackbar)
    val exportCsvChooserTitle = stringResource(R.string.history_export_chooser_title)
    val missingApkSnackbar = stringResource(R.string.updates_ready_missing_apk)
    val installErrorSnackbar = stringResource(R.string.updates_install_error)
    val socialXUrl = stringResource(R.string.settings_social_x_url)

    val showSnackbar: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    val safeLaunchApkInstaller: (File) -> Unit = { apkFile ->
        if (!apkFile.exists()) {
            viewModel.dismissUpdateDialog()
            showSnackbar(missingApkSnackbar)
            viewModel.checkForAppUpdates(openDialogOnResult = false)
        } else if (AppUpdateChecker.canInstallUnknownApps(context)) {
            val result = runCatching {
                context.startActivity(AppUpdateChecker.buildInstallApkIntent(context, apkFile))
            }
            if (result.isFailure) {
                showSnackbar(installErrorSnackbar)
            }
        } else {
            viewModel.refreshInstallPermission()
        }
    }

    val exportHistory: () -> Unit = {
        coroutineScope.launch {
            val result = runCatching {
                val file = viewModel.exportHistoryPdf()
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, exportCsvChooserTitle)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, exportCsvChooserTitle))
            }
            showSnackbar(if (result.isSuccess) exportCsvSnackbar else exportCsvErrorSnackbar)
        }
    }

    AmbientLiquidBackground {
        val isDark = isSystemInDarkTheme()
        val navShape = RoundedCornerShape(32.dp)
        val railShape = RoundedCornerShape(28.dp)
        val navFillAlpha = if (isDark) 0.34f else 0.42f

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            LiquidGlassSurface(
                                shape = navShape,
                                fillAlpha = navFillAlpha,
                                borderWidth = 1.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets(0, 0, 0, 0),
                                ) {
                                    AppDestination.entries.forEach { destination ->
                                        val selected = currentDestination == destination
                                        val hasUpdateDot = destination == AppDestination.SETTINGS &&
                                            uiState.updateState is UpdateCheckState.UpdateAvailable
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentDestination = destination },
                                            icon = {
                                                BadgedBox(
                                                    badge = {
                                                        if (hasUpdateDot) {
                                                            Badge(containerColor = MaterialTheme.colorScheme.tertiary)
                                                        }
                                                    },
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                                        contentDescription = stringResource(destination.labelRes),
                                                    )
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(destination.labelRes),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.48f else 0.60f),
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            ),
                                            modifier = Modifier.testTag("nav_${destination.route}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        Box(
                            modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp),
                        ) {
                            LiquidGlassSurface(
                                shape = railShape,
                                fillAlpha = navFillAlpha,
                                borderWidth = 1.dp,
                                shadowElevation = 0.dp,
                            ) {
                                NavigationRail(
                                    containerColor = Color.Transparent,
                                    windowInsets = WindowInsets(0, 0, 0, 0),
                                    modifier = Modifier.widthIn(min = 108.dp),
                                ) {
                                    AppDestination.entries.forEach { destination ->
                                        val selected = currentDestination == destination
                                        val hasUpdateDot = destination == AppDestination.SETTINGS &&
                                            uiState.updateState is UpdateCheckState.UpdateAvailable
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentDestination = destination },
                                            icon = {
                                                BadgedBox(
                                                    badge = {
                                                        if (hasUpdateDot) {
                                                            Badge(containerColor = MaterialTheme.colorScheme.tertiary)
                                                        }
                                                    },
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                                        contentDescription = stringResource(destination.labelRes),
                                                    )
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(destination.labelRes),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            colors = NavigationRailItemDefaults.colors(
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.48f else 0.60f),
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            ),
                                            modifier = Modifier.testTag("rail_${destination.route}"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (currentDestination) {
                        AppDestination.HOME -> HomeScreen(
                            state = uiState,
                            onToggleSlot = viewModel::toggleSlot,
                            onEditSlot = viewModel::openEditSlot,
                            onToggleTodayCompleted = viewModel::toggleTodaySlotCompleted,
                            onResumeFromPause = {
                                viewModel.resumeFromPause()
                                showSnackbar(pauseResumedSnackbarMsg)
                            },
                            onRequestNotifications = requestNotifications,
                            onOpenExactAlarmSettings = openExactAlarmSettings,
                        )

                        AppDestination.HISTORY -> HistoryScreen(
                            state = uiState,
                            onSelectFilter = viewModel::setFilter,
                            onToggleCompleted = viewModel::toggleLogCompleted,
                            onClearHistory = viewModel::clearHistory,
                            onExportCsv = exportHistory,
                            onSendFirstTest = {
                                viewModel.sendTestNotification(ReminderSlot.MORNING)
                                showSnackbar(testSnackbarMsg)
                            },
                        )

                        AppDestination.SETTINGS -> SettingsScreen(
                            state = uiState,
                            onRequestNotifications = requestNotifications,
                            onOpenExactAlarmSettings = openExactAlarmSettings,
                            onOpenBatterySettings = openBatterySettings,
                            onOpenChannelSettings = openChannelSettings,
                            onToggleAlternating = viewModel::toggleAlternating,
                            onToggleFollowUp = viewModel::toggleFollowUp,
                            onSelectFollowUpDelay = viewModel::setFollowUpDelayMinutes,
                            onPauseDays = { days ->
                                viewModel.pauseForDays(days)
                                showSnackbar(pauseEnabledSnackbarMsg)
                            },
                            onResumeFromPause = {
                                viewModel.resumeFromPause()
                                showSnackbar(pauseResumedSnackbarMsg)
                            },
                            onSelectThemeStyle = viewModel::setThemeStyle,
                            onSendTest = { slot ->
                                viewModel.sendTestNotification(slot)
                                showSnackbar(testSnackbarMsg)
                            },
                            onRescheduleAll = {
                                viewModel.rescheduleAll()
                                showSnackbar(rescheduledSnackbarMsg)
                            },
                            onRunWatchdogNow = {
                                viewModel.runWatchdogNow()
                                showSnackbar(workerSnackbarMsg)
                            },
                            onResetDefaults = {
                                viewModel.resetDefaults()
                                showSnackbar(resetSnackbarMsg)
                            },
                            onCheckForUpdates = { viewModel.checkForAppUpdates(openDialogOnResult = true) },
                            onOpenSocialX = { openExternalUrl(socialXUrl) },
                        )
                    }
                    }
                }
            }
        }
    }

    uiState.editingSlot?.let { slotConfig ->
        EditSlotSheet(
            config = slotConfig,
            alternatingEnabled = uiState.preferences.alternatingEnabled,
            onDismiss = viewModel::dismissEditSlot,
            onSave = { hour, minute, title, messageA, messageB, daysOfWeek ->
                viewModel.saveSlot(slotConfig.slot, hour, minute, title, messageA, messageB, daysOfWeek)
                showSnackbar(savedSnackbarMsg)
            },
        )
    }

    if (uiState.showUpdateDialog) {
        UpdateCheckDialog(
            state = uiState.updateState,
            onDismiss = viewModel::dismissUpdateDialog,
            onOpenUrl = openExternalUrl,
            onStartDownload = {
                viewModel.startInAppUpdateDownload(onReadyToLaunchInstaller = safeLaunchApkInstaller)
            },
            onCancelDownload = viewModel::cancelInAppUpdateDownload,
            onOpenInstallPermission = openUnknownSourcesSettings,
            onInstallApk = safeLaunchApkInstaller,
            onRetry = { viewModel.checkForAppUpdates(openDialogOnResult = true) },
        )
    }
}

@Composable
private fun UpdateCheckDialog(
    state: UpdateCheckState,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onInstallApk: (File) -> Unit,
    onRetry: () -> Unit,
) {
    val dialogContainer = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    when (state) {
        is UpdateCheckState.UpdateAvailable -> {
            val sizeText = AppUpdateChecker.formatApkSizeMb(state.apkSizeBytes)
            val hasDirectApk = state.downloadUrl.contains(".apk", ignoreCase = true)
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = dialogContainer,
                shape = RoundedCornerShape(26.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                title = { Text(stringResource(R.string.updates_dialog_title_available)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(
                                R.string.updates_dialog_available_body,
                                state.latestTag,
                                state.currentVersion,
                            ),
                        )
                        if (sizeText != null) {
                            Text(
                                text = stringResource(R.string.updates_apk_size_format, sizeText),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.releaseNotes.isNotBlank()) {
                            Text(
                                text = state.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (hasDirectApk) {
                                onStartDownload()
                            } else {
                                onDismiss()
                                onOpenUrl(state.downloadUrl)
                            }
                        },
                        modifier = Modifier.testTag("update_download_button"),
                    ) {
                        Text(
                            stringResource(
                                if (hasDirectApk) {
                                    R.string.updates_dialog_download_btn
                                } else {
                                    R.string.updates_dialog_open_page_action
                                },
                            ),
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.updates_dialog_close_btn))
                    }
                },
            )
        }

        is UpdateCheckState.Downloading -> {
            val hasKnownTotal = state.totalBytes > 0L
            val fraction = if (hasKnownTotal) {
                (state.downloadedBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val downloadedText = AppUpdateChecker.formatApkSizeMb(state.downloadedBytes) ?: "0,0 MB"
            AlertDialog(
                onDismissRequest = onCancelDownload,
                containerColor = dialogContainer,
                shape = RoundedCornerShape(26.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                title = { Text(stringResource(R.string.updates_dialog_downloading_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (hasKnownTotal) {
                                stringResource(
                                    R.string.updates_dialog_downloading_progress,
                                    downloadedText,
                                    (fraction * 100).toInt(),
                                )
                            } else {
                                stringResource(R.string.updates_dialog_downloading_indeterminate)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (hasKnownTotal) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.testTag("update_cancel_download_button"),
                    ) {
                        Text(stringResource(R.string.updates_dialog_cancel_btn))
                    }
                },
            )
        }

        is UpdateCheckState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = dialogContainer,
                shape = RoundedCornerShape(26.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                },
                title = { Text(stringResource(R.string.updates_dialog_ready_title)) },
                text = {
                    Text(
                        text = stringResource(
                            if (state.needsUnknownSourcePermission) {
                                R.string.updates_dialog_permission_body
                            } else {
                                R.string.updates_dialog_ready_body
                            },
                            state.latestTag,
                        ),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (state.needsUnknownSourcePermission) {
                                onOpenInstallPermission()
                            } else {
                                onInstallApk(File(state.apkPath))
                            }
                        },
                        modifier = Modifier.testTag("update_install_now_button"),
                    ) {
                        Text(
                            stringResource(
                                if (state.needsUnknownSourcePermission) {
                                    R.string.updates_dialog_grant_permission_btn
                                } else {
                                    R.string.updates_dialog_install_now_btn
                                },
                            ),
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.updates_dialog_close_btn))
                    }
                },
            )
        }

        is UpdateCheckState.UpToDate -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = dialogContainer,
                shape = RoundedCornerShape(26.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                },
                title = { Text(stringResource(R.string.updates_dialog_title_uptodate)) },
                text = {
                    Text(
                        text = stringResource(
                            R.string.updates_dialog_uptodate_body,
                            state.currentVersion,
                            state.latestTag,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.updates_dialog_close_btn))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenUrl(state.releasePageUrl)
                        },
                    ) {
                        Text(stringResource(R.string.updates_dialog_open_page_btn))
                    }
                },
            )
        }

        is UpdateCheckState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = dialogContainer,
                shape = RoundedCornerShape(26.dp),
                title = { Text(stringResource(R.string.updates_dialog_title_error)) },
                text = { Text(state.message) },
                confirmButton = {
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.updates_status_error))
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.updates_dialog_close_btn))
                    }
                },
            )
        }

        else -> Unit
    }
}
