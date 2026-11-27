package com.auramusic.core.audio

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.Track
import com.auramusic.core.network.ResolvedStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFormatInspectorTest {

    @Test
    fun `inspects selected FLAC 24-bit 96kHz track from Media3 Tracks`() {
        val flacFormat = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_FLAC)
            .setSampleRate(96000)
            .setAverageBitrate(2_800_000)
            .setPcmEncoding(C.ENCODING_PCM_24BIT)
            .build()

        val tracks = singleAudioGroupTracks(flacFormat, selected = true)
        val result = AudioFormatInspector.inspect(tracks, track = null, resolvedStream = null)

        assertEquals(
            VerifiedAudioFormat(
                codec = "FLAC",
                sampleRateHz = 96000,
                bitDepth = 24,
                bitrateKbps = 2800,
                isLossless = true
            ),
            result
        )
    }

    @Test
    fun `inspects OPUS stream and falls back to ResolvedStream for missing bitrate and sampleRate`() {
        val opusFormat = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_OPUS)
            .setCodecs("opus")
            .build()

        val resolved = ResolvedStream(
            uri = "https://example.com/audio.webm",
            mimeType = "audio/webm",
            codec = "OPUS",
            bitrateKbps = 160,
            sampleRateHz = 48000,
            bitDepth = 16,
            isLossless = false
        )

        val tracks = singleAudioGroupTracks(opusFormat, selected = true)
        val result = AudioFormatInspector.inspect(tracks, track = null, resolvedStream = resolved)

        assertEquals("OPUS", result?.codec)
        assertEquals(48000, result?.sampleRateHz)
        assertEquals(160, result?.bitrateKbps)
        assertEquals(16, result?.bitDepth)
        assertFalse(result!!.isLossless)
    }

    @Test
    fun `maps mp4a codecs and audio_mp4a-latm to AAC and marks lossy`() {
        val aacFormat = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_AAC)
            .setCodecs("mp4a.40.2")
            .setSampleRate(44100)
            .setAverageBitrate(256_000)
            .build()

        val track = Track(
            id = "t1",
            title = "Test",
            artist = "Artist",
            sourceType = AudioSourceType.LOSSLESS_PROVIDER
        )

        val tracks = singleAudioGroupTracks(aacFormat, selected = true)
        val result = AudioFormatInspector.inspect(tracks, track = track, resolvedStream = null)

        assertEquals("AAC", result?.codec)
        assertEquals(44100, result?.sampleRateHz)
        assertEquals(256, result?.bitrateKbps)
        assertEquals(16, result?.bitDepth)
        assertFalse(result!!.isLossless)
    }

    @Test
    fun `maps ALAC and PCM encodings accurately`() {
        val alacFormat = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_ALAC)
            .setSampleRate(44100)
            .build()
        val alacResult = AudioFormatInspector.inspectFormat(alacFormat, null, null)
        assertEquals("ALAC", alacResult.codec)
        assertEquals(24, alacResult.bitDepth)
        assertTrue(alacResult.isLossless)

        val pcmFloatFormat = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_RAW)
            .setPcmEncoding(C.ENCODING_PCM_FLOAT)
            .setSampleRate(192000)
            .build()
        val pcmResult = AudioFormatInspector.inspectFormat(pcmFloatFormat, null, null)
        assertEquals("PCM", pcmResult.codec)
        assertEquals(24, pcmResult.bitDepth)
        assertTrue(pcmResult.isLossless)
    }

    @Test
    fun `returns null when no audio track is selected`() {
        val mp3Format = Format.Builder()
            .setSampleMimeType(MimeTypes.AUDIO_MPEG)
            .build()
        val tracks = singleAudioGroupTracks(mp3Format, selected = false)

        assertNull(AudioFormatInspector.inspect(tracks, null, null))
    }

    @Test
    fun `TrackQueueRegistry stores and retrieves ResolvedStream per track id`() {
        val registry = TrackQueueRegistry()
        val resolved = ResolvedStream(
            uri = "https://example.com/stream.flac",
            mimeType = "audio/flac",
            codec = "FLAC",
            bitrateKbps = 1411,
            sampleRateHz = 44100,
            bitDepth = 16,
            isLossless = true
        )

        registry.setResolvedStream("track-42", resolved)
        assertEquals(resolved, registry.getResolvedStream("track-42"))
        assertNull(registry.getResolvedStream("missing"))
    }

    private fun singleAudioGroupTracks(format: Format, selected: Boolean): Tracks {
        val group = TrackGroup(format)
        val trackGroup = Tracks.Group(
            group,
            false,
            intArrayOf(C.FORMAT_HANDLED),
            booleanArrayOf(selected)
        )
        return Tracks(listOf(trackGroup))
    }
}
