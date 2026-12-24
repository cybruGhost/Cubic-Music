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

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Quantized RenderEffect blur cache shared across Flagship surfaces so animated blur radii
 * never allocate per-frame RenderEffect instances.
 */
internal object FlagshipBlurCache {
    private val composeCache = ConcurrentHashMap<Int, RenderEffect>()
    private val androidCache = ConcurrentHashMap<Int, Any>()

    fun get(
        radius: Float,
        tileMode: TileMode = TileMode.Decal,
        allowLargeRadius: Boolean = false,
    ): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || radius <= 0.5f) return null
        val capped = if (Build.VERSION.SDK_INT <= 34 && !allowLargeRadius) radius.coerceAtMost(54f) else radius
        val quant = when {
            capped <= 16f -> 0.5f
            capped <= 32f -> 1.0f
            capped <= 64f -> 2.0f
            else -> 4.0f
        }
        val step = (capped / quant).roundToInt().coerceAtLeast(1)
        val key = (step * 100) + (quant * 10).toInt() + tileModeKey(tileMode)
        return composeCache.getOrPut(key) {
            val r = step * quant
            BlurEffect(r, r, tileMode)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    fun getPlatformBlur(
        radius: Float,
        tileMode: Shader.TileMode = Shader.TileMode.CLAMP,
        allowLargeRadius: Boolean = false,
    ): android.graphics.RenderEffect? {
        if (radius <= 0.5f) return null
        val capped = if (Build.VERSION.SDK_INT <= 34 && !allowLargeRadius) radius.coerceAtMost(54f) else radius
        val quant = when {
            capped <= 16f -> 0.5f
            capped <= 32f -> 1.0f
            capped <= 64f -> 2.0f
            else -> 4.0f
        }
        val step = (capped / quant).roundToInt().coerceAtLeast(1)
        val key = (step * 100) + (quant * 10).toInt() + tileMode.ordinal + 10_000
        return androidCache.getOrPut(key) {
            val r = step * quant
            android.graphics.RenderEffect.createBlurEffect(r, r, tileMode)
        } as android.graphics.RenderEffect
    }

    private fun tileModeKey(mode: TileMode): Int = when (mode) {
        TileMode.Clamp -> 1
        TileMode.Repeated -> 2
        TileMode.Mirror -> 3
        TileMode.Decal -> 4
        else -> 5
    }
}

/**
 * Shared recorded backdrop layer state for Flagship progressive frost & blurred glass overlays.
 */
@Stable
internal class FlagshipGlassState(
    val backdropLayer: GraphicsLayer,
) {
    var surfaceSize: Size = Size.Zero
        internal set
}

@Composable
internal fun rememberFlagshipGlassState(): FlagshipGlassState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { FlagshipGlassState(layer) }
}

/**
 * Records everything drawn inside the backdrop container into [state.backdropLayer] while also
 * drawing it normally on screen so overlays above (progressive frost, floating cards, menus)
 * can sample and blur the live rendered pixels behind them without duplicate composition.
 */
internal fun Modifier.flagshipGlassBackdropCapture(
    state: FlagshipGlassState,
): Modifier = this.drawWithContent {
    state.surfaceSize = size
    state.backdropLayer.record {
        this@drawWithContent.drawContent()
    }
    drawLayer(state.backdropLayer)
}

private const val VerticalAlphaRampAgsl = """
uniform shader content;
uniform float topY;
uniform float bottomY;
uniform float bandStart;
uniform float bandEnd;

half4 main(float2 fragCoord) {
    float span = max(bottomY - topY, 1.0);
    float t = clamp((fragCoord.y - topY) / span, 0.0, 1.0);
    float band = clamp((t - bandStart) / max(bandEnd - bandStart, 0.001), 0.0, 1.0);
    float alpha = band * band * (3.0 - 2.0 * band);
    half4 color = content.eval(fragCoord);
    return color * half(alpha);
}
"""

private data class FrostBandSpec(
    val radiusFraction: Float,
    val bandStart: Float,
    val bandEnd: Float,
)

private val ProgressiveFrostBands = listOf(
    FrostBandSpec(radiusFraction = 0.25f, bandStart = 0.00f, bandEnd = 0.15f),
    FrostBandSpec(radiusFraction = 0.58f, bandStart = 0.06f, bandEnd = 0.26f),
    FrostBandSpec(radiusFraction = 1.00f, bandStart = 0.14f, bandEnd = 0.38f),
)

