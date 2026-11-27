package com.auramusic.core.network

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auramusic.core.model.AiHubConfig
import com.auramusic.core.model.AiProvider
import com.auramusic.core.model.AiRecommendationSet
import com.auramusic.core.model.LyricLine
import com.auramusic.core.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import javax.inject.Inject
import javax.inject.Singleton

private val Context.aiHubDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_ai_hub"
)

@Serializable
private data class AiRawRecommendationPayload(
    val title: String = "AI Mix",
    val moodDescription: String = "",
    val suggestedCrossfadeSeconds: Float = 5.0f,
    val songs: List<AiRawSong> = emptyList()
)

@Serializable
private data class AiRawSong(
    val title: String = "",
    val artist: String = ""
)

@Serializable
private data class AiTranslatedLine(
    val index: Int = -1,
    val text: String = ""
)

@Serializable
private data class AiTranslationPayload(
    val translations: List<AiTranslatedLine> = emptyList()
)

/**
 * Persists [AiHubConfig] in DataStore (`aura_ai_hub`) and generates AI-curated
 * playlists + smart automix crossfade suggestions via Gemini, OpenAI, OpenRouter,
 * or any OpenAI-compatible endpoint, resolving each suggestion to a playable YouTube Music [Track].
 */
@Singleton
class AiHubRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: HttpClient,
    private val ytClient: YouTubeMusicClient,
    private val json: Json
) {
    private object Keys {
        val CONFIG_JSON = stringPreferencesKey("ai_hub_config_json")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val config: StateFlow<AiHubConfig> = context.aiHubDataStore.data
        .map { prefs -> decodeConfig(prefs[Keys.CONFIG_JSON]) }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = AiHubConfig()
        )

    suspend fun updateConfig(newConfig: AiHubConfig) {
        withContext(Dispatchers.IO) {
            context.aiHubDataStore.edit { prefs ->
                prefs[Keys.CONFIG_JSON] = json.encodeToString(newConfig)
            }
        }
    }

    suspend fun updateConfig(transform: (AiHubConfig) -> AiHubConfig) {
        withContext(Dispatchers.IO) {
            context.aiHubDataStore.edit { prefs ->
                val current = decodeConfig(prefs[Keys.CONFIG_JSON])
                prefs[Keys.CONFIG_JSON] = json.encodeToString(transform(current))
            }
        }
    }

    suspend fun generateRecommendations(
        prompt: String,
        recentTracks: List<Track> = emptyList()
    ): Result<AiRecommendationSet> = withContext(Dispatchers.IO) {
        runCatching {
            val cfg = decodeConfig(context.aiHubDataStore.data.first()[Keys.CONFIG_JSON])
            require(cfg.enabled) { "AI Hub is disabled. Enable it in AI Hub settings." }
            if (cfg.provider != AiProvider.CUSTOM) {
                require(cfg.apiKey.isNotBlank()) { "API key is required for ${cfg.provider.displayName}." }
            }

            val systemPrompt = """
                You are an expert music curator and DJ.
                Return ONLY valid JSON with no markdown fences and no extra commentary.
                Schema:
                {
                  "title": "Short evocative mix title",
                  "moodDescription": "One concise sentence describing the vibe",
                  "suggestedCrossfadeSeconds": 5.0,
                  "songs": [
                    { "title": "Exact Song Title", "artist": "Primary Artist" }
                  ]
                }
                Rules:
                - Recommend between 8 and 12 real, well-known songs matching the user's request.
                - suggestedCrossfadeSeconds must be a number between 0 and 12.
            """.trimIndent()

            val recentContext = if (recentTracks.isNotEmpty()) {
                val lines = recentTracks.take(15).joinToString("\n") { "- ${it.title} by ${it.artist}" }
                "\n\nListener's recent tracks for taste reference:\n$lines"
            } else {
                ""
            }
            val userPrompt = "Request: ${prompt.ifBlank { "Create a fresh mix based on my recent listening." }}$recentContext"

            val rawContent = callConfiguredProvider(cfg, systemPrompt, userPrompt)

            val cleanedJson = extractJsonObject(rawContent)
            val payload = json.decodeFromString<AiRawRecommendationPayload>(cleanedJson)
            val resolvedTracks = resolveSongsToTracks(payload.songs.take(12))

            AiRecommendationSet(
                title = payload.title.ifBlank { "AI Curated Mix" },
                moodDescription = payload.moodDescription.ifBlank { prompt },
                suggestedCrossfadeSeconds = payload.suggestedCrossfadeSeconds.coerceIn(0f, 12f),
                tracks = resolvedTracks
            )
        }
    }

    /**
     * Translates [lines] into [targetLanguage] using the configured AI Hub provider
     * (`Gemini`, `OpenAI`, `OpenRouter`, or `Custom`), preserving timestamps and metadata.
     */
    suspend fun translateLyrics(
        lines: List<LyricLine>,
        targetLanguage: String
    ): Result<List<LyricLine>> = withContext(Dispatchers.IO) {
        runCatching {
            if (lines.isEmpty()) return@runCatching emptyList()
            val language = targetLanguage.trim()
            require(language.isNotBlank()) { "Target language is required." }

            val cfg = decodeConfig(context.aiHubDataStore.data.first()[Keys.CONFIG_JSON])
            require(cfg.enabled) { "AI Hub is disabled. Enable it in AI Hub settings." }
            if (cfg.provider != AiProvider.CUSTOM) {
                require(cfg.apiKey.isNotBlank()) { "API key is required for ${cfg.provider.displayName}." }
            }

            val translatable = lines.mapIndexedNotNull { index, line ->
                if (line.isInstrumental || line.text.isBlank()) null else index to line.text
            }
            if (translatable.isEmpty()) return@runCatching lines

            val systemPrompt = """
                You are a precise song lyric translator.
                Translate every provided lyric line into $language while preserving tone, cadence, and meaning.
                Return ONLY valid JSON with no markdown fences and no extra commentary.
                Schema:
                {
                  "translations": [
                    { "index": 0, "text": "Translated line" }
                  ]
                }
                Rules:
                - Preserve every "index" exactly as given.
                - Return one entry for each input item.
            """.trimIndent()

            val inputArray = buildJsonArray {
                translatable.forEach { (index, text) ->
                    add(buildJsonObject {
                        put("index", index)
                        put("text", text)
                    })
                }
            }
            val userPrompt = "Translate to $language:\n$inputArray"

            val rawContent = callConfiguredProvider(cfg, systemPrompt, userPrompt)
            val cleanedJson = extractJsonObject(rawContent)
            val payload = json.decodeFromString<AiTranslationPayload>(cleanedJson)
            val translatedByIndex = payload.translations
                .filter { it.index >= 0 && it.text.isNotBlank() }
                .associate { it.index to it.text.trim() }

            lines.mapIndexed { index, line ->
                val translated = translatedByIndex[index]
                if (translated != null) line.copy(text = translated) else line
            }
        }
    }

    /**
     * Generates 5 matching up-next tracks for EchoBrain Smart Queue using the configured
     * AI Hub provider (when enabled) and resolves them via [YouTubeMusicClient.searchTracks],
     * falling back to YouTube Music search/up-next if AI Hub is unconfigured or fails.
     */
    suspend fun generateEchoBrainQueue(
        currentTrack: Track,
        recentTracks: List<Track> = emptyList()
    ): List<Track> = withContext(Dispatchers.IO) {
        val currentKey = currentTrack.videoId ?: currentTrack.id
        val recentIds = recentTracks.mapNotNullTo(HashSet()) { it.videoId ?: it.id }

        val aiTracks = runCatching {
            val cfg = decodeConfig(context.aiHubDataStore.data.first()[Keys.CONFIG_JSON])
            if (!cfg.enabled) return@runCatching emptyList()
            if (cfg.provider != AiProvider.CUSTOM && cfg.apiKey.isBlank()) {
                return@runCatching emptyList()
            }

            val systemPrompt = """
                You are EchoBrain, an intelligent music queue DJ.
                Return ONLY valid JSON with no markdown fences and no extra commentary.
                Schema:
                {
                  "title": "EchoBrain Queue",
                  "moodDescription": "",
                  "suggestedCrossfadeSeconds": 5.0,
                  "songs": [
                    { "title": "Exact Song Title", "artist": "Primary Artist" }
                  ]
                }
                Rules:
                - Suggest 7 real songs that flow seamlessly after the current track in tempo, mood, and genre.
                - Do NOT repeat the current track or any recent tracks.
            """.trimIndent()

            val recentLines = recentTracks.take(10)
                .joinToString("\n") { "- ${it.title} by ${it.artist}" }
            val userPrompt = buildString {
                append("Current track: ${currentTrack.title} by ${currentTrack.artist}")
                if (currentTrack.album.isNotBlank()) {
                    append(" (Album: ${currentTrack.album})")
                }
                if (recentLines.isNotBlank()) {
                    append("\n\nRecent tracks:\n$recentLines")
                }
            }

            val rawContent = callConfiguredProvider(cfg, systemPrompt, userPrompt)
            val cleanedJson = extractJsonObject(rawContent)
            val payload = json.decodeFromString<AiRawRecommendationPayload>(cleanedJson)
            resolveSongsToTracks(payload.songs.take(8))
        }.getOrDefault(emptyList())

        val combined = if (aiTracks.isNotEmpty()) {
            aiTracks
        } else {
            val query = "${currentTrack.artist} ${currentTrack.title}".trim()
            runCatching { ytClient.searchTracks(query) }.getOrDefault(emptyList())
        }

        ytClient.deduplicateTracks(combined)
            .filter { track ->
                val key = track.videoId ?: track.id
                key != currentKey && key !in recentIds
            }
            .take(5)
    }

    private suspend fun callConfiguredProvider(
        cfg: AiHubConfig,
        systemPrompt: String,
        userPrompt: String
    ): String = when (cfg.provider) {
        AiProvider.GEMINI -> callGemini(cfg, systemPrompt, userPrompt)
        AiProvider.OPENAI,
        AiProvider.OPENROUTER,
        AiProvider.CUSTOM -> callOpenAiCompatible(cfg, systemPrompt, userPrompt)
    }

    private suspend fun callGemini(
        cfg: AiHubConfig,
        systemPrompt: String,
        userPrompt: String
    ): String {
        val base = cfg.endpointUrl.ifBlank { AiProvider.GEMINI.defaultEndpoint }.trim().trimEnd('/')
        val model = cfg.modelName.ifBlank { AiProvider.GEMINI.defaultModel }.trim()
        val url = "$base/models/$model:generateContent?key=${cfg.apiKey.trim()}"

        val body = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", "$systemPrompt\n\n$userPrompt")
                        })
                    })
                })
            })
            putJsonObject("generationConfig") {
                put("temperature", 0.8)
                put("responseMimeType", "application/json")
            }
        }

        val response = httpClient.post(url) {
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            error("Gemini API error (${response.status.value}): $text")
        }

        val root = json.parseToJsonElement(text).jsonObject
        val candidates = root["candidates"]?.jsonArray
            ?: error("Gemini returned no candidates")
        val firstPart = candidates.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("text")?.jsonPrimitive?.contentOrNull
        return firstPart?.takeIf { it.isNotBlank() } ?: error("Gemini returned empty response")
    }

    private suspend fun callOpenAiCompatible(
        cfg: AiHubConfig,
        systemPrompt: String,
        userPrompt: String
    ): String {
        val base = cfg.endpointUrl.ifBlank { cfg.provider.defaultEndpoint }.trim().trimEnd('/')
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val model = cfg.modelName.ifBlank { cfg.provider.defaultModel }.trim()

        val body = buildJsonObject {
            put("model", model)
            put("temperature", 0.8)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userPrompt)
                })
            })
        }

        val response = httpClient.post(url) {
            contentType(ContentType.Application.Json)
            if (cfg.apiKey.isNotBlank()) {
                header(HttpHeaders.Authorization, "Bearer ${cfg.apiKey.trim()}")
            }
            if (cfg.provider == AiProvider.OPENROUTER) {
                header("HTTP-Referer", "https://auramusic.app")
                header("X-Title", "AuraMusic")
            }
            setBody(body.toString())
        }
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) {
            error("${cfg.provider.displayName} API error (${response.status.value}): $text")
        }

        val root = json.parseToJsonElement(text).jsonObject
        val content = root["choices"]?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject
            ?.get("content")?.jsonPrimitive?.contentOrNull
        return content?.takeIf { it.isNotBlank() }
            ?: error("${cfg.provider.displayName} returned empty response")
    }

    private suspend fun resolveSongsToTracks(songs: List<AiRawSong>): List<Track> = coroutineScope {
        songs.filter { it.title.isNotBlank() }
            .map { song ->
                async {
                    val query = "${song.title} ${song.artist}".trim()
                    runCatching { ytClient.searchTracks(query).firstOrNull() }.getOrNull()
                }
            }
            .awaitAll()
            .filterNotNull()
            .distinctBy { it.videoId ?: it.id }
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) {
            trimmed.substring(start, end + 1)
        } else {
            trimmed
        }
    }

    private fun decodeConfig(raw: String?): AiHubConfig {
        if (raw.isNullOrBlank()) return AiHubConfig()
        return runCatching { json.decodeFromString<AiHubConfig>(raw) }.getOrDefault(AiHubConfig())
    }
}
