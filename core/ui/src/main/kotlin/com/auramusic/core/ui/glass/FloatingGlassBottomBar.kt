package com.auramusic.core.ui.glass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

@Immutable
enum class AuraNavTab(
    val label: String,
    val icon: ImageVector
) {
    HOME("Home", Icons.Rounded.Home),
    SEARCH("Search", Icons.Rounded.Search),
    EXPLORE("Explore", Icons.Rounded.Explore),
    PROFILE("Profile", Icons.Rounded.Person)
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

    val pillShape = RoundedCornerShape(32.dp)
    val accentColor = auraColors.crimsonAccent

    val animatedHeight by animateDpAsState(
        targetValue = if (isCollapsed) 56.dp else 64.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "BottomBarHeight"
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd
    ) {
        val animatedWidth by animateDpAsState(
            targetValue = if (isCollapsed) 56.dp else maxWidth,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "BottomBarWidth"
        )

        LiquidGlassSurface(
            hazeState = hazeState,
            shape = pillShape,
            cornerRadius = 32.dp,
            tintColor = auraColors.glassFill,
            blurRadius = customization.glassBlurDp.dp,
            refractionStrength = customization.refractionStrength,
            modifier = Modifier
                .width(animatedWidth)
                .height(animatedHeight)
        ) {
            AnimatedContent(
                targetState = isCollapsed,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.88f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )) togetherWith (fadeOut(tween(120)) + scaleOut(targetScale = 0.88f))
                },
                label = "BottomBarCollapseContent"
            ) { collapsed ->
                if (collapsed) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(pillShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (customization.hapticFeedbackEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onExpandClick()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = selectedTab.icon,
                            contentDescription = "Expand navigation (${selectedTab.label})",
                            tint = accentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    ) {
                        val totalWidthPx = with(density) { maxWidth.toPx() }
                        val slotWidth = maxWidth / tabs.size
                        val slotWidthPx = totalWidthPx / tabs.size

                        val gestureModifier = Modifier.pointerInput(tabs) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    isDragging = true
                                    dragFraction = ((offset.x / slotWidthPx) - 0.5f)
                                        .coerceIn(0f, (tabs.size - 1).toFloat())
                                },
                                onHorizontalDrag = { change, _ ->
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
                                },
                                onDragEnd = {
                                    val finalIndex = dragFraction.roundToInt().coerceIn(0, tabs.lastIndex)
                                    isDragging = false
                                    onSelectTab(tabs[finalIndex])
                                },
                                onDragCancel = {
                                    isDragging = false
                                }
                            )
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
                            // Sliding Liquid Glass active pill indicator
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
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(indicatorFillTop, indicatorFillBottom)
                                        )
                                    )
                                    .border(
                                        width = 0.75.dp,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                auraColors.glassBorderTop,
                                                auraColors.glassBorderBottom
                                            )
                                        ),
                                        shape = RoundedCornerShape(28.dp)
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
                                            .clip(RoundedCornerShape(28.dp))
                                            .clickable(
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
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                            tint = tint,
                                            modifier = Modifier
                                                .size(21.dp)
                                                .graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                }
                                        )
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
}
