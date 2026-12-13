package com.auramusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auramusic.app.AuraSettingsDataStore
import com.auramusic.core.model.ArtworkStyle
import com.auramusic.core.model.AudioQuality
import com.auramusic.core.model.AuraFontPreset
import com.auramusic.core.model.AuraThemePreset
import com.auramusic.core.model.BackgroundStyle
import com.auramusic.core.model.ConnectedAccountsState
import com.auramusic.core.model.IntegrationsConfig
import com.auramusic.core.model.MusicAddon
import com.auramusic.core.model.OutputMode
import com.auramusic.core.model.SoundConfig
import com.auramusic.core.model.UiCustomizationConfig
import com.auramusic.core.ui.components.AuraSearchField
import com.auramusic.core.ui.components.IosSwitch
import com.auramusic.core.ui.components.PillSegmentedControl
import com.auramusic.core.ui.components.SearchableSettingsGroupScope
import com.auramusic.core.ui.components.SettingsPageTitle
import com.auramusic.core.ui.components.SettingsRow
import com.auramusic.core.ui.components.SettingsSearch
import com.auramusic.core.ui.components.SettingsSubRow
import com.auramusic.core.ui.theme.AuraTheme
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val SettingsCardBg: Color
    @Composable get() = AuraTheme.colors.surfaceCard
private val SettingsCardBorder: Color
    @Composable get() = AuraTheme.colors.dividerSubtle
private val SettingsHeaderColor: Color
    @Composable get() = AuraTheme.colors.accent
private val SettingsTitleColor: Color
    @Composable get() = AuraTheme.colors.textPrimary
private val SettingsSubtitleColor: Color
    @Composable get() = AuraTheme.colors.textSecondary
private val SettingsAccentColor: Color
    @Composable get() = AuraTheme.colors.accent
private val SettingsCardShape = RoundedCornerShape(14.dp)

private enum class BitChordSettingsCategory(
    val title: String,
    val icon: ImageVector,
) {
    DOWNLOADS("Downloads", Icons.Rounded.Download),
    PLAYBACK("Playback", Icons.Rounded.PlayCircle),
    CONTENT_PREFERENCES("Content Preferences", Icons.Rounded.VideoLibrary),
    APPEARANCE("Appearance", Icons.Rounded.Palette),
    PERFORMANCE("Performance", Icons.Rounded.Speed),
    LOCAL_MUSIC("Local Music", Icons.Rounded.LibraryMusic),
    STORAGE("Storage", Icons.Rounded.Storage),
    YOUR_DATA("Your Data", Icons.Rounded.BarChart),
    MISCELLANEOUS("Miscellaneous", Icons.Rounded.Tune),
    LANGUAGE("Language", Icons.Rounded.Language),
}

private enum class SettingsChoiceKind(val title: String) {
    WIFI_QUALITY("On Wi-Fi"),
    MOBILE_DATA_QUALITY("On Mobile Data"),
    DOWNLOAD_QUALITY("Download Quality"),
    OUTPUT_MODE("Output Mode"),
    APP_TYPOGRAPHY("App Typography"),
    APP_BACKGROUND("App Background"),
    APP_LANGUAGE("App Language"),
}

private data class ChoiceOption(
    val title: String,
    val subtitle: String? = null,
    val selected: Boolean,
    val onSelect: () -> Unit,
)

