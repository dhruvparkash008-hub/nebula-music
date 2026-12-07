package com.auramusic.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.auramusic.core.ui.components.NebulaEmptyState
import com.auramusic.core.ui.components.NebulaLoadingIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.Track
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
    onDownloadTrack: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 12.dp)
    ) {
        Text(
            text = "Search",
            fontFamily = AuraFonts.InstrumentSerif,
            fontSize = 38.sp,
            color = AuraTheme.colors.textPrimary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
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

        if (results.isEmpty() && !isSearching) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SEARCH_SUGGESTIONS, key = { it }) { suggestion ->
                    FilterChip(
                        selected = false,
                        onClick = {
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
        } else if (results.isEmpty() && query.isNotBlank()) {
            NebulaEmptyState(
                icon = Icons.Rounded.MusicNote,
                title = "No tracks found",
                subtitle = "Try another song title, artist, or local FLAC track.",
                actionLabel = "Clear search",
                onAction = { onQueryChange("") }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 12.dp,
                    bottom = bottomInsetPadding.calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(results, key = { _, t -> t.id }) { index, track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .animateItem(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackRow(
                            track = track,
                            isPlaying = track.id == currentTrackId,
                            onClick = { onPlayTracks(results, index) },
                            onToggleLike = { onToggleLike(track) },
                            onMoreClick = { onTrackMoreClick(track) },
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDownloadTrack(track) }) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Download",
                                tint = if (track.isDownloaded) AuraTheme.colors.accent else AuraTheme.colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
