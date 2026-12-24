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
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.LruCache
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size
import com.darkxvenom.itune.data.library.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private const val LoopSeconds = 100f
private const val BackdropDownscale = 4
private const val StepsPerSecond = 30f
private const val ClockTickMs = 30L

@Composable
internal fun rememberFlagshipAmbientClock(running: Boolean): () -> Float {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var lastNs = 0L
        while (isActive) {
            withInfiniteAnimationFrameNanos { nanos ->
                if (lastNs != 0L) {
                    val dt = ((nanos - lastNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    time.floatValue = (time.floatValue + dt) % LoopSeconds
                }
                lastNs = nanos
            }
            delay(ClockTickMs)
        }
    }
    return { time.floatValue }
}

private const val AmbientMeshShaderSource = """
uniform float2 resolution;
uniform float time;
uniform float4 grid[16];

const float TAU = 6.2831853;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / resolution;
    float t = time * TAU / 100.0;

    float2 c = uv - 0.5;
    c.x *= resolution.x / max(resolution.y, 1.0);
    float a = 0.32 * sin(t) + 0.12 * sin(t * 3.0 + 1.1);
    float s = 1.0 + 0.07 * sin(t * 2.0 + 0.6);
    c = float2(c.x * cos(a) - c.y * sin(a), c.x * sin(a) + c.y * cos(a)) / s;

    c += 0.06 * float2(sin(c.y * 4.5 + t * 2.0), cos(c.x * 4.0 - t * 3.0));
    c += 0.035 * float2(sin((c.x + c.y) * 7.0 - t * 4.0), cos((c.x - c.y) * 6.0 + t * 5.0));

    float2 g = (c + 0.5) * 4.0 - 0.5;
    float3 col = float3(0.0);
    float sum = 0.0001;
    for (int i = 0; i < 16; i++) {
        float fi = float(i);
        float row = floor(fi / 4.0);
        float2 d = g - float2(fi - row * 4.0, row);
        float w = exp(-dot(d, d) * 1.25);
        col += grid[i].rgb * w;
        sum += w;
    }
    col /= sum;

    col *= 1.0 - 0.18 * smoothstep(0.58, 1.0, uv.y);
    float grain = fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453);
    col += (grain - 0.5) / 255.0;
    return half4(half3(col), 1.0);
}
"""

private val sharedAmbientShader: RuntimeShader? by lazy {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { RuntimeShader(AmbientMeshShaderSource) }.getOrNull()
    } else null
}

@Composable
internal fun FlagshipSheetBackdrop(
    backdropMode: String,
    url: String?,
    colors: FlagshipAmbientColors,
    time: () -> Float,
    modifier: Modifier = Modifier,
) {
    when (backdropMode) {
        SettingsStore.FLAGSHIP_BACKDROP_BLACK -> {
            Spacer(modifier = modifier.fillMaxSize().background(Color.Black))
        }
        SettingsStore.FLAGSHIP_BACKDROP_GRADIENT -> {
            FlagshipCoverGradientBackdrop(url = url, fallbackColors = colors, modifier = modifier)
        }
        else -> {
            FlagshipAmbientBackdrop(colors = colors, time = time, modifier = modifier)
        }
    }
}

