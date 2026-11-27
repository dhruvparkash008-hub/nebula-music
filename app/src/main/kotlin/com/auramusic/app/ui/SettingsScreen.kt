package com.auramusic.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.auramusic.app.AuraSettingsDataStore
import com.auramusic.core.model.ArtworkStyle
import com.auramusic.core.model.AudioQuality
import com.auramusic.core.model.AuraFontPreset
import com.auramusic.core.model.AuraThemePreset
import com.auramusic.core.model.ConnectedAccountsState
import com.auramusic.core.model.IntegrationsConfig
import com.auramusic.core.model.MusicAddon
import com.auramusic.core.model.OutputMode
import com.auramusic.core.model.QuickLiquidMaterial
import com.auramusic.core.model.SoundConfig
import com.auramusic.core.model.UiCustomizationConfig
import com.auramusic.core.ui.components.AuraSearchField
import com.auramusic.core.ui.components.IosSwitch
import com.auramusic.core.ui.components.PillSegmentedControl
import com.auramusic.core.ui.components.SearchableSettingsGroup
import com.auramusic.core.ui.components.SettingsPageTitle
import com.auramusic.core.ui.components.SettingsRow
import com.auramusic.core.ui.components.SettingsSearch
import com.auramusic.core.ui.components.SettingsSubRow
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    soundConfig: SoundConfig,
    uiConfig: UiCustomizationConfig,
    integrationsConfig: IntegrationsConfig,
    addons: List<MusicAddon>,
    accountsState: ConnectedAccountsState,
    onBack: () -> Unit,
    onUpdateUiConfig: ((UiCustomizationConfig) -> UiCustomizationConfig) -> Unit,
    onUpdateIntegrations: ((IntegrationsConfig) -> IntegrationsConfig) -> Unit,
    onAddAddon: (String, String, String, Boolean) -> Unit,
    onToggleAddon: (String, Boolean) -> Unit,
    onRemoveAddon: (String) -> Unit,
    onOutputModeChange: (OutputMode) -> Unit,
    onWifiQualityChange: (AudioQuality) -> Unit,
    onMobileDataQualityChange: (AudioQuality) -> Unit,
    onCrossfadeChange: (Float) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onSkipSilenceChange: (Boolean) -> Unit,
    onLoudnessChange: (Boolean) -> Unit,
    onEqEnabledChange: (Boolean) -> Unit,
    onEqPresetSelect: (String) -> Unit,
    onEqBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onPreCacheCountChange: (Int) -> Unit,
    onConnectYoutubeMusic: (String, String) -> Unit,
    onDisconnectYoutubeMusic: () -> Unit,
    onConnectSpotify: (String) -> Unit,
    onSyncSpotify: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    bottomInsetPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(bottom = 110.dp),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // DataStore-backed Echo + BitChord settings
    val dolbyAtmos by AuraSettingsDataStore.dolbyAtmos(context).collectAsState(initial = false)
    val outputPcmIndex by AuraSettingsDataStore.outputPcm(context).collectAsState(initial = 0)
    val preferUsbDac by AuraSettingsDataStore.preferUsbDac(context).collectAsState(initial = false)
    val smartFade by AuraSettingsDataStore.smartFade(context).collectAsState(initial = false)
    val hideVolumeBar by AuraSettingsDataStore.hideVolumeBar(context).collectAsState(initial = false)
    val stopOnTaskRemoved by AuraSettingsDataStore.stopTaskRemoved(context).collectAsState(initial = false)
    val liquidGlass by AuraSettingsDataStore.liquidGlass(context).collectAsState(initial = true)
    val fullBleed by AuraSettingsDataStore.fullBleed(context).collectAsState(initial = true)
    val glassBlurRadius by AuraSettingsDataStore.glassBlurRadius(context).collectAsState(initial = 12f)
    val glassLensHeight by AuraSettingsDataStore.glassLensHeight(context).collectAsState(initial = 0.5f)
    val glassLensAmount by AuraSettingsDataStore.glassLensAmount(context).collectAsState(initial = 0.5f)
    val glassOpacity by AuraSettingsDataStore.glassOpacity(context).collectAsState(initial = 0.34f)
    val glassChromatic by AuraSettingsDataStore.glassChromatic(context).collectAsState(initial = true)
    val glassDepth by AuraSettingsDataStore.glassDepth(context).collectAsState(initial = true)
    val glassPlayer by AuraSettingsDataStore.glassPlayer(context).collectAsState(initial = true)
    val glassMiniPlayer by AuraSettingsDataStore.glassMiniPlayer(context).collectAsState(initial = true)
    val glassNavBar by AuraSettingsDataStore.glassNavBar(context).collectAsState(initial = true)
    val animatedCanvas by AuraSettingsDataStore.animatedCanvas(context).collectAsState(initial = true)
    val canvasOverCellular by AuraSettingsDataStore.canvasCellular(context).collectAsState(initial = false)
    val reduceAnim by AuraSettingsDataStore.reduceAnim(context).collectAsState(initial = false)
    val syncedLyrics by AuraSettingsDataStore.syncedLyrics(context).collectAsState(initial = true)
    val wifiOnlyDownloads by AuraSettingsDataStore.wifiOnlyDownloads(context).collectAsState(initial = true)
    val syncPlaylists by AuraSettingsDataStore.syncPlaylists(context).collectAsState(initial = false)
    val downloadLiked by AuraSettingsDataStore.downloadLiked(context).collectAsState(initial = false)
    val showNerdStats by AuraSettingsDataStore.nerdStats(context).collectAsState(initial = false)

    var showGoogleDialog by remember { mutableStateOf(false) }
    var showAddAddonDialog by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val search = SettingsSearch(searchQuery)
    val scrollState = rememberScrollState()

    LaunchedEffect(searchQuery) { scrollState.scrollTo(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(scrollState)
            .padding(bottomInsetPadding)
            .padding(bottom = 24.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color(0xFFFFF2DE),
                )
            }
            SettingsPageTitle("Settings", modifier = Modifier.padding(top = 0.dp, bottom = 0.dp))
        }

        AuraSearchField(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )

        Spacer(Modifier.height(4.dp))

        // ── Account & Integrations (BitChord + Echo) ────────────────────────
        SearchableSettingsGroup(search, header = "Account & Integrations") {
            row("youtube music", "google", "account", "sign in") {
                SettingsRow(
                    icon = Icons.Rounded.Person,
                    title = "YouTube Music / Google",
                    subtitle = if (accountsState.youtubeMusicConnected) {
                        accountsState.youtubeMusicAccountName ?: "Connected"
                    } else "Tap to sign in",
                    value = if (accountsState.youtubeMusicConnected) "Connected" else "Off",
                    onClick = {
                        if (accountsState.youtubeMusicConnected) onDisconnectYoutubeMusic()
                        else showGoogleDialog = true
                    },
                )
            }
            row("spotify", "sync", "playlists") {
                SettingsRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Spotify Sync",
                    subtitle = if (accountsState.spotifyConnected) {
                        accountsState.spotifyDisplayName ?: "Connected — tap to sync"
                    } else "Connect to import liked & playlists",
                    value = if (accountsState.spotifyConnected) "Sync" else "Off",
                    onClick = {
                        if (accountsState.spotifyConnected) onSyncSpotify()
                        else onConnectSpotify("")
                    },
                )
            }
            row("last.fm", "scrobbling", "lastfm") {
                SettingsRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Last.fm Scrobbling",
                    subtitle = if (integrationsConfig.lastFmEnabled) "Scrobbling active" else "Not connected",
                    trailing = {
                        IosSwitch(
                            checked = integrationsConfig.lastFmEnabled,
                            onCheckedChange = { v -> onUpdateIntegrations { it.copy(lastFmEnabled = v) } },
                        )
                    },
                    onClick = { onUpdateIntegrations { it.copy(lastFmEnabled = !it.lastFmEnabled) } },
                )
            }
            row("listenbrainz", "scrobble", "brainz") {
                SettingsRow(
                    icon = Icons.Rounded.BarChart,
                    title = "ListenBrainz",
                    subtitle = if (integrationsConfig.listenBrainzEnabled) "Submitting listens" else "Not connected",
                    trailing = {
                        IosSwitch(
                            checked = integrationsConfig.listenBrainzEnabled,
                            onCheckedChange = { v -> onUpdateIntegrations { it.copy(listenBrainzEnabled = v) } },
                        )
                    },
                    onClick = { onUpdateIntegrations { it.copy(listenBrainzEnabled = !it.listenBrainzEnabled) } },
                )
            }
            row("discord", "rich presence", "rpc") {
                SettingsRow(
                    icon = Icons.Rounded.Groups,
                    title = "Discord Rich Presence",
                    subtitle = "Show now playing on Discord",
                    trailing = {
                        IosSwitch(
                            checked = integrationsConfig.discordRpcEnabled,
                            onCheckedChange = { v -> onUpdateIntegrations { it.copy(discordRpcEnabled = v) } },
                        )
                    },
                    onClick = { onUpdateIntegrations { it.copy(discordRpcEnabled = !it.discordRpcEnabled) } },
                )
            }
        }

        // ── Audio Quality (BitChord) ────────────────────────────────────────
        SearchableSettingsGroup(search, header = "Audio Quality") {
            row("wifi", "wi-fi", "streaming quality", "lossless") {
                SettingsRow(
                    icon = Icons.Rounded.Wifi,
                    title = "On Wi-Fi",
                    subtitle = "Tap to cycle quality",
                    value = soundConfig.wifiQuality.label,
                    onClick = {
                        val entries = AudioQuality.entries
                        val next = entries[(entries.indexOf(soundConfig.wifiQuality) + 1) % entries.size]
                        onWifiQualityChange(next)
                    },
                )
            }
            row("mobile data", "cellular", "streaming quality") {
                SettingsRow(
                    icon = Icons.Rounded.SignalCellularAlt,
                    title = "On Mobile Data",
                    subtitle = "Tap to cycle quality",
                    value = soundConfig.mobileDataQuality.label,
                    onClick = {
                        val entries = AudioQuality.entries
                        val next = entries[(entries.indexOf(soundConfig.mobileDataQuality) + 1) % entries.size]
                        onMobileDataQualityChange(next)
                    },
                )
            }
            row("dolby atmos", "surround", "spatial") {
                SettingsRow(
                    icon = Icons.Rounded.SurroundSound,
                    title = "Dolby Atmos",
                    subtitle = "Spatial audio when available",
                    trailing = {
                        IosSwitch(
                            checked = dolbyAtmos,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setDolbyAtmos(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setDolbyAtmos(context, !dolbyAtmos) } },
                )
            }
        }

        // ── Playback & DSP (BitChord + Aura) ────────────────────────────────
        SearchableSettingsGroup(search, header = "Playback & Audio Engine") {
            row("output mode", "hi-res", "bit-perfect", "dac") {
                SettingsRow(
                    icon = Icons.Rounded.Tune,
                    title = "Audio Output Mode",
                    subtitle = soundConfig.outputMode.subtitle,
                    value = soundConfig.outputMode.title,
                    onClick = {
                        val entries = OutputMode.entries
                        val next = entries[(entries.indexOf(soundConfig.outputMode) + 1) % entries.size]
                        onOutputModeChange(next)
                    },
                )
            }
            row("output precision", "pcm", "bit depth", "sample rate") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 10.dp)) {
                    Text(
                        text = "Output Precision",
                        color = Color(0xFFFFF2DE),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    )
                    Spacer(Modifier.height(8.dp))
                    PillSegmentedControl(
                        options = listOf("Auto", "16-bit", "24-bit", "32-bit"),
                        selectedIndex = outputPcmIndex,
                        onSelect = { idx -> scope.launch { AuraSettingsDataStore.setOutputPcm(context, idx) } },
                    )
                }
            }
            row("prefer usb dac", "usb", "dac") {
                SettingsRow(
                    icon = Icons.Rounded.Usb,
                    title = "Prefer USB DAC",
                    subtitle = "Route audio through USB DAC when connected",
                    trailing = {
                        IosSwitch(
                            checked = preferUsbDac,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setPreferUsbDac(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setPreferUsbDac(context, !preferUsbDac) } },
                )
            }
            row("crossfade", "blend", "transition") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Crossfade",
                            color = Color(0xFFFFF2DE),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${soundConfig.crossfadeSeconds.toInt()}s",
                            color = Color(0xFFF5C26B),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Slider(
                        value = soundConfig.crossfadeSeconds,
                        onValueChange = onCrossfadeChange,
                        valueRange = 0f..12f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFF5C26B),
                            activeTrackColor = Color(0xFFF5C26B),
                        ),
                    )
                }
            }
            row("smart fade", "ai crossfade", "automix") {
                SettingsRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Smart Fade",
                    subtitle = "AI-powered crossfade at the best moment",
                    trailing = {
                        IosSwitch(
                            checked = smartFade,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setSmartFade(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setSmartFade(context, !smartFade) } },
                )
            }
            row("gapless", "playback") {
                SettingsRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Gapless Playback",
                    trailing = { IosSwitch(checked = soundConfig.gaplessPlayback, onCheckedChange = onGaplessChange) },
                    onClick = { onGaplessChange(!soundConfig.gaplessPlayback) },
                )
            }
            row("skip silence", "gap") {
                SettingsRow(
                    icon = Icons.Rounded.MotionPhotosOff,
                    title = "Skip Silence",
                    subtitle = "Automatically skip silent sections",
                    trailing = { IosSwitch(checked = soundConfig.skipSilence, onCheckedChange = onSkipSilenceChange) },
                    onClick = { onSkipSilenceChange(!soundConfig.skipSilence) },
                )
            }
            row("loudness normalization", "volume leveling", "replay gain") {
                SettingsRow(
                    icon = Icons.Rounded.BarChart,
                    title = "Loudness Normalization",
                    subtitle = "Equalize volume across tracks",
                    trailing = { IosSwitch(checked = soundConfig.loudnessNormalization, onCheckedChange = onLoudnessChange) },
                    onClick = { onLoudnessChange(!soundConfig.loudnessNormalization) },
                )
            }
            row("equalizer", "eq", "bass", "preset") {
                SettingsRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "10-Band Equalizer",
                    subtitle = "Preset: ${soundConfig.eqPresetName}",
                    trailing = { IosSwitch(checked = soundConfig.eqEnabled, onCheckedChange = onEqEnabledChange) },
                    onClick = {
                        val presets = listOf("Flat", "Bass Boost", "Vocal", "Classical", "Rock", "Electronic")
                        val next = presets[(presets.indexOf(soundConfig.eqPresetName) + 1) % presets.size]
                        onEqPresetSelect(next)
                    },
                )
            }
            row("hide volume bar", "volume") {
                SettingsRow(
                    icon = Icons.Rounded.VolumeOff,
                    title = "Hide Volume Bar in Player",
                    trailing = {
                        IosSwitch(
                            checked = hideVolumeBar,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setHideVolumeBar(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setHideVolumeBar(context, !hideVolumeBar) } },
                )
            }
            row("stop task removed", "notification") {
                SettingsRow(
                    icon = Icons.Rounded.MusicOff,
                    title = "Stop When App Removed",
                    subtitle = "Pause when swiped from recents",
                    trailing = {
                        IosSwitch(
                            checked = stopOnTaskRemoved,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setStopTaskRemoved(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setStopTaskRemoved(context, !stopOnTaskRemoved) } },
                )
            }
        }

        // ── Appearance & Liquid Glass (Echo + BitChord) ─────────────────────
        SearchableSettingsGroup(search, header = "Appearance & Liquid Glass") {
            row("theme", "dark", "light", "mandala") {
                SettingsRow(
                    icon = Icons.Rounded.Brightness4,
                    title = "Theme Preset",
                    subtitle = uiConfig.themePreset.subtitle,
                    value = uiConfig.themePreset.displayName,
                    onClick = {
                        val entries = AuraThemePreset.entries
                        val next = entries[(entries.indexOf(uiConfig.themePreset) + 1) % entries.size]
                        onUpdateUiConfig { it.copy(themePreset = next) }
                    },
                )
            }
            row("font", "typeface", "typography") {
                SettingsRow(
                    icon = Icons.Rounded.Draw,
                    title = "App Font",
                    value = uiConfig.fontPreset.displayName,
                    onClick = {
                        val entries = AuraFontPreset.entries
                        val next = entries[(entries.indexOf(uiConfig.fontPreset) + 1) % entries.size]
                        onUpdateUiConfig { it.copy(fontPreset = next) }
                    },
                )
            }
            row("liquid glass", "blur", "glass effect", "material") {
                SettingsRow(
                    icon = Icons.Rounded.BlurOn,
                    title = "Echo Liquid Glass",
                    subtitle = "Material: ${uiConfig.liquidMaterial.displayName}",
                    trailing = {
                        IosSwitch(
                            checked = liquidGlass,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setLiquidGlass(context, v) } },
                        )
                    },
                    onClick = {
                        val entries = QuickLiquidMaterial.entries
                        val next = entries[(entries.indexOf(uiConfig.liquidMaterial) + 1) % entries.size]
                        onUpdateUiConfig { it.copy(liquidMaterial = next, glassBlurDp = next.blurDp, refractionStrength = next.refractionPx) }
                    },
                )
            }
            row("glass blur radius", "liquid glass", "blur") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Glass Blur Radius", color = Color(0xFFFFF2DE), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${glassBlurRadius.toInt()} dp", color = Color(0xFFF5C26B), style = MaterialTheme.typography.bodySmall)
                    }
                    Slider(
                        value = glassBlurRadius,
                        onValueChange = { v -> scope.launch { AuraSettingsDataStore.setGlassBlurRadius(context, v) } },
                        valueRange = 2f..28f,
                        colors = SliderDefaults.colors(thumbColor = Color(0xFFF5C26B), activeTrackColor = Color(0xFFF5C26B)),
                    )
                }
            }
            row("lens height", "refraction", "liquid glass") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Lens Refraction Height", color = Color(0xFFFFF2DE), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${(glassLensHeight * 100).toInt()}%", color = Color(0xFFF5C26B), style = MaterialTheme.typography.bodySmall)
                    }
                    Slider(
                        value = glassLensHeight,
                        onValueChange = { v -> scope.launch { AuraSettingsDataStore.setGlassLensHeight(context, v) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = Color(0xFFF5C26B), activeTrackColor = Color(0xFFF5C26B)),
                    )
                }
            }
            row("lens amount", "refraction", "liquid glass") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Lens Refraction Amount", color = Color(0xFFFFF2DE), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${(glassLensAmount * 100).toInt()}%", color = Color(0xFFF5C26B), style = MaterialTheme.typography.bodySmall)
                    }
                    Slider(
                        value = glassLensAmount,
                        onValueChange = { v -> scope.launch { AuraSettingsDataStore.setGlassLensAmount(context, v) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = Color(0xFFF5C26B), activeTrackColor = Color(0xFFF5C26B)),
                    )
                }
            }
            row("surface opacity", "liquid glass", "tint") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Glass Surface Opacity", color = Color(0xFFFFF2DE), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${(glassOpacity * 100).toInt()}%", color = Color(0xFFF5C26B), style = MaterialTheme.typography.bodySmall)
                    }
                    Slider(
                        value = glassOpacity,
                        onValueChange = { v -> scope.launch { AuraSettingsDataStore.setGlassOpacity(context, v) } },
                        valueRange = 0.05f..0.75f,
                        colors = SliderDefaults.colors(thumbColor = Color(0xFFF5C26B), activeTrackColor = Color(0xFFF5C26B)),
                    )
                }
            }
            row("chromatic aberration", "rgb", "liquid glass") {
                SettingsSubRow(
                    title = "Chromatic Aberration",
                    checked = glassChromatic,
                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setGlassChromatic(context, v) } },
                    enabled = liquidGlass,
                )
            }
            row("depth effect", "3d", "liquid glass") {
                SettingsSubRow(
                    title = "3D Glass Depth Effect",
                    checked = glassDepth,
                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setGlassDepth(context, v) } },
                    enabled = liquidGlass,
                )
            }
            row("glass player", "glass mini player", "glass nav bar") {
                Column {
                    SettingsSubRow(
                        title = "Glass on Full Player",
                        checked = glassPlayer,
                        onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setGlassPlayer(context, v) } },
                        enabled = liquidGlass,
                    )
                    SettingsSubRow(
                        title = "Glass on Obsidian Dock",
                        checked = glassMiniPlayer,
                        onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setGlassMiniPlayer(context, v) } },
                        enabled = liquidGlass,
                    )
                    SettingsSubRow(
                        title = "Glass on Floating Nav Bar",
                        checked = glassNavBar,
                        onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setGlassNavBar(context, v) } },
                        enabled = liquidGlass,
                    )
                }
            }
            row("artwork style", "vinyl", "rounded", "full bleed") {
                SettingsRow(
                    icon = Icons.Rounded.Fullscreen,
                    title = "Player Artwork Style",
                    value = uiConfig.artworkStyle.displayName,
                    onClick = {
                        val entries = ArtworkStyle.entries
                        val next = entries[(entries.indexOf(uiConfig.artworkStyle) + 1) % entries.size]
                        onUpdateUiConfig { it.copy(artworkStyle = next) }
                    },
                )
            }
            row("full bleed artwork", "album art", "immersive") {
                SettingsRow(
                    icon = Icons.Rounded.Fullscreen,
                    title = "Full-Bleed Artwork",
                    subtitle = "Extend artwork behind player controls",
                    trailing = {
                        IosSwitch(
                            checked = fullBleed,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setFullBleed(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setFullBleed(context, !fullBleed) } },
                )
            }
            row("animated canvas", "spotify canvas", "video", "looping") {
                SettingsRow(
                    icon = Icons.Rounded.Animation,
                    title = "Animated Canvas Art",
                    subtitle = "Looping video artwork when available",
                    trailing = {
                        IosSwitch(
                            checked = animatedCanvas,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setAnimatedCanvas(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setAnimatedCanvas(context, !animatedCanvas) } },
                )
            }
            row("canvas cellular", "canvas mobile data", divided = false) {
                SettingsSubRow(
                    title = "Play Canvas over Mobile Data",
                    checked = canvasOverCellular,
                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setCanvasCellular(context, v) } },
                    enabled = animatedCanvas,
                )
            }
            row("collapsible dock", "mini player", "bar") {
                SettingsRow(
                    icon = Icons.Rounded.Apps,
                    title = "Collapsible Glass Dock",
                    trailing = {
                        IosSwitch(
                            checked = uiConfig.collapsibleBottomBar,
                            onCheckedChange = { v -> onUpdateUiConfig { it.copy(collapsibleBottomBar = v) } },
                        )
                    },
                    onClick = { onUpdateUiConfig { it.copy(collapsibleBottomBar = !it.collapsibleBottomBar) } },
                )
            }
            row("reduce animation", "motion", "performance") {
                SettingsRow(
                    icon = Icons.Rounded.MotionPhotosOff,
                    title = "Reduce Animations",
                    trailing = {
                        IosSwitch(
                            checked = reduceAnim,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setReduceAnim(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setReduceAnim(context, !reduceAnim) } },
                )
            }
        }

        // ── Lyrics ──────────────────────────────────────────────────────────
        SearchableSettingsGroup(search, header = "Lyrics") {
            row("synced lyrics", "karaoke", "highlight") {
                SettingsRow(
                    icon = Icons.Rounded.Notes,
                    title = "Synced Lyrics",
                    subtitle = "Highlight current line in time",
                    trailing = {
                        IosSwitch(
                            checked = syncedLyrics,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setSyncedLyrics(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setSyncedLyrics(context, !syncedLyrics) } },
                )
            }
            row("lyrics blur", "blur background") {
                SettingsRow(
                    icon = Icons.Rounded.BlurOn,
                    title = "Blur Lyrics Background",
                    trailing = {
                        IosSwitch(
                            checked = uiConfig.lyricsBlurEnabled,
                            onCheckedChange = { v -> onUpdateUiConfig { it.copy(lyricsBlurEnabled = v) } },
                        )
                    },
                    onClick = { onUpdateUiConfig { it.copy(lyricsBlurEnabled = !it.lyricsBlurEnabled) } },
                )
            }
        }

        // ── Downloads ───────────────────────────────────────────────────────
        SearchableSettingsGroup(search, header = "Downloads") {
            row("wifi only downloads", "cellular") {
                SettingsRow(
                    icon = Icons.Rounded.Download,
                    title = "Wi-Fi Only Downloads",
                    trailing = {
                        IosSwitch(
                            checked = wifiOnlyDownloads,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setWifiOnlyDownloads(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setWifiOnlyDownloads(context, !wifiOnlyDownloads) } },
                )
            }
            row("sync playlists", "automatic", "background") {
                SettingsSubRow(
                    title = "Sync Downloaded Playlists",
                    checked = syncPlaylists,
                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setSyncPlaylists(context, v) } },
                    subtitle = "Auto-update downloaded playlist tracks",
                )
            }
            row("download liked", "favorites", "auto download", divided = false) {
                SettingsSubRow(
                    title = "Auto-Download Liked Songs",
                    checked = downloadLiked,
                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setDownloadLiked(context, v) } },
                )
            }
        }

        // ── Sources & Add-ons ───────────────────────────────────────────────
        SearchableSettingsGroup(search, header = "Sources & Add-ons") {
            row("add source", "addon", "lossless") {
                SettingsRow(
                    icon = Icons.Rounded.Add,
                    title = "Add Streaming Source",
                    subtitle = "${addons.size} configured",
                    onClick = { showAddAddonDialog = true },
                )
            }
            addons.forEach { addon ->
                row(addon.name, "addon", "source") {
                    SettingsRow(
                        icon = Icons.Rounded.Extension,
                        title = addon.name,
                        subtitle = addon.endpointUrl,
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IosSwitch(
                                    checked = addon.enabled,
                                    onCheckedChange = { enabled -> onToggleAddon(addon.id, enabled) },
                                )
                                IconButton(onClick = { onRemoveAddon(addon.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove",
                                        tint = Color(0xFFBFA88A),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }

        // ── Advanced & About ────────────────────────────────────────────────
        SearchableSettingsGroup(search, header = "Advanced & About") {
            row("nerd stats", "audio info", "format", "bitrate") {
                SettingsRow(
                    icon = Icons.Rounded.BarChart,
                    title = "Nerd Stats",
                    subtitle = "Show codec, sample rate & bitrate in player",
                    trailing = {
                        IosSwitch(
                            checked = showNerdStats,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setNerdStats(context, v) } },
                        )
                    },
                    onClick = { scope.launch { AuraSettingsDataStore.setNerdStats(context, !showNerdStats) } },
                )
            }
            row("version", "app", "aura", divided = false) {
                val version = remember {
                    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                        .getOrDefault("1.0")
                }
                SettingsRow(
                    icon = Icons.Rounded.Apps,
                    title = "Nebula",
                    subtitle = "Cosmic Lossless • Echo Glass • BitChord",
                    value = "v$version",
                )
            }
        }
    }

    if (showGoogleDialog) {
        GoogleAuthDialog(
            onDismiss = { showGoogleDialog = false },
            onAuthenticated = { name, cookie ->
                onConnectYoutubeMusic(name, cookie)
                showGoogleDialog = false
            },
        )
    }

    if (showAddAddonDialog) {
        var addonName by remember { mutableStateOf("") }
        var addonUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddAddonDialog = false },
            title = { Text("Add Streaming Add-on") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = addonName,
                        onValueChange = { addonName = it },
                        label = { Text("Name") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = addonUrl,
                        onValueChange = { addonUrl = it },
                        label = { Text("Endpoint URL") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (addonName.isNotBlank() && addonUrl.isNotBlank()) {
                            onAddAddon(addonName.trim(), addonUrl.trim(), "Custom source", true)
                            showAddAddonDialog = false
                        }
                    },
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAddonDialog = false }) { Text("Cancel") }
            },
        )
    }
}
