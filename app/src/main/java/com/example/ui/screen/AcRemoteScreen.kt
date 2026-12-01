package com.example.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.AcControlsCard
import com.example.ui.components.CommandStatusBanner
import com.example.ui.components.ControllerSettingsDialog
import com.example.ui.components.CustomOffTimerDialog
import com.example.ui.components.StatusHeaderBar
import com.example.ui.components.ThermostatCard
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldTintBg
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledBorder
import com.example.ui.theme.OledCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.AcRemoteUiState
import com.example.ui.viewmodel.AcRemoteViewModel

enum class AppNavDestination {
    HOME,
    LOGS
}

@Composable
fun AcRemoteScreen(
    viewModel: AcRemoteViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val view = LocalView.current

    var currentTab by rememberSaveable { mutableStateOf(AppNavDestination.HOME) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showCustomTimerDialog by remember { mutableStateOf(false) }
    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Foreground live sync service runs cleanly regardless of notification visibility choice
    }

    val requestNotificationPermissionIfNeeded: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(uiState.liveSyncEnabled) {
        if (uiState.liveSyncEnabled && !askedNotificationPermission) {
            askedNotificationPermission = true
            requestNotificationPermissionIfNeeded()
        }
    }

    // Pressing Back from Logs returns naturally to Home
    BackHandler(enabled = currentTab == AppNavDestination.LOGS) {
        currentTab = AppNavDestination.HOME
    }

    // Foreground-only polling: immediate refresh on ON_RESUME, pause on ON_PAUSE
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onAppResumed()
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppPaused()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onAppPaused()
        }
    }

    val onSelectTab: (AppNavDestination) -> Unit = { target ->
        if (target != currentTab) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            currentTab = target
            if (target == AppNavDestination.LOGS) {
                viewModel.onLogsTabOpened()
            }
        }
    }

    val openSettings: () -> Unit = {
        viewModel.resetConnectionTest()
        showSettingsDialog = true
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
    ) {
        val useNavRail = maxWidth >= 840.dp
        val isWideContent = maxWidth >= 720.dp

        Scaffold(
            containerColor = OledBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    CromaBottomNavBar(
                        currentTab = currentTab,
                        onSelectTab = onSelectTab
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OledBlack)
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    CromaNavRail(
                        currentTab = currentTab,
                        onSelectTab = onSelectTab
                    )
                    VerticalDivider(color = OledBorder, thickness = 1.dp)
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        AppNavDestination.HOME -> {
                            HomeRemoteContent(
                                uiState = uiState,
                                isWide = isWideContent,
                                viewModel = viewModel,
                                onOpenSettings = openSettings,
                                onOpenCustomTimer = { showCustomTimerDialog = true }
                            )
                        }

                        AppNavDestination.LOGS -> {
                            LogsScreen(
                                uiState = uiState,
                                isWide = isWideContent,
                                onSelectTab = viewModel::selectDiagnosticsTab,
                                onRefreshClick = {
                                    viewModel.onLogsTabOpened()
                                    viewModel.refreshNow()
                                },
                                onSettingsClick = openSettings
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsDialog) {
        ControllerSettingsDialog(
            currentBaseUrl = uiState.baseUrl,
            liveSyncEnabled = uiState.liveSyncEnabled,
            testState = uiState.connectionTestState,
            onToggleLiveSync = { enabled ->
                if (enabled) {
                    requestNotificationPermissionIfNeeded()
                }
                viewModel.setLiveSyncEnabled(enabled)
            },
            onTestConnection = viewModel::testConnection,
            onSave = { newUrl ->
                viewModel.saveBaseUrl(newUrl)
                showSettingsDialog = false
            },
            onDismiss = {
                viewModel.resetConnectionTest()
                showSettingsDialog = false
            }
        )
    }

    if (showCustomTimerDialog) {
        CustomOffTimerDialog(
            currentMinutes = uiState.status.timerOff,
            onConfirm = { mins ->
                viewModel.setOffTimer(mins)
                showCustomTimerDialog = false
            },
            onDismiss = { showCustomTimerDialog = false }
        )
    }
}

@Composable
private fun HomeRemoteContent(
    uiState: AcRemoteUiState,
    isWide: Boolean,
    viewModel: AcRemoteViewModel,
    onOpenSettings: () -> Unit,
    onOpenCustomTimer: () -> Unit
) {
    val horizontalPad = if (isWide) 24.dp else 14.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = horizontalPad, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 960.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StatusHeaderBar(
                status = uiState.status,
                isOnline = uiState.isOnline,
                hasSyncedOnce = uiState.hasSyncedOnce,
                onRefreshClick = { viewModel.refreshNow() },
                onSettingsClick = onOpenSettings
            )

            CommandStatusBanner(
                message = uiState.bannerMessage,
                severity = uiState.bannerSeverity
            )

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    ThermostatCard(
                        status = uiState.status,
                        onStepTemp = viewModel::changeTemp,
                        onSetPower = viewModel::setPower,
                        modifier = Modifier.width(320.dp)
                    )
                    AcControlsCard(
                        status = uiState.status,
                        isWideLayout = true,
                        onSelectMode = viewModel::setMode,
                        onSelectFan = viewModel::setFan,
                        onToggleTurbo = viewModel::toggleTurbo,
                        onToggleEco = viewModel::toggleEco,
                        onToggleSleep = viewModel::toggleSleep,
                        onToggleSwingV = viewModel::toggleSwingV,
                        onSelectConvertible = viewModel::selectConvertible,
                        onToggleSleepLock = viewModel::toggleSleepLock,
                        onTogglePanelDisplay = viewModel::togglePanelDisplay,
                        onSetOffTimer = viewModel::setOffTimer,
                        onOpenCustomTimerDialog = onOpenCustomTimer,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                ThermostatCard(
                    status = uiState.status,
                    onStepTemp = viewModel::changeTemp,
                    onSetPower = viewModel::setPower
                )
                AcControlsCard(
                    status = uiState.status,
                    isWideLayout = false,
                    onSelectMode = viewModel::setMode,
                    onSelectFan = viewModel::setFan,
                    onToggleTurbo = viewModel::toggleTurbo,
                    onToggleEco = viewModel::toggleEco,
                    onToggleSleep = viewModel::toggleSleep,
                    onToggleSwingV = viewModel::toggleSwingV,
                    onSelectConvertible = viewModel::selectConvertible,
                    onToggleSleepLock = viewModel::toggleSleepLock,
                    onTogglePanelDisplay = viewModel::togglePanelDisplay,
                    onSetOffTimer = viewModel::setOffTimer,
                    onOpenCustomTimerDialog = onOpenCustomTimer
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CromaBottomNavBar(
    currentTab: AppNavDestination,
    onSelectTab: (AppNavDestination) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = OledBorder, thickness = 1.dp)
        NavigationBar(
            containerColor = OledCard,
            contentColor = TextPrimary,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars
        ) {
            NavigationBarItem(
                selected = currentTab == AppNavDestination.HOME,
                onClick = { onSelectTab(AppNavDestination.HOME) },
                icon = {
                    Icon(
                        imageVector = if (currentTab == AppNavDestination.HOME) {
                            Icons.Rounded.Home
                        } else {
                            Icons.Outlined.Home
                        },
                        contentDescription = stringResource(R.string.nav_home)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_home),
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = EmeraldActive,
                    selectedTextColor = TextPrimary,
                    indicatorColor = EmeraldTintBg,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted
                ),
                modifier = Modifier.testTag("nav_item_home")
            )
            NavigationBarItem(
                selected = currentTab == AppNavDestination.LOGS,
                onClick = { onSelectTab(AppNavDestination.LOGS) },
                icon = {
                    Icon(
                        imageVector = if (currentTab == AppNavDestination.LOGS) {
                            Icons.Rounded.Terminal
                        } else {
                            Icons.Outlined.Terminal
                        },
                        contentDescription = stringResource(R.string.nav_logs)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.nav_logs),
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = EmeraldActive,
                    selectedTextColor = TextPrimary,
                    indicatorColor = EmeraldTintBg,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted
                ),
                modifier = Modifier.testTag("nav_item_logs")
            )
        }
    }
}

@Composable
private fun CromaNavRail(
    currentTab: AppNavDestination,
    onSelectTab: (AppNavDestination) -> Unit
) {
    NavigationRail(
        containerColor = OledCard,
        contentColor = TextPrimary
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        NavigationRailItem(
            selected = currentTab == AppNavDestination.HOME,
            onClick = { onSelectTab(AppNavDestination.HOME) },
            icon = {
                Icon(
                    imageVector = if (currentTab == AppNavDestination.HOME) {
                        Icons.Rounded.Home
                    } else {
                        Icons.Outlined.Home
                    },
                    contentDescription = stringResource(R.string.nav_home)
                )
            },
            label = { Text(stringResource(R.string.nav_home)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = EmeraldActive,
                selectedTextColor = TextPrimary,
                indicatorColor = EmeraldTintBg,
                unselectedIconColor = TextMuted,
                unselectedTextColor = TextMuted
            ),
            modifier = Modifier.testTag("nav_rail_home")
        )
        Spacer(modifier = Modifier.height(8.dp))
        NavigationRailItem(
            selected = currentTab == AppNavDestination.LOGS,
            onClick = { onSelectTab(AppNavDestination.LOGS) },
            icon = {
                Icon(
                    imageVector = if (currentTab == AppNavDestination.LOGS) {
                        Icons.Rounded.Terminal
                    } else {
                        Icons.Outlined.Terminal
                    },
                    contentDescription = stringResource(R.string.nav_logs)
                )
            },
            label = { Text(stringResource(R.string.nav_logs)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = EmeraldActive,
                selectedTextColor = TextPrimary,
                indicatorColor = EmeraldTintBg,
                unselectedIconColor = TextMuted,
                unselectedTextColor = TextMuted
            ),
            modifier = Modifier.testTag("nav_rail_logs")
        )
    }
}
