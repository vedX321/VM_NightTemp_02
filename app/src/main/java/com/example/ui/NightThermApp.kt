package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NightThermTheme
import kotlinx.serialization.Serializable

@Serializable data object MonitorRoute
@Serializable data object HistoryRoute
@Serializable data object SettingsRoute

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NightThermApp(viewModel: NightThermViewModel = viewModel()) {
  val preferences by viewModel.preferences.collectAsStateWithLifecycle()
  val liveSnapshot by viewModel.liveSnapshot.collectAsStateWithLifecycle()
  val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
  val nextSampleAtMs by viewModel.nextSampleAtMs.collectAsStateWithLifecycle()
  val windowReadings by viewModel.windowReadings.collectAsStateWithLifecycle()
  val sessionsWithStats by viewModel.sessionsWithStats.collectAsStateWithLifecycle()
  val totalReadingCount by viewModel.totalReadingCount.collectAsStateWithLifecycle()
  val estimatedStorageKb by viewModel.estimatedStorageKb.collectAsStateWithLifecycle()
  val inspectedDetail by viewModel.inspectedSessionDetail.collectAsStateWithLifecycle()
  val canScheduleExactAlarms by viewModel.canScheduleExactAlarms.collectAsStateWithLifecycle()

  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination

  val createCsvLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("text/csv"),
      onResult = { uri ->
        if (uri != null) {
          viewModel.writePendingCsvToUri(uri)
        }
      },
    )

  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    viewModel.refreshLiveSnapshot()
    viewModel.refreshExactAlarmPermissionState()
  }

  LaunchedEffect(Unit) {
    viewModel.events.collect { event ->
      when (event) {
        is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
        is UiEvent.LaunchCreateCsvDocument -> createCsvLauncher.launch(event.suggestedFileName)
        is UiEvent.LaunchShareIntent -> {
          val intent = viewModel.buildShareIntent(event.uri, event.fileName)
          context.startActivity(Intent.createChooser(intent, "Share NightTherm CSV"))
        }
      }
    }
  }

  NightThermTheme(darkTheme = preferences.isDarkMode) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useNavRail = maxWidth >= 600.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
          TopAppBar(
            title = {
              Text(
                text = "NightTherm V2",
                style = MaterialTheme.typography.headlineMedium,
              )
            },
            actions = {
              IconButton(
                onClick = viewModel::toggleDarkMode,
                modifier = Modifier.size(48.dp).testTag("theme_toggle_button"),
              ) {
                Icon(
                  imageVector =
                    if (preferences.isDarkMode) Icons.Rounded.LightMode
                    else Icons.Rounded.DarkMode,
                  contentDescription =
                    if (preferences.isDarkMode) "Switch to light mode" else "Switch to dark mode",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            },
            colors =
              TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
              ),
          )
        },
        bottomBar = {
          if (!useNavRail) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              windowInsets = WindowInsets.navigationBars,
            ) {
              val isMonitor = currentDestination?.hasRoute<MonitorRoute>() == true
              val isHistory = currentDestination?.hasRoute<HistoryRoute>() == true
              val isSettings = currentDestination?.hasRoute<SettingsRoute>() == true

              NavigationBarItem(
                selected = isMonitor,
                onClick = {
                  navController.navigate(MonitorRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector =
                      if (isMonitor) Icons.Rounded.Thermostat else Icons.Outlined.Thermostat,
                    contentDescription = "Monitor",
                  )
                },
                label = { Text("Monitor") },
                modifier = Modifier.testTag("nav_monitor"),
              )

              NavigationBarItem(
                selected = isHistory,
                onClick = {
                  navController.navigate(HistoryRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector =
                      if (isHistory) Icons.Rounded.History else Icons.Outlined.History,
                    contentDescription = "History",
                  )
                },
                label = { Text("History") },
                modifier = Modifier.testTag("nav_history"),
              )

              NavigationBarItem(
                selected = isSettings,
                onClick = {
                  navController.navigate(SettingsRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector =
                      if (isSettings) Icons.Rounded.Settings else Icons.Outlined.Settings,
                    contentDescription = "Settings",
                  )
                },
                label = { Text("Settings") },
                modifier = Modifier.testTag("nav_settings"),
              )
            }
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (useNavRail) {
            val isMonitor = currentDestination?.hasRoute<MonitorRoute>() == true
            val isHistory = currentDestination?.hasRoute<HistoryRoute>() == true
            val isSettings = currentDestination?.hasRoute<SettingsRoute>() == true

            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surface,
              modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
            ) {
              NavigationRailItem(
                selected = isMonitor,
                onClick = {
                  navController.navigate(MonitorRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    if (isMonitor) Icons.Rounded.Thermostat else Icons.Outlined.Thermostat,
                    contentDescription = "Monitor",
                  )
                },
                label = { Text("Monitor") },
              )
              NavigationRailItem(
                selected = isHistory,
                onClick = {
                  navController.navigate(HistoryRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    if (isHistory) Icons.Rounded.History else Icons.Outlined.History,
                    contentDescription = "History",
                  )
                },
                label = { Text("History") },
              )
              NavigationRailItem(
                selected = isSettings,
                onClick = {
                  navController.navigate(SettingsRoute) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    if (isSettings) Icons.Rounded.Settings else Icons.Outlined.Settings,
                    contentDescription = "Settings",
                  )
                },
                label = { Text("Settings") },
              )
            }
          }

          Box(
            modifier = Modifier.weight(1f).fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
          ) {
            NavHost(
              navController = navController,
              startDestination = MonitorRoute,
              modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
            ) {
              composable<MonitorRoute> {
                MonitorScreen(
                  preferences = preferences,
                  capabilities = viewModel.capabilities,
                  liveSnapshot = liveSnapshot,
                  activeSession = activeSession,
                  nextSampleAtMs = nextSampleAtMs,
                  windowReadings = windowReadings,
                  canScheduleExactAlarms = canScheduleExactAlarms,
                  onStartSession = viewModel::startOvernightSession,
                  onStopSession = viewModel::stopActiveSession,
                  onLogNow = viewModel::captureManualSample,
                  onRefreshSnapshot = viewModel::refreshLiveSnapshot,
                  onIntervalChange = viewModel::setIntervalMinutes,
                  onWindowHoursChange = viewModel::setChartWindowHours,
                  onChartFitAllChange = viewModel::setChartFitAll,
                )
              }

              composable<HistoryRoute> {
                HistoryScreen(
                  sessions = sessionsWithStats,
                  totalReadingCount = totalReadingCount,
                  estimatedStorageKb = estimatedStorageKb,
                  useFahrenheit = preferences.useFahrenheit,
                  chartFitAll = preferences.chartFitAll,
                  inspectedDetail = inspectedDetail,
                  onOpenSession = viewModel::openSessionDetail,
                  onCloseSession = viewModel::closeSessionDetail,
                  onChartFitAllChange = viewModel::setChartFitAll,
                  onSaveSessionCsv = viewModel::requestSaveSessionCsv,
                  onShareSessionCsv = viewModel::shareSessionCsv,
                  onDeleteSession = viewModel::deleteSession,
                  onSaveAllCsv = viewModel::requestSaveAllCsv,
                  onShareAllCsv = viewModel::shareAllCsv,
                  onClearAllHistory = viewModel::clearAllHistory,
                )
              }

              composable<SettingsRoute> {
                SettingsScreen(
                  preferences = preferences,
                  capabilities = viewModel.capabilities,
                  liveSnapshot = liveSnapshot,
                  canScheduleExactAlarms = canScheduleExactAlarms,
                  onToggleDarkMode = viewModel::toggleDarkMode,
                  onSetUseFahrenheit = viewModel::setUseFahrenheit,
                  onSetCalibrationOffsetC = viewModel::setCalibrationOffsetC,
                  onSetUseExactAlarms = viewModel::setUseExactAlarms,
                  onShowMessage = viewModel::showMessage,
                )
              }
            }
          }
        }
      }
    }
  }
}