@Immutable
private data class SettingsDataState(
    val dolbyAtmos: Boolean = false,
    val outputPcmIndex: Int = 0,
    val preferUsbDac: Boolean = false,
    val smartFade: Boolean = false,
    val hideVolumeBar: Boolean = false,
    val stopOnTaskRemoved: Boolean = false,
    val liquidGlass: Boolean = true,
    val fullBleed: Boolean = true,
    val glassVibrancy: Float = 1f,
    val glassBlurRadius: Float = 8f,
    val glassLensHeight: Float = 0.5f,
    val glassLensAmount: Float = 0.5f,
    val glassOpacity: Float = 0.4f,
    val glassTintColor: Int = 0,
    val glassTextColor: Int = 0,
    val glassChromatic: Boolean = true,
    val glassDepth: Boolean = true,
    val glassPlayer: Boolean = true,
    val glassMiniPlayer: Boolean = true,
    val glassNavBar: Boolean = true,
    val animatedCanvas: Boolean = true,
    val canvasOverCellular: Boolean = false,
    val reduceAnim: Boolean = false,
    val syncedLyrics: Boolean = true,
    val downloadQuality: String = "Lossless / FLAC",
    val wifiOnlyDownloads: Boolean = true,
    val syncPlaylists: Boolean = false,
    val downloadLiked: Boolean = false,
    val showNerdStats: Boolean = false,
)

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
    onTestAddon: (String) -> Unit = {},
    onMoveAddonPriority: (Int, Int) -> Unit = { _, _ -> },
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
    onRescanLocal: () -> Unit = {},
    bottomInsetPadding: PaddingValues = PaddingValues(bottom = 110.dp),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefsFlow = remember(context) {
        combine<Any?, SettingsDataState>(
            listOf(
                AuraSettingsDataStore.dolbyAtmos(context),
                AuraSettingsDataStore.outputPcm(context),
                AuraSettingsDataStore.preferUsbDac(context),
                AuraSettingsDataStore.smartFade(context),
                AuraSettingsDataStore.hideVolumeBar(context),
                AuraSettingsDataStore.stopTaskRemoved(context),
                AuraSettingsDataStore.liquidGlass(context),
                AuraSettingsDataStore.fullBleed(context),
                AuraSettingsDataStore.glassBlurRadius(context),
                AuraSettingsDataStore.glassLensHeight(context),
                AuraSettingsDataStore.glassLensAmount(context),
                AuraSettingsDataStore.glassOpacity(context),
                AuraSettingsDataStore.glassChromatic(context),
                AuraSettingsDataStore.glassDepth(context),
                AuraSettingsDataStore.glassPlayer(context),
                AuraSettingsDataStore.glassMiniPlayer(context),
                AuraSettingsDataStore.glassNavBar(context),
                AuraSettingsDataStore.animatedCanvas(context),
                AuraSettingsDataStore.canvasCellular(context),
                AuraSettingsDataStore.reduceAnim(context),
                AuraSettingsDataStore.syncedLyrics(context),
                AuraSettingsDataStore.wifiOnlyDownloads(context),
                AuraSettingsDataStore.syncPlaylists(context),
                AuraSettingsDataStore.downloadLiked(context),
                AuraSettingsDataStore.nerdStats(context),
                AuraSettingsDataStore.glassVibrancy(context),
                AuraSettingsDataStore.glassTintColor(context),
                AuraSettingsDataStore.glassTextColor(context),
                AuraSettingsDataStore.downloadQuality(context),
            )
        ) { values ->
            SettingsDataState(
                dolbyAtmos = values[0] as Boolean,
                outputPcmIndex = values[1] as Int,
                preferUsbDac = values[2] as Boolean,
                smartFade = values[3] as Boolean,
                hideVolumeBar = values[4] as Boolean,
                stopOnTaskRemoved = values[5] as Boolean,
                liquidGlass = values[6] as Boolean,
                fullBleed = values[7] as Boolean,
                glassBlurRadius = values[8] as Float,
                glassLensHeight = values[9] as Float,
                glassLensAmount = values[10] as Float,
                glassOpacity = values[11] as Float,
                glassChromatic = values[12] as Boolean,
                glassDepth = values[13] as Boolean,
                glassPlayer = values[14] as Boolean,
                glassMiniPlayer = values[15] as Boolean,
                glassNavBar = values[16] as Boolean,
                animatedCanvas = values[17] as Boolean,
                canvasOverCellular = values[18] as Boolean,
                reduceAnim = values[19] as Boolean,
                syncedLyrics = values[20] as Boolean,
                wifiOnlyDownloads = values[21] as Boolean,
                syncPlaylists = values[22] as Boolean,
                downloadLiked = values[23] as Boolean,
                showNerdStats = values[24] as Boolean,
                glassVibrancy = values[25] as Float,
                glassTintColor = values[26] as Int,
                glassTextColor = values[27] as Int,
                downloadQuality = values[28] as String,
            )
        }
    }
    val prefs by prefsFlow.collectAsStateWithLifecycle(initialValue = SettingsDataState())
    val dolbyAtmos = prefs.dolbyAtmos
    val outputPcmIndex = prefs.outputPcmIndex
    val preferUsbDac = prefs.preferUsbDac
    val smartFade = prefs.smartFade
    val hideVolumeBar = prefs.hideVolumeBar
    val stopOnTaskRemoved = prefs.stopOnTaskRemoved
    val liquidGlass = prefs.liquidGlass
    val fullBleed = prefs.fullBleed
    val glassVibrancy = prefs.glassVibrancy
    val glassBlurRadius = prefs.glassBlurRadius
    val glassLensHeight = prefs.glassLensHeight
    val glassLensAmount = prefs.glassLensAmount
    val glassOpacity = prefs.glassOpacity
    val glassTintColor = prefs.glassTintColor
    val glassTextColor = prefs.glassTextColor
    val glassChromatic = prefs.glassChromatic
    val glassDepth = prefs.glassDepth
    val glassPlayer = prefs.glassPlayer
    val glassMiniPlayer = prefs.glassMiniPlayer
    val glassNavBar = prefs.glassNavBar
    val animatedCanvas = prefs.animatedCanvas
    val canvasOverCellular = prefs.canvasOverCellular
    val reduceAnim = prefs.reduceAnim
    val syncedLyrics = prefs.syncedLyrics
    val downloadQualityEnum = remember(prefs.downloadQuality) {
        AudioQuality.entries.find {
            it.label.equals(prefs.downloadQuality, ignoreCase = true) ||
                it.name.equals(prefs.downloadQuality, ignoreCase = true)
        } ?: AudioQuality.LOSSLESS
    }
    val wifiOnlyDownloads = prefs.wifiOnlyDownloads
    val syncPlaylists = prefs.syncPlaylists
    val downloadLiked = prefs.downloadLiked
    val showNerdStats = prefs.showNerdStats

    var showGoogleDialog by remember { mutableStateOf(false) }
    var showSpotifyDialog by remember { mutableStateOf(false) }
    var showAddAddonDialog by remember { mutableStateOf(false) }
    var eqExpanded by rememberSaveable { mutableStateOf(soundConfig.eqEnabled) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeCategory by rememberSaveable { mutableStateOf<BitChordSettingsCategory?>(null) }
    var activeChoice by rememberSaveable { mutableStateOf<SettingsChoiceKind?>(null) }
    var inLiquidGlassPage by rememberSaveable { mutableStateOf(false) }
    var selectedLanguage by rememberSaveable { mutableStateOf("English (System)") }

    val searching = searchQuery.isNotBlank()
    val search = SettingsSearch(searchQuery)
    val rootScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    val categoryScrollState = rememberScrollState()
    val uriHandler = LocalUriHandler.current

    BackHandler(enabled = inLiquidGlassPage || activeChoice != null || activeCategory != null) {
        when {
            inLiquidGlassPage -> inLiquidGlassPage = false
            activeChoice != null -> activeChoice = null
            else -> activeCategory = null
        }
    }

    LaunchedEffect(activeCategory) {
        if (activeCategory != null) {
            categoryScrollState.scrollTo(0)
        }
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotBlank()) {
            rootScrollState.scrollTo(0)
        }
    }

    AnimatedContent(
        targetState = Triple(inLiquidGlassPage, activeChoice, activeCategory),
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
        label = "BitChordSettingsNav",
        modifier = modifier.fillMaxSize(),
    ) { (showEchoGlass, choiceKind, currentCategory) ->
        if (showEchoGlass) {
            EchoLiquidGlassSettingsScreen(
                liquidGlassEnabled = liquidGlass,
                vibrancy = glassVibrancy,
                blurRadius = glassBlurRadius,
                lensHeight = glassLensHeight,
                lensAmount = glassLensAmount,
                chromaticAberration = glassChromatic,
                depthEffect = glassDepth,
                surfaceTintColorInt = glassTintColor,
                surfaceOpacity = glassOpacity,
                textColorInt = glassTextColor,
                playerEnabled = glassPlayer,
                miniPlayerEnabled = glassMiniPlayer,
                navBarEnabled = glassNavBar,
                uiConfig = uiConfig,
                onUpdateUiConfig = onUpdateUiConfig,
                onBack = { inLiquidGlassPage = false },
                bottomInsetPadding = bottomInsetPadding,
            )
            return@AnimatedContent
        }

        if (choiceKind != null) {
            val options = when (choiceKind) {
                SettingsChoiceKind.WIFI_QUALITY -> AudioQuality.entries.map { q ->
                    ChoiceOption(
                        title = q.label,
                        subtitle = "${q.badge} • ~${q.targetBitrateKbps} kbps",
                        selected = soundConfig.wifiQuality == q,
                        onSelect = { onWifiQualityChange(q) },
                    )
                }
                SettingsChoiceKind.MOBILE_DATA_QUALITY -> AudioQuality.entries.map { q ->
                    ChoiceOption(
                        title = q.label,
                        subtitle = "${q.badge} • ~${q.targetBitrateKbps} kbps",
                        selected = soundConfig.mobileDataQuality == q,
                        onSelect = { onMobileDataQualityChange(q) },
                    )
                }
                SettingsChoiceKind.DOWNLOAD_QUALITY -> AudioQuality.entries.map { q ->
                    ChoiceOption(
                        title = q.label,
                        subtitle = "${q.badge} • ~${q.targetBitrateKbps} kbps",
                        selected = downloadQualityEnum == q,
                        onSelect = {
                            scope.launch { AuraSettingsDataStore.setDownloadQuality(context, q.label) }
                        },
                    )
                }
                SettingsChoiceKind.OUTPUT_MODE -> OutputMode.entries.map { mode ->
                    ChoiceOption(
                        title = mode.title,
                        subtitle = mode.subtitle,
                        selected = soundConfig.outputMode == mode,
                        onSelect = { onOutputModeChange(mode) },
                    )
                }
                SettingsChoiceKind.APP_TYPOGRAPHY -> AuraFontPreset.entries.map { preset ->
                    ChoiceOption(
                        title = preset.displayName,
                        selected = uiConfig.fontPreset == preset,
                        onSelect = { onUpdateUiConfig { it.copy(fontPreset = preset) } },
                    )
                }
                SettingsChoiceKind.APP_BACKGROUND -> BackgroundStyle.entries.map { style ->
                    ChoiceOption(
                        title = style.displayName,
                        selected = uiConfig.backgroundStyle == style,
                        onSelect = { onUpdateUiConfig { it.copy(backgroundStyle = style) } },
                    )
                }
                SettingsChoiceKind.APP_LANGUAGE -> listOf(
                    "English (System)",
                    "English (US)",
                    "English (UK)",
                    "Hindi",
                    "Spanish",
                    "Japanese",
                ).map { lang ->
                    ChoiceOption(
                        title = lang,
                        selected = selectedLanguage == lang,
                        onSelect = { selectedLanguage = lang },
                    )
                }
            }
            SettingsChoicePage(
                title = choiceKind.title,
                options = options,
                onBack = { activeChoice = null },
                bottomInsetPadding = bottomInsetPadding,
            )
            return@AnimatedContent
        }

        val showsCategory: (BitChordSettingsCategory) -> Boolean = { cat ->
            searching || currentCategory == cat
        }
        val activeScrollState = if (currentCategory == null) rootScrollState else categoryScrollState

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(activeScrollState)
                .padding(bottomInsetPadding)
                .padding(bottom = 24.dp),
        ) {
            // ── BitChord Top Bar ─────────────────────────────────────────────
            if (currentCategory == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = SettingsTitleColor,
                        )
                    }
                    SettingsPageTitle(
                        title = "Settings",
                        modifier = Modifier.padding(top = 0.dp, bottom = 0.dp),
                    )
                }
                AuraSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                Spacer(Modifier.height(6.dp))
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    IconButton(
                        onClick = { activeCategory = null },
                        modifier = Modifier.align(Alignment.CenterStart),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = SettingsTitleColor,
                        )
                    }
                    Text(
                        text = currentCategory.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = SettingsTitleColor,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }

            // ── 1. Top Group: Accounts & Sources (Root or Search) ────────────
            if (currentCategory == null || searching) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Accounts & Sources",
                    icon = Icons.Rounded.Person,
                ) {
                    row("youtube music", "google", "account", "sign in", "source") {
                        SettingsRow(
                            icon = Icons.Rounded.Person,
                            title = "YouTube Music / Google",
                            subtitle = if (accountsState.youtubeMusicConnected) {
                                accountsState.youtubeMusicAccountName ?: "Connected — tap to disconnect"
                            } else {
                                "Sign in for personalized library & streams"
                            },
                            value = if (accountsState.youtubeMusicConnected) "Connected" else "Off",
                            onClick = {
                                if (accountsState.youtubeMusicConnected) onDisconnectYoutubeMusic()
                                else showGoogleDialog = true
                            },
                        )
                    }
                    row("spotify", "sync", "playlists", "account") {
                        SettingsRow(
                            icon = Icons.Rounded.MusicNote,
                            title = "Spotify",
                            subtitle = if (accountsState.spotifyConnected) {
                                accountsState.spotifyDisplayName ?: "Connected — tap to sync playlists"
                            } else {
                                "Connect to import liked tracks & playlists"
                            },
                            value = if (accountsState.spotifyConnected) null else "Connect",
                            trailing = if (accountsState.spotifyConnected) {
                                {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = onSyncSpotify) {
                                            Text("Sync", color = SettingsAccentColor)
                                        }
                                        TextButton(onClick = onDisconnectSpotify) {
                                            Text("Unlink", color = SettingsSubtitleColor)
                                        }
                                    }
                                }
                            } else {
                                null
                            },
                            onClick = {
                                if (accountsState.spotifyConnected) onSyncSpotify()
                                else showSpotifyDialog = true
                            },
                        )
                    }
                    row("addons", "add-ons", "manager", "source", "streaming") {
                        SettingsRow(
                            icon = Icons.Rounded.Add,
                            title = "Addons Manager",
                            subtitle = if (addons.isEmpty()) "Add custom streaming endpoints" else "${addons.count { it.enabled }} active of ${addons.size} sources",
                            badge = if (addons.isNotEmpty()) "${addons.size}" else null,
                            onClick = { showAddAddonDialog = true },
                        )
                    }
                    addons.forEachIndexed { index, addon ->
                        row(addon.name, "addon", "source", "endpoint") {
                            SettingsRow(
                                icon = Icons.Rounded.Extension,
                                title = addon.name,
                                subtitle = "${addon.description.ifBlank { addon.endpointUrl }}",
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (index > 0) {
                                            IconButton(onClick = { onMoveAddonPriority(index, index - 1) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                                    contentDescription = "Move ${addon.name} up",
                                                    tint = SettingsSubtitleColor,
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onTestAddon(addon.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = "Test ${addon.name}",
                                                tint = SettingsSubtitleColor,
                                            )
                                        }
                                        IosSwitch(
                                            checked = addon.enabled,
                                            onCheckedChange = { enabled -> onToggleAddon(addon.id, enabled) },
                                        )
                                        IconButton(onClick = { onRemoveAddon(addon.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove ${addon.name}",
                                                tint = SettingsSubtitleColor,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // ── BitChord Root: Audio Quality + 10 Categories Card ────────────
            if (currentCategory == null || searching) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Audio Quality",
                    icon = Icons.Rounded.HighQuality,
                ) {
                    row("wifi", "wi-fi", "streaming quality", "lossless") {
                        SettingsRow(
                            icon = Icons.Rounded.Wifi,
                            title = "On Wi-Fi",
                            value = soundConfig.wifiQuality.label,
                            onClick = { activeChoice = SettingsChoiceKind.WIFI_QUALITY },
                        )
                    }
                    row("mobile data", "cellular", "streaming quality") {
                        SettingsRow(
                            icon = Icons.Rounded.SignalCellularAlt,
                            title = "On Mobile Data",
                            value = soundConfig.mobileDataQuality.label,
                            onClick = { activeChoice = SettingsChoiceKind.MOBILE_DATA_QUALITY },
                        )
                    }
                    row("dolby atmos", "surround", "spatial") {
                        SettingsRow(
                            icon = Icons.Rounded.SurroundSound,
                            title = "Dolby Atmos",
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
            }

            if (currentCategory == null && !searching) {
                SquircleSettingsGroup(
                    search = search,
                    header = "",
                    icon = null,
                ) {
                    BitChordSettingsCategory.entries.forEach { cat ->
                        row(cat.title) {
                            SettingsRow(
                                icon = cat.icon,
                                title = cat.title,
                                onClick = { activeCategory = cat },
                            )
                        }
                    }
                }
            }

            // ── 1. DOWNLOADS ─────────────────────────────────────────────────
            if (showsCategory(BitChordSettingsCategory.DOWNLOADS)) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Downloads",
                    icon = Icons.Rounded.Download,
                ) {
                    row("download quality", "offline", "lossless", "flac", "bitrate") {
                        SettingsRow(
                            icon = Icons.Rounded.HighQuality,
                            title = "Download Quality",
                            subtitle = "Audio quality for offline downloads",
                            value = downloadQualityEnum.label,
                            onClick = { activeChoice = SettingsChoiceKind.DOWNLOAD_QUALITY },
                        )
                    }
                    row("wifi only downloads", "wi-fi", "offline", "cellular") {
                        SettingsRow(
                            icon = Icons.Rounded.Wifi,
                            title = "Wi-Fi Only Downloads",
                            subtitle = "Pause offline downloads on mobile data",
                            trailing = {
                                IosSwitch(
                                    checked = wifiOnlyDownloads,
                                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setWifiOnlyDownloads(context, v) } },
                                )
                            },
                            onClick = { scope.launch { AuraSettingsDataStore.setWifiOnlyDownloads(context, !wifiOnlyDownloads) } },
                        )
                    }
                    row("sync playlists", "downloaded playlists", "auto update") {
                        SettingsRow(
                            icon = Icons.Rounded.Download,
                            title = "Sync Downloaded Playlists",
                            subtitle = "Auto-update saved playlist tracks",
                            trailing = {
                                IosSwitch(
                                    checked = syncPlaylists,
                                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setSyncPlaylists(context, v) } },
                                )
                            },
                            onClick = { scope.launch { AuraSettingsDataStore.setSyncPlaylists(context, !syncPlaylists) } },
                        )
                    }
                    row("auto-download liked", "liked songs", "favorites", "offline") {
                        SettingsRow(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "Auto-Download Liked Songs",
                            subtitle = "Automatically save liked tracks for offline playback",
                            trailing = {
                                IosSwitch(
                                    checked = downloadLiked,
                                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setDownloadLiked(context, v) } },
                                )
                            },
                            onClick = { scope.launch { AuraSettingsDataStore.setDownloadLiked(context, !downloadLiked) } },
                        )
                    }
                }
            }

            // ── 2. PLAYBACK ──────────────────────────────────────────────────
            if (showsCategory(BitChordSettingsCategory.PLAYBACK)) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Playback",
                    icon = Icons.Rounded.PlayCircle,
                ) {
                    row("output mode", "hi-res", "bit-perfect", "dac", "standard") {
                        SettingsRow(
                            icon = Icons.Rounded.Tune,
                            title = "Output Mode",
                            subtitle = soundConfig.outputMode.subtitle,
                            value = soundConfig.outputMode.title,
                            onClick = { activeChoice = SettingsChoiceKind.OUTPUT_MODE },
                        )
                    }
                    row("output precision", "pcm", "bit depth", "sample rate") {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                text = "Output Precision",
                                color = SettingsTitleColor,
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
                    row("prefer usb dac", "usb", "dac", "bit-perfect") {
                        SettingsRow(
                            icon = Icons.Rounded.Usb,
                            title = "Prefer USB DAC",
                            subtitle = "Route audio directly to USB DAC when connected",
                            trailing = {
                                IosSwitch(
                                    checked = preferUsbDac,
                                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setPreferUsbDac(context, v) } },
                                )
                            },
                            onClick = { scope.launch { AuraSettingsDataStore.setPreferUsbDac(context, !preferUsbDac) } },
                        )
                    }
                    row("dolby atmos", "surround", "spatial") {
                        SettingsRow(
                            icon = Icons.Rounded.SurroundSound,
                            title = "Dolby Atmos",
                            subtitle = "Spatial audio processing when available",
                            trailing = {
                                IosSwitch(
                                    checked = dolbyAtmos,
                                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setDolbyAtmos(context, v) } },
                                )
                            },
                            onClick = { scope.launch { AuraSettingsDataStore.setDolbyAtmos(context, !dolbyAtmos) } },
                        )
                    }
                    row("automix", "smart fade", "ai crossfade") {
                        SettingsRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Automix / SmartFade",
                            subtitle = "Beat-matched transitions between tracks",
                            trailing = {
                                IosSwitch(
                                    checked = smartFade,
                                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setSmartFade(context, v) } },
                                )
                            },
                            onClick = { scope.launch { AuraSettingsDataStore.setSmartFade(context, !smartFade) } },
                        )
                    }
                    if (!smartFade) {
                        row("crossfade", "blend", "transition") {
                            SettingsSliderRow(
                                title = "Crossfade",
                                valueText = if (soundConfig.crossfadeSeconds < 0.5f) "Off" else "${soundConfig.crossfadeSeconds.toInt()}s",
                                value = soundConfig.crossfadeSeconds,
                                valueRange = 0f..12f,
                                steps = 11,
                                onValueChange = onCrossfadeChange,
                            )
                        }
                    }
                    row("gapless", "playback") {
                        SettingsRow(
                            icon = Icons.Rounded.MusicNote,
                            title = "Gapless Playback",
                            subtitle = "Seamless album & live track transitions",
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
                            subtitle = "Balance perceived volume across tracks",
                            trailing = { IosSwitch(checked = soundConfig.loudnessNormalization, onCheckedChange = onLoudnessChange) },
                            onClick = { onLoudnessChange(!soundConfig.loudnessNormalization) },
                        )
                    }
                    row("pause on mute", "playback", "volume") {
                        SettingsRow(
                            icon = Icons.Rounded.VolumeOff,
                            title = "Pause on Mute",
                            subtitle = "Automatically pause when media volume reaches zero",
                            trailing = {
                                IosSwitch(
                                    checked = integrationsConfig.pauseOnMute,
                                    onCheckedChange = { v -> onUpdateIntegrations { it.copy(pauseOnMute = v) } },
                                )
                            },
                            onClick = { onUpdateIntegrations { it.copy(pauseOnMute = !it.pauseOnMute) } },
                        )
                    }
                    row("resume bluetooth", "headphones", "playback", "auto play") {
                        SettingsRow(
                            icon = Icons.Rounded.Headphones,
                            title = "Resume on Bluetooth",
                            subtitle = "Resume playback when headphones reconnect",
                            trailing = {
                                IosSwitch(
                                    checked = integrationsConfig.resumeOnBluetooth,
                                    onCheckedChange = { v -> onUpdateIntegrations { it.copy(resumeOnBluetooth = v) } },
                                )
                            },
                            onClick = { onUpdateIntegrations { it.copy(resumeOnBluetooth = !it.resumeOnBluetooth) } },
                        )
                    }
                    row("equalizer", "eq", "5-band", "10-band", "bass boost", "virtualizer", "preset", "dsp") {
                        Column {
                            SettingsRow(
                                icon = Icons.Rounded.GraphicEq,
                                title = "Equalizer & DSP",
                                subtitle = if (soundConfig.eqEnabled) "Preset: ${soundConfig.eqPresetName}" else "Disabled — tap to expand",
                                trailing = {
                                    IosSwitch(
                                        checked = soundConfig.eqEnabled,
                                        onCheckedChange = { enabled ->
                                            onEqEnabledChange(enabled)
                                            eqExpanded = enabled
                                        },
                                    )
                                },
                                onClick = { eqExpanded = !eqExpanded },
                            )
                            AnimatedVisibility(
                                visible = eqExpanded || soundConfig.eqEnabled,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                EqualizerDspPanel(
                                    soundConfig = soundConfig,
                                    onEqPresetSelect = onEqPresetSelect,
                                    onEqBandChange = onEqBandChange,
                                    onBassBoostChange = onBassBoostChange,
                                    onVirtualizerChange = onVirtualizerChange,
                                )
                            }
                        }
                    }
                }
            }

            // ── 3. CONTENT PREFERENCES ───────────────────────────────────────
            if (showsCategory(BitChordSettingsCategory.CONTENT_PREFERENCES)) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Content Preferences",
                    icon = Icons.Rounded.VideoLibrary,
                ) {
                    row("hide shorts", "youtube shorts", "filter") {
                        SettingsRow(
                            icon = Icons.Rounded.MusicOff,
                            title = "Hide Shorts",
                            subtitle = "Exclude short-form clips from search & feeds",
                            trailing = {
                                IosSwitch(
                                    checked = integrationsConfig.hideShorts,
                                    onCheckedChange = { v -> onUpdateIntegrations { it.copy(hideShorts = v) } },
                                )
                            },
                            onClick = { onUpdateIntegrations { it.copy(hideShorts = !it.hideShorts) } },
                        )
                    }
                    row("hide video songs", "music videos", "filter") {
                        SettingsRow(
                            icon = Icons.Rounded.VideoLibrary,
                            title = "Hide Video Songs",
                            subtitle = "Prefer audio-only album tracks in results",
                            trailing = {
                                IosSwitch(
                                    checked = integrationsConfig.hideVideoSongs,
                                    onCheckedChange = { v -> onUpdateIntegrations { it.copy(hideVideoSongs = v) } },
                                )
                            },
                            onClick = { onUpdateIntegrations { it.copy(hideVideoSongs = !it.hideVideoSongs) } },
                        )
                    }
                }
            }

            // ── 4. APPEARANCE ────────────────────────────────────────────────
            if (showsCategory(BitChordSettingsCategory.APPEARANCE)) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Appearance & Glass",
                    icon = Icons.Rounded.Palette,
                ) {
                    row("app background", "background", "wallpaper", "galaxy", "nebula", "obsidian") {
                        SettingsRow(
                            icon = Icons.Rounded.Wallpaper,
                            title = "App Background",
                            value = uiConfig.backgroundStyle.displayName,
                            onClick = { activeChoice = SettingsChoiceKind.APP_BACKGROUND },
                        )
                    }
                    row("app font", "typeface", "typography") {
                        SettingsRow(
                            icon = Icons.Rounded.Draw,
                            title = "App Typography",
                            value = uiConfig.fontPreset.displayName,
                            onClick = { activeChoice = SettingsChoiceKind.APP_TYPOGRAPHY },
                        )
                    }
                    row("liquid glass", "echo", "glass", "blur", "vibrancy", "refraction", "tint") {
                        SettingsRow(
                            icon = Icons.Rounded.WaterDrop,
                            title = "Liquid Glass (Beta)",
                            subtitle = if (liquidGlass) "Enabled • Tap to customize Echo glass effects" else "Off • Tap to configure",
                            value = if (liquidGlass) "On" else "Off",
                            onClick = { inLiquidGlassPage = true },
                        )
                    }
                }

                SquircleSettingsGroup(
                    search = search,
                    header = "Artwork, Lyrics & Motion",
                    icon = Icons.Rounded.Headphones,
                ) {
                    row("artwork style", "vinyl", "rounded", "full bleed") {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                text = "Artwork Style",
                                color = SettingsTitleColor,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            )
                            Spacer(Modifier.height(8.dp))
                            val styles = ArtworkStyle.entries
                            PillSegmentedControl(
                                options = styles.map { it.displayName },
                                selectedIndex = styles.indexOf(uiConfig.artworkStyle).coerceAtLeast(0),
                                onSelect = { idx -> onUpdateUiConfig { it.copy(artworkStyle = styles[idx]) } },
                            )
                        }
                    }
                    row("full-bleed artwork", "full bleed", "album art", "immersive") {
                        SettingsRow(
                            icon = Icons.Rounded.Fullscreen,
                            title = "Full-Bleed Artwork",
                            subtitle = "Extend album art behind player controls",
                            trailing = {
                                IosSwitch(
                                    checked = fullBleed,
                                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setFullBleed(context, v) } },
                                )
                            },
                            onClick = { scope.launch { AuraSettingsDataStore.setFullBleed(context, !fullBleed) } },
                        )
                    }
                    row("animated canvas", "video", "looping") {
                        SettingsRow(
                            icon = Icons.Rounded.Animation,
                            title = "Animated Canvas Art",
                            subtitle = "Looping motion artwork when available",
                            trailing = {
                                IosSwitch(
                                    checked = animatedCanvas,
                                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setAnimatedCanvas(context, v) } },
                                )
                            },
                            onClick = { scope.launch { AuraSettingsDataStore.setAnimatedCanvas(context, !animatedCanvas) } },
                        )
                    }
                    row("canvas cellular", "mobile data") {
                        SettingsSubRow(
                            title = "Play Canvas over Mobile Data",
                            checked = canvasOverCellular,
                            onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setCanvasCellular(context, v) } },
                            enabled = animatedCanvas,
                        )
                    }
                    row("word-by-word sync", "karaoke", "synced lyrics", "lyrics") {
                        SettingsRow(
                            icon = Icons.Rounded.Notes,
                            title = "Synced Lyrics",
                            subtitle = "Karaoke-style word & line highlighting",
                            trailing = {
                                IosSwitch(
                                    checked = uiConfig.lyricsWordSyncEnabled && syncedLyrics,
                                    onCheckedChange = { v ->
                                        onUpdateUiConfig { it.copy(lyricsWordSyncEnabled = v) }
                                        scope.launch { AuraSettingsDataStore.setSyncedLyrics(context, v) }
                                    },
                                )
                            },
                            onClick = {
                                val next = !(uiConfig.lyricsWordSyncEnabled && syncedLyrics)
                                onUpdateUiConfig { it.copy(lyricsWordSyncEnabled = next) }
                                scope.launch { AuraSettingsDataStore.setSyncedLyrics(context, next) }
                            },
                        )
                    }
                    row("lyrics blur", "blur background", "lyrics") {
                        SettingsRow(
                            icon = Icons.Rounded.BlurOn,
                            title = "Lyrics Background Blur",
                            subtitle = "Softly blur inactive lyric lines",
                            trailing = {
                                IosSwitch(
                                    checked = uiConfig.lyricsBlurEnabled,
                                    onCheckedChange = { v -> onUpdateUiConfig { it.copy(lyricsBlurEnabled = v) } },
                                )
                            },
                            onClick = { onUpdateUiConfig { it.copy(lyricsBlurEnabled = !it.lyricsBlurEnabled) } },
                        )
                    }
                    row("lyrics font size", "text size", "lyrics") {
                        SettingsSliderRow(
                            title = "Lyrics Font Size",
                            valueText = "${uiConfig.lyricsFontSizeSp.toInt()} sp",
                            value = uiConfig.lyricsFontSizeSp,
                            valueRange = 18f..36f,
                            steps = 8,
                            onValueChange = { v -> onUpdateUiConfig { it.copy(lyricsFontSizeSp = v) } },
                        )
                    }
                    row("quality badges", "hi-res", "lossless", "flac", "badge") {
                        SettingsRow(
                            icon = Icons.Rounded.HighQuality,
                            title = "Quality Badges",
                            subtitle = "Display Hi-Res, Lossless & codec tags",
                            trailing = {
                                IosSwitch(
                                    checked = uiConfig.showQualityBadges,
                                    onCheckedChange = { v -> onUpdateUiConfig { it.copy(showQualityBadges = v) } },
                                )
                            },
                            onClick = { onUpdateUiConfig { it.copy(showQualityBadges = !it.showQualityBadges) } },
                        )
                    }
                    row("card corner radius", "squircle", "rounded", "corners") {
                        SettingsSliderRow(
                            title = "Card Corner Radius",
                            valueText = "${uiConfig.cardCornerRadiusDp.toInt()} dp",
                            value = uiConfig.cardCornerRadiusDp,
                            valueRange = 8f..28f,
                            onValueChange = { v -> onUpdateUiConfig { it.copy(cardCornerRadiusDp = v) } },
                        )
                    }
                    row("animation speed", "motion", "multiplier", "tempo") {
                        SettingsSliderRow(
                            title = "Animation Speed",
                            subtitle = "Global UI transition & spring tempo",
                            valueText = "${((uiConfig.animationSpeedMultiplier * 10).roundToInt() / 10f)}x",
                            value = uiConfig.animationSpeedMultiplier,
                            valueRange = 0.5f..2.0f,
                            steps = 5,
                            enabled = !reduceAnim,
                            onValueChange = { v -> onUpdateUiConfig { it.copy(animationSpeedMultiplier = v) } },
                        )
                    }
                    row("nebula speed", "background", "mesh", "ambient") {
                        SettingsSliderRow(
                            title = "Background Nebula Speed",
                            subtitle = "Flow rate of the ambient mesh gradient",
                            valueText = "${((uiConfig.meshAnimationSpeed * 10).roundToInt() / 10f)}x",
                            value = uiConfig.meshAnimationSpeed,
                            valueRange = 0.2f..2.5f,
                            enabled = !reduceAnim,
                            onValueChange = { v -> onUpdateUiConfig { it.copy(meshAnimationSpeed = v) } },
                        )
                    }
                }
            }

            // ── 5. PERFORMANCE ───────────────────────────────────────────────
            if (showsCategory(BitChordSettingsCategory.PERFORMANCE)) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Performance",
                    icon = Icons.Rounded.Speed,
                ) {
                    row("pre-cache", "precache", "buffer", "upcoming") {
                        SettingsSliderRow(
                            title = "Pre-Cache Upcoming Tracks",
                            subtitle = "Buffer upcoming queue items for instant playback",
                            valueText = if (soundConfig.preCacheUpcomingCount == 0) "Off" else "${soundConfig.preCacheUpcomingCount} tracks",
                            value = soundConfig.preCacheUpcomingCount.toFloat(),
                            valueRange = 0f..10f,
                            steps = 9,
                            onValueChange = { onPreCacheCountChange(it.roundToInt()) },
                        )
                    }
                    row("collapsible morphing dock", "dock", "mini player", "bar") {
                        SettingsRow(
                            icon = Icons.Rounded.Apps,
                            title = "Collapsible Morphing Dock",
                            subtitle = "Compact mini-player & navigation pill on scroll",
                            trailing = {
                                IosSwitch(
                                    checked = uiConfig.collapsibleBottomBar,
                                    onCheckedChange = { v -> onUpdateUiConfig { it.copy(collapsibleBottomBar = v) } },
                                )
                            },
                            onClick = { onUpdateUiConfig { it.copy(collapsibleBottomBar = !it.collapsibleBottomBar) } },
                        )
                    }
                    row("haptic feedback", "vibration", "tactile") {
                        SettingsRow(
                            icon = Icons.Rounded.Vibration,
                            title = "Haptic Feedback",
                            subtitle = "Tactile clicks on controls & scrubbers",
                            trailing = {
                                IosSwitch(
                                    checked = uiConfig.hapticFeedbackEnabled,
                                    onCheckedChange = { v -> onUpdateUiConfig { it.copy(hapticFeedbackEnabled = v) } },
                                )
                            },
                            onClick = { onUpdateUiConfig { it.copy(hapticFeedbackEnabled = !it.hapticFeedbackEnabled) } },
                        )
                    }
                    row("reduce animations", "reduce motion", "accessibility", "performance") {
                        SettingsRow(
                            icon = Icons.Rounded.MotionPhotosOff,
                            title = "Reduce Motion",
                            subtitle = "Minimize decorative transitions to save battery",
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
            }

            // ── 6. LOCAL MUSIC ───────────────────────────────────────────────
            if (showsCategory(BitChordSettingsCategory.LOCAL_MUSIC)) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Local Music",
                    icon = Icons.Rounded.LibraryMusic,
                ) {
                    row("local music", "flac", "wav", "alac", "mediastore", "device") {
                        SettingsRow(
                            icon = Icons.Rounded.FolderOpen,
                            title = "Device MediaStore Library",
                            subtitle = "Automatically indexes FLAC, WAV, ALAC, OPUS & MP3 files stored on this device",
                            value = "Active",
                        )
                    }
                    row("rescan", "refresh", "local files", "folder") {
                        SettingsRow(
                            icon = Icons.Rounded.Info,
                            title = "Library Rescan",
                            subtitle = "Tap to scan device for new audio files",
                            onClick = onRescanLocal,
                        )
                    }
                }
            }

            // ── 7. STORAGE ───────────────────────────────────────────────────
            if (showsCategory(BitChordSettingsCategory.STORAGE)) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Storage",
                    icon = Icons.Rounded.Storage,
                ) {
                    row("nerd stats", "audio info", "codec", "bitrate", "sample rate") {
                        SettingsRow(
                            icon = Icons.Rounded.BarChart,
                            title = "Nerd Stats",
                            subtitle = "Show codec, sample rate & bitrate overlay",
                            trailing = {
                                IosSwitch(
                                    checked = showNerdStats,
                                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setNerdStats(context, v) } },
                                )
                            },
                            onClick = { scope.launch { AuraSettingsDataStore.setNerdStats(context, !showNerdStats) } },
                        )
                    }
                    row("cache", "buffer", "storage", "pre-cache") {
                        SettingsRow(
                            icon = Icons.Rounded.Storage,
                            title = "Audio Stream Cache",
                            subtitle = "Managed automatically based on upcoming queue pre-cache",
                            value = if (soundConfig.preCacheUpcomingCount == 0) "Off" else "${soundConfig.preCacheUpcomingCount} tracks",
                        )
                    }
                }
            }

            // ── 8. YOUR DATA ─────────────────────────────────────────────────
            if (showsCategory(BitChordSettingsCategory.YOUR_DATA)) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Your Data",
                    icon = Icons.Rounded.BarChart,
                ) {
                    row("last.fm", "scrobbling", "integration") {
                        SettingsRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Last.fm Scrobbling",
                            subtitle = when {
                                integrationsConfig.lastFmEnabled && integrationsConfig.lastFmSessionKey.isBlank() -> "Requires session key"
                                integrationsConfig.lastFmEnabled -> "Scrobbling active"
                                else -> "Not connected"
                            },
                            trailing = {
                                IosSwitch(
                                    checked = integrationsConfig.lastFmEnabled,
                                    onCheckedChange = { v -> onUpdateIntegrations { it.copy(lastFmEnabled = v) } },
                                )
                            },
                            onClick = { onUpdateIntegrations { it.copy(lastFmEnabled = !it.lastFmEnabled) } },
                        )
                    }
                    row("listenbrainz", "scrobble", "integration") {
                        SettingsRow(
                            icon = Icons.Rounded.BarChart,
                            title = "ListenBrainz",
                            subtitle = when {
                                integrationsConfig.listenBrainzEnabled && integrationsConfig.listenBrainzToken.isBlank() -> "Requires token"
                                integrationsConfig.listenBrainzEnabled -> "Submitting listens"
                                else -> "Not connected"
                            },
                            trailing = {
                                IosSwitch(
                                    checked = integrationsConfig.listenBrainzEnabled,
                                    onCheckedChange = { v -> onUpdateIntegrations { it.copy(listenBrainzEnabled = v) } },
                                )
                            },
                            onClick = { onUpdateIntegrations { it.copy(listenBrainzEnabled = !it.listenBrainzEnabled) } },
                        )
                    }
                    row("discord", "rich presence", "rpc", "integration") {
                        SettingsRow(
                            icon = Icons.Rounded.Groups,
                            title = "Discord Rich Presence",
                            subtitle = when {
                                integrationsConfig.discordRpcEnabled && integrationsConfig.discordToken.isBlank() -> "Requires token"
                                integrationsConfig.discordRpcEnabled -> "Broadcasting now-playing status"
                                else -> "Broadcast now-playing status to Discord"
                            },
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
            }

            // ── 9. MISCELLANEOUS ─────────────────────────────────────────────
            if (showsCategory(BitChordSettingsCategory.MISCELLANEOUS)) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Miscellaneous",
                    icon = Icons.Rounded.Tune,
                ) {
                    row("hide volume bar", "player", "volume") {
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
                    row("stop task removed", "recents", "notification") {
                        SettingsRow(
                            icon = Icons.Rounded.MusicOff,
                            title = "Stop When App Removed",
                            subtitle = "End playback when swiped from recents",
                            trailing = {
                                IosSwitch(
                                    checked = stopOnTaskRemoved,
                                    onCheckedChange = { v -> scope.launch { AuraSettingsDataStore.setStopTaskRemoved(context, v) } },
                                )
                            },
                            onClick = { scope.launch { AuraSettingsDataStore.setStopTaskRemoved(context, !stopOnTaskRemoved) } },
                        )
                    }
                    row("version", "about", "nebula") {
                        val version = remember {
                            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                                .getOrDefault("1.0")
                        }
                        SettingsRow(
                            icon = Icons.Rounded.Apps,
                            title = "Nebula",
                            subtitle = "Cosmic Lossless • Liquid Glass • Hi-Res DSP",
                            value = "v$version",
                        )
                    }
                }
            }

            // ── 10. LANGUAGE ─────────────────────────────────────────────────
            if (showsCategory(BitChordSettingsCategory.LANGUAGE)) {
                SquircleSettingsGroup(
                    search = search,
                    header = "Language",
                    icon = Icons.Rounded.Language,
                ) {
                    row("language", "locale", "english", "region") {
                        SettingsRow(
                            icon = Icons.Rounded.Language,
                            title = "App Language",
                            subtitle = "Display language for menus & labels",
                            value = selectedLanguage,
                            onClick = { activeChoice = SettingsChoiceKind.APP_LANGUAGE },
                        )
                    }
                }
            }

            // BitChord Colophon Footer on Root Settings
            if (currentCategory == null && !searching) {
                val version = remember {
                    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                        .getOrDefault("2.4.2")
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Nebula Music v$version",
                        style = MaterialTheme.typography.labelSmall,
                        color = SettingsSubtitleColor,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "GitHub • dhruvparkash008-hub/nebula-music",
                        style = MaterialTheme.typography.labelSmall,
                        color = SettingsHeaderColor,
                        modifier = Modifier.clickable {
                            runCatching {
                                uriHandler.openUri("https://github.com/dhruvparkash008-hub/nebula-music")
                            }
                        },
                    )
                }
            }

            if (searchQuery.isNotBlank() && search.hits == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "No settings match \"$searchQuery\"",
                        color = SettingsTitleColor,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Try searching for EQ, glass, lyrics, or crossfade",
                        color = SettingsSubtitleColor,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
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

    if (showSpotifyDialog) {
        var clientId by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSpotifyDialog = false },
            title = { Text("Connect Spotify") },
            text = {
                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text("Spotify Client ID") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = clientId.isNotBlank(),
                    onClick = {
                        val trimmed = clientId.trim()
                        if (trimmed.isNotEmpty()) {
                            onConnectSpotify(trimmed)
                            showSpotifyDialog = false
                        }
                    },
                ) { Text("Connect") }
            },
            dismissButton = {
                TextButton(onClick = { showSpotifyDialog = false }) { Text("Cancel") }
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
                            onAddAddon(addonName.trim(), "Custom source", addonUrl.trim(), true)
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

@Composable
private fun SettingsChoicePage(
    title: String,
    options: List<ChoiceOption>,
    onBack: () -> Unit,
    bottomInsetPadding: PaddingValues,
) {
    val colors = AuraTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottomInsetPadding)
            .padding(bottom = 24.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textPrimary,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        SquircleSettingsGroup(
            search = SettingsSearch(""),
            header = title,
        ) {
            options.forEach { option ->
                row(option.title) {
                    SettingsRow(
                        title = option.title,
                        subtitle = option.subtitle,
                        trailing = {
                            Icon(
                                imageVector = if (option.selected) {
                                    Icons.Rounded.RadioButtonChecked
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = if (option.selected) "Selected" else null,
                                tint = if (option.selected) colors.accent else colors.textSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        onClick = option.onSelect,
                    )
                }
            }
        }
    }
}

@Composable
private fun SquircleSettingsGroup(
    search: SettingsSearch,
    header: String,
    icon: ImageVector? = null,
    footer: String? = null,
    content: SearchableSettingsGroupScope.() -> Unit,
) {
    val scope = SearchableSettingsGroupScope(
        search = search,
        header = header.takeIf { it.isNotBlank() },
    ).also(content)
    if (scope.entries.isEmpty()) return

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        if (header.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = SettingsHeaderColor,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = header.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = SettingsHeaderColor,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                    ),
                )
            }
        }
        Surface(
            shape = SettingsCardShape,
            color = SettingsCardBg,
            border = BorderStroke(0.5.dp, SettingsCardBorder),
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                scope.RenderRows()
            }
        }
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall.copy(color = SettingsSubtitleColor),
                modifier = Modifier.padding(start = 6.dp, top = 6.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SettingsSliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    subtitle: String? = null,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    val alpha = if (enabled) 1f else 0.45f
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = SettingsTitleColor.copy(alpha = alpha),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = SettingsSubtitleColor.copy(alpha = alpha),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Text(
                text = valueText,
                color = SettingsAccentColor.copy(alpha = alpha),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = SettingsAccentColor,
                activeTrackColor = SettingsAccentColor,
                inactiveTrackColor = SettingsAccentColor.copy(alpha = 0.22f),
            ),
        )
    }
}

