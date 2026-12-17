package com.codershubinc.aaxion_music.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_music.R
import com.codershubinc.aaxion_music.ui.designsystem.AaxionMusicWordmark
import com.codershubinc.aaxion_music.ui.designsystem.AmoledGlassBackground
import com.codershubinc.aaxion_music.ui.designsystem.GlassButton
import com.codershubinc.aaxion_music.ui.designsystem.GlassCard
import com.codershubinc.aaxion_music.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.AaxionServiceInfo
import com.codershubinc.aaxion_music.utils.HttpClient
import com.codershubinc.aaxion_music.utils.TokenManager
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun LoginScreen(
    serverInfo: AaxionServiceInfo?,
    onLoginSuccess: () -> Unit,
    onRetryDiscovery: () -> Unit
) {
    val context = LocalContext.current
    val tokenManager = remember { TokenManager.getInstance(context) }
    val accent = LocalAccentColor.current
    val scope = rememberCoroutineScope()

    val discoveredUrl = remember(serverInfo) {
        if (serverInfo != null && serverInfo.host.isNotBlank() && serverInfo.host != "Unknown" && serverInfo.port > 0) {
            "http://${serverInfo.host}:${serverInfo.port}"
        } else ""
    }

    var manualServerUrl by remember(discoveredUrl) {
        mutableStateOf(
            discoveredUrl.ifBlank {
                tokenManager.getServerUrl().orEmpty().ifBlank { tokenManager.getLastActiveUrl().orEmpty() }
            }
        )
    }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoggingIn by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }

    val activeTargetUrl = manualServerUrl.trim().trimEnd('/')

    AmoledGlassBackground(accentColor = accent) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.aaxion_music_logo),
                contentDescription = "Aaxion Music",
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(CornerRadiusMedium))
            )

            Spacer(modifier = Modifier.height(12.dp))

            AaxionMusicWordmark(suffixColor = accent, primaryFontSize = 24.sp, suffixFontSize = 20.sp)

            Spacer(modifier = Modifier.height(22.dp))

            GlassCard(
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                accentHighlight = accent
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (discoveredUrl.isNotBlank()) AaxionSuccess else TextTertiary)
                        )
                        Text(
                            text = if (discoveredUrl.isNotBlank()) {
                                "Server Found: ${serverInfo?.deviceName?.ifBlank { serverInfo.name }}"
                            } else {
                                "Manual or Discovered Host"
                            },
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    GlassPillIconButton(
                        onClick = onRetryDiscovery,
                        icon = Icons.Default.Refresh,
                        contentDescription = "Scan LAN",
                        size = 32.dp,
                        iconSize = 16.dp,
                        tint = accent,
                        accentHighlight = accent
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = Surface2,
                    unfocusedContainerColor = Surface2,
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                    focusedLabelColor = accent,
                    unfocusedLabelColor = TextSecondary,
                    cursorColor = accent
                )

                OutlinedTextField(
                    value = manualServerUrl,
                    onValueChange = { manualServerUrl = it },
                    label = { Text("Server URI") },
                    placeholder = { Text("http://192.168.1.150:8080") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadiusPill),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadiusPill),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(CornerRadiusPill),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                if (loginError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = loginError.orEmpty(),
                        color = AaxionDanger,
                        fontSize = 12.sp,
                        fontFamily = ModernSans
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                GlassButton(
                    text = "Sign In",
                    isPrimary = true,
                    isLoading = isLoggingIn,
                    enabled = activeTargetUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
                    accentColor = accent,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        isLoggingIn = true
                        loginError = null
                        scope.launch {
                            val normalizedUrl = if (activeTargetUrl.startsWith("http://", ignoreCase = true) ||
                                activeTargetUrl.startsWith("https://", ignoreCase = true)
                            ) {
                                activeTargetUrl
                            } else {
                                "http://$activeTargetUrl"
                            }

                            val payload = JSONObject().apply {
                                put("username", username.trim())
                                put("password", password)
                            }
                            var res = HttpClient.postJson("$normalizedUrl/api/v1/auth/login", payload)
                            if (res.isFailure && res.exceptionOrNull()?.message?.startsWith("HTTP 404") == true) {
                                res = HttpClient.postJson("$normalizedUrl/auth/login", payload)
                            }
                            isLoggingIn = false
                            res.fold(
                                onSuccess = { body ->
                                    runCatching {
                                        val json = JSONObject(body)
                                        val master = json.optString("token", "")
                                        val access = json.optString("access_token", "").ifBlank { master }
                                        val devObj = json.optJSONObject("device_info")
                                        val devId = devObj?.optString("id", "").orEmpty()
                                        val devName = devObj?.optString("name", "").orEmpty()
                                        if (access.isBlank()) {
                                            loginError = "Invalid server login response"
                                        } else {
                                            tokenManager.saveAuthSession(
                                                accessToken = access,
                                                masterToken = master.ifBlank { access },
                                                username = username.trim(),
                                                deviceId = devId,
                                                deviceName = devName
                                            )
                                            tokenManager.saveLastActiveUrl(normalizedUrl)
                                            if (normalizedUrl.startsWith("https://", ignoreCase = true)) {
                                                tokenManager.saveServerUrl(normalizedUrl)
                                            }
                                            onLoginSuccess()
                                        }
                                    }.onFailure {
                                        loginError = "Failed to parse login response"
                                    }
                                },
                                onFailure = { err ->
                                    loginError = err.message ?: "Authentication failed"
                                }
                            )
                        }
                    }
                )
            }
        }
    }
}
