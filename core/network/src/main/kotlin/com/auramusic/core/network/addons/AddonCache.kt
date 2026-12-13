package com.auramusic.core.network.addons

import com.auramusic.core.network.ResolvedStream
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * TTL caches for addon manifests (10m), search results (10m), and stream metadata (5m).
 * Never caches expired or short-lived signed URLs.
 */
@Singleton
class AddonCache @Inject constructor() {
    companion object {
        private const val MANIFEST_TTL_MS = 10 * 60 * 1000L
        private const val SEARCH_TTL_MS = 10 * 60 * 1000L
        private const val STREAM_TTL_MS = 5 * 60 * 1000L
    }

    private data class CacheEntry<T>(val value: T, val expiresAtMs: Long)

    private val manifests = ConcurrentHashMap<String, CacheEntry<AddonManifest>>()
    private val searches = ConcurrentHashMap<String, CacheEntry<List<AddonSearchTrack>>>()
    private val streams = ConcurrentHashMap<String, CacheEntry<ResolvedStream>>()

    fun getManifest(baseUrl: String): AddonManifest? =
        manifests[baseUrl]?.takeIf { System.currentTimeMillis() < it.expiresAtMs }?.value

    fun putManifest(baseUrl: String, manifest: AddonManifest) {
        manifests[baseUrl] = CacheEntry(manifest, System.currentTimeMillis() + MANIFEST_TTL_MS)
    }

    fun invalidateManifest(baseUrl: String) {
        manifests.remove(baseUrl)
    }

    fun getSearch(key: String): List<AddonSearchTrack>? =
        searches[key]?.takeIf { System.currentTimeMillis() < it.expiresAtMs }?.value

    fun putSearch(key: String, tracks: List<AddonSearchTrack>) {
        searches[key] = CacheEntry(tracks, System.currentTimeMillis() + SEARCH_TTL_MS)
    }

    fun getStream(key: String): ResolvedStream? {
        val entry = streams[key] ?: return null
        val now = System.currentTimeMillis()
        if (now >= entry.expiresAtMs || isSignedUrlExpired(entry.value.uri, now)) {
            streams.remove(key)
            return null
        }
        return entry.value
    }

    fun putStream(key: String, stream: ResolvedStream, noStore: Boolean = false) {
        if (noStore || isSignedUrlExpired(stream.uri, System.currentTimeMillis())) return
        streams[key] = CacheEntry(stream, System.currentTimeMillis() + STREAM_TTL_MS)
    }

    private fun isSignedUrlExpired(rawUrl: String, nowMs: Long): Boolean {
        val query = rawUrl.substringAfter('?', "")
        if (query.isBlank()) return false
        val params = query.split('&').mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            val k = part.substring(0, idx).lowercase()
            val v = runCatching { URLDecoder.decode(part.substring(idx + 1), "UTF-8") }.getOrDefault("")
            k to v
        }.toMap()
        val expSec = (params["expires"] ?: params["exp"] ?: params["x-amz-expires"])?.toLongOrNull()
        if (expSec != null && expSec > 1_000_000_000L && expSec * 1000L <= nowMs + 15_000L) {
            return true
        }
        return false
    }
}
