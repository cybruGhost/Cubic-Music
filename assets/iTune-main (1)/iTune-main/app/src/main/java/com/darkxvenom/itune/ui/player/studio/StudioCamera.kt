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

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * Downscaled blurred frame of the live player sheet paired with sharp lifted piece captures
 * so zoomed sub-editors pan over a still backdrop with crisp foreground controls.
 */
class StudioCamera(
    val blurred: ImageBitmap,
    val crisp: ImageBitmap,
) {
    private val maskPaint = Paint().apply {
        color = Color.Black
        blendMode = BlendMode.Clear
    }

    private val layerPaint = Paint()

    fun DrawScope.drawStill(
        tx: Float = 0f,
        ty: Float = 0f,
        scale: Float = 1f,
        alpha: Float = 1f,
        holes: List<Rect> = emptyList(),
    ) {
        if (alpha <= 0.002f) return
        val destSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
        if (holes.isEmpty()) {
            drawIntoCanvas { canvas ->
                canvas.save()
                val pivotX = size.width / 2f
                val pivotY = size.height / 2f
                canvas.translate(tx + pivotX * (1f - scale), ty + pivotY * (1f - scale))
                canvas.scale(scale, scale)
                drawImage(
                    image = blurred,
                    dstSize = destSize,
                    alpha = alpha,
                )
                canvas.restore()
            }
            return
        }
        drawIntoCanvas { canvas: Canvas ->
            canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), layerPaint)
            canvas.save()
            val pivotX = size.width / 2f
            val pivotY = size.height / 2f
            canvas.translate(tx + pivotX * (1f - scale), ty + pivotY * (1f - scale))
            canvas.scale(scale, scale)
            drawImage(
                image = blurred,
                dstSize = destSize,
                alpha = alpha,
            )
            holes.forEach { hole ->
                canvas.drawRect(hole, maskPaint)
            }
            canvas.restore()
            canvas.restore()
        }
    }

    fun DrawScope.drawPiece(
        piece: ImageBitmap,
        boundsInRoot: Rect,
        tx: Float = 0f,
        ty: Float = 0f,
        scale: Float = 1f,
        alpha: Float = 1f,
    ) {
        if (alpha <= 0.002f || boundsInRoot.isEmpty) return
        drawIntoCanvas { canvas ->
            canvas.save()
            val pivotX = size.width / 2f
            val pivotY = size.height / 2f
            canvas.translate(tx + pivotX * (1f - scale), ty + pivotY * (1f - scale))
            canvas.scale(scale, scale)
            drawImage(
                image = piece,
                dstOffset = IntOffset(boundsInRoot.left.roundToInt(), boundsInRoot.top.roundToInt()),
                dstSize = IntSize(
                    boundsInRoot.width.roundToInt().coerceAtLeast(1),
                    boundsInRoot.height.roundToInt().coerceAtLeast(1),
                ),
                alpha = alpha,
            )
            canvas.restore()
        }
    }
}

internal fun android.graphics.Bitmap.toComposeBitmap(): ImageBitmap = this.asImageBitmap()
