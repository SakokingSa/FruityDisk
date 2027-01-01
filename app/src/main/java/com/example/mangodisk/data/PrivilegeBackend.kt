package com.example.mangodisk.data

import android.content.Context

enum class PrivilegeMode(val label: String) {
    STANDARD("Standard"),
    SHIZUKU("Shizuku"),
    ROOT("Root")
}

enum class ShizukuStatus(val label: String) {
    NOT_INSTALLED("Not installed"),
    NOT_RUNNING("Installed (not running)"),
    PERMISSION_REQUIRED("Permission needed"),
    READY("Connected & ready")
}

enum class RootStatus(val label: String) {
    NOT_CHECKED("Not checked"),
    NOT_FOUND("No root (su) found"),
    DENIED("Root denied"),
    GRANTED("Root granted & ready")
}

data class CommandResult(
    val exitCode: Int,
    val output: String,
    val error: String = ""
) {
    val isSuccess: Boolean
        get() = exitCode == 0
}

object PackageValidator {
    private val safePkgRegex = Regex("^[a-zA-Z0-9._]+$")

    fun isSafePackageName(pkg: String): Boolean = pkg.isNotBlank() && safePkgRegex.matches(pkg)
}

class PrivilegePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("fruitydisk_privilege", Context.MODE_PRIVATE)

    fun loadMode(): PrivilegeMode {
        val raw = prefs.getString("mode", PrivilegeMode.STANDARD.name) ?: PrivilegeMode.STANDARD.name
        return runCatching { PrivilegeMode.valueOf(raw) }.getOrDefault(PrivilegeMode.STANDARD)
    }

    fun saveMode(mode: PrivilegeMode) {
        prefs.edit().putString("mode", mode.name).apply()
    }

    fun loadUpdateReminderEnabled(): Boolean =
        prefs.getBoolean(KEY_SHOW_UPDATE_REMINDER, true)

    fun saveUpdateReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_UPDATE_REMINDER, enabled).apply()
    }

    fun loadDontShowUpdateAgain(): Boolean =
        prefs.getBoolean(KEY_DONT_SHOW_UPDATE_AGAIN, false)

    fun saveDontShowUpdateAgain(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DONT_SHOW_UPDATE_AGAIN, enabled).apply()
    }

    fun loadDebugLoggingEnabled(): Boolean =
        prefs.getBoolean(KEY_DEBUG_LOGGING_ENABLED, true)

    fun saveDebugLoggingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEBUG_LOGGING_ENABLED, enabled).apply()
    }

    companion object {
        private const val KEY_SHOW_UPDATE_REMINDER = "show_update_reminder"
        private const val KEY_DONT_SHOW_UPDATE_AGAIN = "dont_show_update_again"
        private const val KEY_DEBUG_LOGGING_ENABLED = "debug_logging_enabled"
    }
}

class ElevatedExecutor(
    private val shizuku: ShizukuManager,
    private val root: RootManager
) {
    fun isReady(mode: PrivilegeMode): Boolean = when (mode) {
        PrivilegeMode.STANDARD -> false
        PrivilegeMode.SHIZUKU -> shizuku.status.value == ShizukuStatus.READY
        PrivilegeMode.ROOT -> root.status.value == RootStatus.GRANTED
    }

    suspend fun runShell(mode: PrivilegeMode, command: String): CommandResult = when (mode) {
        PrivilegeMode.SHIZUKU -> shizuku.runShell(command)
        PrivilegeMode.ROOT -> root.runShell(command)
        PrivilegeMode.STANDARD -> CommandResult(-1, "", "Select Shizuku or Root mode first")
    }

    suspend fun disablePackage(mode: PrivilegeMode, pkg: String): CommandResult {
        if (!PackageValidator.isSafePackageName(pkg)) {
            return CommandResult(-1, "", "Invalid package name")
        }
        return runShell(mode, "pm disable-user --user 0 $pkg")
    }

    suspend fun enablePackage(mode: PrivilegeMode, pkg: String): CommandResult {
        if (!PackageValidator.isSafePackageName(pkg)) {
            return CommandResult(-1, "", "Invalid package name")
        }
        return runShell(mode, "pm enable $pkg")
    }

    suspend fun uninstallForUser0(mode: PrivilegeMode, pkg: String): CommandResult {
        if (!PackageValidator.isSafePackageName(pkg)) {
            return CommandResult(-1, "", "Invalid package name")
        }
        return runShell(mode, "pm uninstall -k --user 0 $pkg")
    }

    suspend fun restorePackage(mode: PrivilegeMode, pkg: String): CommandResult {
        if (!PackageValidator.isSafePackageName(pkg)) {
            return CommandResult(-1, "", "Invalid package name")
        }
        val installResult = runShell(mode, "cmd package install-existing $pkg")
        val enableResult = runShell(mode, "pm enable $pkg")
        return if (enableResult.isSuccess || installResult.isSuccess) {
            CommandResult(
                exitCode = 0,
                output = listOf(installResult.output, enableResult.output).filter { it.isNotBlank() }.joinToString("\n")
            )
        } else {
            enableResult
        }
    }

    suspend fun forceStopPackage(mode: PrivilegeMode, pkg: String): CommandResult {
        if (!PackageValidator.isSafePackageName(pkg)) {
            return CommandResult(-1, "", "Invalid package name")
        }
        return runShell(mode, "am force-stop $pkg")
    }

    suspend fun setPrivateDnsHostname(mode: PrivilegeMode, hostname: String): CommandResult {
        val clean = hostname.trim().lowercase()
        // Strict allowlist validation ([a-z0-9.-] only) prevents shell command injection
        if (!DnsRepository.isValidHostname(clean)) {
            return CommandResult(-1, "", "Invalid DNS hostname")
        }
        val specRes = runShell(mode, "settings put global private_dns_specifier $clean")
        if (!specRes.isSuccess) return specRes
        return runShell(mode, "settings put global private_dns_mode hostname")
    }

    suspend fun resetPrivateDns(mode: PrivilegeMode): CommandResult {
        return runShell(mode, "settings put global private_dns_mode opportunistic")
    }
}
