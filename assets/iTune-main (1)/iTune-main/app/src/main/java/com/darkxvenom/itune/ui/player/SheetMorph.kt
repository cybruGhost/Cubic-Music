/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 1:1 Gesture-driven Sheet Morph replicated directly from iTube / AirBeats.
 * Pinned precisely to the tip of the finger with zero latency, using GPU graphicsLayer.
 */
@Stable
class SheetMorph(
    private val scope: CoroutineScope,
    var gentleSpring: Boolean = false,
    private val onSettled: (expanded: Boolean) -> Unit
) {
    val progress = Animatable(0f, visibilityThreshold = 0.0005f)

    var dragging by mutableStateOf(false)
        private set

    private var startedExpanded = false
    var travel: Float = 1800f

    /**
     * Applies raw vertical delta (in pixels).
     * Upward drag (deltaY < 0) expands sheet (increases progress towards 1.0f).
     * Downward drag (deltaY > 0) collapses sheet (decreases progress towards 0.0f).
     */
    fun dragBy(deltaY: Float): Float {
        if (!dragging) {
            dragging = true
            startedExpanded = progress.value >= 0.5f
        }
        val safeTravel = travel.coerceAtLeast(100f)
        val before = progress.value.coerceIn(0f, 1f)
        val after = (before - deltaY / safeTravel).coerceIn(0f, 1f)
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            progress.snapTo(after)
        }
        return (before - after) * safeTravel
    }

    /**
     * Settle gesture release based on velocity and distance traveled.
     */
    fun settle(velocityY: Float) {
        if (!dragging) return
        dragging = false
        val p = progress.value
        val safeTravel = travel.coerceAtLeast(100f)

        val expand = when {
            // velocityY > 0 is downward fling -> collapse
            velocityY > FLING_PX_PER_S -> false
            // velocityY < 0 is upward fling -> expand
            velocityY < -FLING_PX_PER_S -> true
            startedExpanded -> p > 1f - DISMISS_FROM_FULL
            else -> p > EXPAND_FROM_MINI
        }

        val target = if (expand) 1f else 0f
        val velocityNorm = -velocityY / safeTravel
        val releaseSpec = if (gentleSpring) {
            val dist = abs(target - p).coerceAtLeast(0.01f)
            val toward = if (target > p) velocityNorm else -velocityNorm
            val omega = maxOf(GENTLE_SETTLE_OMEGA, if (toward > 0f) toward / dist else 0f)
                .coerceAtMost(GENTLE_MAX_OMEGA)
            spring(dampingRatio = 1f, stiffness = omega * omega, visibilityThreshold = 0.0005f)
        } else {
            if (expand) settleSpec else closeSpec
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            progress.animateTo(
                targetValue = target,
                animationSpec = releaseSpec,
                initialVelocity = velocityNorm
            )
        }
        onSettled(expand)
    }

    suspend fun animateTo(expanded: Boolean) {
        if (dragging) return
        val target = if (expanded) 1f else 0f
        if (progress.targetValue == target && (progress.isRunning || progress.value == target)) return
        val spec = when {
            gentleSpring -> gentleTapSpec
            expanded -> settleSpec
            else -> closeSpec
        }
        progress.animateTo(
            targetValue = target,
            animationSpec = spec
        )
    }

    companion object {
        const val FLING_PX_PER_S = 350f
        const val DISMISS_FROM_FULL = 0.15f
        const val EXPAND_FROM_MINI = 0.15f
        private const val GENTLE_SETTLE_OMEGA = 8.94f
        private const val GENTLE_MAX_OMEGA = 42f
        val settleSpec = spring<Float>(dampingRatio = 0.86f, stiffness = 650f, visibilityThreshold = 0.0005f)
        val closeSpec = spring<Float>(dampingRatio = 1f, stiffness = 650f, visibilityThreshold = 0.0005f)
        val gentleTapSpec = spring<Float>(dampingRatio = 0.96f, stiffness = 85f, visibilityThreshold = 0.0005f)
    }
}

@Composable
fun rememberSheetMorph(
    gentleSpring: Boolean = false,
    onSettled: (expanded: Boolean) -> Unit
): SheetMorph {
    val scope = rememberCoroutineScope()
    val morph = remember { SheetMorph(scope, gentleSpring, onSettled) }
    SideEffect { morph.gentleSpring = gentleSpring }
    return morph
}

