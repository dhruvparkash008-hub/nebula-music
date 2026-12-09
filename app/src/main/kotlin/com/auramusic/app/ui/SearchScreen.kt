package com.auramusic.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.network.CategorizedSearchResult
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.components.NebulaEmptyState
import com.auramusic.core.ui.components.NebulaLoadingIndicator
import com.auramusic.core.ui.components.PlaylistHeroCard
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.glass.GlassCardSurface
import com.auramusic.core.ui.theme.AuraFonts
import com.auramusic.core.ui.theme.AuraTheme

private val SEARCH_SUGGESTIONS = listOf("Arijit Singh", "A.R. Rahman", "Diljit Dosanjh", "Lo-Fi Beats", "Sufi", "The Weeknd")

@Composable
fun SearchScreen(
    query: String,
    results: List<Track>,
    isSearching: Boolean,
    currentTrackId: String?,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier,
    categorizedResults: CategorizedSearchResult = CategorizedSearchResult(),
    onArtistClick: (String) -> Unit = {},
    onPlaylistClick: (Playlist) -> Unit = {},
    onScrollDirectionChanged: (Boolean) -> Unit = {}
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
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

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        Text(
            text = "Search",
            fontFamily = AuraFonts.InstrumentSerif,
            fontSize = 38.sp,
            color = AuraTheme.colors.textPrimary,
            modifier = Modifier.padding(
                start = 20.dp,
                end = 20.dp,
                top = statusTop + 12.dp,
                bottom = 6.dp
            )
        )

        GlassCardSurface(
            shape = RoundedCornerShape(18.dp),
            showBorder = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text("Search songs, artists, or local files", color = AuraTheme.colors.textSecondary)
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = AuraTheme.colors.losslessGold
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = AuraTheme.colors.textSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    onSearch()
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = AuraTheme.colors.textPrimary,
                    unfocusedTextColor = AuraTheme.colors.textPrimary,
                    cursorColor = AuraTheme.colors.accent
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        val displayTracks = results.ifEmpty { categorizedResults.tracks }
        val hasAnyResults = displayTracks.isNotEmpty() ||
            categorizedResults.artists.isNotEmpty() ||
            categorizedResults.albums.isNotEmpty() ||
            categorizedResults.playlists.isNotEmpty()

        if (!hasAnyResults && !isSearching) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SEARCH_SUGGESTIONS, key = { it }) { suggestion ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                            onQueryChange(suggestion)
                            onSearch()
                        },
                        label = { Text(suggestion) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = AuraTheme.colors.surfaceCard,
                            labelColor = AuraTheme.colors.textSecondary
                        )
                    )
                }
            }
        }

        if (isSearching) {
            NebulaLoadingIndicator(label = "Searching Nebula...")
        } else if (!hasAnyResults && query.isNotBlank()) {
            NebulaEmptyState(
                icon = Icons.Rounded.MusicNote,
                title = "No tracks found",
                subtitle = "Try another song title, artist, or local FLAC track.",
                actionLabel = "Clear search",
                onAction = { onQueryChange("") }
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollDirectionConnection),
                contentPadding = PaddingValues(
                    top = 12.dp,
                    bottom = bottomInsetPadding.calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (categorizedResults.artists.isNotEmpty()) {
                    item(key = "artists_header", contentType = "header") {
                        SearchSectionHeader("Artists")
                    }
                    item(key = "artists_row", contentType = "shelf") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(
                                items = categorizedResults.artists,
                                key = { it.browseId ?: it.name }
                            ) { artist ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .width(80.dp)
                                        .clickable { onArtistClick(artist.name) }
                                ) {
                                    AuraArtwork(
                                        artworkUrl = artist.imageUrl,
                                        contentDescription = artist.name,
                                        cornerRadius = 36.dp,
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape)
                                    )
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = AuraTheme.colors.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                if (categorizedResults.albums.isNotEmpty()) {
                    item(key = "albums_header", contentType = "header") {
                        SearchSectionHeader("Albums")
                    }
                    item(key = "albums_row", contentType = "shelf") {
                        SearchPlaylistShelf(
                            items = categorizedResults.albums,
                            onPlaylistClick = onPlaylistClick
                        )
                    }
                }

                if (categorizedResults.playlists.isNotEmpty()) {
                    item(key = "playlists_header", contentType = "header") {
                        SearchSectionHeader("Playlists")
                    }
                    item(key = "playlists_row", contentType = "shelf") {
                        SearchPlaylistShelf(
                            items = categorizedResults.playlists,
                            onPlaylistClick = onPlaylistClick
                        )
                    }
                }

                if (displayTracks.isNotEmpty()) {
                    item(key = "songs_header", contentType = "header") {
                        SearchSectionHeader("Songs")
                    }
                    itemsIndexed(
                        items = displayTracks,
                        key = { idx, t -> "${idx}_${t.id}" },
                        contentType = { _, _ -> "track" }
                    ) { index, track ->
                        TrackRow(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            onClick = { onPlayTracks(displayTracks, index) },
                            onToggleLike = { onToggleLike(track) },
                            onMoreClick = { onTrackMoreClick(track) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = AuraTheme.colors.textPrimary,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
    )
}

@Composable
private fun SearchPlaylistShelf(
    items: List<Playlist>,
    onPlaylistClick: (Playlist) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items = items, key = { it.id }) { playlist ->
            PlaylistHeroCard(
                playlist = playlist,
                onClick = { onPlaylistClick(playlist) },
                cardWidth = 172.dp
            )
        }
    }
}