/**
 * Draws progressive variable-radius vertical blur of [state.backdropLayer] starting at [topFraction]
 * and reaching full [maxBlurRadius] by [bottomFraction].
 *
 * - API 33+: 3-band AGSL variable blur chain using clamped platform RenderEffects with smoothstep ramps
 *   (zero black edge bleeding and zero hard blur steps).
 * - API 31-32: Smooth 9-step smoothstep vertical mask over clamped [maxBlurRadius] RenderEffect.
 * - API 21-30: Caller layers bitmap blur / veil seamlessly with zero seam artifact.
 */
@Composable
internal fun FlagshipProgressiveBlurBands(
    state: FlagshipGlassState,
    topFraction: Float,
    bottomFraction: Float,
    maxBlurRadius: Dp,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val maxRadiusPx = with(density) { maxBlurRadius.toPx() }
    val bandLayer0 = rememberGraphicsLayer()
    val bandLayer1 = rememberGraphicsLayer()
    val bandLayer2 = rememberGraphicsLayer()
    val bandLayers = remember(bandLayer0, bandLayer1, bandLayer2) {
        listOf(bandLayer0, bandLayer1, bandLayer2)
    }
    val bandShaders = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            createRampShaders(ProgressiveFrostBands.size)
        } else {
            null
        }
    }

    Spacer(
        modifier = modifier.drawWithCache {
            val totalHeight = size.height
            val topY = totalHeight * topFraction
            val bottomY = totalHeight * bottomFraction
            val flatMaskStops = buildSmoothstepStops(topFraction, bottomFraction, steps = 9)
            val flatBrush = Brush.verticalGradient(colorStops = flatMaskStops)
            val cachedBandEffects = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && bandShaders != null && totalHeight > 1f && maxRadiusPx > 0.5f) {
                ProgressiveFrostBands.mapIndexed { idx, spec ->
                    buildProgressiveBandEffect(
                        shaderObj = bandShaders[idx],
                        radius = maxRadiusPx * spec.radiusFraction,
                        topY = topY,
                        bottomY = bottomY,
                        bandStart = spec.bandStart,
                        bandEnd = spec.bandEnd,
                    )
                }
            } else {
                emptyList()
            }
            val cachedSimpleBlur = if (Build.VERSION.SDK_INT in Build.VERSION_CODES.S until Build.VERSION_CODES.TIRAMISU && maxRadiusPx > 0.5f) {
                FlagshipBlurCache.get(maxRadiusPx, TileMode.Clamp, allowLargeRadius = true)
            } else {
                null
            }
            onDrawBehind {
                val a = alpha().coerceIn(0f, 1f)
                if (a <= 0.004f || totalHeight <= 1f || maxRadiusPx <= 0.5f) return@onDrawBehind

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && cachedBandEffects.isNotEmpty()) {
                    cachedBandEffects.forEachIndexed { idx, effect ->
                        val layer = bandLayers[idx]
                        layer.alpha = a
                        layer.renderEffect = effect
                        layer.record {
                            drawLayer(state.backdropLayer)
                        }
                        drawLayer(layer)
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && cachedSimpleBlur != null) {
                    bandLayer0.alpha = a
                    bandLayer0.renderEffect = cachedSimpleBlur
                    bandLayer0.record {
                        drawLayer(state.backdropLayer)
                    }
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint())
                        drawLayer(bandLayer0)
                        drawRect(brush = flatBrush, blendMode = BlendMode.DstIn)
                        canvas.restore()
                    }
                }
            }
        },
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createRampShaders(count: Int): List<Any?> = List(count) {
    runCatching { RuntimeShader(VerticalAlphaRampAgsl) }.getOrNull()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildProgressiveBandEffect(
    shaderObj: Any?,
    radius: Float,
    topY: Float,
    bottomY: Float,
    bandStart: Float,
    bandEnd: Float,
): RenderEffect? {
    val shader = shaderObj as? RuntimeShader ?: return null
    val blur = FlagshipBlurCache.getPlatformBlur(radius, Shader.TileMode.CLAMP, allowLargeRadius = true)
        ?: return null
    shader.setFloatUniform("topY", topY)
    shader.setFloatUniform("bottomY", bottomY)
    shader.setFloatUniform("bandStart", bandStart)
    shader.setFloatUniform("bandEnd", bandEnd)
    val maskEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
    return android.graphics.RenderEffect.createChainEffect(maskEffect, blur).asComposeRenderEffect()
}

private fun buildSmoothstepStops(
    topFraction: Float,
    bottomFraction: Float,
    steps: Int,
): Array<Pair<Float, Color>> {
    val safeSpan = ((bottomFraction - topFraction) * 0.38f).coerceAtLeast(0.01f)
    return Array(steps + 2) { idx ->
        when (idx) {
            0 -> 0f to Color.Transparent
            steps + 1 -> 1f to Color.Black
            else -> {
                val frac = (idx - 1).toFloat() / (steps - 1).coerceAtLeast(1)
                val pos = (topFraction + safeSpan * frac).coerceIn(0f, 1f)
                val smooth = frac * frac * (3f - 2f * frac)
                pos to Color.Black.copy(alpha = smooth)
            }
        }
    }
}

private const val GrainTileSizePx = 64

private val sharedGrainBitmap: Bitmap by lazy {
    val bmp = Bitmap.createBitmap(GrainTileSizePx, GrainTileSizePx, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(GrainTileSizePx * GrainTileSizePx)
    var seed = 0x517CC1B7
    for (i in pixels.indices) {
        seed = seed * 1664525 + 1013904223
        val v = ((seed ushr 24) and 0xFF)
        val alpha = 10 // subtle fine organic grain at ~4% alpha
        pixels[i] = AndroidColor.argb(alpha, v, v, v)
    }
    bmp.setPixels(pixels, 0, GrainTileSizePx, 0, 0, GrainTileSizePx, GrainTileSizePx)
    bmp
}

internal fun Modifier.flagshipFrostedChromeGlass(
    shape: Shape = RoundedCornerShape(20.dp),
    tintColor: Color = Color(0xFF131313),
    tintAlpha: Float = 0.78f,
    outlineAlpha: Float = 0.05f,
    outlineWidthPx: Float = 2f,
    grainAlpha: Float = 0.45f,
): Modifier = this.drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val grainPaint = Paint().apply {
        shader = BitmapShader(sharedGrainBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        alpha = (grainAlpha * 255f).roundToInt().coerceIn(0, 255)
    }
    onDrawBehind {
        drawOutline(
            outline = outline,
            color = tintColor.copy(alpha = tintAlpha.coerceIn(0f, 1f)),
        )
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.save()
            val clipPath = android.graphics.Path()
            when (outline) {
                is androidx.compose.ui.graphics.Outline.Rounded -> {
                    val rr = outline.roundRect
                    clipPath.addRoundRect(
                        rr.left, rr.top, rr.right, rr.bottom,
                        floatArrayOf(
                            rr.topLeftCornerRadius.x, rr.topLeftCornerRadius.y,
                            rr.topRightCornerRadius.x, rr.topRightCornerRadius.y,
                            rr.bottomRightCornerRadius.x, rr.bottomRightCornerRadius.y,
                            rr.bottomLeftCornerRadius.x, rr.bottomLeftCornerRadius.y,
                        ),
                        android.graphics.Path.Direction.CW,
                    )
                }
                is androidx.compose.ui.graphics.Outline.Rectangle -> {
                    clipPath.addRect(outline.rect.left, outline.rect.top, outline.rect.right, outline.rect.bottom, android.graphics.Path.Direction.CW)
                }
                else -> {}
            }
            if (!clipPath.isEmpty) {
                canvas.nativeCanvas.clipPath(clipPath)
            }
            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, grainPaint)
            canvas.nativeCanvas.restore()
        }
        if (outlineAlpha > 0.002f) {
            drawOutline(
                outline = outline,
                color = Color.White.copy(alpha = outlineAlpha),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = outlineWidthPx),
            )
        }
    }
}

