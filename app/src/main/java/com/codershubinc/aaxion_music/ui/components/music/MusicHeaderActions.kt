package com.codershubinc.aaxion_music.ui.components.music

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_music.R
import com.codershubinc.aaxion_music.ui.components.music.immersive.BoundedSquareThumb
import com.codershubinc.aaxion_music.ui.designsystem.AaxionMusicWordmark
import com.codershubinc.aaxion_music.ui.designsystem.GlassButton
import com.codershubinc.aaxion_music.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_music.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.music.MusicPlaylist
import com.codershubinc.aaxion_music.utils.music.MusicTrack
import com.codershubinc.aaxion_music.utils.music.MusicUrlBuilder
import com.codershubinc.aaxion_music.utils.music.SavedAudioQueueSession

enum class MusicFilterChip(val label: String) {
    ALL("All"),
    FLAC("FLAC"),
    MP3("MP3"),
    OFFLINE("Offline"),
    PLAYLISTS("Playlists")
}

data class MusicSpotlightData(
    val activeTrackTitle: String,
    val activeSubtitle: String,
    val activeCodecLine: String,
    val activeArtworkUrl: String?,
    val isLivePlaying: Boolean,
    val hasResumeSession: Boolean,
    val recentCount: Int,
    val recentArtworkUrls: List<String>,
    val ambientMixCount: Int,
    val ambientArtworkUrl: String?
)

fun resolveSpotlightData(
    tracks: List<MusicTrack>,
    savedQueue: SavedAudioQueueSession?,
    activeTrack: MusicTrack?,
    isPlaying: Boolean,
    serverUri: String,
    token: String
): MusicSpotlightData {
    val active = activeTrack ?: savedQueue?.items?.getOrNull(savedQueue.currentIndex)?.toMusicTrack() ?: tracks.firstOrNull()
    val hasResume = activeTrack == null && savedQueue != null && savedQueue.items.isNotEmpty()

    val title = active?.cleanTitle ?: "Your Music Library"
    val subtitle = when {
        activeTrack != null && isPlaying -> "Currently Playing"
        activeTrack != null -> "Paused in Player"
        hasResume -> "Continue Listening"
        else -> "Quick Start Mix"
    }
    val codec = active?.let { "${it.codecLabel} • ${it.formattedDuration}" } ?: "Lossless Ready"
    val activeArt = active?.takeIf { it.imagePath.isNotBlank() && serverUri.isNotBlank() }?.let {
        MusicUrlBuilder.buildMusicArtworkUrl(serverUri, it.imagePath, token)
    }

    val recentUrls = savedQueue?.items.orEmpty()
        .mapNotNull { t ->
            if (t.imagePath.isNotBlank() && serverUri.isNotBlank()) {
                MusicUrlBuilder.buildMusicArtworkUrl(serverUri, t.imagePath, token)
            } else null
        }
        .distinct()
        .take(4)

    val ambientTracks = tracks.takeLast(12.coerceAtMost(tracks.size))
    val ambientArt = ambientTracks.firstOrNull { it.imagePath.isNotBlank() && serverUri.isNotBlank() }?.let {
        MusicUrlBuilder.buildMusicArtworkUrl(serverUri, it.imagePath, token)
    }

    return MusicSpotlightData(
        activeTrackTitle = title,
        activeSubtitle = subtitle,
        activeCodecLine = codec,
        activeArtworkUrl = activeArt,
        isLivePlaying = isPlaying && activeTrack != null,
        hasResumeSession = hasResume,
        recentCount = savedQueue?.items?.size ?: 0,
        recentArtworkUrls = recentUrls,
        ambientMixCount = ambientTracks.size,
        ambientArtworkUrl = ambientArt
    )
}

@Composable
internal fun CompactMusicTopBar(
    serverSourceLabel: String,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val accent = LocalAccentColor.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(
                painter = painterResource(id = R.drawable.aaxion_music_logo),
                contentDescription = "Aaxion Music",
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(CornerRadiusChip))
            )
            Column {
                AaxionMusicWordmark(suffixColor = accent, primaryFontSize = 16.sp, suffixFontSize = 15.sp)
                Text(
                    text = serverSourceLabel,
                    color = MusicTextMuted,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMono,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPillIconButton(
                onClick = onRefresh,
                icon = Icons.Default.Refresh,
                contentDescription = "Sync Music",
                tint = TextSecondary,
                accentHighlight = accent
            )
            GlassPillIconButton(
                onClick = onOpenSettings,
                icon = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = TextSecondary
            )
        }
    }
}

