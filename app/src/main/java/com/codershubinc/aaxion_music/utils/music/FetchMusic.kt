package com.codershubinc.aaxion_music.utils.music

import android.content.Context
import com.codershubinc.aaxion_music.utils.HttpClient
import org.json.JSONArray
import org.json.JSONObject

object FetchMusic {

    suspend fun fetchAllMusic(
        baseUrl: String,
        token: String?,
        context: Context? = null
    ): Result<List<MusicTrack>> {
        val v1Url = MusicUrlBuilder.buildMusicListUrl(baseUrl)
        var result = HttpClient.get(v1Url, token, context)
        if (result.isFailure && result.exceptionOrNull()?.message?.startsWith("HTTP 404") == true) {
            result = HttpClient.get(MusicUrlBuilder.buildLegacyMusicListUrl(baseUrl), token, context)
        }

        return result.mapCatching { response ->
            val trimmed = response.trim()
            val jsonArray = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    obj.optJSONArray("tracks") ?: obj.optJSONArray("data") ?: JSONArray()
                }
                else -> JSONArray()
            }

            val musicList = ArrayList<MusicTrack>(jsonArray.length())
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.optJSONObject(i) ?: continue
                musicList += MusicTrack(
                    id = obj.optLong("id", 0L),
                    title = obj.optString("title", ""),
                    artist = obj.optString("artist", ""),
                    album = obj.optString("album", ""),
                    duration = obj.optDouble("duration", 0.0),
                    releaseYear = obj.optInt("releaseYear", 0),
                    filePath = obj.optString("filePath", ""),
                    ytUri = obj.optString("ytUri", ""),
                    imagePath = obj.optString("imagePath", ""),
                    subsPath = obj.optString("subsPath", ""),
                    size = obj.optLong("size", 0L),
                    createdAt = obj.optString("createdAt", "")
                )
            }
            musicList
        }
    }
}