/**
 * Draws [content] blurred with [blurRadius] if supported by API >= 31, preserving clean fallback below API 31.
 */
internal fun Modifier.flagshipRenderBlur(
    radius: Dp,
    tileMode: TileMode = TileMode.Decal,
    enabled: Boolean = true,
): Modifier = if (!enabled || radius <= 0.dp || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
    this
} else {
    this.graphicsLayer {
        val px = radius.toPx()
        renderEffect = FlagshipBlurCache.get(px, tileMode)
    }
}

/**
 * Feather bottom/side edges of an offscreen composited cover image using 16-step quintic DST_OUT fade
 * matching smooth apple-grade cover-into-reflection transitions with zero dark band.
 */
internal fun Modifier.flagshipCoverMorphFade(
    bottomShare: () -> Float,
    sideShare: () -> Float = { 0f },
    cornerRadius: () -> Dp = { 0.dp },
): Modifier = this
    .graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    }
    .drawWithContent {
        drawContent()
        val b = bottomShare().coerceIn(0f, 0.9f)
        if (b > 0.001f) {
            val fadeTop = (1f - b).coerceIn(0f, 0.99f)
            val stops = buildQuinticDstOutStops(startFraction = fadeTop, endFraction = 1f, steps = 16)
            drawRect(
                brush = Brush.verticalGradient(colorStops = stops),
                blendMode = BlendMode.DstOut,
            )
        }
        val s = sideShare().coerceIn(0f, 0.45f)
        if (s > 0.001f) {
            val leftStops = buildQuinticDstOutStops(startFraction = s, endFraction = 0f, steps = 10)
            drawRect(
                brush = Brush.horizontalGradient(colorStops = leftStops),
                blendMode = BlendMode.DstOut,
            )
            val rightStops = buildQuinticDstOutStops(startFraction = 1f - s, endFraction = 1f, steps = 10)
            drawRect(
                brush = Brush.horizontalGradient(colorStops = rightStops),
                blendMode = BlendMode.DstOut,
            )
        }
    }

