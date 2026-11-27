package com.auramusic.core.audio

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import java.io.IOException

/**
 * Media3 [DataSource.Factory] that splits large or unbounded `googlevideo.com` HTTP reads
 * into bounded `Range` requests ([chunkSize] = 2 MB by default) to bypass server-side
 * throttling on open-ended streams.
 */
@OptIn(UnstableApi::class)
class ChunkedDataSourceFactory(
    private val upstreamFactory: DataSource.Factory,
    private val chunkSize: Long = DEFAULT_CHUNK_SIZE_BYTES
) : DataSource.Factory {

    override fun createDataSource(): DataSource {
        return ChunkedDataSource(
            upstream = upstreamFactory.createDataSource(),
            chunkSize = chunkSize
        )
    }

    companion object {
        const val DEFAULT_CHUNK_SIZE_BYTES: Long = 2L * 1024L * 1024L
    }
}

@OptIn(UnstableApi::class)
private class ChunkedDataSource(
    private val upstream: DataSource,
    private val chunkSize: Long
) : DataSource {

    private var originalDataSpec: DataSpec? = null
    private var isChunkingActive: Boolean = false
    private var isUpstreamOpen: Boolean = false

    private var currentPosition: Long = 0L
    private var totalContentLength: Long? = null
    private var totalBytesRemaining: Long = C.LENGTH_UNSET.toLong()
    private var chunkBytesRemaining: Long = C.LENGTH_UNSET.toLong()
    private var currentChunkRequestedLength: Long = 0L
    private var bytesReadInCurrentChunk: Long = 0L

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        resetState()
        originalDataSpec = dataSpec

        if (!shouldChunk(dataSpec)) {
            isChunkingActive = false
            val opened = upstream.open(dataSpec)
            isUpstreamOpen = true
            return opened
        }

        isChunkingActive = true
        currentPosition = dataSpec.position
        totalContentLength = parseClenQueryParam(dataSpec.uri)

        val initialChunkLength = computeNextChunkLength()
        if (initialChunkLength == 0L) {
            return 0L
        }

        val chunkSpec = buildChunkDataSpec(dataSpec, currentPosition, initialChunkLength)
        currentChunkRequestedLength = initialChunkLength
        bytesReadInCurrentChunk = 0L

        val chunkOpenedBytes = upstream.open(chunkSpec)
        isUpstreamOpen = true

        if (totalContentLength == null) {
            totalContentLength = parseTotalLengthFromContentRange(upstream.responseHeaders)
        }

        chunkBytesRemaining = if (chunkOpenedBytes != C.LENGTH_UNSET.toLong()) {
            chunkOpenedBytes
        } else {
            initialChunkLength
        }

        totalBytesRemaining = computeTotalBytesRemaining(dataSpec)
        return totalBytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!isChunkingActive) {
            return upstream.read(buffer, offset, length)
        }
        if (totalBytesRemaining == 0L) {
            return C.RESULT_END_OF_INPUT
        }

        while (true) {
            if (chunkBytesRemaining == 0L) {
                if (!openNextChunk()) {
                    return C.RESULT_END_OF_INPUT
                }
            }

            var toRead = length
            if (chunkBytesRemaining > 0L) {
                toRead = minOf(toRead.toLong(), chunkBytesRemaining).toInt()
            }
            if (totalBytesRemaining > 0L) {
                toRead = minOf(toRead.toLong(), totalBytesRemaining).toInt()
            }
            if (toRead <= 0) {
                return C.RESULT_END_OF_INPUT
            }

            val bytesRead = upstream.read(buffer, offset, toRead)
            if (bytesRead == C.RESULT_END_OF_INPUT) {
                val reachedKnownEnd = totalContentLength?.let { currentPosition >= it } == true ||
                    totalBytesRemaining == 0L
                if (reachedKnownEnd || bytesReadInCurrentChunk < currentChunkRequestedLength) {
                    return C.RESULT_END_OF_INPUT
                }
                if (!openNextChunk()) {
                    return C.RESULT_END_OF_INPUT
                }
                continue
            }

            if (bytesRead > 0) {
                currentPosition += bytesRead
                bytesReadInCurrentChunk += bytesRead
                if (chunkBytesRemaining > 0L) {
                    chunkBytesRemaining -= bytesRead
                }
                if (totalBytesRemaining > 0L) {
                    totalBytesRemaining -= bytesRead
                }
            }
            return bytesRead
        }
    }

    override fun getUri(): Uri? = upstream.uri ?: originalDataSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        try {
            if (isUpstreamOpen) {
                upstream.close()
            }
        } finally {
            isUpstreamOpen = false
            resetState()
        }
    }

    private fun openNextChunk(): Boolean {
        val baseSpec = originalDataSpec ?: return false
        val nextLength = computeNextChunkLength()
        if (nextLength <= 0L) {
            return false
        }

        closeUpstreamSilently()

        val chunkSpec = buildChunkDataSpec(baseSpec, currentPosition, nextLength)
        currentChunkRequestedLength = nextLength
        bytesReadInCurrentChunk = 0L

        return try {
            val opened = upstream.open(chunkSpec)
            isUpstreamOpen = true
            if (totalContentLength == null) {
                totalContentLength = parseTotalLengthFromContentRange(upstream.responseHeaders)
            }
            chunkBytesRemaining = if (opened != C.LENGTH_UNSET.toLong()) {
                opened
            } else {
                nextLength
            }
            if (totalBytesRemaining == C.LENGTH_UNSET.toLong()) {
                totalBytesRemaining = computeTotalBytesRemaining(baseSpec)
            }
            chunkBytesRemaining != 0L
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            if (e.responseCode == 416) {
                false
            } else {
                throw e
            }
        }
    }

    private fun computeNextChunkLength(): Long {
        val baseSpec = originalDataSpec ?: return 0L
        var remaining = Long.MAX_VALUE

        if (baseSpec.length != C.LENGTH_UNSET.toLong()) {
            val endPos = baseSpec.position + baseSpec.length
            remaining = minOf(remaining, (endPos - currentPosition).coerceAtLeast(0L))
        }
        totalContentLength?.let { total ->
            remaining = minOf(remaining, (total - currentPosition).coerceAtLeast(0L))
        }

        return if (remaining == Long.MAX_VALUE) {
            chunkSize
        } else {
            minOf(chunkSize, remaining)
        }
    }

    private fun computeTotalBytesRemaining(baseSpec: DataSpec): Long {
        val total = totalContentLength
        return when {
            baseSpec.length != C.LENGTH_UNSET.toLong() && total != null ->
                minOf(baseSpec.length, (total - baseSpec.position).coerceAtLeast(0L))
            baseSpec.length != C.LENGTH_UNSET.toLong() ->
                baseSpec.length
            total != null ->
                (total - baseSpec.position).coerceAtLeast(0L)
            else ->
                C.LENGTH_UNSET.toLong()
        }
    }

    private fun shouldChunk(dataSpec: DataSpec): Boolean {
        val host = dataSpec.uri.host ?: return false
        if (!host.contains("googlevideo.com", ignoreCase = true)) {
            return false
        }
        return dataSpec.length == C.LENGTH_UNSET.toLong() || dataSpec.length > chunkSize
    }

    private fun buildChunkDataSpec(baseSpec: DataSpec, position: Long, length: Long): DataSpec {
        return baseSpec.buildUpon()
            .setPosition(position)
            .setLength(length)
            .build()
    }

    private fun parseClenQueryParam(uri: Uri): Long? {
        return uri.getQueryParameter("clen")
            ?.toLongOrNull()
            ?.takeIf { it > 0L }
    }

    private fun parseTotalLengthFromContentRange(headers: Map<String, List<String>>): Long? {
        val headerValue = headers.entries
            .firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value
            ?.firstOrNull()
            ?: return null

        val slashIndex = headerValue.lastIndexOf('/')
        if (slashIndex == -1 || slashIndex + 1 >= headerValue.length) return null
        val totalPart = headerValue.substring(slashIndex + 1).trim()
        if (totalPart == "*") return null
        return totalPart.toLongOrNull()?.takeIf { it > 0L }
    }

    private fun closeUpstreamSilently() {
        if (isUpstreamOpen) {
            try {
                upstream.close()
            } catch (_: IOException) {
                // Ignore close failure when advancing to the next Range chunk.
            } finally {
                isUpstreamOpen = false
            }
        }
    }

    private fun resetState() {
        originalDataSpec = null
        isChunkingActive = false
        currentPosition = 0L
        totalContentLength = null
        totalBytesRemaining = C.LENGTH_UNSET.toLong()
        chunkBytesRemaining = C.LENGTH_UNSET.toLong()
        currentChunkRequestedLength = 0L
        bytesReadInCurrentChunk = 0L
    }
}
