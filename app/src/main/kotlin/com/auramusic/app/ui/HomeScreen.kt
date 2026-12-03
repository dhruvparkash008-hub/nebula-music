package com.auramusic.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.app.R
import com.auramusic.core.model.AiRecommendationSet
import com.auramusic.core.model.ConnectedAccountsState
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.model.UiCustomizationConfig
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.glass.GlassCardSurface
import com.auramusic.core.ui.motion.springPressScale
import com.auramusic.core.ui.reactbits.ShinyText
import com.auramusic.core.ui.theme.AuraFonts
import com.auramusic.core.ui.theme.AuraTheme
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class CosmicAvatarPreset(val id: String, val label: String, val drawableRes: Int) {
    SATURN("SATURN", "Saturn", R.drawable.avatar_saturn),
    NEBULA_STAR("NEBULA_STAR", "Nebula Star", R.drawable.avatar_nebula_star),
    CRESCENT_MOON("CRESCENT_MOON", "Lunar Moon", R.drawable.avatar_moon),
    GALAXY("GALAXY", "Spiral Galaxy", R.drawable.avatar_galaxy);

    companion object {
        fun fromId(id: String): CosmicAvatarPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SATURN
    }
}

private enum class MoodCardSpec(
    val title: String,
    val subtitle: String,
    val query: String,
    val startColor: Color,
    val endColor: Color
) {
    ROMANTIC("Romantic", "Heartbeats & ballads", "romantic hindi english hits", Color(0xFFBE185D), Color(0xFF6D28D9)),
    SUFI_CHILL("Sufi & Chill", "Soulful acoustics", "sufi soulful acoustic chill", Color(0xFF312E81), Color(0xFF0F766E)),
    PARTY("Punjabi Party", "High energy grooves", "punjabi party dance hits", Color(0xFFD97706), Color(0xFFE11D48)),
    FOCUS("Focus Lo-Fi", "Deep flow state", "lofi chill instrumental study", Color(0xFF065F46), Color(0xFF1E3A8A)),
    WORKOUT("Energy", "Pulse & bass", "workout gym electronic bass", Color(0xFF991B1B), Color(0xFFEA580C)),
    LATE_NIGHT("Late Night", "Midnight cosmos", "late night slow reverb indie", Color(0xFF4C1D95), Color(0xFF0F172A))
}

private fun swaraGreeting(): Pair<String, String> {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Suprabhat" to "Morning Raga & Fresh Mixes"
        in 12..16 -> "Dopahar" to "Midday Flow & Focus"
        in 17..20 -> "Sandhya" to "Evening Acoustic & Chill"
        else -> "Ratri" to "Late Night & Deep Bass"
    }
}

