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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlin.math.roundToInt

/**
 * Zoomed middle section editor: lifts Side+Chevron menus, Seekbar, and End timestamp cleanly
 * against a darkened blurred still of the player so each element can be tapped and customized.
 */
@Composable
fun MiddleEditor(
    studio: PlayerStudioState,
    capture: StudioCapture,
    anchors: StudioAnchors,
    pieces: StudioPieces,
    menuLayout: FlagshipMenuLayout,
    modifier: Modifier = Modifier,
) {
    val open by remember(studio) {
        derivedStateOf { studio.stage == StudioStage.MIDDLE || studio.middle.value > 0.005f }
    }
    if (!open) return

    val view = LocalView.current
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val inMenuStage by remember(studio) { derivedStateOf { studio.middleMenu.value > 0.5f } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (inMenuStage) studio.middleMenu.animateTo(0f) else studio.back()
            },
    ) {
        val cam = capture.camera
        val m by remember(studio) { derivedStateOf { studio.middle.value.coerceIn(0f, 1f) } }
        val menuT by remember(studio) { derivedStateOf { studio.middleMenu.value.coerceIn(0f, 1f) } }

        val seekRect = anchors.seekBar
        val endRect = anchors.endTime
        val sideRect = anchors.sideButton
        val chevRect = anchors.chevron
        val menusRect = anchors.menuButtonsBounds()
        val groupRect = anchors.middleGroupBounds()

        // Shift and zoom parameters matching reference MiddleEditor geometry
        val zoomScale = lerp(1f, 1.38f, m) * lerp(1f, 0.92f, menuT)
        val focusY = if (!groupRect.isEmpty) groupRect.center.y else 0f

        Canvas(modifier = Modifier.fillMaxSize()) {
            val targetY = size.height * 0.62f
            val ty = if (focusY > 0f) (targetY - focusY) * m else 0f
            val tx = size.width * 0.14f * m

            if (cam != null) {
                with(cam) {
                    drawStill(tx = -tx, ty = ty, scale = zoomScale, alpha = m)
                    drawRect(Color.Black.copy(alpha = 0.52f * m))

                    // Lifted crisp pieces from capture
                    val crisp = cam.crisp
                    if (!sideRect.isEmpty) {
                        drawPiece(crisp, sideRect, tx = -tx, ty = ty, scale = zoomScale, alpha = m * (1f - menuT * 0.25f))
                    }
                    if (!chevRect.isEmpty) {
                        drawPiece(crisp, chevRect, tx = -tx, ty = ty, scale = zoomScale, alpha = m * (1f - menuT * 0.25f))
                    }
                    val seekAlpha = m * (1f - menuT)
                    if (!seekRect.isEmpty && seekAlpha > 0.01f) {
                        drawPiece(crisp, seekRect, tx = -tx, ty = ty, scale = zoomScale, alpha = seekAlpha)
                    }
                    if (!endRect.isEmpty && seekAlpha > 0.01f) {
                        drawPiece(crisp, endRect, tx = -tx, ty = ty, scale = zoomScale, alpha = seekAlpha)
                    }
                }
            } else {
                drawRect(Color.Black.copy(alpha = 0.78f * m))
            }

            // White rounded outline frames around the 3 middle controls (hidden smoothly when menu stage is open)
            val outlineAlpha = m * (1f - menuT)
            if (outlineAlpha > 0.01f) {
                val strokePx = 1.6.dp.toPx()
                val pad = 10.dp.toPx()
                val pivotX = size.width / 2f
                val pivotY = size.height / 2f
                fun transform(r: Rect): Rect {
                    val l = (r.left - pivotX) * zoomScale + pivotX - tx
                    val t = (r.top - pivotY) * zoomScale + pivotY + ty
                    val w = r.width * zoomScale
                    val h = r.height * zoomScale
                    return Rect(l - pad, t - pad, l + w + pad, t + h + pad)
                }

                listOf(menusRect, seekRect, endRect).forEach { raw ->
                    if (!raw.isEmpty) {
                        val tr = transform(raw)
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.72f * outlineAlpha),
                            topLeft = tr.topLeft,
                            size = tr.size,
                            cornerRadius = CornerRadius(18.dp.toPx()),
                            style = Stroke(width = strokePx),
                        )
                    }
                }
            }
        }

        // Labels & interactive hit zones matching Screenshot 6 (Edit menus / Edit Seekbar / Edit end timestamp)
        val mainLabelAlpha = (m * (1f - menuT * 1.4f)).coerceIn(0f, 1f)
        if (mainLabelAlpha > 0.01f) {
            Column(
                verticalArrangement = Arrangement.spacedBy(26.dp),
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 22.dp)
                    .offset(y = 76.dp)
                    .graphicsLayer { alpha = mainLabelAlpha },
            ) {
                MiddleActionLabelRow(
                    title = "Edit menus",
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        studio.middleMenu.animateTo(1f)
                    },
                )
                MiddleActionLabelRow(
                    title = "Edit Seekbar",
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        studio.openSheet(StudioSheet.SEEKBAR)
                    },
                )
                MiddleActionLabelRow(
                    title = "Edit end\ntimestamp",
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        studio.openSheet(StudioSheet.END_TIME)
                    },
                )
            }

            // Make the actual outlined target boxes on left also tappable directly
            if (!menusRect.isEmpty) {
                MiddleHitZone(
                    anchorsRect = menusRect,
                    txFactor = -0.14f,
                    m = m,
                    zoomScale = zoomScale,
                    focusY = focusY,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        studio.middleMenu.animateTo(1f)
                    },
                )
            }
            if (!seekRect.isEmpty) {
                MiddleHitZone(
                    anchorsRect = seekRect,
                    txFactor = -0.14f,
                    m = m,
                    zoomScale = zoomScale,
                    focusY = focusY,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        studio.openSheet(StudioSheet.SEEKBAR)
                    },
                )
            }
            if (!endRect.isEmpty) {
                MiddleHitZone(
                    anchorsRect = endRect,
                    txFactor = -0.14f,
                    m = m,
                    zoomScale = zoomScale,
                    focusY = focusY,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        studio.openSheet(StudioSheet.END_TIME)
                    },
                )
            }
        }

        // Menu Slot Editor stage (shown when tapping "Edit menus")
        if (menuT > 0.02f) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .graphicsLayer { alpha = menuT },
            ) {
                Text(
                    text = "Tap any slot to swap its button",
                    color = Color.White.copy(alpha = 0.65f),
                    fontFamily = SFProDisplay,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                )
                MenuSlotEditRow(
                    title = "Button by the chevron",
                    action = menuLayout.side,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        studio.openSheet(StudioSheet.MENU_SLOT, FlagshipMenuLayout.SideSlot)
                    },
                )
                menuLayout.slots.forEachIndexed { idx, action ->
                    MenuSlotEditRow(
                        title = "Menu button ${idx + 1}",
                        action = action,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            studio.openSheet(StudioSheet.MENU_SLOT, idx)
                        },
                    )
                }
            }
        }

        // Sub-header: < Edit Middle part
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = statusTop + 10.dp, start = 22.dp, end = 22.dp)
                .graphicsLayer { alpha = m },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        studio.back()
                    },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_back_ios),
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp).offset(x = 2.dp),
                )
            }
            Text(
                text = if (inMenuStage) "Edit menus" else "Edit Middle part",
                color = Color.White,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(start = 14.dp),
            )
        }
    }
}

