package com.auramusic.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.ui.theme.AuraTheme

private val ROW_INSET = 16.dp
private val ICON_SIZE = 22.dp
private val TEXT_INSET = 52.dp
private val ROW_HEIGHT = 52.dp

// ─── SettingsSearch ───────────────────────────────────────────────────────────

class SettingsSearch(val query: String, val inPage: Boolean = false) {
    private val lower = query.trim().lowercase()
    var hits = 0
        private set

    fun matches(vararg keywords: String): Boolean {
        if (lower.isBlank()) return true
        val hit = keywords.any { it.isNotBlank() && it.lowercase().contains(lower) }
        if (hit) hits++
        return hit
    }
}

// ─── SettingsPageTitle ────────────────────────────────────────────────────────

@Composable
fun SettingsPageTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.Bold,
            color = AuraTheme.colors.textPrimary,
        ),
        modifier = modifier.padding(start = ROW_INSET, top = 20.dp, bottom = 12.dp),
    )
}

// ─── SettingsGroup ────────────────────────────────────────────────────────────

@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AuraTheme.colors
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        if (header != null) {
            Text(
                text = header.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                ),
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceCard,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(content = content)
        }
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                modifier = Modifier.padding(start = 4.dp, top = 6.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

// ─── SearchableSettingsGroup ──────────────────────────────────────────────────

class SearchableSettingsGroupScope(
    val search: SettingsSearch,
    val header: String? = null,
) {
    data class RowEntry(
        val divided: Boolean,
        val content: @Composable () -> Unit,
    )

    val entries: MutableList<RowEntry> = mutableListOf()

    fun row(vararg keywords: String, divided: Boolean = true, content: @Composable () -> Unit) {
        if (search.matches(*keywords, header.orEmpty())) {
            entries += RowEntry(divided = divided, content = content)
        }
    }

    @Composable
    fun RenderRows() {
        val dividerColor = AuraTheme.colors.dividerSubtle
        entries.forEachIndexed { index, entry ->
            if (index > 0 && entry.divided) {
                HorizontalDivider(
                    color = dividerColor,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = TEXT_INSET),
                )
            }
            entry.content()
        }
    }
}

@Composable
fun SearchableSettingsGroup(
    search: SettingsSearch,
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: SearchableSettingsGroupScope.() -> Unit,
) {
    val scope = SearchableSettingsGroupScope(search = search, header = header).also(content)
    if (scope.entries.isEmpty()) return
    SettingsGroup(modifier = modifier, header = header, footer = footer) {
        scope.RenderRows()
    }
}

// ─── SettingsRow ──────────────────────────────────────────────────────────────

@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    iconContent: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    value: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = AuraTheme.colors
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = ROW_INSET, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Leading icon slot
        when {
            iconContent != null -> {
                Box(
                    modifier = Modifier.size(ICON_SIZE),
                    contentAlignment = Alignment.Center,
                ) {
                    iconContent()
                }
                Spacer(Modifier.width(14.dp))
            }
            icon != null -> {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent.copy(alpha = alpha),
                    modifier = Modifier.size(ICON_SIZE),
                )
                Spacer(Modifier.width(14.dp))
            }
            iconPainter != null -> {
                Icon(
                    painter = iconPainter,
                    contentDescription = null,
                    tint = colors.accent.copy(alpha = alpha),
                    modifier = Modifier.size(ICON_SIZE),
                )
                Spacer(Modifier.width(14.dp))
            }
            else -> {
                Spacer(Modifier.size(ICON_SIZE))
                Spacer(Modifier.width(14.dp))
            }
        }
        // Title + subtitle
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = colors.textPrimary.copy(alpha = alpha),
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.textSecondary.copy(alpha = alpha),
                    ),
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Value / badge / trailing
        Spacer(Modifier.width(8.dp))
        if (badge != null) {
            Surface(shape = RoundedCornerShape(50), color = colors.accent.copy(alpha = 0.16f)) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.accent),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
        }
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(color = colors.accent.copy(alpha = alpha)),
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
        }
        if (trailing != null) {
            trailing()
        } else if (onClick != null) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary.copy(alpha = alpha),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// ─── SettingsSubRow ───────────────────────────────────────────────────────────

@Composable
fun SettingsSubRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
) {
    val colors = AuraTheme.colors
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(start = TEXT_INSET, end = ROW_INSET, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textPrimary.copy(alpha = alpha),
                ),
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textSecondary.copy(alpha = alpha),
                    ),
                )
            }
            if (badge != null) {
                Surface(shape = RoundedCornerShape(50), color = colors.accent.copy(alpha = 0.16f)) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.accent),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
        IosSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

// ─── IosSwitch ────────────────────────────────────────────────────────────────

@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val isLight = AuraTheme.colors.isLight
    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            if (isLight) Color(0xFF34C759).copy(alpha = 0.85f) else Color(0xFF30D158).copy(alpha = 0.82f)
        } else {
            Color(0xFF787880).copy(alpha = if (isLight) 0.18f else 0.28f)
        },
        animationSpec = tween(200),
        label = "ios_track",
    )
    val trackBorderAlpha by animateFloatAsState(
        targetValue = if (checked) 0.35f else 0.18f,
        animationSpec = tween(200),
        label = "ios_track_border",
    )
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 560f),
        label = "ios_thumb",
    )
    val travelPx = with(LocalDensity.current) { 20.dp.toPx() }
    val thumbBrush = remember {
        androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(Color.White, Color(0xFFEAF0FA))
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .size(width = 64.dp, height = 28.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .then(
                Modifier.padding(0.dp)
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onCheckedChange(!checked) }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val velocityStretch = 1f + kotlin.math.sin(thumbProgress * Math.PI).toFloat() * 0.10f
                    translationX = thumbProgress * travelPx
                    scaleX = velocityStretch
                }
                .size(width = 40.dp, height = 24.dp)
                .shadow(3.dp, RoundedCornerShape(50), clip = false)
                .clip(RoundedCornerShape(50))
                .background(thumbBrush),
        )
    }
}

// ─── PillSegmentedControl ─────────────────────────────────────────────────────

@Composable
fun PillSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuraTheme.colors
    val trackColor = Color(0xFF767680).copy(alpha = if (colors.isLight) 0.12f else 0.24f)
    val pillColor = if (colors.isLight) Color.White else colors.surfaceCardElevated
    val pillShape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(trackColor)
            .padding(3.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val count = options.size.coerceAtLeast(1)
            val segmentWidth = maxWidth / count
            val clampedIndex = selectedIndex.coerceIn(0, count - 1)
            val pillOffset by animateDpAsState(
                targetValue = segmentWidth * clampedIndex,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                label = "pill_offset",
            )
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(segmentWidth)
                    .height(34.dp)
                    .shadow(1.dp, pillShape, clip = false)
                    .clip(pillShape)
                    .background(pillColor),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { i, label ->
                    val selected = i == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(pillShape)
                            .clickable { onSelect(i) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (selected) colors.textPrimary else colors.textSecondary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

// ─── SearchField ──────────────────────────────────────────────────────────────

@Composable
fun AuraSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search settings…",
) {
    val colors = AuraTheme.colors
    val focusManager = LocalFocusManager.current
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder, color = colors.textSecondary) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.textSecondary,
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = colors.textSecondary,
                    )
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceCard,
            unfocusedContainerColor = colors.surfaceCard,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            cursorColor = colors.accent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}
