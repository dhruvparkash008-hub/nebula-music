package com.auramusic.core.network.addons

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import java.net.InetAddress
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AddonValidator @Inject constructor(
    private val httpClient: HttpClient,
    private val json: Json,
    private val cache: AddonCache
) {
    companion object {
        private const val USER_AGENT = "NebulaMusic/3.0 (Android)"
        private const val VALIDATE_TIMEOUT_MS = 7000L
    }

    fun normalizeBaseUrl(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return ""
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val withoutManifest = if (withScheme.lowercase().endsWith("/manifest.json")) {
            withScheme.dropLast("/manifest.json".length)
        } else {
            withScheme
        }
        return withoutManifest.trimEnd('/')
    }

    fun isSafeEndpointUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        val isHttps = uri.scheme.equals("https", ignoreCase = true)
        val isHttp = uri.scheme.equals("http", ignoreCase = true)
        if (!isHttps && !isHttp) return false
        val host = uri.host?.lowercase() ?: return false
        if (host == "localhost" || host.endsWith(".local")) return isHttp
        val addr = runCatching { InetAddress.getByName(host) }.getOrNull() ?: return isHttps
        if (isHttp) {
            return addr.isSiteLocalAddress || addr.isLoopbackAddress
        }
        return !addr.isLoopbackAddress && !addr.isSiteLocalAddress && !addr.isLinkLocalAddress && !addr.isAnyLocalAddress
    }

    suspend fun discoverAndValidate(rawInput: String, forceRefresh: Boolean = false): AddonValidationResult {
        val baseUrl = normalizeBaseUrl(rawInput)
        if (baseUrl.isBlank() || !isSafeEndpointUrl(baseUrl)) {
            return AddonValidationResult.Invalid(
                reason = "Invalid or insecure addon URL. Provide a valid HTTPS URL (or local LAN HTTP).",
                healthStatus = AddonHealthStatus.UNAVAILABLE
            )
        }

        if (!forceRefresh) {
            cache.getManifest(baseUrl)?.let { cached ->
                return AddonValidationResult.Valid(baseUrl, cached)
            }
        }

        val manifestUrl = "$baseUrl/manifest.json"
        val result = withTimeoutOrNull(VALIDATE_TIMEOUT_MS) {
            runCatching {
                val response = httpClient.get(manifestUrl) {
                    header("User-Agent", USER_AGENT)
                }
                when (response.status.value) {
                    in 200..299 -> {
                        val body = response.bodyAsText().trim()
                        val manifest = runCatching { json.decodeFromString<AddonManifest>(body) }.getOrNull()
                            ?: return@runCatching AddonValidationResult.Invalid(
                                reason = "Invalid manifest JSON returned by $manifestUrl",
                                healthStatus = AddonHealthStatus.UNSUPPORTED
                            )
                        if (manifest.id.isBlank() || manifest.name.isBlank()) {
                            return@runCatching AddonValidationResult.Invalid(
                                reason = "Manifest missing required 'id' or 'name' fields.",
                                healthStatus = AddonHealthStatus.UNSUPPORTED
                            )
                        }
                        if (!manifest.supportsSearchAndStream()) {
                            return@runCatching AddonValidationResult.Invalid(
                                reason = "Addon manifest must declare 'search' and 'stream' resources.",
                                healthStatus = AddonHealthStatus.UNSUPPORTED
                            )
                        }
                        cache.putManifest(baseUrl, manifest)
                        AddonValidationResult.Valid(baseUrl, manifest)
                    }
                    401, 403 -> AddonValidationResult.Invalid(
                        reason = "Authentication required or forbidden (HTTP ${response.status.value}).",
                        healthStatus = AddonHealthStatus.UNAUTHORIZED
                    )
                    404 -> AddonValidationResult.Invalid(
                        reason = "manifest.json not found at $manifestUrl (HTTP 404).",
                        healthStatus = AddonHealthStatus.UNSUPPORTED
                    )
                    429 -> AddonValidationResult.Invalid(
                        reason = "Addon rate-limited requests (HTTP 429). Try again shortly.",
                        healthStatus = AddonHealthStatus.DEGRADED
                    )
                    else -> AddonValidationResult.Invalid(
                        reason = "Addon returned HTTP ${response.status.value}.",
                        healthStatus = AddonHealthStatus.UNAVAILABLE
                    )
                }
            }.getOrElse { err ->
                AddonValidationResult.Invalid(
                    reason = err.message ?: "Failed to connect to $manifestUrl",
                    healthStatus = AddonHealthStatus.UNAVAILABLE
                )
            }
        }

        return result ?: AddonValidationResult.Invalid(
            reason = "Timed out waiting for $manifestUrl",
            healthStatus = AddonHealthStatus.UNAVAILABLE
        )
    }
}
