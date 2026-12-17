package com.codershubinc.aaxion_music.utils

import android.content.Context
import java.net.URL

enum class ConnectionMode {
    Auto, LocalOnly, RemoteOnly
}

class ServerSelector(context: Context) {
    private val tokenManager = TokenManager.getInstance(context)

    fun getActiveServerUrl(discoveredService: AaxionServiceInfo?): String {
        val mode = getConnectionMode()
        val backupUrl = tokenManager.getServerUrl()?.trim()?.trimEnd('/') ?: ""
        val localUrl = if (discoveredService != null &&
            discoveredService.host.isNotBlank() &&
            discoveredService.host != "Unknown" &&
            discoveredService.port > 0
        ) {
            "http://${discoveredService.host}:${discoveredService.port}"
        } else ""

        val selected = when (mode) {
            ConnectionMode.LocalOnly -> localUrl.ifBlank { tokenManager.getLastActiveUrl().orEmpty() }
            ConnectionMode.RemoteOnly -> backupUrl
            ConnectionMode.Auto -> localUrl.ifBlank { backupUrl }.ifBlank { tokenManager.getLastActiveUrl().orEmpty() }
        }
        if (selected.isNotBlank()) {
            tokenManager.saveLastActiveUrl(selected)
        }
        return selected
    }

    fun getConnectionMode(): ConnectionMode {
        return try {
            ConnectionMode.valueOf(tokenManager.getConnectionMode())
        } catch (_: Exception) {
            ConnectionMode.Auto
        }
    }

    fun setConnectionMode(mode: ConnectionMode) {
        tokenManager.saveConnectionMode(mode.name)
    }

    fun hasBackupUrlConfigured(): Boolean = !tokenManager.getServerUrl().isNullOrBlank()

    fun getSourceLabel(discoveredService: AaxionServiceInfo?): String {
        val url = getActiveServerUrl(discoveredService)
        val backupUrl = tokenManager.getServerUrl()?.trim()?.trimEnd('/') ?: ""
        return when {
            url.isBlank() -> "Disconnected"
            url == backupUrl && backupUrl.isNotBlank() -> "Remote (Tunnel/DNS)"
            else -> "Local (LAN)"
        }
    }

    fun getHostAndPort(url: String): Pair<String, Int> {
        return try {
            val parsedUrl = URL(url)
            val host = parsedUrl.host
            val port = if (parsedUrl.port != -1) parsedUrl.port else if (parsedUrl.protocol == "https") 443 else 80
            Pair(host, port)
        } catch (_: Exception) {
            Pair("", 0)
        }
    }
}
