package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.ThemeMode
import com.example.data.notifications.NotificationHelper
import com.example.ui.MainViewModel
import com.example.ui.components.EmeraldAuroraBackground
import com.example.ui.components.MyHomeBottomNavBar
import com.example.ui.components.TopTab
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.BatteryScreen
import com.example.ui.screens.ChargeParamsScreen
import com.example.ui.screens.DeviceSyncScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.EnergyScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsSettingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.MyHomeTheme
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val ENERGY = "energy"
    const val BATTERY = "battery"
    const val SETTINGS = "settings"
    const val SYNC = "sync_dtu"
    const val ALERTS = "alerts"
    const val DEVICES = "devices"
    const val HISTORY = "history"
    const val STATISTICS = "statistics"
    const val NOTIFICATIONS = "notifications"
    const val CHARGE_PARAMS = "charge_params"
    const val ABOUT = "about"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannels(this)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val isDark = when (uiState.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            MyHomeTheme(themeMode = uiState.themeMode) {
                MyHomeAppRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun MyHomeAppRoot(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route ?: Routes.HOME

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = msg,
            withDismissAction = true,
            duration = SnackbarDuration.Short
        )
        viewModel.clearToast()
    }

    fun navigateTop(tab: TopTab) {
        if (tab == TopTab.HOME) {
            val popped = navController.popBackStack(Routes.HOME, inclusive = false)
            if (!popped) {
                navController.navigate(Routes.HOME) {
                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                    launchSingleTop = true
                }
            }
        } else {
            navController.navigate(tab.route) {
                popUpTo(Routes.HOME) { saveState = false }
                launchSingleTop = true
            }
        }
    }

    fun navigateFromDrawer(route: String) {
        scope.launch {
            drawerState.close()
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    val selectedTab = when (currentRoute) {
        Routes.ENERGY, Routes.HISTORY -> TopTab.ENERGY
        Routes.BATTERY, Routes.DEVICES -> TopTab.BATTERY
        Routes.SETTINGS, Routes.SYNC, Routes.CHARGE_PARAMS, Routes.NOTIFICATIONS,
        Routes.STATISTICS, Routes.ABOUT -> TopTab.SETTINGS
        else -> TopTab.HOME
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = currentRoute == Routes.HOME,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = EmeraldGlow,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "MY HOME",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "DTU WBS1-V001",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldGlow
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    Spacer(modifier = Modifier.height(12.dp))

                    DrawerMenuRow(Icons.Filled.Sync, "Sincronizar equipo DTU") { navigateFromDrawer(Routes.SYNC) }
                    DrawerMenuRow(Icons.Filled.Router, "Dispositivos") { navigateFromDrawer(Routes.DEVICES) }
                    DrawerMenuRow(Icons.Filled.CalendarMonth, "Historial") { navigateFromDrawer(Routes.HISTORY) }
                    DrawerMenuRow(Icons.Filled.Insights, "Estadísticas") { navigateFromDrawer(Routes.STATISTICS) }
                    DrawerMenuRow(Icons.Filled.Notifications, "Alertas (${uiState.unreadAlertCount})") { navigateFromDrawer(Routes.ALERTS) }
                    DrawerMenuRow(Icons.Filled.Info, "Acerca de MY HOME") { navigateFromDrawer(Routes.ABOUT) }
                }
            }
        }
    ) {
        EmeraldAuroraBackground {
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = {
                        fadeIn(animationSpec = tween(220)) +
                            slideInHorizontally(animationSpec = tween(220)) { it / 16 }
                    },
                    exitTransition = { fadeOut(animationSpec = tween(160)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(200)) },
                    popExitTransition = {
                        fadeOut(animationSpec = tween(180)) +
                            slideOutHorizontally(animationSpec = tween(180)) { it / 16 }
                    }
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            uiState = uiState,
                            onOpenMenu = { scope.launch { drawerState.open() } },
                            onOpenAlerts = { navController.navigate(Routes.ALERTS) },
                            onOpenBattery = { navigateTop(TopTab.BATTERY) },
                            onOpenEnergy = { navigateTop(TopTab.ENERGY) },
                            onOpenSync = { navController.navigate(Routes.SYNC) },
                            onToggleDemo = viewModel::setDemoPreview,
                            onSyncNow = { viewModel.syncNow() }
                        )
                    }
                    composable(Routes.ENERGY) {
                        EnergyScreen(
                            uiState = uiState,
                            onSelectRange = viewModel::setTimeRange,
                            onOpenHistory = { navController.navigate(Routes.HISTORY) },
                            onOpenStats = { navController.navigate(Routes.STATISTICS) },
                            onOpenSync = { navController.navigate(Routes.SYNC) },
                            onEnableDemo = { viewModel.setDemoPreview(true) }
                        )
                    }
                    composable(Routes.BATTERY) {
                        BatteryScreen(
                            uiState = uiState,
                            onOpenDevices = { navController.navigate(Routes.DEVICES) }
                        )
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            onSelectWorkMode = viewModel::setWorkMode,
                            onSelectThemeMode = viewModel::setThemeMode,
                            onSelectRegion = viewModel::setRegionLabel,
                            onToggleDemo = viewModel::setDemoPreview,
                            onOpenSync = { navController.navigate(Routes.SYNC) },
                            onOpenChargeParams = { navController.navigate(Routes.CHARGE_PARAMS) },
                            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                            onOpenDevices = { navController.navigate(Routes.DEVICES) },
                            onOpenAbout = { navController.navigate(Routes.ABOUT) },
                            onCalibrate = viewModel::calibrateSensors,
                            onResetData = viewModel::resetAllData
                        )
                    }
                    composable(Routes.SYNC) {
                        DeviceSyncScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onSaveConfig = viewModel::saveDtuConfig,
                            onTestAndSync = { cfg -> viewModel.syncNow(cfg) },
                            onToggleDemo = viewModel::setDemoPreview,
                            onStartLanScan = viewModel::startLanScan,
                            onSendRemoteModbus = viewModel::sendRemoteModbusCommand,
                            onStartBleScan = viewModel::startBleScan,
                            onStopBleScan = viewModel::stopBleScan,
                            onConnectBle = viewModel::connectBleDevice,
                            onDisconnectBle = viewModel::disconnectBle,
                            onSelectBleCharacteristic = viewModel::selectBleCharacteristic,
                            onClearBleLog = viewModel::clearBleLog,
                            onSendBleRawHex = viewModel::sendBleRawHex,
                            onProbeBleHolding = viewModel::probeBleHolding,
                            onReadBleCharacteristic = viewModel::readBleCharacteristic,
                            onAutoProbeBle = viewModel::autoProbeBle,
                            onProbeInv8851 = viewModel::probeInv8851,
                            onToggleLivePolling = viewModel::toggleLivePolling,
                            onRefreshBleState = viewModel::refreshBleState,
                            bleRequiredPermissions = viewModel.bleRequiredPermissions(),
                            hasBlePermissions = viewModel::hasBlePermissions,
                            onToast = viewModel::showToast
                        )
                    }
                    composable(Routes.ALERTS) {
                        AlertsScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onSelectCategory = viewModel::setAlertCategory,
                            onMarkAllRead = viewModel::markAllAlertsRead,
                            onSendTestNotification = viewModel::sendTestPushNotification
                        )
                    }
                    composable(Routes.DEVICES) {
                        DevicesScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onOpenSync = { navController.navigate(Routes.SYNC) },
                            onOpenBattery = { navigateTop(TopTab.BATTERY) },
                            onOpenEnergy = { navigateTop(TopTab.ENERGY) }
                        )
                    }
                    composable(Routes.HISTORY) {
                        HistoryScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onSelectRange = viewModel::setHistoryRange
                        )
                    }
                    composable(Routes.STATISTICS) {
                        StatisticsScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onSelectRange = viewModel::setStatsRange,
                            onToast = viewModel::showToast
                        )
                    }
                    composable(Routes.NOTIFICATIONS) {
                        NotificationsSettingsScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onSaveSettings = viewModel::saveAlertSettings,
                            onSendTestPush = viewModel::sendTestPushNotification
                        )
                    }
                    composable(Routes.CHARGE_PARAMS) {
                        ChargeParamsScreen(
                            uiState = uiState,
                            onBack = { navController.popBackStack() },
                            onSave = viewModel::saveChargeParameters
                        )
                    }
                    composable(Routes.ABOUT) {
                        AboutScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 104.dp, start = 16.dp, end = 16.dp),
                    snackbar = { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            dismissActionContentColor = EmeraldGlow,
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                )

                MyHomeBottomNavBar(
                    selectedTab = selectedTab,
                    onSelectTab = ::navigateTop,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun DrawerMenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = EmeraldGlow,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
