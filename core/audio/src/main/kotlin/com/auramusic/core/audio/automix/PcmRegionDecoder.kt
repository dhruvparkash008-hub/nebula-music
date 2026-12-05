package com.auramusic.core.audio.automix

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.min

data class DecodedPcmWindow(
    val samples: FloatArray,
    val sampleRateHz: Int,
    val durationMs: Long
)

/**
 * Decodes a local or cached audio URI into mono 11,025 Hz Float PCM for offline DSP analysis.
 * Never touches the real-time ExoPlayer audio thread.
 */
object PcmRegionDecoder {
    const val ANALYSIS_SAMPLE_RATE = 11025

    suspend fun decodeMonoForAnalysis(
        context: Context,
        uriString: String,
        maxSeconds: Float = 90f
    ): DecodedPcmWindow? = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) {
                extractor.setDataSource(uriString)
            } else {
                extractor.setDataSource(context, uri, null)
            }

            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return@withContext null

            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext null
            val srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else {
                0L
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val targetCount = (maxSeconds * ANALYSIS_SAMPLE_RATE).toInt().coerceAtLeast(ANALYSIS_SAMPLE_RATE)
            val outBuffer = FloatArray(targetCount)
            var outIdx = 0

            val decimation = (srcSampleRate.toFloat() / ANALYSIS_SAMPLE_RATE.toFloat()).coerceAtLeast(1f)
            var sampleAccum = 0.0
            var sampleCursor = 0f

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone && outIdx < targetCount) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx) ?: continue
                        val read = extractor.readSampleData(buf, 0)
                        if (read < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outBufIdx = codec.dequeueOutputBuffer(info, 5_000L)
                if (outBufIdx >= 0) {
                    val buf = codec.getOutputBuffer(outBufIdx)
                    if (buf != null && info.size > 0) {
                        buf.order(ByteOrder.LITTLE_ENDIAN)
                        val shortBuf = buf.asShortBuffer()
                        val totalShorts = info.size / 2
                        var i = 0
                        while (i + channels <= totalShorts && outIdx < targetCount) {
                            var mono = 0f
                            for (c in 0 until channels) {
                                mono += shortBuf.get(i + c) / 32768f
                            }
                            mono /= channels.toFloat()
                            sampleAccum += mono
                            sampleCursor += 1f
                            if (sampleCursor >= decimation) {
                                outBuffer[outIdx++] = (sampleAccum / sampleCursor).toFloat()
                                sampleAccum = 0.0
                                sampleCursor -= decimation
                            }
                            i += channels
                        }
                    }
                    codec.releaseOutputBuffer(outBufIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }

            if (outIdx < ANALYSIS_SAMPLE_RATE / 2) return@withContext null
            DecodedPcmWindow(
                samples = outBuffer.copyOf(min(outIdx, targetCount)),
                sampleRateHz = ANALYSIS_SAMPLE_RATE,
                durationMs = (durationUs / 1000L).coerceAtLeast((outIdx * 1000L) / ANALYSIS_SAMPLE_RATE)
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
