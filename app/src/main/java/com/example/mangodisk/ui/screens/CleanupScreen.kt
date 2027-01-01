package com.example.mangodisk.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mangodisk.storage.FormatUtils
import com.example.mangodisk.storage.StorageScanner
import com.example.mangodisk.storage.model.CleanupCategory
import com.example.mangodisk.storage.model.CleanupItem
import com.example.mangodisk.storage.model.DeleteProgress
import com.example.mangodisk.storage.model.DuplicateGroup
import com.example.mangodisk.storage.model.FileEntry
import com.example.mangodisk.storage.model.RiskLevel
import com.example.mangodisk.ui.components.ConfirmDeleteDialog
import com.example.mangodisk.ui.components.DeletingProgressDialog
import com.example.mangodisk.ui.components.EmptyStateView
import com.example.mangodisk.ui.components.FileThumbnail
import com.example.mangodisk.ui.components.GlassCard
import com.example.mangodisk.ui.components.MediaKind
import com.example.mangodisk.ui.components.MediaPreviewDialog
import com.example.mangodisk.ui.components.PermissionBanner
import com.example.mangodisk.ui.components.PreviewTarget
import com.example.mangodisk.ui.components.RiskBadge
import com.example.mangodisk.ui.components.detectMediaKind
import com.example.mangodisk.ui.theme.MangoPalette
import kotlinx.coroutines.launch

@Composable
fun CleanupScreen(
    scanner: StorageScanner,
    initialSubTab: Int,
    navToken: Int,
    hasStorageAccess: Boolean,
    onRequestStorageAccess: () -> Unit,
    onShowMessage: (String) -> Unit,
    onCleanupCompleted: suspend (action: String, category: String, count: Int, freedBytes: Long, failed: Int) -> Unit
) {
    var selectedTab by remember(initialSubTab, navToken) { mutableStateOf(initialSubTab) }
    val tabs = listOf("Deep Cleanup", "Large Files", "Duplicates")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        if (!hasStorageAccess) {
            PermissionBanner(
                title = "Storage access needed",
                description = "Grant All Files Access so FruityDisk can scan and remove files across shared storage.",
                buttonLabel = "Grant Access",
                onAction = onRequestStorageAccess,
                modifier = Modifier.padding(16.dp)
            )
        }

        when (selectedTab) {
            0 -> DeepCleanupTab(scanner, onShowMessage, onCleanupCompleted)
            1 -> LargeFilesTab(scanner, onShowMessage, onCleanupCompleted)
            2 -> DuplicatesTab(scanner, onShowMessage, onCleanupCompleted)
        }
    }
}

