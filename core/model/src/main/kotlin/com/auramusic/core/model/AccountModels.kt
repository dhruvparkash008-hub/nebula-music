package com.auramusic.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ConnectedAccountsState(
    val youtubeMusicConnected: Boolean = false,
    val youtubeMusicAccountName: String? = null,
    val youtubeMusicAccountPhotoUrl: String? = null,
    val youtubeMusicCookiePresent: Boolean = false,
    val spotifyConnected: Boolean = false,
    val spotifyDisplayName: String? = null,
    val spotifyAccessToken: String? = null
)

@Serializable
data class DownloadProgress(
    val trackId: String,
    val title: String,
    val progress: Float,
    val status: DownloadStatus
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED
}
