package com.example.mangodisk.storage.model

enum class RiskLevel(val label: String) {
    LOW("Safe"),
    MEDIUM("Review"),
    HIGH("Caution")
}

enum class CleanupCategory(val label: String, val riskLevel: RiskLevel, val canRebuild: Boolean) {
    APP_CACHE("App Cache", RiskLevel.LOW, true),
    THUMBNAILS("Thumbnails", RiskLevel.LOW, true),
    TEMP_LOGS("Temp & Log Files", RiskLevel.LOW, true),
    EMPTY_FOLDERS("Empty Folders", RiskLevel.LOW, true),
    APK_INSTALLERS("APK Installers", RiskLevel.MEDIUM, false),
    DOWNLOADS("Downloads", RiskLevel.MEDIUM, false),
    BUILD_ARTIFACTS("Build Artifacts", RiskLevel.LOW, true),
    AI_MODELS("AI Models", RiskLevel.HIGH, false)
}

data class StorageOverview(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val breakdown: List<CategorySlice>,
    val source: String = "StatFs"
) {
    val usedRatio: Float
        get() = if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
}

data class CategorySlice(
    val label: String,
    val bytes: Long,
    val colorIndex: Int
)

data class CleanupItem(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val category: CleanupCategory,
    val detail: String,
    val isDirectory: Boolean = false
)

data class FileEntry(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String
)

data class DuplicateGroup(
    val hash: String,
    val sizeBytes: Long,
    val files: List<FileEntry>
) {
    val wastedBytes: Long
        get() = sizeBytes * (files.size - 1).coerceAtLeast(0)
}

data class FolderAnalysisNode(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val childCount: Int = 0
)

data class DeleteProgress(
    val current: Int,
    val total: Int,
    val currentName: String,
    val freedBytesSoFar: Long
) {
    val fraction: Float
        get() = if (total > 0) (current.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

data class DeleteReport(
    val deletedCount: Int,
    val freedBytes: Long,
    val failedPaths: List<String>
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val versionName: String,
    val apkSizeBytes: Long,
    val dataSizeBytes: Long,
    val cacheSizeBytes: Long,
    val isSystemApp: Boolean,
    val hasDetailedStats: Boolean
) {
    val totalSizeBytes: Long
        get() = apkSizeBytes + dataSizeBytes + cacheSizeBytes
}

data class SystemSnapshot(
    val cpuPercent: Float?,
    val cpuCores: Int,
    val ramUsedBytes: Long,
    val ramTotalBytes: Long,
    val diskUsedBytes: Long,
    val diskTotalBytes: Long,
    val batteryPercent: Int,
    val batteryTempC: Float,
    val batteryVoltageMv: Int,
    val batteryStatus: String,
    val timestampMs: Long
) {
    val ramRatio: Float
        get() = if (ramTotalBytes > 0L) (ramUsedBytes.toDouble() / ramTotalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
    val diskRatio: Float
        get() = if (diskTotalBytes > 0L) (diskUsedBytes.toDouble() / diskTotalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
}

data class OperationRecord(
    val id: String,
    val action: String,
    val category: String,
    val itemsCount: Int,
    val freedBytes: Long,
    val failedCount: Int,
    val timestampMs: Long
)

data class RamOptimizationReport(
    val beforeAvailBytes: Long,
    val afterAvailBytes: Long,
    val totalRamBytes: Long,
    val appsTargeted: Int
) {
    val freedBytes: Long
        get() = (afterAvailBytes - beforeAvailBytes).coerceAtLeast(0L)
}

enum class BloatCategory(val label: String) {
    TELEMETRY("Telemetry"),
    SOCIAL("Social Bloat"),
    OEM("OEM Bloat"),
    CARRIER("Carrier"),
    PRELOAD("Preload")
}

data class BloatwareEntry(
    val packageName: String,
    val displayName: String,
    val vendor: String,
    val category: BloatCategory,
    val ramImpact: String,
    val description: String,
    val isSystemApp: Boolean,
    val isEnabled: Boolean = true
)