@Composable
private fun DeepCleanupTab(
    scanner: StorageScanner,
    onShowMessage: (String) -> Unit,
    onCleanupCompleted: suspend (String, String, Int, Long, Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<CleanupItem>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var hasScanned by remember { mutableStateOf(false) }
    var filterCategory by remember { mutableStateOf<CleanupCategory?>(null) }
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    var showConfirm by remember { mutableStateOf(false) }
    var previewItem by remember { mutableStateOf<CleanupItem?>(null) }
    var deleteProgress by remember { mutableStateOf<DeleteProgress?>(null) }

    fun runScan() {
        scope.launch {
            isScanning = true
            val found = scanner.scanDeepCleanup()
            items = found
            selected.clear()
            found.filter { it.category.riskLevel == RiskLevel.LOW }.forEach { selected[it.path] = true }
            hasScanned = true
            isScanning = false
        }
    }

    LaunchedEffect(Unit) {
        if (!hasScanned) runScan()
    }

    val visibleItems = remember(items, filterCategory) {
        if (filterCategory == null) items else items.filter { it.category == filterCategory }
    }
    val selectedItems = items.filter { selected[it.path] == true }
    val selectedBytes = selectedItems.sumOf { it.sizeBytes }

    deleteProgress?.let { DeletingProgressDialog(it) }

    previewItem?.let { item ->
        MediaPreviewDialog(
            target = PreviewTarget(
                path = item.path,
                name = item.name,
                isDirectory = item.isDirectory,
                sizeBytes = item.sizeBytes
            ),
            onDismiss = { previewItem = null },
            onShowMessage = onShowMessage
        )
    }

    if (showConfirm) {
        ConfirmDeleteDialog(
            count = selectedItems.size,
            totalBytes = selectedBytes,
            onConfirm = {
                showConfirm = false
                scope.launch {
                    val paths = selectedItems.map { it.path }
                    deleteProgress = DeleteProgress(0, paths.size, "Preparing...", 0L)
                    val report = scanner.deletePaths(paths) { p -> deleteProgress = p }
                    deleteProgress = null
                    onCleanupCompleted("Deep Cleanup", "Cleanup", report.deletedCount, report.freedBytes, report.failedPaths.size)
                    runScan()
                }
            },
            onDismiss = { showConfirm = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${items.size} items found",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Total: ${FormatUtils.formatBytes(items.sumOf { it.sizeBytes })}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                if (items.isNotEmpty()) {
                    TextButton(onClick = {
                        val allLow = items.filter { it.category.riskLevel == RiskLevel.LOW }
                        selected.clear()
                        allLow.forEach { selected[it.path] = true }
                    }) { Text("Safe only") }
                }
                OutlinedButton(onClick = ::runScan, enabled = !isScanning) {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Scan")
                }
            }
        }

        if (isScanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        val categoriesPresent = items.map { it.category }.distinct()
        if (categoriesPresent.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filterCategory == null,
                        onClick = { filterCategory = null },
                        label = { Text("All (${items.size})") }
                    )
                }
                items(categoriesPresent) { cat ->
                    FilterChip(
                        selected = filterCategory == cat,
                        onClick = { filterCategory = if (filterCategory == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        if (!isScanning && visibleItems.isEmpty()) {
            EmptyStateView(
                title = "All clean",
                subtitle = "No matching cache, log, installer, or artifact items were found.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleItems, key = { it.path }) { item ->
                    val checked = selected[item.path] == true
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected[item.path] = !checked },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { selected[item.path] = it })
                            val itemKind = remember(item.path, item.isDirectory) {
                                detectMediaKind(item.path, item.isDirectory)
                            }
                            if (itemKind == MediaKind.PHOTO || itemKind == MediaKind.VIDEO) {
                                FileThumbnail(
                                    path = item.path,
                                    isDirectory = item.isDirectory,
                                    modifier = Modifier.clickable { previewItem = item }
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    RiskBadge(item.category.riskLevel)
                                }
                                Text(
                                    text = "${item.category.label} · ${item.detail}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = FormatUtils.formatBytes(item.sizeBytes),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (item.isDirectory || itemKind == MediaKind.PHOTO || itemKind == MediaKind.VIDEO) {
                                IconButton(onClick = { previewItem = item }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Visibility,
                                        contentDescription = "Preview"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedItems.isNotEmpty()) {
            ActionBar(
                summary = "${selectedItems.size} selected · ${FormatUtils.formatBytes(selectedBytes)}",
                buttonLabel = "Clean Now",
                onClick = { showConfirm = true }
            )
        }
    }
}

@Composable
private fun LargeFilesTab(
    scanner: StorageScanner,
    onShowMessage: (String) -> Unit,
    onCleanupCompleted: suspend (String, String, Int, Long, Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val thresholds = listOf(10L to "10 MB+", 25L to "25 MB+", 50L to "50 MB+", 100L to "100 MB+")
    var minMb by remember { mutableLongStateOf(25L) }
    var files by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    var showConfirm by remember { mutableStateOf(false) }
    var previewFile by remember { mutableStateOf<FileEntry?>(null) }
    var deleteProgress by remember { mutableStateOf<DeleteProgress?>(null) }

    fun runScan(thresholdMb: Long) {
        scope.launch {
            isScanning = true
            selected.clear()
            files = scanner.scanLargeFiles(thresholdMb * 1024L * 1024L)
            isScanning = false
        }
    }

    LaunchedEffect(minMb) { runScan(minMb) }

    val selectedFiles = files.filter { selected[it.path] == true }
    val selectedBytes = selectedFiles.sumOf { it.sizeBytes }

    deleteProgress?.let { DeletingProgressDialog(it) }

    previewFile?.let { f ->
        MediaPreviewDialog(
            target = PreviewTarget(
                path = f.path,
                name = f.name,
                isDirectory = false,
                sizeBytes = f.sizeBytes
            ),
            onDismiss = { previewFile = null },
            onShowMessage = onShowMessage
        )
    }

    if (showConfirm) {
        ConfirmDeleteDialog(
            count = selectedFiles.size,
            totalBytes = selectedBytes,
            onConfirm = {
                showConfirm = false
                scope.launch {
                    val paths = selectedFiles.map { it.path }
                    deleteProgress = DeleteProgress(0, paths.size, "Preparing...", 0L)
                    val report = scanner.deletePaths(paths) { p -> deleteProgress = p }
                    deleteProgress = null
                    onCleanupCompleted("Large File Cleanup", "Large Files", report.deletedCount, report.freedBytes, report.failedPaths.size)
                    runScan(minMb)
                }
            },
            onDismiss = { showConfirm = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier.padding(top = 10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(thresholds) { (mb, label) ->
                FilterChip(
                    selected = minMb == mb,
                    onClick = { minMb = mb },
                    label = { Text(label) }
                )
            }
        }

        if (isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )
        }

        if (!isScanning && files.isEmpty()) {
            EmptyStateView(
                title = "No large files found",
                subtitle = "Try lowering the size threshold or granting All Files Access.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(files, key = { it.path }) { f ->
                    val checked = selected[f.path] == true
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected[f.path] = !checked },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { selected[f.path] = it })
                            FileThumbnail(
                                path = f.path,
                                isDirectory = false,
                                modifier = Modifier.clickable { previewFile = f }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = f.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${FormatUtils.formatDate(f.lastModified)} · ${f.path}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = FormatUtils.formatBytes(f.sizeBytes),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { previewFile = f }) {
                                Icon(
                                    imageVector = Icons.Outlined.Visibility,
                                    contentDescription = "Preview"
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedFiles.isNotEmpty()) {
            ActionBar(
                summary = "${selectedFiles.size} selected · ${FormatUtils.formatBytes(selectedBytes)}",
                buttonLabel = "Delete",
                onClick = { showConfirm = true }
            )
        }
    }
}

@Composable
private fun DuplicatesTab(
    scanner: StorageScanner,
    onShowMessage: (String) -> Unit,
    onCleanupCompleted: suspend (String, String, Int, Long, Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var hasScanned by remember { mutableStateOf(false) }
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    var showConfirm by remember { mutableStateOf(false) }
    var previewFile by remember { mutableStateOf<FileEntry?>(null) }
    var deleteProgress by remember { mutableStateOf<DeleteProgress?>(null) }

    fun runScan() {
        scope.launch {
            isScanning = true
            selected.clear()
            groups = scanner.scanDuplicateFiles()
            hasScanned = true
            isScanning = false
        }
    }

    fun smartSelect() {
        selected.clear()
        groups.forEach { group ->
            group.files.drop(1).forEach { selected[it.path] = true }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasScanned) runScan()
    }

    val allFiles = remember(groups) { groups.flatMap { it.files } }
    val selectedFiles = allFiles.filter { selected[it.path] == true }
    val selectedBytes = selectedFiles.sumOf { it.sizeBytes }

    deleteProgress?.let { DeletingProgressDialog(it) }

    previewFile?.let { f ->
        MediaPreviewDialog(
            target = PreviewTarget(
                path = f.path,
                name = f.name,
                isDirectory = false,
                sizeBytes = f.sizeBytes
            ),
            onDismiss = { previewFile = null },
            onShowMessage = onShowMessage
        )
    }

    if (showConfirm) {
        ConfirmDeleteDialog(
            count = selectedFiles.size,
            totalBytes = selectedBytes,
            onConfirm = {
                showConfirm = false
                scope.launch {
                    val paths = selectedFiles.map { it.path }
                    deleteProgress = DeleteProgress(0, paths.size, "Preparing...", 0L)
                    val report = scanner.deletePaths(paths) { p -> deleteProgress = p }
                    deleteProgress = null
                    onCleanupCompleted("Duplicate Cleanup", "Duplicates", report.deletedCount, report.freedBytes, report.failedPaths.size)
                    runScan()
                }
            },
            onDismiss = { showConfirm = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${groups.size} duplicate groups",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Reclaimable: ${FormatUtils.formatBytes(groups.sumOf { it.wastedBytes })}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (groups.isNotEmpty()) {
                    OutlinedButton(onClick = ::smartSelect) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Smart")
                    }
                }
                OutlinedButton(onClick = ::runScan, enabled = !isScanning) {
                    Text("Scan")
                }
            }
        }

        if (isScanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (!isScanning && groups.isEmpty()) {
            EmptyStateView(
                title = "No exact duplicates found",
                subtitle = "FruityDisk compares file sizes and SHA-256 content hashes to detect exact duplicates (100 KB+).",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(groups, key = { it.hash }) { group ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${group.files.size} identical copies",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${FormatUtils.formatBytes(group.sizeBytes)} each",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            group.files.forEachIndexed { idx, file ->
                                val checked = selected[file.path] == true
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selected[file.path] = !checked }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { selected[file.path] = it }
                                    )
                                    FileThumbnail(
                                        path = file.path,
                                        isDirectory = false,
                                        size = 34.dp,
                                        modifier = Modifier.clickable { previewFile = file }
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (idx == 0) "${file.name} (oldest)" else file.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = file.path,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { previewFile = file }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Visibility,
                                            contentDescription = "Preview"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedFiles.isNotEmpty()) {
            ActionBar(
                summary = "${selectedFiles.size} selected · ${FormatUtils.formatBytes(selectedBytes)}",
                buttonLabel = "Remove Copies",
                onClick = { showConfirm = true }
            )
        }
    }
}

@Composable
private fun ActionBar(
    summary: String,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = MangoPalette.Danger)
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(buttonLabel)
            }
        }
    }
}
