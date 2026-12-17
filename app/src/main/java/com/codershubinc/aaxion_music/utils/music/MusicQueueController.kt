package com.codershubinc.aaxion_music.utils.music

import kotlin.math.roundToLong

enum class QueueRemoveOutcome {
    IGNORED,
    QUEUE_UPDATED,
    ACTIVE_TRACK_CHANGED,
    QUEUE_EMPTIED
}

class MusicQueueController {

    private var queue: MutableList<MusicTrack> = mutableListOf()
    private var orderedSeed: List<MusicTrack> = emptyList()

    var currentIndex: Int = -1
        private set

    var isShuffleEnabled: Boolean = false
        private set

    val size: Int
        get() = queue.size

    fun setQueue(
        tracks: List<MusicTrack>,
        startIndex: Int = 0,
        shuffle: Boolean = false
    ): Int {
        if (tracks.isEmpty()) {
            clear()
            return -1
        }
        orderedSeed = tracks.toList()
        isShuffleEnabled = shuffle
        val safeStart = startIndex.coerceIn(0, tracks.lastIndex)

        if (shuffle && tracks.size > 1) {
            val anchor = tracks[safeStart]
            val rest = tracks.filterIndexed { i, _ -> i != safeStart }.shuffled()
            queue = mutableListOf<MusicTrack>().apply {
                add(anchor)
                addAll(rest)
            }
            currentIndex = 0
        } else {
            queue = tracks.toMutableList()
            currentIndex = safeStart
        }
        return currentIndex
    }

    fun getCurrentTrack(): MusicTrack? = queue.getOrNull(currentIndex)

    fun selectIndex(index: Int): MusicTrack? {
        if (index !in queue.indices) return null
        currentIndex = index
        return queue[index]
    }

    fun toggleShuffle(): Boolean {
        if (queue.isEmpty()) return false
        val current = getCurrentTrack()
        val newShuffle = !isShuffleEnabled
        isShuffleEnabled = newShuffle

        if (newShuffle) {
            if (queue.size > 1 && current != null) {
                val remaining = queue.filterIndexed { i, _ -> i != currentIndex }.shuffled()
                queue = mutableListOf<MusicTrack>().apply {
                    add(current)
                    addAll(remaining)
                }
                currentIndex = 0
            }
        } else if (orderedSeed.isNotEmpty()) {
            val restored = orderedSeed.toMutableList()
            val idx = if (current != null) restored.indexOfFirst { it.id == current.id && it.filePath == current.filePath } else 0
            queue = restored
            currentIndex = if (idx >= 0) idx else 0
        }
        return newShuffle
    }

    fun moveItem(fromIndex: Int, toIndex: Int): Boolean {
        if (fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) return false
        val moved = queue.removeAt(fromIndex)
        queue.add(toIndex, moved)

        currentIndex = when {
            currentIndex == fromIndex -> toIndex
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }
        return true
    }

    fun playItemNext(index: Int): Boolean {
        if (index !in queue.indices || queue.size <= 1 || currentIndex < 0) return false
        if (index == currentIndex) return false
        val rawTarget = (currentIndex + 1).coerceIn(0, queue.lastIndex)
        val destinationIndex = if (index < rawTarget) (rawTarget - 1).coerceAtLeast(0) else rawTarget
        if (index == destinationIndex) return false
        return moveItem(index, destinationIndex)
    }

    fun removeItem(index: Int): QueueRemoveOutcome {
        if (index !in queue.indices) return QueueRemoveOutcome.IGNORED
        val removingActive = index == currentIndex
        queue.removeAt(index)

        if (queue.isEmpty()) {
            currentIndex = -1
            return QueueRemoveOutcome.QUEUE_EMPTIED
        }

        if (removingActive) {
            currentIndex = index.coerceAtMost(queue.lastIndex)
            return QueueRemoveOutcome.ACTIVE_TRACK_CHANGED
        }

        if (index < currentIndex) {
            currentIndex -= 1
        }
        return QueueRemoveOutcome.QUEUE_UPDATED
    }

    fun insertNext(track: MusicTrack): Boolean {
        if (queue.isEmpty() || currentIndex < 0) return false
        val existingIdx = queue.indexOfFirst { it.filePath == track.filePath }
        if (existingIdx == currentIndex) return false
        if (existingIdx >= 0) {
            return playItemNext(existingIdx)
        }
        val insertIdx = (currentIndex + 1).coerceIn(0, queue.size)
        queue.add(insertIdx, track)
        orderedSeed = queue.toList()
        return true
    }

    fun append(track: MusicTrack): Boolean {
        if (queue.isEmpty() || currentIndex < 0) return false
        if (queue.any { it.filePath == track.filePath }) return false
        queue.add(track)
        orderedSeed = queue.toList()
        return true
    }

    fun hasNext(isLooping: Boolean): Boolean {
        if (queue.isEmpty()) return false
        return isLooping || currentIndex < queue.lastIndex
    }

    fun hasPrevious(): Boolean = queue.size > 1 && currentIndex > 0

    fun nextTrack(isLooping: Boolean): MusicTrack? {
        if (queue.isEmpty()) return null
        val target = when {
            currentIndex < queue.lastIndex -> currentIndex + 1
            isLooping -> 0
            else -> return null
        }
        currentIndex = target
        return queue[target]
    }

    fun previousTrack(): MusicTrack? {
        if (queue.isEmpty()) return null
        val target = if (currentIndex > 0) currentIndex - 1 else queue.lastIndex
        currentIndex = target
        return queue[target]
    }

    fun snapshotEntries(baseUrl: String, token: String): List<MusicQueueEntry> {
        return queue.mapIndexed { idx, track ->
            val artUrl = if (baseUrl.isNotBlank() && track.imagePath.isNotBlank()) {
                MusicUrlBuilder.buildMusicArtworkUrl(baseUrl, track.imagePath, token)
            } else null
            MusicQueueEntry(
                index = idx,
                id = track.id,
                title = track.cleanTitle,
                artist = track.displayArtist,
                album = track.album,
                codec = track.codecLabel,
                durationMs = (track.duration * 1000.0).roundToLong().coerceAtLeast(0L),
                artworkUrl = artUrl,
                rawPath = track.filePath
            )
        }
    }

    fun snapshotTracks(): List<MusicTrack> = queue.toList()

    fun updateTrackSubsPath(trackId: Long, subsPath: String): Boolean {
        if (subsPath.isBlank()) return false
        var changed = false
        for (i in queue.indices) {
            if (queue[i].id == trackId && queue[i].subsPath != subsPath) {
                queue[i] = queue[i].copy(subsPath = subsPath)
                changed = true
            }
        }
        if (orderedSeed.isNotEmpty()) {
            orderedSeed = orderedSeed.map {
                if (it.id == trackId && it.subsPath != subsPath) it.copy(subsPath = subsPath) else it
            }
        }
        return changed
    }

    fun clear() {
        queue.clear()
        orderedSeed = emptyList()
        currentIndex = -1
        isShuffleEnabled = false
    }
}
