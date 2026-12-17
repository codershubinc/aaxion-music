package com.codershubinc.aaxion_music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import com.codershubinc.aaxion_music.ui.components.AaxionMusicWelcomeScreen
import com.codershubinc.aaxion_music.ui.components.LoadingScreen
import com.codershubinc.aaxion_music.ui.components.LoginScreen
import com.codershubinc.aaxion_music.ui.components.SettingsScreen
import com.codershubinc.aaxion_music.ui.components.music.MusicMainScreen
import com.codershubinc.aaxion_music.ui.designsystem.applyConfiguredSystemBars
import com.codershubinc.aaxion_music.ui.theme.AaxionBg
import com.codershubinc.aaxion_music.ui.theme.AaxionMusicTheme
import com.codershubinc.aaxion_music.ui.theme.MusicAccentTheme
import com.codershubinc.aaxion_music.utils.AaxionServiceInfo
import com.codershubinc.aaxion_music.utils.NetworkDiscovery
import com.codershubinc.aaxion_music.utils.TokenManager
import com.codershubinc.aaxion_music.utils.music.ProvideMusicController
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            val context = LocalContext.current
            val tokenManager = remember(context) { TokenManager.getInstance(context) }
            val accentId by tokenManager.accentThemeIdState.collectAsState()
            val hideStatusBar by tokenManager.hideStatusBarState.collectAsState()
            val hideNavBar by tokenManager.hideNavigationBarState.collectAsState()

            LaunchedEffect(hideStatusBar, hideNavBar) {
                applyConfiguredSystemBars(window, hideStatusBar, hideNavBar)
            }

            AaxionMusicTheme(accentTheme = MusicAccentTheme.fromId(accentId)) {
                ProvideMusicController {
                    var currentScreen by remember { mutableStateOf(Screen.Loading) }
                    var discoveredService by remember { mutableStateOf<AaxionServiceInfo?>(null) }
                    var initialCheckDone by remember { mutableStateOf(false) }

                    val discovery = remember { NetworkDiscovery(context) }

                    LaunchedEffect(currentScreen) {
                        if (currentScreen == Screen.Loading) {
                            discoveredService = null
                            discovery.discoverServices(
                                onServiceFound = { service -> discoveredService = service },
                                onDiscoveryLost = { _ -> }
                            )
                            delay(1800L)
                            if (!initialCheckDone) {
                                initialCheckDone = true
                                currentScreen = if (tokenManager.isLoggedIn()) Screen.MainApp else Screen.Welcome
                            } else {
                                currentScreen = if (tokenManager.isLoggedIn()) Screen.MainApp else Screen.Login
                            }
                        }
                    }

                    DisposableEffect(Unit) {
                        onDispose { discovery.stopDiscovery() }
                    }

                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = AaxionBg
                    ) {
                        when (currentScreen) {
                            Screen.Loading -> LoadingScreen()
                            Screen.Welcome -> AaxionMusicWelcomeScreen(
                                onGetStartedClick = { currentScreen = Screen.Login }
                            )
                            Screen.Login -> LoginScreen(
                                serverInfo = discoveredService,
                                onLoginSuccess = { currentScreen = Screen.MainApp },
                                onRetryDiscovery = { currentScreen = Screen.Loading }
                            )
                            Screen.MainApp -> MusicMainScreen(
                                serverInfo = discoveredService,
                                onLogout = {
                                    tokenManager.clearToken()
                                    currentScreen = Screen.Welcome
                                },
                                onRetryDiscovery = { currentScreen = Screen.Loading },
                                onOpenSettings = { currentScreen = Screen.Settings }
                            )
                            Screen.Settings -> SettingsScreen(
                                onBack = { currentScreen = Screen.MainApp },
                                onLogout = {
                                    tokenManager.clearToken()
                                    currentScreen = Screen.Welcome
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

enum class Screen {
    Loading, Welcome, Login, MainApp, Settings
}
