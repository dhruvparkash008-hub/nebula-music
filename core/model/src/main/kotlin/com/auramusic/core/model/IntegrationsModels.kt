package com.auramusic.core.model

import kotlinx.serialization.Serializable

@Serializable
data class IntegrationsConfig(
    val discordRpcEnabled: Boolean = false,
    val discordToken: String = "",
    val lastFmEnabled: Boolean = false,
    val lastFmSessionKey: String = "",
    val listenBrainzEnabled: Boolean = false,
    val listenBrainzToken: String = "",
    val navidromeUrl: String = "",
    val navidromeUser: String = "",
    val navidromePassword: String = "",
    val jellyfinUrl: String = "",
    val jellyfinApiKey: String = "",
    val echoBrainEnabled: Boolean = true,
    val pauseOnMute: Boolean = true,
    val resumeOnBluetooth: Boolean = true,
    val hideVideoSongs: Boolean = false,
    val hideShorts: Boolean = true
)

@Serializable
data class ListeningStats(
    val totalTracksPlayed: Int = 0,
    val totalMinutesListened: Long = 0L,
    val topArtist: String = "—",
    val topTrackTitle: String = "—"
)

enum class SleepTimerOption(val label: String, val minutes: Int) {
    OFF("Off", 0),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    MIN_60("60 min", 60),
    END_OF_TRACK("End of track", -1)
}