/**
 * Modifier to bind vertical touch drag gestures to the SheetMorph with 1:1 tip-of-finger tracking.
 */
fun Modifier.sheetMorphDrag(
    morph: SheetMorph,
    enabled: () -> Boolean = { true },
    canStartAt: (Offset, IntSize) -> Boolean = { _, _ -> true },
): Modifier = this.pointerInput(morph) {
    val velocityTracker = VelocityTracker()
    var allowThisDrag = true
    detectVerticalDragGestures(
        onDragStart = { startOffset ->
            allowThisDrag = enabled() && canStartAt(startOffset, size)
            if (!allowThisDrag) return@detectVerticalDragGestures
            velocityTracker.resetTracking()
        },
        onVerticalDrag = { change, dragAmount ->
            if (!allowThisDrag || !enabled()) return@detectVerticalDragGestures
            velocityTracker.addPointerInputChange(change)
            morph.dragBy(dragAmount)
            change.consume()
        },
        onDragCancel = {
            if (!allowThisDrag || !enabled()) return@detectVerticalDragGestures
            allowThisDrag = false
            velocityTracker.resetTracking()
            morph.settle(0f)
        },
        onDragEnd = {
            if (!allowThisDrag || !enabled()) return@detectVerticalDragGestures
            allowThisDrag = false
            val velocityY = velocityTracker.calculateVelocity().y
            velocityTracker.resetTracking()
            morph.settle(velocityY)
        }
    )
}

/**
 * Modifier for FloatingMiniPlayer with axis-locked 1:1 tip-of-finger physics:
 * - Upward drag: expands full player via SheetMorph (or triggers [onInstantExpand] when [swipeUpFollows] is false)
 * - Downward drag: moves mini player down and dismisses when released past threshold
 * - Left / Right swipe: slides mini player smoothly for Next / Previous track
 */
fun Modifier.miniPlayerGestures(
    morph: SheetMorph,
    dismissOffset: Animatable<Float, *>,
    swipeOffsetX: Animatable<Float, *>,
    scope: CoroutineScope,
    dismissThresholdPx: Float,
    dismissTargetPx: Float,
    swipeThresholdPx: Float,
    maxSwipeDistancePx: Float,
    canSkipNext: () -> Boolean,
    canSkipPrevious: () -> Boolean,
    swipeUpFollows: () -> Boolean = { true },
    onInstantExpand: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit
): Modifier = this.pointerInput(morph) {
    val velocityTracker = VelocityTracker()
    val touchSlop = viewConfiguration.touchSlop

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        velocityTracker.resetTracking()
        velocityTracker.addPointerInputChange(down)

        var lockedAxis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
        var accumX = 0f
        var accumY = 0f
        var pointerId = down.id

        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == pointerId } ?: event.changes.firstOrNull()
            if (change == null) break
            pointerId = change.id

            if (!change.pressed) {
                when (lockedAxis) {
                    1 -> settleHorizontalMiniSwipe(
                        swipeOffsetX = swipeOffsetX,
                        velocityX = velocityTracker.calculateVelocity().x,
                        swipeThresholdPx = swipeThresholdPx,
                        maxSwipeDistancePx = maxSwipeDistancePx,
                        canSkipNext = canSkipNext,
                        canSkipPrevious = canSkipPrevious,
                        onSwipeNext = onSwipeNext,
                        onSwipePrevious = onSwipePrevious,
                        scope = scope
                    )
                    2 -> settleVerticalMiniDrag(
                        morph = morph,
                        dismissOffset = dismissOffset,
                        velocityY = velocityTracker.calculateVelocity().y,
                        dismissThresholdPx = dismissThresholdPx,
                        dismissTargetPx = dismissTargetPx,
                        onDismiss = onDismiss,
                        scope = scope
                    )
                }
                velocityTracker.resetTracking()
                break
            }

            if (change.isConsumed) {
                if (lockedAxis == 1) {
                    scope.launch {
                        swipeOffsetX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f))
                    }
                } else if (lockedAxis == 2) {
                    cancelVerticalMiniDrag(morph, dismissOffset, scope)
                }
                velocityTracker.resetTracking()
                break
            }

            velocityTracker.addPointerInputChange(change)
            val delta = change.positionChange()
            accumX += delta.x
            accumY += delta.y

            if (lockedAxis == 0) {
                val distSq = accumX * accumX + accumY * accumY
                if (distSq > touchSlop * touchSlop) {
                    if (abs(accumX) > abs(accumY) && morph.progress.value <= 0.05f) {
                        lockedAxis = 1
                        applyHorizontalMiniDrag(
                            swipeOffsetX = swipeOffsetX,
                            deltaX = accumX,
                            maxSwipeDistancePx = maxSwipeDistancePx,
                            canSkipNext = canSkipNext,
                            canSkipPrevious = canSkipPrevious,
                            scope = scope
                        )
                    } else {
                        if (accumY < 0f && !swipeUpFollows() && onInstantExpand != null) {
                            onInstantExpand()
                            velocityTracker.resetTracking()
                            change.consume()
                            break
                        }
                        lockedAxis = 2
                        applyVerticalMiniDrag(morph, dismissOffset, accumY, scope)
                    }
                    change.consume()
                }
            } else if (lockedAxis == 1) {
                applyHorizontalMiniDrag(
                    swipeOffsetX = swipeOffsetX,
                    deltaX = delta.x,
                    maxSwipeDistancePx = maxSwipeDistancePx,
                    canSkipNext = canSkipNext,
                    canSkipPrevious = canSkipPrevious,
                    scope = scope
                )
                change.consume()
            } else {
                applyVerticalMiniDrag(morph, dismissOffset, delta.y, scope)
                change.consume()
            }
        }
    }
}
// Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

