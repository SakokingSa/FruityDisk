package com.example.mangodisk.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPasteOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.mangodisk.data.AppManagerRepository
import com.example.mangodisk.data.DebloaterRepository
import com.example.mangodisk.data.DebugLogger
import com.example.mangodisk.data.DnsPreset
import com.example.mangodisk.data.DnsRepository
import com.example.mangodisk.data.ElevatedExecutor
import com.example.mangodisk.data.LogLevel
import com.example.mangodisk.data.PrivilegeMode
import com.example.mangodisk.data.RamOptimizerRepository
import com.example.mangodisk.data.RootManager
import com.example.mangodisk.data.RootStatus
import com.example.mangodisk.data.ShizukuManager
import com.example.mangodisk.data.ShizukuStatus
import com.example.mangodisk.data.SystemMonitorRepository
import com.example.mangodisk.data.ThemeMode
import com.example.mangodisk.data.ThemeSettings
import com.example.mangodisk.data.UpdaterRepository
import com.example.mangodisk.storage.FormatUtils
import com.example.mangodisk.storage.PermissionHelper
import com.example.mangodisk.storage.StorageScanner
import com.example.mangodisk.storage.model.BloatwareEntry
import com.example.mangodisk.storage.model.InstalledAppInfo
import com.example.mangodisk.storage.model.OperationRecord
import com.example.mangodisk.storage.model.RamOptimizationReport
import com.example.mangodisk.storage.model.SystemSnapshot
import com.example.mangodisk.ui.components.EmptyStateView
import com.example.mangodisk.ui.components.GlassCard
import com.example.mangodisk.ui.components.PermissionBanner
import com.example.mangodisk.ui.theme.FruitThemes
import com.example.mangodisk.ui.theme.MangoPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ToolsScreen(
    initialSubTab: Int,
    navToken: Int,
    scanner: StorageScanner,
    appRepo: AppManagerRepository,
    ramRepo: RamOptimizerRepository,
    debloatRepo: DebloaterRepository,
    monitorRepo: SystemMonitorRepository,
    shizukuManager: ShizukuManager,
    rootManager: RootManager,
    executor: ElevatedExecutor,
    privilegeMode: PrivilegeMode,
    history: List<OperationRecord>,
    themeSettings: ThemeSettings,
    hasUsageAccess: Boolean,
    updateReminderEnabled: Boolean,
    dontShowUpdateAgain: Boolean,
    debugLoggingEnabled: Boolean,
    onUpdatePrivilegeMode: (PrivilegeMode) -> Unit,
    onUpdateTheme: (ThemeSettings) -> Unit,
    onSetUpdateReminderEnabled: (Boolean) -> Unit,
    onSetDontShowUpdateAgain: (Boolean) -> Unit,
    onSetDebugLoggingEnabled: (Boolean) -> Unit,
    onUpdateFound: (UpdaterRepository.UpdateCheckResult.UpdateAvailable) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onShowMessage: (String) -> Unit,
    onClearHistory: suspend () -> Unit,
    onRecordOperation: suspend (String, String, Int, Long, Int) -> Unit
) {
    var selectedTab by remember(initialSubTab, navToken) { mutableStateOf(initialSubTab) }
    val tabs = listOf("Apps", "RAM", "Debloat", "Privacy", "DNS", "Monitor", "Themes", "History", "Credits", "Logs")

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            containerColor = Color.Transparent
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title) }
                )
            }
        }

        when (selectedTab) {
            0 -> AppsTab(appRepo, hasUsageAccess, onRequestUsageAccess)
            1 -> RamOptimizerTab(
                ramRepo = ramRepo,
                shizukuManager = shizukuManager,
                rootManager = rootManager,
                executor = executor,
                privilegeMode = privilegeMode,
                onUpdatePrivilegeMode = onUpdatePrivilegeMode,
                onRecordOperation = onRecordOperation,
                onShowMessage = onShowMessage
            )
            2 -> DebloaterTab(
                debloatRepo = debloatRepo,
                appRepo = appRepo,
                shizukuManager = shizukuManager,
                rootManager = rootManager,
                executor = executor,
                privilegeMode = privilegeMode,
                onUpdatePrivilegeMode = onUpdatePrivilegeMode,
                onRecordOperation = onRecordOperation,
                onShowMessage = onShowMessage
            )
            3 -> PrivacyTab(scanner, onShowMessage, onClearHistory, onRecordOperation)
            4 -> DnsTab(
                shizukuManager = shizukuManager,
                rootManager = rootManager,
                executor = executor,
                privilegeMode = privilegeMode,
                onUpdatePrivilegeMode = onUpdatePrivilegeMode,
                onRecordOperation = onRecordOperation,
                onShowMessage = onShowMessage
            )
            5 -> MonitorTab(monitorRepo)
            6 -> ThemesTab(
                settings = themeSettings,
                updateReminderEnabled = updateReminderEnabled,
                dontShowUpdateAgain = dontShowUpdateAgain,
                onUpdateTheme = onUpdateTheme,
                onSetUpdateReminderEnabled = onSetUpdateReminderEnabled,
                onSetDontShowUpdateAgain = onSetDontShowUpdateAgain,
                onUpdateFound = onUpdateFound,
                onShowMessage = onShowMessage
            )
            7 -> HistoryTab(history, onClearHistory, onShowMessage)
            8 -> CreditsTab(onShowMessage)
            9 -> LogsTab(
                debugLoggingEnabled = debugLoggingEnabled,
                onSetDebugLoggingEnabled = onSetDebugLoggingEnabled,
                onShowMessage = onShowMessage
            )
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun PrivilegeModeSelector(
    privilegeMode: PrivilegeMode,
    shizukuStatus: ShizukuStatus,
    rootStatus: RootStatus,
    onSelect: (PrivilegeMode) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrivilegeMode.entries.forEach { mode ->
            val badge = when (mode) {
                PrivilegeMode.STANDARD -> "Standard"
                PrivilegeMode.SHIZUKU -> if (shizukuStatus == ShizukuStatus.READY) "Shizuku ●" else "Shizuku"
                PrivilegeMode.ROOT -> if (rootStatus == RootStatus.GRANTED) "Root ●" else "Root"
            }
            FilterChip(
                selected = privilegeMode == mode,
                onClick = { onSelect(mode) },
                label = { Text(badge) }
            )
        }
    }
}