private fun buildQuinticDstOutStops(
    startFraction: Float,
    endFraction: Float,
    steps: Int,
): Array<Pair<Float, Color>> {
    // When startFraction < endFraction: 0% erased at startFraction -> 100% erased (Black) at endFraction
    // When startFraction > endFraction: 100% erased at endFraction (0f) -> 0% erased at startFraction
    val list = ArrayList<Pair<Float, Color>>(steps + 2)
    if (startFraction <= endFraction) {
        if (startFraction > 0f) list.add(0f to Color.Transparent)
        val span = (endFraction - startFraction).coerceAtLeast(0.001f)
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val quintic = t * t * t * (t * (t * 6f - 15f) + 10f)
            val pos = (startFraction + span * t).coerceIn(0f, 1f)
            list.add(pos to Color.Black.copy(alpha = quintic))
        }
        if (endFraction < 1f) list.add(1f to Color.Black)
    } else {
        // Left side erase: 100% erased at 0f -> 0% erased at startFraction
        val span = (startFraction - endFraction).coerceAtLeast(0.001f)
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val inv = 1f - t
            val quintic = inv * inv * inv * (inv * (inv * 6f - 15f) + 10f)
            val pos = (endFraction + span * t).coerceIn(0f, 1f)
            list.add(pos to Color.Black.copy(alpha = quintic))
        }
        list.add(1f to Color.Transparent)
    }
    return list.toTypedArray()
}

/**
 * Simple horizontal trailing fade on text lines (last [fadeFraction] smoothly dissolves to transparent).
 */
internal fun Modifier.flagshipTrailingFade(
    fadeFraction: Float = 0.14f,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val f = fadeFraction.coerceIn(0.01f, 0.5f)
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Black,
                (1f - f) to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/**
 * Vertical top/bottom edge fade for scrollable Flagship Lyrics and Queue lists.
 */
internal fun Modifier.flagshipVerticalListFade(
    topFadeFraction: Float = 0.10f,
    bottomFadeStart: Float = 0.62f,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                topFadeFraction.coerceIn(0.01f, 0.35f) to Color.Black,
                bottomFadeStart.coerceIn(0.4f, 0.95f) to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

internal fun drawRoundedRectWithOutline(
    scope: DrawScope,
    rect: Rect,
    cornerRadiusPx: Float,
    fillColor: Color,
    outlineColor: Color,
    outlineWidthPx: Float,
) = with(scope) {
    val cr = CornerRadius(cornerRadiusPx, cornerRadiusPx)
    drawRoundRect(color = fillColor, topLeft = rect.topLeft, size = rect.size, cornerRadius = cr)
    drawRoundRect(
        color = outlineColor,
        topLeft = rect.topLeft,
        size = rect.size,
        cornerRadius = cr,
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = outlineWidthPx),
    )
}
