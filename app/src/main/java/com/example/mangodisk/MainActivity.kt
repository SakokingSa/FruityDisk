package com.example.mangodisk

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PieChart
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
                    onUpdatePrivilegeMode = { next ->
                        privilegeMode = next
                        privilegePrefs.saveMode(next)
                    },
                    onUpdateTheme = { next ->
                        themeSettings = next
                        themePrefs.save(next)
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
    onUpdatePrivilegeMode: (PrivilegeMode) -> Unit,
    onUpdateTheme: (ThemeSettings) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isGlass = LocalGlassMode.current

    var currentTab by remember { mutableIntStateOf(0) }
    var cleanupSubTab by remember { mutableIntStateOf(0) }
    var toolsSubTab by remember { mutableIntStateOf(0) }

    var hasStorageAccess by remember { mutableStateOf(PermissionHelper.hasStorageAccess(context)) }
    var hasUsageAccess by remember { mutableStateOf(PermissionHelper.hasUsageStatsAccess(context)) }

    var overview by remember { mutableStateOf<StorageOverview?>(null) }
    var isOverviewLoading by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<OperationRecord>>(emptyList()) }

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
        history = historyStore.load()
        refreshOverview()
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
                        IconButton(onClick = { toolsSubTab = 5; currentTab = 3 }) {
                            Icon(Icons.Outlined.Palette, contentDescription = "Themes & Glass")
                        }
                        IconButton(onClick = { toolsSubTab = 7; currentTab = 3 }) {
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
                        onOpenDeepCleanup = { cleanupSubTab = 0; currentTab = 1 },
                        onOpenLargeFiles = { cleanupSubTab = 1; currentTab = 1 },
                        onOpenDuplicates = { cleanupSubTab = 2; currentTab = 1 },
                        onOpenAnalysis = { currentTab = 2 },
                        onOpenApps = { toolsSubTab = 0; currentTab = 3 },
                        onOpenRam = { toolsSubTab = 1; currentTab = 3 },
                        onOpenDebloater = { toolsSubTab = 2; currentTab = 3 },
                        onOpenPrivacy = { toolsSubTab = 3; currentTab = 3 },
                        onOpenMonitor = { toolsSubTab = 4; currentTab = 3 },
                        onOpenThemes = { toolsSubTab = 5; currentTab = 3 }
                    )

                    1 -> CleanupScreen(
                        scanner = scanner,
                        initialSubTab = cleanupSubTab,
                        hasStorageAccess = hasStorageAccess,
                        onRequestStorageAccess = ::requestStorageAccess,
                        onCleanupCompleted = ::recordAndNotify
                    )

                    2 -> AnalysisScreen(
                        scanner = scanner,
                        hasStorageAccess = hasStorageAccess,
                        onRequestStorageAccess = ::requestStorageAccess,
                        onDeleteCompleted = ::recordAndNotify
                    )

                    3 -> ToolsScreen(
                        initialSubTab = toolsSubTab,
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
                        onUpdatePrivilegeMode = onUpdatePrivilegeMode,
                        onUpdateTheme = onUpdateTheme,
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
