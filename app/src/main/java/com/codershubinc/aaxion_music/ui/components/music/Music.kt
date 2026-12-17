package com.codershubinc.aaxion_music.ui.components.music

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_music.R
import com.codershubinc.aaxion_music.ui.components.music.immersive.BoundedSquareThumb
import com.codershubinc.aaxion_music.ui.designsystem.AmoledGlassBackground
import com.codershubinc.aaxion_music.ui.designsystem.GlassButton
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.AaxionServiceInfo
import com.codershubinc.aaxion_music.utils.ServerSelector
import com.codershubinc.aaxion_music.utils.TokenManager
import com.codershubinc.aaxion_music.utils.music.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private data class ActiveTrackSnapshot(
    val trackId: Long? = null,
    val rawPath: String = "",
    val track: MusicTrack? = null,
    val isPlaying: Boolean = false
)

@Composable
fun MusicMainScreen(
    serverInfo: AaxionServiceInfo?,
    onLogout: () -> Unit = {},
    onRetryDiscovery: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val tokenManager = remember(context) { TokenManager.getInstance(context) }
    val serverSelector = remember(context) { ServerSelector(context) }
    val musicHandler = LocalMusicController.current
    val offlineCacheManager = remember(context) { MusicOfflineCacheManager.getInstance(context) }
    val playlistRepo = remember(context) { MusicPlaylistRepository.getInstance(context) }
    val historyManager = remember(context) { MusicHistoryManager.getInstance(context) }

    val token = tokenManager.accessTokenState.collectAsState().value.orEmpty()
    val offlineRecords by offlineCacheManager.offlineRecords.collectAsState()
    val downloadingProgress by offlineCacheManager.downloadingProgress.collectAsState()
    val savedPlaylists by playlistRepo.playlists.collectAsState()
    val savedQueue by historyManager.savedQueueSession.collectAsState()
    val activeTrackState by remember(musicHandler) {
        musicHandler.state.map { s ->
            ActiveTrackSnapshot(
                trackId = s.currentTrack?.id,
                rawPath = s.currentTrack?.filePath.orEmpty(),
                track = s.currentTrack,
                isPlaying = s.isPlaying
            )
        }.distinctUntilChanged()
    }.collectAsState(initial = ActiveTrackSnapshot())

    var musicList by remember { mutableStateOf<List<MusicTrack>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(MusicFilterChip.ALL) }
    var isGridView by rememberSaveable { mutableStateOf(true) }
    var playlistTargetTrack by remember { mutableStateOf<MusicTrack?>(null) }

    val activeUrl = serverSelector.getActiveServerUrl(serverInfo)
    val sourceLabel = serverSelector.getSourceLabel(serverInfo)
    val accent = LocalAccentColor.current

    LaunchedEffect(activeUrl, refreshTrigger) {
        isLoading = true
        val fetched = if (activeUrl.isNotBlank()) {
            FetchMusic.fetchAllMusic(activeUrl, token, context).getOrNull()
        } else null

        if (fetched != null) {
            musicList = fetched
        } else {
            val offlineTracks = offlineCacheManager.getOfflineMusicTracks()
            if (musicList.isEmpty() && offlineTracks.isNotEmpty()) {
                musicList = offlineTracks
            }
        }
        isLoading = false
    }

    val allTracks = remember(musicList, offlineRecords) {
        if (musicList.isNotEmpty()) musicList else offlineCacheManager.getOfflineMusicTracks()
    }

    val filteredTracks = remember(allTracks, searchQuery, selectedFilter, offlineRecords) {
        val base = when (selectedFilter) {
            MusicFilterChip.ALL -> allTracks
            MusicFilterChip.FLAC -> allTracks.filter { it.isLosslessFlac }
            MusicFilterChip.MP3 -> allTracks.filter { it.codecLabel == "MP3" }
            MusicFilterChip.OFFLINE -> offlineCacheManager.getOfflineMusicTracks()
            MusicFilterChip.PLAYLISTS -> allTracks
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) base else base.filter {
            it.cleanTitle.contains(q, ignoreCase = true) ||
                it.displayArtist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true) ||
                it.codecLabel.contains(q, ignoreCase = true)
        }
    }

    val totalMinutes = remember(allTracks) { (allTracks.sumOf { it.duration } / 60.0).toLong() }
    val flacCount = remember(allTracks) { allTracks.count { it.isLosslessFlac } }
    val spotlightData = remember(allTracks, savedQueue, activeTrackState, activeUrl, token) {
        resolveSpotlightData(
            tracks = allTracks,
            savedQueue = savedQueue,
            activeTrack = activeTrackState.track,
            isPlaying = activeTrackState.isPlaying,
            serverUri = activeUrl,
            token = token
        )
    }

    AmoledGlassBackground(accentColor = accent) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isTablet = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isTablet) {
                    SidebarWrapper(
                        modifier = Modifier.width(232.dp).fillMaxHeight(),
                        isMobile = false,
                        onCloseDrawer = {},
                        onLogout = onLogout,
                        onOpenSettings = onOpenSettings,
                        onModeChange = { refreshTrigger++ }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .imePadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (isTablet) 20.dp else 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!isTablet) {
                            CompactMusicTopBar(
                                serverSourceLabel = sourceLabel,
                                onRefresh = { refreshTrigger++ },
                                onOpenSettings = onOpenSettings
                            )
                        }

                        MusicLibraryHeaderBlock(
                            trackCount = allTracks.size,
                            totalMinutes = totalMinutes,
                            flacCount = flacCount,
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            isGridView = isGridView,
                            onToggleGridView = { isGridView = !isGridView },
                            onRefresh = { refreshTrigger++ },
                            isCompactLayout = !isTablet
                        )

                        if (activeUrl.isBlank() && allTracks.isEmpty() && !isLoading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.aaxion_music_logo),
                                        contentDescription = "Aaxion Music",
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(CornerRadiusMedium))
                                    )
                                    Text("No Server Connected", color = TextPrimary, fontSize = 18.sp, fontFamily = ModernSans, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Check your LAN connection or configure a backup HTTPS URL in Settings.",
                                        color = TextSecondary,
                                        fontSize = 13.sp,
                                        fontFamily = ModernSans,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        GlassButton(text = "Retry Scan", icon = Icons.Default.Refresh, isPrimary = true, accentColor = accent, onClick = onRetryDiscovery)
                                        GlassButton(text = "Settings", icon = Icons.Default.Settings, isPrimary = false, accentColor = accent, onClick = onOpenSettings)
                                    }
                                }
                            }
                        } else if (isLoading && allTracks.isEmpty()) {
                            MusicSkeletonGrid(isCompact = !isTablet)
                        } else if (allTracks.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.aaxion_music_logo),
                                        contentDescription = "Empty Library",
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(CornerRadiusMedium))
                                    )
                                    Text("No Music Found", color = TextPrimary, fontSize = 17.sp, fontFamily = ModernSans, fontWeight = FontWeight.Bold)
                                    GlassButton(text = "Sync Library", icon = Icons.Default.Refresh, isPrimary = true, accentColor = accent, onClick = { refreshTrigger++ })
                                }
                            }
                        } else if (selectedFilter == MusicFilterChip.PLAYLISTS) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                MusicFilterChipsRow(
                                    selected = selectedFilter,
                                    allCount = allTracks.size,
                                    offlineCount = offlineRecords.size,
                                    playlistCount = savedPlaylists.size,
                                    onSelect = { selectedFilter = it }
                                )
                                if (savedPlaylists.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            "No saved playlists yet. Long-press any track or save your playing queue.",
                                            color = MusicTextMuted,
                                            fontSize = 13.sp,
                                            fontFamily = ModernSans,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        contentPadding = PaddingValues(bottom = 110.dp)
                                    ) {
                                        items(savedPlaylists, key = { it.id }) { pl ->
                                            val artPath = pl.items.firstOrNull { it.imagePath.isNotBlank() }?.imagePath
                                            val artUrl = if (!artPath.isNullOrBlank() && activeUrl.isNotBlank()) {
                                                MusicUrlBuilder.buildMusicArtworkUrl(activeUrl, artPath, token)
                                            } else null
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(CornerRadiusCardCompact))
                                                    .background(Surface1)
                                                    .border(1.dp, GlassBrushes.specularBorder(), RoundedCornerShape(CornerRadiusCardCompact))
                                                    .clickable { musicHandler.playPlaylist(pl, token, activeUrl) }
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                BoundedSquareThumb(artworkUrl = artUrl, size = 50.dp, cornerRadius = CornerRadiusSmall)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(pl.name, color = TextPrimary, fontSize = 14.sp, fontFamily = ModernSans, fontWeight = FontWeight.Bold)
                                                    Text("${pl.items.size} tracks", color = MusicTextMuted, fontSize = 11.5.sp, fontFamily = JetBrainsMono)
                                                }
                                                Icon(Icons.Rounded.PlayArrow, "Play", tint = accent)
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Delete playlist",
                                                    tint = AaxionDanger.copy(alpha = 0.8f),
                                                    modifier = Modifier.size(20.dp).clickable { playlistRepo.deletePlaylist(pl.id) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (isGridView) {
                            LazyVerticalGrid(
                                columns = if (!isTablet) GridCells.Fixed(2) else GridCells.Adaptive(minSize = 185.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = 110.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        SpotlightAndQuickMixSection(
                                            data = spotlightData,
                                            isCompactLayout = !isTablet,
                                            onActiveSpotlightClick = {
                                                when {
                                                    activeTrackState.track != null -> musicHandler.setExpanded(true)
                                                    savedQueue != null -> musicHandler.resumeSavedQueue(savedQueue!!, token, activeUrl)
                                                    allTracks.isNotEmpty() -> musicHandler.playMusicQueue(allTracks, 0, false, token, activeUrl)
                                                }
                                            },
                                            onRecentlyPlayedClick = {
                                                val session = savedQueue
                                                if (session != null && session.items.isNotEmpty()) {
                                                    musicHandler.resumeSavedQueue(session, token, activeUrl)
                                                } else if (allTracks.isNotEmpty()) {
                                                    musicHandler.playMusicQueue(allTracks, 0, false, token, activeUrl)
                                                }
                                            },
                                            onAmbientMixClick = {
                                                val mix = allTracks.takeLast(12.coerceAtMost(allTracks.size)).shuffled()
                                                if (mix.isNotEmpty()) {
                                                    musicHandler.playMusicQueue(mix, 0, true, token, activeUrl, "Ambient Chill Mix")
                                                }
                                            }
                                        )

                                        MusicFilterChipsRow(
                                            selected = selectedFilter,
                                            allCount = allTracks.size,
                                            offlineCount = offlineRecords.size,
                                            playlistCount = savedPlaylists.size,
                                            onSelect = { selectedFilter = it }
                                        )
                                    }
                                }

                                items(items = filteredTracks, key = { "${it.id}_${it.filePath}" }) { track ->
                                    val isCurrent = activeTrackState.rawPath == track.filePath ||
                                        (activeTrackState.trackId != null && activeTrackState.trackId == track.id)
                                    MusicTrackCard(
                                        track = track,
                                        isCurrentTrack = isCurrent,
                                        isPlaying = isCurrent && activeTrackState.isPlaying,
                                        serverUri = activeUrl,
                                        token = token,
                                        isOfflineCached = track.filePath in offlineRecords,
                                        downloadProgress = downloadingProgress[track.filePath],
                                        onToggleOffline = { offlineCacheManager.toggleOfflineTrack(track, activeUrl, token) },
                                        onClick = {
                                            val startIdx = filteredTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                            musicHandler.playMusicQueue(filteredTracks, startIdx, false, token, activeUrl)
                                        },
                                        onPlayPauseToggle = { musicHandler.togglePlayPause() },
                                        onPlayNextInQueue = { musicHandler.playNextInQueue(track, token, activeUrl) },
                                        onAddToQueue = { musicHandler.addToQueue(track, token, activeUrl) },
                                        onAddToPlaylist = { playlistTargetTrack = track }
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 110.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item {
                                    MusicFilterChipsRow(
                                        selected = selectedFilter,
                                        allCount = allTracks.size,
                                        offlineCount = offlineRecords.size,
                                        playlistCount = savedPlaylists.size,
                                        onSelect = { selectedFilter = it }
                                    )
                                }
                                items(items = filteredTracks, key = { "${it.id}_${it.filePath}" }) { track ->
                                    val isCurrent = activeTrackState.rawPath == track.filePath ||
                                        (activeTrackState.trackId != null && activeTrackState.trackId == track.id)
                                    MusicTrackListRow(
                                        track = track,
                                        isCurrentTrack = isCurrent,
                                        isPlaying = isCurrent && activeTrackState.isPlaying,
                                        serverUri = activeUrl,
                                        token = token,
                                        isOfflineCached = track.filePath in offlineRecords,
                                        downloadProgress = downloadingProgress[track.filePath],
                                        onToggleOffline = { offlineCacheManager.toggleOfflineTrack(track, activeUrl, token) },
                                        onClick = {
                                            val startIdx = filteredTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                            musicHandler.playMusicQueue(filteredTracks, startIdx, false, token, activeUrl)
                                        },
                                        onPlayPauseToggle = { musicHandler.togglePlayPause() },
                                        onPlayNextInQueue = { musicHandler.playNextInQueue(track, token, activeUrl) },
                                        onAddToQueue = { musicHandler.addToQueue(track, token, activeUrl) },
                                        onAddToPlaylist = { playlistTargetTrack = track }
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                        FloatingMusicIsland(serverInfo = serverInfo, token = token)
                    }
                }
            }
        }
    }

    playlistTargetTrack?.let { track ->
        AddToPlaylistPickerDialog(
            track = track,
            playlists = savedPlaylists,
            serverUri = activeUrl,
            token = token,
            onSelectPlaylist = { pl ->
                playlistRepo.addTrackToPlaylist(pl.id, SavedAudioQueueTrack.fromMusicTrack(track))
                playlistTargetTrack = null
            },
            onCreateNewPlaylist = { name ->
                playlistRepo.createPlaylist(name, listOf(SavedAudioQueueTrack.fromMusicTrack(track)))
                playlistTargetTrack = null
            },
            onDismiss = { playlistTargetTrack = null }
        )
    }
}

@Composable
private fun MusicSkeletonGrid(isCompact: Boolean) {
    LazyVerticalGrid(
        columns = if (isCompact) GridCells.Fixed(2) else GridCells.Adaptive(minSize = 185.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(8) {
            val shape = RoundedCornerShape(CornerRadiusCardCompact)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Surface1)
                    .border(1.dp, MusicCardBorder, shape)
            ) {
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.08f).background(Surface2))
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.fillMaxWidth(0.75f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(Surface2))
                    Box(modifier = Modifier.fillMaxWidth(0.45f).height(10.dp).clip(RoundedCornerShape(4.dp)).background(Surface2))
                }
            }
        }
    }
}