private fun applyHorizontalMiniDrag(
    swipeOffsetX: Animatable<Float, *>,
    deltaX: Float,
    maxSwipeDistancePx: Float,
    canSkipNext: () -> Boolean,
    canSkipPrevious: () -> Boolean,
    scope: CoroutineScope
) {
    val current = swipeOffsetX.value
    val target = current + deltaX
    val atBlockedEdge = (target < 0f && !canSkipNext()) || (target > 0f && !canSkipPrevious())
    val weightedDelta = if (atBlockedEdge) deltaX * 0.28f else deltaX
    val nextX = (current + weightedDelta).coerceIn(-maxSwipeDistancePx, maxSwipeDistancePx)
    scope.launch(start = CoroutineStart.UNDISPATCHED) {
        swipeOffsetX.snapTo(nextX)
    }
}

private fun settleHorizontalMiniSwipe(
    swipeOffsetX: Animatable<Float, *>,
    velocityX: Float,
    swipeThresholdPx: Float,
    maxSwipeDistancePx: Float,
    canSkipNext: () -> Boolean,
    canSkipPrevious: () -> Boolean,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    scope: CoroutineScope
) {
    val x = swipeOffsetX.value
    val triggeredNext = (x < -swipeThresholdPx || (velocityX < -420f && x < -swipeThresholdPx * 0.35f)) && canSkipNext()
    val triggeredPrev = (x > swipeThresholdPx || (velocityX > 420f && x > swipeThresholdPx * 0.35f)) && canSkipPrevious()

    scope.launch {
        when {
            triggeredNext -> {
                swipeOffsetX.animateTo(
                    targetValue = -maxSwipeDistancePx,
                    animationSpec = tween(durationMillis = 120, easing = FastOutLinearInEasing)
                )
                onSwipeNext()
                swipeOffsetX.snapTo(maxSwipeDistancePx * 0.55f)
                swipeOffsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f)
                )
            }
            triggeredPrev -> {
                swipeOffsetX.animateTo(
                    targetValue = maxSwipeDistancePx,
                    animationSpec = tween(durationMillis = 120, easing = FastOutLinearInEasing)
                )
                onSwipePrevious()
                swipeOffsetX.snapTo(-maxSwipeDistancePx * 0.55f)
                swipeOffsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 440f)
                )
            }
            else -> {
                swipeOffsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f)
                )
            }
        }
    }
}

private fun applyVerticalMiniDrag(
    morph: SheetMorph,
    dismissOffset: Animatable<Float, *>,
    deltaY: Float,
    scope: CoroutineScope
) {
    if (deltaY > 0f) {
        if (morph.progress.value > 0.001f) {
            morph.dragBy(deltaY)
        } else {
            val newDismiss = dismissOffset.value + deltaY
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                dismissOffset.snapTo(newDismiss)
            }
        }
    } else if (deltaY < 0f) {
        if (dismissOffset.value > 0.001f) {
            val newDismiss = (dismissOffset.value + deltaY).coerceAtLeast(0f)
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                dismissOffset.snapTo(newDismiss)
            }
        } else {
            morph.dragBy(deltaY)
        }
    }
}

