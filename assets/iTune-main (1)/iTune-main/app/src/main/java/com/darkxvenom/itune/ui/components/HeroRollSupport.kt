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

package com.darkxvenom.itune.ui.components

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.model.HomeFeedItem
import com.darkxvenom.itune.ui.settings.audiolab.pressBounce
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val HeroPillContent = Color(0xFF2F2F2F)
private val HeroPillFill = Color.White.copy(alpha = 0.64f)
private val HeroLabelColor = Color.White.copy(alpha = 0.69f)
private val RollPointerColor = Color(0xFFF0908D)
private val RollPipColor = Color(0xFF3C3C3C)

private const val RollDesignHeight = 527f
private const val RollItemSize = 187f
private const val RollFocusSize = 221f
private const val RollPitch = 207f
private const val RollFocusGap = 17f
private const val RollCenterY = 230.5f
private const val RollOverhang = 28f
private const val RollCornerRadius = 25f
private const val RollPointerX = 120f
private const val RollPointerY = 236f
private const val RollPointerWidth = 68f
private const val RollPointerHeight = 75f

internal const val RollCandidateCount = 10
internal const val RollMinPool = 2
internal const val RollMinMillis = 3500
internal const val RollMaxMillis = 8200
internal val RollDrumEasing = CubicBezierEasing(0.15f, 0.45f, 0.2f, 1f)

private const val RollIdleStepSeconds = 1f / 30f
private const val RollIdleWakeMillis = 28L
private const val TopShadeEnd = 0.44f
private const val BottomShadeStart = 0.56f

internal enum class HeroPillKind {
    Play,
    Pause,
    View,
    Roll,
    Rolling,
    Random,
    Picking,
}

private val HeroPillKind.hasDie: Boolean
    get() = this == HeroPillKind.Roll || this == HeroPillKind.Rolling || this == HeroPillKind.Random || this == HeroPillKind.Picking

private fun <S> AnimatedContentTransitionScope<S>.heroGlyphSwap(): ContentTransform =
    (scaleIn(initialScale = 0.6f, animationSpec = spring(dampingRatio = 0.55f, stiffness = 650f)) + fadeIn(tween(130)))
        .togetherWith(scaleOut(targetScale = 0.6f, animationSpec = tween(110)) + fadeOut(tween(90)))
        .using(SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.75f, stiffness = 520f) })

private fun <S> AnimatedContentTransitionScope<S>.heroLabelSwap(): ContentTransform =
    (slideInVertically(spring(dampingRatio = 0.8f, stiffness = 420f)) { it / 3 } + fadeIn(tween(220)))
        .togetherWith(slideOutVertically(tween(160)) { -it / 3 } + fadeOut(tween(140)))
        .using(SizeTransform(clip = false))

/**
 * Exact 2-line Hero text layout:
 * 1) Single top subtitle line (`16.sp` Bold, soft white, no red dot)
 * 2) Big 2-line title (`24.sp` Bold, white) + frosted pill button below.
 */
