package com.auramusic.core.ui.glass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInCubic
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.motion.rememberReduceMotion
import com.auramusic.core.ui.motion.LocalPlayerDock
import com.auramusic.core.ui.motion.playerDockArt
import com.auramusic.core.ui.motion.springPressScale
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.roundToInt

private val DockCapsuleShape = RoundedCornerShape(percent = 50)
private val DockInsetIndicatorShape = RoundedCornerShape(percent = 50)

private const val PILL_STRETCH = 0.16f
private const val PILL_SQUASH = 0.5f
private val FADE_HEIGHT = 180.dp
private val FADE_HEIGHT_WITH_MINI_PLAYER = 254.dp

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
 * BitChord-style 16-stop `EaseInCubic` vertical scrim behind the floating bottom dock.
 */
@Composable
fun BottomFadeScrim(
    hasMiniPlayer: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetHeight = if (hasMiniPlayer) FADE_HEIGHT_WITH_MINI_PLAYER else FADE_HEIGHT
    val height by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = tween(220),
        label = "BottomFadeScrimHeight"
    )
    val baseColor = AuraTheme.colors.obsidian
    val brush = remember(baseColor) {
        val stops = List(16) { index ->
            val t = index / 15f
            val alpha = EaseInCubic.transform(t) * 0.35f
            baseColor.copy(alpha = alpha)
        }
        Brush.verticalGradient(colors = stops)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(brush)
    )
}

/**
 * BitChord-style tap guard behind floating bars so stray taps between pills don't fall through.
 */
@Composable
fun FloatingBarsTapGuard(
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height + 8.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            }
    )
}

