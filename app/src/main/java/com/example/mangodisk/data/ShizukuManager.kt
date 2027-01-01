package com.example.mangodisk.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.BufferedReader
import java.io.InputStreamReader

class ShizukuManager(private val context: Context) {

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE_SHIZUKU = 4201
    }

    private val _status = MutableStateFlow(computeStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refresh()
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        refresh()
    }
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
        if (requestCode == REQUEST_CODE_SHIZUKU) {
            refresh()
        }
    }

    private var registered = false

    fun registerListeners() {
        if (registered) return
        registered = true
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionListener)
        }
        refresh()
    }

    fun unregisterListeners() {
        if (!registered) return
        registered = false
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionListener)
        }
    }

    fun refresh(): ShizukuStatus {
        val next = computeStatus()
        _status.value = next
        return next
    }

    private fun computeStatus(): ShizukuStatus {
        // Check live binder FIRST so Shizuku (and compatible forks like Sui) always work
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (alive) {
            val granted = runCatching {
                !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
            return if (granted) ShizukuStatus.READY else ShizukuStatus.PERMISSION_REQUIRED
        }
        return if (isShizukuInstalled()) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
    }

    fun isShizukuInstalled(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun requestPermission(): Boolean {
        return try {
            if (!Shizuku.pingBinder()) {
                refresh()
                return false
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refresh()
                return true
            }
            if (Shizuku.shouldShowRequestPermissionRationale()) {
                // Still trigger request so the user can grant via Shizuku
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            } else {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            }
            true
        } catch (_: Exception) {
            refresh()
            false
        }
    }

    fun openShizukuOrDownload(hostContext: Context) {
        val launch = hostContext.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            hostContext.startActivity(launch)
        } else {
            runCatching {
                val url = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://shizuku.rikka.app/download/")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                hostContext.startActivity(url)
            }
        }
    }

    suspend fun runShell(command: String): CommandResult = withContext(Dispatchers.IO) {
        if (refresh() != ShizukuStatus.READY) {
            return@withContext CommandResult(-1, "", "Shizuku is not ready (${_status.value.label})")
        }
        try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }

            val process = method.invoke(
                null,
                arrayOf("sh", "-c", command),
                null,
                null
            ) as ShizukuRemoteProcess

            val stdout = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }.trim()
            val stderr = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }.trim()
            val code = process.waitFor()
            process.destroy()
            CommandResult(code, stdout, stderr)
        } catch (e: Exception) {
            CommandResult(-1, "", e.message ?: "Failed to execute via Shizuku")
        }
    }
}
