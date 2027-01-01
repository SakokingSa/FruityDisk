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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mangodisk.storage.FormatUtils
import com.example.mangodisk.storage.StorageScanner
import com.example.mangodisk.storage.model.DeleteProgress
import com.example.mangodisk.storage.model.FolderAnalysisNode
import com.example.mangodisk.ui.components.ConfirmDeleteDialog
import com.example.mangodisk.ui.components.DeletingProgressDialog
import com.example.mangodisk.ui.components.EmptyStateView
import com.example.mangodisk.ui.components.FileThumbnail
import com.example.mangodisk.ui.components.GlassCard
import com.example.mangodisk.ui.components.MediaPreviewDialog
import com.example.mangodisk.ui.components.PermissionBanner
import com.example.mangodisk.ui.components.PreviewTarget
import com.example.mangodisk.ui.components.TreemapItem
import com.example.mangodisk.ui.components.TreemapView
import com.example.mangodisk.ui.theme.MangoPalette
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AnalysisScreen(
    scanner: StorageScanner,
    hasStorageAccess: Boolean,
    onRequestStorageAccess: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDeleteCompleted: suspend (String, String, Int, Long, Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val rootPath = remember { scanner.rootStorage.absolutePath }
    var currentPath by remember { mutableStateOf(rootPath) }
    var nodes by remember { mutableStateOf<List<FolderAnalysisNode>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<FolderAnalysisNode?>(null) }
    var previewCandidate by remember { mutableStateOf<FolderAnalysisNode?>(null) }
    var deleteProgress by remember { mutableStateOf<DeleteProgress?>(null) }

    fun load(path: String) {
        scope.launch {
            isLoading = true
            nodes = scanner.analyzeDirectory(path)
            isLoading = false
        }
    }

    LaunchedEffect(currentPath, hasStorageAccess) {
        load(currentPath)
    }

    val totalBytes = nodes.sumOf { it.sizeBytes }.coerceAtLeast(1L)

    deleteProgress?.let { DeletingProgressDialog(it) }

    previewCandidate?.let { target ->
        MediaPreviewDialog(
            target = PreviewTarget(
                path = target.path,
                name = target.name,
                isDirectory = target.isDirectory,
                sizeBytes = target.sizeBytes
            ),
            onDismiss = { previewCandidate = null },
            onOpenFolder = { folderPath -> currentPath = folderPath },
            onDelete = { deleteCandidate = target },
            onShowMessage = onShowMessage
        )
    }

    deleteCandidate?.let { target ->
        ConfirmDeleteDialog(
            count = 1,
            totalBytes = target.sizeBytes,
            onConfirm = {
                deleteCandidate = null
                scope.launch {
                    deleteProgress = DeleteProgress(0, 1, target.name, 0L)
                    val report = scanner.deletePaths(listOf(target.path)) { p -> deleteProgress = p }
                    deleteProgress = null
                    onDeleteCompleted("Space Analysis Delete", "Analysis", report.deletedCount, report.freedBytes, report.failedPaths.size)
                    load(currentPath)
                }
            },
            onDismiss = { deleteCandidate = null }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasStorageAccess) {
            PermissionBanner(
                title = "Grant storage access to inspect folders",
                description = "All Files Access is needed to measure folder sizes and browse your storage treemap.",
                buttonLabel = "Grant Access",
                onAction = onRequestStorageAccess,
                modifier = Modifier.padding(16.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val canGoUp = currentPath != rootPath
            IconButton(
                onClick = {
                    val parent = File(currentPath).parentFile?.absolutePath
                    if (parent != null && parent.startsWith(rootPath)) currentPath = parent
                },
                enabled = canGoUp
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Up")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (currentPath == rootPath) "Internal Storage" else File(currentPath).name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentPath,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (nodes.isNotEmpty()) {
            TreemapView(
                items = nodes.mapIndexed { idx, node ->
                    TreemapItem(
                        id = node.path,
                        label = node.name,
                        value = node.sizeBytes,
                        color = MangoPalette.ChartColors[idx % MangoPalette.ChartColors.size]
                    )
                },
                height = 190.dp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                onItemClick = { clicked ->
                    val target = nodes.firstOrNull { it.path == clicked.id }
                    if (target != null) {
                        if (target.isDirectory) {
                            currentPath = target.path
                        } else {
                            previewCandidate = target
                        }
                    }
                }
            )
        }

        if (!isLoading && nodes.isEmpty()) {
            EmptyStateView(
                title = "Empty or inaccessible folder",
                subtitle = "Try returning up a level or enabling All Files Access.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(nodes, key = { _, node -> node.path }) { idx, node ->
                    val ratio = (node.sizeBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
                    val color = MangoPalette.ChartColors[idx % MangoPalette.ChartColors.size]

                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (node.isDirectory) {
                                    currentPath = node.path
                                } else {
                                    previewCandidate = node
                                }
                            },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FileThumbnail(
                                    path = node.path,
                                    isDirectory = node.isDirectory,
                                    size = 38.dp,
                                    tint = color
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = node.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (node.isDirectory) {
                                            "${node.childCount} items · ${(ratio * 100).toInt()}%"
                                        } else {
                                            "File · ${(ratio * 100).toInt()}%"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = FormatUtils.formatBytes(node.sizeBytes),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                IconButton(onClick = { previewCandidate = node }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Visibility,
                                        contentDescription = "Preview",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { deleteCandidate = node }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth(),
                                color = color,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
