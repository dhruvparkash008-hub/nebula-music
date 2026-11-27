package com.auramusic.core.model

import kotlinx.serialization.Serializable

@Serializable
data class LyricWord(
    val text: String,
    val startTimeMs: Long,
    val endTimeMs: Long
)

@Serializable
data class LyricLine(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val isInstrumental: Boolean = false
)

@Serializable
data class LyricsResult(
    val trackId: String,
    val provider: String,
    val isSynced: Boolean,
    val isWordSynced: Boolean,
    val lines: List<LyricLine>
)
