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

package com.darkxvenom.itune.ui.player.flagship

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val FadeDurationMs = 1_400
private const val MinToneDelta = 0.035f
private const val PublishIntervalMs = 33L
private const val SampleGridPx = 32

internal const val ToneSeamLeft = 0
internal const val ToneSeamRight = 1
internal const val ToneDeep = 2
internal const val ToneAccent = 3
internal const val ToneGlare = 4
internal const val GridSide = 4
internal const val ToneGrid = 5
private const val ToneCount = ToneGrid + GridSide * GridSide

private const val GlareLumaThreshold = 194
private const val GlareStartShare = 0.35f
private const val GlareEndShare = 0.75f

private val DefaultFlagshipTone = Color(0xFF23222A)

@Stable
class FlagshipAmbientColors internal constructor(
    private val scope: CoroutineScope,
) {
    private var shownTones by mutableStateOf(
        List(ToneCount) { if (it == ToneGlare) Color.Black else DefaultFlagshipTone },
    )
    private var targetTones: List<Color>? = null
    private var pictureTones: List<Color>? = null
    private var fadeJob: Job? = null

    var isLive by mutableStateOf(false)
        private set

    fun tone(index: Int): Color = shownTones[index]

    fun gridInto(out: FloatArray) {
        for (cell in 0 until GridSide * GridSide) {
            val c = shownTones[ToneGrid + cell]
            out[cell * 4] = c.red
            out[cell * 4 + 1] = c.green
            out[cell * 4 + 2] = c.blue
            out[cell * 4 + 3] = 1f
        }
    }

    fun glare(): Float = shownTones[ToneGlare].red

    fun seam(): Color {
        val left = shownTones[ToneSeamLeft]
        val right = shownTones[ToneSeamRight]
        return Color(
            red = (left.red + right.red) * 0.5f,
            green = (left.green + right.green) * 0.5f,
            blue = (left.blue + right.blue) * 0.5f,
        )
    }

    internal fun picture(next: List<Color>) {
        pictureTones = next
        if (!isLive) applyTones(next)
    }

    internal fun live(next: List<Color>) {
        isLive = true
        applyTones(next)
    }

    internal fun forgetLive() {
        isLive = false
        pictureTones = null
    }

    internal fun endLive() {
        if (!isLive) return
        isLive = false
        pictureTones?.let(::applyTones)
    }

    internal fun applyTones(next: List<Color>) {
        if (next.size < ToneCount) return
        val last = targetTones
        if (last != null && last.indices.all { channelDistance(last[it], next[it]) < MinToneDelta }) return
        targetTones = next
        val from = shownTones
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val start = withFrameMillis { it }
            var lastPublish = start
            while (true) {
                val now = withFrameMillis { it }
                val progress = ((now - start).toFloat() / FadeDurationMs).coerceIn(0f, 1f)
                if (progress >= 1f) break
                if (now - lastPublish >= PublishIntervalMs) {
                    lastPublish = now
                    val eased = FastOutSlowInEasing.transform(progress)
                    shownTones = List(ToneCount) { lerp(from[it], next[it], eased) }
                }
            }
            shownTones = next
        }
    }

    private fun channelDistance(a: Color, b: Color): Float =
        maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
}

@Composable
fun rememberFlagshipAmbientColors(): FlagshipAmbientColors {
    val scope = rememberCoroutineScope()
    return remember(scope) { FlagshipAmbientColors(scope) }
}

@Composable
fun FollowArtworkAmbient(colors: FlagshipAmbientColors, url: String?) {
    val context = LocalContext.current
    LaunchedEffect(colors, url) {
        colors.forgetLive()
        if (url.isNullOrBlank()) return@LaunchedEffect
        val tones = loadPictureTones(context, url) ?: return@LaunchedEffect
        colors.picture(tones)
    }
}

internal suspend fun extractLiveVideoTones(frame: ImageBitmap): List<Color>? = withContext(Dispatchers.Default) {
    val w = frame.width
    val h = frame.height
    if (w <= 1 || h <= 1) return@withContext null
    val pixels = IntArray(w * h)
    frame.readPixels(pixels, startX = 0, startY = 0, width = w, height = h)
    computeAmbientTones(pixels, w, h)
}

private val ambientToneCache = LruCache<String, List<Color>>(48)

