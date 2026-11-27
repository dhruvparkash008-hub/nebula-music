package com.auramusic.app

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auramusic.core.model.UiCustomizationConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.uiConfigDataStore by preferencesDataStore(name = "aura_ui_customization")

@Singleton
class UiCustomizationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    private val configKey = stringPreferencesKey("ui_config_json")

    val config: Flow<UiCustomizationConfig> = context.uiConfigDataStore.data.map { prefs ->
        prefs[configKey]?.let { raw ->
            runCatching { json.decodeFromString<UiCustomizationConfig>(raw) }.getOrNull()
        } ?: UiCustomizationConfig()
    }

    suspend fun update(transform: (UiCustomizationConfig) -> UiCustomizationConfig) {
        context.uiConfigDataStore.edit { prefs ->
            val current = prefs[configKey]?.let { raw ->
                runCatching { json.decodeFromString<UiCustomizationConfig>(raw) }.getOrNull()
            } ?: UiCustomizationConfig()
            prefs[configKey] = json.encodeToString(transform(current))
        }
    }
}