private fun primaryArtistOf(artist: String): String =
    artist.split(",", "&", "feat.", "ft.", "•").firstOrNull()?.trim().orEmpty().ifBlank { artist }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    homeFeed: List<Playlist>,
    quickPicks: List<Track>,
    infiniteShelves: List<Pair<String, List<Track>>>,
    isLoadingMore: Boolean,
    recentlyPlayed: List<Track>,
    downloadedTracks: List<Track>,
    artistPhotos: Map<String, String>,
    accountsState: ConnectedAccountsState,
    uiConfig: UiCustomizationConfig,
    aiRecommendation: AiRecommendationSet?,
    isLoading: Boolean,
    currentTrackId: String?,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onRefreshFeed: (String?) -> Unit,
    onLoadMore: () -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onOpenAiHub: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateUiConfig: (UiCustomizationConfig) -> Unit,
    onPickAvatarPhoto: () -> Unit,
    onScrollDirectionChanged: (Boolean) -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var selectedMood by remember { mutableStateOf<MoodCardSpec?>(null) }
    var lastIndex by remember { mutableIntStateOf(0) }
    var lastOffset by remember { mutableIntStateOf(0) }
    var showAvatarPicker by remember { mutableStateOf(false) }
    var showDownloadsSheet by remember { mutableStateOf(false) }
    val (greeting, subtitle) = remember { swaraGreeting() }

    LaunchedEffect(listState) {
        snapshotFlow {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, lastVisible to total)
        }.collect { (index, offset, scrollWindow) ->
            val scrollingDown = if (index != lastIndex) index > lastIndex else offset > lastOffset + 12
            val scrollingUp = if (index != lastIndex) index < lastIndex else offset < lastOffset - 12
            if (scrollingDown) onScrollDirectionChanged(true)
            else if (scrollingUp || (index == 0 && offset == 0)) onScrollDirectionChanged(false)
            lastIndex = index
            lastOffset = offset

            val (lastVisible, total) = scrollWindow
            if (total > 2 && lastVisible >= total - 3) {
                onLoadMore()
            }
        }
    }

    // Build deduplicated sections so songs, albums, and artists do not repeat across Home
    val topPickTracks = remember(recentlyPlayed, quickPicks) {
        val artistFreq = recentlyPlayed.groupingBy { primaryArtistOf(it.artist) }.eachCount()
        val combined = (recentlyPlayed + quickPicks).distinctBy { it.videoId ?: it.id }
        combined
            .sortedByDescending { artistFreq[primaryArtistOf(it.artist)] ?: 0 }
            .distinctBy { primaryArtistOf(it.artist).lowercase() }
            .take(8)
    }

    val recentTracks = remember(recentlyPlayed, quickPicks, topPickTracks) {
        val topIds = topPickTracks.map { it.id }.toSet()
        val base = recentlyPlayed.ifEmpty { quickPicks.filterNot { it.id in topIds } }
        base.distinctBy { it.videoId ?: it.id }.take(12)
    }

    val allDiscoveryTracks = remember(infiniteShelves, quickPicks, topPickTracks, recentTracks) {
        val usedIds = (topPickTracks + recentTracks).map { it.videoId ?: it.id }.toSet()
        val usedTitles = (topPickTracks + recentTracks).map { it.title.lowercase().trim() }.toSet()
        (infiniteShelves.flatMap { it.second } + quickPicks)
            .distinctBy { it.videoId ?: it.id }
            .filter { t ->
                val key = t.videoId ?: t.id
                key !in usedIds && t.title.lowercase().trim() !in usedTitles
            }
    }

    val trendingSongColumns = remember(allDiscoveryTracks) {
        allDiscoveryTracks.take(12).chunked(4)
    }
    val videoHighlightTracks = remember(allDiscoveryTracks) {
        allDiscoveryTracks.drop(12).take(8)
    }
    val albumMixPlaylists = remember(homeFeed) {
        homeFeed.distinctBy { it.title.lowercase().trim() }.take(8)
    }
    val communityPlaylists = remember(homeFeed, albumMixPlaylists) {
        val used = albumMixPlaylists.map { it.id }.toSet()
        homeFeed.filterNot { it.id in used }.distinctBy { it.title.lowercase().trim() }.take(8)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 14.dp,
            bottom = bottomInsetPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // 1. Header: Greeting on left + Unified Downloads & Cosmic/Google Avatar Capsule on right
        item(key = "home_header", contentType = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        fontFamily = AuraFonts.InstrumentSerif,
                        fontSize = 38.sp,
                        lineHeight = 42.sp,
                        color = AuraTheme.colors.textPrimary
                    )
                    ShinyText(
                        text = subtitle,
                        baseColor = AuraTheme.colors.losslessGold,
                        shineColor = AuraTheme.colors.textPrimary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Uiverse / M3 Expressive Capsule: Downloads (Left) + Avatar (Right)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { showDownloadsSheet = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "All Downloads",
                            tint = AuraTheme.colors.textPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { showAvatarPicker = true },
                        contentAlignment = Alignment.Center
                    ) {
                        val photoUri = uiConfig.customAvatarUri
                            ?: accountsState.youtubeMusicAccountPhotoUrl?.takeIf { accountsState.youtubeMusicConnected }
                        if (!photoUri.isNullOrBlank()) {
                            AuraArtwork(
                                artworkUrl = photoUri,
                                contentDescription = "Account Avatar",
                                cornerRadius = 18.dp,
                                showSpecularBorder = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CosmicPlanetAvatar(
                                preset = CosmicAvatarPreset.fromId(uiConfig.cosmicAvatarPreset),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        if (isLoading && quickPicks.isEmpty() && homeFeed.isEmpty()) {
            item(key = "home_loading", contentType = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AuraTheme.colors.accent)
                }
            }
        }

        // 2. Top Picks for You (Tall Artist-First Portrait Cards)
        if (topPickTracks.isNotEmpty()) {
            item(key = "home_top_picks", contentType = "top_picks") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Top Picks for You",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = topPickTracks,
                            key = { _, t -> "top_pick_${t.id}" }
                        ) { index, track ->
                            val primaryArtist = primaryArtistOf(track.artist)
                            val artistPhoto = artistPhotos[primaryArtist] ?: track.artworkUrl
                            TopPickArtistCard(
                                track = track,
                                artistName = primaryArtist,
                                imageUrl = artistPhoto,
                                isRepeated = recentlyPlayed.any { primaryArtistOf(it.artist) == primaryArtist },
                                onClick = { onPlayTracks(topPickTracks, index) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Recents (4-Row-Per-Column Horizontal Shelf)
        if (recentTracks.isNotEmpty()) {
            item(key = "home_recents", contentType = "recents") {
                val columns = remember(recentTracks) { recentTracks.chunked(4) }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Recents",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = columns,
                            key = { colIdx, col -> "recent_col_${colIdx}_${col.firstOrNull()?.id}" }
                        ) { colIdx, colTracks ->
                            Column(
                                modifier = Modifier.width(296.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                colTracks.forEachIndexed { rowIdx, track ->
                                    CompactHomeSongRow(
                                        track = track,
                                        isPlaying = track.id == currentTrackId,
                                        onClick = { onPlayTracks(recentTracks, colIdx * 4 + rowIdx) },
                                        onMoreClick = { onTrackMoreClick(track) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Find Your Mood (Colorful Cards with Looping Mood-Expression Animations)
        item(key = "home_find_mood", contentType = "moods") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Find Your Mood",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = AuraTheme.colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(MoodCardSpec.entries, key = { it.name }) { spec ->
                        AnimatedMoodCard(
                            spec = spec,
                            selected = selectedMood == spec,
                            onClick = {
                                selectedMood = spec
                                onRefreshFeed(spec.query)
                            }
                        )
                    }
                }
            }
        }

        // 5. Albums for You (Square Non-Repetitive Cards)
        if (albumMixPlaylists.isNotEmpty()) {
            item(key = "home_albums_for_you", contentType = "albums") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Albums for you",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(albumMixPlaylists, key = { "alb_${it.id}" }) { playlist ->
                            SquareEditorialCard(
                                title = playlist.title,
                                subtitle = "Album • ${playlist.tracks.size} tracks",
                                artworkUrl = playlist.artworkUrl ?: playlist.tracks.firstOrNull()?.artworkUrl,
                                onClick = { onPlaylistClick(playlist) }
                            )
                        }
                    }
                }
            }
        }

        // 6. Trending Songs for You (Non-Repetitive 4-Row Horizontal Shelf)
        if (trendingSongColumns.isNotEmpty()) {
            item(key = "home_trending_songs", contentType = "trending") {
                val flatTrending = remember(trendingSongColumns) { trendingSongColumns.flatten() }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Trending songs for you",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = trendingSongColumns,
                            key = { colIdx, col -> "trend_col_${colIdx}_${col.firstOrNull()?.id}" }
                        ) { colIdx, colTracks ->
                            Column(
                                modifier = Modifier.width(296.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                colTracks.forEachIndexed { rowIdx, track ->
                                    CompactHomeSongRow(
                                        track = track,
                                        isPlaying = track.id == currentTrackId,
                                        onClick = { onPlayTracks(flatTrending, colIdx * 4 + rowIdx) },
                                        onMoreClick = { onTrackMoreClick(track) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Live Performances & Music Videos (16:9 Widescreen Cards)
        if (videoHighlightTracks.isNotEmpty()) {
            item(key = "home_live_videos", contentType = "videos") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Live performances & videos",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = videoHighlightTracks,
                            key = { _, t -> "vid_${t.id}" }
                        ) { index, track ->
                            WidescreenVideoCard(
                                track = track,
                                onClick = { onPlayTracks(videoHighlightTracks, index) }
                            )
                        }
                    }
                }
            }
        }

        // 8. From the Community / Mixed for You
        if (communityPlaylists.isNotEmpty()) {
            item(key = "home_community", contentType = "community") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Mixed for you",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(communityPlaylists, key = { "comm_${it.id}" }) { playlist ->
                            SquareEditorialCard(
                                title = playlist.title,
                                subtitle = "${playlist.tracks.size} songs",
                                artworkUrl = playlist.artworkUrl ?: playlist.tracks.firstOrNull()?.artworkUrl,
                                onClick = { onPlaylistClick(playlist) }
                            )
                        }
                    }
                }
            }
        }

        if (isLoadingMore) {
            item(key = "home_loading_more", contentType = "loading_more") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = AuraTheme.colors.accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }

    // Cosmic Avatar Picker Sheet (Planet / Star presets, Gallery Photo, or Settings)
    if (showAvatarPicker) {
        ModalBottomSheet(
            onDismissRequest = { showAvatarPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF0E0C1D),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Cosmic Avatar",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = if (accountsState.youtubeMusicConnected) {
                        "Google account connected (${accountsState.youtubeMusicAccountName ?: "YouTube Music"}). Pick a planet/star or your own photo."
                    } else {
                        "Pick a planet or star emblem, or upload your own photo."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f)
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(CosmicAvatarPreset.entries, key = { it.id }) { preset ->
                        val selected = uiConfig.customAvatarUri == null &&
                            uiConfig.cosmicAvatarPreset.equals(preset.id, ignoreCase = true)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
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
                            CosmicPlanetAvatar(preset = preset, modifier = Modifier.size(52.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassCardSurface(
                        shape = RoundedCornerShape(14.dp),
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
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Choose Photo", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                    GlassCardSurface(
                        shape = RoundedCornerShape(14.dp),
                        tintColor = Color.White.copy(alpha = 0.08f),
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
                            Icon(Icons.Rounded.Settings, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Settings", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // All Downloads Sheet (triggered by top-right download button)
    if (showDownloadsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDownloadsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF0E0C1D),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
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
                        color = Color.White
                    )
                }
                if (downloadedTracks.isEmpty()) {
                    Text(
                        text = "No downloaded tracks yet. Tap Download from any track menu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.68f),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(360.dp),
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
                                onMoreClick = { onTrackMoreClick(track) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun TopPickArtistCard(
    track: Track,
    artistName: String,
    imageUrl: String?,
    isRepeated: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(216.dp)
            .height(290.dp)
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
            .springPressScale(pressedScale = 0.96f, onClick = onClick)
    ) {
        AuraArtwork(
            artworkUrl = imageUrl,
            contentDescription = artistName,
            cornerRadius = 24.dp,
            showSpecularBorder = false,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color(0x28060510),
                        1.0f to Color(0xE8060510)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (isRepeated) "On Repeat • $artistName" else "New from $artistName",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.album.ifBlank { "Single" },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactHomeSongRow(
    track: Track,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AuraArtwork(
            artworkUrl = track.artworkUrl,
            contentDescription = track.title,
            cornerRadius = 8.dp,
            showSpecularBorder = false,
            modifier = Modifier.size(48.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isPlaying) AuraTheme.colors.accent else AuraTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = AuraTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onMoreClick, modifier = Modifier.size(30.dp)) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More",
                tint = AuraTheme.colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AnimatedMoodCard(
    spec: MoodCardSpec,
    selected: Boolean,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "Mood_${spec.name}")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "MoodPulse"
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "MoodSpin"
    )

    Box(
        modifier = Modifier
            .width(168.dp)
            .height(106.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(spec.startColor, spec.endColor)))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.24f),
                shape = RoundedCornerShape(22.dp)
            )
            .springPressScale(pressedScale = 0.95f, onClick = onClick)
            .padding(14.dp)
    ) {
        // Continuous Line-Emoji Mood Expression Animation on top-right
        Canvas(
            modifier = Modifier
                .size(44.dp)
                .align(Alignment.TopEnd)
        ) {
            val w = size.width
            val h = size.height
            val c = Offset(w / 2f, h / 2f)
            val r = w * 0.36f
            val stroke = Stroke(width = 2.6f, cap = StrokeCap.Round)
            val ink = Color.White.copy(alpha = 0.94f)

            when (spec) {
                MoodCardSpec.ROMANTIC -> {
                    val beat = 0.85f + 0.28f * pulse
                    drawCircle(ink, radius = r, center = c, style = stroke)
                    // Pulsing heart-eyes
                    for (side in listOf(-1f, 1f)) {
                        val ex = c.x + side * r * 0.36f
                        val ey = c.y - r * 0.14f
                        val hr = r * 0.16f * beat
                        val heart = Path().apply {
                            moveTo(ex, ey + hr * 0.7f)
                            cubicTo(ex - hr * 1.4f, ey - hr * 0.2f, ex - hr * 0.7f, ey - hr * 1.3f, ex, ey - hr * 0.4f)
                            cubicTo(ex + hr * 0.7f, ey - hr * 1.3f, ex + hr * 1.4f, ey - hr * 0.2f, ex, ey + hr * 0.7f)
                        }
                        drawPath(heart, color = ink, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
                    }
                    // Warm smile arc
                    drawArc(
                        color = ink,
                        startAngle = 20f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(c.x - r * 0.42f, c.y - r * 0.05f),
                        size = Size(r * 0.84f, r * 0.58f),
                        style = stroke
                    )
                }
                MoodCardSpec.SUFI_CHILL -> {
                    val sway = (pulse - 0.5f) * 3f
                    val center = Offset(c.x, c.y + sway)
                    drawCircle(ink, radius = r, center = center, style = stroke)
                    // Peaceful closed eyes (◡ ◡)
                    for (side in listOf(-1f, 1f)) {
                        val ex = center.x + side * r * 0.35f
                        drawArc(
                            color = ink,
                            startAngle = 15f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(ex - r * 0.18f, center.y - r * 0.26f),
                            size = Size(r * 0.36f, r * 0.24f),
                            style = stroke
                        )
                    }
                    // Serene smile
                    drawArc(
                        color = ink,
                        startAngle = 25f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = Offset(center.x - r * 0.36f, center.y + r * 0.04f),
                        size = Size(r * 0.72f, r * 0.46f),
                        style = stroke
                    )
                }
                MoodCardSpec.PARTY -> {
                    rotate(-7f + 14f * pulse, pivot = c) {
                        drawCircle(ink, radius = r, center = c, style = stroke)
                        // Winking left eye + cheerful right arc
                        drawLine(
                            color = ink,
                            start = Offset(c.x - r * 0.48f, c.y - r * 0.18f),
                            end = Offset(c.x - r * 0.18f, c.y - r * 0.18f),
                            strokeWidth = 2.6f,
                            cap = StrokeCap.Round
                        )
                        drawArc(
                            color = ink,
                            startAngle = 195f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(c.x + r * 0.16f, c.y - r * 0.28f),
                            size = Size(r * 0.34f, r * 0.24f),
                            style = stroke
                        )
                        // Big party grin
                        drawArc(
                            color = ink,
                            startAngle = 10f,
                            sweepAngle = 160f,
                            useCenter = false,
                            topLeft = Offset(c.x - r * 0.48f, c.y - r * 0.02f),
                            size = Size(r * 0.96f, r * 0.66f),
                            style = stroke
                        )
                    }
                }
                MoodCardSpec.FOCUS -> {
                    val bob = (pulse - 0.5f) * 2.5f
                    val center = Offset(c.x, c.y + bob)
                    drawCircle(ink, radius = r * 0.88f, center = center, style = stroke)
                    // Headphones band + earcups
                    drawArc(
                        color = ink,
                        startAngle = 185f,
                        sweepAngle = 170f,
                        useCenter = false,
                        topLeft = Offset(center.x - r * 1.06f, center.y - r * 1.06f),
                        size = Size(r * 2.12f, r * 2.12f),
                        style = stroke
                    )
                    // Calm eyes + small smile
                    for (side in listOf(-1f, 1f)) {
                        drawCircle(ink, radius = 2.4f, center = Offset(center.x + side * r * 0.3f, center.y - r * 0.12f))
                    }
                    drawLine(
                        color = ink,
                        start = Offset(center.x - r * 0.24f, center.y + r * 0.28f),
                        end = Offset(center.x + r * 0.24f, center.y + r * 0.28f),
                        strokeWidth = 2.4f,
                        cap = StrokeCap.Round
                    )
                }
                MoodCardSpec.WORKOUT -> {
                    drawCircle(ink, radius = r, center = c, style = stroke)
                    // Spinning star-eyes
                    for (side in listOf(-1f, 1f)) {
                        val ec = Offset(c.x + side * r * 0.34f, c.y - r * 0.16f)
                        rotate(spin, pivot = ec) {
                            val sr = r * 0.19f
                            drawLine(ink, Offset(ec.x - sr, ec.y), Offset(ec.x + sr, ec.y), 2.2f, StrokeCap.Round)
                            drawLine(ink, Offset(ec.x, ec.y - sr), Offset(ec.x, ec.y + sr), 2.2f, StrokeCap.Round)
                        }
                    }
                    drawArc(
                        color = ink,
                        startAngle = 15f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(c.x - r * 0.44f, c.y + r * 0.02f),
                        size = Size(r * 0.88f, r * 0.56f),
                        style = stroke
                    )
                }
                MoodCardSpec.LATE_NIGHT -> {
                    drawCircle(ink, radius = r, center = c, style = stroke)
                    // Sleepy closed eyes
                    for (side in listOf(-1f, 1f)) {
                        val ex = c.x + side * r * 0.34f
                        drawLine(ink, Offset(ex - r * 0.15f, c.y - r * 0.14f), Offset(ex + r * 0.15f, c.y - r * 0.14f), 2.4f, StrokeCap.Round)
                    }
                    // Tiny dreamy mouth
                    drawCircle(ink, radius = r * 0.14f, center = Offset(c.x, c.y + r * 0.32f), style = stroke)
                    // Floating "z" line animation
                    val zy = h * 0.18f - pulse * 5f
                    val zx = w * 0.82f
                    val zPath = Path().apply {
                        moveTo(zx - 4f, zy)
                        lineTo(zx + 4f, zy)
                        lineTo(zx - 4f, zy + 7f)
                        lineTo(zx + 4f, zy + 7f)
                    }
                    drawPath(zPath, color = ink.copy(alpha = 0.5f + 0.5f * pulse), style = Stroke(1.8f, cap = StrokeCap.Round))
                }
            }
        }

        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                text = spec.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = spec.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SquareEditorialCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(156.dp)
            .springPressScale(pressedScale = 0.96f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AuraArtwork(
            artworkUrl = artworkUrl,
            contentDescription = title,
            cornerRadius = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = AuraTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = AuraTheme.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WidescreenVideoCard(
    track: Track,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(248.dp)
            .springPressScale(pressedScale = 0.96f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
        ) {
            AuraArtwork(
                artworkUrl = track.artworkUrl,
                contentDescription = track.title,
                cornerRadius = 16.dp,
                showSpecularBorder = false,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White)
            }
        }
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = AuraTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodySmall,
            color = AuraTheme.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CosmicPlanetAvatar(
    preset: CosmicAvatarPreset,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = preset.drawableRes),
        contentDescription = preset.label,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
    )
}
