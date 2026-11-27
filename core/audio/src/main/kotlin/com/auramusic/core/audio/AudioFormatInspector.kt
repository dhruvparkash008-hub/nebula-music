package com.auramusic.core.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.auramusic.core.model.Track
import com.auramusic.core.network.ResolvedStream

data class VerifiedAudioFormat(
    val codec: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val bitrateKbps: Int,
    val isLossless: Boolean
)

/**
 * Inspects Media3 [Tracks] to extract the real selected audio stream [Format]
 * and combines it with [ResolvedStream] / [Track] fallbacks when container
 * headers omit fields such as bitrate or sample rate.
 */
@OptIn(UnstableApi::class)
object AudioFormatInspector {

    val LOSSLESS_CODECS: Set<String> = setOf("FLAC", "ALAC", "WAV", "PCM")

    fun inspect(
        tracks: Tracks,
        track: Track?,
        resolvedStream: ResolvedStream?
    ): VerifiedAudioFormat? {
        val format = findSelectedAudioFormat(tracks) ?: return null
        return inspectFormat(format, track, resolvedStream)
    }

    fun inspectFormat(
        format: Format,
        track: Track?,
        resolvedStream: ResolvedStream?
    ): VerifiedAudioFormat {
        val codec = deriveCodecName(format, resolvedStream, track)
        val sampleRateHz = when {
            format.sampleRate != Format.NO_VALUE && format.sampleRate > 0 -> format.sampleRate
            resolvedStream != null && resolvedStream.sampleRateHz > 0 -> resolvedStream.sampleRateHz
            track != null && track.sampleRateHz > 0 -> track.sampleRateHz
            else -> 48000
        }
        val bitrateKbps = when {
            format.bitrate != Format.NO_VALUE && format.bitrate > 0 -> (format.bitrate / 1000).coerceAtLeast(1)
            resolvedStream != null && resolvedStream.bitrateKbps > 0 -> resolvedStream.bitrateKbps
            track != null && track.bitrateKbps > 0 -> track.bitrateKbps
            else -> 0
        }
        val bitDepth = deriveBitDepth(format, codec, resolvedStream)
        val isLossless = codec in LOSSLESS_CODECS

        return VerifiedAudioFormat(
            codec = codec,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            bitrateKbps = bitrateKbps,
            isLossless = isLossless
        )
    }

    fun findSelectedAudioFormat(tracks: Tracks): Format? {
        for (group in tracks.groups) {
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (i in 0 until group.length) {
                    if (group.isTrackSelected(i)) {
                        return group.mediaTrackGroup.getFormat(i)
                    }
                }
            }
        }
        return null
    }

    internal fun deriveCodecName(
        format: Format,
        resolvedStream: ResolvedStream?,
        track: Track?
    ): String {
        val mime = format.sampleMimeType?.lowercase().orEmpty()
        val codecs = format.codecs?.lowercase().orEmpty()

        return when {
            mime == MimeTypes.AUDIO_FLAC || codecs.contains("flac") -> "FLAC"
            mime == MimeTypes.AUDIO_ALAC || codecs.contains("alac") -> "ALAC"
            mime == MimeTypes.AUDIO_OPUS || codecs.contains("opus") -> "OPUS"
            mime == MimeTypes.AUDIO_AAC || mime.contains("aac") || codecs.contains("mp4a") -> "AAC"
            mime == MimeTypes.AUDIO_MPEG || codecs.contains("mp3") -> "MP3"
            mime == MimeTypes.AUDIO_RAW -> "PCM"
            mime == "audio/wav" || mime == "audio/x-wav" -> "WAV"
            mime == MimeTypes.AUDIO_VORBIS || codecs.contains("vorbis") -> "VORBIS"
            codecs.isNotBlank() -> codecs.uppercase()
            !resolvedStream?.codec.isNullOrBlank() -> resolvedStream!!.codec.uppercase()
            !track?.formatLabel.isNullOrBlank() -> track!!.formatLabel.uppercase()
            else -> "UNKNOWN"
        }
    }

    internal fun deriveBitDepth(
        format: Format,
        codec: String,
        resolvedStream: ResolvedStream?
    ): Int {
        return when (format.pcmEncoding) {
            C.ENCODING_PCM_24BIT -> 24
            C.ENCODING_PCM_32BIT -> 32
            C.ENCODING_PCM_FLOAT -> 24
            C.ENCODING_PCM_16BIT -> 16
            C.ENCODING_PCM_8BIT -> 8
            else -> when {
                resolvedStream != null && resolvedStream.bitDepth > 0 -> resolvedStream.bitDepth
                codec == "FLAC" || codec == "ALAC" -> 24
                else -> 16
            }
        }
    }
}
