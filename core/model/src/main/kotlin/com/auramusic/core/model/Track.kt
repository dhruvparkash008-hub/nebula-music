package com.auramusic.core.model

import kotlinx.serialization.Serializable

enum class AudioSourceType {
    YOUTUBE_MUSIC,
    LOCAL_FLAC,
    LOSSLESS_PROVIDER,
    SPOTIFY_MATCHED
}

enum class AudioQuality(val label: String, val badge: String, val targetBitrateKbps: Int) {
    LOW("Data Saver", "AAC 96", 96),
    HIGH("High", "OPUS 160", 160),
    VERY_HIGH("Very High", "AAC 256", 256),
    LOSSLESS("Lossless / FLAC", "FLAC", 1411),
    HI_RES_LOSSLESS("Hi-Res Lossless", "24-BIT", 9216)
}

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val albumId: String? = null,
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val sourceType: AudioSourceType = AudioSourceType.YOUTUBE_MUSIC,
    val localUri: String? = null,
    val videoId: String? = null,
    val spotifyId: String? = null,
    val formatLabel: String = "OPUS",
    val sampleRateHz: Int = 48000,
    val bitDepth: Int = 16,
    val bitrateKbps: Int = 160,
    val isLiked: Boolean = false,
    val isDownloaded: Boolean = false
)

@Serializable
data class Playlist(
    val id: String,
    val title: String,
    val description: String = "",
    val artworkUrl: String? = null,
    val source: AudioSourceType = AudioSourceType.YOUTUBE_MUSIC,
    val trackCount: Int = 0,
    val tracks: List<Track> = emptyList()
)

@Serializable
data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val year: String = "",
    val artworkUrl: String? = null,
    val tracks: List<Track> = emptyList()
)

@Serializable
data class Artist(
    val id: String,
    val name: String,
    val artworkUrl: String? = null,
    val subscriberCount: String = ""
)
