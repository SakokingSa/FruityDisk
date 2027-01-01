package com.example.mangodisk.data

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks the latest GitHub release for FruityDisk using coroutines and HttpURLConnection.
 */
object UpdaterRepository {

    private const val TAG = "FruityDisk-Updater"
    private const val GITHUB_REPO = "SakokingSa/FruityDisk"
    private const val GITHUB_API = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_REPO/releases"

    data class ReleaseInfo(
        val tagName: String,
        val name: String,
        val htmlUrl: String,
        val publishedAt: String
    )

    sealed class UpdateCheckResult {
        data class UpdateAvailable(val release: ReleaseInfo, val currentVersion: String) : UpdateCheckResult()
        data class UpToDate(val currentVersion: String, val latestTag: String) : UpdateCheckResult()
        data object NoReleaseFound : UpdateCheckResult()
        data class Error(val message: String) : UpdateCheckResult()
    }

    @Suppress("DEPRECATION")
    fun getCurrentVersionName(context: Context): String {
        return try {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            pkgInfo.versionName ?: "0.0.0"
        } catch (_: Exception) {
            "0.0.0"
        }
    }

    suspend fun checkForUpdate(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentVersion = getCurrentVersionName(context)
        DebugLogger.i(TAG, "Checking GitHub releases for $GITHUB_REPO (current=v$currentVersion)")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(GITHUB_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "FruityDisk-Android/$currentVersion")
            }

            val code = connection.responseCode
            DebugLogger.d(TAG, "GitHub API response HTTP $code")
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckResult.NoReleaseFound
            }
            if (code !in 200..299) {
                DebugLogger.w(TAG, "Unexpected GitHub HTTP status: $code")
                return@withContext UpdateCheckResult.Error("GitHub returned HTTP $code")
            }

            val json = connection.inputStream.bufferedReader().use { it.readText() }
            val obj = JSONObject(json)
            val tagName = obj.optString("tag_name", "").trim()
            if (tagName.isBlank()) {
                return@withContext UpdateCheckResult.NoReleaseFound
            }
            val release = ReleaseInfo(
                tagName = tagName,
                name = obj.optString("name", tagName).ifBlank { tagName },
                htmlUrl = obj.optString("html_url", RELEASES_PAGE_URL).ifBlank { RELEASES_PAGE_URL },
                publishedAt = obj.optString("published_at", "")
            )

            if (isNewerVersion(latestTag = tagName, currentVersion = currentVersion)) {
                DebugLogger.i(TAG, "Update available: $tagName > v$currentVersion")
                UpdateCheckResult.UpdateAvailable(release, currentVersion)
            } else {
                DebugLogger.i(TAG, "Up to date (latest=$tagName, current=v$currentVersion)")
                UpdateCheckResult.UpToDate(currentVersion, tagName)
            }
        } catch (e: Exception) {
            DebugLogger.w(TAG, "Failed to check GitHub release: ${e.message}")
            UpdateCheckResult.Error(e.message ?: "Network error")
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Compares numeric version parts (e.g. "v2.3.0" > "2.2.1").
     */
    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latest = parseVersionParts(latestTag)
        val current = parseVersionParts(currentVersion)
        if (latest.isEmpty() || current.isEmpty()) return false
        val maxLen = maxOf(latest.size, current.size)
        for (i in 0 until maxLen) {
            val l = latest.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        return clean.split(".").mapNotNull { it.trim().toIntOrNull() }
    }
}
