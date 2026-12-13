package com.auramusic.core.network

import android.content.Context
import com.auramusic.core.model.AudioQuality
import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.Track
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.innertubex.models.YouTubeLocale
import com.metrolist.innertubex.extraction.AudioQuality as ItxAudioQuality
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class ResolvedStream(
    val uri: String,
    val mimeType: String,
    val codec: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val isLossless: Boolean,
    val headers: Map<String, String> = emptyMap()
)

interface StreamResolver {
    suspend fun resolveStream(track: Track, quality: AudioQuality): ResolvedStream
    suspend fun resolveLosslessOnly(track: Track, quality: AudioQuality = AudioQuality.HI_RES_LOSSLESS): ResolvedStream?
}

fun interface LosslessStreamProvider {
    suspend fun resolveLossless(track: Track, quality: AudioQuality): ResolvedStream?
}

@Singleton
class LosslessProviderRegistry @Inject constructor() {
    private val providers = CopyOnWriteArrayList<LosslessStreamProvider>()

    fun register(provider: LosslessStreamProvider) {
        providers.addIfAbsent(provider)
    }

    fun unregister(provider: LosslessStreamProvider) {
        providers.remove(provider)
    }

    suspend fun resolve(track: Track, quality: AudioQuality): ResolvedStream? {
        for (provider in providers) {
            val result = runCatching { provider.resolveLossless(track, quality) }.getOrNull()
            if (result != null) return result
        }
        return null
    }
}

/**
 * Resolves playable audio URIs for:
 * 1. Local files (`track.localUri`)
 * 2. Echo-style lossless addons (`AddonManager`) & registered lossless providers when `LOSSLESS` / `HI_RES_LOSSLESS`
 * 3. YouTube Music streams via `InnerTubeX`, `NewPipeExtractor`, and InnerTube `player` fallback,
 *    with an HTTP `Range: bytes=0-1` probe before returning.
 */
