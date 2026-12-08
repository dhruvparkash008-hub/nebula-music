package com.auramusic.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.app.R
import com.auramusic.core.model.ConnectedAccountsState
import com.auramusic.core.model.Track
import com.auramusic.core.model.UiCustomizationConfig
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.glass.GlassCardSurface
import com.auramusic.core.ui.glass.NebulaAnimatedDownloadIcon
import com.auramusic.core.ui.glass.NebulaAnimatedSettingsIcon
import com.auramusic.core.ui.reactbits.ShinyText
import com.auramusic.core.ui.theme.AuraFonts
import com.auramusic.core.ui.theme.AuraTheme
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

enum class NebulaAvatarPreset(val id: String, val label: String, val drawableRes: Int) {
    SATURN("SATURN", "Saturn", R.drawable.avatar_saturn),
    NEBULA_STAR("NEBULA_STAR", "Nebula Star", R.drawable.avatar_nebula_star),
    CRESCENT_MOON("CRESCENT_MOON", "Lunar Moon", R.drawable.avatar_moon),
    GALAXY("GALAXY", "Spiral Galaxy", R.drawable.avatar_galaxy);

    companion object {
        fun fromId(id: String): NebulaAvatarPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SATURN
    }
}

/**
 * Progressive Top Blur overlay confined strictly to the status-bar fade band
 * so it feathers out smoothly before touching the header title or capsule pill.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun ProgressiveTopBlurOverlay(
    enabled: Boolean,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = AuraTheme.colors.obsidian,
                    tint = HazeTint(AuraTheme.colors.obsidian.copy(alpha = 0.22f)),
                    blurRadius = 14.dp
                )
            ) {
                inputScale = HazeInputScale.Fixed(0.33f)
                progressive = HazeProgressive.verticalGradient(
                    easing = EaseInOut,
                    startIntensity = 1f,
                    endIntensity = 0f
                )
            }
    )
}

/**
 * Unified top header bar shared across Home, Explore, and Library.
 * Includes the squircle Downloads + (animated Settings on Library) + Avatar pill.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NebulaTopHeaderBar(
    title: String,
    subtitle: String? = null,
    useEditorialSerif: Boolean = false,
    showSettingsInPill: Boolean = false,
    downloadedTracks: List<Track>,
    currentTrackId: String?,
    accountsState: ConnectedAccountsState,
    uiConfig: UiCustomizationConfig,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateUiConfig: (UiCustomizationConfig) -> Unit,
    onPickAvatarPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAvatarPicker by remember { mutableStateOf(false) }
    var showDownloadsSheet by remember { mutableStateOf(false) }
    var downloadPulse by remember { mutableIntStateOf(0) }
    var settingsTrigger by remember { mutableIntStateOf(0) }

    val squirclePill = RoundedCornerShape(22.dp)
    val squircleAvatar = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (useEditorialSerif) {
                Text(
                    text = title,
                    fontFamily = AuraFonts.InstrumentSerif,
                    fontSize = 38.sp,
                    lineHeight = 42.sp,
                    color = AuraTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = AuraTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AuraTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Uiverse-inspired squircle glass pill: Downloads | [Settings on Library] | Avatar
        Row(
            modifier = Modifier
                .clip(squirclePill)
                .background(
                    Brush.linearGradient(
                        listOf(
                            AuraTheme.colors.glassFill,
                            AuraTheme.colors.accent.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(1.dp, AuraTheme.colors.glassBorderTop, squirclePill)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = {
                    downloadPulse++
                    showDownloadsSheet = true
                },
                modifier = Modifier.size(48.dp)
            ) {
                NebulaAnimatedDownloadIcon(
                    tint = AuraTheme.colors.textPrimary,
                    size = 19.dp,
                    pulseTrigger = downloadPulse
                )
            }

            AnimatedVisibility(
                visible = showSettingsInPill,
                enter = fadeIn(tween(220)) + expandHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                exit = fadeOut(tween(160)) + shrinkHorizontally()
            ) {
                IconButton(
                    onClick = {
                        settingsTrigger++
                        onOpenSettings()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    NebulaAnimatedSettingsIcon(
                        trigger = settingsTrigger,
                        tint = AuraTheme.colors.textPrimary,
                        size = 19.dp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showAvatarPicker = true },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(squircleAvatar)
                        .border(1.dp, AuraTheme.colors.glassBorderTop, squircleAvatar),
                    contentAlignment = Alignment.Center
                ) {
                    val photoUri = uiConfig.customAvatarUri
                        ?: accountsState.youtubeMusicAccountPhotoUrl?.takeIf { accountsState.youtubeMusicConnected }
                    if (!photoUri.isNullOrBlank()) {
                        AuraArtwork(
                            artworkUrl = photoUri,
                            contentDescription = "Account Avatar",
                            cornerRadius = 14.dp,
                            showSpecularBorder = false,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val preset = NebulaAvatarPreset.fromId(uiConfig.cosmicAvatarPreset)
                        Image(
                            painter = painterResource(id = preset.drawableRes),
                            contentDescription = preset.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    if (showAvatarPicker) {
        ModalBottomSheet(
            onDismissRequest = { showAvatarPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = AuraTheme.colors.obsidianElevated,
            contentColor = AuraTheme.colors.textPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Cosmic Avatar",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = AuraTheme.colors.textPrimary
                )
                Text(
                    text = if (accountsState.youtubeMusicConnected) {
                        "Google account connected (${accountsState.youtubeMusicAccountName ?: "YouTube Music"}). Pick a planet/star or your own photo."
                    } else {
                        "Pick a realistic planet or star emblem, or upload your own photo."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AuraTheme.colors.textSecondary
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(NebulaAvatarPreset.entries, key = { it.id }) { preset ->
                        val selected = uiConfig.customAvatarUri == null &&
                            uiConfig.cosmicAvatarPreset.equals(preset.id, ignoreCase = true)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) AuraTheme.colors.surfaceCardElevated else Color.Transparent)
                                .clickable {
                                    onUpdateUiConfig(
                                        uiConfig.copy(
                                            cosmicAvatarPreset = preset.id,
                                            customAvatarUri = null
                                        )
                                    )
                                    showAvatarPicker = false
                                }
                                .padding(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = preset.drawableRes),
                                contentDescription = preset.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, AuraTheme.colors.dividerSubtle, RoundedCornerShape(16.dp))
                            )
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = AuraTheme.colors.textPrimary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassCardSurface(
                        shape = RoundedCornerShape(16.dp),
                        tintColor = AuraTheme.colors.accent.copy(alpha = 0.24f),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                showAvatarPicker = false
                                onPickAvatarPhoto()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = AuraTheme.colors.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Choose Photo", style = MaterialTheme.typography.labelLarge, color = AuraTheme.colors.textPrimary)
                        }
                    }
                    GlassCardSurface(
                        shape = RoundedCornerShape(16.dp),
                        tintColor = AuraTheme.colors.surfaceCard,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                showAvatarPicker = false
                                onOpenSettings()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, tint = AuraTheme.colors.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Settings", style = MaterialTheme.typography.labelLarge, color = AuraTheme.colors.textPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showDownloadsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDownloadsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = AuraTheme.colors.obsidianElevated,
            contentColor = AuraTheme.colors.textPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = AuraTheme.colors.accent)
                    Text(
                        text = "All Downloads (${downloadedTracks.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary
                    )
                }
                if (downloadedTracks.isEmpty()) {
                    Text(
                        text = "No downloaded tracks yet. Tap Download from any track menu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraTheme.colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(downloadedTracks, key = { _, t -> "dl_${t.id}" }) { index, track ->
                            TrackRow(
                                track = track,
                                isPlaying = track.id == currentTrackId,
                                onClick = {
                                    showDownloadsSheet = false
                                    onPlayTracks(downloadedTracks, index)
                                },
                                onToggleLike = { onToggleLike(track) },
                                onMoreClick = {
                                    showDownloadsSheet = false
                                    onTrackMoreClick(track)
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
