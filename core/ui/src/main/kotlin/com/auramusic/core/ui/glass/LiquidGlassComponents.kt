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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.auramusic.core.ui.theme.AuraTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class GlassMaterialMode {
    CLEAR,
    TINTED
}

enum class GlassControlSize(val heightDp: Dp, val horizontalPad: Dp) {
    SM(32.dp, 12.dp),
    MD(40.dp, 16.dp),
    LG(48.dp, 20.dp)
}

/**
 * Interactive Liquid Glass button: bends the live backdrop via AGSL/RenderEffect
 * and swells its refraction lens + scale on press.
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    material: GlassMaterialMode = GlassMaterialMode.CLEAR,
    size: GlassControlSize = GlassControlSize.MD,
    tintColor: Color? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    contentDescription: String? = null,
    label: String? = null
) {
    val echoGlass = LocalEchoGlassSettings.current
    val auraColors = AuraTheme.colors
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "glassBtnScale"
    )
    val lensBoost by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1.18f else 1.0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "glassBtnLens"
    )

    val resolvedTint = when (material) {
        GlassMaterialMode.CLEAR -> tintColor
        GlassMaterialMode.TINTED -> tintColor ?: auraColors.accent
    }
    val opacityOverride = if (material == GlassMaterialMode.TINTED) 0.72f else null
    val contentColor = when {
        !enabled -> auraColors.textTertiary
        material == GlassMaterialMode.TINTED -> Color.White
        else -> echoGlass.resolvedTextColor(auraColors.textPrimary)
    }

    val iconOnly = label.isNullOrBlank() && icon != null

    Box(
        modifier = modifier
            .height(size.heightDp)
            .then(if (iconOnly) Modifier.width(size.heightDp) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .echoLiquidGlass(
                shape = CircleShape,
                applyEdgeEffects = true,
                tintColor = resolvedTint,
                surfaceOpacity = opacityOverride,
                interactiveScale = lensBoost
            )
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = if (iconOnly) 0.dp else size.horizontalPad),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription ?: label,
                    tint = contentColor,
                    modifier = Modifier.size(if (size == GlassControlSize.SM) 16.dp else 18.dp)
                )
            }
            if (!label.isNullOrBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private enum class ActionBtnState { IDLE, PENDING, SUCCESS }

/**
 * Async Liquid Glass action button whose droplet/label transitions through
 * Idle -> Pending -> Success based on the real coroutine result.
 */
@Composable
fun GlassActionButton(
    label: String,
    pendingLabel: String,
    successLabel: String,
    onAction: suspend () -> Boolean,
    modifier: Modifier = Modifier,
    material: GlassMaterialMode = GlassMaterialMode.TINTED,
    size: GlassControlSize = GlassControlSize.MD,
    tintColor: Color? = null,
    resetAfterMs: Long = 1800L,
    icon: ImageVector? = null
) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(ActionBtnState.IDLE) }

    val displayLabel = when (state) {
        ActionBtnState.IDLE -> label
        ActionBtnState.PENDING -> pendingLabel
        ActionBtnState.SUCCESS -> successLabel
    }

    val auraColors = AuraTheme.colors
    val effectiveTint = when (state) {
        ActionBtnState.SUCCESS -> Color(0xFF1DB954)
        else -> tintColor ?: auraColors.accent
    }

    GlassButton(
        onClick = {
            if (state != ActionBtnState.IDLE) return@GlassButton
            scope.launch {
                state = ActionBtnState.PENDING
                val ok = runCatching { onAction() }.getOrDefault(false)
                state = if (ok) ActionBtnState.SUCCESS else ActionBtnState.IDLE
                if (ok && resetAfterMs > 0L) {
                    delay(resetAfterMs)
                    state = ActionBtnState.IDLE
                }
            }
        },
        modifier = modifier,
        material = material,
        size = size,
        tintColor = effectiveTint,
        icon = when (state) {
            ActionBtnState.SUCCESS -> Icons.Rounded.Check
            else -> icon
        },
        label = displayLabel
    )
}

/**
 * Unified Liquid Glass toolbar/button-group body; internal items are plain
 * (never glass-on-glass).
 */
@Composable
fun GlassButtonGroup(
    modifier: Modifier = Modifier,
    size: GlassControlSize = GlassControlSize.MD,
    material: GlassMaterialMode = GlassMaterialMode.CLEAR,
    tintColor: Color? = null,
    content: @Composable RowScope.() -> Unit
) {
    val auraColors = AuraTheme.colors
    val resolvedTint = if (material == GlassMaterialMode.TINTED) tintColor ?: auraColors.accent else tintColor
    val opacity = if (material == GlassMaterialMode.TINTED) 0.65f else null

    Row(
        modifier = modifier
            .height(size.heightDp)
            .echoLiquidGlass(
                shape = CircleShape,
                applyEdgeEffects = true,
                tintColor = resolvedTint,
                surfaceOpacity = opacity
            )
            .clip(CircleShape)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        content = content
    )
}

