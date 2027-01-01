package com.example.mangodisk.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.mangodisk.data.ThemeMode
import com.example.mangodisk.data.ThemeSettings

data class FruitThemePreset(
    val id: String,
    val name: String,
    val group: String,
    val primary: Color,
    val secondary: Color,
    val lightBg: Color,
    val darkBg: Color
)

object FruitThemes {
    /** 16 distinct fruit, nature, neutral, and high-contrast themes */
    val All = listOf(
        // Fruit Series (12)
        FruitThemePreset("mango", "Mango", "Fruit", Color(0xFFF97803), Color(0xFF6D9827), Color(0xFFFFFBF4), Color(0xFF15110D)),
        FruitThemePreset("strawberry", "Strawberry", "Fruit", Color(0xFFE11D48), Color(0xFF16A34A), Color(0xFFFFF5F6), Color(0xFF160E10)),
        FruitThemePreset("kiwi", "Kiwi", "Fruit", Color(0xFF65A30D), Color(0xFFD97706), Color(0xFFF7FDEE), Color(0xFF10150B)),
        FruitThemePreset("blueberry", "Blueberry", "Fruit", Color(0xFF4338CA), Color(0xFF0EA5E9), Color(0xFFF4F6FF), Color(0xFF0E1019)),
        FruitThemePreset("grape", "Grape", "Fruit", Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFFAF5FF), Color(0xFF140E1A)),
        FruitThemePreset("watermelon", "Watermelon", "Fruit", Color(0xFFEF4444), Color(0xFF10B981), Color(0xFFFFF5F5), Color(0xFF170F0F)),
        FruitThemePreset("peach", "Peach", "Fruit", Color(0xFFEA580C), Color(0xFFF43F5E), Color(0xFFFFF6F0), Color(0xFF17110D)),
        FruitThemePreset("lemon", "Lemon", "Fruit", Color(0xFFCA8A04), Color(0xFF65A30D), Color(0xFFFFFCEB), Color(0xFF15140B)),
        FruitThemePreset("avocado", "Avocado", "Fruit", Color(0xFF4D7C0F), Color(0xFF854D0E), Color(0xFFF5F8EE), Color(0xFF11150D)),
        FruitThemePreset("dragonfruit", "Dragonfruit", "Fruit", Color(0xFFDB2777), Color(0xFF84CC16), Color(0xFFFFF3F9), Color(0xFF180D14)),
        FruitThemePreset("coconut", "Coconut", "Fruit", Color(0xFF6B5344), Color(0xFF0D9488), Color(0xFFFAF8F5), Color(0xFF13110F)),
        FruitThemePreset("plum", "Plum", "Fruit", Color(0xFF9333EA), Color(0xFF6366F1), Color(0xFFFAF3FF), Color(0xFF130D18)),
        // Atmosphere & Neutral (4)
        FruitThemePreset("ocean", "Ocean", "Classic", Color(0xFF0284C7), Color(0xFF14B8A6), Color(0xFFF0F9FF), Color(0xFF0A131A)),
        FruitThemePreset("graphite", "Graphite", "Classic", Color(0xFF475569), Color(0xFF0EA5E9), Color(0xFFF4F6F8), Color(0xFF101317)),
        FruitThemePreset("midnight", "Midnight", "Classic", Color(0xFF60A5FA), Color(0xFF34D399), Color(0xFFF3F6FC), Color(0xFF050608)),
        FruitThemePreset("glacier", "Glacier", "Classic", Color(0xFF0891B2), Color(0xFF6366F1), Color(0xFFECFEFF), Color(0xFF081417))
    )

    fun byId(id: String): FruitThemePreset = All.firstOrNull { it.id == id } ?: All.first()
}

object MangoPalette {
    val Orange = Color(0xFFF97803)
    val LeafGreen = Color(0xFF6D9827)
    val Brown = Color(0xFF70390E)
    val Warning = Color(0xFFE69500)
    val Success = Color(0xFF2E8540)
    val Danger = Color(0xFFCF3A3A)
    val Info = Color(0xFF2474B5)