private fun cancelVerticalMiniDrag(
    morph: SheetMorph,
    dismissOffset: Animatable<Float, *>,
    scope: CoroutineScope
) {
    if (dismissOffset.value > 0f) {
        scope.launch {
            dismissOffset.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 600f))
        }
    }
    morph.settle(0f)
}

private fun settleVerticalMiniDrag(
    morph: SheetMorph,
    dismissOffset: Animatable<Float, *>,
    velocityY: Float,
    dismissThresholdPx: Float,
    dismissTargetPx: Float,
    onDismiss: () -> Unit,
    scope: CoroutineScope
) {
    if (dismissOffset.value > 0.001f) {
        val shouldDismiss = velocityY > 350f || dismissOffset.value > dismissThresholdPx
        scope.launch {
            if (shouldDismiss) {
                dismissOffset.animateTo(
                    targetValue = dismissTargetPx,
                    animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)
                )
                onDismiss()
                dismissOffset.snapTo(0f)
            } else {
                dismissOffset.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 600f)
                )
            }
        }
    } else {
        morph.settle(velocityY)
    }
}

/**
 * Unified 1:1 tip-of-finger gesture system for the morphing player sheet:
 * - When in Mini Player (progress <= 0.001f):
 *   - Dragging UP expands sheet toward Full Player
 *   - Dragging DOWN moves dismissOffset to dismiss & stop song
 * - When in Full Player / transitioning (0f < progress <= 1f):
 *   - Dragging DOWN collapses sheet toward Mini Player
 *   - Dragging UP expands toward Full Player
 *   - Releases settle cleanly via spring physics
 */
fun Modifier.unifiedSheetGestures(
    morph: SheetMorph,
    dismissOffset: Animatable<Float, *>,
    scope: CoroutineScope,
    dismissThresholdPx: Float,
    dismissTargetPx: Float,
    onDismiss: () -> Unit,
    canDragSheet: () -> Boolean = { true }
): Modifier = this.pointerInput(morph) {
    val velocityTracker = VelocityTracker()
    detectVerticalDragGestures(
        onDragStart = {
            velocityTracker.resetTracking()
        },
        onVerticalDrag = { change, dragAmount ->
            if (!canDragSheet()) return@detectVerticalDragGestures
            velocityTracker.addPointerInputChange(change)
            val p = morph.progress.value
            if (p <= 0.001f) {
                // Mini Player State
                if (dragAmount > 0f) {
                    // Dragging DOWN -> dismiss
                    val newDismiss = dismissOffset.value + dragAmount
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        dismissOffset.snapTo(newDismiss)
                    }
                } else if (dragAmount < 0f) {
                    // Dragging UP -> expand sheet
                    if (dismissOffset.value > 0.001f) {
                        val newDismiss = (dismissOffset.value + dragAmount).coerceAtLeast(0f)
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            dismissOffset.snapTo(newDismiss)
                        }
                    } else {
                        morph.dragBy(dragAmount)
                    }
                }
            } else {
                // Expanded or In-between State
                morph.dragBy(dragAmount)
            }
            change.consume()
        },
        onDragCancel = {
            velocityTracker.resetTracking()
            if (dismissOffset.value > 0f) {
                scope.launch {
                    dismissOffset.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 600f))
                }
            }
            morph.settle(0f)
        },
        onDragEnd = {
            if (!canDragSheet()) return@detectVerticalDragGestures
            val velocityY = velocityTracker.calculateVelocity().y
            velocityTracker.resetTracking()
            if (dismissOffset.value > 0.001f) {
                val shouldDismiss = velocityY > 350f || dismissOffset.value > dismissThresholdPx
                scope.launch {
                    if (shouldDismiss) {
                        dismissOffset.animateTo(
                            targetValue = dismissTargetPx,
                            animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)
                        )
                        onDismiss()
                        dismissOffset.snapTo(0f)
                    } else {
                        dismissOffset.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 600f)
                        )
                    }
                }
            } else {
                morph.settle(velocityY)
            }
        }
    )
}
