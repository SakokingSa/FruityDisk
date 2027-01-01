package com.example.mangodisk.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.example.mangodisk.storage.model.RamOptimizationReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class RamOptimizerRepository(private val context: Context) {

    fun getMemoryInfo(): Pair<Long, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        return memInfo.availMem to memInfo.totalMem
    }

    private fun getProtectedPackages(): Set<String> {
        val protected = mutableSetOf(context.packageName, ShizukuManager.SHIZUKU_PACKAGE)
        // Protect default home launcher
        runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(
                    homeIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved?.activityInfo?.packageName?.let { protected.add(it) }
        }
        // Protect current keyboard (IME)
        runCatching {
            val ime = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ime?.substringBefore("/")?.takeIf { it.isNotBlank() }?.let { protected.add(it) }
        }
        return protected
    }

    suspend fun optimize(
        mode: PrivilegeMode = PrivilegeMode.STANDARD,
        executor: ElevatedExecutor? = null,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): RamOptimizationReport = withContext(Dispatchers.IO) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val pm = context.packageManager
        val (beforeAvail, total) = getMemoryInfo()
        val protectedPkgs = getProtectedPackages()
        val useForceStop = mode != PrivilegeMode.STANDARD && executor != null && executor.isReady(mode)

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

        val targets = packages.filter { pkg ->
            val info = pkg.applicationInfo ?: return@filter false
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isPersistent = (info.flags and ApplicationInfo.FLAG_PERSISTENT) != 0
            !isSystem && !isPersistent && pkg.packageName !in protectedPkgs
        }

        targets.forEachIndexed { idx, pkg ->
            val label = runCatching { pm.getApplicationLabel(pkg.applicationInfo!!).toString() }
                .getOrDefault(pkg.packageName)
            val prefix = if (useForceStop) "Force-stopping" else "Closing"
            onProgress((idx + 1).toFloat() / (targets.size + 1).coerceAtLeast(1), "$prefix $label...")
            if (useForceStop) {
                executor!!.forceStopPackage(mode, pkg.packageName)
            } else {
                try {
                    am.killBackgroundProcesses(pkg.packageName)
                } catch (_: Exception) {
                    // Ignore protected packages
                }
            }
        }

        onProgress(0.95f, "Reclaiming memory...")
        System.gc()
        delay(600L)

        val (afterAvail, _) = getMemoryInfo()
        onProgress(1f, "Done")
        RamOptimizationReport(
            beforeAvailBytes = beforeAvail,
            afterAvailBytes = afterAvail,
            totalRamBytes = total,
            appsTargeted = targets.size
        )
    }
}
