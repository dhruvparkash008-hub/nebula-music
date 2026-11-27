package com.auramusic.core.network

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auramusic.core.model.IntegrationsConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.integrationsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_integrations"
)

/**
 * Persists [IntegrationsConfig] in DataStore (`aura_integrations`) and exposes
 * a hot [StateFlow] for scrobbling, self-hosted media servers, and playback automation.
 */
@Singleton
class IntegrationsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    private object Keys {
        val CONFIG_JSON = stringPreferencesKey("integrations_config_json")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val config: StateFlow<IntegrationsConfig> = context.integrationsDataStore.data
        .map { prefs -> decodeConfig(prefs[Keys.CONFIG_JSON]) }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = IntegrationsConfig()
        )

    suspend fun update(transform: (IntegrationsConfig) -> IntegrationsConfig) {
        withContext(Dispatchers.IO) {
            context.integrationsDataStore.edit { prefs ->
                val current = decodeConfig(prefs[Keys.CONFIG_JSON])
                prefs[Keys.CONFIG_JSON] = json.encodeToString(transform(current))
            }
        }
    }

    private fun decodeConfig(raw: String?): IntegrationsConfig {
        if (raw.isNullOrBlank()) return IntegrationsConfig()
        return runCatching { json.decodeFromString<IntegrationsConfig>(raw) }
            .getOrDefault(IntegrationsConfig())
    }
}
