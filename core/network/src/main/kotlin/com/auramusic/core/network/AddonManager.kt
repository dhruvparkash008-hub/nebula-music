package com.auramusic.core.network

import com.auramusic.core.model.MusicAddon
import com.auramusic.core.model.Track
import com.auramusic.core.network.addons.AddonRecord
import com.auramusic.core.network.addons.AddonRepository
import com.auramusic.core.network.addons.AddonStreamResolver
import com.auramusic.core.network.addons.AddonUpgradeProgress
import com.auramusic.core.network.addons.AddonValidationResult
import com.auramusic.core.network.addons.AddonValidator
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed class AddonResolutionOutcome {
    data object NoAddonConfigured : AddonResolutionOutcome()
    data object AllAddonsDisabled : AddonResolutionOutcome()
    data class InvalidEndpoint(val addonName: String, val reason: String) : AddonResolutionOutcome()
    data class EndpointUnavailable(val addonName: String, val reason: String) : AddonResolutionOutcome()
    data class UnsupportedApi(val addonName: String, val httpStatus: Int) : AddonResolutionOutcome()
    data class TrackNotFound(val addonName: String, val query: String) : AddonResolutionOutcome()
    data class LosslessUnavailable(val addonName: String, val reason: String) : AddonResolutionOutcome()
    data class InvalidStreamUrl(val addonName: String, val url: String) : AddonResolutionOutcome()
    data class Success(val stream: ResolvedStream) : AddonResolutionOutcome()
}

/**
 * Facade over the modular [com.auramusic.core.network.addons] package
 * (manifest discovery, BitChord protocol search/stream, TTL caching, and health tracking).
 */
@Singleton
class AddonManager @Inject constructor(
    private val repository: AddonRepository,
    private val streamResolver: AddonStreamResolver,
    private val validator: AddonValidator
) {
    @Volatile
    var lastFailureReason: String? = null
        private set

    val addons: StateFlow<List<MusicAddon>> = repository.addons
    val records: StateFlow<List<AddonRecord>> = repository.records
    val upgradeProgress: StateFlow<AddonUpgradeProgress> = streamResolver.upgradeProgress

    suspend fun addAddon(
        name: String,
        description: String,
        endpointUrl: String,
        supportsLossless: Boolean = true
    ): MusicAddon {
        repository.addAddon(
            rawUrl = endpointUrl,
            customName = name.takeIf { it.isNotBlank() },
            description = description,
            supportsLossless = supportsLossless
        )
        return repository.addons.value.lastOrNull() ?: MusicAddon(
            id = "addon_pending",
            name = name.ifBlank { "Custom Addon" },
            description = description,
            endpointUrl = validator.normalizeBaseUrl(endpointUrl),
            supportsLossless = supportsLossless
        )
    }

    suspend fun addAddonWithValidation(
        rawUrl: String,
        customName: String? = null,
        supportsLossless: Boolean = true
    ): AddonValidationResult = repository.addAddon(
        rawUrl = rawUrl,
        customName = customName,
        supportsLossless = supportsLossless
    )

    suspend fun toggleAddon(id: String, enabled: Boolean) = repository.toggleAddon(id, enabled)

    suspend fun removeAddon(id: String) = repository.removeAddon(id)

    suspend fun testAddon(id: String): AddonValidationResult = repository.testAndRefreshManifest(id)

    suspend fun moveAddonPriority(fromIndex: Int, toIndex: Int) = repository.moveAddonPriority(fromIndex, toIndex)

    suspend fun resolveLosslessStream(track: Track): ResolvedStream? =
        (resolveLosslessWithDiagnostics(track) as? AddonResolutionOutcome.Success)?.stream

    suspend fun resolveLosslessWithDiagnostics(track: Track): AddonResolutionOutcome {
        val outcome = streamResolver.resolveLossless(track)
        lastFailureReason = when (outcome) {
            is AddonResolutionOutcome.Success -> null
            is AddonResolutionOutcome.NoAddonConfigured -> "No lossless add-ons configured."
            is AddonResolutionOutcome.AllAddonsDisabled -> "All configured lossless add-ons are disabled."
            is AddonResolutionOutcome.InvalidEndpoint -> "${outcome.addonName}: ${outcome.reason}"
            is AddonResolutionOutcome.EndpointUnavailable -> "${outcome.addonName}: ${outcome.reason}"
            is AddonResolutionOutcome.UnsupportedApi -> "${outcome.addonName}: HTTP ${outcome.httpStatus}"
            is AddonResolutionOutcome.TrackNotFound -> "${outcome.addonName}: no match for \"${outcome.query}\""
            is AddonResolutionOutcome.LosslessUnavailable -> "${outcome.addonName}: ${outcome.reason}"
            is AddonResolutionOutcome.InvalidStreamUrl -> "${outcome.addonName}: invalid stream URL"
        }
        return outcome
    }

    fun reportUpgraded(codec: String, sampleRateHz: Int, bitDepth: Int) =
        streamResolver.reportUpgraded(codec, sampleRateHz, bitDepth)

    fun reportUpgradeFailed(title: String, reason: String) =
        streamResolver.reportFailed(title, reason)

    fun resetUpgradeProgress() = streamResolver.resetProgress()
}
