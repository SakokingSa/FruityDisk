package com.example.mangodisk.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import com.example.mangodisk.storage.PermissionHelper
import com.example.mangodisk.storage.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AppManagerRepository(private val context: Context) {

    suspend fun loadInstalledApps(includeSystem: Boolean): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val hasUsage = PermissionHelper.hasUsageStatsAccess(context)
            val statsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasUsage) {
                context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
            } else {
                null
            }

            val packages = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledPackages(0)
                }
            } catch (_: Exception) {
                emptyList()
            }

            packages.mapNotNull { pkg ->
                val appInfo = pkg.applicationInfo ?: return@mapNotNull null
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (!includeSystem && isSystem) return@mapNotNull null

                val apkSize = appInfo.sourceDir?.let { File(it).takeIf(File::exists)?.length() } ?: 0L
                var dataSize = 0L
                var cacheSize = 0L
                var hasDetailed = false

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && statsManager != null) {
                    try {
                        val stats = statsManager.queryStatsForPackage(
                            StorageManager.UUID_DEFAULT,
                            pkg.packageName,
                            Process.myUserHandle()
                        )
                        dataSize = stats.dataBytes
                        cacheSize = stats.cacheBytes
                        hasDetailed = true
                    } catch (_: Exception) {
                        // Ignore per-app permission/storage errors
                    }
                }

                InstalledAppInfo(
                    packageName = pkg.packageName,
                    label = pm.getApplicationLabel(appInfo).toString(),
                    versionName = pkg.versionName ?: "—",
                    apkSizeBytes = apkSize,
                    dataSizeBytes = dataSize,
                    cacheSizeBytes = cacheSize,
                    isSystemApp = isSystem,
                    hasDetailedStats = hasDetailed
                )
            }.sortedByDescending { it.totalSizeBytes }
        }

    fun launchUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
