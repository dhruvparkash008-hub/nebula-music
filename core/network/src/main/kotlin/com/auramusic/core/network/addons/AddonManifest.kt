package com.auramusic.core.network.addons

import kotlinx.serialization.Serializable

@Serializable
data class AddonManifestSettingOption(
    val label: String = "",
    val value: String = ""
)

@Serializable
data class AddonManifestSetting(
    val key: String = "",
    val type: String = "",
    val default: String = "",
    val options: List<AddonManifestSettingOption> = emptyList()
)

@Serializable
data class AddonManifest(
    val id: String = "",
    val name: String = "",
    val version: String = "1.0.0",
    val description: String = "",
    val resources: List<String> = emptyList(),
    val allowDownloads: Int = 0,
    val settings: List<AddonManifestSetting> = emptyList(),
    val authRequired: Boolean = false
) {
    fun supportedQualityValues(): List<String> {
        val qualitySetting = settings.firstOrNull { it.key.equals("quality", ignoreCase = true) }
        val fromOptions = qualitySetting?.options?.mapNotNull { it.value.takeIf(String::isNotBlank) }.orEmpty()
        return if (fromOptions.isNotEmpty()) fromOptions else listOf("lossless", "high", "low")
    }

    fun supportsSearchAndStream(): Boolean =
        resources.any { it.equals("search", ignoreCase = true) } &&
            resources.any { it.equals("stream", ignoreCase = true) }
}

enum class AddonHealthStatus {
    UNKNOWN,
    HEALTHY,
    DEGRADED,
    UNAVAILABLE,
    UNSUPPORTED,
    UNAUTHORIZED
}

@Serializable
data class AddonSearchTrack(
    val id: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val duration: Int = 0,
    val format: String = "",
    val audioQuality: String = "",
    val artworkURL: String? = null
)

@Serializable
data class AddonStreamPayload(
    val url: String = "",
    val codec: String = "",
    val container: String = "",
    val manifest: String = "none",
    val encrypted: Boolean = false,
    val sampleRate: Int = 0,
    val bitDepth: Int = 0,
    val bitrate: Int = 0,
    val headers: Map<String, String> = emptyMap()
)

sealed class AddonValidationResult {
    data class Valid(val normalizedBaseUrl: String, val manifest: AddonManifest) : AddonValidationResult()
    data class Invalid(val reason: String, val healthStatus: AddonHealthStatus) : AddonValidationResult()
}

sealed class AddonUpgradeProgress {
    data object Idle : AddonUpgradeProgress()
    data object SearchingSources : AddonUpgradeProgress()
    data object MatchingRecording : AddonUpgradeProgress()
    data object ResolvingStream : AddonUpgradeProgress()
    data object PreparingPlayback : AddonUpgradeProgress()
    data class Upgraded(val codec: String, val sampleRateHz: Int, val bitDepth: Int) : AddonUpgradeProgress()
    data class Failed(val title: String, val reason: String) : AddonUpgradeProgress()
}