@Composable
internal fun FlagshipAmbientBackdrop(
    colors: FlagshipAmbientColors,
    time: () -> Float,
    modifier: Modifier = Modifier,
) {
    val currentTime by rememberUpdatedState(time)
    val step by remember { derivedStateOf { floor(currentTime() * StepsPerSecond) } }
    val shader = sharedAmbientShader
    Spacer(
        modifier = modifier
            .downscaledBackdropLayer()
            .then(
                if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Modifier.drawWithCache {
                        val brush = ShaderBrush(shader)
                        val grid = FloatArray(GridSide * GridSide * 4)
                        onDrawBehind {
                            colors.gridInto(grid)
                            applyAmbientShaderUniforms(shader, size.width, size.height, step / StepsPerSecond, grid)
                            drawRect(brush)
                        }
                    }
                } else {
                    Modifier.drawWithCache {
                        val deep = colors.tone(ToneDeep)
                        val radius = size.maxDimension * 0.58f
                        val blobs = listOf(
                            colors.tone(ToneSeamLeft),
                            colors.tone(ToneSeamRight),
                            colors.tone(ToneAccent),
                        ).map { tone ->
                            Brush.radialGradient(
                                colors = listOf(tone, tone.copy(alpha = 0f)),
                                center = Offset.Zero,
                                radius = radius,
                            )
                        }
                        onDrawBehind {
                            drawRect(deep)
                            val t = step / StepsPerSecond * (2f * PI.toFloat() / LoopSeconds)
                            blobs.forEachIndexed { i, brush ->
                                val cx = size.width * (0.25f + 0.5f * (i % 2) + 0.14f * sin(t * (i + 1) + i * 1.7f))
                                val cy = size.height * (0.45f + 0.18f * i / 2f + 0.08f * cos(t * (i + 2) + i))
                                translate(cx, cy) {
                                    drawCircle(brush, radius = radius, center = Offset.Zero)
                                }
                            }
                        }
                    }
                },
            ),
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun applyAmbientShaderUniforms(
    shader: RuntimeShader,
    width: Float,
    height: Float,
    timeSec: Float,
    grid: FloatArray,
) {
    shader.setFloatUniform("resolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
    shader.setFloatUniform("time", timeSec)
    shader.setFloatUniform("grid", grid)
}

internal fun Modifier.downscaledBackdropLayer(): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val small = measurable.measure(
        Constraints.fixed(
            ((width + BackdropDownscale - 1) / BackdropDownscale).coerceAtLeast(1),
            ((height + BackdropDownscale - 1) / BackdropDownscale).coerceAtLeast(1),
        ),
    )
    layout(width, height) {
        small.placeWithLayer(0, 0) {
            scaleX = BackdropDownscale.toFloat()
            scaleY = BackdropDownscale.toFloat()
            transformOrigin = TransformOrigin(0f, 0f)
            compositingStrategy = CompositingStrategy.Offscreen
        }
    }
}

internal const val BlurredCoverSamplePx = 96
internal const val BlurredCoverRadiusPx = 6
private val blurredCoverCache = LruCache<String, Bitmap>(28)

internal suspend fun loadBlurredCoverBitmap(
    context: Context,
    url: String,
    samplePx: Int,
    blurRadius: Int,
): Bitmap? {
    val cacheKey = "$url#$samplePx#$blurRadius"
    blurredCoverCache.get(cacheKey)?.let { return it }
    return withContext(Dispatchers.IO) {
        val result = context.imageLoader.execute(
            ImageRequest.Builder(context)
                .data(url)
                .size(Size(samplePx, samplePx))
                .allowHardware(false)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .build(),
        )
        val drawable = (result as? SuccessResult)?.drawable ?: return@withContext null
        val src = drawable.toBitmap(config = Bitmap.Config.ARGB_8888)
        val w = src.width.coerceAtLeast(1)
        val h = src.height.coerceAtLeast(1)
        val out = src.copy(Bitmap.Config.ARGB_8888, true) ?: return@withContext src
        fastBoxBlur(out, w, h, blurRadius)
        fastBoxBlur(out, w, h, blurRadius)
        out
    }?.also { blurredCoverCache.put(cacheKey, it) }
}

private fun fastBoxBlur(bitmap: Bitmap, w: Int, h: Int, radius: Int) {
    if (radius < 1 || w < 2 || h < 2) return
    val pixels = IntArray(w * h)
    val temp = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    val window = radius * 2 + 1

    for (y in 0 until h) {
        val rowOffset = y * w
        var aSum = 0; var rSum = 0; var gSum = 0; var bSum = 0
        for (i in -radius..radius) {
            val c = pixels[rowOffset + i.coerceIn(0, w - 1)]
            aSum += (c ushr 24) and 0xFF
            rSum += (c ushr 16) and 0xFF
            gSum += (c ushr 8) and 0xFF
            bSum += c and 0xFF
        }
        for (x in 0 until w) {
            temp[rowOffset + x] =
                ((aSum / window) shl 24) or ((rSum / window) shl 16) or ((gSum / window) shl 8) or (bSum / window)
            val addX = (x + radius + 1).coerceAtMost(w - 1)
            val subX = (x - radius).coerceAtLeast(0)
            val addC = pixels[rowOffset + addX]
            val subC = pixels[rowOffset + subX]
            aSum += ((addC ushr 24) and 0xFF) - ((subC ushr 24) and 0xFF)
            rSum += ((addC ushr 16) and 0xFF) - ((subC ushr 16) and 0xFF)
            gSum += ((addC ushr 8) and 0xFF) - ((subC ushr 8) and 0xFF)
            bSum += (addC and 0xFF) - (subC and 0xFF)
        }
    }

    for (x in 0 until w) {
        var aSum = 0; var rSum = 0; var gSum = 0; var bSum = 0
        for (i in -radius..radius) {
            val c = temp[i.coerceIn(0, h - 1) * w + x]
            aSum += (c ushr 24) and 0xFF
            rSum += (c ushr 16) and 0xFF
            gSum += (c ushr 8) and 0xFF
            bSum += c and 0xFF
        }
        for (y in 0 until h) {
            pixels[y * w + x] =
                ((aSum / window) shl 24) or ((rSum / window) shl 16) or ((gSum / window) shl 8) or (bSum / window)
            val addY = (y + radius + 1).coerceAtMost(h - 1)
            val subY = (y - radius).coerceAtLeast(0)
            val addC = temp[addY * w + x]
            val subC = temp[subY * w + x]
            aSum += ((addC ushr 24) and 0xFF) - ((subC ushr 24) and 0xFF)
            rSum += ((addC ushr 16) and 0xFF) - ((subC ushr 16) and 0xFF)
            gSum += ((addC ushr 8) and 0xFF) - ((subC ushr 8) and 0xFF)
            bSum += (addC and 0xFF) - (subC and 0xFF)
        }
    }

    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
}

private const val BackdropZoom = 1.6f

private const val DirectWarpShaderSource = """
uniform float2 resolution;
uniform float time;
uniform float zoom;
uniform shader image;

half4 main(float2 fragCoord) {
    float2 centre = resolution * 0.5;
    float2 p = centre + (fragCoord - centre) / zoom;
    float2 uv = p / resolution;
    float t = time * 0.5;

    float2 warpOffset = float2(
        sin(uv.y * 3.0 + t) * 0.05 + cos(uv.x * 2.0 - t * 0.6) * 0.04,
        cos(uv.x * 3.0 + t * 0.7) * 0.05 + sin(uv.y * 2.5 + t * 0.9) * 0.04
    );

    return image.eval(p + warpOffset * resolution);
}
"""

private val sharedWarpShader: Any? by lazy {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { RuntimeShader(DirectWarpShaderSource) }.getOrNull()
    } else null
}

