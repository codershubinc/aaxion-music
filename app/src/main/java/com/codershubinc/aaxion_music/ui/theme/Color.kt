package com.codershubinc.aaxion_music.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =========================================================================
// Aaxion Obsidian Flagship Design System - AMOLED Palette
// =========================================================================

val AaxionBg = Color(0xFF000000)

val Surface1 = Color(0xFF0A0D12)
val Surface2 = Color(0xFF121721)
val Surface3 = Color(0xFF121721).copy(alpha = 0.88f)
val SurfaceSheetSolid = Color(0xFF0F141C)
val SurfaceModalOled = Color(0xFF0D1017)
val MiniPlayerBg = Color(0xFF0E1014)
val MusicSpotlightDark = Color(0xFF121417)
val MusicQuickCardBg = Color(0xFF0E1013)
val MusicCardContainerBg = Color(0xFF0B0D10)
val MusicSplitTrayBg = Color(0xFF0C0E12)

val GlassHairline = Color.White.copy(alpha = 0.07f)
val HairlineBorder = GlassHairline
val AaxionBorder = Color.White.copy(alpha = 0.07f)
val AaxionBorderLight = Color.White.copy(alpha = 0.14f)
val GlassSurfaceTint = Color.White.copy(alpha = 0.04f)
val GlassTonalFill = Color.White.copy(alpha = 0.07f)
val GlassTonalBorder = Color.White.copy(alpha = 0.10f)
val GlassDividerSubtle = Color.White.copy(alpha = 0.06f)
val MusicSearchFill = Color.White.copy(alpha = 0.06f)
val MusicCardBorder = Color.White.copy(alpha = 0.08f)
val MusicBorderSubtle = Color.White.copy(alpha = 0.10f)
val MiniPlayerBorder = Color.White.copy(alpha = 0.12f)
val MusicTextMuted = Color.White.copy(alpha = 0.55f)
val MusicTextSecondary = Color.White.copy(alpha = 0.60f)
val ScrimDark = Color(0xFF000000).copy(alpha = 0.75f)

// Semantic & Accent Tokens
val AccentPrimary = Color(0xFF3B82F6)
val AccentEmerald = Color(0xFF10B981)
val AccentAmber = Color(0xFFF59E0B)
val AccentViolet = Color(0xFF8B5CF6)
val AccentRose = Color(0xFFEC4899)

val AaxionPrimary = AccentEmerald
val AaxionSuccess = AccentEmerald
val AaxionWarning = AccentAmber
val AaxionDanger = Color(0xFFEF4444)

// Text Hierarchy
val TextPrimary = Color(0xFFFFFFFF)
val TextSlateLight = Color(0xFFCBD5E1)
val TextSecondary = Color(0xFF94A3B8)
val TextTertiary = Color(0xFF64748B)
val TextMuted = Color(0xFF334155)

object GlassBrushes {
    fun glassSurface(accent: Color = Color.Transparent, isHighlighted: Boolean = false): Brush {
        val startColor = if (isHighlighted && accent != Color.Transparent) {
            accent.copy(alpha = 0.12f)
        } else {
            Surface1
        }
        val endColor = Color(0xFF06080B)
        return Brush.verticalGradient(colors = listOf(startColor, endColor))
    }

    fun elevatedPopupSurface(accent: Color = Color.Transparent): Brush {
        val startColor = if (accent != Color.Transparent) {
            accent.copy(alpha = 0.10f)
        } else {
            Surface2
        }
        return Brush.verticalGradient(colors = listOf(startColor, Surface1))
    }

    fun specularBorder(accent: Color? = null): Brush {
        val topHighlight = if (accent != null && accent != Color.Transparent) {
            accent.copy(alpha = 0.40f)
        } else {
            Color.White.copy(alpha = 0.12f)
        }
        val bottomEdge = Color.White.copy(alpha = 0.04f)
        return Brush.verticalGradient(colors = listOf(topHighlight, bottomEdge))
    }

    fun modalTopLitBorder(): Brush {
        return Brush.verticalGradient(
            colors = listOf(AaxionBorderLight, Color.White.copy(alpha = 0.04f))
        )
    }
}
