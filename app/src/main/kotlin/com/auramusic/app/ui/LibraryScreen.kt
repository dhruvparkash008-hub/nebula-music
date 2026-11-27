package com.auramusic.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.PlaylistHeroCard
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.glass.GlassCardSurface
import com.auramusic.core.ui.motion.springPressScale
import com.auramusic.core.ui.reactbits.spotlightCard
import com.auramusic.core.ui.theme.AuraTheme

private enum class LibraryFilter(val label: String) {
    LOCAL_FLAC("Local Hi-Res"),
    DOWNLOADS("Downloads"),
    LIKED("Liked Songs"),
    PLAYLISTS("Playlists")
}

@Composable
fun LibraryScreen(
    localTracks: List<Track>,
    downloadedTracks: List<Track>,
    likedTracks: List<Track>,
    playlists: List<Playlist>,
    currentTrackId: String?,
    onScanLocal: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf(LibraryFilter.LIKED) }

    val activeList = when (filter) {
        LibraryFilter.LOCAL_FLAC -> localTracks
        LibraryFilter.DOWNLOADS -> downloadedTracks
        LibraryFilter.LIKED -> likedTracks
        LibraryFilter.PLAYLISTS -> emptyList()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = bottomInsetPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Apple Music Library Header
        item(key = "lib_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = AuraTheme.colors.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassCardSurface(shape = CircleShape, modifier = Modifier.size(40.dp)) {
                        IconButton(onClick = onScanLocal, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = "Scan Local Music",
                                tint = AuraTheme.colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    GlassCardSurface(shape = CircleShape, modifier = Modifier.size(40.dp)) {
                        IconButton(onClick = onOpenSettings, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = AuraTheme.colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Apple Music 2x2 Category Grid
        item(key = "lib_categories") {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LibraryCategoryCard(
                        title = "Liked Songs",
                        count = likedTracks.size,
                        icon = Icons.Rounded.Favorite,
                        iconTint = AuraTheme.colors.accent,
                        selected = filter == LibraryFilter.LIKED,
                        onClick = { filter = LibraryFilter.LIKED },
                        modifier = Modifier.weight(1f)
                    )
                    LibraryCategoryCard(
                        title = "Downloads",
                        count = downloadedTracks.size,
                        icon = Icons.Rounded.Download,
                        iconTint = Color(0xFF64D2FF),
                        selected = filter == LibraryFilter.DOWNLOADS,
                        onClick = { filter = LibraryFilter.DOWNLOADS },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LibraryCategoryCard(
                        title = "Local Hi-Res",
                        count = localTracks.size,
                        icon = Icons.Rounded.HighQuality,
                        iconTint = AuraTheme.colors.losslessGold,
                        selected = filter == LibraryFilter.LOCAL_FLAC,
                        onClick = { filter = LibraryFilter.LOCAL_FLAC },
                        modifier = Modifier.weight(1f)
                    )
                    LibraryCategoryCard(
                        title = "Playlists",
                        count = playlists.size,
                        icon = Icons.Rounded.QueueMusic,
                        iconTint = Color(0xFFBF5AF2),
                        selected = filter == LibraryFilter.PLAYLISTS,
                        onClick = { filter = LibraryFilter.PLAYLISTS },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "lib_section_title") {
            Text(
                text = filter.label,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AuraTheme.colors.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        if (filter == LibraryFilter.PLAYLISTS) {
            items(playlists, key = { it.id }) { playlist ->
                PlaylistHeroCard(
                    playlist = playlist,
                    onClick = {
                        if (playlist.tracks.isNotEmpty()) {
                            onPlayTracks(playlist.tracks, 0)
                        }
                    },
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .animateItem()
                )
            }
        } else {
            itemsIndexed(activeList, key = { _, t -> "${filter.name}_${t.id}" }) { index, track ->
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
}

@Composable
private fun LibraryCategoryCard(
    title: String,
    count: Int,
    icon: ImageVector,
    iconTint: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val radius = AuraTheme.customization.cardCornerRadiusDp.dp
    GlassCardSurface(
        shape = RoundedCornerShape(radius),
        tintColor = if (selected) AuraTheme.colors.accent.copy(alpha = 0.22f) else null,
        modifier = modifier
            .spotlightCard(cornerRadius = radius, spotlightColor = iconTint)
            .springPressScale(pressedScale = 0.96f, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = AuraTheme.colors.textPrimary
                )
                Text(
                    text = "$count items",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuraTheme.colors.textSecondary
                )
            }
        }
    }
}
