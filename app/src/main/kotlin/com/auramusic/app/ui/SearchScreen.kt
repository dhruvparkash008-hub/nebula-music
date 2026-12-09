package com.auramusic.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.NebulaEmptyState
import com.auramusic.core.ui.components.NebulaLoadingIndicator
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

        if (results.isEmpty() && !isSearching) {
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
                itemsIndexed(
                    items = results,
                    key = { idx, t -> "${idx}_${t.id}" },
                    contentType = { _, _ -> "track" }
                ) { index, track ->
                    TrackRow(
                        track = track,
                        isPlaying = track.id == currentTrackId,
                        onClick = { onPlayTracks(results, index) },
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
