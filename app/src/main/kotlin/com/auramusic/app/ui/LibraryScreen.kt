package com.auramusic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.UploadFile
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.glass.GlassCardSurface
import com.auramusic.core.ui.motion.springPressScale
import com.auramusic.core.ui.theme.AuraTheme

private enum class LibraryFilterChip(val label: String) {
    PLAYLISTS("Playlists"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists")
}

private enum class LibraryFolder(val title: String, val icon: ImageVector) {
    LIKED("Liked", Icons.Rounded.Favorite),
    DOWNLOADED("Downloaded", Icons.Rounded.CheckCircleOutline),
    EXPORTED("Exported", Icons.Rounded.UploadFile),
    CACHED("Cached", Icons.Rounded.Cached),
    TOP_50("My top 50", Icons.Rounded.TrendingUp),
    BOTTOM_50("My bottom 50", Icons.Rounded.TrendingDown),
    LOCAL_MUSIC("Local Music", Icons.Rounded.Folder),
    TASTE_MIX("Taste Mix", Icons.Rounded.PlaylistPlay)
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
    var selectedChip by remember { mutableStateOf(LibraryFilterChip.PLAYLISTS) }
    var inAppSource by remember { mutableStateOf(true) }
    var activeFolder by remember { mutableStateOf<LibraryFolder?>(null) }
    var sortDescending by remember { mutableStateOf(false) }

    val allSongs = remember(likedTracks, downloadedTracks, localTracks) {
        (likedTracks + downloadedTracks + localTracks).distinctBy { it.id }
    }

    val folderTracks: List<Track> = remember(activeFolder, likedTracks, downloadedTracks, localTracks, allSongs) {
        when (activeFolder) {
            LibraryFolder.LIKED -> likedTracks
            LibraryFolder.DOWNLOADED -> downloadedTracks
            LibraryFolder.EXPORTED -> downloadedTracks
            LibraryFolder.CACHED -> allSongs.take(25)
            LibraryFolder.TOP_50 -> allSongs.take(50)
            LibraryFolder.BOTTOM_50 -> allSongs.asReversed().take(50)
            LibraryFolder.LOCAL_MUSIC -> localTracks
            LibraryFolder.TASTE_MIX -> allSongs.shuffled().take(25)
            null -> emptyList()
        }
    }

