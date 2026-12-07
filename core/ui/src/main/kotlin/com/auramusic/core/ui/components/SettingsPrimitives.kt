package com.auramusic.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

// ─── Aura Royal Mandala palette tokens ───────────────────────────────────────
private val AuraGroupBg       = Color(0x33240404)   // henna maroon 20%
private val AuraHeaderText    = Color(0xFFE88B44)   // copper amber
private val AuraRowTitle      = Color(0xFFFFF2DE)   // ivory
private val AuraRowSubtitle   = Color(0xFFBFA88A)   // warm taupe
private val AuraGold          = Color(0xFFF5C26B)   // filigree gold
private val AuraDivider       = Color(0x26F5C26B)   // gold 15%
private val AuraDisabled      = Color(0x66FFF2DE)   // ivory 40%

private val ROW_INSET  = 16.dp
private val ICON_SIZE  = 22.dp
private val TEXT_INSET = 52.dp
private val ROW_HEIGHT = 52.dp

// ─── SettingsSearch ───────────────────────────────────────────────────────────

class SettingsSearch(val query: String, val inPage: Boolean = false) {
    private val lower = query.lowercase()
    var hits = 0
        private set

    fun matches(vararg keywords: String): Boolean {
        if (lower.isBlank()) return true
        val hit = keywords.any { it.lowercase().contains(lower) }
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
            color = AuraRowTitle,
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
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        if (header != null) {
            Text(
                text = header.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = AuraHeaderText,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                ),
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = AuraGroupBg,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(content = content)
        }
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall.copy(color = AuraRowSubtitle),
                modifier = Modifier.padding(start = 4.dp, top = 6.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

// ─── SearchableSettingsGroup ──────────────────────────────────────────────────

class SearchableSettingsGroupScope(
    val search: SettingsSearch,
    val rows: MutableList<@Composable () -> Unit> = mutableListOf(),
) {
    fun row(vararg keywords: String, divided: Boolean = true, content: @Composable () -> Unit) {
        if (search.matches(*keywords)) {
            rows += {
                content()
                if (divided) HorizontalDivider(
                    color = com.auramusic.core.ui.theme.AuraTheme.colors.dividerSubtle,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = TEXT_INSET)
                )
            }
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
    val scope = SearchableSettingsGroupScope(search).also(content)
    if (scope.rows.isEmpty()) return
    SettingsGroup(modifier = modifier, header = header, footer = footer) {
        scope.rows.forEachIndexed { i, row ->
            row()
            // last row: no divider (scope already conditionally adds it)
        }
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
    val alpha = if (enabled) 1f else 0.4f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = ROW_INSET, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Leading icon slot
        Box(
            modifier = Modifier
                .size(ICON_SIZE + 10.dp)
                .padding(end = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                iconContent != null -> iconContent()
                icon != null        -> Icon(imageVector = icon, contentDescription = null, tint = com.auramusic.core.ui.theme.AuraTheme.colors.losslessGold.copy(alpha = alpha), modifier = Modifier.size(ICON_SIZE))
                iconPainter != null -> Icon(painter = iconPainter, contentDescription = null, tint = com.auramusic.core.ui.theme.AuraTheme.colors.losslessGold.copy(alpha = alpha), modifier = Modifier.size(ICON_SIZE))
                else                -> Spacer(Modifier.size(ICON_SIZE))
            }
        }
        // Title + subtitle
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = AuraRowTitle.copy(alpha = alpha),
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = AuraRowSubtitle.copy(alpha = alpha)),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Value / badge / trailing
        Spacer(Modifier.width(8.dp))
        if (badge != null) {
            Surface(shape = RoundedCornerShape(50), color = AuraGold.copy(alpha = 0.2f)) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(color = AuraGold),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
        }
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(color = AuraGold.copy(alpha = alpha)),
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
                tint = AuraRowSubtitle.copy(alpha = alpha),
                modifier = Modifier.size(18.dp),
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(start = ROW_INSET + ICON_SIZE + 14.dp, end = ROW_INSET, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = AuraRowTitle.copy(alpha = if (enabled) 1f else 0.4f),
                ),
            )
            if (subtitle != null) Text(text = subtitle, style = MaterialTheme.typography.bodySmall.copy(color = AuraRowSubtitle))
            if (badge != null) {
                Surface(shape = RoundedCornerShape(50), color = AuraGold.copy(alpha = 0.18f)) {
                    Text(text = badge, style = MaterialTheme.typography.labelSmall.copy(color = AuraGold), modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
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
    val trackColor by animateColorAsState(
        targetValue = if (checked) AuraGold else Color(0x44FFF2DE),
        animationSpec = tween(200), label = "ios_track",
    )
    val thumbOffset by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(200), label = "ios_thumb",
    )
    val scale by animateFloatAsState(
        targetValue = if (checked) 1.1f else 1f,
        animationSpec = tween(150), label = "ios_scale",
    )
    Box(
        modifier = modifier
            .scale(scale)
            .width(48.dp).height(28.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(start = (2 + thumbOffset * 20).dp, top = 2.dp, bottom = 2.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.White),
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
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x22F5C26B))
            .horizontalScroll(rememberScrollState()),
    ) {
        options.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            Surface(
                shape = RoundedCornerShape(50),
                color = if (selected) AuraGold else Color.Transparent,
                modifier = Modifier.clickable { onSelect(i) },
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (selected) Color(0xFF240404) else AuraGold,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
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
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder, color = AuraRowSubtitle) },
        singleLine = true,
        shape = RoundedCornerShape(50),
        colors = TextFieldDefaults.colors(
            focusedContainerColor   = Color(0x33F5C26B),
            unfocusedContainerColor = Color(0x1AF5C26B),
            focusedTextColor        = AuraRowTitle,
            unfocusedTextColor      = AuraRowTitle,
            cursorColor             = AuraGold,
            focusedIndicatorColor   = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}