/**
 * Unified BitChord `SharedTransitionLayout` dock host:
 * morphs smoothly between Expanded (MiniPlayer + 4-tab capsule) and Collapsed
 * (Left Tab Orb + Center Compact MiniPlayer + Right Search Orb).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NebulaDockHost(
    isCollapsed: Boolean,
    selectedTab: AuraNavTab,
    onSelectTab: (AuraNavTab) -> Unit,
    onExpandDock: () -> Unit,
    hazeState: HazeState?,
    miniPlayerContent: @Composable (Modifier) -> Unit,
    track: Track?,
    isPlaying: Boolean,
    progress: Float,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onExpandPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val customization = LocalUiCustomization.current
    val reduceMotion = rememberReduceMotion()
    val transitionSpec = if (reduceMotion) {
        snap<Float>()
    } else {
        tween<Float>(durationMillis = 180)
    }

    SharedTransitionLayout(modifier = modifier.fillMaxWidth()) {
        AnimatedContent(
            targetState = isCollapsed,
            transitionSpec = {
                fadeIn(animationSpec = transitionSpec) togetherWith fadeOut(animationSpec = transitionSpec)
            },
            contentAlignment = Alignment.BottomCenter,
            label = "NebulaSharedDockMorph"
        ) { collapsed ->
            if (!collapsed) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    miniPlayerContent(
                        Modifier.sharedElement(
                            state = rememberSharedContentState(key = "accessory"),
                            animatedVisibilityScope = this@AnimatedContent,
                            zIndexInOverlay = 1f
                        )
                    )
                    FloatingGlassBottomBar(
                        selectedTab = selectedTab,
                        onSelectTab = onSelectTab,
                        hazeState = hazeState,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        modifier = Modifier.sharedElement(
                            state = rememberSharedContentState(key = "tabGroup"),
                            animatedVisibilityScope = this@AnimatedContent,
                            zIndexInOverlay = 1f
                        )
                    )
                }
            } else {
                NebulaCollapsedDockRow(
                    track = track,
                    isPlaying = isPlaying,
                    progress = progress,
                    selectedTab = selectedTab,
                    hazeState = hazeState,
                    onSelectTab = onSelectTab,
                    onExpandDock = onExpandDock,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onExpandPlayer = onExpandPlayer,
                    tabOrbModifier = Modifier.sharedElement(
                        state = rememberSharedContentState(key = "tabGroup"),
                        animatedVisibilityScope = this@AnimatedContent,
                        zIndexInOverlay = 1f
                    ),
                    accessoryModifier = Modifier.sharedElement(
                        state = rememberSharedContentState(key = "accessory"),
                        animatedVisibilityScope = this@AnimatedContent,
                        zIndexInOverlay = 1f
                    )
                )
            }
        }
    }
}

/**
 * BitChord inline collapsed dock row:
 * Left 48dp tab-restore orb + Center compact MiniPlayer pill + Right 48dp Search orb.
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
    tabOrbModifier: Modifier = Modifier,
    accessoryModifier: Modifier = Modifier,
) {
    val auraColors = AuraTheme.colors
    val echoGlass = LocalEchoGlassSettings.current
    val customization = LocalUiCustomization.current
    val haptics = LocalHapticFeedback.current
    val playerDock = LocalPlayerDock.current
    val defaultTint = if (auraColors.isLight) auraColors.textPrimary else Color.White
    val activeTint = echoGlass.resolvedTextColor(defaultTint)

    Row(
        modifier = modifier
            .let { if (track != null) it.fillMaxWidth() else it.wrapContentWidth() }
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Expand 4-Tab Dock Orb
        LiquidGlassSurface(
            hazeState = hazeState,
            shape = DockCapsuleShape,
            cornerRadius = 24.dp,
            refractionStrength = customization.refractionStrength,
            glassComponent = GlassComponent.NAV_BAR,
            modifier = tabOrbModifier.size(48.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(DockCapsuleShape)
                    .clickable {
                        if (customization.hapticFeedbackEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onExpandDock()
                    },
                contentAlignment = Alignment.Center
            ) {
                when (selectedTab) {
                    AuraNavTab.HOME -> NebulaAnimatedHomeIcon(active = true, tint = activeTint, size = 24.dp)
                    AuraNavTab.EXPLORE -> NebulaAnimatedExploreIcon(active = true, tint = activeTint, size = 24.dp)
                    AuraNavTab.LIBRARY -> NebulaAnimatedLibraryIcon(active = true, tint = activeTint, size = 24.dp)
                    AuraNavTab.SEARCH -> NebulaAnimatedSearchIcon(active = true, tint = activeTint, size = 24.dp)
                }
            }
        }

        // Center: Compact MiniPlayer pill
        if (track != null) {
            LiquidGlassSurface(
                hazeState = hazeState,
                shape = DockCapsuleShape,
                cornerRadius = 24.dp,
                refractionStrength = customization.refractionStrength,
                glassComponent = GlassComponent.MINI_PLAYER,
                modifier = accessoryModifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(DockCapsuleShape)
                        .clickable(onClick = onExpandPlayer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .playerDockArt(dock = playerDock, corner = 5.7.dp)
                        ) {
                            AuraArtwork(
                                artworkUrl = track.artworkUrl,
                                contentDescription = track.title,
                                cornerRadius = 6.dp,
                                decodeSizePx = 192,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.15.sp
                                ),
                                color = activeTint,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = activeTint.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .springPressScale(pressedScale = 0.86f, onClick = onTogglePlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = activeTint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // Right: Search Orb
        LiquidGlassSurface(
            hazeState = hazeState,
            shape = DockCapsuleShape,
            cornerRadius = 24.dp,
            refractionStrength = customization.refractionStrength,
            glassComponent = GlassComponent.NAV_BAR,
            modifier = Modifier.size(48.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(DockCapsuleShape)
                    .clickable {
                        if (customization.hapticFeedbackEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelectTab(AuraNavTab.SEARCH)
                    },
                contentAlignment = Alignment.Center
            ) {
                NebulaAnimatedSearchIcon(
                    active = selectedTab == AuraNavTab.SEARCH,
                    tint = if (selectedTab == AuraNavTab.SEARCH) activeTint else activeTint.copy(alpha = 0.65f),
                    size = 22.dp
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun FloatingGlassBottomBar(
    selectedTab: AuraNavTab,
    onSelectTab: (AuraNavTab) -> Unit,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    tabs: List<AuraNavTab> = AuraNavTab.entries,
    isCollapsed: Boolean = false,
    onExpandClick: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val customization = LocalUiCustomization.current
    val reduceMotion = rememberReduceMotion()
    val echoGlass = LocalEchoGlassSettings.current
    val auraColors = AuraTheme.colors
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    var isDragging by remember { mutableStateOf(false) }
    var heldSlotIndex by remember { mutableIntStateOf(-1) }
    var dragFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }

    val targetFraction = if (isDragging) dragFraction else selectedIndex.toFloat()
    val glassSpec = if (reduceMotion) {
        snap<Float>()
    } else if (isDragging) {
        spring<Float>(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
    } else {
        // BitChord GlassSpring: dampingRatio = 0.72f, stiffness = 320f
        spring<Float>(dampingRatio = 0.72f, stiffness = 320f)
    }
    val holdSpringSpec = if (reduceMotion) {
        snap<Float>()
    } else {
        spring<Float>(dampingRatio = 0.84f, stiffness = 340f)
    }
    val animatedIndexState = animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = glassSpec,
        label = "BottomBarIndicator"
    )
    val dragLiftScaleState = animateFloatAsState(
        targetValue = if (isDragging || heldSlotIndex >= 0) 1.07f else 1f,
        animationSpec = holdSpringSpec,
        label = "BottomBarPillLift"
    )
    val dockSurfaceReactScale by animateFloatAsState(
        targetValue = if (heldSlotIndex >= 0) 1.016f else 1f,
        animationSpec = holdSpringSpec,
        label = "BottomBarDockReact"
    )

    val pillShape = DockCapsuleShape
    val defaultTint = if (auraColors.isLight) auraColors.textPrimary else Color.White
    val accentColor = echoGlass.resolvedTextColor(defaultTint)
    val inactiveColor = accentColor.copy(alpha = 0.65f)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            hazeState = hazeState,
            shape = pillShape,
            cornerRadius = 30.dp,
            refractionStrength = customization.refractionStrength,
            glassComponent = GlassComponent.NAV_BAR,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .graphicsLayer {
                    scaleX = dockSurfaceReactScale
                    scaleY = dockSurfaceReactScale
                }
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            ) {
                val totalWidthPx = with(density) { maxWidth.toPx() }
                val slotWidth = maxWidth / tabs.size
                val slotWidthPx = totalWidthPx / tabs.size
                val currentSelectedIndex by rememberUpdatedState(selectedIndex)
                val currentOnSelectTab by rememberUpdatedState(onSelectTab)
                val currentHapticsEnabled by rememberUpdatedState(customization.hapticFeedbackEnabled)

                val gestureModifier = Modifier.pointerInput(tabs, slotWidthPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startIndex = currentSelectedIndex.toFloat()
                        val touchedSlot = (down.position.x / slotWidthPx).toInt().coerceIn(0, tabs.lastIndex)
                        heldSlotIndex = touchedSlot
                        var totalDx = 0f
                        var startedDrag = false
                        val completed = horizontalDrag(down.id) { change ->
                            val dx = change.position.x - change.previousPosition.x
                            totalDx += dx
                            if (!startedDrag && abs(totalDx) > viewConfiguration.touchSlop) {
                                startedDrag = true
                                isDragging = true
                                dragFraction = startIndex
                            }
                            if (startedDrag) {
                                change.consume()
                                dragFraction = (startIndex + totalDx / slotWidthPx)
                                    .coerceIn(0f, (tabs.size - 1).toFloat())
                            }
                        }
                        heldSlotIndex = -1
                        if (startedDrag) {
                            val finalIndex = dragFraction.roundToInt().coerceIn(0, tabs.lastIndex)
                            isDragging = false
                            if (completed && finalIndex != currentSelectedIndex) {
                                if (currentHapticsEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                currentOnSelectTab(tabs[finalIndex])
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(gestureModifier)
                ) {
                    // Sliding BitChord stretch/squash indicator pill
                    val navBarGlassEnabled = echoGlass.isEnabledFor(GlassComponent.NAV_BAR)
                    val indicatorBrush = remember(navBarGlassEnabled) {
                        if (navBarGlassEnabled) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.36f),
                                    Color.White.copy(alpha = 0.10f),
                                    Color.White.copy(alpha = 0.22f)
                                )
                            )
                        } else {
                            null
                        }
                    }
                    val indicatorBorderBrush = remember(navBarGlassEnabled) {
                        if (navBarGlassEnabled) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.14f)
                                )
                            )
                        } else {
                            null
                        }
                    }
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                val currentAnimatedIndex = animatedIndexState.value
                                val currentLift = dragLiftScaleState.value
                                val lag = abs(targetFraction - currentAnimatedIndex).coerceIn(0f, 1f)
                                translationX = currentAnimatedIndex * slotWidthPx
                                scaleX = (1f + lag * PILL_STRETCH) * currentLift
                                scaleY = (1f - lag * PILL_STRETCH * PILL_SQUASH) * currentLift
                            }
                            .width(slotWidth)
                            .fillMaxHeight()
                            .clip(DockInsetIndicatorShape)
                            .let { base ->
                                if (navBarGlassEnabled && indicatorBrush != null && indicatorBorderBrush != null) {
                                    base
                                        .background(indicatorBrush)
                                        .border(0.75.dp, indicatorBorderBrush, DockInsetIndicatorShape)
                                } else {
                                    base.background(Color.White.copy(alpha = 0.22f))
                                }
                            }
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val isSelected = index == selectedIndex
                            val isHeld = index == heldSlotIndex
                            val tint by animateColorAsState(
                                targetValue = if (isSelected || isHeld) accentColor else inactiveColor,
                                animationSpec = tween(180),
                                label = "TabTint"
                            )
                            val iconScale by animateFloatAsState(
                                targetValue = when {
                                    isHeld -> 1.15f
                                    isSelected -> 1.08f
                                    else -> 1.0f
                                },
                                animationSpec = holdSpringSpec,
                                label = "TabScale"
                            )
                            val holdHighlightAlpha by animateFloatAsState(
                                targetValue = if (isHeld) 0.16f else 0f,
                                animationSpec = tween(150),
                                label = "TabHoldHighlight"
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .let {
                                        if (sharedTransitionScope != null) {
                                            with(sharedTransitionScope) { it.skipToLookaheadSize() }
                                        } else {
                                            it
                                        }
                                    }
                                    .clip(DockInsetIndicatorShape)
                                    .background(Color.White.copy(alpha = holdHighlightAlpha))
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
                                        AuraNavTab.HOME -> NebulaAnimatedHomeIcon(active = isSelected, tint = tint, size = 28.dp)
                                        AuraNavTab.EXPLORE -> NebulaAnimatedExploreIcon(active = isSelected, tint = tint, size = 28.dp)
                                        AuraNavTab.LIBRARY -> NebulaAnimatedLibraryIcon(active = isSelected, tint = tint, size = 28.dp)
                                        AuraNavTab.SEARCH -> NebulaAnimatedSearchIcon(active = isSelected, tint = tint, size = 28.dp)
                                    }
                                }
                                Spacer(modifier = Modifier.height(1.dp))
                                Text(
                                    text = tab.label,
                                    color = tint,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 0.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