@Composable
private fun AppsTab(
    appRepo: AppManagerRepository,
    hasUsageAccess: Boolean,
    onRequestUsageAccess: () -> Unit
) {
    val context = LocalContext.current
    var includeSystem by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(includeSystem, hasUsageAccess) {
        isLoading = true
        apps = appRepo.loadInstalledApps(includeSystem)
        isLoading = false
    }

    val filtered = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasUsageAccess) {
            PermissionBanner(
                title = "Enable Usage Access for cache & data sizes",
                description = "Without Usage Access, Android only exposes each app's APK size.",
                buttonLabel = "Open Settings",
                onAction = onRequestUsageAccess,
                modifier = Modifier.padding(16.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search ${apps.size} apps") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = includeSystem,
                onClick = { includeSystem = !includeSystem },
                label = { Text("System") }
            )
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.packageName }) { app ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${app.packageName} · v${app.versionName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = FormatUtils.formatBytes(app.totalSizeBytes),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (app.hasDetailedStats) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "APK ${FormatUtils.formatBytes(app.apkSizeBytes)} · Data ${FormatUtils.formatBytes(app.dataSizeBytes)} · Cache ${FormatUtils.formatBytes(app.cacheSizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(PermissionHelper.createAppDetailsIntent(app.packageName))
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("App Info")
                            }
                            if (!app.isSystemApp) {
                                Button(
                                    onClick = { appRepo.launchUninstall(app.packageName) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Uninstall")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RamOptimizerTab(
    ramRepo: RamOptimizerRepository,
    shizukuManager: ShizukuManager,
    rootManager: RootManager,
    executor: ElevatedExecutor,
    privilegeMode: PrivilegeMode,
    onUpdatePrivilegeMode: (PrivilegeMode) -> Unit,
    onRecordOperation: suspend (String, String, Int, Long, Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuStatus by shizukuManager.status.collectAsState()
    val rootStatus by rootManager.status.collectAsState()

    var memPair by remember { mutableStateOf(ramRepo.getMemoryInfo()) }
    var isRunning by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("") }
    var lastReport by remember { mutableStateOf<RamOptimizationReport?>(null) }

    LaunchedEffect(Unit) {
        shizukuManager.refresh()
        while (true) {
            if (!isRunning) memPair = ramRepo.getMemoryInfo()
            delay(2500L)
        }
    }

    val (avail, total) = memPair
    val used = (total - avail).coerceAtLeast(0L)
    val usedRatio = if (total > 0L) (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
    val forceStopReady = executor.isReady(privilegeMode)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "RAM Optimizer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${FormatUtils.formatBytes(used)} used of ${FormatUtils.formatBytes(total)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${(usedRatio * 100).toInt()}%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                usedRatio >= 0.85f -> MangoPalette.Danger
                                usedRatio >= 0.70f -> MangoPalette.Warning
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { usedRatio },
                        modifier = Modifier.fillMaxWidth(),
                        color = when {
                            usedRatio >= 0.85f -> MangoPalette.Danger
                            usedRatio >= 0.70f -> MangoPalette.Warning
                            else -> MaterialTheme.colorScheme.primary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${FormatUtils.formatBytes(avail)} free memory",
                        style = MaterialTheme.typography.labelSmall,
                        color = MangoPalette.Success,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(10.dp))
                    PrivilegeModeSelector(
                        privilegeMode = privilegeMode,
                        shizukuStatus = shizukuStatus,
                        rootStatus = rootStatus,
                        onSelect = onUpdatePrivilegeMode
                    )
                    Text(
                        text = if (forceStopReady) {
                            "Deep Force-Stop active via ${privilegeMode.label} (am force-stop, protects launcher & keyboard)"
                        } else {
                            "Standard mode (killBackgroundProcesses). Set up Shizuku or Root in Debloat tab for deep force-stop."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (forceStopReady) MangoPalette.Success else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (isRunning) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                isRunning = true
                                progress = 0f
                                val activeMode = if (forceStopReady) privilegeMode else PrivilegeMode.STANDARD
                                val report = ramRepo.optimize(activeMode, executor) { p, label ->
                                    progress = p
                                    statusText = label
                                }
                                lastReport = report
                                memPair = ramRepo.getMemoryInfo()
                                isRunning = false
                                onRecordOperation(
                                    if (forceStopReady) "RAM Force-Stop (${activeMode.label})" else "RAM Boost",
                                    "RAM",
                                    report.appsTargeted,
                                    report.freedBytes,
                                    0
                                )
                                val msg = if (report.freedBytes > 0L) {
                                    "Freed ${FormatUtils.formatBytes(report.freedBytes)} RAM (${report.appsTargeted} apps targeted)"
                                } else {
                                    "Stopped background apps (${report.appsTargeted} targeted)"
                                }
                                onShowMessage(msg)
                            }
                        },
                        enabled = !isRunning,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.RocketLaunch, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                isRunning -> "Optimizing..."
                                forceStopReady -> "Deep Force-Stop RAM (${privilegeMode.label})"
                                else -> "Boost RAM Now"
                            }
                        )
                    }
                }
            }
        }

        lastReport?.let { r ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Last Boost Result",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Before: ${FormatUtils.formatBytes(r.beforeAvailBytes)} free  →  After: ${FormatUtils.formatBytes(r.afterAvailBytes)} free",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Reclaimed: ${FormatUtils.formatBytes(r.freedBytes)} across ${r.appsTargeted} background apps",
                            style = MaterialTheme.typography.labelMedium,
                            color = MangoPalette.Success,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Extra Tips for 4 GB Phones",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Using Shizuku or Root lets FruityDisk force-stop background apps directly. For permanent gains, also disable bloatware in the Debloat tab and check Developer Options.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }.onFailure {
                                    onShowMessage("Enable Developer Options in Settings > About Phone first")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Dev Options")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }.onFailure {
                                    context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Battery Saver")
                        }
                    }
                }
            }
        }
    }
}