    val sortedPlaylists = remember(playlists, sortDescending) {
        if (sortDescending) playlists.reversed() else playlists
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
        // BitChord-style Header: "Library" + 4 action icons
        item(key = "lib_header", contentType = "header") {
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LibraryTopIconButton(
                        icon = Icons.Rounded.History,
                        contentDescription = "History",
                        onClick = { activeFolder = LibraryFolder.CACHED }
                    )
                    LibraryTopIconButton(
                        icon = Icons.Rounded.TrendingUp,
                        contentDescription = "Stats",
                        onClick = { activeFolder = LibraryFolder.TOP_50 }
                    )
                    LibraryTopIconButton(
                        icon = Icons.Rounded.Group,
                        contentDescription = "Scan Local Music",
                        onClick = onScanLocal
                    )
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, AuraTheme.colors.accent.copy(alpha = 0.7f), CircleShape)
                            .clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center
                    ) {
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

        // Filter Chips Row: Playlists | Songs | Albums | Artists
        item(key = "lib_chips", contentType = "chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryFilterChip.entries, key = { it.name }) { chip ->
                    val selected = selectedChip == chip && activeFolder == null
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (selected) AuraTheme.colors.surfaceCardElevated
                                else Color.White.copy(alpha = 0.06f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) AuraTheme.colors.accent.copy(alpha = 0.65f)
                                else Color.White.copy(alpha = 0.10f),
                                shape = CircleShape
                            )
                            .clickable {
                                activeFolder = null
                                selectedChip = chip
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) AuraTheme.colors.textPrimary else AuraTheme.colors.textSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // "In App Library | Spotify" Toggle Pill
        item(key = "lib_source_toggle", contentType = "toggle") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                    .padding(4.dp)
            ) {
                LibrarySourceTab(
                    label = "In App Library",
                    icon = Icons.Rounded.LibraryMusic,
                    selected = inAppSource,
                    onClick = { inAppSource = true },
                    modifier = Modifier.weight(1f)
                )
                LibrarySourceTab(
                    label = "Spotify",
                    icon = Icons.Rounded.MusicNote,
                    selected = !inAppSource,
                    onClick = { inAppSource = false },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // If a folder is opened, show back pill + its tracks
        if (activeFolder != null) {
            item(key = "lib_folder_back", contentType = "folder_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable { activeFolder = null }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = AuraTheme.colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = activeFolder!!.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = AuraTheme.colors.textPrimary
                        )
                    }
                    if (activeFolder == LibraryFolder.LOCAL_MUSIC) {
                        Text(
                            text = "Scan Device",
                            style = MaterialTheme.typography.labelLarge,
                            color = AuraTheme.colors.accent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onScanLocal)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (folderTracks.isEmpty()) {
                item(key = "lib_folder_empty") {
                    Text(
                        text = if (activeFolder == LibraryFolder.LOCAL_MUSIC) {
                            "No local audio scanned yet. Tap Scan Device above."
                        } else {
                            "No tracks in ${activeFolder!!.title} yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraTheme.colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                    )
                }
            } else {
                itemsIndexed(
                    items = folderTracks,
                    key = { _, t -> "folder_${activeFolder?.name}_${t.id}" },
                    contentType = { _, _ -> "track" }
                ) { index, track ->
                    TrackRow(
                        track = track,
                        isPlaying = track.id == currentTrackId,
                        onClick = { onPlayTracks(folderTracks, index) },
                        onToggleLike = { onToggleLike(track) },
                        onMoreClick = { onTrackMoreClick(track) },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .animateItem()
                    )
                }
            }
        } else {
            // 2-Column Folder Grid (8 items including single unified "Local Music" folder)
            item(key = "lib_folder_grid", contentType = "folder_grid") {
                val pairs = LibraryFolder.entries.chunked(2)
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pairs.forEach { rowFolders ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowFolders.forEach { folder ->
                                LibraryFolderPill(
                                    title = folder.title,
                                    icon = folder.icon,
                                    onClick = { activeFolder = folder },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (selectedChip == LibraryFilterChip.SONGS) {
                itemsIndexed(
                    items = allSongs,
                    key = { _, t -> "allsongs_${t.id}" },
                    contentType = { _, _ -> "track" }
                ) { index, track ->
                    TrackRow(
                        track = track,
                        isPlaying = track.id == currentTrackId,
                        onClick = { onPlayTracks(allSongs, index) },
                        onToggleLike = { onToggleLike(track) },
                        onMoreClick = { onTrackMoreClick(track) },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .animateItem()
                    )
                }
            } else {
                // Playlists Section Header + Sort Pill
                item(key = "lib_playlists_header", contentType = "section_header") {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Playlists",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = AuraTheme.colors.textPrimary
                            )
                            Text(
                                text = "${sortedPlaylists.size} playlists",
                                style = MaterialTheme.typography.bodySmall,
                                color = AuraTheme.colors.textSecondary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable { sortDescending = !sortDescending }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Date added",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AuraTheme.colors.textPrimary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable { sortDescending = !sortDescending }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropUp,
                                    contentDescription = "Sort",
                                    tint = AuraTheme.colors.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // 2-Column Playlists Grid
                val playlistRows = sortedPlaylists.chunked(2)
                itemsIndexed(
                    items = playlistRows,
                    key = { idx, row -> "pl_row_${idx}_${row.firstOrNull()?.id}" },
                    contentType = { _, _ -> "playlist_row" }
                ) { _, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        row.forEach { playlist ->
                            LibraryPlaylistGridCard(
                                playlist = playlist,
                                onClick = {
                                    if (playlist.tracks.isNotEmpty()) {
                                        onPlayTracks(playlist.tracks, 0)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTopIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(38.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = AuraTheme.colors.textPrimary,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun LibrarySourceTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) Color(0xFFE5E7EB) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color(0xFF0A0914) else AuraTheme.colors.textSecondary,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color(0xFF0A0914) else AuraTheme.colors.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun LibraryFolderPill(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCardSurface(
        shape = CircleShape,
        tintColor = Color.White.copy(alpha = 0.05f),
        modifier = modifier.springPressScale(pressedScale = 0.96f, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AuraTheme.colors.textPrimary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = AuraTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LibraryPlaylistGridCard(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val collageUrls = remember(playlist) {
        val urls = playlist.tracks.mapNotNull { it.artworkUrl }.distinct().take(4)
        if (urls.isEmpty() && playlist.artworkUrl != null) listOf(playlist.artworkUrl!!) else urls
    }
    Column(
        modifier = modifier.springPressScale(pressedScale = 0.96f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF161326)),
            contentAlignment = Alignment.Center
        ) {
            if (collageUrls.size >= 4) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AuraArtwork(artworkUrl = collageUrls[0], contentDescription = null, modifier = Modifier.weight(1f).fillMaxSize())
                        AuraArtwork(artworkUrl = collageUrls[1], contentDescription = null, modifier = Modifier.weight(1f).fillMaxSize())
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AuraArtwork(artworkUrl = collageUrls[2], contentDescription = null, modifier = Modifier.weight(1f).fillMaxSize())
                        AuraArtwork(artworkUrl = collageUrls[3], contentDescription = null, modifier = Modifier.weight(1f).fillMaxSize())
                    }
                }
            } else if (collageUrls.isNotEmpty()) {
                AuraArtwork(
                    artworkUrl = collageUrls.first(),
                    contentDescription = playlist.title,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = AuraTheme.colors.textSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.size(56.dp)
                )
            }
        }
        Text(
            text = playlist.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = AuraTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${playlist.tracks.size} songs",
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.sp,
            color = AuraTheme.colors.textSecondary,
            maxLines = 1
        )
    }
}