@Composable
internal fun MusicLibraryHeaderBlock(
    trackCount: Int,
    totalMinutes: Long,
    flacCount: Int,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isGridView: Boolean,
    onToggleGridView: () -> Unit,
    onRefresh: () -> Unit,
    isCompactLayout: Boolean
) {
    val accent = LocalAccentColor.current
    val focusManager = LocalFocusManager.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Music Library",
                    color = TextPrimary,
                    fontSize = if (isCompactLayout) 22.sp else 25.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Black
                )
                Spacer(modifier = Modifier.height(2.dp))
                val flacLabel = if (flacCount > 0) " • $flacCount FLAC" else ""
                Text(
                    text = "$trackCount tracks • $totalMinutes min$flacLabel",
                    color = MusicTextMuted,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMono,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isCompactLayout) {
                    GlassPillIconButton(
                        onClick = onRefresh,
                        icon = Icons.Default.Refresh,
                        contentDescription = "Sync Library",
                        tint = TextSecondary,
                        accentHighlight = accent
                    )
                }
                GlassPillIconButton(
                    onClick = onToggleGridView,
                    icon = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    contentDescription = "Toggle View",
                    tint = accent,
                    accentHighlight = accent
                )
            }
        }

        // Touch-friendly rounded pill search bar
        val searchShape = RoundedCornerShape(CornerRadiusSearchPill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(searchShape)
                .background(Surface2)
                .border(1.dp, GlassBrushes.specularBorder(), searchShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, null, tint = MusicTextMuted, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Search tracks, artists, albums...",
                        color = MusicTextMuted,
                        fontSize = 13.sp,
                        fontFamily = ModernSans
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(accent),
                    textStyle = TextStyle(color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear search",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp).clickable { onSearchQueryChange("") }
                )
            }
        }
    }
}

@Composable
internal fun SpotlightAndQuickMixSection(
    data: MusicSpotlightData,
    isCompactLayout: Boolean,
    onActiveSpotlightClick: () -> Unit,
    onRecentlyPlayedClick: () -> Unit,
    onAmbientMixClick: () -> Unit
) {
    val accent = LocalAccentColor.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Dynamic Spotlight & Quick Mix",
            color = TextPrimary,
            fontSize = 13.5.sp,
            fontFamily = ModernSans,
            fontWeight = FontWeight.SemiBold
        )
        if (isCompactLayout) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    SpotlightCard(
                        data = data,
                        accent = accent,
                        onClick = onActiveSpotlightClick,
                        modifier = Modifier.width(256.dp).height(76.dp)
                    )
                }
                item {
                    QuickMixTile(
                        title = "Recently Played",
                        subtitle = "${data.recentCount} tracks • Resume",
                        collageUrls = data.recentArtworkUrls,
                        singleUrl = null,
                        onClick = onRecentlyPlayedClick,
                        modifier = Modifier.width(226.dp).height(76.dp)
                    )
                }
                item {
                    QuickMixTile(
                        title = "Ambient Chill Mix",
                        subtitle = "${data.ambientMixCount} tracks",
                        collageUrls = emptyList(),
                        singleUrl = data.ambientArtworkUrl,
                        onClick = onAmbientMixClick,
                        modifier = Modifier.width(214.dp).height(76.dp)
                    )
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SpotlightCard(
                    data = data,
                    accent = accent,
                    onClick = onActiveSpotlightClick,
                    modifier = Modifier.weight(1.1f).height(82.dp)
                )
                QuickMixTile(
                    title = "Recently Played",
                    subtitle = "${data.recentCount} tracks • Resume",
                    collageUrls = data.recentArtworkUrls,
                    singleUrl = null,
                    onClick = onRecentlyPlayedClick,
                    modifier = Modifier.weight(0.95f).height(82.dp)
                )
                QuickMixTile(
                    title = "Ambient Chill Mix",
                    subtitle = "${data.ambientMixCount} tracks",
                    collageUrls = emptyList(),
                    singleUrl = data.ambientArtworkUrl,
                    onClick = onAmbientMixClick,
                    modifier = Modifier.weight(0.95f).height(82.dp)
                )
            }
        }
    }
}

@Composable
private fun SpotlightCard(
    data: MusicSpotlightData,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusCardCompact)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.22f), Surface1)))
            .border(1.dp, GlassBrushes.specularBorder(accent), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BoundedSquareThumb(artworkUrl = data.activeArtworkUrl, size = 48.dp, cornerRadius = CornerRadiusSmall)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = data.activeTrackTitle,
                color = TextPrimary,
                fontSize = 13.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = data.activeSubtitle,
                color = accent,
                fontSize = 11.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = data.activeCodecLine,
                color = MusicTextMuted,
                fontSize = 10.sp,
                fontFamily = JetBrainsMono,
                maxLines = 1
            )
        }
        StaticWaveformGlyph(accent = accent, modifier = Modifier.width(26.dp).height(24.dp))
    }
}

