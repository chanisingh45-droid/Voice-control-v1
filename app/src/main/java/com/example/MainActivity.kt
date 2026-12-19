package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.appcheck.configureAppCheck
import com.example.data.model.AppDestination
import com.example.ui.VoicePilotViewModel
import com.example.ui.components.SensitiveActionDialog
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.RoutinesScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.VoicePilotTheme

private data class NavItem(
    val destination: AppDestination,
    val labelRes: Int,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val tag: String
)

private val NAV_ITEMS = listOf(
    NavItem(
        destination = AppDestination.CONTROL,
        labelRes = R.string.nav_control,
        activeIcon = Icons.Rounded.GraphicEq,
        inactiveIcon = Icons.Outlined.GraphicEq,
        tag = "nav_control"
    ),
    NavItem(
        destination = AppDestination.ROUTINES,
        labelRes = R.string.nav_routines,
        activeIcon = Icons.Rounded.Bolt,
        inactiveIcon = Icons.Outlined.Bolt,
        tag = "nav_routines"
    ),
    NavItem(
        destination = AppDestination.ACTIVITY,
        labelRes = R.string.nav_activity,
        activeIcon = Icons.Rounded.History,
        inactiveIcon = Icons.Outlined.History,
        tag = "nav_activity"
    )
)

class MainActivity : ComponentActivity() {

    private val viewModel: VoicePilotViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val launchedAsAssist = intent?.action == Intent.ACTION_ASSIST

        setContent {
            VoicePilotTheme(darkTheme = true) {
                VoicePilotApp(
                    viewModel = viewModel,
                    autoStartListening = launchedAsAssist
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.setMicPermissionGranted(granted)
        viewModel.refreshSnapshot()
    }
}

@Composable
private fun VoicePilotApp(
    viewModel: VoicePilotViewModel,
    autoStartListening: Boolean
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val partialText by viewModel.partialText.collectAsStateWithLifecycle()
    val prefs by viewModel.appPreferences.collectAsStateWithLifecycle()
    val logs by viewModel.commandLogs.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setMicPermissionGranted(granted)
        if (granted) {
            viewModel.onOrbTapped()
        }
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.setMicPermissionGranted(granted)
        if (autoStartListening && granted) {
            viewModel.onOrbTapped()
        }
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    // Back handler on secondary screens returns to Control
    BackHandler(enabled = state.currentDestination != AppDestination.CONTROL) {
        viewModel.selectDestination(AppDestination.CONTROL)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = state.currentDestination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.activeIcon else item.inactiveIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricCyan.copy(alpha = 0.14f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = state.currentDestination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.activeIcon else item.inactiveIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (state.currentDestination) {
                        AppDestination.CONTROL -> ControlScreen(
                            state = state,
                            rmsLevel = rmsLevel,
                            partialText = partialText,
                            autoListenEnabled = prefs.autoListenLoop,
                            onOrbClick = viewModel::onOrbTapped,
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onOpenSettings = { viewModel.setShowSettingsSheet(true) },
                            onToggleAutoListen = {
                                viewModel.updatePreference { it.copy(autoListenLoop = !it.autoListenLoop) }
                            },
                            onToggleTorch = viewModel::toggleTorchDirect,
                            onToggleMute = viewModel::toggleMuteDirect,
                            onSetVolumePercent = viewModel::adjustMediaVolumeDirect,
                            onQuickInputChange = viewModel::updateQuickInput,
                            onSubmitCommand = viewModel::submitQuickCommand,
                            onDismissError = viewModel::dismissError
                        )

                        AppDestination.ROUTINES -> RoutinesScreen(
                            selectedTab = state.selectedRoutinesTab,
                            routines = routines,
                            notes = notes,
                            parseSteps = viewModel::parseRoutineSteps,
                            onSelectTab = viewModel::selectRoutinesTab,
                            onRunRoutine = viewModel::runRoutine,
                            onToggleRoutine = viewModel::toggleRoutineEnabled,
                            onDeleteRoutine = viewModel::deleteRoutine,
                            onCreateRoutine = viewModel::createRoutine,
                            onAddNote = viewModel::addManualNote,
                            onDeleteNote = viewModel::deleteNote
                        )

                        AppDestination.ACTIVITY -> ActivityScreen(
                            logs = logs,
                            searchQuery = state.activitySearch,
                            selectedFilter = state.activityFilter,
                            onSearchChange = viewModel::updateActivitySearch,
                            onFilterChange = viewModel::updateActivityFilter,
                            onRerun = { transcript -> viewModel.submitQuickCommand(transcript) }
                        )
                    }
                }
            }
        }
    }

    state.pendingConfirmation?.let { plan ->
        SensitiveActionDialog(
            plan = plan,
            onConfirm = viewModel::confirmPendingAction,
            onDismiss = viewModel::cancelPendingAction
        )
    }

    if (state.showSettingsSheet) {
        SettingsBottomSheet(
            preferences = prefs,
            onUpdatePreference = viewModel::updatePreference,
            onTestVoice = viewModel::testVoiceReply,
            onClearHistory = viewModel::clearHistory,
            onDismiss = { viewModel.setShowSettingsSheet(false) }
        )
    }
}
