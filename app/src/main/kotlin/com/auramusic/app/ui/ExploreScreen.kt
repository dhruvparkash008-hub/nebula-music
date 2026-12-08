package com.auramusic.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.core.model.ConnectedAccountsState
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.model.UiCustomizationConfig
import com.auramusic.core.ui.components.PlaylistHeroCard
import com.auramusic.core.ui.glass.GlassCardSurface
import com.auramusic.core.ui.motion.springPressScale
import com.auramusic.core.ui.theme.AuraTheme

private val EXPLORE_GENRES = listOf(
    "Sufi & Ghazal" to Color(0xFFE2B354),
    "Bollywood Indie" to Color(0xFFFF5733),
    "Punjabi Pop" to Color(0xFFFF9F0A),
    "Classical Lo-Fi" to Color(0xFF64D2FF),
    "Desi Hip-Hop" to Color(0xFFBF5AF2),
    "Workout" to Color(0xFFFF453A),
    "Late Night" to Color(0xFF5E5CE6),
    "Acoustic" to Color(0xFF30D158)
)

@Composable
fun ExploreScreen(
    charts: List<Playlist>,
    echoBrainEnabled: Boolean,
    downloadedTracks: List<Track>,
    currentTrackId: String?,
    accountsState: ConnectedAccountsState,
    uiConfig: UiCustomizationConfig,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onOpenAiHub: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateUiConfig: (UiCustomizationConfig) -> Unit,
    onPickAvatarPhoto: () -> Unit,
    onEchoFindClick: () -> Unit,
    onMoodClick: (String) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier,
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTabletOrLandscape = maxWidth >= 600.dp
        val genreColumns = if (isTabletOrLandscape) 4 else 2
        val horizontalPad = if (isTabletOrLandscape) 28.dp else 20.dp

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollDirectionConnection),
            contentPadding = PaddingValues(
                top = statusTop + 16.dp,
                bottom = bottomInsetPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
        item(key = "explore_header") {
            NebulaTopHeaderBar(
                title = "Explore",
                subtitle = "Discover new releases, charts, and mixes",
                useEditorialSerif = true,
                showSettingsInPill = false,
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

        // Nebula Find + AI Hub Duo Cards
        item(key = "explore_nebula_ai", contentType = "duo_cards") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max)
                    .padding(horizontal = horizontalPad),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val radius = AuraTheme.customization.cardCornerRadiusDp.dp
                GlassCardSurface(
                    shape = RoundedCornerShape(radius),
                    showBorder = true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .springPressScale(pressedScale = 0.96f, onClick = onEchoFindClick)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.CenterStart) {
                            val ringColor = AuraTheme.colors.losslessGold
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(color = ringColor.copy(alpha = 0.24f), radius = size.minDimension * 0.50f, style = Stroke(1.5.dp.toPx()))
                                drawCircle(color = ringColor.copy(alpha = 0.45f), radius = size.minDimension * 0.34f, style = Stroke(1.2.dp.toPx()))
                            }
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Nebula Find",
                                tint = AuraTheme.colors.losslessGold,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(20.dp)
                            )
                        }
                        Text(
                            text = "Nebula Find",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AuraTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Hum or listen to match",
                            style = MaterialTheme.typography.bodySmall,
                            color = AuraTheme.colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                GlassCardSurface(
                    shape = RoundedCornerShape(radius),
                    showBorder = true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .springPressScale(pressedScale = 0.96f, onClick = onOpenAiHub)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.CenterStart) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "AI Hub",
                                tint = AuraTheme.colors.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = "AI Hub",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AuraTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (echoBrainEnabled) "Nebula AI active" else "Mixes & Automix",
                            style = MaterialTheme.typography.bodySmall,
                            color = AuraTheme.colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Charts & Trending
        if (charts.isNotEmpty()) {
            item(key = "explore_charts", contentType = "charts") {
                val chartsRowState = rememberLazyListState()
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Charts & Trending",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = horizontalPad)
                    )
                    LazyRow(
                        state = chartsRowState,
                        contentPadding = PaddingValues(horizontal = horizontalPad),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(
                            items = charts,
                            key = { "chart_${it.id}" },
                            contentType = { "chart_card" }
                        ) { playlist ->
                            val resolvedPlaylist = remember(playlist) {
                                if (playlist.artworkUrl != null) playlist
                                else playlist.copy(artworkUrl = playlist.tracks.firstOrNull()?.artworkUrl)
                            }
                            PlaylistHeroCard(
                                playlist = resolvedPlaylist,
                                onClick = { onPlaylistClick(playlist) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }

        // Moods & Genres Grid
        item(key = "explore_moods_title", contentType = "section_header") {
            Text(
                text = "Moods & Genres",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AuraTheme.colors.textPrimary,
                modifier = Modifier.padding(horizontal = horizontalPad)
            )
        }

        item(key = "explore_moods_grid", contentType = "genres_grid") {
            val radius = AuraTheme.customization.cardCornerRadiusDp.dp
            val genreRows = remember(genreColumns) { EXPLORE_GENRES.chunked(genreColumns) }
            Column(
                modifier = Modifier.padding(horizontal = horizontalPad),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                genreRows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { (label, color) ->
                            val cardShape = RoundedCornerShape(radius)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(70.dp)
                                    .clip(cardShape)
                                    .background(color.copy(alpha = 0.14f))
                                    .border(1.dp, color.copy(alpha = 0.28f), cardShape)
                                    .springPressScale(pressedScale = 0.96f) { onMoodClick(label) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = AuraTheme.colors.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = color,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        repeat(genreColumns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}
