package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.navigation.AppRoute
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.CommandHistoryScreen
import com.example.ui.screens.CommandManagerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ModelManagerScreen
import com.example.ui.screens.PerformanceMonitorScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.AlawniVoiceTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AlawniVoiceTheme(darkTheme = true) {
                AlawniAppShell(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlawniAppShell(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    var overflowExpanded by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshEnvironmentStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val bannerMessage by viewModel.uiBannerMessage.collectAsStateWithLifecycle()
    LaunchedEffect(bannerMessage) {
        bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val modelStatus by viewModel.modelStatus.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val voiceSnapshot by viewModel.voiceSnapshot.collectAsStateWithLifecycle()
    val micAmplitude by viewModel.micAmplitude.collectAsStateWithLifecycle()
    val performanceSnapshot by viewModel.performanceSnapshot.collectAsStateWithLifecycle()
    val isFloatingRunning by viewModel.isFloatingRunning.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val integrityReport by viewModel.integrityReport.collectAsStateWithLifecycle()
    val manifest by viewModel.modelManifest.collectAsStateWithLifecycle()
    val pendingRemoteSize by viewModel.pendingRemoteSizeBytes.collectAsStateWithLifecycle()
    val aliases by viewModel.aliases.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val micTestLevel by viewModel.micTestLevel.collectAsStateWithLifecycle()

    val isTopLevelTab = currentDest?.hasRoute<AppRoute.Home>() == true ||
        currentDest?.hasRoute<AppRoute.VoiceAssistant>() == true ||
        currentDest?.hasRoute<AppRoute.ModelManager>() == true ||
        currentDest?.hasRoute<AppRoute.CommandManager>() == true

    val navigateTo: (AppRoute) -> Unit = { route ->
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "ALAWNI VOICE",
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    navigationIcon = {
                        if (!isTopLevelTab) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("top_back_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Navigate back"
                                )
                            }
                        }
                    },
                    actions = {
                        Box {
                            IconButton(
                                onClick = { overflowExpanded = true },
                                modifier = Modifier.testTag("overflow_menu_button")
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "More pages")
                            }
                            DropdownMenu(
                                expanded = overflowExpanded,
                                onDismissRequest = { overflowExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Command History") },
                                    onClick = { overflowExpanded = false; navigateTo(AppRoute.CommandHistory) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Permissions") },
                                    onClick = { overflowExpanded = false; navigateTo(AppRoute.Permissions) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Performance Monitor") },
                                    onClick = { overflowExpanded = false; navigateTo(AppRoute.PerformanceMonitor) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    onClick = { overflowExpanded = false; navigateTo(AppRoute.Settings) }
                                )
                                DropdownMenuItem(
                                    text = { Text("About") },
                                    onClick = { overflowExpanded = false; navigateTo(AppRoute.About) }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = currentDest?.hasRoute<AppRoute.Home>() == true,
                            onClick = { navigateTo(AppRoute.Home) },
                            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                            label = { Text("Home") },
                            modifier = Modifier.testTag("bottom_nav_home")
                        )
                        NavigationBarItem(
                            selected = currentDest?.hasRoute<AppRoute.VoiceAssistant>() == true,
                            onClick = { navigateTo(AppRoute.VoiceAssistant) },
                            icon = { Icon(Icons.Default.Mic, contentDescription = "Voice Assistant") },
                            label = { Text("Voice") },
                            modifier = Modifier.testTag("bottom_nav_voice")
                        )
                        NavigationBarItem(
                            selected = currentDest?.hasRoute<AppRoute.ModelManager>() == true,
                            onClick = { navigateTo(AppRoute.ModelManager) },
                            icon = { Icon(Icons.Default.Storage, contentDescription = "AI Model Manager") },
                            label = { Text("Models") },
                            modifier = Modifier.testTag("bottom_nav_models")
                        )
                        NavigationBarItem(
                            selected = currentDest?.hasRoute<AppRoute.CommandManager>() == true,
                            onClick = { navigateTo(AppRoute.CommandManager) },
                            icon = { Icon(Icons.Default.Terminal, contentDescription = "Command Manager") },
                            label = { Text("Commands") },
                            modifier = Modifier.testTag("bottom_nav_commands")
                        )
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
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        NavigationRailItem(
                            selected = currentDest?.hasRoute<AppRoute.Home>() == true,
                            onClick = { navigateTo(AppRoute.Home) },
                            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                            label = { Text("Home") }
                        )
                        NavigationRailItem(
                            selected = currentDest?.hasRoute<AppRoute.VoiceAssistant>() == true,
                            onClick = { navigateTo(AppRoute.VoiceAssistant) },
                            icon = { Icon(Icons.Default.Mic, contentDescription = "Voice") },
                            label = { Text("Voice") }
                        )
                        NavigationRailItem(
                            selected = currentDest?.hasRoute<AppRoute.ModelManager>() == true,
                            onClick = { navigateTo(AppRoute.ModelManager) },
                            icon = { Icon(Icons.Default.Storage, contentDescription = "Models") },
                            label = { Text("Models") }
                        )
                        NavigationRailItem(
                            selected = currentDest?.hasRoute<AppRoute.CommandManager>() == true,
                            onClick = { navigateTo(AppRoute.CommandManager) },
                            icon = { Icon(Icons.Default.Terminal, contentDescription = "Commands") },
                            label = { Text("Commands") }
                        )
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.Home,
                        modifier = Modifier.widthIn(max = 760.dp)
                    ) {
                        composable<AppRoute.Home> {
                            HomeScreen(
                                modelStatus = modelStatus,
                                isOnline = isOnline,
                                voiceSnapshot = voiceSnapshot,
                                isFloatingRunning = isFloatingRunning,
                                micTestLevel = micTestLevel,
                                onToggleFloating = viewModel::toggleFloatingButton,
                                onTestMic = viewModel::runQuickMicTest,
                                onTestModel = viewModel::testModelLoad,
                                onNavigate = navigateTo
                            )
                        }
                        composable<AppRoute.VoiceAssistant> {
                            VoiceAssistantScreen(
                                voiceSnapshot = voiceSnapshot,
                                amplitude = micAmplitude,
                                onTriggerVoice = viewModel::onVoiceTrigger,
                                onCancelListening = viewModel::cancelVoiceListening,
                                onRunTextCommand = viewModel::runTextCommandTest
                            )
                        }
                        composable<AppRoute.ModelManager> {
                            ModelManagerScreen(
                                modelStatus = modelStatus,
                                downloadState = downloadState,
                                integrityReport = integrityReport,
                                manifest = manifest,
                                storageLocation = viewModel.getModelStorageLocation(),
                                pendingRemoteSizeBytes = pendingRemoteSize,
                                onRequestSizeAndConfirmDownload = viewModel::checkRemoteModelSize,
                                onConfirmDownload = viewModel::startConfirmedModelDownload,
                                onDismissDownloadConfirm = viewModel::dismissRemoteSizeConfirmation,
                                onCancelDownload = viewModel::cancelDownload,
                                onVerifyModel = viewModel::verifyModelState,
                                onDeleteModel = viewModel::deleteModel,
                                onImportFiles = viewModel::importModelFiles,
                                onImportFolder = viewModel::importModelFolder,
                                onPickCustomStorageFolder = viewModel::setCustomStorageFolder
                            )
                        }
                        composable<AppRoute.CommandManager> {
                            CommandManagerScreen(
                                aliases = aliases,
                                onAddAlias = viewModel::addAlias,
                                onUpdateAlias = viewModel::updateAlias,
                                onDeleteAlias = viewModel::deleteAlias
                            )
                        }
                        composable<AppRoute.CommandHistory> {
                            CommandHistoryScreen(
                                history = history,
                                saveHistoryEnabled = settings.saveHistoryEnabled,
                                onToggleSaveHistory = viewModel::updateSaveHistory,
                                onDeleteEntry = viewModel::deleteHistoryEntry,
                                onClearAll = viewModel::clearAllHistory
                            )
                        }
                        composable<AppRoute.Permissions> {
                            PermissionsScreen(
                                permissions = permissions,
                                onRefreshPermissions = viewModel::refreshEnvironmentStatus
                            )
                        }
                        composable<AppRoute.PerformanceMonitor> {
                            PerformanceMonitorScreen(
                                snapshot = performanceSnapshot,
                                modelStatus = modelStatus,
                                onRefresh = viewModel::samplePerformanceNow,
                                onUnloadModel = viewModel::unloadModelNow
                            )
                        }
                        composable<AppRoute.Settings> {
                            SettingsScreen(
                                settings = settings,
                                storageLocation = viewModel.getModelStorageLocation(),
                                onCpuThreadsChange = viewModel::updateCpuThreads,
                                onAutoUnloadSecondsChange = viewModel::updateAutoUnloadSeconds,
                                onSilenceAutoStopChange = viewModel::updateSilenceAutoStop,
                                onSaveHistoryChange = viewModel::updateSaveHistory
                            )
                        }
                        composable<AppRoute.About> {
                            AboutScreen()
                        }
                    }
                }
            }
        }
    }
}
