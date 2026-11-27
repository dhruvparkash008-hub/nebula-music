package com.auramusic.core.ui.motion

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val SLIDE_STIFFNESS = 195f
private const val SLIDE_SETTLED_PX = 0.5f

/**
 * Spring-based player sheet motion controller, ported from BitChord.
 * Controls open/close with a critically-damped 195-stiffness spring
 * and supports follow-finger vertical drag.
 */
@Stable
class PlayerSheetMotion(
    private val scope: CoroutineScope,
) {
    /** NaN while sheet stands at its natural position. */
    var held by mutableFloatStateOf(Float.NaN)
        private set

    val holding: Boolean get() = !held.isNaN()
    var shown by mutableStateOf(false)

    private var sheetSampleAt = Float.NaN
    private var sheetSampleNanos = 0L
    private var sheetVelocity = 0f
    var flingVelocity = 1800f
    var fullHeightPx = 2000f

    private var settle: Job? = null

    fun open() {
        settle?.cancel()
        shown = true
        val start = if (held.isNaN()) fullHeightPx else held
        settle = scope.launch {
            animate(
                initialValue = start,
                targetValue = 0f,
                initialVelocity = -flingVelocity,
                animationSpec = spring(
                    stiffness = SLIDE_STIFFNESS,
                    dampingRatio = Spring.DampingRatioNoBouncy,
                ),
            ) { value, _ ->
                held = value
                if (abs(value) < SLIDE_SETTLED_PX) held = Float.NaN
            }
            held = Float.NaN
        }
    }

    fun close(onClosed: () -> Unit = {}) {
        settle?.cancel()
        settle = scope.launch {
            val from = if (held.isNaN()) 0f else held
            animate(
                initialValue = from,
                targetValue = fullHeightPx,
                animationSpec = spring(
                    stiffness = SLIDE_STIFFNESS,
                    dampingRatio = Spring.DampingRatioNoBouncy,
                ),
            ) { value, _ ->
                held = value
            }
            shown = false
            held = Float.NaN
            onClosed()
        }
    }

    fun drag(deltaPx: Float) {
        settle?.cancel()
        val current = if (held.isNaN()) 0f else held
        val next = (current + deltaPx).coerceIn(0f, fullHeightPx)
        val now = System.nanoTime()
        sheetVelocity = if (!sheetSampleAt.isNaN()) {
            val dt = (now - sheetSampleNanos) / 1_000_000f
            if (dt > 0f) (next - sheetSampleAt) / dt * 1000f else 0f
        } else 0f
        sheetSampleAt = next
        sheetSampleNanos = now
        held = next
    }

    fun release(velocityPx: Float, onClosed: () -> Unit = {}) {
        val pos = if (held.isNaN()) 0f else held
        val effectiveVel = if (abs(velocityPx) > 100f) velocityPx else sheetVelocity
        if (effectiveVel > flingVelocity || pos > fullHeightPx * 0.35f) {
            close(onClosed)
        } else {
            open()
        }
    }
}
