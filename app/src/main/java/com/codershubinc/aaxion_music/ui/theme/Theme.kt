package com.codershubinc.aaxion_music.ui.theme

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView

enum class MusicAccentTheme(val id: String, val label: String, val colorHex: Long) {
    EMERALD("emerald", "Emerald", 0xFF10B981),
    SAPPHIRE_BLUE("sapphire", "Sapphire Blue", 0xFF3B82F6),
    VIOLET("violet", "Violet", 0xFF8B5CF6),
    AMBER("amber", "Amber Gold", 0xFFF59E0B),
    ROSE("rose", "Rose Pink", 0xFFEC4899);

    companion object {
        fun fromId(id: String?): MusicAccentTheme =
            entries.firstOrNull { it.id == id } ?: EMERALD
    }
}

val LocalAccentColor = compositionLocalOf { AaxionPrimary }

object AaxionTheme {
    val accent: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalAccentColor.current
}

fun getAaxionColorScheme(accentColor: Color = AaxionPrimary): ColorScheme {
    return darkColorScheme(
        primary = accentColor,
        onPrimary = Color.White,
        primaryContainer = accentColor.copy(alpha = 0.25f),
        onPrimaryContainer = accentColor,
        secondary = accentColor,
        onSecondary = Color.White,
        secondaryContainer = AccentPrimary.copy(alpha = 0.2f),
        onSecondaryContainer = Color.White,
        tertiary = AccentAmber,
        onTertiary = Color.White,
        background = AaxionBg,
        onBackground = TextPrimary,
        surface = AaxionBg,
        onSurface = TextPrimary,
        surfaceVariant = Surface1,
        onSurfaceVariant = TextSecondary,
        outline = AaxionBorder,
        error = AaxionDanger,
        onError = Color.White
    )
}

@Composable
fun AaxionMusicTheme(
    accentTheme: MusicAccentTheme = MusicAccentTheme.EMERALD,
    content: @Composable () -> Unit
) {
    val accentColor = Color(accentTheme.colorHex)
    val colorScheme = getAaxionColorScheme(accentColor)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = AaxionBg.toArgb()
                window.navigationBarColor = AaxionBg.toArgb()
            }
        }
    }

    CompositionLocalProvider(LocalAccentColor provides accentColor) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
