package com.auramusic.core.ui.lyrics

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.core.model.LyricLine
import com.auramusic.core.model.LyricsResult
import com.auramusic.core.ui.glass.LiquidGlassSurface
import com.auramusic.core.ui.theme.AuraTheme
import com.auramusic.core.ui.theme.LocalUiCustomization
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun AppleLyricsView(
    lyrics: LyricsResult?,
    currentPositionMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 72.dp)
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

    var isUserScrolling by remember { mutableStateOf(false) }

    val activeIndex by remember(lyrics.lines, currentPositionMs) {
        derivedStateOf {
            if (!lyrics.isSynced) return@derivedStateOf -1
            findActiveLineIndex(lyrics.lines, currentPositionMs)
        }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && lyrics.isSynced) {
                    isUserScrolling = true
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
            val viewportHeight = listState.layoutInfo.viewportSize.height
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
            verticalArrangement = Arrangement.spacedBy(22.dp),
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection)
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
                    currentPositionMs = currentPositionMs,
                    distanceFromActive = distance,
                    disableBlur = isUserScrolling || !lyrics.isSynced || !customization.lyricsBlurEnabled,
                    fontSizeSp = customization.lyricsFontSizeSp,
                    textColor = auraColors.textPrimary,
                    onClick = {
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
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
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
                        color = auraColors.textPrimary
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
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.12f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "LyricLineScale"
    )

    val alpha by animateFloatAsState(
        targetValue = when {
            !isSynced -> 0.88f
            isActive -> 1.0f
            disableBlur -> 0.65f
            else -> 0.42f
        },
        animationSpec = tween(durationMillis = 280),
        label = "LyricLineAlpha"
    )

    val targetBlur = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> 0.dp
        isActive || disableBlur -> 0.dp
        distanceFromActive == 1 -> 1.2.dp
        else -> 2.4.dp
    }
    val blurRadius by animateDpAsState(
        targetValue = targetBlur,
        animationSpec = tween(durationMillis = 280),
        label = "LyricLineBlur"
    )

    val baseTextStyle = MaterialTheme.typography.headlineMedium.copy(
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp * 1.27f).sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
        shadow = if (isActive) {
            Shadow(
                color = textColor.copy(alpha = 0.36f),
                offset = Offset.Zero,
                blurRadius = 18f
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
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0.5f)
            this.alpha = alpha
        }
        .let { mod ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > 0.dp) {
                mod.blur(blurRadius)
            } else {
                mod
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
        .padding(end = 24.dp)

    if (isActive && isWordSynced && line.words.isNotEmpty() && !line.isInstrumental) {
        val annotated = remember(line.words, currentPositionMs, textColor) {
            buildAnnotatedString {
                line.words.forEachIndexed { idx, word ->
                    val wordDuration = (word.endTimeMs - word.startTimeMs).coerceAtLeast(1L)
                    val wordProgress = ((currentPositionMs - word.startTimeMs).toFloat() / wordDuration)
                        .coerceIn(0f, 1f)
                    val wordColor = lerp(
                        start = textColor.copy(alpha = 0.48f),
                        stop = textColor,
                        fraction = wordProgress
                    )
                    withStyle(SpanStyle(color = wordColor)) {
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
    } else {
        val lineColor = if (isActive) {
            textColor
        } else {
            textColor.copy(alpha = 0.92f)
        }

        Text(
            text = displayContent,
            style = baseTextStyle,
            color = lineColor,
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