private enum class BatchDebloatAction(val label: String) {
    DISABLE("Disable"),
    UNINSTALL("Uninstall (--user 0)"),
    RESTORE("Restore")
}

@Composable
private fun DebloaterTab(
    debloatRepo: DebloaterRepository,
    appRepo: AppManagerRepository,
    shizukuManager: ShizukuManager,
    rootManager: RootManager,
    executor: ElevatedExecutor,
    privilegeMode: PrivilegeMode,
    onUpdatePrivilegeMode: (PrivilegeMode) -> Unit,
    onRecordOperation: suspend (String, String, Int, Long, Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuStatus by shizukuManager.status.collectAsState()
    val rootStatus by rootManager.status.collectAsState()

    var items by remember { mutableStateOf<List<BloatwareEntry>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    var showDisabledOnly by remember { mutableStateOf(false) }

    var pendingBatch by remember { mutableStateOf<Pair<BatchDebloatAction, List<BloatwareEntry>>?>(null) }
    var runningProgress by remember { mutableStateOf<Pair<String, Float>?>(null) }

    fun reloadBloat() {
        scope.launch {
            isScanning = true
            items = debloatRepo.detectInstalledBloatware()
            isScanning = false
        }
    }

    LaunchedEffect(Unit) {
        shizukuManager.refresh()
        reloadBloat()
    }

    val elevatedReady = executor.isReady(privilegeMode)
    val visibleItems = remember(items, showDisabledOnly) {
        if (showDisabledOnly) items.filter { !it.isEnabled } else items
    }
    val selectedEntries = items.filter { selected[it.packageName] == true }

    fun executeBatch(action: BatchDebloatAction, targets: List<BloatwareEntry>) {
        if (!elevatedReady) {
            onShowMessage("Enable ${privilegeMode.label} above first (or select Shizuku / Root)")
            return
        }
        scope.launch {
            var okCount = 0
            var failCount = 0
            targets.forEachIndexed { idx, entry ->
                runningProgress = "${action.label}: ${entry.displayName} (${idx + 1}/${targets.size})" to
                    (idx.toFloat() / targets.size.coerceAtLeast(1))
                val res = when (action) {
                    BatchDebloatAction.DISABLE -> executor.disablePackage(privilegeMode, entry.packageName)
                    BatchDebloatAction.UNINSTALL -> executor.uninstallForUser0(privilegeMode, entry.packageName)
                    BatchDebloatAction.RESTORE -> executor.restorePackage(privilegeMode, entry.packageName)
                }
                if (res.isSuccess) okCount++ else failCount++
            }
            runningProgress = null
            selected.clear()
            onRecordOperation(
                "Debloat ${action.label} (${privilegeMode.label})",
                "Debloat",
                okCount,
                0L,
                failCount
            )
            onShowMessage("${action.label}: $okCount succeeded" + if (failCount > 0) ", $failCount failed" else "")
            reloadBloat()
        }
    }

    runningProgress?.let { (label, frac) ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Applying via ${privilegeMode.label}...") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(progress = { frac.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text(label, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {}
        )
    }

    pendingBatch?.let { (action, targets) ->
        AlertDialog(
            onDismissRequest = { pendingBatch = null },
            title = { Text("${action.label} ${targets.size} app${if (targets.size == 1) "" else "s"}?") },
            text = {
                Text(
                    when (action) {
                        BatchDebloatAction.DISABLE -> "Runs `pm disable-user --user 0` via ${privilegeMode.label}. Apps stop running immediately and can be restored anytime."
                        BatchDebloatAction.UNINSTALL -> "Runs `pm uninstall -k --user 0` via ${privilegeMode.label}. Removes the app for your user (data kept). System apps can be restored later."
                        BatchDebloatAction.RESTORE -> "Re-installs / re-enables the selected apps via ${privilegeMode.label}."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingBatch = null
                        executeBatch(action, targets)
                    },
                    colors = if (action == BatchDebloatAction.UNINSTALL) {
                        ButtonDefaults.buttonColors(containerColor = MangoPalette.Danger)
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    Text(action.label)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBatch = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Active Execution Mode selector
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Active Debloat Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    PrivilegeModeSelector(
                        privilegeMode = privilegeMode,
                        shizukuStatus = shizukuStatus,
                        rootStatus = rootStatus,
                        onSelect = onUpdatePrivilegeMode
                    )
                    Text(
                        text = when {
                            privilegeMode == PrivilegeMode.STANDARD -> "Standard mode opens App Info or copies ADB commands. Enable Shizuku or Root below for one-tap in-app debloating."
                            elevatedReady -> "Ready! One-tap Disable, Uninstall (--user 0), and Restore are active via ${privilegeMode.label}."
                            else -> "${privilegeMode.label} is selected but not ready yet — configure it in its card below."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (elevatedReady) MangoPalette.Success else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Separate SHIZUKU card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Shizuku (No Root)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        StatusPill(
                            text = shizukuStatus.label,
                            color = when (shizukuStatus) {
                                ShizukuStatus.READY -> MangoPalette.Success
                                ShizukuStatus.PERMISSION_REQUIRED -> MangoPalette.Warning
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Text(
                        text = "Runs ADB-shell commands inside FruityDisk using Android Wireless Debugging (no PC or root required on Android 11+).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { shizukuManager.openShizukuOrDownload(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (shizukuStatus == ShizukuStatus.NOT_INSTALLED) "Get Shizuku" else "Open Shizuku")
                        }
                        Button(
                            onClick = {
                                val next = shizukuManager.refresh()
                                when (next) {
                                    ShizukuStatus.READY -> {
                                        onUpdatePrivilegeMode(PrivilegeMode.SHIZUKU)
                                        onShowMessage("Shizuku connected and activated!")
                                    }
                                    ShizukuStatus.PERMISSION_REQUIRED -> {
                                        shizukuManager.requestPermission()
                                    }
                                    ShizukuStatus.NOT_RUNNING -> {
                                        onShowMessage("Shizuku is installed but not running — start it in Shizuku app first")
                                    }
                                    ShizukuStatus.NOT_INSTALLED -> {
                                        onShowMessage("Shizuku app not detected — tap Get Shizuku to install it")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                when (shizukuStatus) {
                                    ShizukuStatus.READY -> "Use Shizuku"
                                    ShizukuStatus.PERMISSION_REQUIRED -> "Grant Access"
                                    else -> "Check Status"
                                }
                            )
                        }
                    }
                }
            }
        }

        // Separate ROOT card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Terminal, contentDescription = null, tint = MangoPalette.Danger)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Root Mode (su)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        StatusPill(
                            text = rootStatus.label,
                            color = when (rootStatus) {
                                RootStatus.GRANTED -> MangoPalette.Success
                                RootStatus.DENIED, RootStatus.NOT_FOUND -> MangoPalette.Danger
                                RootStatus.NOT_CHECKED -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Text(
                        text = "For rooted devices (Magisk / KernelSU). Executes pm disable-user, pm uninstall, pm enable, and am force-stop directly via su.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val res = rootManager.requestRootAccess()
                                if (res == RootStatus.GRANTED) {
                                    onUpdatePrivilegeMode(PrivilegeMode.ROOT)
                                    onShowMessage("Root access granted and activated!")
                                } else {
                                    onShowMessage(res.label)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (rootStatus == RootStatus.GRANTED) MangoPalette.Success else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (rootStatus == RootStatus.GRANTED) "Use Root Mode" else "Check / Request Root")
                    }
                }
            }
        }

        // Batch actions + filter
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${items.size} bloat / tracker apps found",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FilterChip(
                            selected = showDisabledOnly,
                            onClick = { showDisabledOnly = !showDisabledOnly },
                            label = { Text("Disabled") }
                        )
                    }
                    if (selectedEntries.isNotEmpty()) {
                        if (elevatedReady) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { pendingBatch = BatchDebloatAction.DISABLE to selectedEntries },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Disable (${selectedEntries.size})", maxLines = 1)
                                }
                                Button(
                                    onClick = { pendingBatch = BatchDebloatAction.UNINSTALL to selectedEntries },
                                    colors = ButtonDefaults.buttonColors(containerColor = MangoPalette.Danger),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Remove (${selectedEntries.size})", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = { pendingBatch = BatchDebloatAction.RESTORE to selectedEntries },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Restore Selected (${selectedEntries.size})")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val script = debloatRepo.buildAdbDisableScript(selectedEntries.map { it.packageName })
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("FruityDisk ADB Debloat", script))
                                onShowMessage("Copied ADB commands for ${selectedEntries.size} app(s)")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Copy ADB Script (${selectedEntries.size})")
                        }
                    }
                }
            }
        }

        if (isScanning) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        if (!isScanning && visibleItems.isEmpty()) {
            item {
                EmptyStateView(
                    title = if (showDisabledOnly) "No disabled bloatware" else "No known bloatware found",
                    subtitle = if (showDisabledOnly) {
                        "Apps you disable or remove will appear here so you can restore them."
                    } else {
                        "None of the 50+ tracked OEM bloatware, carrier installers, or telemetry packages were detected."
                    }
                )
            }
        } else {
            items(visibleItems, key = { it.packageName }) { entry ->
                val checked = selected[entry.packageName] == true
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selected[entry.packageName] = !checked },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = { selected[entry.packageName] = it })
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${entry.displayName} · ${entry.vendor}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (!entry.isEnabled) {
                                        Spacer(Modifier.width(6.dp))
                                        StatusPill("Disabled", MangoPalette.Success)
                                    }
                                }
                                Text(
                                    text = "${entry.category.label} · RAM: ${entry.ramImpact} · ${entry.packageName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = entry.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
                        )

                        if (elevatedReady) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (entry.isEnabled) {
                                    OutlinedButton(
                                        onClick = { pendingBatch = BatchDebloatAction.DISABLE to listOf(entry) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Disable") }
                                    Button(
                                        onClick = { pendingBatch = BatchDebloatAction.UNINSTALL to listOf(entry) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MangoPalette.Danger),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Remove") }
                                } else {
                                    Button(
                                        onClick = { pendingBatch = BatchDebloatAction.RESTORE to listOf(entry) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MangoPalette.Success),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Restore") }
                                    OutlinedButton(
                                        onClick = {
                                            context.startActivity(PermissionHelper.createAppDetailsIntent(entry.packageName))
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("App Info") }
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        context.startActivity(PermissionHelper.createAppDetailsIntent(entry.packageName))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (entry.isSystemApp) "App Info" else "Details")
                                }
                                if (!entry.isSystemApp) {
                                    Button(
                                        onClick = { appRepo.launchUninstall(entry.packageName) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MangoPalette.Danger),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Uninstall")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyTab(
    scanner: StorageScanner,
    onShowMessage: (String) -> Unit,
    onClearHistory: suspend () -> Unit,
    onRecordOperation: suspend (String, String, Int, Long, Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            PrivacyActionCard(
                title = "Clear Clipboard",
                description = "Wipes any copied text, passwords, or links from the system clipboard.",
                icon = Icons.Outlined.ContentPasteOff,
                buttonLabel = "Clear",
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                    scope.launch { onRecordOperation("Clear Clipboard", "Privacy", 1, 0L, 0) }
                    onShowMessage("Clipboard cleared")
                }
            )
        }
        item {
            PrivacyActionCard(
                title = "Clear FruityDisk Cache",
                description = "Deletes temporary files created by FruityDisk itself.",
                icon = Icons.Outlined.CleaningServices,
                buttonLabel = "Clean",
                onClick = {
                    scope.launch {
                        val freed = scanner.clearAppCache()
                        onRecordOperation("Clear App Cache", "Privacy", 1, freed, 0)
                        onShowMessage("Freed ${FormatUtils.formatBytes(freed)}")
                    }
                }
            )
        }
        item {
            PrivacyActionCard(
                title = "Advertising ID & Privacy Settings",
                description = "Open Android Privacy / Google Ad settings to delete or reset your ad tracking ID and limit data collection.",
                icon = Icons.Outlined.Settings,
                buttonLabel = "Open Privacy Settings",
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_PRIVACY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure {
                        onShowMessage("Privacy settings unavailable on this device")
                    }
                }
            )
        }
        item {
            PrivacyActionCard(
                title = "Clear Operation History",
                description = "Removes all recorded cleanup logs stored inside FruityDisk.",
                icon = Icons.Outlined.History,
                buttonLabel = "Erase",
                onClick = {
                    scope.launch {
                        onClearHistory()
                        onShowMessage("Operation history erased")
                    }
                }
            )
        }
        item {
            PrivacyActionCard(
                title = "Browser & App Data",
                description = "Android sandboxes browser cookies and history. Open Chrome settings to clear site data directly.",
                icon = Icons.Outlined.Settings,
                buttonLabel = "Open Chrome Settings",
                onClick = {
                    runCatching {
                        context.startActivity(PermissionHelper.createAppDetailsIntent("com.android.chrome"))
                    }.onFailure {
                        onShowMessage("Chrome settings unavailable on this device")
                    }
                }
            )
        }
    }
}

@Composable
private fun PrivacyActionCard(
    title: String,
    description: String,
    icon: ImageVector,
    buttonLabel: String,
    onClick: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = onClick) {
                Text(buttonLabel)
            }
        }
    }
}

