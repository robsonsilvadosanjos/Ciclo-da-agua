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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ReminderSlot
import com.example.ui.ReminderViewModel
import com.example.ui.components.AmbientLiquidBackground
import com.example.ui.components.EditSlotSheet
import com.example.ui.components.liquidGlassBorder
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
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
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
    ),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderNotificationHelper.ensureChannel(this)
        ReminderScheduler.scheduleAllEnabled(this)

        setContent {
            MyApplicationTheme {
                RitmoApp()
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
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemHealth()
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

    val showSnackbar: (String) -> Unit = { message ->
        coroutineScope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    AmbientLiquidBackground {
        val isDark = isSystemInDarkTheme()
        val navShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        val railShape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp)
        val glassNavTint = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.72f else 0.80f)
        val glassSheen = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.10f else 0.42f),
                Color.White.copy(alpha = if (isDark) 0.02f else 0.08f),
            ),
        )
        val navBorder: BorderStroke = liquidGlassBorder(isDark = isDark, width = 1.dp)

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        Surface(
                            shape = navShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(navShape)
                                .background(glassNavTint, navShape)
                                .background(glassSheen, navShape)
                                .border(navBorder, navShape),
                        ) {
                            NavigationBar(
                                containerColor = Color.Transparent,
                                tonalElevation = 0.dp,
                            ) {
                                AppDestination.entries.forEach { destination ->
                                    val selected = currentDestination == destination
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentDestination = destination },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                                contentDescription = stringResource(destination.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(destination.labelRes)) },
                                        colors = NavigationBarItemDefaults.colors(
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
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
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        Surface(
                            shape = railShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .clip(railShape)
                                .background(glassNavTint, railShape)
                                .background(glassSheen, railShape)
                                .border(navBorder, railShape),
                        ) {
                            NavigationRail(
                                containerColor = Color.Transparent,
                            ) {
                                AppDestination.entries.forEach { destination ->
                                    val selected = currentDestination == destination
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentDestination = destination },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                                contentDescription = stringResource(destination.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(destination.labelRes)) },
                                        colors = NavigationRailItemDefaults.colors(
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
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

                Box(modifier = Modifier.fillMaxSize()) {
                    when (currentDestination) {
                        AppDestination.HOME -> HomeScreen(
                            state = uiState,
                            onToggleSlot = viewModel::toggleSlot,
                            onEditSlot = viewModel::openEditSlot,
                            onSendTest = { slot ->
                                viewModel.sendTestNotification(slot)
                                showSnackbar(testSnackbarMsg)
                            },
                            onRequestNotifications = requestNotifications,
                            onOpenExactAlarmSettings = openExactAlarmSettings,
                        )

                        AppDestination.HISTORY -> HistoryScreen(
                            state = uiState,
                            onSelectFilter = viewModel::setFilter,
                            onToggleCompleted = viewModel::toggleLogCompleted,
                            onClearHistory = viewModel::clearHistory,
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
            onSave = { minute, title, messageA, messageB ->
                viewModel.saveSlot(slotConfig.slot, minute, title, messageA, messageB)
                showSnackbar(savedSnackbarMsg)
            },
        )
    }
}
