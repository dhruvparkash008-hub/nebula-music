package com.auramusic.core.ui.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.LyricLine
import com.auramusic.core.model.LyricsResult
import com.auramusic.core.ui.glass.LiquidGlassSurface
import com.auramusic.core.ui.glass.LocalEchoGlassSettings
import com.auramusic.core.ui.glass.resolvedTextColor
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private val trackSyncOffsetsMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

@Composable
fun AppleLyricsView(
    lyrics: LyricsResult?,
    currentPositionMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 72.dp),
    onInteraction: () -> Unit = {}
) {
    if (lyrics == null || lyrics.lines.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Lyrics unavailable for this track",
                style = MaterialTheme.typography.titleMedium,
                color = AuraTheme.colors.textTertiary
            )
        }
        return
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val customization = LocalUiCustomization.current
    val auraColors = AuraTheme.colors
    val echoGlass = LocalEchoGlassSettings.current
    val glassTextColor = echoGlass.resolvedTextColor(auraColors.textPrimary)

    var isUserScrolling by remember(lyrics.trackId) { mutableStateOf(false) }
    var syncOffsetMs by remember(lyrics.trackId) {
        mutableLongStateOf(trackSyncOffsetsMs[lyrics.trackId] ?: 0L)
    }

    val effectivePositionMs = (currentPositionMs + syncOffsetMs).coerceAtLeast(0L)
    val currentPositionState = rememberUpdatedState(effectivePositionMs)
    val currentOnInteraction = rememberUpdatedState(onInteraction)
    val activeIndex by remember(lyrics.lines, lyrics.isSynced) {
        derivedStateOf {
            if (!lyrics.isSynced) return@derivedStateOf -1
            findActiveLineIndex(lyrics.lines, currentPositionState.value)
        }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    currentOnInteraction.value()
                    if (lyrics.isSynced) {
                        isUserScrolling = true
                    }
                }
                return Offset.Zero
            }
        }
    }

    // Auto-resume sync after 6 seconds of inactivity if user stops dragging
    LaunchedEffect(isUserScrolling, listState.isScrollInProgress) {
        if (isUserScrolling && !listState.isScrollInProgress) {
            delay(6000L)
            isUserScrolling = false
        }
    }

    // Smooth auto-scroll to active line
    LaunchedEffect(activeIndex, isUserScrolling) {
        if (lyrics.isSynced && !isUserScrolling && activeIndex >= 0) {
            var viewportHeight = listState.layoutInfo.viewportSize.height
            if (viewportHeight <= 0) {
                kotlinx.coroutines.yield()
                viewportHeight = listState.layoutInfo.viewportSize.height
            }
            val centerOffset = -(viewportHeight * 0.28f).toInt()
            listState.animateScrollToItem(
                index = activeIndex,
                scrollOffset = centerOffset
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(26.dp),
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.08f to Color.Black,
                            0.86f to Color.Black,
                            1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            itemsIndexed(
                items = lyrics.lines,
                key = { index, line -> "${index}_${line.startTimeMs}" }
            ) { index, line ->
                val isActive = lyrics.isSynced && index == activeIndex
                val distance = if (activeIndex >= 0) abs(index - activeIndex) else 0

                LyricLineItem(
                    line = line,
                    isActive = isActive,
                    isSynced = lyrics.isSynced,
                    isWordSynced = lyrics.isWordSynced && customization.lyricsWordSyncEnabled,
                    currentPositionMs = effectivePositionMs,
                    distanceFromActive = distance,
                    disableBlur = isUserScrolling || !lyrics.isSynced || !customization.lyricsBlurEnabled,
                    fontSizeSp = customization.lyricsFontSizeSp,
                    textColor = auraColors.textPrimary,
                    onClick = {
                        onInteraction()
                        if (lyrics.isSynced) {
                            if (customization.hapticFeedbackEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            isUserScrolling = false
                            onSeekTo(line.startTimeMs)
                        }
                    }
                )
            }
        }

        // Compact sync-offset pill (-0.1s / +0.1s) for fine-tuning track sync
        if (lyrics.isSynced) {
            LiquidGlassSurface(
                hazeState = hazeState,
                shape = RoundedCornerShape(18.dp),
                cornerRadius = 18.dp,
                tintColor = auraColors.glassFill,
                blurRadius = customization.glassBlurDp.coerceAtMost(20f).dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "-0.1s",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassTextColor.copy(alpha = 0.85f),
                        modifier = Modifier
                            .clickable {
                                onInteraction()
                                syncOffsetMs = (syncOffsetMs - 100L).coerceIn(-3000L, 3000L)
                                trackSyncOffsetsMs[lyrics.trackId] = syncOffsetMs
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Text(
                        text = if (syncOffsetMs == 0L) "Sync" else String.format("%+.1fs", syncOffsetMs / 1000f),
                        style = MaterialTheme.typography.labelSmall,
                        color = glassTextColor,
                        modifier = Modifier
                            .clickable {
                                onInteraction()
                                syncOffsetMs = 0L
                                trackSyncOffsetsMs.remove(lyrics.trackId)
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                    Text(
                        text = "+0.1s",
                        style = MaterialTheme.typography.labelSmall,
                        color = glassTextColor.copy(alpha = 0.85f),
                        modifier = Modifier
                            .clickable {
                                onInteraction()
                                syncOffsetMs = (syncOffsetMs + 100L).coerceIn(-3000L, 3000L)
                                trackSyncOffsetsMs[lyrics.trackId] = syncOffsetMs
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Floating "Sync" pill when user overrides auto-scroll
        AnimatedVisibility(
            visible = lyrics.isSynced && isUserScrolling && activeIndex >= 0,
            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
        ) {
            LiquidGlassSurface(
                hazeState = hazeState,
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                tintColor = auraColors.glassFill,
                blurRadius = customization.glassBlurDp.coerceAtMost(24f).dp,
                modifier = Modifier
                    .clickable {
                        onInteraction()
                        if (customization.hapticFeedbackEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        isUserScrolling = false
                        coroutineScope.launch {
                            if (activeIndex >= 0) {
                                val viewportHeight = listState.layoutInfo.viewportSize.height
                                listState.animateScrollToItem(
                                    index = activeIndex,
                                    scrollOffset = -(viewportHeight * 0.28f).toInt()
                                )
                            }
                        }
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = auraColors.crimsonAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Sync",
                        style = MaterialTheme.typography.labelLarge,
                        color = glassTextColor
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricLineItem(
    line: LyricLine,
    isActive: Boolean,
    isSynced: Boolean,
    isWordSynced: Boolean,
    currentPositionMs: Long,
    distanceFromActive: Int,
    disableBlur: Boolean,
    fontSizeSp: Float,
    textColor: Color,
    onClick: () -> Unit
) {
    val scaleState = animateFloatAsState(
        targetValue = if (isActive) 1.05f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "LyricLineScale"
    )

    val alphaState = animateFloatAsState(
        targetValue = when {
            !isSynced -> 0.88f
            isActive -> 1.0f
            disableBlur -> 0.58f
            distanceFromActive == 0 -> 1.0f
            distanceFromActive == 1 -> 0.50f
            else -> 0.28f
        },
        animationSpec = tween(durationMillis = 280),
        label = "LyricLineAlpha"
    )

    val blurPx by animateFloatAsState(
        targetValue = when {
            !isSynced || isActive || disableBlur -> 0f
            distanceFromActive == 1 -> 3.5f
            else -> 6.5f
        },
        animationSpec = tween(durationMillis = 300),
        label = "LyricLineBlur"
    )

    val baseTextStyle = MaterialTheme.typography.headlineMedium.copy(
        fontSize = 32.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        textAlign = TextAlign.Start,
        shadow = if (isActive) {
            Shadow(
                color = textColor.copy(alpha = 0.28f),
                offset = Offset.Zero,
                blurRadius = 20f
            )
        } else {
            null
        }
    )

    val displayContent = if (line.isInstrumental) "• • •" else line.text

    val interactionSource = remember { MutableInteractionSource() }

    val lineModifier = Modifier
        .fillMaxWidth()
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
            transformOrigin = TransformOrigin(0f, 0.5f)
            alpha = alphaState.value
            if (blurPx > 0.5f && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                renderEffect = android.graphics.RenderEffect
                    .createBlurEffect(blurPx, blurPx, android.graphics.Shader.TileMode.DECAL)
                    .asComposeRenderEffect()
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
        .padding(end = 12.dp)

    if (line.isInstrumental && isActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "InstrumentalDots")
        val dotAlphas = List(3) { dotIdx ->
            infiniteTransition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 660, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(dotIdx * 220)
                ),
                label = "InstrumentalDot_$dotIdx"
            )
        }
        Row(
            modifier = lineModifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            dotAlphas.forEach { dotAlpha ->
                Text(
                    text = "•",
                    style = baseTextStyle,
                    color = textColor.copy(alpha = dotAlpha.value)
                )
            }
        }
    } else if (isActive && isWordSynced && line.words.isNotEmpty() && !line.isInstrumental) {
        val annotated = remember(line.words, currentPositionMs, textColor) {
            buildAnnotatedString {
                line.words.forEachIndexed { idx, word ->
                    val wordDuration = (word.endTimeMs - word.startTimeMs).coerceAtLeast(1L)
                    val rawProgress = ((currentPositionMs - word.startTimeMs).toFloat() / wordDuration)
                        .coerceIn(0f, 1f)
                    // v2.1.0 Apple/GSAP cubic ease-out curve for crisp word-by-word illumination
                    val easedProgress = 1f - (1f - rawProgress) * (1f - rawProgress) * (1f - rawProgress)
                    val wordColor = lerp(
                        start = textColor.copy(alpha = 0.36f),
                        stop = textColor,
                        fraction = easedProgress
                    )
                    val isCurrentlySinging = rawProgress in 0.01f..0.99f
                    withStyle(
                        SpanStyle(
                            color = wordColor,
                            fontWeight = if (easedProgress > 0.35f) FontWeight.ExtraBold else FontWeight.Bold,
                            shadow = if (isCurrentlySinging) {
                                Shadow(
                                    color = textColor.copy(alpha = 0.55f),
                                    offset = Offset.Zero,
                                    blurRadius = 20f
                                )
                            } else {
                                null
                            }
                        )
                    ) {
                        append(word.text)
                    }
                    if (idx < line.words.lastIndex && !word.text.endsWith(" ")) {
                        append(" ")
                    }
                }
            }
        }

        Text(
            text = annotated,
            style = baseTextStyle,
            modifier = lineModifier
        )
    } else if (isActive && !line.isInstrumental) {
        val dur = if (line.endTimeMs > line.startTimeMs) {
            line.endTimeMs - line.startTimeMs
        } else {
            3000L
        }
        val sweepCharPos = ((currentPositionMs - line.startTimeMs).toFloat() / dur).coerceIn(0f, 1f) * displayContent.length
        val annotated = remember(displayContent, sweepCharPos, textColor) {
            buildAnnotatedString {
                for (i in displayContent.indices) {
                    val t = ((sweepCharPos - i).coerceIn(-1.5f, 1.5f) + 1.5f) / 3f
                    val charAlpha = 0.38f + 0.62f * t
                    withStyle(
                        SpanStyle(
                            color = textColor.copy(alpha = charAlpha),
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append(displayContent[i])
                    }
                }
            }
        }

        Text(
            text = annotated,
            style = baseTextStyle,
            modifier = lineModifier
        )
    } else {
        Text(
            text = displayContent,
            style = baseTextStyle,
            color = textColor.copy(alpha = 0.92f),
            modifier = lineModifier
        )
    }
}

private fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
    if (lines.isEmpty()) return -1
    var low = 0
    var high = lines.lastIndex
    var result = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (lines[mid].startTimeMs <= positionMs) {
            result = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return result
}

/**
 * Single-line Apple-style word-by-word lyrics preview shown above the player progress bar.
 * Tapping expands smoothly into the full-screen AppleLyricsView.
 */
@Composable
fun WordSyncedLyricsPreviewLine(
    lyrics: LyricsResult?,
    currentPositionMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color = Color.White
) {
    val activeLine = remember(lyrics, currentPositionMs) {
        if (lyrics == null || lyrics.lines.isEmpty()) null
        else if (lyrics.isSynced) {
            val idx = findActiveLineIndex(lyrics.lines, currentPositionMs).coerceAtLeast(0)
            lyrics.lines.getOrNull(idx)
        } else {
            lyrics.lines.firstOrNull()
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (activeLine == null || activeLine.isInstrumental) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = null,
                tint = textColor.copy(alpha = 0.78f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (activeLine?.isInstrumental == true) "Instrumental" else "Lyrics",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = textColor.copy(alpha = 0.78f),
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        } else if (lyrics?.isWordSynced == true && activeLine.words.isNotEmpty()) {
            val annotated = remember(activeLine.words, currentPositionMs, textColor) {
                buildAnnotatedString {
                    activeLine.words.forEachIndexed { idx, word ->
                        val wordDuration = (word.endTimeMs - word.startTimeMs).coerceAtLeast(1L)
                        val raw = ((currentPositionMs - word.startTimeMs).toFloat() / wordDuration).coerceIn(0f, 1f)
                        val eased = 1f - (1f - raw) * (1f - raw)
                        val color = lerp(textColor.copy(alpha = 0.45f), textColor, eased)
                        withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) {
                            append(word.text)
                        }
                        if (idx < activeLine.words.lastIndex && !word.text.endsWith(" ")) {
                            append(" ")
                        }
                    }
                }
            }
            Text(
                text = annotated,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        } else {
            Text(
                text = activeLine.text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = textColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = ">",
            style = MaterialTheme.typography.bodyMedium,
            color = textColor.copy(alpha = 0.65f)
        )
    }
}
