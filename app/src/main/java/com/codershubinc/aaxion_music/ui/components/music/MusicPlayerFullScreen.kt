package com.codershubinc.aaxion_music.ui.components.music

import androidx.compose.runtime.Composable
import com.codershubinc.aaxion_music.ui.components.music.immersive.ImmersiveAudioScreen
import com.codershubinc.aaxion_music.utils.AaxionServiceInfo
import com.codershubinc.aaxion_music.utils.music.LocalMusicController

@Composable
fun FullScreenPlayer(
    serverInfo: AaxionServiceInfo?,
    token: String?,
    onClose: () -> Unit
) {
    val manager = LocalMusicController.current
    ImmersiveAudioScreen(
        manager = manager,
        initialQueueVisible = manager.state.value.isQueueVisible,
        onCollapse = onClose
    )
}
