package com.auramusic.core.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.material.icons.rounded.SkipNext
import kotlin.math.abs
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

private val DockSquircleShape = RoundedCornerShape(24.dp)
private val DockInsetIndicatorShape = RoundedCornerShape(20.dp)

private fun Modifier.specularGlassBorder(
    shape: Shape,
    topColor: Color,
    bottomColor: Color
): Modifier = this.border(
    width = 0.85.dp,
    brush = Brush.verticalGradient(colors = listOf(topColor, bottomColor)),
    shape = shape
)

@Immutable
enum class AuraNavTab(
    val label: String,
    val icon: ImageVector
) {
    HOME("Home", Icons.Rounded.Home),
    EXPLORE("Explore", Icons.Rounded.Explore),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    SEARCH("Search", Icons.Rounded.Search)
}

/**
 * Nebula 4-tab Apple-style dock:
 * - Expanded: full MiniPlayer pill stacked above the 4-tab Liquid Glass bar.
 * - Collapsed (on scroll): single row with Home orb on LEFT, shortened MiniPlayer in CENTER, Search orb on RIGHT.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NebulaCollapsedDockRow(
    track: Track?,
    isPlaying: Boolean,
    progress: Float = 0f,
    selectedTab: AuraNavTab,
    hazeState: HazeState?,
    onSelectTab: (AuraNavTab) -> Unit,
    onExpandDock: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit = {},
    onExpandPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val auraColors = AuraTheme.colors
    val customization = LocalUiCustomization.current
    val haptics = LocalHapticFeedback.current
    val activeTint = if (auraColors.isLight) auraColors.textPrimary else Color.White
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Expand 4-Tab Dock Orb (shows current tab icon; tap to restore all 4 tabs)
        LiquidGlassSurface(
            hazeState = hazeState,
            shape = DockSquircleShape,
            cornerRadius = 24.dp,
            tintColor = auraColors.glassFill,
            blurRadius = customization.glassBlurDp.dp,
            refractionStrength = customization.refractionStrength,
            modifier = Modifier
                .size(54.dp)
                .specularGlassBorder(
                    shape = DockSquircleShape,
                    topColor = auraColors.glassBorderTop,
                    bottomColor = auraColors.glassBorderBottom
                )
                .clip(DockSquircleShape)
                .clickable {
                    if (customization.hapticFeedbackEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onExpandDock()
                }
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (selectedTab) {
                    AuraNavTab.HOME -> NebulaAnimatedHomeIcon(active = true, tint = activeTint, size = 22.dp)
                    AuraNavTab.EXPLORE -> NebulaAnimatedExploreIcon(active = true, tint = activeTint, size = 22.dp)
                    AuraNavTab.LIBRARY -> NebulaAnimatedLibraryIcon(active = true, tint = activeTint, size = 22.dp)
                    AuraNavTab.SEARCH -> NebulaAnimatedSearchIcon(active = true, tint = activeTint, size = 22.dp)
                }
            }
        }

        // Center: Compact Liquid Glass MiniPlayer Pill with integrated progress hairline
        if (track != null) {
            val clampedProgress = progress.coerceIn(0f, 1f)
            LiquidGlassSurface(
                hazeState = hazeState,
                shape = DockSquircleShape,
                cornerRadius = 24.dp,
                tintColor = auraColors.glassFill,
                blurRadius = customization.glassBlurDp.dp,
                refractionStrength = customization.refractionStrength,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .specularGlassBorder(
                        shape = DockSquircleShape,
                        topColor = auraColors.glassBorderTop,
                        bottomColor = auraColors.glassBorderBottom
                    )
                    .clip(DockSquircleShape)
                    .clickable { onExpandPlayer() }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 9.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AuraArtwork(
                            artworkUrl = track.artworkUrl,
                            contentDescription = track.title,
                            cornerRadius = 15.dp,
                            decodeSizePx = 256,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.size(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = activeTint,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.labelSmall,
                                color = activeTint.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = activeTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(onClick = onSkipNext, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                tint = activeTint.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    // Integrated bottom progress hairline
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(clampedProgress)
                            .height(2.dp)
                            .background(auraColors.accent.copy(alpha = 0.9f))
                    )
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }

        // Right: Quick Search Orb
        LiquidGlassSurface(
            hazeState = hazeState,
            shape = DockSquircleShape,
            cornerRadius = 24.dp,
            tintColor = auraColors.glassFill,
            blurRadius = customization.glassBlurDp.dp,
            refractionStrength = customization.refractionStrength,
            modifier = Modifier
                .size(54.dp)
                .specularGlassBorder(
                    shape = DockSquircleShape,
                    topColor = auraColors.glassBorderTop,
                    bottomColor = auraColors.glassBorderBottom
                )
                .clip(DockSquircleShape)
                .clickable {
                    if (customization.hapticFeedbackEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onSelectTab(AuraNavTab.SEARCH)
                }
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                NebulaAnimatedSearchIcon(
                    active = selectedTab == AuraNavTab.SEARCH,
                    tint = if (selectedTab == AuraNavTab.SEARCH) activeTint else auraColors.textSecondary,
                    size = 22.dp
                )
            }
        }
    }
}

@Composable
fun FloatingGlassBottomBar(
    selectedTab: AuraNavTab,
    onSelectTab: (AuraNavTab) -> Unit,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    tabs: List<AuraNavTab> = AuraNavTab.entries,
    isCollapsed: Boolean = false,
    onExpandClick: () -> Unit = {}
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val customization = LocalUiCustomization.current
    val auraColors = AuraTheme.colors
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }

    val targetFraction = if (isDragging) dragFraction else selectedIndex.toFloat()
    val animatedIndex by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (isDragging) {
            spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "BottomBarIndicator"
    )

    val pillShape = DockSquircleShape
    val accentColor = if (auraColors.isLight) auraColors.textPrimary else Color.White

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            hazeState = hazeState,
            shape = pillShape,
            cornerRadius = 24.dp,
            tintColor = auraColors.glassFill,
            blurRadius = customization.glassBlurDp.dp,
            refractionStrength = customization.refractionStrength,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .specularGlassBorder(
                    shape = pillShape,
                    topColor = auraColors.glassBorderTop,
                    bottomColor = auraColors.glassBorderBottom
                )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Expanded 4-tab bar
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                ) {
                    val totalWidthPx = with(density) { maxWidth.toPx() }
                    val slotWidth = maxWidth / tabs.size
                    val slotWidthPx = totalWidthPx / tabs.size

                    // Only hijack pointer after horizontal movement exceeds touchSlop so taps never drop!
                    val gestureModifier = Modifier.pointerInput(tabs, slotWidthPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var totalDx = 0f
                            var startedDrag = false
                            horizontalDrag(down.id) { change ->
                                val dx = change.position.x - change.previousPosition.x
                                totalDx += dx
                                if (!startedDrag && abs(totalDx) > viewConfiguration.touchSlop) {
                                    startedDrag = true
                                    isDragging = true
                                }
                                if (startedDrag) {
                                    change.consume()
                                    val newFraction = ((change.position.x / slotWidthPx) - 0.5f)
                                        .coerceIn(0f, (tabs.size - 1).toFloat())
                                    dragFraction = newFraction
                                    val hoveredIndex = newFraction.roundToInt().coerceIn(0, tabs.lastIndex)
                                    if (tabs[hoveredIndex] != selectedTab) {
                                        if (customization.hapticFeedbackEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelectTab(tabs[hoveredIndex])
                                    }
                                }
                            }
                            if (startedDrag) {
                                val finalIndex = dragFraction.roundToInt().coerceIn(0, tabs.lastIndex)
                                isDragging = false
                                onSelectTab(tabs[finalIndex])
                            }
                        }
                    }

                    val indicatorFillTop = if (auraColors.isLight) {
                        Color.Black.copy(alpha = 0.08f)
                    } else {
                        Color.White.copy(alpha = 0.16f)
                    }
                    val indicatorFillBottom = if (auraColors.isLight) {
                        Color.Black.copy(alpha = 0.03f)
                    } else {
                        Color.White.copy(alpha = 0.06f)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(gestureModifier)
                    ) {
                        // Sliding Liquid Glass squircle active pill indicator
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (animatedIndex * slotWidthPx).roundToInt(),
                                        y = 0
                                    )
                                }
                                .width(slotWidth)
                                .fillMaxHeight()
                                .clip(DockInsetIndicatorShape)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(indicatorFillTop, indicatorFillBottom)
                                    )
                                )
                                .specularGlassBorder(
                                    shape = DockInsetIndicatorShape,
                                    topColor = auraColors.glassBorderTop,
                                    bottomColor = auraColors.glassBorderBottom
                                )
                        )

                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            tabs.forEachIndexed { index, tab ->
                                val isSelected = index == selectedIndex
                                val tint by animateColorAsState(
                                    targetValue = if (isSelected) accentColor else auraColors.textSecondary,
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                    label = "TabTint"
                                )
                                val iconScale by animateFloatAsState(
                                    targetValue = if (isSelected) 1.08f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "TabScale"
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(DockInsetIndicatorShape)
                                        .clickable(
                                            enabled = !isCollapsed,
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = {
                                                if (!isSelected) {
                                                    if (customization.hapticFeedbackEnabled) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    onSelectTab(tab)
                                                }
                                            }
                                        ),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    ) {
                                        when (tab) {
                                            AuraNavTab.HOME -> NebulaAnimatedHomeIcon(active = isSelected, tint = tint, size = 21.dp)
                                            AuraNavTab.EXPLORE -> NebulaAnimatedExploreIcon(active = isSelected, tint = tint, size = 21.dp)
                                            AuraNavTab.LIBRARY -> NebulaAnimatedLibraryIcon(active = isSelected, tint = tint, size = 21.dp)
                                            AuraNavTab.SEARCH -> NebulaAnimatedSearchIcon(active = isSelected, tint = tint, size = 21.dp)
                                        }
                                    }
                                    Text(
                                        text = tab.label,
                                        color = tint,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