internal suspend fun loadPictureTones(context: Context, url: String): List<Color>? {
    ambientToneCache.get(url)?.let { return it }
    val bitmap: Bitmap = withContext(Dispatchers.IO) {
        runCatching {
            val req = ImageRequest.Builder(context)
                .data(url)
                .size(Size(SampleGridPx, SampleGridPx))
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
            val result = context.imageLoader.execute(req) as? SuccessResult ?: return@withContext null
            result.drawable.toBitmap(
                width = result.drawable.intrinsicWidth.coerceIn(8, SampleGridPx),
                height = result.drawable.intrinsicHeight.coerceIn(8, SampleGridPx),
                config = Bitmap.Config.ARGB_8888,
            )
        }.getOrNull()
    } ?: return null

    return withContext(Dispatchers.Default) {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 1 || h <= 1) return@withContext null
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        computeAmbientTones(pixels, w, h)
    }?.also { ambientToneCache.put(url, it) }
}

internal fun computeAmbientTones(pixels: IntArray, width: Int, height: Int): List<Color> {
    val left = 0
    val right = width
    val top = 0
    val bottom = height
    val span = bottom - top
    val midX = width / 2
    val seamTop = (span * 0.6f).toInt().coerceIn(0, bottom - 1)
    val accentBottom = (span * 0.4f).toInt().coerceIn(1, bottom)
    val step = if (width * height > 4_000) 3 else 1

    fun average(x0: Int, x1: Int, y0: Int, y1: Int): Color {
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        var y = y0
        while (y < y1) {
            val row = y * width
            var x = x0
            while (x < x1) {
                val c = pixels[row + x]
                r += (c shr 16) and 0xFF
                g += (c shr 8) and 0xFF
                b += c and 0xFF
                n++
                x += step
            }
            y += step
        }
        if (n == 0) return DefaultFlagshipTone
        return Color(red = (r / n).toInt(), green = (g / n).toInt(), blue = (b / n).toInt())
    }

    fun glare(x0: Int, x1: Int, y0: Int, y1: Int): Color {
        var bright = 0
        var n = 0
        var y = y0
        while (y < y1) {
            val row = y * width
            var x = x0
            while (x < x1) {
                val c = pixels[row + x]
                val luma = (54 * ((c shr 16) and 0xFF) + 183 * ((c shr 8) and 0xFF) + 19 * (c and 0xFF)) shr 8
                if (luma >= GlareLumaThreshold) bright++
                n++
                x += step
            }
            y += step
        }
        if (n == 0) return Color.Black
        val level = ((bright.toFloat() / n - GlareStartShare) / (GlareEndShare - GlareStartShare)).coerceIn(0f, 1f)
        return Color(level, level, level)
    }

    val grid = List(GridSide * GridSide) { cell ->
        val col = cell % GridSide
        val row = cell / GridSide
        val x0 = left + (right - left) * col / GridSide
        val x1 = left + (right - left) * (col + 1) / GridSide
        val y0 = top + span * row / GridSide
        val y1 = top + span * (row + 1) / GridSide
        vividTone(average(x0, maxOf(x1, x0 + 1), y0, maxOf(y1, y0 + 1)))
    }

    return listOf(
        calmTone(average(left, midX.coerceAtLeast(1), seamTop, bottom), minLight = 0.14f, maxLight = 0.44f, saturation = 1.05f),
        calmTone(average(midX, right.coerceAtLeast(midX + 1), seamTop, bottom), minLight = 0.14f, maxLight = 0.44f, saturation = 1.05f),
        calmTone(average(left, right, top, bottom), minLight = 0.08f, maxLight = 0.26f, saturation = 0.9f),
        calmTone(average(left, right, top, accentBottom), minLight = 0.16f, maxLight = 0.42f, saturation = 1.25f),
        glare(left, right, seamTop, bottom),
    ) + grid
}

private fun vividTone(color: Color): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    val colourful = ((hsl[1] - 0.06f) / 0.2f).coerceIn(0f, 1f)
    hsl[1] = (hsl[1] * (1f + 0.45f * colourful) + 0.08f * colourful).coerceAtMost(0.9f)
    hsl[2] = 0.1f + 0.42f * hsl[2]
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun calmTone(color: Color, minLight: Float, maxLight: Float, saturation: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[1] = (hsl[1] * saturation).coerceAtMost(0.62f)
    hsl[2] = hsl[2].coerceIn(minLight, maxLight)
    return Color(ColorUtils.HSLToColor(hsl))
}
