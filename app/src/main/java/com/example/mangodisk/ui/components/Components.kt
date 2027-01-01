package com.example.mangodisk.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mangodisk.storage.FormatUtils
import com.example.mangodisk.storage.model.DeleteProgress
import com.example.mangodisk.storage.model.RiskLevel
import com.example.mangodisk.ui.theme.LocalGlassMode
import com.example.mangodisk.ui.theme.LocalIsDarkTheme
import com.example.mangodisk.ui.theme.MangoPalette

data class TreemapItem(
    val id: String,
    val label: String,
    val value: Long,
    val color: Color
)

private data class TreemapRect(
    val item: TreemapItem,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
)

/**
 * macOS-inspired frosted translucent backdrop when Glass mode is enabled.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isGlass = LocalGlassMode.current
    val isDark = LocalIsDarkTheme.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    if (!isGlass) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            content = content
        )
    } else {
        val baseColors = if (isDark) {
            listOf(
                Color(0xFF0E131D),
                Color(0xFF151A28),
                Color(0xFF0D141C)
            )
        } else {
            listOf(
                Color(0xFFE9EEF7),
                Color(0xFFF6F1F8),
                Color(0xFFE4F0F3)
            )
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Brush.linearGradient(baseColors))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = if (isDark) 0.36f else 0.28f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.12f),
                        radius = size.width * 0.72f
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.12f),
                    radius = size.width * 0.72f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = if (isDark) 0.30f else 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.45f),
                        radius = size.width * 0.65f
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.45f),
                    radius = size.width * 0.65f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = if (isDark) 0.22f else 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.35f, size.height * 0.88f),
                        radius = size.width * 0.70f
                    ),
                    center = Offset(size.width * 0.35f, size.height * 0.88f),
                    radius = size.width * 0.70f
                )
            }
            content()
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val isGlass = LocalGlassMode.current
    val isDark = LocalIsDarkTheme.current
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (isGlass) {
            BorderStroke(
                width = 1.dp,
                color = if (isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.75f)
            )
        } else {
            null
        },
        elevation = CardDefaults.cardElevation(defaultElevation = if (isGlass) 0.dp else 1.dp),
        content = content
    )
}

@Composable
fun StorageRing(
    usedRatio: Float,
    centerTitle: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier,
    size: Dp = 120.dp
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val activeColor = when {
        usedRatio >= 0.9f -> MangoPalette.Danger
        usedRatio >= 0.75f -> MangoPalette.Warning
        else -> primary
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = 360f * usedRatio.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TreemapView(
    items: List<TreemapItem>,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    onItemClick: ((TreemapItem) -> Unit)? = null
) {
    val positiveItems = remember(items) {
        items.filter { it.value > 0L }.sortedByDescending { it.value }.take(12)
    }
    val rects = remember { mutableListOf<TreemapRect>() }
    val bgColor = MaterialTheme.colorScheme.surfaceVariant

    if (positiveItems.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(14.dp))
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No storage items to visualize",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .pointerInput(positiveItems, onItemClick) {
                if (onItemClick != null) {
                    detectTapGestures { offset ->
                        val hit = rects.firstOrNull { r ->
                            offset.x >= r.x && offset.x <= r.x + r.w &&
                                offset.y >= r.y && offset.y <= r.y + r.h
                        }
                        if (hit != null) onItemClick(hit.item)
                    }
                }
            }
    ) {
        val gap = 3.dp.toPx()
        val computed = mutableListOf<TreemapRect>()
        sliceAndDice(positiveItems, 0f, 0f, size.width, size.height, computed)
        rects.clear()
        rects.addAll(computed)

        val textPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.WHITE
            textSize = 11.sp.toPx()
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val subPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.argb(225, 255, 255, 255)
            textSize = 9.sp.toPx()
        }

        computed.forEach { r ->
            val rx = r.x + gap / 2f
            val ry = r.y + gap / 2f
            val rw = (r.w - gap).coerceAtLeast(1f)
            val rh = (r.h - gap).coerceAtLeast(1f)

            drawRoundRect(
                color = r.item.color,
                topLeft = Offset(rx, ry),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )

            if (rw > 60.dp.toPx() && rh > 34.dp.toPx()) {
                val pad = 7.dp.toPx()
                val maxChars = ((rw - pad * 2) / 6.5.dp.toPx()).toInt().coerceAtLeast(3)
                val label = if (r.item.label.length > maxChars) {
                    r.item.label.take(maxChars - 1) + "…"
                } else {
                    r.item.label
                }
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    rx + pad,
                    ry + pad + textPaint.textSize,
                    textPaint
                )
                if (rh > 48.dp.toPx()) {
                    drawContext.canvas.nativeCanvas.drawText(
                        FormatUtils.formatBytes(r.item.value),
                        rx + pad,
                        ry + pad + textPaint.textSize + subPaint.textSize + 3.dp.toPx(),
                        subPaint
                    )
                }
            }
        }
    }
}

private fun sliceAndDice(
    items: List<TreemapItem>,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    out: MutableList<TreemapRect>
) {
    if (items.isEmpty() || w <= 0f || h <= 0f) return
    if (items.size == 1) {
        out.add(TreemapRect(items.first(), x, y, w, h))
        return
    }
    val total = items.sumOf { it.value }.toDouble()
    if (total <= 0.0) return

    var acc = 0.0
    var splitIndex = 0
    for (i in 0 until items.lastIndex) {
        acc += items[i].value
        splitIndex = i + 1
        if (acc >= total * 0.5) break
    }
    val first = items.subList(0, splitIndex)
    val second = items.subList(splitIndex, items.size)
    val ratio = (first.sumOf { it.value }.toDouble() / total).toFloat().coerceIn(0.05f, 0.95f)

    if (w >= h) {
        val w1 = w * ratio
        sliceAndDice(first, x, y, w1, h, out)
        sliceAndDice(second, x + w1, y, w - w1, h, out)
    } else {
        val h1 = h * ratio
        sliceAndDice(first, x, y, w, h1, out)
        sliceAndDice(second, x, y + h1, w, h - h1, out)
    }
}

@Composable
fun PermissionBanner(
    title: String,
    description: String,
    buttonLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(buttonLabel)
            }
        }
    }
}

@Composable
fun RiskBadge(risk: RiskLevel) {
    val (bg, fg) = when (risk) {
        RiskLevel.LOW -> MangoPalette.Success.copy(alpha = 0.14f) to MangoPalette.Success
        RiskLevel.MEDIUM -> MangoPalette.Warning.copy(alpha = 0.16f) to MangoPalette.Warning
        RiskLevel.HIGH -> MangoPalette.Danger.copy(alpha = 0.14f) to MangoPalette.Danger
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = risk.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun EmptyStateView(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.FolderOpen,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ConfirmDeleteDialog(
    count: Int,
    totalBytes: Long,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete $count item${if (count == 1) "" else "s"}?") },
        text = {
            Text(
                "This permanently removes ${FormatUtils.formatBytes(totalBytes)} from your device. This action cannot be undone."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MangoPalette.Danger)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DeletingProgressDialog(progress: DeleteProgress) {
    AlertDialog(
        onDismissRequest = { /* Modal while deleting */ },
        title = { Text("Deleting files...") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${progress.current} / ${progress.total}  (${(progress.fraction * 100).toInt()}%)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = progress.currentName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Freed so far: ${FormatUtils.formatBytes(progress.freedBytesSoFar)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MangoPalette.Success,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = {}
    )
}
