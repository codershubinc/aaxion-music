package com.codershubinc.aaxion_music

import com.codershubinc.aaxion_music.utils.AudioOutputCandidate
import com.codershubinc.aaxion_music.utils.AudioOutputFormFactor
import com.codershubinc.aaxion_music.utils.AudioOutputKind
import com.codershubinc.aaxion_music.utils.MdnsRouteParser
import com.codershubinc.aaxion_music.utils.music.MusicArtworkCache
import com.codershubinc.aaxion_music.utils.music.MusicPlayerState
import com.codershubinc.aaxion_music.utils.music.MusicQueueController
import com.codershubinc.aaxion_music.utils.music.MusicSubtitleParser
import com.codershubinc.aaxion_music.utils.music.MusicTrack
import com.codershubinc.aaxion_music.utils.music.MusicUrlBuilder
import com.codershubinc.aaxion_music.utils.music.QueueRemoveOutcome
import com.codershubinc.aaxion_music.utils.music.cleanMusicTitle
import com.codershubinc.aaxion_music.utils.music.computeMusicCacheBytes
import com.codershubinc.aaxion_music.utils.music.parseEditorialMusicTitle
import com.codershubinc.aaxion_music.utils.resolveActiveAudioOutputFromCandidates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AaxionMusicTest {

    private fun sampleTrack(id: Long, ext: String = "flac"): MusicTrack = MusicTrack(
        id = id,
        title = "Track $id (Official Audio) [PFUF5mygi1s]",
        artist = "Artist $id",
        album = "Album $id",
        duration = 215.0,
        releaseYear = 2025,
        filePath = "/home/swap/.aaxion/music/track_$id.$ext",
        ytUri = "https://www.youtube.com/watch?v=PFUF5mygi1s",
        imagePath = "/home/swap/.aaxion/music/track_$id.png",
        subsPath = "",
        size = 4_000_000L,
        createdAt = "2026-12-18T00:00:00Z"
    )

    @Test
    fun mdnsRoutesExcludeDockerAndLoopbackAndRankEthernetFirst() {
        val raw = "lo|127.0.0.1|-2|local,docker0|172.17.0.1|-1|docker,wlp4s0|192.168.1.109|2|wifi:5ghz,eno1|192.168.1.150|0|ethernet"
        val routes = MdnsRouteParser.parseRoutesTxt(raw)
        assertEquals(2, routes.size)
        assertEquals("eno1", routes[0].interfaceName)
        assertEquals(0, routes[0].priority)
        assertEquals("wlp4s0", routes[1].interfaceName)
        assertEquals(2, routes[1].priority)
    }

    @Test
    fun canonicalArtworkIdentifierMatchesAcrossLanAndTunnelAndCountsMusicBytes() {
        val rawPath = "/home/swap/.aaxion/music/PFUF5mygi1s.png"
        val lanUrl = MusicUrlBuilder.buildMusicArtworkUrl("http://192.168.1.150:8080", rawPath, "tkn_old")
        val tunnelUrl = MusicUrlBuilder.buildMusicArtworkUrl("https://tunnel.aaxion.app", rawPath, "tkn_new")

        assertEquals("path:$rawPath", MusicArtworkCache.canonicalIdentifier(rawPath))
        assertEquals("path:$rawPath", MusicArtworkCache.canonicalIdentifier(lanUrl))
        assertEquals("path:$rawPath", MusicArtworkCache.canonicalIdentifier(tunnelUrl))
        assertEquals(MusicArtworkCache.diskCacheKey(lanUrl), MusicArtworkCache.diskCacheKey(tunnelUrl))
        assertEquals(MusicArtworkCache.fileNameFor(lanUrl), MusicArtworkCache.fileNameFor(tunnelUrl))

        val tempDir = Files.createTempDirectory("aaxion_music_test_cache").toFile()
        try {
            val artDir = File(tempDir, MusicArtworkCache.ARTWORK_SUBDIR).apply { mkdirs() }
            File(tempDir, "track_1.flac").writeBytes(ByteArray(1200))
            File(artDir, MusicArtworkCache.fileNameFor(lanUrl)).writeBytes(ByteArray(800))
            File(artDir, "tmp_partial.img.tmp").writeBytes(ByteArray(5000))
            assertEquals(2000L, computeMusicCacheBytes(tempDir))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun titleCleaningAndEditorialParsingStripNoise() {
        assertEquals("Sample Track", cleanMusicTitle("Sample Track (Official Video) [dQw4w9WgXcQ]"))
        val editorial = parseEditorialMusicTitle("Lana Del Rey — Blue Jeans (Acoustic) [Official Audio]")
        assertEquals("Blue Jeans", editorial.headline)
        assertEquals("Lana Del Rey • Acoustic", editorial.subtitle)
    }

    @Test
    fun queueControllerSupportsPlayNextMoveRemoveAndStateQueueFlag() {
        val controller = MusicQueueController()
        val tracks = listOf(sampleTrack(1), sampleTrack(2), sampleTrack(3))
        controller.setQueue(tracks, startIndex = 0)
        assertEquals(1L, controller.getCurrentTrack()?.id)

        assertTrue(controller.playItemNext(2))
        assertEquals(listOf(1L, 3L, 2L), controller.snapshotTracks().map { it.id })

        assertEquals(QueueRemoveOutcome.QUEUE_UPDATED, controller.removeItem(2))
        assertEquals(listOf(1L, 3L), controller.snapshotTracks().map { it.id })

        val hiddenQueueState = MusicPlayerState(isQueueVisible = false)
        assertFalse(hiddenQueueState.isQueueVisible)
    }

    @Test
    fun subtitleParserParsesVttAndComputesThreeLineWindow() {
        val vtt = """
            WEBVTT

            00:00:01.000 --> 00:00:03.000
            Line one

            00:00:03.200 --> 00:00:06.000
            Line two

            00:00:06.200 --> 00:00:09.000
            Line three
        """.trimIndent()

        val cues = MusicSubtitleParser.parse(vtt, "vtt")
        assertEquals(3, cues.size)
        val win = MusicSubtitleParser.computeLyricsWindow(cues, 4000L)
        assertEquals("Line one", win.previousCue?.text)
        assertEquals("Line two", win.currentCue?.text)
        assertEquals("Line three", win.nextCue?.text)
        assertNull(MusicSubtitleParser.computeLyricsWindow(cues, 15000L).currentCue)
    }

    @Test
    fun audioOutputResolvesBluetoothEarbudsWithBattery() {
        val out = resolveActiveAudioOutputFromCandidates(
            candidates = listOf(
                AudioOutputCandidate(type = 2, productName = "Phone"),
                AudioOutputCandidate(type = 8, productName = "Galaxy Buds FE", address = "11:22:33:44:55:66")
            ),
            batteryLookup = { addr, _ -> if (addr == "11:22:33:44:55:66") 90 else null }
        )
        assertEquals(AudioOutputKind.BLUETOOTH, out.kind)
        assertEquals(AudioOutputFormFactor.EARBUDS, out.formFactor)
        assertEquals(90, out.batteryPercent)
    }
}
