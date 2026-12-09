package com.auramusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.ConnectedAccountsState
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.model.UiCustomizationConfig
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.components.NebulaButton
import com.auramusic.core.ui.components.TrackRow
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
    TOP_50("My top 50", Icons.AutoMirrored.Rounded.TrendingUp),
    BOTTOM_50("My bottom 50", Icons.AutoMirrored.Rounded.TrendingDown),
    LOCAL_MUSIC("Local Music", Icons.Rounded.Folder),
    TASTE_MIX("Taste Mix", Icons.AutoMirrored.Rounded.PlaylistPlay)
}

@Composable
fun LibraryScreen(
    localTracks: List<Track>,
    downloadedTracks: List<Track>,
    likedTracks: List<Track>,
    playlists: List<Playlist>,
    prebuiltPlaylists: List<Playlist>,
    spotifyPlaylists: List<Playlist>,
    accountsState: ConnectedAccountsState,
    uiConfig: UiCustomizationConfig,
    currentTrackId: String?,
    onScanLocal: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onUpdateUiConfig: (UiCustomizationConfig) -> Unit,
    onPickAvatarPhoto: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onPlaylistClick: (Playlist) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onScrollDirectionChanged: (Boolean) -> Unit = {}
) {
    val listState = rememberLazyListState()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val scrollDirectionConnection = remember(onScrollDirectionChanged) {
        var accumulatedDelta = 0f
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy != 0f) {
                    if ((dy < 0f && accumulatedDelta > 0f) || (dy > 0f && accumulatedDelta < 0f)) {
                        accumulatedDelta = 0f
                    }
                    accumulatedDelta += dy
                    if (accumulatedDelta < -24f) {
                        onScrollDirectionChanged(true)
                        accumulatedDelta = 0f
                    } else if (accumulatedDelta > 24f) {
                        onScrollDirectionChanged(false)
                        accumulatedDelta = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    val isAtTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }
    LaunchedEffect(isAtTop) {
        if (isAtTop) onScrollDirectionChanged(false)
    }

    var selectedChip by remember { mutableStateOf(LibraryFilterChip.PLAYLISTS) }
    var inAppSource by remember { mutableStateOf(true) }
    var activeFolder by remember { mutableStateOf<LibraryFolder?>(null) }
    var sortDescending by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    BackHandler(enabled = activeFolder != null) {
        activeFolder = null
    }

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

    val combinedPlaylists = remember(selectedChip, inAppSource, playlists, prebuiltPlaylists, spotifyPlaylists, allSongs) {
        val base = if (inAppSource) {
            if (selectedChip == LibraryFilterChip.ALBUMS) {
                val merged = (playlists + prebuiltPlaylists).distinctBy { it.id }
                val albumPlaylists = merged.filter { it.id.startsWith("MPRE") || it.id.startsWith("OLAK") }
                val songAlbums = allSongs
                    .filter { it.album.isNotBlank() }
                    .groupBy { it.album.trim() }
                    .map { (album, tracks) ->
                        Playlist(
                            id = "alb_grp_$album",
                            title = album,
                            artworkUrl = tracks.firstOrNull()?.artworkUrl,
                            tracks = tracks
                        )
                    }
                (albumPlaylists + songAlbums).distinctBy { it.id }
            } else {
                playlists.distinctBy { it.id }
            }
        } else {
            val sp = spotifyPlaylists.distinctBy { it.id }
            if (selectedChip == LibraryFilterChip.ALBUMS) {
                sp.filter { it.id.startsWith("MPRE") || it.id.startsWith("OLAK") || it.description.contains("album", ignoreCase = true) }
            } else {
                sp
            }
        }
        base
    }

    val sortedPlaylists = remember(combinedPlaylists, sortDescending) {
        val deduped = combinedPlaylists.distinctBy { it.id }
        if (sortDescending) deduped.reversed() else deduped
    }

    val groupedArtists = remember(allSongs) {
        allSongs.groupBy {
            it.artist.split(",", "&", "feat.", "ft.", "•").firstOrNull()?.trim().orEmpty().ifBlank { it.artist }
        }.entries.toList()
    }

    val squircleChip = RoundedCornerShape(16.dp)
    val squirclePill = RoundedCornerShape(20.dp)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTabletOrLandscape = maxWidth >= 600.dp
        val folderColumns = if (isTabletOrLandscape) 4 else 2
        val playlistColumns = when {
            maxWidth >= 840.dp -> 4
            isTabletOrLandscape -> 3
            else -> 2
        }
        val playlistRows = remember(sortedPlaylists, playlistColumns) {
            sortedPlaylists.chunked(playlistColumns)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollDirectionConnection),
            contentPadding = PaddingValues(
                top = statusTop + 16.dp,
                bottom = bottomInsetPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
        // Unified Top Bar: "Library" + Squircle Capsule with animated Settings icon
        item(key = "lib_header", contentType = "header") {
            NebulaTopHeaderBar(
                title = "Library",
                subtitle = null,
                useEditorialSerif = true,
                showSettingsInPill = true,
                downloadedTracks = downloadedTracks,
                currentTrackId = currentTrackId,
                accountsState = accountsState,
                uiConfig = uiConfig,
                onPlayTracks = onPlayTracks,
                onToggleLike = onToggleLike,
                onTrackMoreClick = onTrackMoreClick,
                onOpenSettings = onOpenSettings,
                onUpdateUiConfig = onUpdateUiConfig,
                onPickAvatarPhoto = onPickAvatarPhoto
            )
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
                            .sizeIn(minHeight = 42.dp)
                            .clip(squircleChip)
                            .background(
                                if (selected) AuraTheme.colors.surfaceCardElevated
                                else AuraTheme.colors.surfaceCard
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) AuraTheme.colors.accent.copy(alpha = 0.65f)
                                else AuraTheme.colors.dividerSubtle,
                                shape = squircleChip
                            )
                            .springPressScale(pressedScale = 0.95f) {
                                activeFolder = null
                                selectedChip = chip
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) AuraTheme.colors.textPrimary else AuraTheme.colors.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // "In App Library | Spotify" Squircle Toggle Pill
        if (selectedChip != LibraryFilterChip.SONGS && selectedChip != LibraryFilterChip.ARTISTS) {
            item(key = "lib_source_toggle", contentType = "toggle") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(squirclePill)
                        .background(AuraTheme.colors.surfaceCard)
                        .border(1.dp, AuraTheme.colors.dividerSubtle, squirclePill)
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
        }

        // Opened Folder View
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
                            .clip(squircleChip)
                            .background(AuraTheme.colors.surfaceCardElevated)
                            .clickable { activeFolder = null }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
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
                                .clip(squircleChip)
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
            // Adaptive Squircle Folder Grid (2 columns on phone, 4 columns on tablet/landscape)
            item(key = "lib_folder_grid", contentType = "folder_grid") {
                val rows = LibraryFolder.entries.chunked(folderColumns)
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rows.forEach { rowFolders ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowFolders.forEach { folder ->
                                LibraryFolderSquircle(
                                    title = folder.title,
                                    icon = folder.icon,
                                    onClick = { activeFolder = folder },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(folderColumns - rowFolders.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            when (selectedChip) {
                LibraryFilterChip.SONGS -> {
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
                }

                LibraryFilterChip.ARTISTS -> {
                    items(
                        items = groupedArtists,
                        key = { "lib_art_${it.key}" },
                        contentType = { "artist" }
                    ) { (artist, tracks) ->
                        TrackRow(
                            track = tracks.first().copy(
                                title = artist,
                                artist = "${tracks.size} ${if (tracks.size == 1) "track" else "tracks"}",
                                durationMs = 0L,
                                isDownloaded = false
                            ),
                            isPlaying = false,
                            onClick = { onArtistClick(artist) },
                            onToggleLike = null,
                            onMoreClick = null,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }

                else -> {
                    // Playlists / Albums Section Header + Uiverse "+ New Playlist" Button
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
                                    text = if (selectedChip == LibraryFilterChip.ALBUMS) "Albums & Mixes" else "Playlists",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = AuraTheme.colors.textPrimary
                                )
                                Text(
                                    text = "${sortedPlaylists.size} items",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AuraTheme.colors.textSecondary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(AuraTheme.colors.surfaceCardElevated)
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
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(AuraTheme.colors.surfaceCardElevated)
                                            .clickable { sortDescending = !sortDescending }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (sortDescending) Icons.Rounded.ArrowDropDown else Icons.Rounded.ArrowDropUp,
                                            contentDescription = "Sort",
                                            tint = AuraTheme.colors.textPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                // Matte obsidian "+ New Playlist" Button
                                NebulaButton(
                                    label = "New Playlist",
                                    icon = Icons.Rounded.Add,
                                    containerColor = AuraTheme.colors.surfaceCardElevated,
                                    contentColor = AuraTheme.colors.textPrimary,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    onClick = { showCreatePlaylistDialog = true }
                                )
                            }
                        }
                    }

                    // Adaptive Playlists & Prebuilt Albums Grid (2 cols phone, 3-4 cols tablet/landscape)
                    if (!inAppSource && sortedPlaylists.isEmpty()) {
                        item(key = "lib_spotify_empty", contentType = "empty_state") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (accountsState.spotifyConnected) {
                                        "No Spotify playlists synced yet."
                                    } else {
                                        "Connect Spotify in Settings to sync your playlists."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AuraTheme.colors.textSecondary
                                )
                                NebulaButton(
                                    label = "Open Settings",
                                    containerColor = AuraTheme.colors.surfaceCardElevated,
                                    contentColor = AuraTheme.colors.textPrimary,
                                    onClick = onOpenSettings
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = playlistRows,
                            key = { rowIdx, row -> "pl_row_${rowIdx}_${row.joinToString("_") { it.id }}" },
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
                                            } else {
                                                onPlaylistClick(playlist)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(playlistColumns - row.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = AuraTheme.colors.obsidianElevated,
            titleContentColor = AuraTheme.colors.textPrimary,
            textContentColor = AuraTheme.colors.textPrimary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Create Playlist", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newPlaylistName.isNotBlank(),
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            onCreatePlaylist(newPlaylistName)
                            newPlaylistName = ""
                            showCreatePlaylistDialog = false
                        }
                    }
                ) {
                    Text(
                        "Create",
                        color = if (newPlaylistName.isNotBlank()) AuraTheme.colors.accent else AuraTheme.colors.textSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("Cancel", color = AuraTheme.colors.textSecondary)
                }
            }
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
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) AuraTheme.colors.textPrimary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) AuraTheme.colors.obsidian else AuraTheme.colors.textSecondary,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) AuraTheme.colors.obsidian else AuraTheme.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryFolderSquircle(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folderShape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .clip(folderShape)
            .background(AuraTheme.colors.surfaceCardElevated)
            .border(1.dp, AuraTheme.colors.dividerSubtle, folderShape)
            .springPressScale(pressedScale = 0.96f, onClick = onClick)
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
                .clip(RoundedCornerShape(22.dp))
                .background(AuraTheme.colors.surfaceCard),
            contentAlignment = Alignment.Center
        ) {
            if (collageUrls.size >= 4) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AuraArtwork(artworkUrl = collageUrls[0], contentDescription = null, cornerRadius = 0.dp, showSpecularBorder = false, decodeSizePx = 192, modifier = Modifier.weight(1f).fillMaxSize())
                        AuraArtwork(artworkUrl = collageUrls[1], contentDescription = null, cornerRadius = 0.dp, showSpecularBorder = false, decodeSizePx = 192, modifier = Modifier.weight(1f).fillMaxSize())
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AuraArtwork(artworkUrl = collageUrls[2], contentDescription = null, cornerRadius = 0.dp, showSpecularBorder = false, decodeSizePx = 192, modifier = Modifier.weight(1f).fillMaxSize())
                        AuraArtwork(artworkUrl = collageUrls[3], contentDescription = null, cornerRadius = 0.dp, showSpecularBorder = false, decodeSizePx = 192, modifier = Modifier.weight(1f).fillMaxSize())
                    }
                }
            } else if (collageUrls.isNotEmpty()) {
                AuraArtwork(
                    artworkUrl = collageUrls.first(),
                    contentDescription = playlist.title,
                    cornerRadius = 22.dp,
                    decodeSizePx = 384,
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
        val count = playlist.tracks.size.coerceAtLeast(playlist.trackCount)
        Text(
            text = if (count <= 0 && playlist.tracks.isEmpty()) {
                playlist.description.ifBlank { "Playlist" }
            } else {
                "$count songs"
            },
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.sp,
            color = AuraTheme.colors.textSecondary,
            maxLines = 1
        )
    }
}
