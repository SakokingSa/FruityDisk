package com.example.mangodisk.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mangodisk.storage.FormatUtils
import com.example.mangodisk.storage.model.StorageOverview
import com.example.mangodisk.ui.components.GlassCard
import com.example.mangodisk.ui.components.PermissionBanner
import com.example.mangodisk.ui.components.StorageRing
import com.example.mangodisk.ui.components.TreemapItem
import com.example.mangodisk.ui.components.TreemapView
import com.example.mangodisk.ui.theme.MangoPalette

@Composable
fun DashboardScreen(
    overview: StorageOverview?,
    isLoading: Boolean,
    hasStorageAccess: Boolean,
    totalFreedBytes: Long,
    onRequestStorageAccess: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDeepCleanup: () -> Unit,
    onOpenLargeFiles: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenAnalysis: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenRam: () -> Unit,
    onOpenDebloater: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenDns: () -> Unit,
    onOpenMonitor: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenHistory: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!hasStorageAccess) {
            item {
                PermissionBanner(
                    title = "Grant storage access for deep scans",
                    description = "Android requires All Files Access to scan Downloads, large files, duplicates, and folder sizes.",
                    buttonLabel = "Grant Access",
                    onAction = onRequestStorageAccess
                )
            }
        }

        // Storage summary hero card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Device Storage",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (overview != null && overview.totalBytes > 0L) {
                                    "${FormatUtils.formatBytes(overview.freeBytes)} free · via ${overview.source}"
                                } else {
                                    "Calculating..."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalIconButton(onClick = onRefresh, enabled = !isLoading) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh storage")
                        }
                    }

                    if (isLoading) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (overview != null && overview.totalBytes > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StorageRing(
                                usedRatio = overview.usedRatio,
                                centerTitle = "${(overview.usedRatio * 100).toInt()}%",
                                centerSubtitle = "used",
                                size = 116.dp
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatLine("Total", FormatUtils.formatBytes(overview.totalBytes))
                                StatLine("Used", FormatUtils.formatBytes(overview.usedBytes))
                                StatLine("Free", FormatUtils.formatBytes(overview.freeBytes))
                                if (totalFreedBytes > 0L) {
                                    StatLine(
                                        "Freed by app",
                                        FormatUtils.formatBytes(totalFreedBytes),
                                        valueColor = MangoPalette.Success
                                    )
                                }
                            }
                        }
                    } else if (!isLoading) {
                        Text(
                            text = "Unable to read storage stats on this device. Tap Refresh or grant All Files Access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Breakdown treemap
        if (overview != null && overview.breakdown.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Space Distribution",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    TreemapView(
                        items = overview.breakdown.map { slice ->
                            TreemapItem(
                                id = slice.label,
                                label = slice.label,
                                value = slice.bytes,
                                color = MangoPalette.ChartColors[slice.colorIndex % MangoPalette.ChartColors.size]
                            )
                        },
                        height = 156.dp,
                        onItemClick = { onOpenAnalysis() }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        overview.breakdown.take(4).forEach { slice ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            MangoPalette.ChartColors[slice.colorIndex % MangoPalette.ChartColors.size]
                                        )
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = slice.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions grid
        item {
            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    title = "Deep Cleanup",
                    subtitle = "Caches, APKs, logs",
                    icon = Icons.Outlined.CleaningServices,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDeepCleanup
                )
                QuickActionTile(
                    title = "Large Files",
                    subtitle = "Biggest space hogs",
                    icon = Icons.AutoMirrored.Outlined.InsertDriveFile,
                    tint = MangoPalette.Info,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenLargeFiles
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    title = "Duplicates",
                    subtitle = "Exact SHA-256 match",
                    icon = Icons.Outlined.ContentCopy,
                    tint = Color(0xFF8B5CF6),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDuplicates
                )
                QuickActionTile(
                    title = "Space Analysis",
                    subtitle = "Folder treemap",
                    icon = Icons.Outlined.PieChart,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAnalysis
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    title = "RAM Boost",
                    subtitle = "Close background apps",
                    icon = Icons.Outlined.Memory,
                    tint = MangoPalette.Warning,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenRam
                )
                QuickActionTile(
                    title = "Debloater",
                    subtitle = "Stop bloat & trackers",
                    icon = Icons.Outlined.RemoveCircleOutline,
                    tint = MangoPalette.Danger,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDebloater
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    title = "App Manager",
                    subtitle = "Sizes & uninstall",
                    icon = Icons.Outlined.Apps,
                    tint = Color(0xFF0D9488),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenApps
                )
                QuickActionTile(
                    title = "Privacy",
                    subtitle = "Clipboard & traces",
                    icon = Icons.Outlined.Security,
                    tint = Color(0xFFD94662),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPrivacy
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    title = "DNS Ad-Block",
                    subtitle = "AdGuard DNS toggle & more",
                    icon = Icons.Outlined.Dns,
                    tint = Color(0xFF0284C7),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDns
                )
                QuickActionTile(
                    title = "Monitor",
                    subtitle = "Live RAM & battery",
                    icon = Icons.Outlined.Speed,
                    tint = MangoPalette.Brown,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenMonitor
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    title = "Themes & Glass",
                    subtitle = "16 fruit themes + wallpaper",
                    icon = Icons.Outlined.Palette,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenThemes
                )
                QuickActionTile(
                    title = "History",
                    subtitle = "Past cleanups & logs",
                    icon = Icons.Outlined.History,
                    tint = MangoPalette.Success,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenHistory
                )
            }
        }
    }
}

@Composable
private fun StatLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
