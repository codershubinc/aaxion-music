package com.codershubinc.aaxion_music.ui.components.music

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_music.R
import com.codershubinc.aaxion_music.ui.designsystem.AaxionMusicWordmark
import com.codershubinc.aaxion_music.ui.designsystem.GlassButton
import com.codershubinc.aaxion_music.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_music.ui.designsystem.InsetGlassDivider
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.ConnectionMode
import com.codershubinc.aaxion_music.utils.ServerSelector

@Composable
fun SidebarWrapper(
    modifier: Modifier = Modifier,
    isMobile: Boolean,
    onCloseDrawer: () -> Unit,
    onLogout: () -> Unit,
    onOpenSettings: () -> Unit,
    onModeChange: () -> Unit
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val serverSelector = remember { ServerSelector(context) }
    var connectionMode by remember { mutableStateOf(serverSelector.getConnectionMode()) }
    var showNoBackupDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .background(Surface1)
            .border(width = 1.dp, brush = GlassBrushes.specularBorder(), shape = RoundedCornerShape(0.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.aaxion_music_logo),
                contentDescription = "Aaxion Music",
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(CornerRadiusChip))
            )
            AaxionMusicWordmark(suffixColor = accent, primaryFontSize = 17.sp, suffixFontSize = 15.sp)
        }

        InsetGlassDivider(startIndent = 0.dp)

        SidebarNavItem(
            icon = Icons.Default.LibraryMusic,
            label = "Music Library",
            isSelected = true,
            accent = accent,
            onClick = { if (isMobile) onCloseDrawer() }
        )

        SidebarNavItem(
            icon = Icons.Default.Settings,
            label = "Settings",
            isSelected = false,
            accent = accent,
            onClick = {
                if (isMobile) onCloseDrawer()
                onOpenSettings()
            }
        )

        InsetGlassDivider(startIndent = 0.dp)

        Text(
            text = "CONNECTION MODE",
            color = TextTertiary,
            fontSize = 10.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )

        ConnectionModeItem(
            icon = Icons.Default.Wifi,
            label = "Auto",
            isSelected = connectionMode == ConnectionMode.Auto,
            accent = accent,
            onClick = {
                connectionMode = ConnectionMode.Auto
                serverSelector.setConnectionMode(ConnectionMode.Auto)
                onModeChange()
            }
        )
        ConnectionModeItem(
            icon = Icons.Default.Router,
            label = "Local Only",
            isSelected = connectionMode == ConnectionMode.LocalOnly,
            accent = accent,
            onClick = {
                connectionMode = ConnectionMode.LocalOnly
                serverSelector.setConnectionMode(ConnectionMode.LocalOnly)
                onModeChange()
            }
        )
        ConnectionModeItem(
            icon = Icons.Default.Language,
            label = "Remote Only",
            isSelected = connectionMode == ConnectionMode.RemoteOnly,
            accent = accent,
            onClick = {
                if (serverSelector.hasBackupUrlConfigured()) {
                    connectionMode = ConnectionMode.RemoteOnly
                    serverSelector.setConnectionMode(ConnectionMode.RemoteOnly)
                    onModeChange()
                } else {
                    showNoBackupDialog = true
                }
            }
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CornerRadiusPill))
                .clickable { onLogout() }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, "Sign Out", tint = AaxionDanger, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text("Sign Out", color = AaxionDanger, fontSize = 13.5.sp, fontFamily = ModernSans, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showNoBackupDialog) {
        GlassDialog(
            onDismissRequest = { showNoBackupDialog = false },
            title = "Backup URL Missing",
            accentHighlight = accent,
            confirmButton = {
                GlassButton(
                    text = "Settings",
                    isPrimary = true,
                    accentColor = accent,
                    onClick = {
                        showNoBackupDialog = false
                        onOpenSettings()
                    }
                )
            },
            dismissButton = {
                GlassButton(text = "Cancel", isPrimary = false, accentColor = accent, onClick = { showNoBackupDialog = false })
            }
        ) {
            Text(
                text = "You haven't configured a remote HTTPS/tunnel server URL yet.",
                color = TextSecondary,
                fontSize = 13.sp,
                fontFamily = ModernSans
            )
        }
    }
}

@Composable
private fun SidebarNavItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(CornerRadiusPill)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isSelected) accent.copy(alpha = 0.14f) else Color.Transparent)
            .then(
                if (isSelected) Modifier.border(1.dp, GlassBrushes.specularBorder(accent), shape) else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = if (isSelected) accent else TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            color = if (isSelected) TextPrimary else TextSecondary,
            fontSize = 13.5.sp,
            fontFamily = ModernSans,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun ConnectionModeItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(CornerRadiusPill)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isSelected) accent.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = if (isSelected) accent else TextSecondary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, color = if (isSelected) TextPrimary else TextSecondary, fontSize = 13.sp, fontFamily = ModernSans)
        if (isSelected) {
            Spacer(modifier = Modifier.weight(1f))
            Icon(Icons.Default.Check, null, tint = accent, modifier = Modifier.size(16.dp))
        }
    }
}