@Composable
internal fun FlagshipCoverGradientBackdrop(
    url: String?,
    fallbackColors: FlagshipAmbientColors,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val ownTime = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(url) {
        var lastNs = 0L
        while (isActive) {
            withInfiniteAnimationFrameNanos { nanos ->
                if (lastNs != 0L) {
                    val dt = ((nanos - lastNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    ownTime.floatValue = (ownTime.floatValue + dt) % LoopSeconds
                }
                lastNs = nanos
            }
            delay(ClockTickMs)
        }
    }
    val step by remember { derivedStateOf { floor(ownTime.floatValue * StepsPerSecond) } }
    val blurred by produceState<Bitmap?>(null, url) {
        value = if (!url.isNullOrBlank()) loadBlurredCoverBitmap(context, url, samplePx = 48, blurRadius = 4) else null
    }
    val warpShader = sharedWarpShader
    if (warpShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Spacer(
            modifier = modifier
                .fillMaxSize()
                .downscaledBackdropLayer()
                .drawWithCache {
                    val bmp = blurred
                    val shaderPair = bmp?.let { buildWarpBrushAndInput(warpShader, it, size.width, size.height) }
                    onDrawBehind {
                        if (shaderPair != null) {
                            applyWarpUniforms(warpShader, shaderPair.second, size.width, size.height, step / StepsPerSecond)
                            drawRect(brush = shaderPair.first)
                        } else {
                            drawRect(fallbackColors.tone(ToneDeep))
                        }
                        drawRect(Color.Black.copy(alpha = 0.22f))
                    }
                },
        )
    } else {
        Spacer(
            modifier = modifier
                .fillMaxSize()
                .drawWithCache {
                    val deep = fallbackColors.tone(ToneDeep)
                    val accent = fallbackColors.tone(ToneAccent)
                    val bgBrush = Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.85f), deep, Color(0xFF0A0A0D)),
                    )
                    val paint = android.graphics.Paint().apply {
                        isFilterBitmap = true
                        alpha = 230
                    }
                    val dstRect = android.graphics.RectF()
                    onDrawBehind {
                        drawRect(bgBrush)
                        val bmp = blurred
                        if (bmp != null) {
                            val fit = max(size.width / bmp.width, size.height / bmp.height) * BackdropZoom
                            val dw = bmp.width * fit
                            val dh = bmp.height * fit
                            val dx = (size.width - dw) * 0.5f
                            val dy = (size.height - dh) * 0.5f
                            dstRect.set(dx, dy, dx + dw, dy + dh)
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawBitmap(bmp, null, dstRect, paint)
                            }
                        }
                        drawRect(Color.Black.copy(alpha = 0.22f))
                    }
                },
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildWarpBrushAndInput(
    shaderObj: Any,
    bitmap: Bitmap,
    width: Float,
    height: Float,
): Pair<ShaderBrush, BitmapShader> {
    val shader = shaderObj as RuntimeShader
    val input = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        filterMode = BitmapShader.FILTER_MODE_LINEAR
        setLocalMatrix(
            Matrix().apply {
                setScale(width / bitmap.width.coerceAtLeast(1), height / bitmap.height.coerceAtLeast(1))
            },
        )
    }
    return ShaderBrush(shader) to input
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun applyWarpUniforms(
    shaderObj: Any,
    input: BitmapShader,
    width: Float,
    height: Float,
    timeSec: Float,
) {
    val shader = shaderObj as RuntimeShader
    shader.setInputShader("image", input)
    shader.setFloatUniform("resolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
    shader.setFloatUniform("time", timeSec)
    shader.setFloatUniform("zoom", BackdropZoom)
}

/**
 * Blurred backing copy of cover rendered behind crisp CoverPicture inside CoverBox,
 * revealed gently through the bottom 13% quintic DST_OUT edge feather so zero dark seam occurs.
 */
@Composable
internal fun FlagshipBlurredCoverPicture(
    url: String?,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    if (url.isNullOrBlank()) return
    val context = LocalContext.current
    val picture by produceState<Bitmap?>(null, url) {
        value = loadBlurredCoverBitmap(context, url, samplePx = BlurredCoverSamplePx, blurRadius = BlurredCoverRadiusPx)
    }
    Spacer(
        modifier = modifier.drawWithCache {
            val paint = android.graphics.Paint().apply { isFilterBitmap = true }
            val dstRect = android.graphics.RectF()
            onDrawBehind {
                val bmp = picture ?: return@onDrawBehind
                val a = alpha().coerceIn(0f, 1f)
                if (a <= 0.004f) return@onDrawBehind
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@onDrawBehind
                val bw = bmp.width.toFloat()
                val bh = bmp.height.toFloat()
                val fit = max(w / bw, h / bh)
                val dw = bw * fit
                val dh = bh * fit
                val dx = (w - dw) * 0.5f
                val dy = (h - dh) * 0.5f
                dstRect.set(dx, dy, dx + dw, dy + dh)
                paint.alpha = (a * 255f).roundToInt().coerceIn(0, 255)
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawBitmap(bmp, null, dstRect, paint)
                }
            }
        },
    )
}

private const val MirrorStrength = 1.0f
private const val MirrorFadeEnd = 0.92f
private const val MirrorMeshRows = 32

/**
 * Mirrored blurred cover extending flush beneath edge-to-edge artwork with exact ContentScale.Crop
 * coordinate alignment ([steady] keeps full-width crop proportions stable while magnifying/animating).
 */
@Composable
internal fun FlagshipCoverReflection(
    url: String?,
    coverHeight: () -> Float,
    magnify: () -> Float,
    alpha: () -> Float,
    steady: Boolean = true,
    modifier: Modifier = Modifier,
) {
    if (url.isNullOrBlank()) return
    val context = LocalContext.current
    val picture by produceState<Bitmap?>(null, url) {
        value = loadBlurredCoverBitmap(context, url, samplePx = BlurredCoverSamplePx, blurRadius = BlurredCoverRadiusPx)
    }
    val mesh = remember { FlagshipReflectionMesh() }
    Spacer(
        modifier = modifier
            .clipToBounds()
            .drawBehind {
                val bitmap = picture ?: return@drawBehind
                val a = alpha().coerceIn(0f, 1f)
                if (a <= 0.004f) return@drawBehind
                mesh.draw(this, bitmap, coverHeight(), magnify(), a, steady)
            },
    )
}

private class FlagshipReflectionMesh {
    private val verts = FloatArray((MirrorMeshRows + 1) * 2 * 2)
    private val colors = IntArray((MirrorMeshRows + 1) * 2)
    private val paint = android.graphics.Paint().apply { isFilterBitmap = true }

    fun draw(
        scope: DrawScope,
        bitmap: Bitmap,
        coverHeight: Float,
        magnify: Float,
        alpha: Float,
        steady: Boolean,
    ): Unit = with(scope) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || coverHeight <= 0f) return
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()

        val fit = max(w / bw, coverHeight / bh)
        val scale = if (steady) fit else fit * magnify
        val drawnW = bw * scale
        val drawnH = bh * scale
        val visH = (coverHeight / (bh * fit)).coerceIn(0f, 1f)
        val srcBottom = (0.5f + visH * 0.5f).coerceIn(0f, 1f)

        val xLeft = (w - drawnW) * 0.5f
        val xRight = (w + drawnW) * 0.5f

        var vi = 0
        var ci = 0
        for (row in 0..MirrorMeshRows) {
            val texFrac = row.toFloat() / MirrorMeshRows
            val y = (srcBottom - texFrac) * drawnH

            verts[vi++] = xLeft
            verts[vi++] = y
            verts[vi++] = xRight
            verts[vi++] = y

            val distFromSeam = (y / h).coerceIn(0f, 1f)
            val t = (distFromSeam / MirrorFadeEnd).coerceIn(0f, 1f)
            val smooth = 1f - t * t * (3f - 2f * t)
            val rowAlpha = if (y < -1f) 0 else (MirrorStrength * alpha * smooth * 255f).roundToInt().coerceIn(0, 255)
            val colorInt = (rowAlpha shl 24) or 0xFFFFFF
            colors[ci++] = colorInt
            colors[ci++] = colorInt
        }
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawBitmapMesh(bitmap, 1, MirrorMeshRows, verts, 0, colors, 0, paint)
        }
    }
}

