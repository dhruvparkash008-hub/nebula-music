package com.auramusic.core.network

import com.auramusic.core.model.Track
import com.auramusic.core.network.addons.AddonCache
import com.auramusic.core.network.addons.AddonManifest
import com.auramusic.core.network.addons.AddonManifestSetting
import com.auramusic.core.network.addons.AddonManifestSettingOption
import com.auramusic.core.network.addons.AddonSearchEngine
import com.auramusic.core.network.addons.AddonSearchTrack
import com.auramusic.core.network.addons.AddonValidator
import com.auramusic.core.network.addons.BitChordProtocolAdapter
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NebulaOverhaulTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val cache = AddonCache()
    private val validator = AddonValidator(HttpClient(OkHttp), json, cache)
    private val searchEngine = AddonSearchEngine()

    @Test
    fun validatorNormalizesRootAndManifestUrls() {
        assertEquals(
            "https://lossless-extension-snowy-iota.vercel.app",
            validator.normalizeBaseUrl("https://lossless-extension-snowy-iota.vercel.app/")
        )
        assertEquals(
            "https://lossless-extension-snowy-iota.vercel.app",
            validator.normalizeBaseUrl("https://lossless-extension-snowy-iota.vercel.app/manifest.json")
        )
        assertEquals(
            "https://example.com",
            validator.normalizeBaseUrl("example.com")
        )
        assertTrue(validator.isSafeEndpointUrl("https://lossless-extension-snowy-iota.vercel.app"))
        assertFalse(validator.isSafeEndpointUrl("ftp://example.com/file"))
    }

    @Test
    fun manifestParsesSearchStreamAndQualityOptions() {
        val manifest = json.decodeFromString<AddonManifest>(
            """
            {
              "id": "com.echomusic.lossless",
              "name": "Lossless",
              "version": "1.0.0",
              "resources": ["search", "stream"],
              "settings": [
                {
                  "key": "quality",
                  "type": "select",
                  "default": "lossless",
                  "options": [
                    {"label": "Lossless", "value": "lossless"},
                    {"label": "High", "value": "high"}
                  ]
                }
              ]
            }
            """.trimIndent()
        )
        assertTrue(manifest.supportsSearchAndStream())
        assertEquals(listOf("lossless", "high"), manifest.supportedQualityValues())
    }

    @Test
    fun addonSearchEnginePrefersOriginalStarboyOverRemixAndLongVideo() {
        val target = Track(
            id = "ytm_starboy",
            title = "Starboy",
            artist = "The Weeknd, Daft Punk",
            album = "Starboy",
            durationMs = 230_000L
        )
        val candidates = listOf(
            AddonSearchTrack(
                id = "remix_1",
                title = "Starboy (Kygo Remix)",
                artist = "The Weeknd, Daft Punk",
                duration = 245,
                format = "flac",
                audioQuality = "LOSSLESS"
            ),
            AddonSearchTrack(
                id = "video_1",
                title = "Starboy (Official Music Video)",
                artist = "The Weeknd, Daft Punk",
                duration = 267,
                format = "flac",
                audioQuality = "LOSSLESS"
            ),
            AddonSearchTrack(
                id = "studio_1",
                title = "Starboy",
                artist = "The Weeknd, Daft Punk",
                album = "Starboy",
                duration = 230,
                format = "flac",
                audioQuality = "LOSSLESS"
            )
        )
        val best = searchEngine.pickBestMatch(target, candidates)
        assertNotNull(best)
        assertEquals("studio_1", best?.track?.id)
    }

    @Test
    fun addonSearchEngineRejectsUnrelatedRecording() {
        val target = Track(
            id = "ytm_starboy",
            title = "Starboy",
            artist = "The Weeknd, Daft Punk",
            durationMs = 230_000L
        )
        val unrelated = listOf(
            AddonSearchTrack(
                id = "wrong_1",
                title = "Completely Different Song",
                artist = "Another Artist",
                duration = 180,
                format = "flac"
            )
        )
        assertNull(searchEngine.pickBestMatch(target, unrelated))
    }

    @Test
    fun protocolAdapterParsesFormatFieldInStreamPayload() {
        val adapter = BitChordProtocolAdapter(HttpClient(OkHttp), json, cache, validator)
        val payload = adapter.parseStreamPayload(
            """{"url":"https://tracks.monochrome.st/track/154008195755413504","format":"flac","quality":"LOSSLESS","manifest":"none","encrypted":false}"""
        )
        assertNotNull(payload)
        assertEquals("flac", payload?.codec)
        assertEquals("flac", payload?.container)
        assertFalse(payload?.encrypted ?: true)
    }
}
