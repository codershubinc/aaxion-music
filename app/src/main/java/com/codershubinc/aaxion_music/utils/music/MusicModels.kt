package com.codershubinc.aaxion_music.utils.music

import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

data class MusicTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Double,
    val releaseYear: Int,
    val filePath: String,
    val ytUri: String,
    val imagePath: String,
    val subsPath: String = "",
    val size: Long,
    val createdAt: String
) {
    val displayTitle: String
        get() = title.ifBlank { filePath.substringAfterLast('/').substringBeforeLast('.') }

    val cleanTitle: String
        get() = cleanMusicTitle(displayTitle)

    val displayArtist: String
        get() = artist.ifBlank { "Unknown Artist" }

    val codecLabel: String
        get() = filePath.substringAfterLast('.', "mp3").trim().uppercase().ifBlank { "AUDIO" }

    val isLosslessFlac: Boolean
        get() = codecLabel == "FLAC"

    val formattedDuration: String
        get() = formatMusicDuration(duration)

    val durationMs: Long
        get() = (duration * 1000.0).toLong().coerceAtLeast(0L)
}

data class MusicPlayerState(
    val currentTrack: MusicTrack? = null,
    val streamUrl: String = "",
    val artworkUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isShuffle: Boolean = false,
    val isLooping: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isExpanded: Boolean = false,
    val isVisible: Boolean = false,
    val isQueueVisible: Boolean = true,
    val errorMessage: String? = null,
    val queueSize: Int = 0,
    val queueIndex: Int = -1,
    val audioSpecLabel: String = ""
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (currentPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

data class MusicQueueEntry(
    val index: Int,
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val codec: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val rawPath: String
)

data class SavedAudioQueueTrack(
    val id: Long,
    val rawPath: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Double,
    val releaseYear: Int,
    val ytUri: String,
    val imagePath: String,
    val subsPath: String = "",
    val size: Long,
    val createdAt: String = ""
) {
    fun toMusicTrack(): MusicTrack = MusicTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        duration = durationSec,
        releaseYear = releaseYear,
        filePath = rawPath,
        ytUri = ytUri,
        imagePath = imagePath,
        subsPath = subsPath,
        size = size,
        createdAt = createdAt
    )

    companion object {
        fun fromMusicTrack(track: MusicTrack): SavedAudioQueueTrack = SavedAudioQueueTrack(
            id = track.id,
            rawPath = track.filePath,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationSec = track.duration,
            releaseYear = track.releaseYear,
            ytUri = track.ytUri,
            imagePath = track.imagePath,
            subsPath = track.subsPath,
            size = track.size,
            createdAt = track.createdAt
        )
    }
}

data class SavedAudioQueueSession(
    val items: List<SavedAudioQueueTrack>,
    val currentIndex: Int,
    val positionMs: Long,
    val durationMs: Long,
    val queueLabel: String,
    val updatedAtMs: Long
)

data class MusicPlaylist(
    val id: String,
    val name: String,
    val createdAtMs: Long,
    val items: List<SavedAudioQueueTrack>
)

data class ParsedEditorialTitle(
    val headline: String,
    val subtitle: String,
    val secondaryLine: String
)

private val BRACKETED_TAG_REGEX = Regex(
    "\\s*[\\[(][^\\])]*(?:official|video|audio|lyric|lyrics|hd|4k|hq|visualizer|mv|remaster|live|feat|ft\\.)[^\\])]*[\\])]",
    RegexOption.IGNORE_CASE
)
private val YOUTUBE_ID_REGEX = Regex("\\s*[\\[(][A-Za-z0-9_-]{8,13}[\\])]")
private val MULTI_SPACE_REGEX = Regex("\\s{2,}")
private val DESCRIPTIVE_PARENS_REGEX = Regex("\\s*[\\[(]([^\\])]+)[\\])]")
private val EDITORIAL_SPLIT_SEPARATORS = listOf(" — ", " – ", " - ")
private val EDITORIAL_NOISE_TAG_REGEX = Regex(
    "^(?:(?=.*[0-9_-])[A-Za-z0-9_-]{8,13}|.*(?:official|video|audio|lyric|lyrics|hd|4k|hq|visualizer|mv)\\b.*)$",
    RegexOption.IGNORE_CASE
)

fun cleanMusicTitle(rawTitle: String): String {
    val trimmed = rawTitle.trim()
    if (trimmed.isEmpty()) return ""
    var cleaned = trimmed
        .replace(YOUTUBE_ID_REGEX, "")
        .replace(BRACKETED_TAG_REGEX, "")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
        .trimEnd('-', '_', '|')
        .trim()
    if (cleaned.isBlank()) cleaned = trimmed
    return cleaned
}

fun formatMusicDuration(durationSeconds: Double): String {
    val totalSeconds = durationSeconds.toLong().coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun parseEditorialMusicTitle(
    rawTitle: String,
    artist: String? = null,
    album: String? = null,
    fallbackSecondary: String = "Aaxion Music Library"
): ParsedEditorialTitle {
    var working = rawTitle.trim()
    val preservedTags = mutableListOf<String>()

    working = DESCRIPTIVE_PARENS_REGEX.replace(working) { match ->
        val inner = match.groupValues[1].trim()
        if (inner.isNotBlank() && !EDITORIAL_NOISE_TAG_REGEX.matches(inner)) {
            preservedTags += inner
        }
        ""
    }.replace(MULTI_SPACE_REGEX, " ").trim()

    var resolvedArtist = artist?.trim().orEmpty()
    if (resolvedArtist.isBlank() || resolvedArtist.equals("Unknown Artist", ignoreCase = true)) {
        for (sep in EDITORIAL_SPLIT_SEPARATORS) {
            val splitIdx = working.indexOf(sep)
            if (splitIdx > 0) {
                val left = working.substring(0, splitIdx).trim()
                val right = working.substring(splitIdx + sep.length).trim()
                if (left.isNotEmpty() && right.isNotEmpty()) {
                    resolvedArtist = left
                    working = right
                }
                break
            }
        }
    }

    val cleanHeadline = cleanMusicTitle(working).ifBlank {
        cleanMusicTitle(rawTitle).ifBlank { "Untitled Track" }
    }

    val subtitleParts = buildList {
        if (resolvedArtist.isNotBlank()) add(resolvedArtist)
        preservedTags.distinctBy { it.lowercase() }.forEach { add(it) }
    }

    val cleanAlbum = album?.trim().orEmpty()
    val secondary = if (cleanAlbum.isNotBlank() && !cleanAlbum.equals(cleanHeadline, ignoreCase = true)) {
        cleanAlbum
    } else {
        fallbackSecondary
    }

    return ParsedEditorialTitle(
        headline = cleanHeadline,
        subtitle = subtitleParts.joinToString(" • ").ifBlank { "Aaxion Audio" },
        secondaryLine = secondary
    )
}

fun formatAudioSpecLabel(
    codec: String,
    sampleRateHz: Int = 0,
    channelCount: Int = 2,
    bitrateKbps: Int = 0
): String {
    val upperCodec = codec.trim().uppercase().ifBlank { "AUDIO" }
    val channelLabel = when (channelCount) {
        1 -> "MONO"
        6 -> "5.1"
        8 -> "7.1"
        else -> "STEREO"
    }
    val rateLabel = when {
        sampleRateHz >= 1000 -> {
            val khz = sampleRateHz / 1000.0
            if (khz % 1.0 == 0.0) "${khz.toInt()}KHZ"
            else String.format(Locale.US, "%.1fKHZ", khz)
        }
        upperCodec == "FLAC" || upperCodec == "WAV" || upperCodec == "ALAC" -> "48KHZ"
        else -> "44.1KHZ"
    }
    val detail = when {
        upperCodec == "FLAC" -> "24-BIT / $rateLabel"
        bitrateKbps > 0 -> "$bitrateKbps KBPS / $rateLabel"
        else -> rateLabel
    }
    return "$upperCodec $detail • $channelLabel"
}

fun buildSymmetricWaveformProfile(seedKey: String, barCount: Int = 52): List<Float> {
    if (barCount <= 0) return emptyList()
    var state = seedKey.hashCode().toLong() and 0xFFFFFFFFL
    if (state == 0L) state = 0x5DEECE66DL
    return List(barCount) { idx ->
        state = (state * 1103515245L + 12345L) and 0x7FFFFFFFL
        val randomUnit = (state % 1000L) / 1000f
        val normPos = idx.toFloat() / (barCount - 1).coerceAtLeast(1)
        val envelope = 0.45f + 0.55f * sin(normPos * PI).toFloat()
        (0.20f + (0.28f + 0.52f * randomUnit) * envelope).coerceIn(0.18f, 1.0f)
    }
}
