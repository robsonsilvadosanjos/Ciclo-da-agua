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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import java.io.File
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.HistoryPdfExporter
import com.example.model.ReminderSlot
import com.example.ui.ReminderViewModel
import com.example.ui.components.AmbientLiquidBackground
import com.example.ui.components.EditSlotSheet
import com.example.ui.components.LiquidGlass26Surface
import com.example.ui.components.LiquidGlassBackdropState
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LocalGlassContentBackdrop
import com.example.ui.components.LocalLiquidGlass26Enabled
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
    var isExportingPdf by remember { mutableStateOf(false) }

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

    val openTtsSettings: () -> Unit = {
        val intent = Intent("com.android.settings.TTS_SETTINGS")
        runCatching { context.startActivity(intent) }
            .onFailure {
                runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }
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
    val exportPdfSnackbar = stringResource(R.string.history_export_snackbar)
    val exportPdfErrorSnackbar = stringResource(R.string.history_export_error_snackbar)
    val exportPdfChooserTitle = stringResource(R.string.history_export_chooser_title)
    val missingApkSnackbar = stringResource(R.string.updates_ready_missing_apk)
    val installErrorSnackbar = stringResource(R.string.updates_install_error)
    val voiceUnavailableSnackbar = stringResource(R.string.settings_voice_preview_unavailable)
    val voiceMissingLangSnackbar = stringResource(R.string.settings_voice_preview_missing_lang)
    val voiceOpenTtsAction = stringResource(R.string.settings_voice_preview_open_tts_action)
    val socialXUrl = stringResource(R.string.settings_social_x_url)

    val showSnackbar: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    val showVoiceErrorSnackbar: (VoiceAlertSpeaker.VoiceSpeakResult) -> Unit = { result ->
        coroutineScope.launch {
            val message = when (result) {
                is VoiceAlertSpeaker.VoiceSpeakResult.MissingLanguage -> voiceMissingLangSnackbar
                else -> voiceUnavailableSnackbar
            }
            val actionResult = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = voiceOpenTtsAction,
                duration = SnackbarDuration.Long,
            )
            if (actionResult == SnackbarResult.ActionPerformed) {
                openTtsSettings()
            }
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

    val exportHistoryPdf: () -> Unit = {
        if (!isExportingPdf) {
            isExportingPdf = true
            coroutineScope.launch {
                try {
                    val result = runCatching {
                        val file = viewModel.exportHistoryPdf()
                        val chooserIntent = HistoryPdfExporter.buildSharePdfIntent(
                            context = context,
                            pdfFile = file,
                            chooserTitle = exportPdfChooserTitle,
                        )
                        context.startActivity(chooserIntent)
                    }
                    showSnackbar(if (result.isSuccess) exportPdfSnackbar else exportPdfErrorSnackbar)
                } finally {
                    isExportingPdf = false
                }
            }
        }
    }

    CompositionLocalProvider(LocalLiquidGlass26Enabled provides true) {
        val contentLayer = rememberGraphicsLayer()
        val contentBackdrop = remember(contentLayer) { LiquidGlassBackdropState(contentLayer) }

        CompositionLocalProvider(LocalGlassContentBackdrop provides contentBackdrop) {
            val isDark = isSystemInDarkTheme()
            val navShape = RoundedCornerShape(32.dp)
            val railShape = RoundedCornerShape(28.dp)
            val layoutDirection = LocalLayoutDirection.current

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    containerColor = Color.Transparent,
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            val snackbarBg = if (isDark) {
                                Color(0xE6222933)
                            } else {
                                Color(0xEEFFFFFF)
                            }
                            val snackbarInk = if (isDark) {
                                Color(0xFFF3F6FA)
                            } else {
                                Color(0xFF1A202C)
                            }
                            val snackbarBorder = if (isDark) {
                                Color.White.copy(alpha = 0.16f)
                            } else {
                                Color.Black.copy(alpha = 0.08f)
                            }
                            Snackbar(
                                snackbarData = data,
                                shape = RoundedCornerShape(20.dp),
                                containerColor = snackbarBg,
                                contentColor = snackbarInk,
                                actionColor = MaterialTheme.colorScheme.primary,
                                dismissActionContentColor = snackbarInk.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .border(0.75.dp, snackbarBorder, RoundedCornerShape(20.dp)),
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                LiquidGlass26Surface(
                                    shape = navShape,
                                    fillAlpha = if (isDark) 0.56f else 0.64f,
                                    borderWidth = 0.75.dp,
                                    shadowElevation = 12.dp,
                                    preferContentBackdrop = true,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    LiquidGlass26NavigationDock(
                                        currentDestination = currentDestination,
                                        hasUpdateDot = uiState.updateState is UpdateCheckState.UpdateAvailable,
                                        onSelectDestination = { currentDestination = it },
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInWindow()
                                if (pos != contentBackdrop.originInWindow) {
                                    contentBackdrop.originInWindow = pos
                                }
                            }
                            .drawWithCache {
                                onDrawWithContent {
                                    contentLayer.record {
                                        this@onDrawWithContent.drawContent()
                                    }
                                    drawLayer(contentLayer)
                                }
                            },
                    ) {
                        AmbientLiquidBackground {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(
                                        start = innerPadding.calculateStartPadding(layoutDirection),
                                        top = innerPadding.calculateTopPadding(),
                                        end = innerPadding.calculateEndPadding(layoutDirection),
                                    ),
                            ) {
                                if (useRail) {
                                    Box(
                                        modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp),
                                    ) {
                                        LiquidGlassSurface(
                                            shape = railShape,
                                            borderWidth = 0.75.dp,
                                            shadowElevation = 10.dp,
                                            preferContentBackdrop = false,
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
                                            onExportPdf = exportHistoryPdf,
                                            isExportingPdf = isExportingPdf,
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
                                            onToggleVoiceAlert = viewModel::toggleVoiceAlert,
                                            onPreviewVoice = { slot ->
                                                viewModel.previewVoiceAlert(
                                                    slot = slot,
                                                    onFailure = showVoiceErrorSnackbar,
                                                )
                                            },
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

@Composable
private fun LiquidGlass26NavigationDock(
    currentDestination: AppDestination,
    hasUpdateDot: Boolean,
    onSelectDestination: (AppDestination) -> Unit,
) {
    val contentInk = LocalContentColor.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val isDark = isSystemInDarkTheme()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppDestination.entries.forEach { destination ->
            val selected = currentDestination == destination
            val showDot = destination == AppDestination.SETTINGS && hasUpdateDot
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (isPressed) 0.94f else if (selected) 1.02f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 460f),
                label = "dock_item_scale_${destination.route}",
            )
            val glowAlpha by animateFloatAsState(
                targetValue = if (isPressed) 1f else 0f,
                animationSpec = tween(durationMillis = if (isPressed) 85 else 250),
                label = "dock_item_glow_${destination.route}",
            )

            val capsuleShape = RoundedCornerShape(24.dp)
            val activeCapsuleBg = if (selected) {
                if (isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.065f)
            } else {
                Color.Transparent
            }
            val activeBorderColor = if (selected) {
                if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.05f)
            } else {
                Color.Transparent
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(capsuleShape)
                    .background(activeCapsuleBg, capsuleShape)
                    .border(
                        width = if (selected) 0.65.dp else 0.dp,
                        color = activeBorderColor,
                        shape = capsuleShape,
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = { onSelectDestination(destination) },
                    )
                    .drawWithCache {
                        onDrawBehind {
                            if (glowAlpha > 0.01f) {
                                val feedbackColor = if (isDark) Color.White else Color.Black
                                drawRect(feedbackColor.copy(alpha = glowAlpha * 0.07f))
                            }
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .testTag("nav_${destination.route}"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    BadgedBox(
                        badge = {
                            if (showDot) {
                                Badge(containerColor = MaterialTheme.colorScheme.tertiary)
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = stringResource(destination.labelRes),
                            tint = if (selected) primaryColor else contentInk.copy(alpha = 0.72f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Text(
                        text = stringResource(destination.labelRes),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.1.sp,
                        ),
                        color = if (selected) contentInk else contentInk.copy(alpha = 0.72f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
