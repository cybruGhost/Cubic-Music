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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class StudioStage { PLAYER, EDIT, COVER, MIDDLE, BAR }

enum class StudioSheet { CONTROLS, SEEKBAR, END_TIME, MENU_SLOT, COVER_OPTIONS }

internal val StudioTileCorner = 24.dp
internal val StudioTileGap = 6.dp
internal val StudioSpring: AnimationSpec<Float> = spring(dampingRatio = 0.86f, stiffness = 360f)
internal val StudioSnapSpring: AnimationSpec<Float> = spring(dampingRatio = 0.88f, stiffness = 420f)
internal const val StudioBoxScale = 0.62f
internal const val StudioBoxCenterY = 0.42f
internal val StudioBoxCorner = 28.dp

@Stable
class StudioMotion(private val scope: CoroutineScope, initial: Float = 0f) {
    private val state = mutableFloatStateOf(initial)
    private var job: Job? = null

    var value: Float
        get() = state.floatValue
        set(v) {
            job?.cancel()
            job = null
            state.floatValue = v
        }

    val settling: Boolean get() = job?.isActive == true

    fun stop() {
        job?.cancel()
        job = null
    }

    fun animateTo(
        target: Float,
        velocity: Float = 0f,
        spec: AnimationSpec<Float> = StudioSpring,
        onEnd: (() -> Unit)? = null,
    ) {
        job?.cancel()
        val from = state.floatValue
        if (abs(from - target) < 0.0005f && abs(velocity) < 0.01f) {
            state.floatValue = target
            onEnd?.invoke()
            return
        }
        job = scope.launch {
            animate(from, target, velocity, spec) { v, _ -> state.floatValue = v }
            onEnd?.invoke()
        }
    }
}

@Stable
class StudioAnchors {
    var root by mutableStateOf<LayoutCoordinates?>(null)
    var cover by mutableStateOf(Rect.Zero)
    var songInfo by mutableStateOf(Rect.Zero)
    var slider by mutableStateOf(Rect.Zero)
    var seekBar by mutableStateOf(Rect.Zero)
    var endTime by mutableStateOf(Rect.Zero)
    var sideButton by mutableStateOf(Rect.Zero)
    var chevron by mutableStateOf(Rect.Zero)
    var transport by mutableStateOf(Rect.Zero)
    var card by mutableStateOf(Rect.Zero)
    var volumeBar by mutableStateOf(Rect.Zero)
    var useVolumeBar by mutableStateOf(false)

    fun capture(setter: (Rect) -> Unit, coords: LayoutCoordinates) {
        val r = root
        val rect = if (r != null && r.isAttached && coords.isAttached) {
            r.localBoundingBoxOf(coords, clipBounds = false)
        } else {
            return
        }
        setter(rect)
    }

    fun middleGroupBounds(): Rect {
        val rects = listOf(songInfo, slider).filter { !it.isEmpty }
        if (rects.isEmpty()) return Rect.Zero
        return Rect(
            left = rects.minOf { it.left },
            top = rects.minOf { it.top },
            right = rects.maxOf { it.right },
            bottom = rects.maxOf { it.bottom },
        )
    }

    fun menuButtonsBounds(): Rect {
        val rects = listOf(sideButton, chevron).filter { !it.isEmpty }
        if (rects.isEmpty()) return Rect.Zero
        return Rect(
            left = rects.minOf { it.left },
            top = rects.minOf { it.top },
            right = rects.maxOf { it.right },
            bottom = rects.maxOf { it.bottom },
        )
    }

    fun bottomBarBounds(): Rect {
        val active = if (useVolumeBar) volumeBar else card
        return if (!active.isEmpty) active else if (!card.isEmpty) card else volumeBar
    }

    fun tileBounds(index: Int): Rect = when (index) {
        0 -> cover
        1 -> middleGroupBounds()
        2 -> transport
        3 -> bottomBarBounds()
        else -> Rect.Zero
    }
}

fun Modifier.studioAnchor(
    anchors: StudioAnchors,
    assign: (StudioAnchors, Rect) -> Unit,
): Modifier = this.onGloballyPositioned { coords ->
    val r = anchors.root ?: return@onGloballyPositioned
    if (r.isAttached && coords.isAttached) {
        assign(anchors, r.localBoundingBoxOf(coords, clipBounds = false))
    }
}

@Stable
class PlayerStudioState(
    private val scope: CoroutineScope,
    val onDone: () -> Unit,
) {
    var stage by mutableStateOf(StudioStage.EDIT)
    var sheet by mutableStateOf<StudioSheet?>(null)
    var sheetMenuSlot by mutableIntStateOf(0)

    val edit = StudioMotion(scope, 0f)
    val cover = StudioMotion(scope, 0f)
    val coverPage = StudioMotion(scope, 0f)
    val backdrop = StudioMotion(scope, 0f)
    val backdropPage = StudioMotion(scope, 0f)
    var backdropCommitted by mutableIntStateOf(0)
    val middle = StudioMotion(scope, 0f)
    val middleMenu = StudioMotion(scope, 0f)
    val bar = StudioMotion(scope, 0f)
    val barPage = StudioMotion(scope, 0f)
    val parts = StudioMotion(scope, 1f)

    val editing: Boolean get() = stage != StudioStage.PLAYER
    val engaged: Boolean get() = editing || edit.value > 0.001f

    val sheetCovered: Boolean
        get() = stage == StudioStage.MIDDLE || middle.value > 0.5f

    fun openEditor() {
        stage = StudioStage.EDIT
        sheet = null
        middle.value = 0f
        middleMenu.value = 0f
        cover.value = 0f
        backdrop.value = 0f
        bar.value = 0f
        edit.animateTo(1f)
    }

    fun openCover(initialIndex: Int, backdropIdx: Int) {
        coverPage.value = initialIndex.toFloat()
        backdropPage.value = backdropIdx.toFloat()
        backdropCommitted = backdropIdx
        backdrop.value = 0f
        stage = StudioStage.COVER
        cover.animateTo(1f)
    }

    fun openMiddle() {
        middleMenu.value = 0f
        stage = StudioStage.MIDDLE
        middle.animateTo(1f)
    }

    fun openBar(initialIndex: Int) {
        barPage.value = initialIndex.toFloat()
        stage = StudioStage.BAR
        bar.animateTo(1f)
    }

    fun openSheet(target: StudioSheet, menuSlot: Int = 0) {
        sheetMenuSlot = menuSlot
        sheet = target
    }

    fun closeSheet() {
        sheet = null
    }

    fun back() {
        if (sheet != null) {
            sheet = null
            return
        }
        when (stage) {
            StudioStage.PLAYER -> onDone()
            StudioStage.EDIT -> {
                edit.animateTo(0f) {
                    stage = StudioStage.PLAYER
                    onDone()
                }
            }
            StudioStage.COVER -> {
                backdrop.animateTo(0f)
                cover.animateTo(0f) { stage = StudioStage.EDIT }
            }
            StudioStage.MIDDLE -> {
                if (middleMenu.value > 0.5f) {
                    middleMenu.animateTo(0f)
                } else {
                    middle.animateTo(0f) { stage = StudioStage.EDIT }
                }
            }
            StudioStage.BAR -> {
                bar.animateTo(0f) { stage = StudioStage.EDIT }
            }
        }
    }
}

@Composable
fun rememberPlayerStudioState(onDone: () -> Unit): PlayerStudioState {
    val scope = rememberCoroutineScope()
    return remember(scope, onDone) { PlayerStudioState(scope, onDone) }
}
