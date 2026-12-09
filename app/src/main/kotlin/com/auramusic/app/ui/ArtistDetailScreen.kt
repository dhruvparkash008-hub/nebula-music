package com.auramusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.network.ArtistPageData
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.components.NebulaButton
import com.auramusic.core.ui.components.PlaylistHeroCard
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.theme.AuraTheme

@Composable
fun ArtistDetailScreen(
    artist: ArtistPageData,
    isLoading: Boolean,
    currentTrackId: String?,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onAlbumClick: (Playlist) -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var bioExpanded by remember(artist.name) { mutableStateOf(false) }
    val tracks = artist.topTracks

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AuraTheme.colors.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = AuraTheme.colors.textPrimary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = bottomInsetPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "artist_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AuraArtwork(
                        artworkUrl = artist.imageUrl,
                        contentDescription = artist.name,
                        cornerRadius = 90.dp,
                        modifier = Modifier.size(180.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (artist.subscribers.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(AuraTheme.colors.surfaceCardElevated)
                                .border(
                                    width = 0.8.dp,
                                    color = AuraTheme.colors.dividerSubtle,
                                    shape = RoundedCornerShape(50)
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = artist.subscribers,
                                style = MaterialTheme.typography.labelMedium,
                                color = AuraTheme.colors.textSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NebulaButton(
                            label = "Play Top",
                            icon = Icons.Rounded.PlayArrow,
                            enabled = tracks.isNotEmpty(),
                            onClick = { onPlayTracks(tracks, 0) },
                            modifier = Modifier.weight(1f)
                        )
                        NebulaButton(
                            label = "Shuffle",
                            icon = Icons.Rounded.Shuffle,
                            containerColor = AuraTheme.colors.surfaceCardElevated,
                            contentColor = AuraTheme.colors.textPrimary,
                            enabled = tracks.isNotEmpty(),
                            onClick = { onPlayTracks(tracks.shuffled(), 0) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (artist.description.isNotBlank()) {
                item(key = "artist_about") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(AuraTheme.colors.surfaceCard)
                            .border(
                                width = 0.8.dp,
                                color = AuraTheme.colors.dividerSubtle,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { bioExpanded = !bioExpanded }
                            .padding(14.dp)
                            .animateContentSize()
                    ) {
                        Text(
                            text = "About",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AuraTheme.colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = artist.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = AuraTheme.colors.textSecondary,
                            maxLines = if (bioExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item(key = "top_songs_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Top Songs",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary
                    )
                    if (isLoading && tracks.isNotEmpty()) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = AuraTheme.colors.accent
                        )
                    }
                }
            }

            if (isLoading && tracks.isEmpty()) {
                item(key = "artist_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AuraTheme.colors.accent)
                    }
                }
            } else {
                itemsIndexed(
                    items = tracks,
                    key = { index, track -> "artist_track_${track.id}_$index" },
                    contentType = { _, _ -> "track" }
                ) { index, track ->
                    TrackRow(
                        track = track,
                        isPlaying = track.id == currentTrackId,
                        onClick = { onPlayTracks(tracks, index) },
                        onToggleLike = { onToggleLike(track) },
                        onMoreClick = { onTrackMoreClick(track) },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .animateItem()
                    )
                }
            }

            if (artist.albums.isNotEmpty()) {
                item(key = "albums_header") {
                    Text(
                        text = "Albums & Singles",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
                item(key = "albums_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = artist.albums,
                            key = { it.id }
                        ) { album ->
                            PlaylistHeroCard(
                                playlist = album,
                                onClick = { onAlbumClick(album) },
                                cardWidth = 156.dp
                            )
                        }
                    }
                }
            }
        }
    }
}
