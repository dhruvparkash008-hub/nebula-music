package com.auramusic.app.ui

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.auramusic.app.R
import com.auramusic.core.ui.backdrop.Backdrop
import com.auramusic.core.ui.backdrop.backdrops.layerBackdrop
import com.auramusic.core.ui.backdrop.backdrops.rememberLayerBackdrop
import com.auramusic.core.ui.backdrop.drawBackdrop
import com.auramusic.core.ui.backdrop.effects.blur
import com.auramusic.core.ui.backdrop.effects.colorControls
import com.auramusic.core.ui.backdrop.effects.lens
import com.auramusic.core.ui.backdrop.highlight.Highlight
import com.auramusic.core.ui.backdrop.shadow.Shadow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class LiquidGlassDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                LiquidGlassShowcaseScreen(
                    heroDrawableRes = R.drawable.hero_dog,
                    onBack = { finish() }
                )
            }
        }
    }
}

@Composable
fun Modifier.demoLiquidGlassSurface(
    backdrop: Backdrop,
    shape: Shape = RoundedCornerShape(24.dp),
    blurDp: Float = 8f,
    refractionDp: Float = 14f,
    tintColor: Color = Color.White,
    tintAlpha: Float = 0.10f,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return this.clip(shape).background(tintColor.copy(alpha = 0.72f))
    }
    val density = LocalDensity.current
    val scale = 0.4f
    val blurPx = with(density) { blurDp.dp.toPx() } * scale
    val lensPx = with(density) { refractionDp.dp.toPx() } * scale

    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            colorControls(saturation = 1.45f)
            if (blurPx > 0f) blur(blurPx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && lensPx > 0f) {
                lens(
                    refractionHeight = lensPx,
                    refractionAmount = lensPx,
                    depthEffect = true,
                    chromaticAberration = true
                )
            }
        },
        highlight = { Highlight.Default },
        shadow = { Shadow.Default },
        onDrawSurface = { drawRect(tintColor.copy(alpha = tintAlpha), size = size) },
        backdropScale = scale
    )
}