@Composable
private fun MiddleActionLabelRow(
    title: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = title,
            color = Color.White,
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun MenuSlotEditRow(
    title: String,
    action: FlagshipStudioMenuAction,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xD91A1A1F))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f)),
        ) {
            Icon(
                painter = painterResource(action.icon),
                contentDescription = action.label,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White.copy(alpha = 0.6f),
                fontFamily = SFProDisplay,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = action.label,
                color = Color.White,
                fontFamily = SFProDisplay,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_hero_arrow_forward),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun MiddleHitZone(
    anchorsRect: Rect,
    txFactor: Float,
    m: Float,
    zoomScale: Float,
    focusY: Float,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val sw = constraints.maxWidth.toFloat()
                val sh = constraints.maxHeight.toFloat()
                val tx = sw * txFactor * m
                val targetY = sh * 0.62f
                val ty = if (focusY > 0f) (targetY - focusY) * m else 0f
                val pivotX = sw / 2f
                val pivotY = sh / 2f
                val padPx = 12.dp.roundToPx()
                val left = ((anchorsRect.left - pivotX) * zoomScale + pivotX + tx).roundToInt() - padPx
                val top = ((anchorsRect.top - pivotY) * zoomScale + pivotY + ty).roundToInt() - padPx
                val w = (anchorsRect.width * zoomScale).roundToInt().coerceAtLeast(1) + padPx * 2
                val h = (anchorsRect.height * zoomScale).roundToInt().coerceAtLeast(1) + padPx * 2
                val placeable = measurable.measure(
                    constraints.copy(minWidth = w, maxWidth = w, minHeight = h, maxHeight = h),
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(left, top)
                }
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    )
}
