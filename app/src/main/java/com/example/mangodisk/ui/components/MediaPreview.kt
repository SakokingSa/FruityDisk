package com.example.mangodisk.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.util.LruCache
import android.webkit.MimeTypeMap
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.mangodisk.data.DebugLogger
import com.example.mangodisk.storage.FormatUtils
import com.example.mangodisk.ui.theme.MangoPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class MediaKind {
    PHOTO,
    VIDEO,
    FOLDER,
    OTHER
}

data class PreviewTarget(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

private val PHOTO_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif")
private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v")

fun detectMediaKind(path: String, isDirectory: Boolean): MediaKind {
    if (isDirectory) return MediaKind.FOLDER
    val ext = File(path).extension.lowercase(Locale.ROOT)
    return when {
        ext in PHOTO_EXTENSIONS -> MediaKind.PHOTO
        ext in VIDEO_EXTENSIONS -> MediaKind.VIDEO
        else -> MediaKind.OTHER
    }
}

private object MediaThumbnailCache {
    // Cache up to 8 MB of downsampled thumbnails
    private val cache = object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, bitmap)
    }
}

private fun calculateInSampleSize(
    rawWidth: Int,
    rawHeight: Int,
    reqWidth: Int,
    reqHeight: Int
): Int {
    var inSampleSize = 1
    if (rawHeight > reqHeight || rawWidth > reqWidth) {
        val halfHeight = rawHeight / 2
        val halfWidth = rawWidth / 2
        while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize.coerceAtLeast(1)
}

private fun applyExifRotation(path: String, bitmap: Bitmap): Bitmap {
    return try {
        val exif = ExifInterface(path)
        val orientation = exif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) {
            bitmap.recycle()
        }
        rotated
    } catch (_: Exception) {
        bitmap
    }
}

private fun decodeSampledPhoto(path: String, maxDimPx: Int): Pair<Bitmap?, Pair<Int, Int>> {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        // Verify bounds were populated
        val rawW = bounds.outWidth.takeIf { it > 0 } ?: return null to (0 to 0)
        val rawH = bounds.outHeight.takeIf { it > 0 } ?: return null to (0 to 0)

        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(rawW, rawH, maxDimPx, maxDimPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(path, opts) ?: return null to (rawW to rawH)
        val corrected = applyExifRotation(path, decoded)
        corrected to (rawW to rawH)
    } catch (_: Exception) {
        null to (0 to 0)
    }
}

private fun decodeVideoThumbnail(path: String, maxDimPx: Int): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(0L)
            ?: return null
        val maxSide = maxOf(frame.width, frame.height)
        if (maxSide > maxDimPx && maxDimPx > 0) {
            val scale = maxDimPx.toFloat() / maxSide.toFloat()
            val w = (frame.width * scale).toInt().coerceAtLeast(1)
            val h = (frame.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(frame, w, h, true)
            if (scaled !== frame) frame.recycle()
            scaled
        } else {
            frame
        }
    } catch (e: Exception) {
        DebugLogger.e("MediaPreview", "Failed to decode video thumbnail", e)
        null
    } finally {
        try {
            retriever.release()
        } catch (e: Exception) {
            DebugLogger.e("MediaPreview", "Failed to release MediaMetadataRetriever", e)
        }
    }
}

private data class VideoMeta(
    val durationMs: Long,
    val width: Int,
    val height: Int
)

private fun readVideoMeta(path: String): VideoMeta? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        VideoMeta(durationMs = duration, width = width, height = height)
    } catch (e: Exception) {
        DebugLogger.e("MediaPreview", "Failed to read video meta", e)
        null
    } finally {
        try {
            retriever.release()
        } catch (e: Exception) {
            DebugLogger.e("MediaPreview", "Failed to release MediaMetadataRetriever", e)
        }
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "—"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", mins, secs)
    }
}

