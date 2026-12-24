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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class BarCardStyleOption(
    val prefValue: String,
    val label: String,
) {
    STACK(SettingsStore.FLAGSHIP_BAR_STACK, "Stack"),
    VOLUME(SettingsStore.FLAGSHIP_BAR_VOLUME, "Volume");
}

/**
 * Horizontal Card Style switcher matching Screenshot 4 ("Card Style / Stack" vs "Volume"):
 * zooms cleanly onto the bottom bar region and lets the user swipe or tap between Stack & Volume.
 */
@Composable
fun BarEditor(
    studio: PlayerStudioState,
    capture: StudioCapture,
    currentBarPref: String,
    previewLine: String,
    deviceName: String,
    @androidx.annotation.DrawableRes deviceIcon: Int,
    onSelectBar: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val open by remember(studio) {
        derivedStateOf { studio.stage == StudioStage.BAR || studio.bar.value > 0.005f }
    }
    if (!open) return

    val active = studio.stage == StudioStage.BAR && studio.sheet == null
    val view = LocalView.current
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val options = BarCardStyleOption.entries
    val committed = remember(currentBarPref) {
        if (currentBarPref == SettingsStore.FLAGSHIP_BAR_VOLUME) 1 else 0
    }
    val focusIdx by remember(studio, options.size) {
        derivedStateOf { studio.barPage.value.roundToInt().coerceIn(0, options.lastIndex) }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val gapPx = with(density) { 18.dp.toPx() }
        val cardScale = 0.80f
        val stride = w * cardScale + gapPx
        val b by remember(studio) { derivedStateOf { studio.bar.value.coerceIn(0f, 1f) } }

        val cam = capture.camera
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!active) Modifier else Modifier.pointerInput(stride, options.size) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val tracker = VelocityTracker().also { it.addPointerInputChange(down) }
                            val start = studio.barPage.value
                            studio.barPage.stop()
                            var dx = 0f
                            var dy = 0f
                            var dragging = false
                            var released = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    released = true
                                    break
                                }
                                val d = ch.positionChange()
                                dx += d.x
                                dy += d.y
                                tracker.addPointerInputChange(ch)
                                if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                                    dragging = abs(dx) >= abs(dy)
                                }
                                if (dragging) {
                                    ch.consume()
                                    val raw = start - dx / stride
                                    studio.barPage.value = when {
                                        raw < 0f -> raw * 0.3f
                                        raw > options.lastIndex -> options.lastIndex + (raw - options.lastIndex) * 0.3f
                                        else -> raw
                                    }
                                }
                            }
                            if (dragging) {
                                val vx = tracker.calculateVelocity().x
                                val flick = (-vx / stride).coerceIn(-3f, 3f)
                                val target = (studio.barPage.value + flick * 0.25f).roundToInt().coerceIn(0, options.lastIndex)
                                studio.barPage.animateTo(target.toFloat(), velocity = flick)
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onSelectBar(options[target].prefValue)
                            } else if (released) {
                                val tapX = down.position.x
                                val tapped = (studio.barPage.value + (tapX - w / 2f) / stride).roundToInt()
                                    .coerceIn(0, options.lastIndex)
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                studio.barPage.animateTo(tapped.toFloat())
                                onSelectBar(options[tapped].prefValue)
                            }
                        }
                    },
                ),
        ) {
            if (cam != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    with(cam) {
                        drawStill(scale = lerp(1f, 1.06f, b), alpha = b * 0.85f)
                    }
                    drawRect(Color.Black.copy(alpha = 0.56f * b))
                }
            } else {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f * b)))
            }

            // Centered Card Style title + current label right above the horizontal cards
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 148.dp)
                    .graphicsLayer { alpha = b },
            ) {
                Text(
                    text = "Card Style",
                    color = Color.White,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = options[focusIdx].label,
                    color = Color.White.copy(alpha = 0.65f),
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                )
            }

            // Side-by-side preview cards (Stack & Volume) matching Screenshot 4
            options.forEachIndexed { idx, option ->
                val isSelected = idx == committed
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(0.84f)
                        .graphicsLayer {
                            val pagePos = studio.barPage.value
                            translationX = (idx - pagePos) * stride
                            val dist = abs(idx - pagePos).coerceIn(0f, 1f)
                            scaleX = lerp(1f, 0.94f, dist)
                            scaleY = lerp(1f, 0.94f, dist)
                            alpha = b * lerp(1f, 0.72f, dist)
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xD91A1A20))
                        .border(
                            width = if (isSelected) 2.dp else 1.2.dp,
                            color = Color.White.copy(alpha = if (isSelected) 0.90f else 0.35f),
                            shape = RoundedCornerShape(24.dp),
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    if (option == BarCardStyleOption.STACK) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = previewLine.ifBlank { "Lyrics & Queue Card" },
                                color = Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Swipe up to flip between Lyrics & Up Next",
                                color = Color.White.copy(alpha = 0.6f),
                                fontFamily = SFProDisplay,
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.volume_off),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(16.dp),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.68f)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(Color.White),
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    painter = painterResource(deviceIcon),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = deviceName,
                                    color = Color.White,
                                    fontFamily = SFProDisplay,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Page indicator dots
            Canvas(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 148.dp)
                    .size(width = 36.dp, height = 6.dp)
                    .graphicsLayer { alpha = b },
            ) {
                val r = 3.dp.toPx()
                val step = 12.dp.toPx()
                val startX = (size.width - step) / 2f
                options.indices.forEach { i ->
                    val near = (1f - abs(studio.barPage.value - i)).coerceIn(0f, 1f)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.3f + 0.7f * near),
                        radius = r,
                        center = Offset(startX + i * step, size.height / 2f),
                    )
                }
            }
        }
    }
}
