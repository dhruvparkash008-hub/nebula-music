package com.auramusic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.auramusic.core.ui.glass.AuraNavTab
import com.auramusic.core.ui.glass.FloatingGlassBottomBar
import com.auramusic.core.ui.glass.GlassButtonGroup
import com.auramusic.core.ui.glass.GlassButtonGroupItem
import com.auramusic.core.ui.glass.GlassControlSize
import com.auramusic.core.ui.glass.GlassMaterialMode
import com.auramusic.core.ui.glass.NebulaGlassActionButton
import com.auramusic.core.ui.glass.NebulaGlassButton
import com.auramusic.core.ui.glass.NebulaGlassDialog
import com.auramusic.core.ui.glass.NebulaGlassDropdown
import com.auramusic.core.ui.glass.NebulaGlassIconButton
import com.auramusic.core.ui.glass.NebulaGlassPopover
import com.auramusic.core.ui.glass.NebulaGlassSlider
import com.auramusic.core.ui.glass.NebulaGlassSurface
import com.auramusic.core.ui.glass.NebulaGlassTabs
import com.auramusic.core.ui.glass.NebulaGlassToggle
import com.auramusic.core.ui.theme.AuraTheme
import kotlinx.coroutines.delay

/**
 * Phase 7 verification screen exercising every unified NebulaGlass* interactive control
 * (buttons, long-press swell, toggle, slider, tabs, dropdown, popover, dialog, dock).
 */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun NebulaGlassTestScreen(
    onBack: () -> Unit,
    bottomInsetPadding: PaddingValues = PaddingValues(bottom = 110.dp),
    modifier: Modifier = Modifier
) {
    val colors = AuraTheme.colors
    var toggleChecked by remember { mutableStateOf(true) }
    var sliderValue by remember { mutableFloatStateOf(0.55f) }
    var selectedTab by remember { mutableStateOf("clear") }
    var dropdownIdx by remember { mutableIntStateOf(0) }
    var showPopover by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    var dockTab by remember { mutableStateOf(AuraNavTab.HOME) }
    var longPressStatus by remember { mutableStateOf("Hold to test liquid swell") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = bottomInsetPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text(
                text = "Liquid Glass Lab",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
        }

        // High-contrast refractive pattern behind controls so distortion & magnification are clearly visible
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1D2B64), Color(0xFFF8CDDA), Color(0xFF1A2980), Color(0xFF26D0CE))
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Buttons & Long-Press Swell",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NebulaGlassButton(
                        onClick = {},
                        label = "Clear Glass",
                        icon = Icons.Rounded.WaterDrop
                    )
                    NebulaGlassButton(
                        onClick = {},
                        material = GlassMaterialMode.TINTED,
                        label = "Tinted"
                    )
                    NebulaGlassIconButton(
                        onClick = {},
                        icon = Icons.Rounded.PlayArrow,
                        contentDescription = "Play"
                    )
                }

                NebulaGlassActionButton(
                    label = "Run Async Action",
                    pendingLabel = "Resolving...",
                    successLabel = "Completed",
                    onAction = {
                        delay(900L)
                        true
                    },
                    icon = Icons.Rounded.AutoAwesome
                )

                NebulaGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    longPressStatus = "Holding..."
                                    tryAwaitRelease()
                                    longPressStatus = "Released!"
                                },
                                onLongPress = { longPressStatus = "Long-press active!" }
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = longPressStatus,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }

                GlassButtonGroup {
                    GlassButtonGroupItem(onClick = {}, selected = true, label = "Studio")
                    GlassButtonGroupItem(onClick = {}, label = "Live")
                    GlassButtonGroupItem(onClick = {}, label = "Remix")
                }

                Text(
                    text = "Tabs, Toggle & Magnifying Slider",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                NebulaGlassTabs(
                    options = listOf("clear" to "Clear", "frost" to "Frosted", "lens" to "Lens"),
                    selectedKey = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Liquid Lens Toggle", color = Color.White, fontWeight = FontWeight.Medium)
                    NebulaGlassToggle(checked = toggleChecked, onCheckedChange = { toggleChecked = it })
                }

                NebulaGlassSlider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it }
                )

                Text(
                    text = "Dropdown, Popover & Dialog",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NebulaGlassDropdown(
                        label = "Quality",
                        options = listOf("FLAC Hi-Res", "FLAC Lossless", "Opus 160k"),
                        selectedIndex = dropdownIdx,
                        onSelect = { dropdownIdx = it }
                    )
                    Box {
                        NebulaGlassButton(
                            onClick = { showPopover = !showPopover },
                            label = "Popover",
                            size = GlassControlSize.MD
                        )
                        NebulaGlassPopover(
                            expanded = showPopover,
                            onDismissRequest = { showPopover = false }
                        ) {
                            Text("Liquid Glass Popover", fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Anchored glass surface with dim & spring entry.", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                            NebulaGlassButton(onClick = { showPopover = false }, label = "Close", size = GlassControlSize.SM)
                        }
                    }
                    NebulaGlassButton(
                        onClick = { showDialog = true },
                        label = "Dialog"
                    )
                }

                Text(
                    text = "Interactive Dock (Tap, Drag & Long-Press)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                FloatingGlassBottomBar(
                    selectedTab = dockTab,
                    onSelectTab = { dockTab = it },
                    hazeState = null
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showDialog) {
        NebulaGlassDialog(
            onDismissRequest = { showDialog = false },
            title = "Liquid Glass Dialog",
            description = "Unified Apple-HIG glass dialog with backdrop refraction and spring transition.",
            icon = Icons.Rounded.Tune,
            dismissLabel = "Cancel",
            confirmLabel = "Done",
            onConfirm = { showDialog = false }
        )
    }
}