private data class FolderPreviewChild(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

private data class FolderPreviewData(
    val fileCount: Int,
    val folderCount: Int,
    val photoCount: Int,
    val videoCount: Int,
    val totalSizeBytes: Long,
    val topChildren: List<FolderPreviewChild>
)

private fun loadFolderPreview(dirPath: String, maxDepth: Int = 3): FolderPreviewData {
    val root = File(dirPath)
    if (!root.exists() || !root.isDirectory || !root.canRead()) {
        return FolderPreviewData(0, 0, 0, 0, 0L, emptyList())
    }

    var fileCount = 0
    var folderCount = 0
    var photoCount = 0
    var videoCount = 0
    var totalSize = 0L

    fun walkCountAndSize(dir: File, depth: Int): Long {
        if (depth > maxDepth) return 0L
        val children = try {
            dir.listFiles()
        } catch (_: Exception) {
            null
        } ?: return 0L
        var sum = 0L
        for (child in children) {
            if (child.isDirectory) {
                folderCount++
                sum += walkCountAndSize(child, depth + 1)
            } else if (child.isFile) {
                fileCount++
                val len = child.length()
                sum += len
                totalSize += len
                when (detectMediaKind(child.absolutePath, false)) {
                    MediaKind.PHOTO -> photoCount++
                    MediaKind.VIDEO -> videoCount++
                    else -> Unit
                }
            }
        }
        return sum
    }

    val directChildren = try {
        root.listFiles().orEmpty()
    } catch (_: Exception) {
        emptyArray()
    }

    val topChildren = directChildren.map { c ->
        if (c.isDirectory) {
            folderCount++
            val dirSize = walkCountAndSize(c, 1)
            FolderPreviewChild(
                path = c.absolutePath,
                name = c.name,
                isDirectory = true,
                sizeBytes = dirSize
            )
        } else {
            fileCount++
            val len = c.length()
            totalSize += len
            when (detectMediaKind(c.absolutePath, false)) {
                MediaKind.PHOTO -> photoCount++
                MediaKind.VIDEO -> videoCount++
                else -> Unit
            }
            FolderPreviewChild(
                path = c.absolutePath,
                name = c.name,
                isDirectory = false,
                sizeBytes = len
            )
        }
    }.sortedByDescending { it.sizeBytes }.take(12)

    return FolderPreviewData(
        fileCount = fileCount,
        folderCount = folderCount,
        photoCount = photoCount,
        videoCount = videoCount,
        totalSizeBytes = totalSize,
        topChildren = topChildren
    )
}

fun openFileWithExternalApp(context: Context, path: String): Boolean {
    return try {
        val file = File(path)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val ext = file.extension.lowercase(Locale.ROOT)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

@Composable
fun FileThumbnail(
    path: String,
    isDirectory: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    val kind = remember(path, isDirectory) { detectMediaKind(path, isDirectory) }
    var bitmap by remember(path, kind) { mutableStateOf(MediaThumbnailCache.get(path)) }

    LaunchedEffect(path, kind) {
        if (bitmap != null || (kind != MediaKind.PHOTO && kind != MediaKind.VIDEO)) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val file = File(path)
            if (!file.exists() || !file.canRead()) return@withContext null
            when (kind) {
                MediaKind.PHOTO -> decodeSampledPhoto(path, 192).first
                MediaKind.VIDEO -> decodeVideoThumbnail(path, 192)
                else -> null
            }
        }
        if (loaded != null) {
            MediaThumbnailCache.put(path, loaded)
            bitmap = loaded
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (kind == MediaKind.VIDEO) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayCircleOutline,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else {
            val icon = when (kind) {
                MediaKind.FOLDER -> Icons.Outlined.Folder
                MediaKind.PHOTO -> Icons.Outlined.Image
                MediaKind.VIDEO -> Icons.Outlined.VideoFile
                MediaKind.OTHER -> Icons.AutoMirrored.Outlined.InsertDriveFile
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
fun MediaPreviewDialog(
    target: PreviewTarget,
    onDismiss: () -> Unit,
    onOpenFolder: ((String) -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    var currentTarget by remember(target) { mutableStateOf(target) }
    val kind = remember(currentTarget.path, currentTarget.isDirectory) {
        detectMediaKind(currentTarget.path, currentTarget.isDirectory)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTarget.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentTarget.path,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close preview")
                    }
                }

                Spacer(Modifier.height(8.dp))

                when (kind) {
                    MediaKind.PHOTO -> PhotoPreviewBody(
                        path = currentTarget.path,
                        fallbackSizeBytes = currentTarget.sizeBytes
                    )
                    MediaKind.VIDEO -> VideoPreviewBody(
                        path = currentTarget.path,
                        fallbackSizeBytes = currentTarget.sizeBytes
                    )
                    MediaKind.FOLDER -> FolderPreviewBody(
                        path = currentTarget.path,
                        onPreviewChild = { child ->
                            currentTarget = PreviewTarget(
                                path = child.path,
                                name = child.name,
                                isDirectory = child.isDirectory,
                                sizeBytes = child.sizeBytes
                            )
                        }
                    )
                    MediaKind.OTHER -> OtherFilePreviewBody(
                        path = currentTarget.path,
                        sizeBytes = currentTarget.sizeBytes
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Action row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (kind == MediaKind.FOLDER && onOpenFolder != null) {
                        Button(
                            onClick = {
                                val folderPath = currentTarget.path
                                onDismiss()
                                onOpenFolder(folderPath)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open")
                        }
                    } else if (kind != MediaKind.FOLDER) {
                        OutlinedButton(
                            onClick = {
                                val ok = openFileWithExternalApp(context, currentTarget.path)
                                if (!ok) {
                                    onShowMessage?.invoke("No app available to open this file")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open With")
                        }
                    }

                    if (onDelete != null && currentTarget.path == target.path) {
                        Button(
                            onClick = {
                                onDismiss()
                                onDelete()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MangoPalette.Danger),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoPreviewBody(
    path: String,
    fallbackSizeBytes: Long
) {
    var bitmap by remember(path) { mutableStateOf<Bitmap?>(null) }
    var dimensions by remember(path) { mutableStateOf(0 to 0) }
    var isLoading by remember(path) { mutableStateOf(true) }
    var scale by remember(path) { mutableFloatStateOf(1f) }
    var offsetX by remember(path) { mutableFloatStateOf(0f) }
    var offsetY by remember(path) { mutableFloatStateOf(0f) }

    val fileInfo = remember(path) {
        val f = File(path)
        (if (f.exists()) f.length() else fallbackSizeBytes) to (if (f.exists()) f.lastModified() else 0L)
    }

    LaunchedEffect(path) {
        isLoading = true
        val (bmp, dims) = withContext(Dispatchers.IO) {
            decodeSampledPhoto(path, 1600)
        }
        bitmap = bmp
        dimensions = dims
        isLoading = false
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .pointerInput(path) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.05f) {
                                scale = 1f
                                offsetX = 0f
                                offsetY = 0f
                            } else {
                                scale = 2.5f
                            }
                        }
                    )
                }
                .pointerInput(path) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        if (nextScale > 1f) {
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            when {
                isLoading -> CircularProgressIndicator(color = Color.White)
                bmp != null -> Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )
                else -> Text(
                    text = "Unable to decode image preview",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }

        val (sizeBytes, lastMod) = fileInfo
        val dimText = if (dimensions.first > 0 && dimensions.second > 0) {
            "${dimensions.first} × ${dimensions.second}"
        } else {
            null
        }
        Text(
            text = listOfNotNull(
                FormatUtils.formatBytes(sizeBytes),
                dimText,
                if (lastMod > 0L) FormatUtils.formatDate(lastMod) else null
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Pinch or double-tap to zoom",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun VideoPreviewBody(
    path: String,
    fallbackSizeBytes: Long
) {
    var meta by remember(path) { mutableStateOf<VideoMeta?>(null) }
    var playbackError by remember(path) { mutableStateOf(false) }
    var videoViewRef by remember(path) { mutableStateOf<VideoView?>(null) }

    val fileInfo = remember(path) {
        val f = File(path)
        (if (f.exists()) f.length() else fallbackSizeBytes) to (if (f.exists()) f.lastModified() else 0L)
    }

    LaunchedEffect(path) {
        meta = withContext(Dispatchers.IO) { readVideoMeta(path) }
    }

    DisposableEffect(path) {
        onDispose {
            videoViewRef?.stopPlayback()
            videoViewRef = null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (playbackError) {
                Text(
                    text = "Codec not supported inline — tap Open With",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setOnErrorListener { _, _, _ ->
                                playbackError = true
                                true
                            }
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                start()
                            }
                            runCatching {
                                setVideoPath(path)
                            }.onFailure {
                                playbackError = true
                            }
                            videoViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        val (sizeBytes, lastMod) = fileInfo
        val m = meta
        val resText = if (m != null && m.width > 0 && m.height > 0) "${m.width} × ${m.height}" else null
        val durText = if (m != null && m.durationMs > 0L) formatDuration(m.durationMs) else null
        Text(
            text = listOfNotNull(
                FormatUtils.formatBytes(sizeBytes),
                durText,
                resText,
                if (lastMod > 0L) FormatUtils.formatDate(lastMod) else null
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FolderPreviewBody(
    path: String,
    onPreviewChild: (FolderPreviewChild) -> Unit
) {
    var data by remember(path) { mutableStateOf<FolderPreviewData?>(null) }
    var isLoading by remember(path) { mutableStateOf(true) }

    LaunchedEffect(path) {
        isLoading = true
        data = withContext(Dispatchers.IO) { loadFolderPreview(path) }
        isLoading = false
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val info = data ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PreviewStat("Size", FormatUtils.formatBytes(info.totalSizeBytes))
                PreviewStat("Files", info.fileCount.toString())
                PreviewStat("Folders", info.folderCount.toString())
                PreviewStat("Media", (info.photoCount + info.videoCount).toString())
            }
        }

        if (info.topChildren.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "This folder is empty or unreadable",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text(
                text = "Top items inside (tap to preview)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(info.topChildren, key = { it.path }) { child ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onPreviewChild(child) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FileThumbnail(
                            path = child.path,
                            isDirectory = child.isDirectory,
                            size = 34.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = child.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (child.isDirectory) "Folder" else FormatUtils.formatBytes(child.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun PreviewStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun OtherFilePreviewBody(path: String, sizeBytes: Long) {
    val file = remember(path) { File(path) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.InsertDriveFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = FormatUtils.formatBytes(if (file.exists()) file.length() else sizeBytes),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        if (file.exists() && file.lastModified() > 0L) {
            Text(
                text = "Modified ${FormatUtils.formatDate(file.lastModified())}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "Tap Open With to view this file type in another app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
