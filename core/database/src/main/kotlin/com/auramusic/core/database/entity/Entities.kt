package com.auramusic.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.Track

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: String?,
    val durationMs: Long,
    val artworkUrl: String?,
    val sourceType: String,
    val localUri: String?,
    val videoId: String?,
    val spotifyId: String?,
    val formatLabel: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val bitrateKbps: Int,
    val isLiked: Boolean,
    val isDownloaded: Boolean,
    val downloadedFilePath: String? = null,
    val lastPlayedAt: Long = 0L
) {
    fun toModel(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        artworkUrl = artworkUrl,
        sourceType = runCatching { AudioSourceType.valueOf(sourceType) }.getOrDefault(AudioSourceType.YOUTUBE_MUSIC),
        localUri = downloadedFilePath ?: localUri,
        videoId = videoId,
        spotifyId = spotifyId,
        formatLabel = formatLabel,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        bitrateKbps = bitrateKbps,
        isLiked = isLiked,
        isDownloaded = isDownloaded
    )

    companion object {
        fun fromModel(track: Track, downloadedFilePath: String? = null, lastPlayedAt: Long = 0L): TrackEntity =
            TrackEntity(
                id = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                albumId = track.albumId,
                durationMs = track.durationMs,
                artworkUrl = track.artworkUrl,
                sourceType = track.sourceType.name,
                localUri = track.localUri,
                videoId = track.videoId,
                spotifyId = track.spotifyId,
                formatLabel = track.formatLabel,
                sampleRateHz = track.sampleRateHz,
                bitDepth = track.bitDepth,
                bitrateKbps = track.bitrateKbps,
                isLiked = track.isLiked,
                isDownloaded = track.isDownloaded,
                downloadedFilePath = downloadedFilePath,
                lastPlayedAt = lastPlayedAt
            )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val artworkUrl: String?,
    val source: String,
    val trackCount: Int,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "trackId"])
data class PlaylistTrackCrossRef(
    val playlistId: String,
    val trackId: String,
    val position: Int
)

@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val trackId: String,
    val provider: String,
    val isSynced: Boolean,
    val isWordSynced: Boolean,
    val serializedLinesJson: String,
    val cachedAt: Long = System.currentTimeMillis()
)
