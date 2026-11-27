package com.auramusic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.ConnectedAccountsState
import com.auramusic.core.model.ListeningStats
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.PlaylistHeroCard
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.glass.GlassCardSurface
import com.auramusic.core.ui.reactbits.ShinyText
import com.auramusic.core.ui.reactbits.spotlightCard
import com.auramusic.core.ui.theme.AuraFonts
import com.auramusic.core.ui.theme.AuraTheme

private enum class ProfileFolder(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    DOWNLOADS("Downloads", "Offline saved tracks", Icons.Rounded.Download),
    LIKED("Liked Songs", "Your favorites", Icons.Rounded.Favorite),
    LOCAL("Local Music", "Audio files on device", Icons.Rounded.Folder),
    HISTORY("History", "Recently played", Icons.Rounded.History)
}

@Composable
fun ProfileScreen(
    accountsState: ConnectedAccountsState,
    stats: ListeningStats,
    playlists: List<Playlist>,
    downloadedTracks: List<Track>,
    likedTracks: List<Track>,
    localTracks: List<Track>,
    recentlyPlayed: List<Track>,
    currentTrackId: String?,
    onScanLocal: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    var selectedFolder by remember { mutableStateOf(ProfileFolder.DOWNLOADS) }

    val folderCounts = mapOf(
        ProfileFolder.DOWNLOADS to downloadedTracks.size,
        ProfileFolder.LIKED to likedTracks.size,
        ProfileFolder.LOCAL to localTracks.size,
        ProfileFolder.HISTORY to recentlyPlayed.size
    )

    val activeList = when (selectedFolder) {
        ProfileFolder.DOWNLOADS -> downloadedTracks
        ProfileFolder.LIKED -> likedTracks
        ProfileFolder.LOCAL -> localTracks
        ProfileFolder.HISTORY -> recentlyPlayed
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 14.dp,
            bottom = bottomInsetPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Profile Header
        item(key = "profile_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = accountsState.youtubeMusicAccountName
                            ?: accountsState.spotifyDisplayName
                            ?: "Library & Vault",
                        fontFamily = AuraFonts.InstrumentSerif,
                        fontSize = 36.sp,
                        lineHeight = 40.sp,
                        color = AuraTheme.colors.textPrimary
                    )
                    val ytStatus = if (accountsState.youtubeMusicConnected) "Google Connected" else "Guest"
                    val spStatus = if (accountsState.spotifyConnected) " • Spotify Synced" else ""
                    Text(
                        text = "$ytStatus$spStatus",
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraTheme.colors.losslessGold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassCardSurface(shape = CircleShape, showBorder = true, modifier = Modifier.size(40.dp)) {
                        IconButton(onClick = onScanLocal, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = "Scan Local Music",
                                tint = AuraTheme.colors.losslessGold,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    GlassCardSurface(shape = CircleShape, showBorder = true, modifier = Modifier.size(40.dp)) {
                        IconButton(onClick = onOpenSettings, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = AuraTheme.colors.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        // BitChord Replay / Aura Wrapped Hero Card
        item(key = "profile_wrapped") {
            val radius = AuraTheme.customization.cardCornerRadiusDp.dp
            GlassCardSurface(
                shape = RoundedCornerShape(radius),
                tintColor = AuraTheme.colors.surfaceCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                AuraTheme.colors.losslessGold.copy(alpha = 0.6f),
                                AuraTheme.colors.accent.copy(alpha = 0.3f)
                            )
                        ),
                        shape = RoundedCornerShape(radius)
                    )
                    .spotlightCard(cornerRadius = radius, spotlightColor = AuraTheme.colors.losslessGold)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoGraph,
                            contentDescription = null,
                            tint = AuraTheme.colors.losslessGold
                        )
                        ShinyText(
                            text = "REPLAY & WRAPPED",
                            baseColor = AuraTheme.colors.losslessGold,
                            shineColor = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatBlock("Minutes", stats.totalMinutesListened.toString(), Modifier.weight(1f))
                        StatBlock("Tracks", stats.totalTracksPlayed.toString(), Modifier.weight(1f))
                        StatBlock("Top Artist", stats.topArtist, Modifier.weight(1.4f))
                    }
                }
            }
        }

        // BitChord-Style Library Folders Grouped List (`LibraryPhoneParts` layout)
        item(key = "profile_bitchord_folders") {
            val radius = AuraTheme.customization.cardCornerRadiusDp.dp
            GlassCardSurface(
                shape = RoundedCornerShape(radius),
                showBorder = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ProfileFolder.entries.forEachIndexed { idx, folder ->
                        val isSelected = selectedFolder == folder
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) AuraTheme.colors.accent.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .clickable { selectedFolder = folder }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(AuraTheme.colors.losslessGold.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = folder.icon,
                                    contentDescription = null,
                                    tint = AuraTheme.colors.losslessGold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AuraTheme.colors.textPrimary
                                )
                                Text(
                                    text = "${folder.subtitle} • ${folderCounts[folder] ?: 0}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AuraTheme.colors.textSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AuraTheme.colors.textTertiary
                            )
                        }
                        if (idx < ProfileFolder.entries.lastIndex) {
                            HorizontalDivider(
                                color = AuraTheme.colors.dividerSubtle,
                                modifier = Modifier.padding(start = 64.dp)
                            )
                        }
                    }
                }
            }
        }

        // BitChord "On Device / Playlists" Horizontal Shelf
        if (playlists.isNotEmpty()) {
            item(key = "profile_playlists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Playlists (${playlists.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(playlists, key = { "prof_pl_${it.id}" }) { playlist ->
                            PlaylistHeroCard(
                                playlist = playlist,
                                onClick = {
                                    if (playlist.tracks.isNotEmpty()) {
                                        onPlayTracks(playlist.tracks, 0)
                                    }
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }

        item(key = "profile_active_folder_title") {
            Text(
                text = selectedFolder.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AuraTheme.colors.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        itemsIndexed(activeList, key = { _, t -> "${selectedFolder.name}_${t.id}" }) { index, track ->
            TrackRow(
                track = track,
                isPlaying = track.id == currentTrackId,
                onClick = { onPlayTracks(activeList, index) },
                onToggleLike = { onToggleLike(track) },
                onMoreClick = { onTrackMoreClick(track) },
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .animateItem()
            )
        }
    }
}

@Composable
private fun StatBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = AuraTheme.colors.textPrimary,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = AuraTheme.colors.textSecondary
        )
    }
}
