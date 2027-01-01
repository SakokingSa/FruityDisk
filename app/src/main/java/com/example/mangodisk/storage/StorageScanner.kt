package com.example.mangodisk.storage

import android.app.usage.StorageStatsManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import com.example.mangodisk.data.DebugLogger
import com.example.mangodisk.storage.model.CategorySlice
import com.example.mangodisk.storage.model.CleanupCategory
import com.example.mangodisk.storage.model.CleanupItem
import com.example.mangodisk.storage.model.DeleteProgress
import com.example.mangodisk.storage.model.DeleteReport
import com.example.mangodisk.storage.model.DuplicateGroup
import com.example.mangodisk.storage.model.FileEntry
import com.example.mangodisk.storage.model.FolderAnalysisNode
import com.example.mangodisk.storage.model.StorageOverview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale

class StorageScanner(private val context: Context) {

    companion object {
        private const val DEBUG_TAG = "FruityDisk-Scanner"

        fun onLog(section: String, message: String) {
            DebugLogger.d(DEBUG_TAG, "$section: $message")
        }
    }

    val rootStorage: File
        get() = Environment.getExternalStorageDirectory()

    /**
     * Multi-API disk space probe so devices that report 0 or throw on one path
     * still get accurate total / free / used storage numbers.
     */
    fun readDiskStats(): Triple<Long, Long, String> {
        // 1. StorageStatsManager (API 26+) — matches Android Settings > Storage exactly
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
                if (ssm != null) {
                    val total = ssm.getTotalBytes(StorageManager.UUID_DEFAULT)
                    val free = ssm.getFreeBytes(StorageManager.UUID_DEFAULT)
                    if (total > 0L && free >= 0L) {
                        return Triple(total, free.coerceAtMost(total), "StorageStats")
                    }
                }
            } catch (e: Exception) {
                DebugLogger.w(DEBUG_TAG, "readDiskStats StorageStatsManager failed: ${e.message}")
            }
        }

        // 2. StatFs fallbacks covering OEM variations
        val candidates = listOfNotNull(
            runCatching { Environment.getDataDirectory() }.getOrNull() to "DataDir",
            runCatching { context.filesDir }.getOrNull() to "FilesDir",
            runCatching { Environment.getExternalStorageDirectory() }.getOrNull() to "ExternalStorage",
            runCatching { context.getExternalFilesDir(null) }.getOrNull() to "ExternalFilesDir"
        )
        for ((dir, label) in candidates) {
            if (dir == null) continue
            try {
                val stat = StatFs(dir.path)
                val total = stat.blockCountLong * stat.blockSizeLong
                val free = stat.availableBlocksLong * stat.blockSizeLong
                if (total > 0L) {
                    onLog("readDiskStats", "using $label (${dir.path}) total=$total free=$free")
                    return Triple(total, free.coerceIn(0L, total), label)
                }
            } catch (e: Exception) {
                DebugLogger.w(DEBUG_TAG, "readDiskStats StatFs($label) failed: ${e.message}")
            }
        }

        // 3. Java File fallback
        val f = runCatching { Environment.getDataDirectory() }.getOrNull() ?: context.filesDir
        val total = f.totalSpace
        val free = f.usableSpace.coerceIn(0L, total.coerceAtLeast(0L))
        DebugLogger.w(DEBUG_TAG, "readDiskStats fell back to FileSpace (${f.path}) total=$total free=$free")
        return Triple(total, free, "FileSpace")
    }

    suspend fun getStorageOverview(): StorageOverview = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val (total, free, source) = readDiskStats()
        val used = (total - free).coerceAtLeast(0L)

        val images = queryMediaSize(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        val videos = queryMediaSize(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        val audio = queryMediaSize(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        val downloads = safeDirSize(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            maxDepth = 5
        )
        val known = images + videos + audio + downloads
        val appsAndOther = (used - known).coerceAtLeast(0L)
        onLog(
            "getStorageOverview",
            "total=$total used=$used free=$free source=$source images=$images videos=$videos audio=$audio downloads=$downloads other=$appsAndOther (${System.currentTimeMillis() - startMs}ms)"
        )

        val slices = buildList {
            if (appsAndOther > 0L) add(CategorySlice("Apps & System", appsAndOther, 0))
            if (videos > 0L) add(CategorySlice("Videos", videos, 1))
            if (images > 0L) add(CategorySlice("Photos", images, 2))
            if (downloads > 0L) add(CategorySlice("Downloads", downloads, 3))
            if (audio > 0L) add(CategorySlice("Audio", audio, 4))
            if (free > 0L) add(CategorySlice("Free", free, 7))
        }

        StorageOverview(
            totalBytes = total,
            usedBytes = used,
            freeBytes = free,
            breakdown = slices,
            source = source
        )
    }

    suspend fun scanDeepCleanup(): List<CleanupItem> = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val results = mutableListOf<CleanupItem>()
        val root = rootStorage
        onLog("scanDeepCleanup", "start root=${root.absolutePath} exists=${root.exists()} canRead=${root.canRead()} hasAllFiles=${PermissionHelper.hasStorageAccess(context)}")

        // 1. FruityDisk's own internal & external cache
        listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { cache ->
            val size = safeDirSize(cache, maxDepth = 4)
            if (size > 0L) {
                results.add(
                    CleanupItem(
                        path = cache.absolutePath,
                        name = if (cache == context.cacheDir) "FruityDisk Cache" else "FruityDisk External Cache",
                        sizeBytes = size,
                        category = CleanupCategory.APP_CACHE,
                        detail = "Temporary app cache that can be rebuilt",
                        isDirectory = true
                    )
                )
            }
        }

        if (!root.exists() || !root.canRead()) {
            DebugLogger.w(DEBUG_TAG, "scanDeepCleanup: root storage unreadable (${root.absolutePath}), returning ${results.size} app cache item(s)")
            return@withContext results.sortedByDescending { it.sizeBytes }
        }

        // 2. Thumbnails
        val thumbCandidates = listOf(
            File(root, "DCIM/.thumbnails"),
            File(root, "Pictures/.thumbnails"),
            File(root, "Movies/.thumbnails")
        )
        thumbCandidates.forEach { dir ->
            if (dir.exists() && dir.canRead()) {
                val size = safeDirSize(dir, maxDepth = 3)
                if (size > 0L) {
                    results.add(
                        CleanupItem(
                            path = dir.absolutePath,
                            name = "${dir.parentFile?.name ?: "Media"} Thumbnails",
                            sizeBytes = size,
                            category = CleanupCategory.THUMBNAILS,
                            detail = dir.absolutePath,
                            isDirectory = true
                        )
                    )
                }
            }
        }

        // 3. Downloads files
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (downloadsDir.exists() && downloadsDir.canRead()) {
            downloadsDir.listFiles()?.forEach { f ->
                val size = if (f.isFile) f.length() else safeDirSize(f, maxDepth = 3)
                if (size > 0L) {
                    val isApk = f.isFile && f.extension.equals("apk", ignoreCase = true)
                    results.add(
                        CleanupItem(
                            path = f.absolutePath,
                            name = f.name,
                            sizeBytes = size,
                            category = if (isApk) CleanupCategory.APK_INSTALLERS else CleanupCategory.DOWNLOADS,
                            detail = if (isApk) "Installer package in Downloads" else "Downloaded item",
                            isDirectory = f.isDirectory
                        )
                    )
                }
            }
        }

        // 4. Temp/log files, extra APKs, build artifacts, AI models, and empty folders
        val buildDirNames = setOf("node_modules", ".gradle", "__pycache__", ".dart_tool")
        val aiDirNames = setOf("AIModels", "Models", "ollama", "lmstudio", "ComfyUI")
        val tempExtensions = setOf("tmp", "temp", "log", "bak", "old", "chk", "cache")

        walkSafe(root, maxDepth = 5) { file ->
            val rel = file.absolutePath.removePrefix(root.absolutePath)
            if (rel.startsWith("/Android/data") || rel.startsWith("/Android/obb")) return@walkSafe false

            if (file.isDirectory) {
                if (file.name in buildDirNames) {
                    val size = safeDirSize(file, maxDepth = 6)
                    if (size > 1024L) {
                        results.add(
                            CleanupItem(
                                path = file.absolutePath,
                                name = file.name,
                                sizeBytes = size,
                                category = CleanupCategory.BUILD_ARTIFACTS,
                                detail = file.parent ?: file.absolutePath,
                                isDirectory = true
                            )
                        )
                    }
                    return@walkSafe false
                }
                if (file.name in aiDirNames) {
                    val size = safeDirSize(file, maxDepth = 4)
                    if (size > 1024L * 1024L) {
                        results.add(
                            CleanupItem(
                                path = file.absolutePath,
                                name = file.name,
                                sizeBytes = size,
                                category = CleanupCategory.AI_MODELS,
                                detail = "Local AI model directory",
                                isDirectory = true
                            )
                        )
                    }
                    return@walkSafe false
                }
                val children = file.listFiles()
                if (children != null && children.isEmpty() && !file.name.startsWith(".")) {
                    results.add(
                        CleanupItem(
                            path = file.absolutePath,
                            name = file.name,
                            sizeBytes = 0L,
                            category = CleanupCategory.EMPTY_FOLDERS,
                            detail = file.parent ?: file.absolutePath,
                            isDirectory = true
                        )
                    )
                    return@walkSafe false
                }
                return@walkSafe true
            } else {
                val ext = file.extension.lowercase(Locale.ROOT)
                val size = file.length()
                if (ext == "apk" && !file.absolutePath.startsWith(downloadsDir.absolutePath)) {
                    results.add(
                        CleanupItem(
                            path = file.absolutePath,
                            name = file.name,
                            sizeBytes = size,
                            category = CleanupCategory.APK_INSTALLERS,
                            detail = file.parent ?: file.absolutePath
                        )
                    )
                } else if (ext in tempExtensions && size > 0L) {
                    results.add(
                        CleanupItem(
                            path = file.absolutePath,
                            name = file.name,
                            sizeBytes = size,
                            category = CleanupCategory.TEMP_LOGS,
                            detail = file.parent ?: file.absolutePath
                        )
                    )
                }
                return@walkSafe true
            }
        }

        val finalResults = results.distinctBy { it.path }.sortedByDescending { it.sizeBytes }
        val totalBytes = finalResults.sumOf { it.sizeBytes }
        onLog("scanDeepCleanup", "done items=${finalResults.size} totalBytes=$totalBytes (${System.currentTimeMillis() - startMs}ms)")
        finalResults
    }

    suspend fun scanLargeFiles(minSizeBytes: Long = 20L * 1024L * 1024L): List<FileEntry> =
        withContext(Dispatchers.IO) {
            val startMs = System.currentTimeMillis()
            val files = mutableListOf<FileEntry>()
            val root = rootStorage
            onLog("scanLargeFiles", "start minSize=$minSizeBytes root=${root.absolutePath} exists=${root.exists()} canRead=${root.canRead()}")
            if (!root.exists() || !root.canRead()) {
                DebugLogger.w(DEBUG_TAG, "scanLargeFiles: root unreadable (${root.absolutePath})")
                return@withContext files
            }

            var visited = 0
            walkSafe(root, maxDepth = 7) { f ->
                val rel = f.absolutePath.removePrefix(root.absolutePath)
                if (rel.startsWith("/Android/data") || rel.startsWith("/Android/obb")) return@walkSafe false
                if (f.isFile) {
                    visited++
                    val size = f.length()
                    if (size >= minSizeBytes) {
                        files.add(
                            FileEntry(
                                path = f.absolutePath,
                                name = f.name,
                                sizeBytes = size,
                                lastModified = f.lastModified(),
                                extension = f.extension.lowercase(Locale.ROOT)
                            )
                        )
                    }
                }
                true
            }
            val result = files.sortedByDescending { it.sizeBytes }.take(300)
            onLog("scanLargeFiles", "done visited=$visited matched=${files.size} returned=${result.size} (${System.currentTimeMillis() - startMs}ms)")
            result
        }

    suspend fun scanDuplicateFiles(minSizeBytes: Long = 100L * 1024L): List<DuplicateGroup> =
        withContext(Dispatchers.IO) {
            val startMs = System.currentTimeMillis()
            val root = rootStorage
            onLog("scanDuplicateFiles", "start minSize=$minSizeBytes root=${root.absolutePath} exists=${root.exists()} canRead=${root.canRead()}")
            if (!root.exists() || !root.canRead()) {
                DebugLogger.w(DEBUG_TAG, "scanDuplicateFiles: root unreadable (${root.absolutePath})")
                return@withContext emptyList()
            }

            var visited = 0
            val bySize = mutableMapOf<Long, MutableList<FileEntry>>()
            walkSafe(root, maxDepth = 7) { f ->
                val rel = f.absolutePath.removePrefix(root.absolutePath)
                if (rel.startsWith("/Android/data") || rel.startsWith("/Android/obb")) return@walkSafe false
                if (f.isFile) {
                    visited++
                    val size = f.length()
                    if (size >= minSizeBytes) {
                        bySize.getOrPut(size) { mutableListOf() }.add(
                            FileEntry(
                                path = f.absolutePath,
                                name = f.name,
                                sizeBytes = size,
                                lastModified = f.lastModified(),
                                extension = f.extension.lowercase(Locale.ROOT)
                            )
                        )
                    }
                }
                true
            }

            val sizeCollisions = bySize.values.filter { it.size > 1 }
            val groups = mutableListOf<DuplicateGroup>()
            sizeCollisions.forEach { sameSizeFiles ->
                val byPartial = sameSizeFiles.groupBy { entry ->
                    computeSha256(File(entry.path), maxBytes = 64L * 1024L)
                }.filterKeys { it != null }

                byPartial.values.filter { it.size > 1 }.forEach { samePartial ->
                    val byFull = samePartial.groupBy { entry ->
                        computeSha256(File(entry.path), maxBytes = Long.MAX_VALUE)
                    }.filterKeys { it != null }

                    byFull.forEach { (hash, dupes) ->
                        if (hash != null && dupes.size > 1) {
                            groups.add(
                                DuplicateGroup(
                                    hash = hash,
                                    sizeBytes = dupes.first().sizeBytes,
                                    files = dupes.sortedBy { it.lastModified }
                                )
                            )
                        }
                    }
                }
            }

            val result = groups.sortedByDescending { it.wastedBytes }
            onLog("scanDuplicateFiles", "done visited=$visited sizeCollisions=${sizeCollisions.size} groups=${result.size} wastedBytes=${result.sumOf { it.wastedBytes }} (${System.currentTimeMillis() - startMs}ms)")
            result
        }

    suspend fun analyzeDirectory(dirPath: String): List<FolderAnalysisNode> =
        withContext(Dispatchers.IO) {
            val startMs = System.currentTimeMillis()
            val dir = File(dirPath)
            if (!dir.exists() || !dir.isDirectory || !dir.canRead()) {
                DebugLogger.w(DEBUG_TAG, "analyzeDirectory unreadable path=$dirPath exists=${dir.exists()} isDir=${dir.isDirectory} canRead=${dir.canRead()}")
                return@withContext emptyList()
            }

            val children = dir.listFiles()
            if (children == null) {
                DebugLogger.w(DEBUG_TAG, "analyzeDirectory listFiles() returned null for $dirPath")
                return@withContext emptyList()
            }
            val nodes = children.map { child ->
                if (child.isDirectory) {
                    FolderAnalysisNode(
                        path = child.absolutePath,
                        name = child.name,
                        sizeBytes = safeDirSize(child, maxDepth = 5),
                        isDirectory = true,
                        childCount = child.listFiles()?.size ?: 0
                    )
                } else {
                    FolderAnalysisNode(
                        path = child.absolutePath,
                        name = child.name,
                        sizeBytes = child.length(),
                        isDirectory = false,
                        childCount = 0
                    )
                }
            }.sortedByDescending { it.sizeBytes }
            onLog("analyzeDirectory", "path=$dirPath children=${nodes.size} totalBytes=${nodes.sumOf { it.sizeBytes }} (${System.currentTimeMillis() - startMs}ms)")
            nodes
        }

    suspend fun deletePaths(
        paths: Collection<String>,
        onProgress: (DeleteProgress) -> Unit = {}
    ): DeleteReport = withContext(Dispatchers.IO) {
        val list = paths.toList()
        val total = list.size
        var deletedCount = 0
        var freedBytes = 0L
        val failed = mutableListOf<String>()

        list.forEachIndexed { index, path ->
            val target = File(path)
            onProgress(
                DeleteProgress(
                    current = index,
                    total = total,
                    currentName = target.name.ifEmpty { path },
                    freedBytesSoFar = freedBytes
                )
            )
            if (!target.exists()) {
                onProgress(DeleteProgress(index + 1, total, target.name, freedBytes))
                return@forEachIndexed
            }
            val sizeBefore = if (target.isDirectory) safeDirSize(target, maxDepth = 8) else target.length()
            val ok = try {
                if (target.isDirectory) target.deleteRecursively() else target.delete()
            } catch (_: Exception) {
                false
            }
            if (ok) {
                deletedCount++
                freedBytes += sizeBefore
            } else {
                failed.add(path)
            }
            onProgress(
                DeleteProgress(
                    current = index + 1,
                    total = total,
                    currentName = target.name.ifEmpty { path },
                    freedBytesSoFar = freedBytes
                )
            )
        }
        if (failed.isNotEmpty()) {
            DebugLogger.w(DEBUG_TAG, "deletePaths: deleted=$deletedCount failed=${failed.size} freed=$freedBytes firstFailed=${failed.first()}")
        } else {
            onLog("deletePaths", "deleted=$deletedCount failed=0 freed=$freedBytes")
        }
        DeleteReport(deletedCount, freedBytes, failed)
    }

    suspend fun clearAppCache(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir ->
            dir.listFiles()?.forEach { child ->
                val size = if (child.isDirectory) safeDirSize(child, maxDepth = 5) else child.length()
                if (try {
                        if (child.isDirectory) child.deleteRecursively() else child.delete()
                    } catch (_: Exception) {
                        false
                    }
                ) {
                    freed += size
                }
            }
        }
        onLog("clearAppCache", "freed=$freed")
        freed
    }

    private fun queryMediaSize(uri: Uri): Long {
        return try {
            var total = 0L
            var rows = 0
            val projection = arrayOf(MediaStore.MediaColumns.SIZE)
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                if (idx >= 0) {
                    while (cursor.moveToNext()) {
                        rows++
                        total += cursor.getLong(idx).coerceAtLeast(0L)
                    }
                }
            }
            onLog("queryMediaSize", "uri=${uri.lastPathSegment} rows=$rows total=$total")
            total
        } catch (e: Exception) {
            DebugLogger.e(DEBUG_TAG, "queryMediaSize failed for $uri", e)
            0L
        }
    }

    private fun walkSafe(root: File, maxDepth: Int, depth: Int = 0, visitor: (File) -> Boolean) {
        if (depth > maxDepth) return
        val entries = try {
            root.listFiles()
        } catch (_: Exception) {
            null
        } ?: return

        for (entry in entries) {
            val descend = visitor(entry)
            if (descend && entry.isDirectory) {
                walkSafe(entry, maxDepth, depth + 1, visitor)
            }
        }
    }

    private fun safeDirSize(dir: File, maxDepth: Int, depth: Int = 0): Long {
        if (depth > maxDepth || !dir.exists()) return 0L
        val entries = try {
            dir.listFiles()
        } catch (_: Exception) {
            null
        } ?: return 0L

        var total = 0L
        for (entry in entries) {
            total += if (entry.isFile) {
                entry.length()
            } else if (entry.isDirectory) {
                safeDirSize(entry, maxDepth, depth + 1)
            } else {
                0L
            }
        }
        return total
    }

    private fun computeSha256(file: File, maxBytes: Long): String? {
        if (!file.exists() || !file.isFile) return null
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(16 * 1024)
                var remaining = maxBytes
                while (remaining > 0L) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val read = input.read(buffer, 0, toRead)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    remaining -= read
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            DebugLogger.e(DEBUG_TAG, "SHA-256 hash failed for ${file.absolutePath}", e)
            null
        }
    }
}
