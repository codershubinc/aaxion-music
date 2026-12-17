package com.codershubinc.aaxion_music.utils

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

object HttpClient {

    suspend fun postJson(
        urlStr: String,
        jsonPayload: JSONObject = JSONObject(),
        token: String? = null,
        context: Context? = null
    ): Result<String> {
        val first = executeRequest("POST", urlStr, jsonPayload.toString(), token)
        return retryWithRefreshedTokenIf401(first, urlStr, context) { refreshedToken ->
            executeRequest("POST", urlStr, jsonPayload.toString(), refreshedToken)
        }
    }

    suspend fun get(
        urlStr: String,
        token: String? = null,
        context: Context? = null
    ): Result<String> {
        val first = executeRequest("GET", urlStr, null, token)
        return retryWithRefreshedTokenIf401(first, urlStr, context) { refreshedToken ->
            executeRequest("GET", urlStr, null, refreshedToken)
        }
    }

    suspend fun getBytes(
        urlStr: String,
        token: String? = null,
        context: Context? = null
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val first = executeBytesRequest(urlStr, token)
        if (first.isFailure && first.exceptionOrNull()?.message?.startsWith("HTTP 401") == true && context != null) {
            val newToken = refreshAccessToken(context, extractOrigin(urlStr))
            if (!newToken.isNullOrBlank()) {
                return@withContext executeBytesRequest(urlStr, newToken)
            }
        }
        first
    }

    private suspend fun retryWithRefreshedTokenIf401(
        result: Result<String>,
        urlStr: String,
        context: Context?,
        retryCall: suspend (String) -> Result<String>
    ): Result<String> {
        if (result.isFailure &&
            result.exceptionOrNull()?.message?.startsWith("HTTP 401") == true &&
            context != null &&
            !urlStr.contains("/auth/login") &&
            !urlStr.contains("/auth/token/generate")
        ) {
            val refreshed = refreshAccessToken(context, extractOrigin(urlStr))
            if (!refreshed.isNullOrBlank()) {
                return retryCall(refreshed)
            }
        }
        return result
    }

    private suspend fun refreshAccessToken(context: Context, origin: String): String? {
        if (origin.isBlank()) return null
        val tm = TokenManager.getInstance(context)
        val master = tm.getMasterToken() ?: return null
        val resp = executeRequest("POST", "$origin/api/v1/auth/token/generate", "{}", master)
        val body = resp.getOrNull() ?: return null
        val newToken = runCatching {
            val json = JSONObject(body)
            json.optString("token").takeIf { it.isNotBlank() }
                ?: json.optString("access_token").takeIf { it.isNotBlank() }
        }.getOrNull() ?: return null
        tm.saveToken(newToken)
        return newToken
    }

    private fun extractOrigin(urlStr: String): String {
        return try {
            val parsed = URL(urlStr)
            val portPart = if (parsed.port != -1) ":${parsed.port}" else ""
            "${parsed.protocol}://${parsed.host}$portPart"
        } catch (_: Exception) {
            ""
        }
    }

    private suspend fun executeRequest(
        method: String,
        urlStr: String,
        bodyJson: String?,
        token: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(urlStr)
            conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 12000
            conn.requestMethod = method
            conn.setRequestProperty("Accept", "application/json, text/plain, */*")
            if (!token.isNullOrBlank()) {
                val bearer = if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token"
                conn.setRequestProperty("Authorization", bearer)
            }
            if (bodyJson != null) {
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.doOutput = true
                conn.outputStream.use { os ->
                    os.write(bodyJson.toByteArray(Charsets.UTF_8))
                }
            }

            val responseCode = conn.responseCode
            if (responseCode in 200..299) {
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                Result.success(response)
            } else {
                val errorStream: InputStream? = conn.errorStream
                val errorResponse = errorStream?.bufferedReader()?.use { it.readText() } ?: "Unknown error"
                Result.failure(Exception("HTTP $responseCode: $errorResponse"))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Network error: ${e.message}"))
        } finally {
            conn?.disconnect()
        }
    }

    private fun executeBytesRequest(urlStr: String, token: String?): Result<ByteArray> {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlStr)
            conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 20000
            conn.requestMethod = "GET"
            if (!token.isNullOrBlank()) {
                val bearer = if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token"
                conn.setRequestProperty("Authorization", bearer)
            }
            val code = conn.responseCode
            if (code in 200..299) {
                Result.success(conn.inputStream.use { it.readBytes() })
            } else {
                Result.failure(Exception("HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }
}
