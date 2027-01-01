package com.example.mangodisk

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.mangodisk.data.AppManagerRepository
import com.example.mangodisk.data.DebloaterRepository
import com.example.mangodisk.data.DebugLogger
import com.example.mangodisk.data.ElevatedExecutor
import com.example.mangodisk.data.HistoryStore
import com.example.mangodisk.data.PrivilegeMode
import com.example.mangodisk.data.PrivilegePreferences
import com.example.mangodisk.data.RamOptimizerRepository
import com.example.mangodisk.data.RootManager
import com.example.mangodisk.data.ShizukuManager
import com.example.mangodisk.data.SystemMonitorRepository
import com.example.mangodisk.data.ThemePreferences
import com.example.mangodisk.data.ThemeSettings
import com.example.mangodisk.data.UpdaterRepository
import com.example.mangodisk.storage.FormatUtils
import com.example.mangodisk.storage.PermissionHelper
import com.example.mangodisk.storage.StorageScanner
import com.example.mangodisk.storage.model.OperationRecord
import com.example.mangodisk.storage.model.StorageOverview
import com.example.mangodisk.ui.components.GlassBackdrop
import com.example.mangodisk.ui.screens.AnalysisScreen
import com.example.mangodisk.ui.screens.CleanupScreen
import com.example.mangodisk.ui.screens.DashboardScreen
import com.example.mangodisk.ui.screens.ToolsScreen
import com.example.mangodisk.ui.theme.LocalGlassMode
import com.example.mangodisk.ui.theme.MangoDiskTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var shizukuManager: ShizukuManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scanner = StorageScanner(applicationContext)
        val historyStore = HistoryStore(applicationContext)
        val appRepo = AppManagerRepository(applicationContext)
        val ramRepo = RamOptimizerRepository(applicationContext)
        val debloatRepo = DebloaterRepository(applicationContext)
        val monitorRepo = SystemMonitorRepository(applicationContext)
        val themePrefs = ThemePreferences(applicationContext)
        val privilegePrefs = PrivilegePreferences(applicationContext)

        shizukuManager = ShizukuManager(applicationContext).apply { registerListeners() }
        val rootManager = RootManager()
        val executor = ElevatedExecutor(shizukuManager, rootManager)

        setContent {
            var themeSettings by remember { mutableStateOf(themePrefs.load()) }
            var privilegeMode by remember { mutableStateOf(privilegePrefs.loadMode()) }
            var updateReminderEnabled by remember { mutableStateOf(privilegePrefs.loadUpdateReminderEnabled()) }
            var dontShowUpdateAgain by remember { mutableStateOf(privilegePrefs.loadDontShowUpdateAgain()) }
            var debugLoggingEnabled by remember {
                mutableStateOf(privilegePrefs.loadDebugLoggingEnabled()).also {
                    DebugLogger.setEnabled(it.value)
                }
            }

            MangoDiskTheme(settings = themeSettings) {
                FruityDiskRoot(
                    scanner = scanner,
                    historyStore = historyStore,
                    appRepo = appRepo,
                    ramRepo = ramRepo,
                    debloatRepo = debloatRepo,
                    monitorRepo = monitorRepo,
                    shizukuManager = shizukuManager,
                    rootManager = rootManager,
                    executor = executor,
                    privilegeMode = privilegeMode,
                    themeSettings = themeSettings,
                    updateReminderEnabled = updateReminderEnabled,
                    dontShowUpdateAgain = dontShowUpdateAgain,
                    debugLoggingEnabled = debugLoggingEnabled,
                    onUpdatePrivilegeMode = { next ->
                        privilegeMode = next
                        privilegePrefs.saveMode(next)
                    },
                    onUpdateTheme = { next ->
                        themeSettings = next
                        themePrefs.save(next)
                    },
                    onSetUpdateReminderEnabled = { enabled ->
                        updateReminderEnabled = enabled
                        privilegePrefs.saveUpdateReminderEnabled(enabled)
                    },
                    onSetDontShowUpdateAgain = { silenced ->
                        dontShowUpdateAgain = silenced
                        privilegePrefs.saveDontShowUpdateAgain(silenced)
                    },
                    onSetDebugLoggingEnabled = { enabled ->
                        debugLoggingEnabled = enabled
                        DebugLogger.setEnabled(enabled)
                        privilegePrefs.saveDebugLoggingEnabled(enabled)
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        if (::shizukuManager.isInitialized) {
            shizukuManager.unregisterListeners()
        }
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FruityDiskRoot(
    scanner: StorageScanner,
    historyStore: HistoryStore,
    appRepo: AppManagerRepository,
    ramRepo: RamOptimizerRepository,
    debloatRepo: DebloaterRepository,
    monitorRepo: SystemMonitorRepository,
    shizukuManager: ShizukuManager,
    rootManager: RootManager,
    executor: ElevatedExecutor,
    privilegeMode: PrivilegeMode,
    themeSettings: ThemeSettings,
    updateReminderEnabled: Boolean,
    dontShowUpdateAgain: Boolean,
    debugLoggingEnabled: Boolean,
    onUpdatePrivilegeMode: (PrivilegeMode) -> Unit,
    onUpdateTheme: (ThemeSettings) -> Unit,
    onSetUpdateReminderEnabled: (Boolean) -> Unit,
    onSetDontShowUpdateAgain: (Boolean) -> Unit,
    onSetDebugLoggingEnabled: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isGlass = LocalGlassMode.current

    var currentTab by remember { mutableIntStateOf(0) }
    var cleanupSubTab by remember { mutableIntStateOf(0) }
    var cleanupNavToken by remember { mutableIntStateOf(0) }
    var toolsSubTab by remember { mutableIntStateOf(0) }
    var toolsNavToken by remember { mutableIntStateOf(0) }

    var hasStorageAccess by remember { mutableStateOf(PermissionHelper.hasStorageAccess(context)) }
    var hasUsageAccess by remember { mutableStateOf(PermissionHelper.hasUsageStatsAccess(context)) }

    var overview by remember { mutableStateOf<StorageOverview?>(null) }
    var isOverviewLoading by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<OperationRecord>>(emptyList()) }
    var availableUpdate by remember { mutableStateOf<UpdaterRepository.UpdateCheckResult.UpdateAvailable?>(null) }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasStorageAccess = PermissionHelper.hasStorageAccess(context)
    }

    fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.startActivity(PermissionHelper.createAllFilesAccessIntent(context))
        } else {
            legacyPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    fun refreshOverview() {
        scope.launch {
            isOverviewLoading = true
            overview = scanner.getStorageOverview()
            isOverviewLoading = false
        }
    }

    suspend fun recordAndNotify(action: String, category: String, count: Int, freed: Long, failed: Int) {
        history = historyStore.append(action, category, count, freed, failed)
        refreshOverview()
        val msg = buildString {
            append("$action: freed ${FormatUtils.formatBytes(freed)} ($count removed")
            if (failed > 0) append(", $failed failed")
            append(")")
        }
        snackbarHostState.showSnackbar(msg)
    }

    LaunchedEffect(Unit) {
        DebugLogger.i(
            "App",
            "Started v${UpdaterRepository.getCurrentVersionName(context)} " +
                "sdk=${Build.VERSION.SDK_INT} storageAccess=$hasStorageAccess usageAccess=$hasUsageAccess"
        )
        history = historyStore.load()
        refreshOverview()
        if (updateReminderEnabled && !dontShowUpdateAgain) {
            val result = UpdaterRepository.checkForUpdate(context)
            if (result is UpdaterRepository.UpdateCheckResult.UpdateAvailable) {
                availableUpdate = result
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasStorageAccess = PermissionHelper.hasStorageAccess(context)
                hasUsageAccess = PermissionHelper.hasUsageStatsAccess(context)
                shizukuManager.refresh()
                refreshOverview()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navItems = listOf(
        "Home" to Icons.Outlined.Home,
        "Clean" to Icons.Outlined.CleaningServices,
        "Analyze" to Icons.Outlined.PieChart,
        "Tools" to Icons.Outlined.Build
    )

    availableUpdate?.let { update ->
        AlertDialog(
            onDismissRequest = { availableUpdate = null },
            title = { Text("Update Available") },
            text = {
                Text(
                    "FruityDisk ${update.release.tagName} is available on GitHub " +
                        "(you are on v${update.currentVersion}).\n\n" +
                        "You can also turn off update reminders anytime in Tools → Themes."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val url = update.release.htmlUrl
                        availableUpdate = null
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            scope.launch { snackbarHostState.showSnackbar("No browser available to open release link") }
                        }
                    }
                ) {
                    Text("Download")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            onSetDontShowUpdateAgain(true)
                            availableUpdate = null
                            scope.launch { snackbarHostState.showSnackbar("Update reminders turned off") }
                        }
                    ) {
                        Text("Don't remind me")
                    }
                    TextButton(onClick = { availableUpdate = null }) {
                        Text("Later")
                    }
                }
            }
        )
    }

    GlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentTab) {
                                0 -> "FruityDisk"
                                1 -> "Storage Cleanup"
                                2 -> "Space Analysis"
                                else -> "System Tools"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(onClick = { toolsSubTab = 9; toolsNavToken++; currentTab = 3 }) {
                            Icon(Icons.Outlined.BugReport, contentDescription = "Debug Logs")
                        }
                        IconButton(onClick = { toolsSubTab = 6; toolsNavToken++; currentTab = 3 }) {
                            Icon(Icons.Outlined.Palette, contentDescription = "Themes & Glass")
                        }
                        IconButton(onClick = { toolsSubTab = 8; toolsNavToken++; currentTab = 3 }) {
                            Icon(Icons.Outlined.Info, contentDescription = "Credits & About")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.background
                    )
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = if (isGlass) 0.dp else 3.dp
                ) {
                    navItems.forEachIndexed { index, (label, icon) ->
                        NavigationBarItem(
                            selected = currentTab == index,
                            onClick = { currentTab = index },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when (currentTab) {
                    0 -> DashboardScreen(
                        overview = overview,
                        isLoading = isOverviewLoading,
                        hasStorageAccess = hasStorageAccess,
                        totalFreedBytes = history.sumOf { it.freedBytes },
                        onRequestStorageAccess = ::requestStorageAccess,
                        onRefresh = ::refreshOverview,
                        onOpenDeepCleanup = { cleanupSubTab = 0; cleanupNavToken++; currentTab = 1 },
                        onOpenLargeFiles = { cleanupSubTab = 1; cleanupNavToken++; currentTab = 1 },
                        onOpenDuplicates = { cleanupSubTab = 2; cleanupNavToken++; currentTab = 1 },
                        onOpenAnalysis = { currentTab = 2 },
                        onOpenApps = { toolsSubTab = 0; toolsNavToken++; currentTab = 3 },
                        onOpenRam = { toolsSubTab = 1; toolsNavToken++; currentTab = 3 },
                        onOpenDebloater = { toolsSubTab = 2; toolsNavToken++; currentTab = 3 },
                        onOpenPrivacy = { toolsSubTab = 3; toolsNavToken++; currentTab = 3 },
                        onOpenDns = { toolsSubTab = 4; toolsNavToken++; currentTab = 3 },
                        onOpenMonitor = { toolsSubTab = 5; toolsNavToken++; currentTab = 3 },
                        onOpenThemes = { toolsSubTab = 6; toolsNavToken++; currentTab = 3 },
                        onOpenHistory = { toolsSubTab = 7; toolsNavToken++; currentTab = 3 }
                    )

                    1 -> CleanupScreen(
                        scanner = scanner,
                        initialSubTab = cleanupSubTab,
                        navToken = cleanupNavToken,
                        hasStorageAccess = hasStorageAccess,
                        onRequestStorageAccess = ::requestStorageAccess,
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                        onCleanupCompleted = ::recordAndNotify
                    )

                    2 -> AnalysisScreen(
                        scanner = scanner,
                        hasStorageAccess = hasStorageAccess,
                        onRequestStorageAccess = ::requestStorageAccess,
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                        onDeleteCompleted = ::recordAndNotify
                    )

                    3 -> ToolsScreen(
                        initialSubTab = toolsSubTab,
                        navToken = toolsNavToken,
                        scanner = scanner,
                        appRepo = appRepo,
                        ramRepo = ramRepo,
                        debloatRepo = debloatRepo,
                        monitorRepo = monitorRepo,
                        shizukuManager = shizukuManager,
                        rootManager = rootManager,
                        executor = executor,
                        privilegeMode = privilegeMode,
                        history = history,
                        themeSettings = themeSettings,
                        hasUsageAccess = hasUsageAccess,
                        updateReminderEnabled = updateReminderEnabled,
                        dontShowUpdateAgain = dontShowUpdateAgain,
                        debugLoggingEnabled = debugLoggingEnabled,
                        onUpdatePrivilegeMode = onUpdatePrivilegeMode,
                        onUpdateTheme = onUpdateTheme,
                        onSetUpdateReminderEnabled = onSetUpdateReminderEnabled,
                        onSetDontShowUpdateAgain = onSetDontShowUpdateAgain,
                        onSetDebugLoggingEnabled = onSetDebugLoggingEnabled,
                        onUpdateFound = { availableUpdate = it },
                        onRequestUsageAccess = {
                            context.startActivity(PermissionHelper.createUsageAccessIntent())
                        },
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                        onClearHistory = {
                            historyStore.clear()
                            history = emptyList()
                        },
                        onRecordOperation = { action, category, count, freed, failed ->
                            history = historyStore.append(action, category, count, freed, failed)
                        }
                    )
                }
            }
        }
    }
}
