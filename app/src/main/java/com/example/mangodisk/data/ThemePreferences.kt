package com.example.mangodisk.data

import android.content.Context

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

data class ThemeSettings(
    val presetId: String = "mango",
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val followWallpaper: Boolean = false,
    val glassMode: Boolean = false
)

class ThemePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("fruitydisk_theme", Context.MODE_PRIVATE)

    fun load(): ThemeSettings {
        val modeName = prefs.getString("mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val mode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM)
        return ThemeSettings(
            presetId = prefs.getString("presetId", "mango") ?: "mango",
            mode = mode,
            followWallpaper = prefs.getBoolean("followWallpaper", false),
            glassMode = prefs.getBoolean("glassMode", false)
        )
    }

    fun save(settings: ThemeSettings) {
        prefs.edit()
            .putString("presetId", settings.presetId)
            .putString("mode", settings.mode.name)
            .putBoolean("followWallpaper", settings.followWallpaper)
            .putBoolean("glassMode", settings.glassMode)
            .apply()
    }
}
