package com.example.mangodisk.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

class RootManager {

    private val _status = MutableStateFlow(RootStatus.NOT_CHECKED)
    val status: StateFlow<RootStatus> = _status.asStateFlow()

    private val knownSuPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/data/local/su",
        "/su/bin/su",
        "/debug_ramdisk/su",
        "/magisk/.core/bin/su"
    )

    fun hasSuBinary(): Boolean {
        if (knownSuPaths.any { File(it).exists() }) return true
        val pathEnv = System.getenv("PATH") ?: return false
        return pathEnv.split(":").any { dir -> File(dir, "su").exists() }
    }

    suspend fun requestRootAccess(): RootStatus = withContext(Dispatchers.IO) {
        if (!hasSuBinary()) {
            _status.value = RootStatus.NOT_FOUND
            return@withContext RootStatus.NOT_FOUND
        }
        val res = runSuInternal("id")
        val next = if (res.isSuccess && res.output.contains("uid=0")) {
            RootStatus.GRANTED
        } else {
            RootStatus.DENIED
        }
        _status.value = next
        next
    }

    suspend fun runShell(command: String): CommandResult = withContext(Dispatchers.IO) {
        if (!hasSuBinary()) {
            _status.value = RootStatus.NOT_FOUND
            return@withContext CommandResult(-1, "", "No su binary found on this device")
        }
        val res = runSuInternal(command)
        if (_status.value == RootStatus.NOT_CHECKED) {
            _status.value = if (res.isSuccess) RootStatus.GRANTED else RootStatus.DENIED
        }
        res
    }

    private fun runSuInternal(command: String): CommandResult {
        return try {
            val process = ProcessBuilder("su", "-c", command).start()
            val stdout = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }.trim()
            val stderr = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }.trim()
            val code = process.waitFor()
            process.destroy()
            CommandResult(code, stdout, stderr)
        } catch (e: Exception) {
            CommandResult(-1, "", e.message ?: "Root command failed")
        }
    }
}
