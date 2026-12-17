package com.codershubinc.aaxion_music.utils.music

import android.content.Context
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Canonical identifier and Coil 3 [ImageRequest] helper for music artwork.
 * Strips volatile transport parameters (server IP/host, port, and rotating `tkn` tokens)
 * so cached cover art persists reliably inside `filesDir/music/artwork/`.
 */
object MusicArtworkCache {

    const val ARTWORK_SUBDIR = "artwork"
    const val DISK_KEY_PREFIX = "music_art_"

    fun canonicalIdentifier(artworkUrlOrPath: String): String {
        val raw = artworkUrlOrPath.trim()
        if (raw.isEmpty()) return ""

        if (raw.startsWith("file://", ignoreCase = true)) {
            val filePath = raw.substringAfter("://")
            val name = filePath.substringAfterLast('/')
            if (name.endsWith(".img") && name.removeSuffix(".img").length == 64) {
                return "hash:${name.removeSuffix(".img")}"
            }
            return "file:$filePath"
        }

        val hasScheme = raw.contains("://")
        if (!hasScheme && !raw.contains("?")) {
            return "path:$raw"
        }

        val parsedUri = runCatching { URI(raw) }.getOrNull()
        val rawQuery = parsedUri?.rawQuery ?: raw.substringAfter('?', "").substringBefore('#')
        val endpointPath = parsedUri?.path ?: raw.substringBefore('?')

        if (rawQuery.isNotBlank()) {
            val params = parseQueryParams(rawQuery)
            val targetPath = params.firstOrNull { it.first == "path" }?.second
            if (!targetPath.isNullOrBlank()) {
                return "path:$targetPath"
            }

            val musicId = params.firstOrNull { it.first == "id" }?.second
            if (!musicId.isNullOrBlank() && endpointPath.contains("/music/", ignoreCase = true)) {
                return "music_id:$musicId"
            }

            val filteredQuery = params
                .filterNot { (k, _) -> k.equals("tkn", ignoreCase = true) || k.equals("token", ignoreCase = true) }
                .sortedBy { it.first }
                .joinToString("&") { (k, v) -> "$k=$v" }

            val normalizedBase = if (endpointPath.startsWith("/api/", ignoreCase = true)) {
                endpointPath
            } else {
                raw.substringBefore('?')
            }
            return if (filteredQuery.isNotBlank()) "url:$normalizedBase?$filteredQuery" else "url:$normalizedBase"
        }

        return if (endpointPath.startsWith("/api/", ignoreCase = true)) "url:$endpointPath" else "url:$raw"
    }

    fun hashIdentifier(artworkUrlOrPath: String): String {
        val canonical = canonicalIdentifier(artworkUrlOrPath)
        if (canonical.isEmpty()) return ""
        if (canonical.startsWith("hash:")) return canonical.removePrefix("hash:")
        return sha256Hex(canonical)
    }

    fun diskCacheKey(artworkUrlOrPath: String): String {
        val hash = hashIdentifier(artworkUrlOrPath)
        return if (hash.isEmpty()) "" else "$DISK_KEY_PREFIX$hash"
    }

    fun memoryCacheKey(artworkUrlOrPath: String, sizePx: Int? = null): String {
        val diskKey = diskCacheKey(artworkUrlOrPath)
        if (diskKey.isEmpty()) return ""
        return if (sizePx != null && sizePx > 0) "${diskKey}_$sizePx" else diskKey
    }

    fun fileNameFor(artworkUrlOrPath: String): String {
        val hash = hashIdentifier(artworkUrlOrPath)
        return if (hash.isEmpty()) "" else "$hash.img"
    }

    fun buildImageRequest(
        context: Context,
        artworkUrl: String,
        sizePx: Int? = null,
        allowHardware: Boolean = true,
        crossfade: Boolean = false
    ): ImageRequest {
        val cacheManager = MusicOfflineCacheManager.getInstance(context)
        val localFile = cacheManager.getCachedArtworkFile(artworkUrl)
        val diskKey = diskCacheKey(artworkUrl)
        val memKey = memoryCacheKey(artworkUrl, sizePx)

        return ImageRequest.Builder(context)
            .data(localFile ?: artworkUrl)
            .apply {
                if (diskKey.isNotEmpty()) diskCacheKey(diskKey)
                if (memKey.isNotEmpty()) memoryCacheKey(memKey)
                if (sizePx != null && sizePx > 0) size(sizePx)
            }
            .allowHardware(allowHardware)
            .crossfade(crossfade)
            .build()
    }

    private fun parseQueryParams(rawQuery: String): List<Pair<String, String>> {
        if (rawQuery.isBlank()) return emptyList()
        return rawQuery.split('&').mapNotNull { segment ->
            if (segment.isBlank()) return@mapNotNull null
            val eqIdx = segment.indexOf('=')
            val rawKey = if (eqIdx >= 0) segment.substring(0, eqIdx) else segment
            val rawVal = if (eqIdx >= 0) segment.substring(eqIdx + 1) else ""
            val k = decodeComponent(rawKey)
            val v = decodeComponent(rawVal)
            if (k.isBlank()) null else k to v
        }
    }

    private fun decodeComponent(value: String): String = try {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    } catch (_: Exception) {
        value
    }

    private fun sha256Hex(value: String): String = try {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
        value.hashCode().toUInt().toString(16)
    }
}