private const val VeilStart = 0.28f
private const val VeilStrength = 0.72f

@Composable
internal fun FlagshipCoverVeil(
    colors: FlagshipAmbientColors,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val seam = colors.seam()
            val veil = Brush.verticalGradient(
                0f to seam.copy(alpha = 0f),
                VeilStart to seam.copy(alpha = 0f),
                1f to seam.copy(alpha = VeilStrength),
            )
            onDrawBehind {
                val a = alpha().coerceIn(0f, 1f)
                if (a > 0.004f) drawRect(veil, alpha = a)
            }
        },
    )
}

private const val FrostTopFraction = 0.50f
private const val FrostBottomFraction = 1.03f
private val FrostBlurRadius = 40.dp

/**
 * Progressive optical frost washing downward from 50% of screen height through controls,
 * dissolving any hard edge at the cover boundary using 3-band variable AGSL blur (API 33+)
 * or 9-step smoothstep clamped blur (API 31-32).
 */
@Composable
internal fun FlagshipCoverFrost(
    glassState: FlagshipGlassState,
    url: String?,
    colors: FlagshipAmbientColors,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        FlagshipProgressiveBlurBands(
            state = glassState,
            topFraction = FrostTopFraction,
            bottomFraction = FrostBottomFraction,
            maxBlurRadius = FrostBlurRadius,
            alpha = alpha,
            modifier = modifier,
        )
    } else {
        // Fallback smooth ambient frost wash for API 21-30 without RenderEffect blur
        val seam = colors.seam()
        Spacer(
            modifier = modifier.drawWithCache {
                val h = size.height
                val brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    FrostTopFraction to Color.Transparent,
                    0.66f to seam.copy(alpha = 0.36f),
                    1f to seam.copy(alpha = 0.62f),
                )
                onDrawBehind {
                    val a = alpha().coerceIn(0f, 1f)
                    if (a > 0.004f && h > 1f) drawRect(brush, alpha = a)
                }
            },
        )
    }
}

