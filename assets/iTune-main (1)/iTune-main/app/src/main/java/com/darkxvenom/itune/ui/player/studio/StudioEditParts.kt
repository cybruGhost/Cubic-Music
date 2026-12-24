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

package com.darkxvenom.itune.ui.player.studio

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

private val EditPaddingHorizontal = 6.dp
private val EditPaddingVertical = 6.dp

@Stable
class StudioParts(
    val studio: PlayerStudioState,
    val anchors: StudioAnchors,
    val tweaks: FlagshipLayoutTweaks,
    val onPickPart: (Int) -> Unit,
) {
    var tappedTile by mutableIntStateOf(-1)

    val active: Boolean
        get() = studio.stage == StudioStage.EDIT && studio.sheet == null &&
            studio.edit.value > 0.35f && studio.cover.value < 0.01f &&
            studio.middle.value < 0.01f && studio.bar.value < 0.01f

    val alpha: Float
        get() {
            if (studio.stage != StudioStage.EDIT) return 0f
            val subHide = (1f - maxOf(studio.cover.value, studio.middle.value, studio.bar.value) * 3f)
                .coerceIn(0f, 1f)
            return studio.edit.value.coerceIn(0f, 1f) * subHide
        }
}

@Composable
fun EditTiles(parts: StudioParts, modifier: Modifier = Modifier) {
    val studio = parts.studio
    val tweaks = parts.tweaks
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val shown by remember(studio) {
        derivedStateOf { studio.engaged && parts.alpha > 0.005f }
    }
    if (!shown) return

    val active by remember(parts) { derivedStateOf { parts.active } }
    val heldPart = tweaks.held
    val holdScale = animateFloatAsState(
        targetValue = if (heldPart != null) 1.022f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "tileHoldScale",
    )
    val holdTintAlpha by animateFloatAsState(
        targetValue = if (heldPart != null) 0.16f else 0f,
        animationSpec = tween(220),
        label = "tileHoldTint",
    )
    val tapFlash = remember { Animatable(0f) }
    val currentOnPick by rememberUpdatedState(parts.onPickPart)

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (!active) Modifier else Modifier.pointerInput(parts, tweaks) {
                    val touchSlop = viewConfiguration.touchSlop
                    val longPressMs = viewConfiguration.longPressTimeoutMillis
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val padX = with(density) { EditPaddingHorizontal.toPx() }
                        val padY = with(density) { EditPaddingVertical.toPx() }
                        val hitTile = (0..3).firstOrNull { idx ->
                            val r = parts.anchors.tileBounds(idx)
                            if (r.isEmpty) false
                            else {
                                val expanded = Rect(r.left - padX, r.top - padY, r.right + padX, r.bottom + padY)
                                expanded.contains(down.position)
                            }
                        } ?: return@awaitEachGesture

                        down.consume()
                        var isHold = false
                        var movedPastSlop = false
                        val heldTarget = when (hitTile) {
                            2 -> if (tweaks.controlsMovable) HeldPart.CONTROLS else null
                            3 -> if (tweaks.cardGrowable) HeldPart.CARD else null
                            else -> null
                        }

                        if (heldTarget != null) {
                            val earlyEnd = withTimeoutOrNull(longPressMs) {
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Main)
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                                    if (!ch.pressed) return@withTimeoutOrNull true
                                    if ((ch.position - down.position).getDistance() > touchSlop) {
                                        movedPastSlop = true
                                        return@withTimeoutOrNull true
                                    }
                                }
                                true
                            }
                            if (earlyEnd == null) {
                                isHold = true
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                tweaks.hold(heldTarget)
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Main)
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) break
                                    val dy = ch.positionChange().y
                                    if (abs(dy) > 0.1f) {
                                        when (heldTarget) {
                                            HeldPart.CONTROLS -> tweaks.moveControls(dy)
                                            HeldPart.CARD -> tweaks.growCard(dy)
                                        }
                                    }
                                    ch.consume()
                                }
                                tweaks.hold(null)
                                return@awaitEachGesture
                            }
                        } else {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Main)
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                if ((ch.position - down.position).getDistance() > touchSlop) {
                                    movedPastSlop = true
                                    break
                                }
                            }
                        }

                        if (!movedPastSlop && !isHold) {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            parts.tappedTile = hitTile
                            scope.launch {
                                tapFlash.snapTo(1f)
                                tapFlash.animateTo(0f, tween(220))
                            }
                            currentOnPick(hitTile)
                        }
                    }
                },
            ),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = parts.alpha },
        ) {
            val strokePx = 1.6.dp.toPx()
            val cornerPx = StudioTileCorner.toPx()
            val padX = EditPaddingHorizontal.toPx()
            val padY = EditPaddingVertical.toPx()
            val currentHeld = tweaks.held ?: tweaks.lastHeld
            val chevPath = Path()

            for (idx in 0..3) {
                val rect = parts.anchors.tileBounds(idx)
                if (rect.isEmpty) continue
                val isTileHeld = (idx == 2 && currentHeld == HeldPart.CONTROLS) ||
                    (idx == 3 && currentHeld == HeldPart.CARD)
                val otherDim = if (tweaks.held != null && !isTileHeld) 0.25f else 1f
                val s = if (isTileHeld && tweaks.held != null) holdScale.value else 1f
                val cx = rect.center.x
                val cy = rect.center.y
                val w = (rect.width + padX * 2f) * s
                val h = (rect.height + padY * 2f) * s
                val left = cx - w / 2f
                val top = cy - h / 2f

                if (isTileHeld && holdTintAlpha > 0.005f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = holdTintAlpha),
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(cornerPx),
                    )
                }
                if (parts.tappedTile == idx && tapFlash.value > 0.01f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.14f * tapFlash.value),
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(cornerPx),
                    )
                }
                drawRoundRect(
                    color = Color.White.copy(alpha = (if (idx == 0) 0.78f else 0.65f) * otherDim),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(cornerPx),
                    style = Stroke(width = strokePx),
                )

                // Up / down chevrons when dragging Controls or Card height
                if (isTileHeld && tweaks.held != null) {
                    val canUp = if (idx == 2) tweaks.canMoveControls(up = true) else tweaks.canGrowCard(taller = true)
                    val canDown = if (idx == 2) tweaks.canMoveControls(up = false) else tweaks.canGrowCard(taller = false)
                    val chevW = 10.dp.toPx()
                    val chevH = 5.dp.toPx()
                    val chevOffset = 10.dp.toPx()
                    if (canUp) {
                        chevPath.reset()
                        chevPath.moveTo(cx - chevW / 2f, top - chevOffset + chevH)
                        chevPath.lineTo(cx, top - chevOffset)
                        chevPath.lineTo(cx + chevW / 2f, top - chevOffset + chevH)
                        drawPath(chevPath, Color.White.copy(alpha = 0.85f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    if (canDown) {
                        chevPath.reset()
                        chevPath.moveTo(cx - chevW / 2f, top + h + chevOffset - chevH)
                        chevPath.lineTo(cx, top + h + chevOffset)
                        chevPath.lineTo(cx + chevW / 2f, top + h + chevOffset - chevH)
                        drawPath(chevPath, Color.White.copy(alpha = 0.85f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
    }
}
