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

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.darkxvenom.itune.ui.player.flagship.FlagshipBlurCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class LiftedPart { COVER, MIDDLE, BAR, NONE }

@Stable
class StudioCapture {
    var layer: GraphicsLayer? = null
    var still: ImageBitmap? by mutableStateOf(null)
    var crisp: ImageBitmap? by mutableStateOf(null)
    var camera: StudioCamera? by mutableStateOf(null)
    var widthPx: Int by mutableIntStateOf(0)
    var heightPx: Int by mutableIntStateOf(0)

    suspend fun take() {
        val src = layer ?: return
        val w = src.size.width
        val h = src.size.height
        if (w <= 0 || h <= 0) return
        widthPx = w
        heightPx = h
        val bmp = runCatching { src.toImageBitmap() }.getOrNull() ?: return
        crisp = bmp
        val blurred = withContext(Dispatchers.Default) {
            runCatching { fastBoxBlur(bmp.asAndroidBitmap(), radius = 14) }.getOrNull()?.toComposeBitmap()
        } ?: bmp
        still = blurred
        camera = StudioCamera(blurred = blurred, crisp = bmp)
    }

    fun clear() {
        still = null
        crisp = null
        camera = null
    }
}

@Stable
class StudioPieces {
    var liftedPart by mutableStateOf(LiftedPart.NONE)
    val bitmaps = mutableStateMapOf<String, ImageBitmap>()
    val bounds = mutableStateMapOf<String, Rect>()
    val hidden = mutableStateMapOf<String, Boolean>()

    fun recordBounds(key: String, rect: Rect) {
        bounds[key] = rect
    }

    fun clear() {
        bitmaps.clear()
        bounds.clear()
        hidden.clear()
        liftedPart = LiftedPart.NONE
    }

    companion object {
        const val SIDE = "side"
        const val CHEVRON = "chevron"
        const val SEEK_BAR = "seek_bar"
        const val END_TIME = "end_time"
        const val TRANSPORT = "transport"
        const val CARD_STACK = "card_stack"
        const val VOLUME_BAR = "volume_bar"
    }
}

@Composable
fun Modifier.studioCaptureSource(capture: StudioCapture): Modifier {
    val layer = rememberGraphicsLayer()
    capture.layer = layer
    return this.drawWithContent {
        layer.record {
            this@drawWithContent.drawContent()
        }
        drawLayer(layer)
    }
}

fun Modifier.studioPiece(
    pieces: StudioPieces,
    key: String,
    anchors: StudioAnchors? = null,
    onPlaced: ((Rect) -> Unit)? = null,
): Modifier = this
    .onGloballyPositioned { coords ->
        val root = anchors?.root
        val rect = if (root != null && root.isAttached && coords.isAttached) {
            root.localBoundingBoxOf(coords, clipBounds = false)
        } else {
            coords.boundsInRoot()
        }
        pieces.recordBounds(key, rect)
        onPlaced?.invoke(rect)
    }

fun Modifier.studioCameraEffect(
    blurDp: Float,
    darkenAlpha: Float = 0f,
    dimBehindSheet: Float = 0f,
): Modifier = this.graphicsLayer {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.5f) {
        val px = (blurDp.dp.toPx()).coerceIn(1f, 60f)
        renderEffect = FlagshipBlurCache.get(px)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        renderEffect = null
    }
}

@Composable
fun StudioSoftBackdrop(
    capture: StudioCapture,
    alpha: Float,
    dimAlpha: Float = 0.28f,
    modifier: Modifier = Modifier,
) {
    if (alpha <= 0.002f) return
    val cam = capture.camera ?: return
    Canvas(modifier = modifier.fillMaxSize()) {
        with(cam) {
            drawStill(alpha = alpha)
        }
        drawRect(color = Color.Black.copy(alpha = dimAlpha * alpha))
    }
}

/** Fast scaled software blur used cleanly across all API levels for still editor frames. */
private fun fastBoxBlur(source: android.graphics.Bitmap, radius: Int): android.graphics.Bitmap {
    val sw = (source.width / 4).coerceAtLeast(16)
    val sh = (source.height / 4).coerceAtLeast(16)
    val scaled = android.graphics.Bitmap.createScaledBitmap(source, sw, sh, true)
    val w = scaled.width
    val h = scaled.height
    val pix = IntArray(w * h)
    scaled.getPixels(pix, 0, w, 0, 0, w, h)

    val r = radius.coerceIn(1, 16)
    val wm = w - 1
    val hm = h - 1
    val div = r + r + 1
    val rSum = IntArray(w * h)
    val gSum = IntArray(w * h)
    val bSum = IntArray(w * h)
    val vmin = IntArray(maxOf(w, h))

    var yi = 0
    for (y in 0 until h) {
        var rs = 0
        var gs = 0
        var bs = 0
        val rowOffset = y * w
        for (i in -r..r) {
            val p = pix[rowOffset + i.coerceIn(0, wm)]
            rs += (p ushr 16) and 0xFF
            gs += (p ushr 8) and 0xFF
            bs += p and 0xFF
        }
        for (x in 0 until w) {
            rSum[yi] = rs / div
            gSum[yi] = gs / div
            bSum[yi] = bs / div
            val next = pix[rowOffset + (x + r + 1).coerceAtMost(wm)]
            val prev = pix[rowOffset + (x - r).coerceAtLeast(0)]
            rs += ((next ushr 16) and 0xFF) - ((prev ushr 16) and 0xFF)
            gs += ((next ushr 8) and 0xFF) - ((prev ushr 8) and 0xFF)
            bs += (next and 0xFF) - (prev and 0xFF)
            yi++
        }
    }

    for (x in 0 until w) {
        var rs = 0
        var gs = 0
        var bs = 0
        for (i in -r..r) {
            val idx = i.coerceIn(0, hm) * w + x
            rs += rSum[idx]
            gs += gSum[idx]
            bs += bSum[idx]
        }
        for (y in 0 until h) {
            val idx = y * w + x
            val a = pix[idx] and 0xFF000000.toInt()
            pix[idx] = a or ((rs / div).coerceIn(0, 255) shl 16) or ((gs / div).coerceIn(0, 255) shl 8) or (bs / div).coerceIn(0, 255)
            val nextIdx = (y + r + 1).coerceAtMost(hm) * w + x
            val prevIdx = (y - r).coerceAtLeast(0) * w + x
            rs += rSum[nextIdx] - rSum[prevIdx]
            gs += gSum[nextIdx] - gSum[prevIdx]
            bs += bSum[nextIdx] - bSum[prevIdx]
        }
    }
    val out = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    out.setPixels(pix, 0, w, 0, 0, w, h)
    if (scaled !== source) scaled.recycle()
    return out
}
