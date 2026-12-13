package com.auramusic.core.network.addons

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auramusic.core.model.MusicAddon
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.addonsRepoDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_addons"
)

@Serializable
data class AddonRecord(
    val addon: MusicAddon,
    val manifest: AddonManifest? = null,
    val healthStatus: AddonHealthStatus = AddonHealthStatus.UNKNOWN,
    val lastConnectedMs: Long? = null,
    val lastError: String? = null
)

@Singleton
class AddonRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val validator: AddonValidator,
    private val cache: AddonCache,
    private val json: Json
) {
    private object Keys {
        val ADDONS_JSON = stringPreferencesKey("addons_json")
        val RECORDS_JSON = stringPreferencesKey("addon_records_json")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val records: StateFlow<List<AddonRecord>> = context.addonsRepoDataStore.data
        .map { prefs -> decodeRecords(prefs) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val addons: StateFlow<List<MusicAddon>> = records
        .map { list -> list.map { it.addon }.sortedBy { it.priority } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    suspend fun getSnapshotRecords(): List<AddonRecord> = withContext(Dispatchers.IO) {
        decodeRecords(context.addonsRepoDataStore.data.first())
    }

    suspend fun addAddon(
        rawUrl: String,
        customName: String? = null,
        description: String = "",
        supportsLossless: Boolean = true
    ): AddonValidationResult = withContext(Dispatchers.IO) {
        val validation = validator.discoverAndValidate(rawUrl, forceRefresh = true)
        val normalizedUrl = validator.normalizeBaseUrl(rawUrl)
        if (normalizedUrl.isBlank()) {
            return@withContext AddonValidationResult.Invalid(
                "Addon URL cannot be empty.",
                AddonHealthStatus.UNAVAILABLE
            )
        }

        val (manifest, health, error) = when (validation) {
            is AddonValidationResult.Valid -> Triple(validation.manifest, AddonHealthStatus.HEALTHY, null)
            is AddonValidationResult.Invalid -> Triple(null, validation.healthStatus, validation.reason)
        }

        val resolvedName = customName?.trim()?.takeIf { it.isNotBlank() }
            ?: manifest?.name?.takeIf { it.isNotBlank() }
            ?: "Custom Addon"
        val resolvedDesc = description.trim().ifBlank {
            manifest?.description?.takeIf { it.isNotBlank() }
                ?: if (manifest != null) "v${manifest.version} • ${manifest.resources.joinToString(", ")}" else "Custom endpoint"
        }

        context.addonsRepoDataStore.edit { prefs ->
            val current = decodeRecords(prefs).toMutableList()
            val nextPriority = (current.maxOfOrNull { it.addon.priority } ?: -1) + 1
            val record = AddonRecord(
                addon = MusicAddon(
                    id = manifest?.id?.takeIf { id -> current.none { it.addon.id == id } } ?: "addon_${UUID.randomUUID()}",
                    name = resolvedName,
                    description = resolvedDesc,
                    endpointUrl = normalizedUrl,
                    supportsLossless = supportsLossless,
                    enabled = true,
                    priority = nextPriority
                ),
                manifest = manifest,
                healthStatus = health,
                lastConnectedMs = if (manifest != null) System.currentTimeMillis() else null,
                lastError = error
            )
            current.add(record)
            saveRecords(prefs, current)
        }
        validation
    }

    suspend fun toggleAddon(id: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        context.addonsRepoDataStore.edit { prefs ->
            val updated = decodeRecords(prefs).map { rec ->
                if (rec.addon.id == id) rec.copy(addon = rec.addon.copy(enabled = enabled)) else rec
            }
            saveRecords(prefs, updated)
        }
    }

    suspend fun removeAddon(id: String) = withContext(Dispatchers.IO) {
        context.addonsRepoDataStore.edit { prefs ->
            val updated = decodeRecords(prefs)
                .filterNot { it.addon.id == id }
                .mapIndexed { idx, rec -> rec.copy(addon = rec.addon.copy(priority = idx)) }
            saveRecords(prefs, updated)
        }
    }

    suspend fun moveAddonPriority(fromIndex: Int, toIndex: Int) = withContext(Dispatchers.IO) {
        context.addonsRepoDataStore.edit { prefs ->
            val list = decodeRecords(prefs).sortedBy { it.addon.priority }.toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return@edit
            val moved = list.removeAt(fromIndex)
            list.add(toIndex, moved)
            val reindexed = list.mapIndexed { idx, rec -> rec.copy(addon = rec.addon.copy(priority = idx)) }
            saveRecords(prefs, reindexed)
        }
    }

    suspend fun testAndRefreshManifest(id: String): AddonValidationResult = withContext(Dispatchers.IO) {
        val current = getSnapshotRecords().firstOrNull { it.addon.id == id }
            ?: return@withContext AddonValidationResult.Invalid("Addon not found.", AddonHealthStatus.UNAVAILABLE)
        cache.invalidateManifest(current.addon.endpointUrl)
        val validation = validator.discoverAndValidate(current.addon.endpointUrl, forceRefresh = true)
        context.addonsRepoDataStore.edit { prefs ->
            val updated = decodeRecords(prefs).map { rec ->
                if (rec.addon.id != id) rec
                else when (validation) {
                    is AddonValidationResult.Valid -> rec.copy(
                        manifest = validation.manifest,
                        healthStatus = AddonHealthStatus.HEALTHY,
                        lastConnectedMs = System.currentTimeMillis(),
                        lastError = null
                    )
                    is AddonValidationResult.Invalid -> rec.copy(
                        healthStatus = validation.healthStatus,
                        lastError = validation.reason
                    )
                }
            }
            saveRecords(prefs, updated)
        }
        validation
    }

    suspend fun updateHealth(id: String, status: AddonHealthStatus, error: String? = null) {
        withContext(Dispatchers.IO) {
            context.addonsRepoDataStore.edit { prefs ->
                val updated = decodeRecords(prefs).map { rec ->
                    if (rec.addon.id != id) rec
                    else rec.copy(
                        healthStatus = status,
                        lastConnectedMs = if (status == AddonHealthStatus.HEALTHY) System.currentTimeMillis() else rec.lastConnectedMs,
                        lastError = error
                    )
                }
                saveRecords(prefs, updated)
            }
        }
    }

    private fun decodeRecords(prefs: Preferences): List<AddonRecord> {
        val rawRecords = prefs[Keys.RECORDS_JSON]
        if (!rawRecords.isNullOrBlank()) {
            val parsed = runCatching { json.decodeFromString<List<AddonRecord>>(rawRecords) }.getOrNull()
            if (parsed != null) return parsed.sortedBy { it.addon.priority }
        }
        val legacyRaw = prefs[Keys.ADDONS_JSON]
        if (!legacyRaw.isNullOrBlank()) {
            val legacy = runCatching { json.decodeFromString<List<MusicAddon>>(legacyRaw) }.getOrDefault(emptyList())
            return legacy.sortedBy { it.priority }.map { AddonRecord(addon = it) }
        }
        return emptyList()
    }

    private fun saveRecords(prefs: androidx.datastore.preferences.core.MutablePreferences, records: List<AddonRecord>) {
        prefs[Keys.RECORDS_JSON] = json.encodeToString(records)
        prefs[Keys.ADDONS_JSON] = json.encodeToString(records.map { it.addon })
    }
}
