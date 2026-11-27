package com.auramusic.core.audio

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auramusic.core.model.AudioQuality
import com.auramusic.core.model.OutputMode
import com.auramusic.core.model.SoundConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.soundConfigDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_sound_config"
)

@Singleton
class SoundConfigRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val soundConfig: Flow<SoundConfig> = context.soundConfigDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs.toSoundConfig() }

    suspend fun updateConfig(transform: (SoundConfig) -> SoundConfig) {
        context.soundConfigDataStore.edit { prefs ->
            val updated = transform(prefs.toSoundConfig())
            prefs.writeSoundConfig(updated)
        }
    }

    suspend fun setOutputMode(mode: OutputMode) = updateConfig {
        it.copy(outputMode = mode)
    }

    suspend fun setWifiQuality(quality: AudioQuality) = updateConfig {
        it.copy(wifiQuality = quality)
    }

    suspend fun setMobileDataQuality(quality: AudioQuality) = updateConfig {
        it.copy(mobileDataQuality = quality)
    }

    suspend fun setGaplessPlayback(enabled: Boolean) = updateConfig {
        it.copy(gaplessPlayback = enabled)
    }

    suspend fun setCrossfadeSeconds(seconds: Float) = updateConfig {
        it.copy(crossfadeSeconds = seconds.coerceIn(0f, 12f))
    }

    suspend fun setSkipSilence(enabled: Boolean) = updateConfig {
        it.copy(skipSilence = enabled)
    }

    suspend fun setLoudnessNormalization(enabled: Boolean) = updateConfig {
        it.copy(loudnessNormalization = enabled)
    }

    suspend fun setEqEnabled(enabled: Boolean) = updateConfig {
        it.copy(eqEnabled = enabled)
    }

    suspend fun applyEqPreset(presetName: String) {
        val bands = EQ_PRESETS[presetName] ?: return
        updateConfig {
            it.copy(
                eqEnabled = true,
                eqPresetName = presetName,
                eqBandsMb = bands
            )
        }
    }

    suspend fun setEqBand(bandIndex: Int, gainMb: Int) {
        if (bandIndex !in 0 until BAND_COUNT) return
        val clamped = gainMb.coerceIn(MIN_EQ_MB, MAX_EQ_MB)
        updateConfig { current ->
            val mutable = current.eqBandsMb.toMutableList()
            while (mutable.size < BAND_COUNT) mutable.add(0)
            mutable[bandIndex] = clamped
            current.copy(
                eqEnabled = true,
                eqPresetName = "Custom",
                eqBandsMb = mutable.take(BAND_COUNT)
            )
        }
    }

    suspend fun setBassBoostStrength(strength: Int) = updateConfig {
        it.copy(bassBoostStrength = strength.coerceIn(0, 1000))
    }

    suspend fun setVirtualizerStrength(strength: Int) = updateConfig {
        it.copy(virtualizerStrength = strength.coerceIn(0, 1000))
    }

    suspend fun setPreCacheUpcomingCount(count: Int) = updateConfig {
        it.copy(preCacheUpcomingCount = count.coerceIn(0, 10))
    }

    private fun Preferences.toSoundConfig(): SoundConfig {
        val default = SoundConfig()
        val outputMode = this[KEY_OUTPUT_MODE]
            ?.let { name -> OutputMode.entries.firstOrNull { it.name == name } }
            ?: default.outputMode
        val wifiQuality = this[KEY_WIFI_QUALITY]
            ?.let { name -> AudioQuality.entries.firstOrNull { it.name == name } }
            ?: default.wifiQuality
        val mobileDataQuality = this[KEY_MOBILE_DATA_QUALITY]
            ?.let { name -> AudioQuality.entries.firstOrNull { it.name == name } }
            ?: default.mobileDataQuality

        val parsedBands = this[KEY_EQ_BANDS_MB]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull()?.coerceIn(MIN_EQ_MB, MAX_EQ_MB) }
            ?.let { list ->
                if (list.size >= BAND_COUNT) list.take(BAND_COUNT)
                else list + List(BAND_COUNT - list.size) { 0 }
            }
            ?: default.eqBandsMb

        return SoundConfig(
            outputMode = outputMode,
            wifiQuality = wifiQuality,
            mobileDataQuality = mobileDataQuality,
            gaplessPlayback = this[KEY_GAPLESS_PLAYBACK] ?: default.gaplessPlayback,
            crossfadeSeconds = (this[KEY_CROSSFADE_SECONDS] ?: default.crossfadeSeconds).coerceIn(0f, 12f),
            skipSilence = this[KEY_SKIP_SILENCE] ?: default.skipSilence,
            loudnessNormalization = this[KEY_LOUDNESS_NORMALIZATION] ?: default.loudnessNormalization,
            eqEnabled = this[KEY_EQ_ENABLED] ?: default.eqEnabled,
            eqPresetName = this[KEY_EQ_PRESET_NAME] ?: default.eqPresetName,
            eqBandsMb = parsedBands,
            bassBoostStrength = (this[KEY_BASS_BOOST_STRENGTH] ?: default.bassBoostStrength).coerceIn(0, 1000),
            virtualizerStrength = (this[KEY_VIRTUALIZER_STRENGTH] ?: default.virtualizerStrength).coerceIn(0, 1000),
            preCacheUpcomingCount = (this[KEY_PRE_CACHE_UPCOMING_COUNT] ?: default.preCacheUpcomingCount).coerceIn(0, 10)
        )
    }

    private fun androidx.datastore.preferences.core.MutablePreferences.writeSoundConfig(config: SoundConfig) {
        this[KEY_OUTPUT_MODE] = config.outputMode.name
        this[KEY_WIFI_QUALITY] = config.wifiQuality.name
        this[KEY_MOBILE_DATA_QUALITY] = config.mobileDataQuality.name
        this[KEY_GAPLESS_PLAYBACK] = config.gaplessPlayback
        this[KEY_CROSSFADE_SECONDS] = config.crossfadeSeconds
        this[KEY_SKIP_SILENCE] = config.skipSilence
        this[KEY_LOUDNESS_NORMALIZATION] = config.loudnessNormalization
        this[KEY_EQ_ENABLED] = config.eqEnabled
        this[KEY_EQ_PRESET_NAME] = config.eqPresetName
        this[KEY_EQ_BANDS_MB] = config.eqBandsMb
            .take(BAND_COUNT)
            .joinToString(",") { it.coerceIn(MIN_EQ_MB, MAX_EQ_MB).toString() }
        this[KEY_BASS_BOOST_STRENGTH] = config.bassBoostStrength.coerceIn(0, 1000)
        this[KEY_VIRTUALIZER_STRENGTH] = config.virtualizerStrength.coerceIn(0, 1000)
        this[KEY_PRE_CACHE_UPCOMING_COUNT] = config.preCacheUpcomingCount.coerceIn(0, 10)
    }

    companion object {
        const val BAND_COUNT = 10
        const val MIN_EQ_MB = -1200
        const val MAX_EQ_MB = 1200

        /** Standard ISO 10-band center frequencies in Hz */
        val BAND_FREQUENCIES_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

        /** Built-in 10-band EQ presets (millibels, -1200 to +1200) */
        val EQ_PRESETS: Map<String, List<Int>> = linkedMapOf(
            "Flat" to listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
            "Bass Boost" to listOf(600, 500, 400, 200, 0, 0, 0, 0, 0, 0),
            "Vocal" to listOf(-200, -100, 0, 200, 400, 500, 400, 200, 0, -100),
            "Apple Electronic" to listOf(450, 400, 150, 0, -200, 200, 100, 150, 400, 450),
            "Studio Reference" to listOf(100, 50, 0, -50, 0, 50, 100, 150, 100, 50),
            "Rock" to listOf(500, 400, 250, 100, -100, -50, 150, 300, 400, 450),
            "Jazz" to listOf(350, 250, 100, 150, -100, -100, 50, 200, 300, 350)
        )

        private val KEY_OUTPUT_MODE = stringPreferencesKey("output_mode")
        private val KEY_WIFI_QUALITY = stringPreferencesKey("wifi_quality")
        private val KEY_MOBILE_DATA_QUALITY = stringPreferencesKey("mobile_data_quality")
        private val KEY_GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        private val KEY_CROSSFADE_SECONDS = floatPreferencesKey("crossfade_seconds")
        private val KEY_SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        private val KEY_LOUDNESS_NORMALIZATION = booleanPreferencesKey("loudness_normalization")
        private val KEY_EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        private val KEY_EQ_PRESET_NAME = stringPreferencesKey("eq_preset_name")
        private val KEY_EQ_BANDS_MB = stringPreferencesKey("eq_bands_mb")
        private val KEY_BASS_BOOST_STRENGTH = intPreferencesKey("bass_boost_strength")
        private val KEY_VIRTUALIZER_STRENGTH = intPreferencesKey("virtualizer_strength")
        private val KEY_PRE_CACHE_UPCOMING_COUNT = intPreferencesKey("pre_cache_upcoming_count")
    }
}
