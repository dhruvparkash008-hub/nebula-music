package com.auramusic.app

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_settings")

object AuraSettingsDataStore {

    // ── Keys ──────────────────────────────────────────────────────────────────
    private val KEY_WIFI_QUALITY      = stringPreferencesKey("aura_wifi_quality")
    private val KEY_CELLULAR_QUALITY  = stringPreferencesKey("aura_cellular_quality")
    private val KEY_DOLBY_ATMOS       = booleanPreferencesKey("aura_dolby_atmos")
    private val KEY_OUTPUT_PCM        = intPreferencesKey("aura_output_pcm")
    private val KEY_CROSSFADE         = floatPreferencesKey("aura_crossfade_sec")
    private val KEY_SMART_FADE        = booleanPreferencesKey("aura_smart_fade")
    private val KEY_SKIP_SILENCE      = booleanPreferencesKey("aura_skip_silence")
    private val KEY_LOUD_NORM         = booleanPreferencesKey("aura_loud_norm")
    private val KEY_PREFER_USB_DAC    = booleanPreferencesKey("aura_prefer_usb_dac")
    private val KEY_THEME_MODE        = stringPreferencesKey("aura_theme_mode")
    private val KEY_APP_FONT          = stringPreferencesKey("aura_app_font")
    private val KEY_LIQUID_GLASS      = booleanPreferencesKey("aura_liquid_glass")
    private val KEY_FULL_BLEED        = booleanPreferencesKey("aura_full_bleed")
    private val KEY_REDUCE_ANIM       = booleanPreferencesKey("aura_reduce_anim")
    private val KEY_ANIMATED_CANVAS   = booleanPreferencesKey("aura_animated_canvas")
    private val KEY_CANVAS_CELLULAR   = booleanPreferencesKey("aura_canvas_cellular")
    private val KEY_DOWNLOAD_QUALITY  = stringPreferencesKey("aura_download_quality")
    private val KEY_WIFI_ONLY_DL      = booleanPreferencesKey("aura_wifi_only_dl")
    private val KEY_SYNC_PLAYLISTS    = booleanPreferencesKey("aura_sync_playlists")
    private val KEY_DOWNLOAD_LIKED    = booleanPreferencesKey("aura_download_liked")
    private val KEY_LASTFM_ENABLED    = booleanPreferencesKey("aura_lastfm_enabled")
    private val KEY_LASTFM_USERNAME   = stringPreferencesKey("aura_lastfm_username")
    private val KEY_LBZ_ENABLED       = booleanPreferencesKey("aura_lbz_enabled")
    private val KEY_SYNCED_LYRICS     = booleanPreferencesKey("aura_synced_lyrics")
    private val KEY_LYRICS_BLUR       = booleanPreferencesKey("aura_lyrics_blur")
    private val KEY_HIDE_VOL_BAR      = booleanPreferencesKey("aura_hide_vol_bar")
    private val KEY_STOP_TASK_REMOVED = booleanPreferencesKey("aura_stop_task_removed")
    private val KEY_NERD_STATS        = booleanPreferencesKey("aura_nerd_stats")
    private val KEY_GLASS_BLUR_RADIUS = floatPreferencesKey("aura_glass_blur_radius")
    private val KEY_GLASS_LENS_HEIGHT = floatPreferencesKey("aura_glass_lens_height")
    private val KEY_GLASS_LENS_AMOUNT = floatPreferencesKey("aura_glass_lens_amount")
    private val KEY_GLASS_OPACITY     = floatPreferencesKey("aura_glass_opacity")
    private val KEY_GLASS_CHROMATIC   = booleanPreferencesKey("aura_glass_chromatic")
    private val KEY_GLASS_DEPTH       = booleanPreferencesKey("aura_glass_depth")
    private val KEY_GLASS_PLAYER      = booleanPreferencesKey("aura_glass_player")
    private val KEY_GLASS_MINIPLAYER  = booleanPreferencesKey("aura_glass_miniplayer")
    private val KEY_GLASS_NAVBAR      = booleanPreferencesKey("aura_glass_navbar")
    private val KEY_GLASS_VIBRANCY    = floatPreferencesKey("aura_glass_vibrancy")
    private val KEY_GLASS_TINT_COLOR  = intPreferencesKey("aura_glass_tint_color")
    private val KEY_GLASS_TEXT_COLOR  = intPreferencesKey("aura_glass_text_color")

