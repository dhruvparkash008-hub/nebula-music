package com.auramusic.core.ui.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.auramusic.core.ui.motion.rememberReduceMotion
import com.auramusic.core.ui.theme.AuraTheme
import dev.chrisbanes.haze.HazeState
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

object NebulaGlassTokens {
    val SwellSpring = spring<Float>(dampingRatio = 0.78f, stiffness = 360f)
    val KnobSpring = spring<Float>(dampingRatio = 0.76f, stiffness = 480f)
    val PopupSpring = spring<Float>(dampingRatio = 0.80f, stiffness = 380f)
}

@Composable
fun NebulaGlassSurface(
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = RoundedCornerShape(24.dp),
    tintColor: Color? = null,
    blurRadiusDp: Float? = null,
    surfaceOpacity: Float? = null,
    interactiveScale: Float = 1f,
    component: GlassComponent? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .echoLiquidGlass(
                shape = shape,
                applyEdgeEffects = true,
                tintColor = tintColor,
                blurRadiusDp = blurRadiusDp,
                surfaceOpacity = surfaceOpacity,
                component = component,
                interactiveScale = interactiveScale
            )
            .clip(shape),
        content = content
    )
}

@Composable
fun NebulaGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    material: GlassMaterialMode = GlassMaterialMode.CLEAR,
    size: GlassControlSize = GlassControlSize.MD,
    tintColor: Color? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    label: String? = null
) {
    GlassButton(
        onClick = onClick,
        modifier = modifier,
        material = material,
        size = size,
        tintColor = tintColor,
        enabled = enabled,
        icon = icon,
        label = label
    )
}

@Composable
fun NebulaGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: GlassControlSize = GlassControlSize.MD,
    tintColor: Color? = null,
    enabled: Boolean = true
) {
    GlassButton(
        onClick = onClick,
        modifier = modifier,
        material = GlassMaterialMode.CLEAR,
        size = size,
        tintColor = tintColor,
        enabled = enabled,
        icon = icon,
        contentDescription = contentDescription
    )
}

@Composable
fun NebulaGlassActionButton(
    label: String,
    pendingLabel: String,
    successLabel: String,
    onAction: suspend () -> Boolean,
    modifier: Modifier = Modifier,
    material: GlassMaterialMode = GlassMaterialMode.TINTED,
    size: GlassControlSize = GlassControlSize.MD,
    tintColor: Color? = null,
    icon: ImageVector? = null
) {
    GlassActionButton(
        label = label,
        pendingLabel = pendingLabel,
        successLabel = successLabel,
        onAction = onAction,
        modifier = modifier,
        material = material,
        size = size,
        tintColor = tintColor,
        icon = icon
    )
}

/**
 * Liquid Glass toggle where the knob expands into a clear refractive lens
 * while crossing the track and settles smoothly.
 */
@Composable
fun NebulaGlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val reduceMotion = rememberReduceMotion()
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val trackColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF30D158).copy(alpha = 0.80f) else Color(0xFF787880).copy(alpha = 0.28f),
        animationSpec = tween(180),
        label = "nebulaToggleTrack"
    )
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else NebulaGlassTokens.KnobSpring,
        label = "nebulaToggleProgress"
    )
    val pressSwell by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1.16f else 1f,
        animationSpec = if (reduceMotion) snap() else NebulaGlassTokens.SwellSpring,
        label = "nebulaToggleSwell"
    )
    val travelPx = with(LocalDensity.current) { 20.dp.toPx() }

    Box(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                stateDescription = if (checked) "On" else "Off"
            }
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .size(width = 64.dp, height = 28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(0.75.dp, Color.White.copy(alpha = if (checked) 0.35f else 0.18f), CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val crossingStretch = 1f + sin(thumbProgress * PI).toFloat() * 0.22f
        val knobScale = pressSwell * (1f + sin(thumbProgress * PI).toFloat() * 0.10f)
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = thumbProgress * travelPx
                    scaleX = crossingStretch * knobScale
                    scaleY = knobScale
                }
                .size(width = 40.dp, height = 24.dp)
                .shadow(4.dp, CircleShape, clip = false)
                .echoLiquidGlass(
                    shape = CircleShape,
                    applyEdgeEffects = true,
                    blurRadiusDp = 4f,
                    surfaceOpacity = 0.86f,
                    tintColor = Color.White,
                    interactiveScale = knobScale
                )
                .clip(CircleShape)
                .border(0.6.dp, Color.White.copy(alpha = 0.8f), CircleShape)
        )
    }
}

/**
 * Liquid Glass magnifying-lens slider: thumb expands into a refractive glass lens
 * while dragging, track bends/brightens smoothly, and settles with spring physics.
 */
