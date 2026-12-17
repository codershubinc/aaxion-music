package com.codershubinc.aaxion_music.ui.components.music.immersive

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.codershubinc.aaxion_music.ui.theme.AccentEmerald
import com.codershubinc.aaxion_music.ui.theme.AccentViolet
import com.codershubinc.aaxion_music.utils.music.MusicArtworkCache
import kotlin.math.abs

data class ArtworkPaletteColors(
    val primary: Color,
    val secondary: Color
)

object ArtworkColorExtractor {
    private const val MAX_PALETTE_ENTRIES = 48
    private val cache = LruCache<String, ArtworkPaletteColors>(MAX_PALETTE_ENTRIES)

    private fun normalizeKey(key: String): String {
        val canonical = MusicArtworkCache.diskCacheKey(key)
        return canonical.ifBlank { key }
    }

    fun getCachedPalette(url: String?): ArtworkPaletteColors? {
        if (url.isNullOrBlank()) return null
        val normalized = normalizeKey(url)
        return synchronized(cache) { cache.get(normalized) }
    }

    fun extractPalette(
        bitmap: Bitmap?,
        cacheKey: String? = null,
        primaryFallback: Color = AccentEmerald,
        secondaryFallback: Color = AccentViolet
    ): ArtworkPaletteColors {
        val fallbackPalette = ArtworkPaletteColors(primaryFallback, secondaryFallback)
        if (bitmap == null || bitmap.isRecycled) return fallbackPalette

        val normalizedKey = cacheKey?.takeIf { it.isNotBlank() }?.let(::normalizeKey)
        if (normalizedKey != null) {
            synchronized(cache) { cache.get(normalizedKey)?.let { return it } }
        }

        return try {
            val width = 24
            val height = 24
            val scaled = Bitmap.createScaledBitmap(bitmap, width, height, false)
            val pixels = IntArray(width * height)
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)
            if (scaled != bitmap) scaled.recycle()

            var bestPrimaryArgb = primaryFallback.toArgb()
            var bestPrimaryHue = -1f
            var highestScore = -1f
            var bestSecondaryArgb = secondaryFallback.toArgb()
            var highestSecondaryScore = -1f
            val hsv = FloatArray(3)

            for (pixel in pixels) {
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha < 128) continue
                android.graphics.Color.colorToHSV(pixel, hsv)
                val hue = hsv[0]
                val sat = hsv[1]
                val value = hsv[2]
                if (value < 0.20f || (value > 0.95f && sat < 0.12f) || sat < 0.18f) continue
                val score = (sat * 2.2f) + (1f - abs(value - 0.72f) * 1.5f)
                hsv[2] = value.coerceAtLeast(0.68f)
                hsv[1] = sat.coerceAtLeast(0.40f)
                if (score > highestScore) {
                    highestScore = score
                    bestPrimaryArgb = android.graphics.Color.HSVToColor(hsv)
                    bestPrimaryHue = hue
                }
            }

            if (bestPrimaryHue >= 0f) {
                for (pixel in pixels) {
                    val alpha = (pixel ushr 24) and 0xFF
                    if (alpha < 128) continue
                    android.graphics.Color.colorToHSV(pixel, hsv)
                    val hue = hsv[0]
                    val sat = hsv[1]
                    val value = hsv[2]
                    if (value < 0.20f || sat < 0.20f) continue
                    val rawDiff = abs(hue - bestPrimaryHue)
                    val hueDistance = minOf(rawDiff, 360f - rawDiff)
                    if (hueDistance >= 36f) {
                        val secScore = (sat * 1.9f) + (hueDistance / 180f) + (1f - abs(value - 0.68f))
                        if (secScore > highestSecondaryScore) {
                            highestSecondaryScore = secScore
                            hsv[2] = value.coerceAtLeast(0.62f)
                            hsv[1] = sat.coerceAtLeast(0.38f)
                            bestSecondaryArgb = android.graphics.Color.HSVToColor(hsv)
                        }
                    }
                }
            }

            if (highestSecondaryScore < 0f && bestPrimaryHue >= 0f) {
                android.graphics.Color.colorToHSV(bestPrimaryArgb, hsv)
                hsv[0] = (hsv[0] + 48f) % 360f
                hsv[2] = (hsv[2] * 0.85f).coerceAtLeast(0.55f)
                bestSecondaryArgb = android.graphics.Color.HSVToColor(hsv)
            }

            val palette = ArtworkPaletteColors(Color(bestPrimaryArgb), Color(bestSecondaryArgb))
            if (normalizedKey != null) {
                synchronized(cache) { cache.put(normalizedKey, palette) }
            }
            palette
        } catch (_: Exception) {
            fallbackPalette
        }
    }
}
