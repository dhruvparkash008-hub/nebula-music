package com.auramusic.app.ui

import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.AiRecommendationSet
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.components.PlaylistHeroCard
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.glass.GlassCardSurface
import com.auramusic.core.ui.motion.springPressScale
import com.auramusic.core.ui.reactbits.ShinyText
import com.auramusic.core.ui.reactbits.spotlightCard
import com.auramusic.core.ui.theme.AuraFonts
import com.auramusic.core.ui.theme.AuraTheme
import java.util.Calendar

private val HOME_MOODS = listOf(
    "For You",
    "Bollywood Indie",
    "Sufi & Chill",
    "Punjabi",
    "Classical Lo-Fi",
    "Desi Hip-Hop",
    "Late Night"
)

private fun swaraGreeting(): Pair<String, String> {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Suprabhat" to "Morning Raga & Fresh Mixes"
        in 12..16 -> "Dopahar" to "Midday Flow & Focus"
        in 17..20 -> "Sandhya" to "Evening Acoustic & Chill"
        else -> "Ratri" to "Late Night & Deep Bass"
    }
}

@Composable
fun HomeScreen(
    homeFeed: List<Playlist>,
    quickPicks: List<Track>,
    infiniteShelves: List<Pair<String, List<Track>>>,
    isLoadingMore: Boolean,
    recentlyPlayed: List<Track>,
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
    onScrollDirectionChanged: (Boolean) -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var selectedMood by remember { mutableStateOf("For You") }
    var lastIndex by remember { mutableIntStateOf(0) }
    var lastOffset by remember { mutableIntStateOf(0) }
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

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 14.dp,
            bottom = bottomInsetPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Editorial Indian Time-of-Day Header
        item(key = "home_header") {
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassCardSurface(shape = CircleShape, showBorder = true, modifier = Modifier.size(40.dp)) {
                        IconButton(
                            onClick = { onRefreshFeed(if (selectedMood == "For You") null else "$selectedMood music") },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh",
                                tint = AuraTheme.colors.textSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    GlassCardSurface(shape = CircleShape, showBorder = true, modifier = Modifier.size(40.dp)) {
                        IconButton(onClick = onOpenAiHub, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "AI Hub",
                                tint = AuraTheme.colors.accent,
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

        // Moods & Languages Filter Pills
        item(key = "home_moods") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(HOME_MOODS, key = { it }) { mood ->
                    FilterChip(
                        selected = selectedMood == mood,
                        onClick = {
                            selectedMood = mood
                            onRefreshFeed(if (mood == "For You") null else "$mood music hits")
                        },
                        label = { Text(mood) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AuraTheme.colors.accent,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        // Signature Featured Hero Card (Jharokha-inspired arched artwork frame + Kansa Gold hairline)
        val heroTrack = quickPicks.firstOrNull()
        if (heroTrack != null) {
            item(key = "home_hero_stage") {
                val radius = (AuraTheme.customization.cardCornerRadiusDp + 6f).dp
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
                                    AuraTheme.colors.losslessGold.copy(alpha = 0.55f),
                                    AuraTheme.colors.accent.copy(alpha = 0.25f)
                                )
                            ),
                            shape = RoundedCornerShape(radius)
                        )
                        .spotlightCard(cornerRadius = radius, spotlightColor = AuraTheme.colors.losslessGold)
                        .springPressScale(pressedScale = 0.97f) { onPlayTracks(quickPicks, 0) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AuraArtwork(
                            artworkUrl = heroTrack.artworkUrl,
                            contentDescription = heroTrack.title,
                            cornerRadius = 18.dp,
                            modifier = Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(topStart = 42.dp, topEnd = 42.dp, bottomStart = 14.dp, bottomEnd = 14.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "FEATURED PICK",
                                style = MaterialTheme.typography.labelSmall,
                                color = AuraTheme.colors.losslessGold
                            )
                            Text(
                                text = heroTrack.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = AuraTheme.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = heroTrack.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = AuraTheme.colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = AuraTheme.colors.accent,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isLoading && quickPicks.isEmpty() && homeFeed.isEmpty()) {
            item(key = "home_loading") {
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

        // Quick Picks 2-Column Clean Grid
        if (quickPicks.size > 1) {
            item(key = "home_quick_picks") {
                val picks = quickPicks.drop(1).take(6)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Quick Picks",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        picks.chunked(2).forEachIndexed { rowIdx, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEachIndexed { colIdx, track ->
                                    val flatIndex = rowIdx * 2 + colIdx + 1
                                    QuickPickCard(
                                        track = track,
                                        onClick = { onPlayTracks(quickPicks, flatIndex) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Picks Carousel
        if (homeFeed.isNotEmpty()) {
            item(key = "home_top_picks") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Curated Mixes",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(homeFeed, key = { it.id }) { playlist ->
                            PlaylistHeroCard(
                                playlist = playlist,
                                onClick = { onPlaylistClick(playlist) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }

        // AI Hub Spotlight Banner
        item(key = "home_ai_hub_card") {
            val radius = AuraTheme.customization.cardCornerRadiusDp.dp
            GlassCardSurface(
                shape = RoundedCornerShape(radius),
                showBorder = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .spotlightCard(cornerRadius = radius, spotlightColor = AuraTheme.colors.accent)
                    .springPressScale(pressedScale = 0.97f, onClick = onOpenAiHub)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = AuraTheme.colors.accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = aiRecommendation?.title ?: "AI Hub & Smart Automix",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AuraTheme.colors.textPrimary
                        )
                        Text(
                            text = aiRecommendation?.moodDescription
                                ?: "Curate a mood playlist with seamless transitions",
                            style = MaterialTheme.typography.bodySmall,
                            color = AuraTheme.colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Recently Played (Clean borderless rows)
        if (recentlyPlayed.isNotEmpty()) {
            item(key = "home_recent_header") {
                Text(
                    text = "Recently Played",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = AuraTheme.colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            itemsIndexed(recentlyPlayed, key = { _, t -> "recent_${t.id}" }) { index, track ->
                TrackRow(
                    track = track,
                    isPlaying = track.id == currentTrackId,
                    onClick = { onPlayTracks(recentlyPlayed, index) },
                    onToggleLike = { onToggleLike(track) },
                    onMoreClick = { onTrackMoreClick(track) },
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .animateItem()
                )
            }
        }

        // Spotify-Style Never-Ending Discovery Shelves
        infiniteShelves.forEachIndexed { shelfIndex, (shelfTitle, shelfTracks) ->
            item(key = "inf_header_${shelfIndex}_$shelfTitle") {
                Text(
                    text = shelfTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = AuraTheme.colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            itemsIndexed(shelfTracks, key = { idx, t -> "inf_${shelfIndex}_${idx}_${t.id}" }) { idx, track ->
                TrackRow(
                    track = track,
                    isPlaying = track.id == currentTrackId,
                    onClick = { onPlayTracks(shelfTracks, idx) },
                    onToggleLike = { onToggleLike(track) },
                    onMoreClick = { onTrackMoreClick(track) },
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .animateItem()
                )
            }
        }

        if (isLoadingMore) {
            item(key = "home_loading_more") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = AuraTheme.colors.losslessGold,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPickCard(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val radius = AuraTheme.customization.cardCornerRadiusDp.dp
    GlassCardSurface(
        shape = RoundedCornerShape(radius),
        modifier = modifier
            .height(62.dp)
            .spotlightCard(cornerRadius = radius)
            .springPressScale(pressedScale = 0.96f, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AuraArtwork(
                artworkUrl = track.artworkUrl,
                contentDescription = track.title,
                cornerRadius = (radius - 4.dp).coerceAtLeast(8.dp),
                modifier = Modifier.size(46.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.labelLarge,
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
    }
}