@Composable
fun NebulaGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    activeColor: Color = AuraTheme.colors.accent,
    trackColor: Color = Color.White.copy(alpha = 0.24f),
    onValueChangeFinished: () -> Unit = {}
) {
    val reduceMotion = rememberReduceMotion()
    var isDragging by remember { mutableStateOf(false) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-4f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.32f else 1f,
        animationSpec = if (reduceMotion) snap() else NebulaGlassTokens.SwellSpring,
        label = "nebulaSliderThumbScale"
    )
    val trackHeight by animateFloatAsState(
        targetValue = if (isDragging) 8f else 5f,
        animationSpec = if (reduceMotion) snap() else NebulaGlassTokens.SwellSpring,
        label = "nebulaSliderTrackHeight"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(enabled, valueRange) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    currentOnValueChange(valueRange.start + frac * span)
                    currentOnFinished()
                }
            }
            .pointerInput(enabled, valueRange) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = {
                        isDragging = false
                        currentOnFinished()
                    },
                    onDragCancel = {
                        isDragging = false
                        currentOnFinished()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        currentOnValueChange(valueRange.start + frac * span)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val trackWidthPx = with(density) { maxWidth.toPx() }
        val thumbSizeDp = 24.dp
        val thumbPx = with(density) { thumbSizeDp.toPx() }
        val travelPx = (trackWidthPx - thumbPx).coerceAtLeast(0f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight.dp)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(trackHeight.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(activeColor.copy(alpha = 0.85f), activeColor)
                        )
                    )
            )
        }

        Box(
            modifier = Modifier
                .offset { IntOffset((fraction * travelPx).roundToInt(), 0) }
                .size(thumbSizeDp)
                .graphicsLayer {
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .shadow(if (isDragging) 8.dp else 3.dp, CircleShape, clip = false)
                .echoLiquidGlass(
                    shape = CircleShape,
                    applyEdgeEffects = true,
                    blurRadiusDp = 3f,
                    surfaceOpacity = if (isDragging) 0.25f else 0.85f,
                    tintColor = if (isDragging) null else Color.White,
                    interactiveScale = thumbScale
                )
                .clip(CircleShape)
                .border(0.75.dp, Color.White.copy(alpha = 0.75f), CircleShape)
        )
    }
}

@Composable
fun NebulaGlassTabs(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    size: GlassControlSize = GlassControlSize.MD
) {
    GlassTabs(
        options = options,
        selectedKey = selectedKey,
        onSelect = onSelect,
        modifier = modifier,
        size = size
    )
}

@Composable
fun NebulaGlassDock(
    isCollapsed: Boolean,
    selectedTab: AuraNavTab,
    onSelectTab: (AuraNavTab) -> Unit,
    onExpandDock: () -> Unit,
    hazeState: HazeState?,
    miniPlayerContent: @Composable (Modifier) -> Unit,
    track: com.auramusic.core.model.Track?,
    isPlaying: Boolean,
    progress: Float,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onExpandPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    NebulaDockHost(
        isCollapsed = isCollapsed,
        selectedTab = selectedTab,
        onSelectTab = onSelectTab,
        onExpandDock = onExpandDock,
        hazeState = hazeState,
        miniPlayerContent = miniPlayerContent,
        track = track,
        isPlaying = isPlaying,
        progress = progress,
        onTogglePlayPause = onTogglePlayPause,
        onSkipNext = onSkipNext,
        onExpandPlayer = onExpandPlayer,
        modifier = modifier
    )
}

@Composable
fun NebulaGlassDropdown(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        NebulaGlassButton(
            onClick = { expanded = true },
            label = options.getOrNull(selectedIndex) ?: label,
            icon = Icons.Rounded.KeyboardArrowDown
        )
        NebulaGlassMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEachIndexed { idx, option ->
                NebulaGlassMenuItem(
                    text = option,
                    selected = idx == selectedIndex,
                    onClick = {
                        expanded = false
                        onSelect(idx)
                    }
                )
                if (idx < options.lastIndex) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                }
            }
        }
    }
}

@Composable
fun NebulaGlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .widthIn(min = 190.dp, max = 280.dp)
            .echoLiquidGlass(
                shape = RoundedCornerShape(22.dp),
                applyEdgeEffects = true,
                blurRadiusDp = 18f,
                surfaceOpacity = 0.42f,
                tintColor = Color(0xFF141822)
            )
            .clip(RoundedCornerShape(22.dp))
            .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
    ) {
        content()
    }
}

@Composable
fun NebulaGlassMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
    destructive: Boolean = false
) {
    val auraColors = AuraTheme.colors
    val color = when {
        destructive -> Color(0xFFFF453A)
        selected -> auraColors.accent
        else -> auraColors.textPrimary
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = auraColors.accent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun NebulaGlassPopover(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    Popup(
        alignment = Alignment.TopCenter,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)
    ) {
        NebulaGlassSurface(
            shape = RoundedCornerShape(22.dp),
            blurRadiusDp = 18f,
            surfaceOpacity = 0.40f,
            tintColor = Color(0xFF161B26),
            modifier = modifier
                .widthIn(min = 200.dp, max = 300.dp)
                .border(0.75.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(22.dp))
                .padding(14.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

@Composable
fun NebulaGlassDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    confirmLabel: String = "OK",
    confirmDestructive: Boolean = false,
    onConfirm: (() -> Unit)? = null,
    dismissLabel: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    GlassDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        modifier = modifier,
        description = description,
        icon = icon,
        confirmLabel = confirmLabel,
        confirmDestructive = confirmDestructive,
        onConfirm = onConfirm,
        dismissLabel = dismissLabel,
        content = content
    )
}
