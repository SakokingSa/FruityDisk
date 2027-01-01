package com.example.mangodisk.data

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import com.example.mangodisk.storage.StorageScanner
import com.example.mangodisk.storage.model.SystemSnapshot
import java.io.RandomAccessFile
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

class SystemMonitorRepository(private val context: Context) {

    private val scanner = StorageScanner(context)
    private var prevIdle = 0L
    private var prevTotal = 0L

    fun sample(): SystemSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val (diskTotal, diskFree, _) = scanner.readDiskStats()
        val diskUsed = (diskTotal - diskFree).coerceAtLeast(0L)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val tempC = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val statusCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val statusLabel = when (statusCode) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }

        return SystemSnapshot(
            cpuPercent = readCpuPercent(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            ramUsedBytes = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L),
            ramTotalBytes = memInfo.totalMem,
            diskUsedBytes = diskUsed,
            diskTotalBytes = diskTotal,
            batteryPercent = batteryPct,
            batteryTempC = tempC,
            batteryVoltageMv = voltageMv,
            batteryStatus = statusLabel,
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun readCpuPercent(): Float? {
        return try {
            RandomAccessFile("/proc/stat", "r").use { raf ->
                val line = raf.readLine() ?: return null
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size < 5) return null
                val values = parts.drop(1).mapNotNull { it.toLongOrNull() }
                val idle = values.getOrElse(3) { 0L } + values.getOrElse(4) { 0L }
                val total = values.sum()

                val deltaTotal = total - prevTotal
                val deltaIdle = idle - prevIdle
                val result = if (prevTotal > 0L && deltaTotal > 0L) {
                    ((deltaTotal - deltaIdle).toFloat() / deltaTotal.toFloat() * 100f).coerceIn(0f, 100f)
                } else {
                    null
                }
                prevTotal = total
                prevIdle = idle
                result
            }
        } catch (_: Exception) {
            null
        }
    }
}