@Composable
private fun EqualizerDspPanel(
    soundConfig: SoundConfig,
    onEqPresetSelect: (String) -> Unit,
    onEqBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
) {
    val presets = listOf("Flat", "Bass Boost", "Vocal", "Classical", "Rock", "Electronic")
    val fiveBandMap = listOf(
        0 to "60Hz",
        2 to "230Hz",
        4 to "910Hz",
        6 to "3.6k",
        8 to "14k",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PillSegmentedControl(
            options = presets,
            selectedIndex = presets.indexOf(soundConfig.eqPresetName).coerceAtLeast(0),
            onSelect = { idx -> onEqPresetSelect(presets[idx]) },
        )

        fiveBandMap.forEach { (bandIdx, label) ->
            val mb = soundConfig.eqBandsMb.getOrElse(bandIdx) { 0 }
            val db = mb / 100f
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    color = SettingsSubtitleColor,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.width(46.dp),
                )
                Slider(
                    value = mb.toFloat(),
                    onValueChange = { onEqBandChange(bandIdx, it.roundToInt()) },
                    valueRange = -1200f..1200f,
                    enabled = soundConfig.eqEnabled,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = SettingsAccentColor,
                        activeTrackColor = SettingsAccentColor,
                        inactiveTrackColor = SettingsAccentColor.copy(alpha = 0.2f),
                    ),
                )
                Text(
                    text = if (db >= 0f) "+${db.roundToInt()}dB" else "${db.roundToInt()}dB",
                    color = SettingsAccentColor,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(44.dp),
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Bass Boost",
                color = SettingsTitleColor,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${soundConfig.bassBoostStrength / 10}%",
                color = SettingsAccentColor,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Slider(
            value = soundConfig.bassBoostStrength.toFloat(),
            onValueChange = { onBassBoostChange(it.roundToInt()) },
            valueRange = 0f..1000f,
            enabled = soundConfig.eqEnabled,
            colors = SliderDefaults.colors(
                thumbColor = SettingsAccentColor,
                activeTrackColor = SettingsAccentColor,
                inactiveTrackColor = SettingsAccentColor.copy(alpha = 0.2f),
            ),
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Virtualizer",
                color = SettingsTitleColor,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${soundConfig.virtualizerStrength / 10}%",
                color = SettingsAccentColor,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Slider(
            value = soundConfig.virtualizerStrength.toFloat(),
            onValueChange = { onVirtualizerChange(it.roundToInt()) },
            valueRange = 0f..1000f,
            enabled = soundConfig.eqEnabled,
            colors = SliderDefaults.colors(
                thumbColor = SettingsAccentColor,
                activeTrackColor = SettingsAccentColor,
                inactiveTrackColor = SettingsAccentColor.copy(alpha = 0.2f),
            ),
        )
    }
}
