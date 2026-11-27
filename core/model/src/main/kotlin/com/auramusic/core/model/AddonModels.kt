package com.auramusic.core.model

import kotlinx.serialization.Serializable

@Serializable
data class MusicAddon(
    val id: String,
    val name: String,
    val description: String,
    val endpointUrl: String,
    val supportsLossless: Boolean = true,
    val enabled: Boolean = true,
    val priority: Int = 0
)

enum class AiProvider(val displayName: String, val defaultEndpoint: String, val defaultModel: String) {
    GEMINI("Google Gemini", "https://generativelanguage.googleapis.com/v1beta", "gemini-2.0-flash"),
    OPENAI("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", "google/gemini-2.0-flash-001"),
    CUSTOM("Custom OpenAI-Compatible", "https://api.example.com/v1", "custom-model")
}

@Serializable
data class AiHubConfig(
    val enabled: Boolean = false,
    val provider: AiProvider = AiProvider.GEMINI,
    val apiKey: String = "",
    val endpointUrl: String = AiProvider.GEMINI.defaultEndpoint,
    val modelName: String = AiProvider.GEMINI.defaultModel,
    val smartAutomixEnabled: Boolean = true
)

@Serializable
data class AiRecommendationSet(
    val title: String,
    val moodDescription: String,
    val suggestedCrossfadeSeconds: Float = 5.0f,
    val tracks: List<Track> = emptyList()
)
