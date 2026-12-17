package com.codershubinc.aaxion_music.utils

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TokenManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("aaxion_prefs", Context.MODE_PRIVATE)

    private val _accessTokenState = MutableStateFlow(getToken())
    val accessTokenState: StateFlow<String?> = _accessTokenState.asStateFlow()

    private val _masterTokenState = MutableStateFlow(getMasterToken())
    val masterTokenState: StateFlow<String?> = _masterTokenState.asStateFlow()

    private val _accentThemeIdState = MutableStateFlow(getAccentThemeId())
    val accentThemeIdState: StateFlow<String> = _accentThemeIdState.asStateFlow()

    private val _hideStatusBarState = MutableStateFlow(isStatusBarHidden())
    val hideStatusBarState: StateFlow<Boolean> = _hideStatusBarState.asStateFlow()

    private val _hideNavigationBarState = MutableStateFlow(isNavigationBarHidden())
    val hideNavigationBarState: StateFlow<Boolean> = _hideNavigationBarState.asStateFlow()

    fun saveAuthSession(
        accessToken: String,
        masterToken: String? = null,
        username: String? = null,
        deviceId: String? = null,
        deviceName: String? = null
    ) {
        prefs.edit().apply {
            putString("auth_token", accessToken)
            if (!masterToken.isNullOrBlank()) putString("master_token", masterToken)
            if (!username.isNullOrBlank()) putString("auth_username", username)
            if (!deviceId.isNullOrBlank()) putString("auth_device_id", deviceId)
            if (!deviceName.isNullOrBlank()) putString("auth_device_name", deviceName)
        }.apply()
        _accessTokenState.value = accessToken
        if (!masterToken.isNullOrBlank()) {
            _masterTokenState.value = masterToken
        }
    }

    fun saveToken(token: String) {
        prefs.edit().putString("auth_token", token).apply()
        _accessTokenState.value = token
    }

    fun getToken(): String? = prefs.getString("auth_token", null)

    fun getMasterToken(): String? = prefs.getString("master_token", null) ?: getToken()

    fun getUsername(): String? = prefs.getString("auth_username", null)

    fun getDeviceId(): String? = prefs.getString("auth_device_id", null)

    fun getDeviceName(): String? = prefs.getString("auth_device_name", null)

    fun clearToken() {
        prefs.edit()
            .remove("auth_token")
            .remove("master_token")
            .remove("auth_username")
            .remove("auth_device_id")
            .remove("auth_device_name")
            .apply()
        _accessTokenState.value = null
        _masterTokenState.value = null
    }

    fun isLoggedIn(): Boolean = !getToken().isNullOrBlank()

    fun saveServerUrl(url: String) {
        prefs.edit().putString("server_url", url.trim().trimEnd('/')).apply()
    }

    fun getServerUrl(): String? = prefs.getString("server_url", null)

    fun saveLastActiveUrl(url: String) {
        prefs.edit().putString("last_active_url", url.trim().trimEnd('/')).apply()
    }

    fun getLastActiveUrl(): String? = prefs.getString("last_active_url", null)

    fun saveConnectionMode(mode: String) {
        prefs.edit().putString("connection_mode", mode).apply()
    }

    fun getConnectionMode(): String = prefs.getString("connection_mode", "Auto") ?: "Auto"

    fun saveAccentThemeId(id: String) {
        prefs.edit().putString("accent_theme_id", id).apply()
        _accentThemeIdState.value = id
    }

    fun getAccentThemeId(): String = prefs.getString("accent_theme_id", "emerald") ?: "emerald"

    fun setStatusBarHidden(hidden: Boolean) {
        prefs.edit().putBoolean("hide_status_bar", hidden).apply()
        _hideStatusBarState.value = hidden
    }

    fun isStatusBarHidden(): Boolean = prefs.getBoolean("hide_status_bar", false)

    fun setNavigationBarHidden(hidden: Boolean) {
        prefs.edit().putBoolean("hide_nav_bar", hidden).apply()
        _hideNavigationBarState.value = hidden
    }

    fun isNavigationBarHidden(): Boolean = prefs.getBoolean("hide_nav_bar", false)

    companion object {
        @Volatile
        private var instance: TokenManager? = null

        fun getInstance(context: Context): TokenManager {
            return instance ?: synchronized(this) {
                instance ?: TokenManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