@Composable
fun LiquidGlassShowcaseScreen(
    heroDrawableRes: Int = R.drawable.hero_dog,
    onBack: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val backdrop = rememberLayerBackdrop {
        drawRect(Color(0xFF0A0D16))
        drawContent()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var sliderValue by remember { mutableFloatStateOf(0.65f) }
    var switchChecked by remember { mutableStateOf(true) }
    var checkboxChecked by remember { mutableStateOf(false) }
    var selectedOption by remember { mutableStateOf("Golden Hour") }
    var searchQuery by remember { mutableStateOf("") }
    var inputText by remember { mutableStateOf("Sunny") }
    var expandedAccordion by remember { mutableStateOf<String?>("optics") }
    var showDialog by remember { mutableStateOf(false) }
    var showDropdown by remember { mutableStateOf(false) }
    var showPopover by remember { mutableStateOf(false) }
    var showFullMenu by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var selectedHour by remember { mutableIntStateOf(9) }
    var selectedMinute by remember { mutableIntStateOf(30) }
    var sweepTrigger by remember { mutableStateOf(false) }
    var pageThemeAlt by remember { mutableStateOf(false) }

    fun showToast(msg: String) {
        scope.launch {
            toastMessage = msg
            delay(2500)
            if (toastMessage == msg) toastMessage = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Photo Background captured into `backdrop`
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            Image(
                painter = painterResource(id = heroDrawableRes),
                contentDescription = "Golden Retriever Landscape",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (pageThemeAlt) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x33143D6B))
                )
            }
        }

        // 2. Scrollable Showcase of all 21 Components
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar with Back + GlassCard + GlassBadge
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .demoLiquidGlassSurface(backdrop, RoundedCornerShape(26.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onBack != null) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .demoLiquidGlassSurface(backdrop, CircleShape, blurDp = 4f, refractionDp = 8f)
                                    .clip(CircleShape)
                                    .clickable(onClick = onBack),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            "Liquid Glass Kit (Android)",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    // GlassBadge
                    Box(
                        modifier = Modifier
                            .height(24.dp)
                            .demoLiquidGlassSurface(backdrop, CircleShape, blurDp = 4f, refractionDp = 8f)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("New", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    "All 21 components refracting your photo in real time.",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp
                )
            }

            // GlassTabs (Sliding Lens)
            DemoGlassTabs(
                backdrop = backdrop,
                options = listOf("Overview", "Controls", "Overlays"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )

            // GlassButton (Clear & Tinted) + GlassActionButton (Async + Sweep)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DemoGlassButton(
                    backdrop = backdrop,
                    label = "Clear",
                    tinted = false,
                    modifier = Modifier.weight(1f),
                    onClick = { showToast("Clear button pressed") }
                )
                DemoGlassButton(
                    backdrop = backdrop,
                    label = "Tinted",
                    tinted = true,
                    modifier = Modifier.weight(1f),
                    onClick = { showToast("Tinted button pressed") }
                )
                DemoGlassActionButton(
                    backdrop = backdrop,
                    modifier = Modifier.weight(1.3f),
                    onComplete = {
                        sweepTrigger = true
                        pageThemeAlt = !pageThemeAlt
                        showToast("Deployed & swept!")
                    }
                )
            }

            // GlassSlideToConfirm
            DemoGlassSlideToConfirm(
                backdrop = backdrop,
                text = "Slide to confirm walk",
                onConfirm = { showToast("Walk confirmed!") }
            )

            // GlassButtonGroup
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .demoLiquidGlassSurface(backdrop, CircleShape),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    Icons.Rounded.Favorite to "Like",
                    Icons.Rounded.Share to "Share",
                    Icons.Rounded.Bookmark to "Save",
                    Icons.Rounded.MoreHoriz to "More"
                ).forEachIndexed { idx, (icon, desc) ->
                    if (idx > 0) {
                        Box(
                            Modifier
                                .width(1.dp)
                                .height(20.dp)
                                .background(Color.White.copy(alpha = 0.25f))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { showToast("$desc tapped") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // RangeSlider + Switch + Checkbox
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .demoLiquidGlassSurface(backdrop, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Refraction & Toggles", color = Color.White, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White.copy(alpha = 0.85f),
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(checked = switchChecked, onCheckedChange = { switchChecked = it })
                        Text("Live Blur", color = Color.White, fontSize = 14.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Checkbox(checked = checkboxChecked, onCheckedChange = { checkboxChecked = it })
                        Text("HDR", color = Color.White, fontSize = 14.sp)
                    }
                }
            }

            // GlassSelect + GlassDropdownMenu + GlassPopover + GlassMenu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    var selectOpen by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .demoLiquidGlassSurface(backdrop, CircleShape)
                            .clickable { selectOpen = true }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(selectedOption, color = Color.White, fontSize = 13.sp, maxLines = 1)
                        Icon(Icons.Rounded.UnfoldMore, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = selectOpen, onDismissRequest = { selectOpen = false }) {
                        listOf("Golden Hour", "Morning Dew", "Lake Breeze").forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt) },
                                onClick = { selectedOption = opt; selectOpen = false }
                            )
                        }
                    }
                }

                Box {
                    DemoGlassButton(backdrop, "Actions", false, onClick = { showDropdown = true })
                    DropdownMenu(expanded = showDropdown, onDismissRequest = { showDropdown = false }) {
                        DropdownMenuItem(text = { Text("Edit Photo") }, onClick = { showDropdown = false; showToast("Edit") })
                        DropdownMenuItem(text = { Text("Duplicate") }, onClick = { showDropdown = false; showToast("Duplicated") })
                    }
                }

                Box {
                    DemoGlassButton(backdrop, "Info", false, onClick = { showPopover = !showPopover })
                    DropdownMenu(expanded = showPopover, onDismissRequest = { showPopover = false }) {
                        Column(Modifier.padding(12.dp).width(180.dp)) {
                            Text("Optical Glass", fontWeight = FontWeight.Bold)
                            Text("Uses AGSL Snell refraction on API 33+.", fontSize = 12.sp)
                        }
                    }
                }

                Box {
                    DemoGlassButton(backdrop, "Menu", false, onClick = { showFullMenu = true })
                    DropdownMenu(expanded = showFullMenu, onDismissRequest = { showFullMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Show Grid") },
                            leadingIcon = { Icon(Icons.Rounded.Check, null) },
                            onClick = { showFullMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = { showFullMenu = false; showDialog = true }
                        )
                    }
                }
            }

            // GlassSearch
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .demoLiquidGlassSurface(backdrop, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White)
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(Color.White),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) Text("Search breeds, parks...", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
                            inner()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (searchQuery.isNotBlank()) {
                    val matches = listOf("Golden Retriever", "Lake Park", "Sunny Trail")
                        .filter { it.contains(searchQuery, ignoreCase = true) }
                    matches.forEach { item ->
                        Text(
                            text = item,
                            color = Color.White,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { searchQuery = item; showToast("Selected $item") }
                                .padding(top = 8.dp)
                        )
                    }
                }
            }

            // GlassInput (with clear & validation)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .demoLiquidGlassSurface(backdrop, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.weight(1f)
                    )
                    if (inputText.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp).clickable { inputText = "" }
                        )
                    }
                }
                if (inputText.length < 3) {
                    Text("Name must be at least 3 characters", color = Color(0xFFFF8A80), fontSize = 12.sp)
                }
            }

            // GlassAccordion
            listOf(
                ("optics" to "Refraction Engine") to "AGSL RuntimeShader with curved Snell bezel and RGB dispersion.",
                ("fallback" to "API Compatibility") to "Full lens on API 33+, blur on API 31–32, tinted frost below API 31."
            ).forEach { (pair, body) ->
                val (key, title) = pair
                val isOpen = expandedAccordion == key
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .demoLiquidGlassSurface(backdrop, RoundedCornerShape(22.dp))
                        .clickable { expandedAccordion = if (isOpen) null else key }
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Icon(
                            if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                    AnimatedVisibility(visible = isOpen) {
                        Text(body, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }

            // GlassDateReel (Time wheel selector)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .demoLiquidGlassSurface(backdrop, RoundedCornerShape(24.dp))
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Walk Time", color = Color.White, fontWeight = FontWeight.SemiBold)
                LazyColumn(modifier = Modifier.height(72.dp).width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    items((6..21).toList()) { hr ->
                        Text(
                            text = "%02d".format(hr),
                            color = if (hr == selectedHour) Color.White else Color.White.copy(alpha = 0.45f),
                            fontWeight = if (hr == selectedHour) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 18.sp,
                            modifier = Modifier.clickable { selectedHour = hr }.padding(vertical = 4.dp)
                        )
                    }
                }
                Text(":", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                LazyColumn(modifier = Modifier.height(72.dp).width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    items(listOf(0, 15, 30, 45)) { min ->
                        Text(
                            text = "%02d".format(min),
                            color = if (min == selectedMinute) Color.White else Color.White.copy(alpha = 0.45f),
                            fontWeight = if (min == selectedMinute) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 18.sp,
                            modifier = Modifier.clickable { selectedMinute = min }.padding(vertical = 4.dp)
                        )
                    }
                }
            }

            // GlassDialog Trigger
            DemoGlassButton(
                backdrop = backdrop,
                label = "Open Apple-Style Glass Dialog",
                tinted = false,
                modifier = Modifier.fillMaxWidth(),
                onClick = { showDialog = true }
            )
        }

        // GlassDialog
        if (showDialog) {
            Dialog(onDismissRequest = { showDialog = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .demoLiquidGlassSurface(backdrop, RoundedCornerShape(28.dp), tintAlpha = 0.20f)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Save Photo Preset?", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "This updates your Golden Hour glass preset.",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 14.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DemoGlassButton(backdrop, "Cancel", false, Modifier.weight(1f)) { showDialog = false }
                        DemoGlassButton(backdrop, "Save", true, Modifier.weight(1f)) {
                            showDialog = false
                            showToast("Preset saved")
                        }
                    }
                }
            }
        }

        // sweepPage band overlay
        if (sweepTrigger) {
            val sweepProgress = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                sweepProgress.animateTo(1f, tween(650))
                sweepTrigger = false
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x883B82F6),
                                Color(0xAA93C5FD),
                                Color.Transparent
                            ),
                            startX = (sweepProgress.value * 2400f) - 600f,
                            endX = (sweepProgress.value * 2400f) + 200f
                        )
                    )
            )
        }

        // GlassToaster
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .demoLiquidGlassSurface(backdrop, CircleShape)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF81C784), modifier = Modifier.size(18.dp))
                Text(toastMessage.orEmpty(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun DemoGlassButton(
    backdrop: Backdrop,
    label: String,
    tinted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .demoLiquidGlassSurface(
                backdrop = backdrop,
                shape = CircleShape,
                tintColor = if (tinted) Color(0xFF0A84FF) else Color.White,
                tintAlpha = if (tinted) 0.55f else 0.12f
            )
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun DemoGlassActionButton(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    onComplete: () -> Unit
) {
    var state by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    Row(
        modifier = modifier
            .height(44.dp)
            .demoLiquidGlassSurface(backdrop, CircleShape, tintColor = Color(0xFF111827), tintAlpha = 0.55f)
            .clip(CircleShape)
            .clickable(enabled = state == 0) {
                scope.launch {
                    state = 1
                    delay(1200)
                    state = 2
                    onComplete()
                    delay(1500)
                    state = 0
                }
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = when (state) {
                1 -> "Deploying…"
                2 -> "Deployed ✓"
                else -> "Deploy"
            },
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (state == 0) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun DemoGlassTabs(
    backdrop: Backdrop,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .demoLiquidGlassSurface(backdrop, CircleShape)
            .padding(4.dp)
    ) {
        val tabW = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = tabW * selectedIndex,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
            label = "tabLens"
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(tabW)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.25f))
                .border(0.75.dp, Color.White.copy(alpha = 0.45f), CircleShape)
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { idx, title ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable { onSelect(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun DemoGlassSlideToConfirm(
    backdrop: Backdrop,
    text: String,
    onConfirm: () -> Unit
) {
    var dragPx by remember { mutableFloatStateOf(0f) }
    val animOffset by animateFloatAsState(targetValue = dragPx, animationSpec = spring(), label = "slide")

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .demoLiquidGlassSurface(backdrop, CircleShape)
            .padding(4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbSizePx = with(LocalDensity.current) { 44.dp.toPx() }
        val maxDrag = (constraints.maxWidth - thumbSizePx).coerceAtLeast(1f)

        Text(
            text = text,
            color = Color.White.copy(alpha = (1f - (dragPx / maxDrag)).coerceIn(0.2f, 0.9f)),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.Center)
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(animOffset.roundToInt(), 0) }
                .size(44.dp)
                .demoLiquidGlassSurface(backdrop, CircleShape, tintAlpha = 0.28f)
                .pointerInput(maxDrag) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragPx > maxDrag * 0.8f) {
                                onConfirm()
                            }
                            dragPx = 0f
                        },
                        onDragCancel = { dragPx = 0f },
                        onHorizontalDrag = { _, delta ->
                            dragPx = (dragPx + delta).coerceIn(0f, maxDrag)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = Color.White)
        }
    }
}