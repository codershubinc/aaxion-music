package com.codershubinc.aaxion_music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import com.codershubinc.aaxion_music.ui.designsystem.*
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.ConnectionMode
import com.codershubinc.aaxion_music.utils.ServerSelector
import com.codershubinc.aaxion_music.utils.TokenManager
import com.codershubinc.aaxion_music.utils.music.MusicOfflineCacheManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val tokenManager = remember(context) { TokenManager.getInstance(context) }
    val serverSelector = remember(context) { ServerSelector(context) }
    val offlineCacheManager = remember(context) { MusicOfflineCacheManager.getInstance(context) }
    val offlineRecords by offlineCacheManager.offlineRecords.collectAsState()
    val musicCacheBytes by offlineCacheManager.cacheStorageBytes.collectAsState()
    val activeThemeId by tokenManager.accentThemeIdState.collectAsState()
    val hideStatusBar by tokenManager.hideStatusBarState.collectAsState()
    val hideNavBar by tokenManager.hideNavigationBarState.collectAsState()

    val accent = LocalAccentColor.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var serverUrl by remember { mutableStateOf(tokenManager.getServerUrl().orEmpty()) }
    var connectionMode by remember { mutableStateOf(serverSelector.getConnectionMode()) }
    var imageCacheBytes by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val dir = context.cacheDir.resolve("image_cache")
            imageCacheBytes = if (dir.exists()) {
                dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            } else 0L
        }
    }

    AmoledGlassBackground(accentColor = accent) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Settings",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        Box(modifier = Modifier.padding(start = 12.dp)) {
                            GlassPillIconButton(
                                onClick = onBack,
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "SERVER & CONNECTION",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                )

                InsetGroupedGlassCard(accentHighlight = accent) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Connection Mode",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                ConnectionMode.Auto to "Auto",
                                ConnectionMode.LocalOnly to "Local",
                                ConnectionMode.RemoteOnly to "Remote"
                            ).forEach { (mode, label) ->
                                val selected = connectionMode == mode
                                val shape = RoundedCornerShape(CornerRadiusPill)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(shape)
                                        .background(if (selected) accent.copy(alpha = 0.16f) else Surface2)
                                        .border(1.dp, GlassBrushes.specularBorder(if (selected) accent else null), shape)
                                        .clickable {
                                            connectionMode = mode
                                            serverSelector.setConnectionMode(mode)
                                        }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) accent else TextSecondary,
                                        fontSize = 12.sp,
                                        fontFamily = ModernSans,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = { serverUrl = it },
                            label = { Text("Backup Tunnel / HTTPS URL") },
                            placeholder = { Text("https://your-aaxion-host.com") },
                            singleLine = true,
                            shape = RoundedCornerShape(CornerRadiusPill),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedContainerColor = Surface2,
                                unfocusedContainerColor = Surface2,
                                focusedBorderColor = accent,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                                focusedLabelColor = accent,
                                unfocusedLabelColor = TextSecondary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        GlassButton(
                            text = "Save Tunnel URL",
                            icon = Icons.Default.Save,
                            isPrimary = true,
                            accentColor = accent,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val trimmed = serverUrl.trim()
                                if (trimmed.isEmpty() || trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
                                    tokenManager.saveServerUrl(trimmed)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (trimmed.isEmpty()) "Backup URL cleared" else "Tunnel URL saved"
                                        )
                                    }
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("URL must start with http:// or https://")
                                    }
                                }
                            }
                        )
                    }
                }

                Text(
                    text = "APPEARANCE & SYSTEM BARS",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                )

                InsetGroupedGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Accent Theme",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontFamily = ModernSans,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MusicAccentTheme.entries.forEach { theme ->
                                val isSelected = theme.id == activeThemeId
                                val color = Color(theme.colorHex)
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.2f),
                                            shape = CircleShape
                                        )
                                        .clickable { tokenManager.saveAccentThemeId(theme.id) }
                                )
                            }
                        }

                        InsetGlassDivider(startIndent = 0.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Hide Status Bar", color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans)
                            Switch(
                                checked = hideStatusBar,
                                onCheckedChange = { tokenManager.setStatusBarHidden(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = accent)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Hide Navigation Bar", color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans)
                            Switch(
                                checked = hideNavBar,
                                onCheckedChange = { tokenManager.setNavigationBarHidden(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = accent)
                            )
                        }
                    }
                }

                Text(
                    text = "STORAGE & CACHE",
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                )

                InsetGroupedGlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Music & Artwork Cache (/music)",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val count = offlineRecords.size
                            val trackLabel = if (count == 1) "1 track" else "$count tracks"
                            Text(
                                text = "${formatFileSize(musicCacheBytes)} used • $trackLabel",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono
                            )
                        }
                        if (offlineRecords.isNotEmpty() || musicCacheBytes > 0L) {
                            GlassButton(
                                text = "Clear",
                                isPrimary = false,
                                accentColor = accent,
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        offlineCacheManager.clearAll()
                                        withContext(Dispatchers.Main) {
                                            scope.launch { snackbarHostState.showSnackbar("Music cache cleared") }
                                        }
                                    }
                                }
                            )
                        }
                    }

                    InsetGlassDivider(startIndent = 16.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Coil Thumbnail Buffer",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontFamily = ModernSans,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${formatFileSize(imageCacheBytes)} used",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono
                            )
                        }
                        if (imageCacheBytes > 0L) {
                            GlassButton(
                                text = "Clear",
                                isPrimary = false,
                                accentColor = AccentAmber,
                                onClick = {
                                    val loader = SingletonImageLoader.get(context)
                                    loader.memoryCache?.clear()
                                    scope.launch(Dispatchers.IO) {
                                        loader.diskCache?.clear()
                                        context.cacheDir.resolve("image_cache").deleteRecursively()
                                        imageCacheBytes = 0L
                                        withContext(Dispatchers.Main) {
                                            scope.launch { snackbarHostState.showSnackbar("Thumbnail buffer cleared") }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                GlassButton(
                    text = "Sign Out",
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    isPrimary = false,
                    accentColor = AaxionDanger,
                    onClick = onLogout,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