@Composable
private fun StaticWaveformGlyph(accent: Color, modifier: Modifier = Modifier) {
    val bars = remember { listOf(0.45f, 0.82f, 0.58f, 0.95f, 0.65f, 0.40f) }
    Canvas(modifier = modifier) {
        val step = size.width / bars.size
        val strokeW = (step * 0.48f).coerceAtLeast(2f)
        val centerY = size.height / 2f
        bars.forEachIndexed { i, amp ->
            val x = i * step + step / 2f
            val h = (amp * size.height * 0.44f).coerceAtLeast(3f)
            drawLine(
                color = accent.copy(alpha = 0.88f),
                start = Offset(x, centerY - h),
                end = Offset(x, centerY + h),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun QuickMixTile(
    title: String,
    subtitle: String,
    collageUrls: List<String>,
    singleUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CornerRadiusCardCompact)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Surface1)
            .border(1.dp, GlassBrushes.specularBorder(), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (collageUrls.isNotEmpty()) {
            TwoByTwoCollage(urls = collageUrls)
        } else {
            BoundedSquareThumb(artworkUrl = singleUrl, size = 48.dp, cornerRadius = CornerRadiusSmall)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = MusicTextMuted, fontSize = 11.sp, fontFamily = ModernSans, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TwoByTwoCollage(urls: List<String>) {
    val slots = remember(urls) { List(4) { i -> urls.getOrNull(i % urls.size) } }
    Column(
        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(CornerRadiusSmall)),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            BoundedSquareThumb(slots[0], 23.dp, 0.dp, Modifier.weight(1f).fillMaxHeight())
            BoundedSquareThumb(slots[1], 23.dp, 0.dp, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            BoundedSquareThumb(slots[2], 23.dp, 0.dp, Modifier.weight(1f).fillMaxHeight())
            BoundedSquareThumb(slots[3], 23.dp, 0.dp, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
internal fun MusicFilterChipsRow(
    selected: MusicFilterChip,
    allCount: Int,
    offlineCount: Int,
    playlistCount: Int,
    onSelect: (MusicFilterChip) -> Unit
) {
    val accent = LocalAccentColor.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(MusicFilterChip.entries) { chip ->
            val isSelected = chip == selected
            val label = when (chip) {
                MusicFilterChip.ALL -> "All ($allCount)"
                MusicFilterChip.OFFLINE -> "Offline ($offlineCount)"
                MusicFilterChip.PLAYLISTS -> "Playlists ($playlistCount)"
                else -> chip.label
            }
            val shape = RoundedCornerShape(CornerRadiusChip)
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .clip(shape)
                    .background(if (isSelected) accent else Surface2)
                    .border(1.dp, GlassBrushes.specularBorder(if (isSelected) accent else null), shape)
                    .clickable { onSelect(chip) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSelected) Color.White else TextSecondary,
                    fontSize = 11.5.sp,
                    fontFamily = ModernSans,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
internal fun AddToPlaylistPickerDialog(
    track: MusicTrack,
    playlists: List<MusicPlaylist>,
    serverUri: String,
    token: String,
    onSelectPlaylist: (MusicPlaylist) -> Unit,
    onCreateNewPlaylist: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    var showCreateInput by remember { mutableStateOf(playlists.isEmpty()) }
    var newName by remember { mutableStateOf("") }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Add to Playlist",
        accentHighlight = accent,
        confirmButton = if (showCreateInput) {
            {
                GlassButton(
                    text = "Create & Add",
                    isPrimary = true,
                    enabled = newName.trim().isNotEmpty(),
                    accentColor = accent,
                    onClick = { onCreateNewPlaylist(newName.trim()) }
                )
            }
        } else null,
        dismissButton = {
            GlassButton(text = "Cancel", isPrimary = false, accentColor = accent, onClick = onDismiss)
        }
    ) {
        if (showCreateInput) {
            androidx.compose.material3.OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                singleLine = true,
                label = { Text("New Playlist Name") },
                shape = RoundedCornerShape(CornerRadiusPill),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(playlists, key = { it.id }) { pl ->
                    val cover = pl.items.firstOrNull { it.imagePath.isNotBlank() }?.imagePath
                    val coverUrl = if (!cover.isNullOrBlank() && serverUri.isNotBlank()) {
                        MusicUrlBuilder.buildMusicArtworkUrl(serverUri, cover, token)
                    } else null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(CornerRadiusPill))
                            .background(Surface2)
                            .clickable { onSelectPlaylist(pl) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BoundedSquareThumb(artworkUrl = coverUrl, size = 38.dp, cornerRadius = CornerRadiusSmall)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans, fontWeight = FontWeight.SemiBold)
                            Text("${pl.items.size} tracks", color = MusicTextMuted, fontSize = 11.sp, fontFamily = JetBrainsMono)
                        }
                        Icon(Icons.Rounded.PlayArrow, null, tint = accent)
                    }
                }
                item {
                    GlassButton(
                        text = "New Playlist",
                        isPrimary = false,
                        accentColor = accent,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showCreateInput = true }
                    )
                }
            }
        }
    }
}