@Composable
private fun DnsTab(
    shizukuManager: ShizukuManager,
    rootManager: RootManager,
    executor: ElevatedExecutor,
    privilegeMode: PrivilegeMode,
    onUpdatePrivilegeMode: (PrivilegeMode) -> Unit,
    onRecordOperation: suspend (String, String, Int, Long, Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val shizukuStatus by shizukuManager.status.collectAsState()
    val rootStatus by rootManager.status.collectAsState()

    var currentDns by remember { mutableStateOf(DnsRepository.readCurrentDns(context)) }
    var customHostname by remember { mutableStateOf("") }
    var isApplying by remember { mutableStateOf(false) }

    val elevatedReady = executor.isReady(privilegeMode)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                currentDns = DnsRepository.readCurrentDns(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun copyHostname(hostname: String, label: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, hostname))
        onShowMessage("Copied $hostname — paste in Private DNS settings")
    }

    fun applyHostname(hostname: String, label: String) {
        if (!currentDns.isPrivateDnsSupported) {
            onShowMessage("Private DNS requires Android 9 or newer")
            return
        }
        if (!DnsRepository.isValidHostname(hostname)) {
            onShowMessage("Enter a valid DNS hostname (e.g., dns.adguard-dns.com)")
            return
        }
        if (!elevatedReady) {
            copyHostname(hostname, label)
            DnsRepository.openNetworkSettings(context)
            return
        }
        scope.launch {
            isApplying = true
            val res = executor.setPrivateDnsHostname(privilegeMode, hostname)
            currentDns = DnsRepository.readCurrentDns(context)
            isApplying = false
            if (res.isSuccess) {
                onRecordOperation("Set Private DNS: $label", "DNS", 1, 0L, 0)
                onShowMessage("Private DNS set to $hostname")
            } else {
                onShowMessage(res.error.ifBlank { "Failed to apply Private DNS" })
            }
        }
    }

    fun resetDns() {
        if (!currentDns.isPrivateDnsSupported) {
            onShowMessage("Private DNS requires Android 9 or newer")
            return
        }
        if (!elevatedReady) {
            DnsRepository.openNetworkSettings(context)
            onShowMessage("Set Private DNS to Automatic in Network settings")
            return
        }
        scope.launch {
            isApplying = true
            val res = executor.resetPrivateDns(privilegeMode)
            currentDns = DnsRepository.readCurrentDns(context)
            isApplying = false
            if (res.isSuccess) {
                onRecordOperation("Reset Private DNS to Automatic", "DNS", 1, 0L, 0)
                onShowMessage("Private DNS reset to Automatic")
            } else {
                onShowMessage(res.error.ifBlank { "Failed to reset Private DNS" })
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Current Private DNS status card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Private DNS (Ad-Blocker)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(onClick = { currentDns = DnsRepository.readCurrentDns(context) }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh DNS status")
                        }
                    }

                    val activePreset = DnsRepository.presetByHostname(currentDns.specifier)
                    val isAdGuardActive = currentDns.isCustomHostnameActive &&
                        currentDns.specifier.equals(DnsRepository.DEFAULT_ADGUARD_HOSTNAME, ignoreCase = true)

                    Surface(
                        color = if (isAdGuardActive) {
                            MangoPalette.Success.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable AdGuard DNS",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = DnsRepository.DEFAULT_ADGUARD_HOSTNAME +
                                        if (isAdGuardActive) " · Active" else " · Default ad-blocker",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAdGuardActive) MangoPalette.Success else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = isAdGuardActive,
                                enabled = !isApplying && currentDns.isPrivateDnsSupported,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        applyHostname(DnsRepository.DEFAULT_ADGUARD_HOSTNAME, "AdGuard DNS")
                                    } else {
                                        resetDns()
                                    }
                                }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            text = if (currentDns.isCustomHostnameActive) {
                                activePreset?.name ?: "Custom DNS"
                            } else {
                                currentDns.displayLabel
                            },
                            color = when {
                                currentDns.isCustomHostnameActive && (activePreset?.blocksAds == true || activePreset == null) -> MangoPalette.Success
                                currentDns.isCustomHostnameActive -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (currentDns.isCustomHostnameActive) {
                            Text(
                                text = currentDns.specifier.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    PrivilegeModeSelector(
                        privilegeMode = privilegeMode,
                        shizukuStatus = shizukuStatus,
                        rootStatus = rootStatus,
                        onSelect = onUpdatePrivilegeMode
                    )
                    val subtitleText = if (elevatedReady) {
                        "Default: AdGuard DNS. Toggle above for one-tap enable/disable via ${privilegeMode.label}."
                    } else {
                        "Default: AdGuard DNS. Standard mode copies dns.adguard-dns.com and opens Network settings (paste under Private DNS). Enable Shizuku or Root for one-tap toggling."
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (elevatedReady) MangoPalette.Success else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { DnsRepository.openNetworkSettings(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("DNS Settings", maxLines = 1)
                        }
                        if (currentDns.isCustomHostnameActive) {
                            OutlinedButton(
                                onClick = ::resetDns,
                                enabled = !isApplying,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reset Auto", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Recommendation summary
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = MangoPalette.Success)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Which DNS is better?",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "• Best zero-setup ad blocker: AdGuard DNS (dns.adguard-dns.com)\n• Best customizable: NextDNS (create a free account & paste your hostname below)\n• Strongest privacy, no logs: Mullvad DNS (adblock.dns.mullvad.net)\n• Fast alternative: Control D (p2.freedns.controld.com)\n• Note: DNS blocks in-app banners, pop-ups & trackers, not YouTube/Instagram server-side ads. Switch back to Automatic temporarily on hotel/airport Wi-Fi login pages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Custom / NextDNS input card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Custom Hostname (e.g. NextDNS)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        StatusPill("Best Custom", MaterialTheme.colorScheme.primary)
                    }
                    OutlinedTextField(
                        value = customHostname,
                        onValueChange = { customHostname = it },
                        placeholder = { Text("abc123.dns.nextdns.io") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val host = customHostname.trim()
                                if (DnsRepository.isValidHostname(host)) {
                                    copyHostname(host, "Custom DNS")
                                } else {
                                    onShowMessage("Enter a valid hostname first")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        Button(
                            onClick = { applyHostname(customHostname.trim(), "Custom DNS") },
                            enabled = !isApplying && customHostname.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (elevatedReady) "Apply" else "Copy & Open")
                        }
                    }
                }
            }
        }

        // Provider presets
        items(DnsRepository.presets, key = { it.id }) { preset ->
            val isActive = currentDns.isCustomHostnameActive &&
                currentDns.specifier.equals(preset.hostname, ignoreCase = true)
            DnsPresetCard(
                preset = preset,
                isActive = isActive,
                elevatedReady = elevatedReady,
                isApplying = isApplying,
                onCopy = { copyHostname(preset.hostname, preset.name) },
                onApply = { applyHostname(preset.hostname, preset.name) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DnsPresetCard(
    preset: DnsPreset,
    isActive: Boolean,
    elevatedReady: Boolean,
    isApplying: Boolean,
    onCopy: () -> Unit,
    onApply: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (isActive) {
                    StatusPill("Active", MangoPalette.Success)
                } else {
                    preset.badge?.let { badge ->
                        StatusPill(badge.label, MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Text(
                text = preset.hostname,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusPill(
                    text = if (preset.blocksAds) "Ads Blocked" else "No Ad-Block",
                    color = if (preset.blocksAds) MangoPalette.Success else MangoPalette.Warning
                )
                if (preset.blocksTrackers) {
                    StatusPill("Trackers", MangoPalette.Success)
                }
                if (preset.blocksMalware) {
                    StatusPill("Malware", MangoPalette.Info)
                }
                if (preset.blocksAdult) {
                    StatusPill("Family Filter", Color(0xFF8B5CF6))
                }
            }

            Text(
                text = preset.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = preset.bestFor,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCopy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                }
                Button(
                    onClick = onApply,
                    enabled = !isApplying && !isActive,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        when {
                            isActive -> "Active"
                            elevatedReady -> "Apply"
                            else -> "Copy & Open"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MonitorTab(monitorRepo: SystemMonitorRepository) {
    var snapshot by remember { mutableStateOf<SystemSnapshot?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            snapshot = monitorRepo.sample()
            delay(2000L)
        }
    }

    val s = snapshot
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (s != null) {
            item {
                MonitorMetricCard(
                    title = "CPU",
                    value = s.cpuPercent?.let { "${it.toInt()}%" } ?: "${s.cpuCores} cores",
                    subtitle = if (s.cpuPercent != null) {
                        "${s.cpuCores} processor cores · live load"
                    } else {
                        "Android 8+ restricts /proc/stat CPU percentage for apps"
                    },
                    ratio = (s.cpuPercent ?: 0f) / 100f,
                    showBar = s.cpuPercent != null,
                    icon = Icons.Outlined.DeveloperBoard,
                    accent = MangoPalette.Danger
                )
            }
            item {
                MonitorMetricCard(
                    title = "Memory (RAM)",
                    value = "${(s.ramRatio * 100).toInt()}%",
                    subtitle = "${FormatUtils.formatBytes(s.ramUsedBytes)} / ${FormatUtils.formatBytes(s.ramTotalBytes)}",
                    ratio = s.ramRatio,
                    showBar = true,
                    icon = Icons.Outlined.Memory,
                    accent = MangoPalette.Warning
                )
            }
            item {
                MonitorMetricCard(
                    title = "Internal Storage",
                    value = if (s.diskTotalBytes > 0L) "${(s.diskRatio * 100).toInt()}%" else "N/A",
                    subtitle = if (s.diskTotalBytes > 0L) {
                        "${FormatUtils.formatBytes(s.diskUsedBytes)} / ${FormatUtils.formatBytes(s.diskTotalBytes)}"
                    } else {
                        "Unable to read storage volume"
                    },
                    ratio = s.diskRatio,
                    showBar = s.diskTotalBytes > 0L,
                    icon = Icons.Outlined.Storage,
                    accent = MaterialTheme.colorScheme.primary
                )
            }
            item {
                MonitorMetricCard(
                    title = "Battery",
                    value = "${s.batteryPercent}%",
                    subtitle = "${s.batteryStatus} · ${s.batteryTempC}°C · ${s.batteryVoltageMv} mV",
                    ratio = (s.batteryPercent / 100f).coerceIn(0f, 1f),
                    showBar = true,
                    icon = Icons.Outlined.BatteryStd,
                    accent = MangoPalette.Success
                )
            }
            item {
                Text(
                    text = "Updated ${FormatUtils.formatTimestamp(s.timestampMs)} (auto-refreshes every 2s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MonitorMetricCard(
    title: String,
    value: String,
    subtitle: String,
    ratio: Float,
    showBar: Boolean,
    icon: ImageVector,
    accent: Color
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = accent)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (showBar) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemesTab(
    settings: ThemeSettings,
    updateReminderEnabled: Boolean,
    dontShowUpdateAgain: Boolean,
    onUpdateTheme: (ThemeSettings) -> Unit,
    onSetUpdateReminderEnabled: (Boolean) -> Unit,
    onSetDontShowUpdateAgain: (Boolean) -> Unit,
    onUpdateFound: (UpdaterRepository.UpdateCheckResult.UpdateAvailable) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var isCheckingUpdate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Appearance Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.mode == mode,
                                onClick = { onUpdateTheme(settings.copy(mode = mode)) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Follow Wallpaper (Material You)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (supportsDynamic) {
                                    "Adapts app colors dynamically to your wallpaper"
                                } else {
                                    "Requires Android 12 or newer"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.followWallpaper && supportsDynamic,
                            enabled = supportsDynamic,
                            onCheckedChange = { onUpdateTheme(settings.copy(followWallpaper = it)) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Frosted Glass Mode (macOS style)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Translucent frosted cards over an ambient glow backdrop",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.glassMode,
                            onCheckedChange = { onUpdateTheme(settings.copy(glassMode = it)) }
                        )
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Fruit & Classic Themes (${FruitThemes.All.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (settings.followWallpaper && supportsDynamic) {
                        Text(
                            text = "Turn off \"Follow Wallpaper\" above to pick a manual theme.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        maxItemsInEachRow = 4
                    ) {
                        FruitThemes.All.forEach { preset ->
                            val isSelected = !settings.followWallpaper && settings.presetId == preset.id
                            Column(
                                modifier = Modifier
                                    .width(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onUpdateTheme(settings.copy(presetId = preset.id, followWallpaper = false))
                                    }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(preset.primary)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.5f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "App Updates (GitHub)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Check for updates on startup",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (dontShowUpdateAgain) {
                                    "Startup popup silenced via \"Don't remind me\""
                                } else {
                                    "Shows a note on launch when a newer GitHub release exists"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = updateReminderEnabled,
                            onCheckedChange = { enabled ->
                                onSetUpdateReminderEnabled(enabled)
                                if (enabled && dontShowUpdateAgain) {
                                    onSetDontShowUpdateAgain(false)
                                }
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isCheckingUpdate = true
                                    when (val res = UpdaterRepository.checkForUpdate(context)) {
                                        is UpdaterRepository.UpdateCheckResult.UpdateAvailable -> {
                                            onUpdateFound(res)
                                        }
                                        is UpdaterRepository.UpdateCheckResult.UpToDate -> {
                                            onShowMessage("You're up to date (v${res.currentVersion})")
                                        }
                                        UpdaterRepository.UpdateCheckResult.NoReleaseFound -> {
                                            onShowMessage("No GitHub releases published yet")
                                        }
                                        is UpdaterRepository.UpdateCheckResult.Error -> {
                                            onShowMessage("Update check failed: ${res.message}")
                                        }
                                    }
                                    isCheckingUpdate = false
                                }
                            },
                            enabled = !isCheckingUpdate,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isCheckingUpdate) "Checking..." else "Check Now")
                        }
                        if (dontShowUpdateAgain) {
                            TextButton(
                                onClick = {
                                    onSetDontShowUpdateAgain(false)
                                    onSetUpdateReminderEnabled(true)
                                    onShowMessage("Update reminders re-enabled")
                                }
                            ) {
                                Text("Re-enable")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTab(
    history: List<OperationRecord>,
    onClearHistory: suspend () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    if (history.isEmpty()) {
        EmptyStateView(
            title = "No cleanup history yet",
            subtitle = "Every cleanup, duplicate removal, RAM boost, debloat, and privacy wipe will be logged here."
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total freed: ${FormatUtils.formatBytes(history.sumOf { it.freedBytes })}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MangoPalette.Success
                )
                TextButton(onClick = {
                    scope.launch {
                        onClearHistory()
                        onShowMessage("History cleared")
                    }
                }) {
                    Text("Clear all")
                }
            }
        }
        items(history, key = { it.id }) { rec ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rec.action,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${FormatUtils.formatTimestamp(rec.timestampMs)} · ${rec.itemsCount} item(s)" +
                                if (rec.failedCount > 0) " · ${rec.failedCount} failed" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (rec.freedBytes > 0L) "+${FormatUtils.formatBytes(rec.freedBytes)}" else "Done",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MangoPalette.Success
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditsTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val githubUrl = "https://github.com/harry0703/MangoDisk"
    val websiteUrl = "https://mangodisk.app"
    val shizukuUrl = "https://shizuku.rikka.app"

    fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            onShowMessage("No browser available to open link")
        }
    }

    fun copyUrl(url: String, label: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, url))
        onShowMessage("Copied $label to clipboard")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "FruityDisk",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Version 2.2.3 · Android Storage Cleanup & Optimizer",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "An Android disk cleanup, storage analysis, RAM optimization, and Shizuku/Root debloating app inspired by MangoDisk.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Original Project Credit",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "MangoDisk — created by harry0703",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "FruityDisk's feature set and design inspiration come from the open-source MangoDisk desktop project (macOS, Windows, and Linux), licensed under GPL-3.0.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = githubUrl,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { openUrl(githubUrl) }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { openUrl(githubUrl) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("GitHub")
                        }
                        OutlinedButton(
                            onClick = { copyUrl(githubUrl, "MangoDisk GitHub link") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Link")
                        }
                    }
                    OutlinedButton(
                        onClick = { openUrl(websiteUrl) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Visit mangodisk.app")
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Built With",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "• Kotlin & Android SDK (API 24–34)\n• Jetpack Compose & Material Design 3\n• Shizuku API by Rikka (optional no-root ADB mode)\n• Material Icons Extended\n• Kotlin Coroutines\n• Dynamic Color (Material You on Android 12+)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { openUrl(shizukuUrl) }) {
                        Text("About Shizuku")
                    }
                }
            }
        }

        item {
            Text(
                text = "Original MangoDisk © harry0703 · Licensed under GPL-3.0-only",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogsTab(
    debugLoggingEnabled: Boolean,
    onSetDebugLoggingEnabled: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val allEntries by DebugLogger.entries.collectAsState()
    var levelFilter by remember { mutableStateOf<LogLevel?>(null) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(allEntries, levelFilter, query) {
        allEntries.asReversed().filter { entry ->
            val levelOk = levelFilter == null || entry.level == levelFilter
            val queryOk = query.isBlank() ||
                entry.tag.contains(query, ignoreCase = true) ||
                entry.message.contains(query, ignoreCase = true)
            levelOk && queryOk
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "In-App Debug Logger",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${filtered.size} shown · ${allEntries.size} recorded (max 600)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = debugLoggingEnabled,
                        onCheckedChange = { enabled ->
                            onSetDebugLoggingEnabled(enabled)
                            onShowMessage(if (enabled) "Debug logging enabled" else "Debug logging paused")
                        }
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter by tag or message...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = levelFilter == null,
                        onClick = { levelFilter = null },
                        label = { Text("All") }
                    )
                    LogLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = levelFilter == lvl,
                            onClick = { levelFilter = if (levelFilter == lvl) null else lvl },
                            label = { Text(lvl.short) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val report = DebugLogger.formatReport(context, filtered.asReversed())
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("FruityDisk Debug Log", report))
                            onShowMessage("Copied diagnostic log report")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            val ok = DebugLogger.shareLogFile(context, filtered.asReversed())
                            if (!ok) onShowMessage("Unable to share debug log file")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", maxLines = 1)
                    }
                    TextButton(
                        onClick = {
                            DebugLogger.clear()
                            onShowMessage("Logs cleared")
                        },
                        enabled = allEntries.isNotEmpty()
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptyStateView(
                title = "No logs yet",
                subtitle = if (debugLoggingEnabled) {
                    "Run a storage scan or check for updates to capture live diagnostic logs."
                } else {
                    "Debug logging is paused. Turn the switch on above to start capturing logs."
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.id }) { entry ->
                    val badgeColor = when (entry.level) {
                        LogLevel.DEBUG -> MaterialTheme.colorScheme.onSurfaceVariant
                        LogLevel.INFO -> MaterialTheme.colorScheme.primary
                        LogLevel.WARN -> MangoPalette.Warning
                        LogLevel.ERROR -> MangoPalette.Danger
                    }
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(entry.level.short, badgeColor)
                                Text(
                                    text = DebugLogger.formatTimestamp(entry.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = entry.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
