package com.auramusic.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.ConnectedAccountsState
import com.auramusic.core.model.Playlist
import com.auramusic.core.model.Track
import com.auramusic.core.model.UiCustomizationConfig
import com.auramusic.core.ui.components.PlaylistHeroCard
import com.auramusic.core.ui.glass.GlassCardSurface
import com.auramusic.core.ui.motion.springPressScale
import com.auramusic.core.ui.reactbits.ShinyText
import com.auramusic.core.ui.reactbits.spotlightCard
import com.auramusic.core.ui.theme.AuraFonts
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
    var lastIndex by remember { mutableIntStateOf(0) }
    var lastOffset by remember { mutableIntStateOf(0) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                val scrollingDown = if (index != lastIndex) index > lastIndex else offset > lastOffset + 12
                val scrollingUp = if (index != lastIndex) index < lastIndex else offset < lastOffset - 12
                if (scrollingDown) onScrollDirectionChanged(true)
                else if (scrollingUp || (index == 0 && offset == 0)) onScrollDirectionChanged(false)
                lastIndex = index
                lastOffset = offset
            }
    }

    val reduceMotion = com.auramusic.core.ui.motion.rememberReduceMotion()
    val pulseState = if (reduceMotion) {
        null
    } else {
        rememberInfiniteTransition(label = "MandalaPulse").animateFloat(
            initialValue = 0.65f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "Pulse"
        )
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
        item(key = "explore_nebula_ai") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val radius = AuraTheme.customization.cardCornerRadiusDp.dp
                GlassCardSurface(
                    shape = RoundedCornerShape(radius),
                    showBorder = true,
                    modifier = Modifier
                        .weight(1f)
                        .spotlightCard(cornerRadius = radius, spotlightColor = AuraTheme.colors.losslessGold)
                        .springPressScale(pressedScale = 0.96f, onClick = onEchoFindClick)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                            val ringColor = AuraTheme.colors.losslessGold
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val p = pulseState?.value ?: 0.85f
                                drawCircle(color = ringColor.copy(alpha = 0.28f * p), radius = size.minDimension * 0.50f, style = Stroke(1.5.dp.toPx()))
                                drawCircle(color = ringColor.copy(alpha = 0.45f), radius = size.minDimension * 0.34f, style = Stroke(1.2.dp.toPx()))
                            }
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Nebula Find",
                                tint = AuraTheme.colors.losslessGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Nebula Find",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AuraTheme.colors.textPrimary
                        )
                        Text(
                            text = "Hum or listen to match",
                            style = MaterialTheme.typography.bodySmall,
                            color = AuraTheme.colors.textSecondary
                        )
                    }
                }

                GlassCardSurface(
                    shape = RoundedCornerShape(radius),
                    showBorder = true,
                    modifier = Modifier
                        .weight(1f)
                        .spotlightCard(cornerRadius = radius, spotlightColor = AuraTheme.colors.accent)
                        .springPressScale(pressedScale = 0.96f, onClick = onOpenAiHub)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.CenterStart) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "AI Hub",
                                tint = AuraTheme.colors.accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "AI Hub",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AuraTheme.colors.textPrimary
                        )
                        Text(
                            text = if (echoBrainEnabled) "Nebula AI active" else "Mixes & Automix",
                            style = MaterialTheme.typography.bodySmall,
                            color = AuraTheme.colors.textSecondary
                        )
                    }
                }
            }
        }

        // Charts & Trending
        if (charts.isNotEmpty()) {
            item(key = "explore_charts") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Charts & Trending",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(charts, key = { "chart_${it.id}" }) { playlist ->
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

        // Moods & Genres Grid
        item(key = "explore_moods_title") {
            Text(
                text = "Moods & Genres",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AuraTheme.colors.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        item(key = "explore_moods_grid") {
            val radius = AuraTheme.customization.cardCornerRadiusDp.dp
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EXPLORE_GENRES.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (label, color) ->
                            val cardShape = RoundedCornerShape(radius)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(70.dp)
                                    .clip(cardShape)
                                    .background(color.copy(alpha = 0.14f))
                                    .border(1.dp, color.copy(alpha = 0.28f), cardShape)
                                    .spotlightCard(cornerRadius = radius, spotlightColor = color)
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
                                        color = AuraTheme.colors.textPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = color,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}