private const val ShadeTopFraction = 0.538f
private const val GlareTopFraction = 0.475f
private const val GlareFullFraction = 0.55f
private const val GlareMaxBlack = 0.34f

@Composable
internal fun FlagshipControlsShade(
    progressProvider: () -> Float,
    maxHeight: Dp,
    fadeProvider: () -> Float = { 1f },
    glareProvider: () -> Float = { 0f },
) {
    val drawn by remember { derivedStateOf { progressProvider() > 0.45f && fadeProvider() > 0.005f } }
    if (!drawn) return
    val currentProgress by rememberUpdatedState(progressProvider)
    val currentFade by rememberUpdatedState(fadeProvider)
    val currentGlare by rememberUpdatedState(glareProvider)
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(maxHeight * (1f - GlareTopFraction))
            .offset { IntOffset(0, (maxHeight.toPx() * GlareTopFraction).roundToInt()) }
            .drawWithCache {
                val screen = size.height / (1f - GlareTopFraction)
                val shade = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.46f to Color.Black.copy(alpha = 0.28f),
                    1f to Color.Black.copy(alpha = 0.34f),
                    startY = screen * (ShadeTopFraction - GlareTopFraction),
                    endY = size.height,
                )
                val glareDark = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black.copy(alpha = GlareMaxBlack),
                    startY = 0f,
                    endY = screen * (GlareFullFraction - GlareTopFraction),
                )
                onDrawBehind {
                    val shown = ((currentProgress() - 0.45f) / 0.45f).coerceIn(0f, 1f) * currentFade().coerceIn(0f, 1f)
                    if (shown <= 0.004f) return@onDrawBehind
                    drawRect(shade, alpha = shown)
                    val glare = currentGlare().coerceIn(0f, 1f)
                    if (glare > 0.004f) drawRect(glareDark, alpha = shown * glare)
                }
            },
    )
}