@Composable
internal fun HeroTextStack(
    topSubtitle: String?,
    bigTitle: String,
    pill: HeroPillKind,
    onPillClick: () -> Unit,
    modifier: Modifier = Modifier,
    pillEnabled: Boolean = true,
    onBigTitleClick: (() -> Unit)? = null,
    secondaryPillLabel: String? = null,
    onSecondaryPillClick: (() -> Unit)? = null,
    bottomPaddingDp: Int = 64,
    horizontalPaddingDp: Int = 32,
) {
    val fontFamily = LocalAppFontFamily.current
    Column(
        modifier = modifier.padding(
            start = horizontalPaddingDp.dp,
            end = horizontalPaddingDp.dp,
            bottom = bottomPaddingDp.dp,
        ),
    ) {
        if (!topSubtitle.isNullOrBlank()) {
            Text(
                text = topSubtitle,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    lineHeight = 19.sp,
                    letterSpacing = (-0.04).em,
                ),
                color = HeroLabelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AnimatedContent(
            targetState = bigTitle,
            transitionSpec = { heroLabelSwap() },
            label = "heroBigTitle",
        ) { text ->
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    letterSpacing = (-0.04).em,
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = if (onBigTitleClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onBigTitleClick,
                    )
                } else {
                    Modifier
                },
            )
        }
        Spacer(Modifier.height(11.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeroPillButton(
                kind = pill,
                onClick = onPillClick,
                enabled = pillEnabled,
            )
            if (secondaryPillLabel != null && onSecondaryPillClick != null) {
                val secondaryInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .pressBounce(secondaryInteraction)
                        .height(33.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.24f))
                        .clickable(
                            interactionSource = secondaryInteraction,
                            indication = null,
                            enabled = pillEnabled,
                            onClick = onSecondaryPillClick,
                        )
                        .padding(start = 15.dp, end = 14.dp),
                ) {
                    Text(
                        text = secondaryPillLabel,
                        style = TextStyle(
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            letterSpacing = (-0.03).em,
                        ),
                        color = Color.White,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_hero_arrow_forward),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

/** Light frosted 33dp pill button using custom rounded vector drawables / tumbling die. */
@Composable
internal fun HeroPillButton(
    kind: HeroPillKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val fontFamily = LocalAppFontFamily.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressBounce(interaction)
            .height(33.dp)
            .clip(RoundedCornerShape(50))
            .background(HeroPillFill)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
    ) {
        AnimatedContent(
            targetState = kind,
            transitionSpec = { heroGlyphSwap() },
            label = "heroPillContent",
        ) { current ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(33.dp)
                    .padding(
                        start = when (current) {
                            HeroPillKind.Play, HeroPillKind.Pause -> 21.dp
                            HeroPillKind.View -> 17.dp
                            HeroPillKind.Roll, HeroPillKind.Rolling, HeroPillKind.Random, HeroPillKind.Picking -> 11.dp
                        },
                        end = if (current.hasDie) 13.dp else 17.dp,
                    ),
            ) {
                when (current) {
                    HeroPillKind.Play, HeroPillKind.Pause -> {
                        Icon(
                            painter = painterResource(
                                if (current == HeroPillKind.Pause) R.drawable.ic_hero_pause else R.drawable.ic_hero_play,
                            ),
                            contentDescription = null,
                            tint = HeroPillContent,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                    }
                    HeroPillKind.Roll, HeroPillKind.Rolling, HeroPillKind.Random, HeroPillKind.Picking -> {
                        RollDieIcon(spinning = current == HeroPillKind.Rolling || current == HeroPillKind.Picking)
                        Spacer(Modifier.width(8.dp))
                    }
                    HeroPillKind.View -> Unit
                }
                Text(
                    text = when (current) {
                        HeroPillKind.Play -> "Play"
                        HeroPillKind.Pause -> "Pause"
                        HeroPillKind.View -> "View"
                        HeroPillKind.Roll -> "roll!!"
                        HeroPillKind.Rolling -> "rolling!!"
                        HeroPillKind.Random -> "Random"
                        HeroPillKind.Picking -> "Picking"
                    },
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        lineHeight = 19.sp,
                        letterSpacing = (-0.04).em,
                    ),
                    color = HeroPillContent,
                )
                if (current == HeroPillKind.View) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_hero_arrow_forward),
                        contentDescription = null,
                        tint = HeroPillContent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun RollDieIcon(spinning: Boolean) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(spinning) {
        if (spinning) {
            while (true) {
                rotation.animateTo(rotation.value + 360f, tween(620, easing = LinearEasing))
            }
        } else {
            val rest = (rotation.value / 90f).roundToInt() * 90f
            rotation.animateTo(rest, spring(dampingRatio = 0.45f, stiffness = 300f))
        }
    }
    Canvas(
        modifier = Modifier
            .size(21.dp)
            .graphicsLayer { rotationZ = rotation.value },
    ) {
        drawRoundRect(color = Color.White, cornerRadius = CornerRadius(4.5.dp.toPx()))
        val pip = 2.1.dp.toPx()
        val near = size.width * 0.28f
        val far = size.width * 0.72f
        val mid = size.width / 2f
        listOf(
            Offset(near, near),
            Offset(far, near),
            Offset(mid, mid),
            Offset(near, far),
            Offset(far, far),
        ).forEach { drawCircle(color = RollPipColor, radius = pip, center = it) }
    }
}

// ── Roll / Gacha State & Sounds ──

internal enum class RollPhase { Idle, Rolling, Landed }

@Immutable
internal class RollTint(val light: Color, val deep: Color)

private val RollDefaultTint = RollTint(light = Color(0xFFDEA0AC), deep = Color(0xFF7C82B4))

@Stable
internal class RollEngineState {
    var candidates by mutableStateOf<List<HomeFeedItem>>(emptyList())
    var phase by mutableStateOf(RollPhase.Idle)
    var result by mutableStateOf<HomeFeedItem?>(null)

    val reel = Animatable(0f)
    val pointerKick = Animatable(0f)
    val landPop = Animatable(1f)
    val burst = Animatable(0f)

    val tints = mutableStateMapOf<String, RollTint>()
}

internal fun pickRollCandidates(pool: List<HomeFeedItem>): List<HomeFeedItem> =
    pool.distinctBy { it.stableKey }.shuffled().take(RollCandidateCount)

internal fun refreshHiddenCandidates(state: RollEngineState, pool: List<HomeFeedItem>): List<HomeFeedItem> {
    val current = state.candidates
    if (current.isEmpty()) return pickRollCandidates(pool)
    val spare = pool
        .distinctBy { it.stableKey }
        .filter { song -> current.none { it.stableKey == song.stableKey } }
        .shuffled()
        .iterator()
    val reel = state.reel.value
    return current.mapIndexed { index, item ->
        if (abs(reelDistance(index, reel, current.size)) > 2.5f && spare.hasNext()) spare.next() else item
    }
}

private fun reelDistance(index: Int, reel: Float, count: Int): Float {
    if (count <= 0) return 0f
    var d = (reel - index) % count
    if (d < -count / 2f) d += count
    if (d >= count / 2f) d -= count
    return d
}

internal class RollSounds(private val context: Context) {
    private var pool: SoundPool? = null
    private var tickSound = 0
    private var winSound = 0
    private var lastTick = 0L

    fun prepare() {
        if (pool != null) return
        runCatching {
            val created = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .build()
            tickSound = created.load(context, R.raw.roll_tick, 1)
            winSound = created.load(context, R.raw.roll_win, 1)
            pool = created
        }
    }

    fun tick() {
        val now = SystemClock.uptimeMillis()
        if (now - lastTick < 28L) return
        lastTick = now
        pool?.play(tickSound, 0.5f, 0.5f, 1, 0, 0.94f + Random.nextFloat() * 0.12f)
    }

    fun win() {
        pool?.play(winSound, 0.75f, 0.75f, 2, 0, 1f)
    }

    fun release() {
        runCatching { pool?.release() }
        pool = null
    }
}

private suspend fun extractRollTint(context: Context, url: String): RollTint? = withContext(Dispatchers.IO) {
    runCatching {
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(64)
            .allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .build()
        val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
        val bitmap = result.drawable.toBitmap()
        val palette = Palette.from(bitmap).maximumColorCount(12).generate()
        val lit = palette.vibrantSwatch ?: palette.lightVibrantSwatch ?: palette.dominantSwatch ?: return@runCatching null
        val deep = palette.darkVibrantSwatch ?: palette.darkMutedSwatch ?: palette.mutedSwatch ?: lit
        RollTint(
            light = shiftBrightness(lit.rgb, minValue = 0.78f, maxValue = 1f, maxSaturation = 0.8f),
            deep = shiftBrightness(deep.rgb, minValue = 0.28f, maxValue = 0.5f, maxSaturation = 0.85f),
        )
    }.getOrNull()
}

private fun shiftBrightness(rgb: Int, minValue: Float, maxValue: Float, maxSaturation: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(rgb, hsv)
    hsv[1] = hsv[1].coerceAtMost(maxSaturation)
    hsv[2] = hsv[2].coerceIn(minValue, maxValue)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun settle(from: Color, to: Color, fraction: Float): Color {
    val next = lerp(from, to, fraction)
    return if (abs(next.red - to.red) < 0.002f && abs(next.green - to.green) < 0.002f &&
        abs(next.blue - to.blue) < 0.002f && abs(next.alpha - to.alpha) < 0.002f
    ) to else next
}

private class UnitShader(private val make: (IntArray) -> Shader) {
    private var cached: Shader? = null
    private var c0 = 0
    private var c1 = 0
    private var c2 = 0

    fun shader(a: Int, b: Int, c: Int, matrix: Matrix): Shader {
        val current = cached
        val s = if (current != null && a == c0 && b == c1 && c == c2) {
            current
        } else {
            make(intArrayOf(a, b, c)).also {
                cached = it
                c0 = a; c1 = b; c2 = c
            }
        }
        s.setLocalMatrix(matrix)
        return s
    }
}

private fun easedShade(height: Float, alphaAt: (Float) -> Float): android.graphics.LinearGradient {
    val steps = 24
    val positions = FloatArray(steps + 1) { it / steps.toFloat() }
    val colors = IntArray(steps + 1) { android.graphics.Color.argb((alphaAt(positions[it]) * 255f).roundToInt(), 0, 0, 0) }
    return android.graphics.LinearGradient(0f, 0f, 0f, height, colors, positions, Shader.TileMode.CLAMP)
}

private const val RollMeshShaderSrc = """
uniform float2 size;
uniform float time;
uniform float2 washFrom;
uniform float2 washDir;
uniform float3 wander;
uniform float3 glow;
uniform float glowCore;
uniform float3 bloomA;
uniform float3 bloomB;
uniform float3 bloomC;
layout(color) uniform half4 washA;
layout(color) uniform half4 washB;
layout(color) uniform half4 washC;
layout(color) uniform half4 lit;
layout(color) uniform half4 accentA;
layout(color) uniform half4 accentB;
layout(color) uniform half4 accentC;

float3 light(float3 col, float3 tint, float d, float core, float mid, float knee) {
    float dd = clamp(d, 0.0, 1.0);
    float a;
    float3 rgb;
    if (dd < knee) {
        a = mix(core, mid, dd / knee);
        rgb = tint;
    } else {
        float u = (dd - knee) / (1.0 - knee);
        a = mid * (1.0 - u);
        rgb = tint * (1.0 - u);
    }
    return col * (1.0 - a) + rgb * a;
}

half4 main(float2 p) {
    float2 uv = p / size;
    float2 q = p + float2(
        sin(uv.y * 4.2 + time * 0.38) + 0.5 * sin(uv.x * 6.3 - time * 0.21),
        cos(uv.x * 3.6 - time * 0.31) + 0.5 * cos(uv.y * 5.1 + time * 0.27)
    ) * size.x * 0.03;

    float s = clamp(dot(q - washFrom, washDir) / dot(washDir, washDir), 0.0, 1.0);
    float3 col = s < 0.5
        ? mix(float3(washA.rgb), float3(washB.rgb), s * 2.0)
        : mix(float3(washB.rgb), float3(washC.rgb), s * 2.0 - 1.0);

    float bc = 1.0 - smoothstep(0.0, 1.0, length(q - bloomC.xy) / bloomC.z);
    col = mix(col, float3(accentC.rgb), bc * 0.4);
    float ba = 1.0 - smoothstep(0.0, 1.0, length(q - bloomA.xy) / bloomA.z);
    col = mix(col, float3(accentA.rgb), ba * 0.62);
    float bb = 1.0 - smoothstep(0.0, 1.0, length(q - bloomB.xy) / bloomB.z);
    col = mix(col, float3(accentB.rgb), bb * 0.55);

    col = light(col, float3(lit.rgb), length(q - wander.xy) / wander.z, 0.32, 0.1, 0.5);
    col = light(col, float3(lit.rgb), length(p - glow.xy) / glow.z, glowCore, 0.32, 0.45);

    float n = fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
    col += (n - 0.5) / 255.0;
    return half4(half3(col), 1.0);
}
"""

private val RollHsv = FloatArray(3)
private val WashStops = floatArrayOf(0f, 0.5f, 1f)
private val WanderStops = floatArrayOf(0f, 0.5f, 1f)
private val GlowStops = floatArrayOf(0f, 0.45f, 1f)

private fun shiftHue(color: Color, degrees: Float, saturation: Float, value: Float): Int {
    android.graphics.Color.colorToHSV(color.toArgb(), RollHsv)
    RollHsv[0] = (RollHsv[0] + degrees).mod(360f)
    RollHsv[1] = (RollHsv[1] * saturation).coerceIn(0f, 0.9f)
    RollHsv[2] = (RollHsv[2] * value).coerceIn(0f, 1f)
    return android.graphics.Color.HSVToColor(RollHsv)
}

/**
 * Full-bleed Gacha / Roll hero page rendered inside DynamicHeroCarousel:
 * vertical cover drum, coral triangle pointer, cover-tinted AGSL wash, click ticks & win ring.
 */
@Composable
internal fun HeroRollGachaPage(
    state: RollEngineState,
    pageOffset: () -> Float,
    isResultPlaying: Boolean,
    held: () -> Boolean,
    onShown: () -> Unit,
    onRoll: () -> Unit,
    onOpenSelectPopup: () -> Unit,
) {
    val context = LocalContext.current
    val rolling = state.phase == RollPhase.Rolling
    val result = state.result
    val candidates = state.candidates

    LaunchedEffect(Unit) { onShown() }

    LaunchedEffect(candidates) {
        candidates.forEach { item ->
            if (item.stableKey in state.tints) return@forEach
            val url = item.thumbnailUrl ?: return@forEach
            extractRollTint(context, url)?.let { state.tints[item.stableKey] = it }
        }
    }

    val light = remember { mutableStateOf(RollDefaultTint.light) }
    val deep = remember { mutableStateOf(RollDefaultTint.deep) }
    val above = remember { mutableStateOf(RollDefaultTint.light) }
    val below = remember { mutableStateOf(RollDefaultTint.deep) }
    val clock = remember { mutableFloatStateOf(0f) }
    val speed = remember { mutableFloatStateOf(0f) }

    val currentHeld by rememberUpdatedState(held)
    LaunchedEffect(state) {
        var lastNanos = 0L
        var lastReel = state.reel.value
        var idleTime = 0f
        var wasBusy = false
        while (isActive) {
            if (abs(pageOffset()) >= 0.999f || currentHeld()) {
                lastNanos = 0L
                snapshotFlow { abs(pageOffset()) < 0.999f && !currentHeld() }.first { it }
                continue
            }
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 1f / 60f else ((now - lastNanos) / 1e9f).coerceIn(0f, 0.1f)
                lastNanos = now
                val reel = state.reel.value
                val count = state.candidates.size
                val instant = abs(reel - lastReel) / dt.coerceAtLeast(1e-3f)
                speed.floatValue += (instant - speed.floatValue) * (1f - exp(-dt / 0.12f))
                lastReel = reel

                var aboveTarget = RollDefaultTint.light
                var belowTarget = RollDefaultTint.deep
                val target = if (count == 0) {
                    RollDefaultTint
                } else {
                    val base = floor(reel).toInt()
                    val between = reel - base
                    fun tintAt(offset: Int) = state.tints[state.candidates[(base + offset).mod(count)].stableKey]
                    val from = tintAt(0) ?: RollDefaultTint
                    val to = tintAt(1) ?: from
                    aboveTarget = lerp((tintAt(-1) ?: from).light, from.light, between)
                    belowTarget = lerp(to.deep, (tintAt(2) ?: to).deep, between)
                    RollTint(lerp(from.light, to.light, between), lerp(from.deep, to.deep, between))
                }
                val busy = speed.floatValue > 0.05f || state.burst.value > 0f
                idleTime += dt
                if (busy || idleTime >= RollIdleStepSeconds) {
                    val step = if (busy) dt else idleTime
                    idleTime = 0f
                    val follow = 1f - exp(-step / 0.22f)
                    light.value = settle(light.value, target.light, follow)
                    deep.value = settle(deep.value, target.deep, follow)
                    above.value = settle(above.value, aboveTarget, follow)
                    below.value = settle(below.value, belowTarget, follow)
                    clock.floatValue += step
                }
                wasBusy = busy
            }
            if (!wasBusy) delay(RollIdleWakeMillis)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val unit = maxHeight / RollDesignHeight
        val focus = unit * RollFocusSize
        val coverShape = RoundedCornerShape(unit * RollCornerRadius)
        val count = candidates.size

        // Wash + blooms + burst glow background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val focusPx = focus.toPx()
                    val overhangPx = (unit * RollOverhang).toPx()
                    val glowX = w + overhangPx - focusPx / 2f
                    val glowY = (unit * RollCenterY).toPx()
                    val mesh: RuntimeShader? = if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(RollMeshShaderSrc) }.getOrNull() else null
                    val meshPaint = Paint()
                    val washPaint = Paint().apply { isDither = true }
                    val wanderPaint = Paint().apply { isDither = true }
                    val glowPaint = Paint().apply { isDither = true }
                    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
                    val wash = UnitShader { colors -> android.graphics.LinearGradient(0f, 0f, 1f, 0f, colors, WashStops, Shader.TileMode.CLAMP) }
                    val wander = UnitShader { colors -> android.graphics.RadialGradient(0f, 0f, 1f, colors, WanderStops, Shader.TileMode.CLAMP) }
                    val glow = UnitShader { colors -> android.graphics.RadialGradient(0f, 0f, 1f, colors, GlowStops, Shader.TileMode.CLAMP) }
                    val matrix = Matrix()
                    val values = FloatArray(9)
                    onDrawBehind {
                        val lit = light.value
                        val dark = deep.value
                        val t = clock.floatValue
                        val rush = (speed.floatValue / 30f).coerceIn(0f, 1f)
                        val win = state.burst.value
                        drawIntoCanvas { canvas ->
                            val native = canvas.nativeCanvas
                            val sway = sin(t * 0.35f) * w * 0.12f
                            val x0 = w * 0.85f + sway
                            val dx = (w * 0.15f - sway) - x0
                            val dy = h
                            val wanderX = w * (0.18f + 0.08f * sin(t * 0.23f))
                            val wanderY = h * (0.55f + 0.1f * sin(t * 0.31f + 1.3f))
                            val wanderR = w * 0.7f
                            val breathe = 0.05f * sin(t * 1.4f)
                            val flare = if (win > 0f) sin(win * PI.toFloat()) * 0.55f else 0f
                            val glowR = focusPx * (1.05f + breathe + rush * 0.35f + flare)
                            val glowY2 = glowY + sin(t * 0.8f) * focusPx * 0.04f
                            val glowCore = (0.75f + rush * 0.2f).coerceAtMost(1f)

                            if (mesh != null && Build.VERSION.SDK_INT >= 33) {
                                mesh.setFloatUniform("size", w, h)
                                mesh.setFloatUniform("time", t)
                                mesh.setFloatUniform("washFrom", x0, 0f)
                                mesh.setFloatUniform("washDir", dx, dy)
                                mesh.setFloatUniform("wander", wanderX, wanderY, wanderR)
                                mesh.setFloatUniform("glow", glowX, glowY2, glowR)
                                mesh.setFloatUniform("glowCore", glowCore)
                                mesh.setFloatUniform("bloomA", w * (0.3f + 0.16f * sin(t * 0.17f + 0.7f)), h * (0.4f + 0.08f * cos(t * 0.23f)), w * 0.68f)
                                mesh.setFloatUniform("bloomB", w * (0.72f + 0.12f * sin(t * 0.13f + 2.1f)), h * (0.64f + 0.07f * sin(t * 0.29f + 0.4f)), w * 0.72f)
                                mesh.setFloatUniform("bloomC", w * (0.55f + 0.2f * sin(t * 0.11f + 4.2f)), h * (0.24f + 0.06f * cos(t * 0.19f + 1.1f)), w * 0.6f)
                                mesh.setColorUniform("washA", lerp(dark, lit, 0.55f).toArgb())
                                mesh.setColorUniform("washB", lerp(dark, lit, 0.22f).toArgb())
                                mesh.setColorUniform("washC", dark.toArgb())
                                mesh.setColorUniform("lit", lit.toArgb())
                                mesh.setColorUniform("accentA", shiftHue(above.value, 26f, 1.05f, 0.95f))
                                mesh.setColorUniform("accentB", shiftHue(below.value, -22f, 1.1f, 1.45f))
                                mesh.setColorUniform("accentC", shiftHue(lit, 48f, 1f, 0.85f))
                                meshPaint.shader = mesh
                                native.drawRect(0f, 0f, w, h, meshPaint)
                            } else {
                                values[0] = dx; values[1] = -dy; values[2] = x0
                                values[3] = dy; values[4] = dx; values[5] = 0f
                                values[6] = 0f; values[7] = 0f; values[8] = 1f
                                matrix.setValues(values)
                                washPaint.shader = wash.shader(
                                    lerp(dark, lit, 0.55f).toArgb(),
                                    lerp(dark, lit, 0.22f).toArgb(),
                                    dark.toArgb(),
                                    matrix,
                                )
                                native.drawRect(0f, 0f, w, h, washPaint)

                                matrix.setScale(wanderR, wanderR)
                                matrix.postTranslate(wanderX, wanderY)
                                wanderPaint.shader = wander.shader(
                                    lit.copy(alpha = 0.32f).toArgb(),
                                    lit.copy(alpha = 0.1f).toArgb(),
                                    Color.Transparent.toArgb(),
                                    matrix,
                                )
                                native.drawCircle(wanderX, wanderY, wanderR, wanderPaint)

                                matrix.setScale(glowR, glowR)
                                matrix.postTranslate(glowX, glowY2)
                                glowPaint.shader = glow.shader(
                                    lit.copy(alpha = glowCore).toArgb(),
                                    lit.copy(alpha = 0.32f).toArgb(),
                                    Color.Transparent.toArgb(),
                                    matrix,
                                )
                                native.drawCircle(glowX, glowY2, glowR, glowPaint)
                            }

                            if (win > 0f && win < 1f) {
                                ringPaint.color = lerp(lit, Color.White, 0.5f).copy(alpha = (1f - win) * 0.9f).toArgb()
                                ringPaint.strokeWidth = (1f - win) * 10.dp.toPx() + 1.dp.toPx()
                                native.drawCircle(glowX, glowY, focusPx * (0.55f + win * 1.1f), ringPaint)
                            }
                        }
                    }
                },
        )

        // Vertical rotating reel of covers
        val blankCover = remember { ColorPainter(Color.White) }
        if (count > 0) {
            candidates.forEachIndexed { index, item ->
                key(item.stableKey) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(item.thumbnailUrl).crossfade(250).build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        placeholder = blankCover,
                        error = blankCover,
                        fallback = blankCover,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = unit * RollOverhang, y = unit * RollCenterY - focus / 2)
                            .size(focus)
                            .graphicsLayer {
                                val d = reelDistance(index, state.reel.value, count)
                                val near = (1f - abs(d)).coerceIn(0f, 1f)
                                val landed = if (near > 0.5f) state.landPop.value else 1f
                                val scale = (RollItemSize + (RollFocusSize - RollItemSize) * near) / RollFocusSize * landed
                                val stretch = 1f + (speed.floatValue / 120f).coerceAtMost(0.1f)
                                scaleX = scale
                                scaleY = scale * stretch
                                transformOrigin = TransformOrigin(1f, 0.5f)
                                val slots = d * RollPitch + RollFocusGap * d.coerceIn(-1f, 1f)
                                translationY = slots * unit.toPx()
                                rotationX = (-d * 18f).coerceIn(-50f, 50f)
                                cameraDistance = 14f * density
                                alpha = (2.7f - abs(d)).coerceIn(0f, 1f)
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                                shape = coverShape
                                clip = true
                            },
                    )
                }
            }
        }

        // Top & bottom shading
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
                .drawWithCache {
                    val h = size.height
                    val shadePaint = Paint().apply { isDither = true }
                    val top = easedShade(h) { y -> 0.85f * (1f - smoothstep(0f, TopShadeEnd, y)).let { it * it } }
                    val bottom = easedShade(h) { y -> smoothstep(BottomShadeStart, 1f, y) }
                    onDrawBehind {
                        drawIntoCanvas { canvas ->
                            shadePaint.shader = top
                            canvas.nativeCanvas.drawRect(0f, 0f, size.width, h * TopShadeEnd, shadePaint)
                            shadePaint.shader = bottom
                            canvas.nativeCanvas.drawRect(0f, h * BottomShadeStart, size.width, h, shadePaint)
                        }
                    }
                },
        )

        // Coral pointer
        Icon(
            painter = painterResource(R.drawable.ic_hero_play),
            contentDescription = null,
            tint = RollPointerColor,
            modifier = Modifier
                .offset(
                    x = unit * (RollPointerX - RollPointerWidth / 2f),
                    y = unit * (RollPointerY - RollPointerHeight / 2f),
                )
                .size(width = unit * RollPointerWidth, height = unit * RollPointerHeight)
                .graphicsLayer {
                    val kick = state.pointerKick.value
                    translationX = -kick * 7.dp.toPx()
                    rotationZ = -kick * 9f
                    val win = state.burst.value
                    val pop = if (win > 0f) 1f + 0.18f * sin(win * PI.toFloat()) else 1f
                    scaleX = pop
                    scaleY = pop
                },
        )

        // Tapping center cover either rolls or opens the Roll & Select popup if already landed
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = unit * RollOverhang, y = unit * RollCenterY - focus / 2)
                .size(focus)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !rolling,
                ) {
                    if (state.phase == RollPhase.Landed) onOpenSelectPopup() else onRoll()
                },
        )

        // 2-line HeroTextStack at bottom-left
        val artistLine = result?.artistName?.takeIf { it.isNotBlank() } ?: result?.subtitle.orEmpty()
        val bigTitle = if (result == null || rolling) {
            "Random plays"
        } else {
            if (artistLine.isNotEmpty() && !result.title.contains(artistLine, true)) "${result.title} - $artistLine" else result.title
        }
        HeroTextStack(
            topSubtitle = when {
                result == null || rolling -> "Gacha here!"
                isResultPlaying -> "Now playing"
                else -> "You got"
            },
            bigTitle = bigTitle,
            pill = if (rolling) HeroPillKind.Rolling else HeroPillKind.Roll,
            pillEnabled = !rolling,
            onPillClick = onRoll,
            onBigTitleClick = onOpenSelectPopup,
            secondaryPillLabel = "Select",
            onSecondaryPillClick = onOpenSelectPopup,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .graphicsLayer {
                    translationX = -pageOffset() * size.width * 0.36f
                },
        )
    }
}

