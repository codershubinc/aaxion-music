package com.codershubinc.aaxion_music.utils.music

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Pure URL builder for Aaxion Music endpoints (`/api/v1/music` and `/api/v1/images/view`).
 */
object MusicUrlBuilder {

    fun cleanBaseUrl(baseUrl: String): String = baseUrl.trim().trimEnd('/')

    fun encode(value: String): String =
        try {
            URLEncoder.encode(value, StandardCharsets.UTF_8.toString())
        } catch (_: Exception) {
            value
        }

    fun buildMusicListUrl(baseUrl: String): String =
        "${cleanBaseUrl(baseUrl)}/api/v1/music"

    fun buildLegacyMusicListUrl(baseUrl: String): String =
        "${cleanBaseUrl(baseUrl)}/music/all"

    fun buildMusicStreamUrl(baseUrl: String, trackId: Long, token: String = ""): String {
        val clean = cleanBaseUrl(baseUrl)
        if (clean.isBlank()) return ""
        return if (token.isNotBlank()) {
            "$clean/api/v1/music/stream?id=$trackId&tkn=${encode(token)}"
        } else {
            "$clean/api/v1/music/stream?id=$trackId"
        }
    }

    fun buildMusicArtworkUrl(baseUrl: String, imagePath: String, token: String = ""): String {
        val clean = cleanBaseUrl(baseUrl)
        if (clean.isBlank() || imagePath.isBlank()) return ""
        val encodedPath = encode(imagePath)
        return if (token.isNotBlank()) {
            "$clean/api/v1/images/view?path=$encodedPath&tkn=${encode(token)}"
        } else {
            "$clean/api/v1/images/view?path=$encodedPath"
        }
    }

    fun buildMusicSubsRequestUrl(
        baseUrl: String,
        trackId: Long,
        format: String = "vtt",
        auto: Boolean = false,
        force: Boolean = false
    ): String {
        val clean = cleanBaseUrl(baseUrl)
        val params = buildString {
            append("id=").append(trackId)
            append("&format=").append(encode(format))
            if (auto) append("&auto=true")
            if (force) append("&force=true")
        }
        return "$clean/api/v1/music/subs?$params"
    }

    fun buildMusicSubsStreamUrl(
        baseUrl: String,
        trackId: Long,
        token: String = ""
    ): String {
        val clean = cleanBaseUrl(baseUrl)
        if (clean.isBlank()) return ""
        return if (token.isNotBlank()) {
            "$clean/api/v1/music/subs/stream?id=$trackId&tkn=${encode(token)}"
        } else {
            "$clean/api/v1/music/subs/stream?id=$trackId"
        }
    }
}