    // ── Readers ───────────────────────────────────────────────────────────────
    fun wifiQuality(ctx: Context): Flow<String>   = ctx.settingsDataStore.data.map { it[KEY_WIFI_QUALITY] ?: "Lossless" }
    fun cellularQuality(ctx: Context): Flow<String> = ctx.settingsDataStore.data.map { it[KEY_CELLULAR_QUALITY] ?: "High" }
    fun dolbyAtmos(ctx: Context): Flow<Boolean>   = ctx.settingsDataStore.data.map { it[KEY_DOLBY_ATMOS] ?: false }
    fun outputPcm(ctx: Context): Flow<Int>        = ctx.settingsDataStore.data.map { it[KEY_OUTPUT_PCM] ?: 0 }
    fun crossfadeSeconds(ctx: Context): Flow<Float> = ctx.settingsDataStore.data.map { it[KEY_CROSSFADE] ?: 3f }
    fun smartFade(ctx: Context): Flow<Boolean>    = ctx.settingsDataStore.data.map { it[KEY_SMART_FADE] ?: false }
    fun skipSilence(ctx: Context): Flow<Boolean>  = ctx.settingsDataStore.data.map { it[KEY_SKIP_SILENCE] ?: false }
    fun loudNorm(ctx: Context): Flow<Boolean>     = ctx.settingsDataStore.data.map { it[KEY_LOUD_NORM] ?: true }
    fun preferUsbDac(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_PREFER_USB_DAC] ?: false }
    fun themeMode(ctx: Context): Flow<String>     = ctx.settingsDataStore.data.map { it[KEY_THEME_MODE] ?: "DARK" }
    fun appFont(ctx: Context): Flow<String>       = ctx.settingsDataStore.data.map { it[KEY_APP_FONT] ?: "OUTFIT" }
    fun liquidGlass(ctx: Context): Flow<Boolean>  = ctx.settingsDataStore.data.map { it[KEY_LIQUID_GLASS] ?: true }
    fun fullBleed(ctx: Context): Flow<Boolean>    = ctx.settingsDataStore.data.map { it[KEY_FULL_BLEED] ?: true }
    fun reduceAnim(ctx: Context): Flow<Boolean>   = ctx.settingsDataStore.data.map { it[KEY_REDUCE_ANIM] ?: false }
    fun animatedCanvas(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_ANIMATED_CANVAS] ?: true }
    fun canvasCellular(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_CANVAS_CELLULAR] ?: false }
    fun downloadQuality(ctx: Context): Flow<String> = ctx.settingsDataStore.data.map { it[KEY_DOWNLOAD_QUALITY] ?: "Lossless" }
    fun wifiOnlyDownloads(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_WIFI_ONLY_DL] ?: true }
    fun syncPlaylists(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_SYNC_PLAYLISTS] ?: false }
    fun downloadLiked(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_DOWNLOAD_LIKED] ?: false }
    fun lastfmEnabled(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_LASTFM_ENABLED] ?: false }
    fun lastfmUsername(ctx: Context): Flow<String> = ctx.settingsDataStore.data.map { it[KEY_LASTFM_USERNAME] ?: "" }
    fun lbzEnabled(ctx: Context): Flow<Boolean>   = ctx.settingsDataStore.data.map { it[KEY_LBZ_ENABLED] ?: false }
    fun syncedLyrics(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_SYNCED_LYRICS] ?: true }
    fun lyricsBlur(ctx: Context): Flow<Boolean>   = ctx.settingsDataStore.data.map { it[KEY_LYRICS_BLUR] ?: false }
    fun hideVolumeBar(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_HIDE_VOL_BAR] ?: false }
    fun stopTaskRemoved(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_STOP_TASK_REMOVED] ?: false }
    fun nerdStats(ctx: Context): Flow<Boolean>    = ctx.settingsDataStore.data.map { it[KEY_NERD_STATS] ?: false }
    fun glassBlurRadius(ctx: Context): Flow<Float> = ctx.settingsDataStore.data.map { it[KEY_GLASS_BLUR_RADIUS] ?: 8f }
    fun glassLensHeight(ctx: Context): Flow<Float> = ctx.settingsDataStore.data.map { it[KEY_GLASS_LENS_HEIGHT] ?: 0.55f }
    fun glassLensAmount(ctx: Context): Flow<Float> = ctx.settingsDataStore.data.map { it[KEY_GLASS_LENS_AMOUNT] ?: 0.6f }
    fun glassOpacity(ctx: Context): Flow<Float> = ctx.settingsDataStore.data.map { it[KEY_GLASS_OPACITY] ?: 0.10f }
    fun glassChromatic(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_GLASS_CHROMATIC] ?: true }
    fun glassDepth(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_GLASS_DEPTH] ?: true }
    fun glassPlayer(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_GLASS_PLAYER] ?: true }
    fun glassMiniPlayer(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_GLASS_MINIPLAYER] ?: true }
    fun glassNavBar(ctx: Context): Flow<Boolean> = ctx.settingsDataStore.data.map { it[KEY_GLASS_NAVBAR] ?: true }
    fun glassVibrancy(ctx: Context): Flow<Float> = ctx.settingsDataStore.data.map { it[KEY_GLASS_VIBRANCY] ?: 1.2f }
    fun glassTintColor(ctx: Context): Flow<Int> = ctx.settingsDataStore.data.map { it[KEY_GLASS_TINT_COLOR] ?: 0 }
    fun glassTextColor(ctx: Context): Flow<Int> = ctx.settingsDataStore.data.map { it[KEY_GLASS_TEXT_COLOR] ?: 0 }

    // ── Writers ───────────────────────────────────────────────────────────────
    suspend fun setWifiQuality(ctx: Context, v: String)      = ctx.settingsDataStore.edit { it[KEY_WIFI_QUALITY] = v }
    suspend fun setCellularQuality(ctx: Context, v: String)  = ctx.settingsDataStore.edit { it[KEY_CELLULAR_QUALITY] = v }
    suspend fun setDolbyAtmos(ctx: Context, v: Boolean)      = ctx.settingsDataStore.edit { it[KEY_DOLBY_ATMOS] = v }
    suspend fun setOutputPcm(ctx: Context, v: Int)           = ctx.settingsDataStore.edit { it[KEY_OUTPUT_PCM] = v }
    suspend fun setCrossfade(ctx: Context, v: Float)         = ctx.settingsDataStore.edit { it[KEY_CROSSFADE] = v }
    suspend fun setSmartFade(ctx: Context, v: Boolean)       = ctx.settingsDataStore.edit { it[KEY_SMART_FADE] = v }
    suspend fun setSkipSilence(ctx: Context, v: Boolean)     = ctx.settingsDataStore.edit { it[KEY_SKIP_SILENCE] = v }
    suspend fun setLoudNorm(ctx: Context, v: Boolean)        = ctx.settingsDataStore.edit { it[KEY_LOUD_NORM] = v }
    suspend fun setPreferUsbDac(ctx: Context, v: Boolean)    = ctx.settingsDataStore.edit { it[KEY_PREFER_USB_DAC] = v }
    suspend fun setThemeMode(ctx: Context, v: String)        = ctx.settingsDataStore.edit { it[KEY_THEME_MODE] = v }
    suspend fun setAppFont(ctx: Context, v: String)          = ctx.settingsDataStore.edit { it[KEY_APP_FONT] = v }
    suspend fun setLiquidGlass(ctx: Context, v: Boolean)     = ctx.settingsDataStore.edit { it[KEY_LIQUID_GLASS] = v }
    suspend fun setFullBleed(ctx: Context, v: Boolean)       = ctx.settingsDataStore.edit { it[KEY_FULL_BLEED] = v }
    suspend fun setReduceAnim(ctx: Context, v: Boolean)      = ctx.settingsDataStore.edit { it[KEY_REDUCE_ANIM] = v }
    suspend fun setAnimatedCanvas(ctx: Context, v: Boolean)  = ctx.settingsDataStore.edit { it[KEY_ANIMATED_CANVAS] = v }
    suspend fun setCanvasCellular(ctx: Context, v: Boolean)  = ctx.settingsDataStore.edit { it[KEY_CANVAS_CELLULAR] = v }
    suspend fun setDownloadQuality(ctx: Context, v: String)  = ctx.settingsDataStore.edit { it[KEY_DOWNLOAD_QUALITY] = v }
    suspend fun setWifiOnlyDownloads(ctx: Context, v: Boolean) = ctx.settingsDataStore.edit { it[KEY_WIFI_ONLY_DL] = v }
    suspend fun setSyncPlaylists(ctx: Context, v: Boolean)   = ctx.settingsDataStore.edit { it[KEY_SYNC_PLAYLISTS] = v }
    suspend fun setDownloadLiked(ctx: Context, v: Boolean)   = ctx.settingsDataStore.edit { it[KEY_DOWNLOAD_LIKED] = v }
    suspend fun setLastfmEnabled(ctx: Context, v: Boolean)   = ctx.settingsDataStore.edit { it[KEY_LASTFM_ENABLED] = v }
    suspend fun setLastfmUsername(ctx: Context, v: String)   = ctx.settingsDataStore.edit { it[KEY_LASTFM_USERNAME] = v }
    suspend fun setLbzEnabled(ctx: Context, v: Boolean)      = ctx.settingsDataStore.edit { it[KEY_LBZ_ENABLED] = v }
    suspend fun setSyncedLyrics(ctx: Context, v: Boolean)    = ctx.settingsDataStore.edit { it[KEY_SYNCED_LYRICS] = v }
    suspend fun setLyricsBlur(ctx: Context, v: Boolean)      = ctx.settingsDataStore.edit { it[KEY_LYRICS_BLUR] = v }
    suspend fun setHideVolumeBar(ctx: Context, v: Boolean)   = ctx.settingsDataStore.edit { it[KEY_HIDE_VOL_BAR] = v }
    suspend fun setStopTaskRemoved(ctx: Context, v: Boolean) = ctx.settingsDataStore.edit { it[KEY_STOP_TASK_REMOVED] = v }
    suspend fun setNerdStats(ctx: Context, v: Boolean)       = ctx.settingsDataStore.edit { it[KEY_NERD_STATS] = v }
    suspend fun setGlassBlurRadius(ctx: Context, v: Float)   = ctx.settingsDataStore.edit { it[KEY_GLASS_BLUR_RADIUS] = v }
    suspend fun setGlassLensHeight(ctx: Context, v: Float)   = ctx.settingsDataStore.edit { it[KEY_GLASS_LENS_HEIGHT] = v }
    suspend fun setGlassLensAmount(ctx: Context, v: Float)   = ctx.settingsDataStore.edit { it[KEY_GLASS_LENS_AMOUNT] = v }
    suspend fun setGlassOpacity(ctx: Context, v: Float)      = ctx.settingsDataStore.edit { it[KEY_GLASS_OPACITY] = v }
    suspend fun setGlassChromatic(ctx: Context, v: Boolean)  = ctx.settingsDataStore.edit { it[KEY_GLASS_CHROMATIC] = v }
    suspend fun setGlassDepth(ctx: Context, v: Boolean)      = ctx.settingsDataStore.edit { it[KEY_GLASS_DEPTH] = v }
    suspend fun setGlassPlayer(ctx: Context, v: Boolean)     = ctx.settingsDataStore.edit { it[KEY_GLASS_PLAYER] = v }
    suspend fun setGlassMiniPlayer(ctx: Context, v: Boolean) = ctx.settingsDataStore.edit { it[KEY_GLASS_MINIPLAYER] = v }
    suspend fun setGlassNavBar(ctx: Context, v: Boolean)     = ctx.settingsDataStore.edit { it[KEY_GLASS_NAVBAR] = v }
    suspend fun setGlassVibrancy(ctx: Context, v: Float)     = ctx.settingsDataStore.edit { it[KEY_GLASS_VIBRANCY] = v }
    suspend fun setGlassTintColor(ctx: Context, v: Int)      = ctx.settingsDataStore.edit { it[KEY_GLASS_TINT_COLOR] = v }
    suspend fun setGlassTextColor(ctx: Context, v: Int)      = ctx.settingsDataStore.edit { it[KEY_GLASS_TEXT_COLOR] = v }
}