@Singleton
class StreamResolverImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ytClient: YouTubeMusicClient,
    private val losslessRegistry: LosslessProviderRegistry,
    private val addonManager: AddonManager,
    private val okHttpClient: OkHttpClient,
    private val httpClient: HttpClient,
    private val accountPreferences: AccountPreferences
) : StreamResolver {

    companion object {
        private const val NEXT_ENDPOINT = "/youtubei/v1/next"
        private const val EMPTY_NEXT_RESPONSE =
            """{"responseContext":{},"contents":{},"currentVideoEndpoint":{},"trackingParams":""}"""
        private const val PLAYER_CONFIG_URL =
            "https://raw.githubusercontent.com/ZemerTeam/zemer-cipher/master/library/src/main/assets/player_configs.json"
        private const val CHROME_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
    }

    private val extractionGate = Mutex()

    private val extractorHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val proberHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .callTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    private val newPipeInitialized: Boolean by lazy {
        NewPipe.init(NewPipeOkHttpDownloader(extractorHttpClient))
        true
    }

    private val innerTubeXMutex = Mutex()

    @Volatile
    private var cachedInnerTubeXComponents: Pair<InnerTube, InnerTubeExtractor>? = null

    private suspend fun getInnerTubeXComponents(): Pair<InnerTube, InnerTubeExtractor> {
        cachedInnerTubeXComponents?.let { return it }
        return innerTubeXMutex.withLock {
            cachedInnerTubeXComponents?.let { return@withLock it }
            val prefs = context.getSharedPreferences("aura_innertubex_config", Context.MODE_PRIVATE)
            val playerDir = File(context.filesDir, "innertubex_players").apply { mkdirs() }
            val repository = object : PlayerConfigRepository {
                override val enabled: Boolean = true
                override val sourceUrl: String = PLAYER_CONFIG_URL
                override val defaultSourceUrl: String = PLAYER_CONFIG_URL
                override var cachedJson: String
                    get() = prefs.getString("json", "").orEmpty()
                    set(value) { prefs.edit().putString("json", value).apply() }
                override var cachedAtMs: Long
                    get() = prefs.getLong("cached_at_ms", 0L)
                    set(value) { prefs.edit().putLong("cached_at_ms", value).apply() }
                override var cachedSourceUrl: String
                    get() = prefs.getString("source_url", "").orEmpty()
                    set(value) { prefs.edit().putString("source_url", value).apply() }
                override var cachedEtag: String
                    get() = prefs.getString("etag", "").orEmpty()
                    set(value) { prefs.edit().putString("etag", value).apply() }
            }
            val tokenProvider = object : TokenProvider {
                override val capabilities: TokenProviderCapabilities =
                    TokenProviderCapabilities(providers = emptySet(), usesWebView = false)

                override suspend fun getPoToken(
                    videoId: String,
                    visitorData: String,
                    cookie: String?
                ): PoTokenResult? = null

                override suspend fun close() = Unit
            }
            val innerTube = InnerTube(httpClient)
            val remoteStore = RemotePlayerConfigStore(httpClient, repository)
            val cipherService = YouTubeCipherService(httpClient, remoteStore).apply {
                setPreprocessedPlayerCache(
                    read = { key -> File(playerDir, key).takeIf { it.isFile }?.readText() },
                    write = { key, value ->
                        val target = File(playerDir, key)
                        if (value == null) {
                            target.delete()
                        } else {
                            target.writeText(value)
                        }
                    }
                )
            }
            val extractor = InnerTubeExtractor(
                configParser = YtConfigParserImpl(httpClient, innerTube, remoteStore),
                cipherService = cipherService,
                innerTube = innerTube,
                tokenProvider = tokenProvider
            )
            (innerTube to extractor).also { cachedInnerTubeXComponents = it }
        }
    }

    override suspend fun resolveStream(track: Track, quality: AudioQuality): ResolvedStream {
        track.localUri?.takeIf { it.isNotBlank() }?.let { localUri ->
            return resolveLocalStream(track, localUri)
        }

        if (quality == AudioQuality.LOSSLESS ||
            quality == AudioQuality.HI_RES_LOSSLESS ||
            track.sourceType == AudioSourceType.LOSSLESS_PROVIDER
        ) {
            // Fast race: give lossless addons up to 1.8s on initial play; otherwise start
            // Opus/AAC right away and let background upgrade hot-swap to FLAC.
            val fastLossless = withTimeoutOrNull(1800L) {
                resolveLosslessOnly(track, quality)
            }
            if (fastLossless != null) return fastLossless
        }

        val videoId = track.videoId?.takeIf { it.isNotBlank() }
            ?: findVideoIdFallback(track)
            ?: throw IllegalStateException("No videoId or localUri available for track '${track.title}'")

        // 1. Fast path: InnerTubeX
        resolveViaInnerTubeX(videoId, quality)?.let { return it }

        // 2. Reliable failsafe: NewPipeExtractor
        resolveViaNewPipe(videoId, quality)?.let { return it }

        // 3. Direct InnerTube player fallback
        val formats = ytClient.getPlayerFormats(videoId)
        for (candidate in orderFormatsForQuality(formats, quality)) {
            if (probeUrl(candidate.url)) {
                val codec = normalizeCodec(candidate.codec, candidate.mimeType)
                return ResolvedStream(
                    uri = candidate.url,
                    mimeType = candidate.mimeType,
                    codec = codec,
                    bitrateKbps = candidate.bitrateKbps.coerceAtLeast(1),
                    sampleRateHz = candidate.sampleRateHz.coerceAtLeast(44100),
                    bitDepth = 16,
                    isLossless = false
                )
            }
        }

        throw IllegalStateException("No playable audio streams resolved for videoId=$videoId")
    }

    override suspend fun resolveLosslessOnly(track: Track, quality: AudioQuality): ResolvedStream? {
        if (track.localUri?.isNotBlank() == true) {
            return resolveLocalStream(track, track.localUri!!)
        }
        addonManager.resolveLosslessStream(track)?.let { addonStream ->
            if (addonStream.isLossless && probeUrl(addonStream.uri, addonStream.headers)) {
                return addonStream
            }
        }
        losslessRegistry.resolve(track, quality)?.let { providerStream ->
            if (providerStream.isLossless && probeUrl(providerStream.uri, providerStream.headers)) {
                return providerStream
            }
        }
        return null
    }

    private suspend fun resolveViaInnerTubeX(
        videoId: String,
        quality: AudioQuality
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        val (innerTube, extractor) = getInnerTubeXComponents()
        val excluded = mutableSetOf<String>()
        val itxQuality = when (quality) {
            AudioQuality.LOW -> ItxAudioQuality.LOW
            AudioQuality.HIGH -> ItxAudioQuality.AUTO
            AudioQuality.VERY_HIGH,
            AudioQuality.LOSSLESS,
            AudioQuality.HI_RES_LOSSLESS -> ItxAudioQuality.HIGH
        }

        repeat(3) {
            val extracted = try {
                innerTube.cookie = accountPreferences.getYtmCookie()
                innerTube.locale = YouTubeLocale(gl = "US", hl = "en")
                extractor.extract(
                    videoId = videoId,
                    hints = ContentHints()
                        .withStreamCapabilities(allowHls = false, allowSabr = false, allowBoundedRange = true),
                    excludedClients = excluded,
                    audioQuality = itxQuality,
                    clientPlaybackNonce = generateClientPlaybackNonce()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                return@withContext null
            } ?: return@withContext null

            if (extracted.sabrBootstrap != null || extracted.audioUrl.isBlank()) {
                excluded += extracted.profileId
                return@repeat
            }

            if (probeUrl(extracted.audioUrl, extracted.headers)) {
                val rawMime = extracted.mimeType.orEmpty().ifBlank { "audio/webm" }
                val cleanMime = rawMime.substringBefore(";").trim()
                val codec = normalizeCodec(extracted.codecs.orEmpty(), cleanMime)
                val kbps = ((extracted.bitrate ?: 0) / 1000).coerceAtLeast(64)
                return@withContext ResolvedStream(
                    uri = extracted.audioUrl,
                    mimeType = cleanMime,
                    codec = codec,
                    bitrateKbps = kbps,
                    sampleRateHz = if (codec == "AAC") 44100 else 48000,
                    bitDepth = 16,
                    isLossless = false,
                    headers = extracted.headers
                )
            }
            excluded += extracted.profileId
        }
        null
    }

    private suspend fun resolveViaNewPipe(
        videoId: String,
        quality: AudioQuality
    ): ResolvedStream? = extractionGate.withLock {
        withContext(Dispatchers.IO) {
            newPipeInitialized
            val candidates = try {
                val extractor = ServiceList.YouTube.getStreamExtractor(
                    "https://www.youtube.com/watch?v=$videoId"
                )
                extractor.fetchPage()
                extractor.audioStreams.filter { stream ->
                    !stream.content.isNullOrBlank() &&
                        stream.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                return@withContext null
            }

            for (stream in orderNewPipeStreams(candidates, quality)) {
                val url = stream.content ?: continue
                if (probeUrl(url)) {
                    val (mimeType, codec, sampleRateHz) = mapNewPipeFormat(stream)
                    return@withContext ResolvedStream(
                        uri = url,
                        mimeType = mimeType,
                        codec = codec,
                        bitrateKbps = stream.averageBitrate.coerceAtLeast(64),
                        sampleRateHz = sampleRateHz,
                        bitDepth = 16,
                        isLossless = false
                    )
                }
            }
            null
        }
    }

    private fun probeUrl(url: String, headers: Map<String, String> = emptyMap()): Boolean {
        if (url.isBlank()) return false
        val requestBuilder = okhttp3.Request.Builder()
            .url(url)
            .header("User-Agent", CHROME_USER_AGENT)
            .header("Range", "bytes=0-1")
            .get()
        headers.forEach { (name, value) -> requestBuilder.header(name, value) }

        return runCatching {
            proberHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                val codeOk = response.code in 200..299 || response.code == 416
                if (!codeOk) return@use false
                val contentType = response.header("Content-Type").orEmpty()
                !contentType.startsWith("text/html", ignoreCase = true)
            }
        }.getOrDefault(false)
    }

    private fun resolveLocalStream(track: Track, localUri: String): ResolvedStream {
        val label = track.formatLabel.uppercase()
        val ext = localUri.substringAfterLast('.', "").lowercase()
        val (mimeType, codec, isLossless) = when {
            label == "FLAC" || ext == "flac" -> Triple("audio/flac", "FLAC", true)
            label == "WAV" || ext == "wav" -> Triple("audio/wav", "PCM", true)
            label == "ALAC" || ext == "alac" -> Triple("audio/mp4", "ALAC", true)
            label == "OPUS" || ext == "opus" -> Triple("audio/opus", "OPUS", false)
            label == "M4A" || label == "AAC" || ext == "m4a" -> Triple("audio/mp4", "AAC", false)
            label == "MP3" || ext == "mp3" -> Triple("audio/mpeg", "MP3", false)
            else -> Triple("audio/*", label.ifBlank { "LOCAL" }, track.sourceType == AudioSourceType.LOCAL_FLAC)
        }
        return ResolvedStream(
            uri = localUri,
            mimeType = mimeType,
            codec = codec,
            bitrateKbps = track.bitrateKbps.coerceAtLeast(1),
            sampleRateHz = track.sampleRateHz.coerceAtLeast(44100),
            bitDepth = track.bitDepth.coerceAtLeast(16),
            isLossless = isLossless
        )
    }

    private suspend fun findVideoIdFallback(track: Track): String? {
        val query = "${track.title} ${track.artist}".trim()
        if (query.isBlank()) return null
        val candidates = ytClient.searchTracks(query)
        return ytClient.pickBestTrackMatch(
            targetTitle = track.title,
            targetArtist = track.artist,
            targetAlbum = track.album,
            targetDurationMs = track.durationMs,
            candidates = candidates
        )?.videoId
    }

    private fun orderNewPipeStreams(
        streams: List<AudioStream>,
        quality: AudioQuality
    ): List<AudioStream> {
        val maxBitrate = quality.targetBitrateKbps
        val sortedDesc = streams.sortedWith(
            compareByDescending<AudioStream> { it.averageBitrate }
                .thenByDescending { it.format == MediaFormat.WEBMA_OPUS }
        )
        return when (quality) {
            AudioQuality.LOW -> {
                val under = sortedDesc.filter { it.averageBitrate <= maxBitrate + 16 }
                val over = sortedDesc.filter { it.averageBitrate > maxBitrate + 16 }.reversed()
                under + over
            }
            AudioQuality.HIGH -> {
                val under = sortedDesc.filter { it.averageBitrate <= maxBitrate + 32 }
                val over = sortedDesc.filter { it.averageBitrate > maxBitrate + 32 }
                under + over
            }
            AudioQuality.VERY_HIGH,
            AudioQuality.LOSSLESS,
            AudioQuality.HI_RES_LOSSLESS -> sortedDesc
        }
    }

    private fun orderFormatsForQuality(
        formats: List<InnerTubeAudioFormat>,
        quality: AudioQuality
    ): List<InnerTubeAudioFormat> {
        val maxBitrate = quality.targetBitrateKbps
        val sortedDesc = formats.sortedWith(
            compareByDescending<InnerTubeAudioFormat> { it.bitrateKbps }
                .thenByDescending { it.codec.contains("OPUS", ignoreCase = true) }
        )
        return when (quality) {
            AudioQuality.LOW -> {
                val under = sortedDesc.filter { it.bitrateKbps <= maxBitrate + 16 }
                val over = sortedDesc.filter { it.bitrateKbps > maxBitrate + 16 }.reversed()
                under + over
            }
            AudioQuality.HIGH -> {
                val under = sortedDesc.filter { it.bitrateKbps <= maxBitrate + 32 }
                val over = sortedDesc.filter { it.bitrateKbps > maxBitrate + 32 }
                under + over
            }
            AudioQuality.VERY_HIGH,
            AudioQuality.LOSSLESS,
            AudioQuality.HI_RES_LOSSLESS -> sortedDesc
        }
    }

    private fun mapNewPipeFormat(stream: AudioStream): Triple<String, String, Int> =
        when (stream.format) {
            MediaFormat.WEBMA_OPUS -> Triple("audio/webm", "OPUS", 48000)
            MediaFormat.M4A -> Triple("audio/mp4", "AAC", 44100)
            MediaFormat.MP3 -> Triple("audio/mpeg", "MP3", 44100)
            MediaFormat.WEBMA -> Triple("audio/webm", "VORBIS", 48000)
            else -> {
                val mime = stream.format?.mimeType?.takeIf { it.isNotBlank() } ?: "audio/webm"
                val codec = normalizeCodec(stream.format?.name.orEmpty(), mime)
                Triple(mime, codec, 48000)
            }
        }

    private fun normalizeCodec(rawCodec: String, mimeType: String): String = when {
        rawCodec.contains("FLAC", ignoreCase = true) || mimeType.contains("flac", ignoreCase = true) -> "FLAC"
        rawCodec.contains("OPUS", ignoreCase = true) || mimeType.contains("opus", ignoreCase = true) -> "OPUS"
        rawCodec.contains("MP4A", ignoreCase = true) || rawCodec.contains("AAC", ignoreCase = true) || mimeType.contains("mp4", ignoreCase = true) -> "AAC"
        rawCodec.contains("VORBIS", ignoreCase = true) -> "VORBIS"
        rawCodec.contains("MP3", ignoreCase = true) || mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
        mimeType.contains("webm", ignoreCase = true) -> "OPUS"
        else -> rawCodec.ifBlank { "OPUS" }.uppercase()
    }

    private class NewPipeOkHttpDownloader(
        private val client: OkHttpClient
    ) : Downloader() {
        override fun execute(request: Request): Response {
            if (NEXT_ENDPOINT in request.url()) {
                return Response(200, "OK", emptyMap(), EMPTY_NEXT_RESPONSE, request.url())
            }
            val builder = okhttp3.Request.Builder()
                .method(request.httpMethod(), request.dataToSend()?.toRequestBody())
                .url(request.url())

            var hasUserAgent = false
            request.headers().forEach { (name, values) ->
                if (name.equals("User-Agent", ignoreCase = true) && values.isNotEmpty()) {
                    hasUserAgent = true
                }
                when {
                    values.size > 1 -> {
                        builder.removeHeader(name)
                        values.forEach { builder.addHeader(name, it) }
                    }
                    values.size == 1 -> builder.header(name, values[0])
                }
            }
            if (!hasUserAgent) {
                builder.header("User-Agent", CHROME_USER_AGENT)
            }

            val response = client.newCall(builder.build()).execute()
            if (response.code == 429) {
                response.close()
                throw ReCaptchaException("reCaptcha Challenge requested", request.url())
            }
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                response.body?.string(),
                response.request.url.toString()
            )
        }
    }
}