@Composable
fun GlassButtonGroupItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
    contentDescription: String? = null,
    label: String? = null
) {
    val auraColors = AuraTheme.colors
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "groupItemScale"
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (selected) 0.22f else 0f,
        animationSpec = tween(160),
        label = "groupItemSelected"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 3.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(Color.White.copy(alpha = bgAlpha))
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = if (label.isNullOrBlank()) 10.dp else 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription ?: label,
                    tint = if (selected) auraColors.textPrimary else auraColors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (!label.isNullOrBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) auraColors.textPrimary else auraColors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Segmented Liquid Glass tabs with a travelling glass lens pill.
 */
@Composable
fun GlassTabs(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    size: GlassControlSize = GlassControlSize.MD
) {
    if (options.isEmpty()) return
    val auraColors = AuraTheme.colors
    val haptics = LocalHapticFeedback.current
    val selectedIndex = options.indexOfFirst { it.first == selectedKey }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .height(size.heightDp)
            .echoLiquidGlass(
                shape = CircleShape,
                applyEdgeEffects = true,
                surfaceOpacity = 0.16f
            )
            .clip(CircleShape)
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "glassTabLensOffset"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.10f)
                        )
                    )
                )
                .border(0.6.dp, Color.White.copy(alpha = 0.32f), CircleShape)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, (key, title) ->
                val isSelected = idx == selectedIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) auraColors.textPrimary else auraColors.textSecondary,
                    animationSpec = tween(160),
                    label = "tabTextColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(key)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Compact 22dp Liquid Glass badge (one word / short code).
 */
@Composable
fun GlassBadge(
    text: String,
    modifier: Modifier = Modifier,
    tintColor: Color? = null
) {
    val auraColors = AuraTheme.colors
    Box(
        modifier = modifier
            .height(22.dp)
            .echoLiquidGlass(
                shape = CircleShape,
                applyEdgeEffects = true,
                tintColor = tintColor,
                blurRadiusDp = 6f,
                surfaceOpacity = if (tintColor != null) 0.45f else 0.16f
            )
            .clip(CircleShape)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = auraColors.textPrimary,
            maxLines = 1
        )
    }
}

/**
 * 48dp Clear Liquid Glass Search field.
 */
@Composable
fun GlassSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    placeholder: String = "Search songs, artists, albums",
    modifier: Modifier = Modifier
) {
    val auraColors = AuraTheme.colors
    val echoGlass = LocalEchoGlassSettings.current
    val textColor = echoGlass.resolvedTextColor(auraColors.textPrimary)

    Row(
        modifier = modifier
            .height(48.dp)
            .echoLiquidGlass(
                shape = CircleShape,
                applyEdgeEffects = true
            )
            .clip(CircleShape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search",
            tint = auraColors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = auraColors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                cursorBrush = SolidColor(auraColors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = textColor,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

/**
 * Apple HIG Liquid Glass Dialog with frosted glass pane, title, optional description,
 * and Apple-ordered action row (Cancel leading, main action trailing).
 */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    dismissOnClickOutside: Boolean = true,
    confirmLabel: String = "OK",
    confirmDestructive: Boolean = false,
    onConfirm: (() -> Unit)? = null,
    dismissLabel: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val auraColors = AuraTheme.colors
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 360.dp)
                .echoLiquidGlass(
                    shape = RoundedCornerShape(28.dp),
                    applyEdgeEffects = true,
                    blurRadiusDp = 22f,
                    surfaceOpacity = 0.55f,
                    tintColor = Color(0xFF151924)
                )
                .clip(RoundedCornerShape(28.dp))
                .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(28.dp))
                .padding(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (confirmDestructive) Color(0xFFFF453A) else auraColors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = auraColors.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = auraColors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                if (content != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = content
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!dismissLabel.isNullOrBlank()) {
                        GlassButton(
                            onClick = onDismissRequest,
                            material = GlassMaterialMode.CLEAR,
                            size = GlassControlSize.MD,
                            label = dismissLabel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    GlassButton(
                        onClick = { onConfirm?.invoke() ?: onDismissRequest() },
                        material = GlassMaterialMode.TINTED,
                        size = GlassControlSize.MD,
                        tintColor = if (confirmDestructive) Color(0xFFFF453A) else auraColors.accent,
                        label = confirmLabel,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
