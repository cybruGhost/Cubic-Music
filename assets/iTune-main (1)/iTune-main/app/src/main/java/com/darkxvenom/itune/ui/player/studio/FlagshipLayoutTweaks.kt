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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.data.library.SettingsStore

internal const val CoverRegionFraction = 0.63f
internal const val MinCoverRegionFraction = 0.42f
internal const val MaxCoverRegionFraction = 0.74f
internal val CardGrowthMax = 72.dp
private val MinGapAboveBar = 12.dp

enum class HeldPart { CONTROLS, CARD }

@Stable
class FlagshipLayoutTweaks internal constructor() {
    internal var shift by mutableFloatStateOf(0f)
    internal var growth by mutableFloatStateOf(0f)

    var held by mutableStateOf<HeldPart?>(null)
        private set

    var lastHeld by mutableStateOf<HeldPart?>(null)
        private set

    private var slack by mutableFloatStateOf(0f)
    private var highest by mutableFloatStateOf(0f)
    private var lowest by mutableFloatStateOf(0f)
    private var growthMax by mutableFloatStateOf(0f)

    var controlsMovable by mutableStateOf(false)
        private set

    var cardGrowable by mutableStateOf(false)
        private set

    internal var save: (shift: Float, growth: Float) -> Unit = { _, _ -> }

    internal fun setLimits(
        roomAboveBar: Dp,
        screenHeightPx: Float,
        density: Density,
        controlsMovable: Boolean,
        cardGrowable: Boolean,
    ) = with(density) {
        slack = ((roomAboveBar - MinGapAboveBar) * 2f).toPx().coerceAtLeast(0f)
        highest = (MinCoverRegionFraction - CoverRegionFraction) * screenHeightPx
        lowest = (MaxCoverRegionFraction - CoverRegionFraction) * screenHeightPx
        growthMax = CardGrowthMax.toPx()
        this@FlagshipLayoutTweaks.controlsMovable = controlsMovable
        this@FlagshipLayoutTweaks.cardGrowable = cardGrowable
    }

    fun cardGrowth(): Float = if (cardGrowable) growth.coerceIn(0f, growthLimit()) else 0f

    fun controlsOffset(): Float = if (controlsMovable) shift.coerceIn(highest, lowestNow()) else 0f

    private fun growthLimit(): Float = minOf(growthMax, slack - highest).coerceAtLeast(0f)

    private fun lowestNow(): Float = minOf(lowest, slack - cardGrowth()).coerceAtLeast(highest)

    internal fun canMoveControls(up: Boolean): Boolean =
        if (up) controlsOffset() > highest + 0.5f else controlsOffset() < lowestNow() - 0.5f

    internal fun canGrowCard(taller: Boolean): Boolean =
        if (taller) cardGrowth() < growthLimit() - 0.5f else cardGrowth() > 0.5f

    internal fun hold(part: HeldPart?) {
        held = part
        if (part != null) lastHeld = part
        if (part == null) {
            shift = controlsOffset()
            growth = cardGrowth()
            save(shift, growth)
        }
    }

    internal fun moveControls(dy: Float) {
        shift = (controlsOffset() + dy).coerceIn(highest, lowestNow())
    }

    internal fun growCard(dy: Float) {
        val next = (cardGrowth() - dy).coerceIn(0f, growthLimit())
        growth = next
        if (controlsOffset() > slack - next) shift = (slack - next).coerceAtLeast(highest)
    }

    internal fun reset(part: HeldPart) {
        when (part) {
            HeldPart.CONTROLS -> shift = 0f
            HeldPart.CARD -> growth = 0f
        }
        save(shift, growth)
    }

    internal fun resetAll() {
        shift = 0f
        growth = 0f
        save(0f, 0f)
    }
}

@Composable
fun rememberFlagshipLayoutTweaks(
    screenHeight: Dp,
    roomAboveBar: Dp,
    controlsMovable: Boolean,
    cardGrowable: Boolean,
): FlagshipLayoutTweaks {
    val context = LocalContext.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val tweaks = remember { FlagshipLayoutTweaks() }
    val density = LocalDensity.current
    val screenHeightPx = with(density) { screenHeight.toPx() }
    tweaks.setLimits(roomAboveBar, screenHeightPx, density, controlsMovable, cardGrowable)
    if (tweaks.held == null) {
        tweaks.shift = settingsState.flagshipControlsShiftPx
        tweaks.growth = settingsState.flagshipCardGrowthPx
    }
    tweaks.save = remember(context) {
        { s, g ->
            SettingsStore.setFloat(context, SettingsStore.KEY_FLAGSHIP_CONTROLS_SHIFT, s)
            SettingsStore.setFloat(context, SettingsStore.KEY_FLAGSHIP_CARD_GROWTH, g)
        }
    }
    LaunchedEffect(tweaks.controlsMovable, tweaks.cardGrowable) {
        if (tweaks.held != null) tweaks.hold(null)
    }
    return tweaks
}