    val ChartColors = listOf(
        Color(0xFFF97803),
        Color(0xFF2474B5),
        Color(0xFF6D9827),
        Color(0xFF8B5CF6),
        Color(0xFF0D9488),
        Color(0xFFD94662),
        Color(0xFFEAB308),
        Color(0xFF64748B)
    )
}

val LocalGlassMode = staticCompositionLocalOf { false }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

private fun buildLightScheme(preset: FruitThemePreset, glass: Boolean): ColorScheme {
    val primaryContainer = preset.primary.copy(alpha = 0.16f)
    val surface = if (glass) Color.White.copy(alpha = 0.62f) else Color.White
    val surfaceVariant = if (glass) Color.White.copy(alpha = 0.40f) else Color(0xFFECEAE6)
    return lightColorScheme(
        primary = preset.primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = Color(0xFF1F1B18),
        secondary = preset.secondary,
        onSecondary = Color.White,
        secondaryContainer = preset.secondary.copy(alpha = 0.16f),
        onSecondaryContainer = Color(0xFF1A1F14),
        tertiary = MangoPalette.Info,
        onTertiary = Color.White,
        background = if (glass) Color.Transparent else preset.lightBg,
        onBackground = Color(0xFF1F1B18),
        surface = surface,
        onSurface = Color(0xFF1F1B18),
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = Color(0xFF5A5149),
        outline = if (glass) Color.White.copy(alpha = 0.65f) else Color(0xFFD2C8BE),
        outlineVariant = if (glass) Color.White.copy(alpha = 0.35f) else Color(0xFFE8E0D6),
        error = MangoPalette.Danger,
        onError = Color.White
    )
}

private fun buildDarkScheme(preset: FruitThemePreset, glass: Boolean): ColorScheme {
    val surface = if (glass) Color(0xFF1E222B).copy(alpha = 0.56f) else Color(0xFF1D1A18)
    val surfaceVariant = if (glass) Color(0xFF2B303C).copy(alpha = 0.45f) else Color(0xFF2B2622)
    return darkColorScheme(
        primary = preset.primary,
        onPrimary = Color.White,
        primaryContainer = preset.primary.copy(alpha = 0.28f),
        onPrimaryContainer = Color(0xFFF7F2EC),
        secondary = preset.secondary,
        onSecondary = Color.White,
        secondaryContainer = preset.secondary.copy(alpha = 0.25f),
        onSecondaryContainer = Color(0xFFEAF5DC),
        tertiary = Color(0xFF68B1F2),
        onTertiary = Color(0xFF002F54),
        background = if (glass) Color.Transparent else preset.darkBg,
        onBackground = Color(0xFFF3ECE4),
        surface = surface,
        onSurface = Color(0xFFF3ECE4),
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = Color(0xFFCBBFB2),
        outline = if (glass) Color.White.copy(alpha = 0.22f) else Color(0xFF52483F),
        outlineVariant = if (glass) Color.White.copy(alpha = 0.12f) else Color(0xFF352E28),
        error = Color(0xFFFF6B6B),
        onError = Color(0xFF4A0000)
    )
}

@Composable
fun MangoDiskTheme(
    settings: ThemeSettings = ThemeSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val preset = FruitThemes.byId(settings.presetId)

    val baseScheme = if (settings.followWallpaper && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) buildDarkScheme(preset, settings.glassMode) else buildLightScheme(preset, settings.glassMode)
    }

    val colorScheme = if (settings.glassMode && settings.followWallpaper) {
        baseScheme.copy(
            background = Color.Transparent,
            surface = if (darkTheme) baseScheme.surface.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.62f),
            surfaceVariant = if (darkTheme) baseScheme.surfaceVariant.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.40f),
            outline = if (darkTheme) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.65f)
        )
    } else {
        baseScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = if (settings.glassMode) {
                Color.Transparent.toArgb()
            } else {
                colorScheme.surface.toArgb()
            }
            val insets = WindowCompat.getInsetsController(window, view)
            insets.isAppearanceLightStatusBars = !darkTheme
            insets.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalGlassMode provides settings.glassMode,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
