package com.auramusic.core.ui.motion

import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

private const val SLIDE_STIFFNESS = 195f
private const val SLIDE_SETTLED_PX = 0.5f
private const val SHEET_VELOCITY_FRESH_MS = 80f
private const val LAYOUT_WAIT_MS = 300L
private const val WINDOW_ENTER_MS = 600L

/**
 * Extended sheet clip shape from BitChord so docked artwork above the sheet
 * top edge is never clipped while animating into place.
 */
object PlayerSheetShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Rectangle(
        Rect(0f, -size.height, size.width, size.height)
    )
}

/**
 * Spring-based player sheet motion controller, ported from BitChord.
 * Controls open/close with a critically-damped 195-stiffness spring,
 * disables system ModalBottomSheet window fade/slide, and tracks EMA velocity.
 */
@Stable
class PlayerSheetMotion(
    private val scope: CoroutineScope,
    private val setShown: (Boolean) -> Unit = {},
) {
    /** NaN while sheet stands at its natural position. */
    var held by mutableFloatStateOf(Float.NaN)
        private set

    val holding: Boolean get() = !held.isNaN()
    var shown by mutableStateOf(false)
    var laidOut by mutableStateOf(false)

    private var sheetSampleAt = Float.NaN
    private var sheetSampleNanos = 0L
    private var sheetVelocity = 0f
    private var attachedWindow: Window? = null
    private var savedWindowAnimations: Int = 0
    private var restoreWindowJob: Job? = null

    var flingVelocity = 1800f
    var fullHeightPx = 2000f

    private var settle: Job? = null
    private var closing = false

    fun contentOffsetPx(): Int = if (held.isNaN()) 0 else held.roundToInt()

    fun attachWindow(window: Window?) {
        if (window == null || attachedWindow === window) return
        attachedWindow = window
        savedWindowAnimations = window.attributes.windowAnimations
        window.setWindowAnimations(0)
        restoreWindowJob?.cancel()
        restoreWindowJob = scope.launch {
            delay(WINDOW_ENTER_MS)
            if (attachedWindow === window) {
                window.setWindowAnimations(savedWindowAnimations)
            }
        }
    }

    private fun quietWindow() {
        attachedWindow?.setWindowAnimations(0)
    }

    private fun passTouchesThrough(pass: Boolean) {
        val window = attachedWindow ?: return
        if (pass) {
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        }
    }

    fun open(initialVelocity: Float = 0f) {
        settle?.cancel()
        closing = false
        passTouchesThrough(false)
        shown = true
        setShown(true)
        val start = if (held.isNaN()) fullHeightPx else held
        held = start
        settle = scope.launch {
            withTimeoutOrNull(LAYOUT_WAIT_MS) {
                while (!laidOut) {
                    delay(8L)
                }
            }
            val travel = fullHeightPx.coerceAtLeast(1f)
            val from = if (held.isNaN()) travel else held.coerceIn(0f, travel)
            animate(
                initialValue = from,
                targetValue = 0f,
                initialVelocity = initialVelocity,
                animationSpec = spring(
                    stiffness = SLIDE_STIFFNESS,
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    visibilityThreshold = SLIDE_SETTLED_PX,
                ),
            ) { value, _ ->
                held = value.coerceIn(0f, travel)
                if (abs(value) < SLIDE_SETTLED_PX) held = Float.NaN
            }
            held = Float.NaN
        }
    }

    fun close(onClosed: () -> Unit = {}) {
        if (closing) return
        closing = true
        settle?.cancel()
        quietWindow()
        passTouchesThrough(true)
        val initialVel = recentSheetVelocity()
        settle = scope.launch {
            try {
                val travel = fullHeightPx.coerceAtLeast(1f)
                val from = if (held.isNaN()) 0f else held.coerceIn(0f, travel)
                animate(
                    initialValue = from,
                    targetValue = travel,
                    initialVelocity = initialVel,
                    animationSpec = spring(
                        stiffness = SLIDE_STIFFNESS,
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        visibilityThreshold = SLIDE_SETTLED_PX,
                    ),
                ) { value, _ ->
                    held = value.coerceIn(0f, travel)
                }
                shown = false
                setShown(false)
                held = Float.NaN
                passTouchesThrough(false)
                onClosed()
            } finally {
                closing = false
            }
        }
    }

    fun drag(deltaPx: Float) {
        if (!shown && deltaPx >= 0f) return
        settle?.cancel()
        closing = false
        if (!shown) {
            shown = true
            setShown(true)
            held = fullHeightPx
        }
        val current = if (held.isNaN()) 0f else held
        val next = (current + deltaPx).coerceIn(0f, fullHeightPx)
        val now = System.nanoTime()
        if (!sheetSampleAt.isNaN()) {
            val dtMs = (now - sheetSampleNanos) / 1_000_000f
            if (dtMs > 0f && dtMs <= SHEET_VELOCITY_FRESH_MS) {
                val instant = (next - sheetSampleAt) / dtMs * 1000f
                sheetVelocity = 0.4f * sheetVelocity + 0.6f * instant
            } else if (dtMs > SHEET_VELOCITY_FRESH_MS) {
                sheetVelocity = 0f
            }
        }
        sheetSampleAt = next
        sheetSampleNanos = now
        held = next
    }

    private fun recentSheetVelocity(): Float {
        val ageMs = (System.nanoTime() - sheetSampleNanos) / 1_000_000f
        return if (ageMs <= SHEET_VELOCITY_FRESH_MS) sheetVelocity else 0f
    }

    fun release(velocityPx: Float, onClosed: () -> Unit = {}) {
        val pos = if (held.isNaN()) 0f else held
        val average = recentSheetVelocity()
        val speed = if (abs(average) > abs(velocityPx)) average else velocityPx
        val flick = abs(speed) >= flingVelocity
        val shouldOpen = if (flick) speed < 0f else pos < fullHeightPx / 2f
        if (!shouldOpen) {
            close(onClosed)
        } else {
            settle?.cancel()
            settle = scope.launch {
                val travel = fullHeightPx.coerceAtLeast(1f)
                animate(
                    initialValue = pos.coerceIn(0f, travel),
                    targetValue = 0f,
                    initialVelocity = speed,
                    animationSpec = spring(
                        stiffness = SLIDE_STIFFNESS,
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        visibilityThreshold = SLIDE_SETTLED_PX,
                    ),
                ) { value, _ ->
                    held = value.coerceIn(0f, travel)
                }
                held = Float.NaN
            }
        }
    }
}
