package com.auramusic.core.network

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scans [MediaStore.Audio.Media.EXTERNAL_CONTENT_URI] for local audio files,
 * prioritizing lossless & hi-res formats (FLAC, WAV, ALAC) and extracting
 * metadata, bitrate/sample-rate, and album artwork URIs.
 */
@Singleton
class LocalMusicScanner @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private val ALBUM_ART_BASE_URI: Uri = Uri.parse("content://media/external/audio/albumart")
        private val SUPPORTED_EXTENSIONS = listOf("flac", "wav", "alac", "m4a", "mp3", "opus", "ogg", "aac")
        private val LOSSLESS_EXTENSIONS = setOf("flac", "wav", "alac")
    }

    suspend fun scanLocalMusic(): List<Track> = withContext(Dispatchers.IO) {
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 5000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        val tracks = mutableListOf<Track>()

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val mediaId = cursor.getLong(idCol)
                val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol).orEmpty() else ""
                val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                val ext = displayName.substringAfterLast('.', "").lowercase()

                if (ext.isNotEmpty() && ext !in SUPPORTED_EXTENSIONS && !mimeType.startsWith("audio/")) {
                    continue
                }

                val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                    ?: displayName.substringBeforeLast('.').ifBlank { "Unknown Title" }
                val artist = cursor.getString(artistCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: "Unknown Artist"
                val album = cursor.getString(albumCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    .orEmpty()
                val albumId = cursor.getLong(albumIdCol)
                val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    mediaId
                )
                val artworkUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(ALBUM_ART_BASE_URI, albumId).toString()
                } else {
                    null
                }

                val formatLabel = resolveFormatLabel(ext, mimeType)
                val isLossless = ext in LOSSLESS_EXTENSIONS || formatLabel in setOf("FLAC", "WAV", "ALAC")

                var bitrateKbps = if (bitrateCol >= 0) {
                    (cursor.getInt(bitrateCol) / 1000).coerceAtLeast(0)
                } else {
                    0
                }
                var sampleRateHz = if (isLossless) 44100 else 48000
                var bitDepth = 16

                if (isLossless || bitrateKbps == 0) {
                    val audioProps = probeAudioProperties(contentUri)
                    if (audioProps.bitrateKbps > 0 && bitrateKbps == 0) {
                        bitrateKbps = audioProps.bitrateKbps
                    }
                    if (audioProps.sampleRateHz > 0) {
                        sampleRateHz = audioProps.sampleRateHz
                    }
                    if (audioProps.bitDepth > 0) {
                        bitDepth = audioProps.bitDepth
                    }
                }

                if (bitrateKbps == 0) {
                    bitrateKbps = if (isLossless) 1411 else 256
                }

                tracks.add(
                    Track(
                        id = "local_$mediaId",
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = albumId.takeIf { it > 0L }?.toString(),
                        durationMs = durationMs,
                        artworkUrl = artworkUri,
                        sourceType = AudioSourceType.LOCAL_FLAC,
                        localUri = contentUri.toString(),
                        formatLabel = formatLabel,
                        sampleRateHz = sampleRateHz,
                        bitDepth = bitDepth,
                        bitrateKbps = bitrateKbps,
                        isDownloaded = true
                    )
                )
            }
        }

        // Prioritize lossless formats first, then alphabetical by title
        tracks.sortedWith(
            compareBy<Track> { formatPriority(it.formatLabel) }
                .thenBy { it.title.lowercase() }
        )
    }

    private data class ProbedAudioProps(
        val bitrateKbps: Int = 0,
        val sampleRateHz: Int = 0,
        val bitDepth: Int = 0
    )

    private fun probeAudioProperties(uri: Uri): ProbedAudioProps {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0
            val sampleRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull() ?: 0
            } else {
                0
            }
            val bitsPerSample = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                    ?.toIntOrNull() ?: 0
            } else {
                0
            }
            ProbedAudioProps(
                bitrateKbps = bitrateBps / 1000,
                sampleRateHz = sampleRate,
                bitDepth = bitsPerSample
            )
        } catch (_: Throwable) {
            ProbedAudioProps()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun resolveFormatLabel(ext: String, mimeType: String): String = when {
        ext == "flac" || mimeType.contains("flac", ignoreCase = true) -> "FLAC"
        ext == "wav" || mimeType.contains("wav", ignoreCase = true) -> "WAV"
        ext == "alac" -> "ALAC"
        ext == "opus" || mimeType.contains("opus", ignoreCase = true) -> "OPUS"
        ext == "m4a" || ext == "aac" || mimeType.contains("mp4", ignoreCase = true) -> "M4A"
        ext == "ogg" -> "OGG"
        ext == "mp3" || mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
        else -> ext.uppercase().ifBlank { "AUDIO" }
    }

    private fun formatPriority(formatLabel: String): Int = when (formatLabel.uppercase()) {
        "FLAC" -> 0
        "WAV" -> 1
        "ALAC" -> 2
        "M4A" -> 3
        "OPUS" -> 4
        "MP3" -> 5
        else -> 6
    }
}