private fun smoothstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// ── Roll & Select Popup (3x3 interactive roll & pick popup) ──

private const val PopupTilesPerPage = 9
private const val PopupTilesPerRow = 3
private const val PopupPickHops = 9

@Composable
internal fun HeroRollSelectPopup(
    pool: List<HomeFeedItem>,
    currentPlayingId: String?,
    isPlaying: Boolean,
    initialAutoRoll: Boolean,
    onPlayItem: (HomeFeedItem, List<HomeFeedItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val fontFamily = LocalAppFontFamily.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val sounds = remember { RollSounds(context.applicationContext) }
    var initialized by remember { mutableStateOf(false) }

    val playable = remember(pool) {
        pool.filter { it.isPlayableTrack && !it.thumbnailUrl.isNullOrBlank() }.distinctBy { it.stableKey }
    }
    val pages = remember(playable) { playable.chunked(PopupTilesPerPage) }
    val pagerState = rememberPagerState { pages.size.coerceAtLeast(1) }

    var picking by remember { mutableStateOf(false) }
    var pickedResult by remember { mutableStateOf<HomeFeedItem?>(null) }
    val pickedId = remember { mutableStateOf<String?>(null) }
    val pickPop = remember { Animatable(1f) }

    fun triggerRoll() {
        if (picking || playable.isEmpty()) return
        picking = true
        sounds.prepare()
        scope.launch {
            try {
                val winner = playable.random()
                val page = playable.indexOfFirst { it.stableKey == winner.stableKey } / PopupTilesPerPage
                if (page in pages.indices) {
                    pagerState.animateScrollToPage(page)
                }
                val onPage = pages.getOrNull(page).orEmpty()
                repeat(PopupPickHops) { hop ->
                    pickedId.value = onPage.filter { it.stableKey != pickedId.value }.randomOrNull()?.stableKey
                        ?: winner.stableKey
                    sounds.tick()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    delay(45L + hop * 22L)
                }
                pickedId.value = winner.stableKey
                pickedResult = winner
                sounds.win()
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                pickPop.snapTo(1f)
                pickPop.animateTo(1.1f, tween(120))
                pickPop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 380f))
                onPlayItem(winner, playable)
            } finally {
                picking = false
            }
        }
    }

    LaunchedEffect(initialAutoRoll, playable.size) {
        if (!initialized && initialAutoRoll && playable.isNotEmpty()) {
            initialized = true
            delay(160)
            triggerRoll()
        }
    }

    Dialog(
        onDismissRequest = { if (!picking) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .clip(RoundedCornerShape(30.dp))
                .background(Color(0xFF161618))
                .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(30.dp))
                .padding(vertical = 20.dp),
        ) {
            // Top handle bar
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            )
            Spacer(Modifier.height(16.dp))

            // Header matching hero card stack: small subtitle + bold big title + Roll Pill
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            picking -> "Rolling…"
                            pickedResult != null -> "You got"
                            else -> "Gacha here!"
                        },
                        style = TextStyle(
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            letterSpacing = (-0.03).em,
                        ),
                        color = HeroLabelColor,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
                    val picked = pickedResult
                    val headerTitle = if (picked != null && !picking) {
                        val artist = picked.artistName.ifBlank { picked.subtitle }
                        if (artist.isNotBlank()) "${picked.title} - $artist" else picked.title
                    } else {
                        "Random plays"
                    }
                    Text(
                        text = headerTitle,
                        style = TextStyle(
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            lineHeight = 28.sp,
                            letterSpacing = (-0.04).em,
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                if (playable.isNotEmpty()) {
                    HeroPillButton(
                        kind = if (picking) HeroPillKind.Rolling else HeroPillKind.Roll,
                        onClick = ::triggerRoll,
                        enabled = !picking,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            if (pages.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF202024)),
                ) {
                    Text(
                        text = "Play a few songs first to build your roll pool.",
                        fontFamily = fontFamily,
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    pageSpacing = 12.dp,
                    userScrollEnabled = !picking,
                    modifier = Modifier.fillMaxWidth(),
                ) { page ->
                    val pageTiles = pages.getOrNull(page) ?: return@HorizontalPager
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color(0xFF222226))
                            .padding(14.dp),
                    ) {
                        repeat(PopupTilesPerPage / PopupTilesPerRow) { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                repeat(PopupTilesPerRow) { col ->
                                    val tile = pageTiles.getOrNull(row * PopupTilesPerRow + col)
                                    if (tile == null) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.White.copy(alpha = 0.04f)),
                                        )
                                    } else {
                                        val isWinner = pickedId.value == tile.stableKey
                                        val isNowPlaying = currentPlayingId != null &&
                                            (tile.videoId == currentPlayingId || tile.browseId == currentPlayingId)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .graphicsLayer {
                                                    val activeKey = pickedId.value
                                                    if (activeKey != null) {
                                                        val chosen = isWinner
                                                        alpha = if (chosen) 1f else 0.35f
                                                        val s = if (chosen) pickPop.value else 1f
                                                        scaleX = s
                                                        scaleY = s
                                                        compositingStrategy = CompositingStrategy.ModulateAlpha
                                                    }
                                                }
                                                .clip(RoundedCornerShape(14.dp))
                                                .then(
                                                    if (isWinner) {
                                                        Modifier.border(2.dp, Color.White, RoundedCornerShape(14.dp))
                                                    } else if (isNowPlaying && isPlaying) {
                                                        Modifier.border(1.5.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                                .clickable(enabled = !picking) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    pickedId.value = tile.stableKey
                                                    pickedResult = tile
                                                    onPlayItem(tile, playable)
                                                },
                                        ) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(tile.thumbnailUrl)
                                                    .crossfade(200)
                                                    .build(),
                                                contentDescription = tile.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .background(Color.Black.copy(alpha = 0.56f))
                                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                            ) {
                                                Text(
                                                    text = tile.title,
                                                    fontFamily = fontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 10.5.sp,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
