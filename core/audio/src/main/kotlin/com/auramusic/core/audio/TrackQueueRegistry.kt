package com.auramusic.core.audio

import com.auramusic.core.model.Track
import com.auramusic.core.network.ResolvedStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared in-memory registry of queued [Track] metadata so [AuraPlaybackService]
 * can resolve `auramusic://track/<id>` URIs via [StreamResolver] without
 * serializing full track objects into MediaItem extras.
 */
@Singleton
class TrackQueueRegistry @Inject constructor() {
    private val tracksById = ConcurrentHashMap<String, Track>()
    private val resolvedStreamsById = ConcurrentHashMap<String, ResolvedStream>()

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    val queue: StateFlow<List<Track>> = _queue.asStateFlow()

    fun setQueue(tracks: List<Track>) {
        tracks.forEach { tracksById[it.id] = it }
        _queue.value = tracks
    }

    fun appendToQueue(track: Track) {
        tracksById[track.id] = track
        _queue.value = _queue.value + track
    }

    fun insertInQueue(index: Int, track: Track) {
        tracksById[track.id] = track
        val current = _queue.value.toMutableList()
        val safeIndex = index.coerceIn(0, current.size)
        current.add(safeIndex, track)
        _queue.value = current
    }

    fun getTrack(id: String): Track? = tracksById[id]

    fun setResolvedStream(trackId: String, stream: ResolvedStream) {
        resolvedStreamsById[trackId] = stream
    }

    fun getResolvedStream(trackId: String): ResolvedStream? = resolvedStreamsById[trackId]

    fun getUpcomingTracks(currentIndex: Int, count: Int): List<Track> {
        if (count <= 0) return emptyList()
        val currentQueue = _queue.value
        if (currentIndex < 0 || currentIndex + 1 >= currentQueue.size) return emptyList()
        return currentQueue.subList(
            fromIndex = currentIndex + 1,
            toIndex = (currentIndex + 1 + count).coerceAtMost(currentQueue.size)
        )
    }
}
