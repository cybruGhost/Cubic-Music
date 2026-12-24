package com.darkxvenom.itune.ui.player.styles

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

// ---- CoverRing ---------------------------------------------------------------------------

data class RingCircle(val center: Offset, val radius: Float)
enum class RingSide { Bottom, Right }

private val ExpandSpring = spring<Float>(dampingRatio = 0.7f, stiffness = 340f)
private val CollapseSpring = spring<Float>(dampingRatio = 0.9f, stiffness = 170f)
private const val StartPeekMs = 3_000L
private const val ReleasePeekMs = 1_400L

@Stable
class CoverRingState internal constructor(private val scope: CoroutineScope) {
    val expand = Animatable(0f)
    var scrubMs by mutableLongStateOf(-1L)
    internal var held = false
    private var job: Job? = null

    fun peek(forMs: Long) {
        job?.cancel()
        job = scope.launch {
            expand.animateTo(1f, ExpandSpring)
            delay(forMs)
            if (!held) expand.animateTo(0f, CollapseSpring)
        }
    }

    internal fun grab() {
        job?.cancel()
        held = true
        job = scope.launch { expand.animateTo(1f, ExpandSpring) }
    }

    internal fun letGo(afterMs: Long) {
        held = false
        peek(afterMs)
    }
}

@Composable
fun rememberCoverRingState(): CoverRingState {
    val scope = rememberCoroutineScope()
    return remember(scope) { CoverRingState(scope) }
}

private class RingGeometry(val circle: RingCircle, val size: Size, density: Float, val side: RingSide) {
    private val dp = density
    val center get() = circle.center
    val radius get() = circle.radius

    fun barRadius(e: Float): Float = radius + lerpFloat(-15f, 22f, e) * dp

    fun angleAtX(x: Float, r: Float): Float {
        val dx = (x - center.x).coerceIn(-r * 0.999f, r * 0.999f)
        return Math.toDegrees(atan2(sqrt(r * r - dx * dx), dx).toDouble()).toFloat()
    }

    fun angleAtY(y: Float, r: Float): Float {
        val dy = (y - center.y).coerceIn(-r * 0.999f, r * 0.999f)
        return Math.toDegrees(atan2(dy, sqrt(r * r - dy * dy)).toDouble()).toFloat()
    }

    fun span(r: Float, from: Float, to: Float): Pair<Float, Float> = when (side) {
        RingSide.Bottom -> angleAtX(from, r) to angleAtX(size.width - to, r)
        RingSide.Right -> angleAtY(from, r) to angleAtY(size.height - to, r)
    }

    fun barEnds(e: Float): Pair<Float, Float> =
        span(barRadius(e), lerpFloat(26f, 64f, e) * dp, lerpFloat(26f, 52f, e) * dp)

    fun barsSpan(): Pair<Float, Float> = when (side) {
        RingSide.Bottom -> span(radius, 14f * dp, 10f * dp)
        RingSide.Right -> span(radius, 10f * dp, 10f * dp)
    }

    fun onBand(p: Offset): Boolean {
        val d = hypot(p.x - center.x, p.y - center.y)
        if (d < radius - 46f * dp || d > radius + 50f * dp) return false
        val (start, end) = barEnds(0f)
        val a = angleOf(p)
        return a in (minOf(start, end) - 4f)..(maxOf(start, end) + 4f)
    }

    fun angleOf(p: Offset): Float =
        Math.toDegrees(atan2((p.y - center.y).toDouble(), (p.x - center.x).toDouble())).toFloat()

    fun alongness(p: Offset, move: Offset): Float {
        val rx = p.x - center.x
        val ry = p.y - center.y
        val rl = hypot(rx, ry).coerceAtLeast(1f)
        val ml = move.getDistance().coerceAtLeast(1f)
        val across = abs((move.x * rx + move.y * ry) / (rl * ml))
        return sqrt((1f - across * across).coerceAtLeast(0f))
    }

    fun fractionAt(p: Offset): Float {
        val (start, end) = barEnds(1f)
        return ((angleOf(p) - start) / (end - start)).coerceIn(0f, 1f)
    }
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun DrawScope.drawRingBars(g: RingGeometry, timeSec: Float, e: Float, playing: Boolean) {
    val r = g.radius
    val (start, end) = g.barsSpan()
    val spanRad = Math.toRadians(abs(start - end).toDouble()).toFloat()
    val count = ((r * spanRad) / 21.dp.toPx()).toInt().coerceIn(12, 36)
    val thickness = 5.dp.toPx()
    val gap = (13f + 34f * e).dp.toPx()
    val minLength = 4.dp.toPx()
    val maxLength = 42.dp.toPx()
    val alpha = 0.55f * (1f - 0.5f * e)
    val color = Color.White.copy(alpha = alpha)
    for (i in 0 until count) {
        val t = if (count == 1) 0f else i / (count - 1f)
        val degrees = start + (end - start) * t
        val rad = degrees * (PI.toFloat() / 180f)
        val dir = Offset(cos(rad), sin(rad))
        val amp = if (playing) {
            (0.28f + 0.52f * abs(sin(timeSec * 3.2f + i * 0.67f)) * abs(cos(timeSec * 1.9f + i * 0.41f))).coerceIn(0.08f, 1f)
        } else {
            0.16f + 0.14f * abs(sin(i * 0.9f))
        }
        val taper = if (g.side == RingSide.Bottom) 0.65f + 0.35f * t.coerceAtMost(0.3f) / 0.3f else 1f
        val length = minLength + (maxLength - minLength) * amp * taper
        val inner = g.center + dir * (r + gap)
        drawLine(color, inner, inner + dir * length, strokeWidth = thickness, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawRingSeekArc(
    g: RingGeometry,
    e: Float,
    fraction: Float,
    positionMs: Long,
    durationMs: Long,
    measurer: TextMeasurer,
    labelStyle: TextStyle,
) {
    val r = g.barRadius(e)
    val (start, end) = g.barEnds(e)
    val sweep = end - start
    val stroke = lerpFloat(3f, 7f, e).dp.toPx()
    val topLeft = g.center - Offset(r, r)
    val arcSize = Size(r * 2f, r * 2f)
    val ink = lerpFloat(0.34f, 1f, e)
    drawArc(
        color = Color.White.copy(alpha = 0.36f * ink),
        startAngle = start,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(stroke, cap = StrokeCap.Round),
    )
    val played = sweep * fraction.coerceIn(0f, 1f)
    drawArc(
        color = Color.White.copy(alpha = 0.96f * ink),
        startAngle = start,
        sweepAngle = if (abs(played) < 0.01f) 0.01f * sign(sweep) else played,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(stroke, cap = StrokeCap.Round),
    )
    val shown = ((e - 0.3f) / 0.7f).coerceIn(0f, 1f)
    if (shown <= 0.001f || durationMs <= 0L) return
    val toward = sign(sweep)
    drawRingLabel(makeStyleTimeString(positionMs), g, start, r, outward = -toward, shown, measurer, labelStyle)
    drawRingLabel(makeStyleTimeString(durationMs), g, end, r, outward = toward, shown, measurer, labelStyle)
}

private fun DrawScope.drawRingLabel(
    text: String,
    g: RingGeometry,
    endDegrees: Float,
    r: Float,
    outward: Float,
    shown: Float,
    measurer: TextMeasurer,
    style: TextStyle,
) {
    val layout = measurer.measure(text, style)
    val gapPx = (layout.size.width / 2f) + (8f + 10f * (1f - shown)).dp.toPx()
    val gapDegrees = Math.toDegrees((gapPx / r).toDouble()).toFloat()
    val degrees = endDegrees + outward * gapDegrees
    val rad = degrees * (PI.toFloat() / 180f)
    val at = g.center + Offset(cos(rad), sin(rad)) * r
    val s = 0.86f + 0.14f * shown
    var turn = degrees - 90f
    while (turn > 90f) turn -= 180f
    while (turn < -90f) turn += 180f
    rotate(turn, at) {
        scale(s, s, at) {
            drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f), alpha = shown)
        }
    }
}

@Composable
private fun CoverRing(
    state: CoverRingState,
    circle: RingCircle,
    visualizer: Boolean,
    live: Boolean,
    position: LivePosition,
    durationMs: Long,
    modifier: Modifier = Modifier,
    side: RingSide = RingSide.Bottom,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer(cacheSize = 24)
    val labelStyle = remember {
        TextStyle(fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color.White)
    }
    val currentCircle by rememberUpdatedState(circle)
    val currentDuration by rememberUpdatedState(durationMs)
    val interactive = LocalStyleInteractive.current
    val playing = MusicPlayerState.isPlaying
    val trackId = MusicPlayerState.currentTrack?.id

    LaunchedEffect(live, playing, trackId) {
        if (live && playing && !state.held) {
            state.peek(StartPeekMs)
        }
    }

    var waveSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(visualizer, live, playing) {
        if (!visualizer || !live || !playing) return@LaunchedEffect
        val start = System.nanoTime()
        while (true) {
            withFrameNanos { now ->
                waveSec = (now - start) / 1_000_000_000f
            }
        }
    }

    Spacer(
        modifier = modifier
            .then(
                if (!live) Modifier else Modifier.pointerInput(interactive) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Main)
                        if (!interactive()) return@awaitEachGesture
                        val c = currentCircle
                        val geometry = RingGeometry(c, Size(size.width.toFloat(), size.height.toFloat()), density, side)
                        if (!geometry.onBand(down.position)) return@awaitEachGesture
                        val dur = currentDuration.takeIf { it > 1L } ?: return@awaitEachGesture
                        state.grab()
                        var travel = Offset.Zero
                        var scrubbing = false
                        var lastTick = -1L
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (!scrubbing) {
                                travel += change.positionChange()
                                if (travel.getDistance() < slop) continue
                                if (geometry.alongness(change.position, travel) < 0.55f) {
                                    state.letGo(250L)
                                    return@awaitEachGesture
                                }
                                scrubbing = true
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            change.consume()
                            val ms = (dur * geometry.fractionAt(change.position)).toLong()
                            state.scrubMs = ms
                            val tick = ms / 10_000L
                            if (tick != lastTick) {
                                if (lastTick >= 0) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                lastTick = tick
                            }
                        }
                        if (scrubbing && state.scrubMs >= 0L) {
                            MusicPlayerState.seekTo(state.scrubMs.coerceIn(0L, dur))
                        }
                        state.letGo(ReleasePeekMs)
                        scope.launch {
                            delay(400)
                            if (!state.held) state.scrubMs = -1L
                        }
                    }
                },
            )
            .drawBehind {
                val c = currentCircle
                val geometry = RingGeometry(c, size, density, side)
                val e = state.expand.value
                if (visualizer) {
                    drawRingBars(geometry, waveSec, e, playing = live && playing)
                }
                val at = when {
                    state.scrubMs >= 0L -> state.scrubMs
                    live -> position.positionMs()
                    else -> (currentDuration * 0.38f).toLong()
                }
                drawRingSeekArc(
                    g = geometry,
                    e = e,
                    fraction = if (currentDuration > 0L) at.toFloat() / currentDuration else 0.38f,
                    positionMs = at,
                    durationMs = currentDuration,
                    measurer = measurer,
                    labelStyle = labelStyle,
                )
            },
    )
}

// ---- Poster --------------------------------------------------------------------------------

private val VisualizerRoom = 54.dp
private val VisualizerRoomSideways = 36.dp
private val RingPush = 34.dp
private val PosterChevron = 43.dp

@Composable
fun PosterPlayerStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    val track = MusicPlayerState.currentTrack
    val artworkUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val title = track?.title?.ifBlank { "No Track Playing" } ?: "Not Playing"
    val artist = track?.artists?.ifBlank { track.album.orEmpty() }.orEmpty()
    val tones = rememberStyleTones(artworkUrl, dynamicColoring = true)
    val r = rememberResponsive()
    val position = rememberLivePosition(animated = !previewMode, active = !previewMode)
    val durationMs = rememberDurationMs()
    val lines = rememberStyleLyricsEntries()
    val ring = rememberCoverRingState()
    val density = LocalDensity.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    var visualizer by remember(settingsState.posterVisualizer) { mutableStateOf(settingsState.posterVisualizer) }
    var menuOpen by remember { mutableStateOf(false) }

    StyleStage(
        tones = tones,
        background = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tones.remaining)
                    .drawBehind {
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(tones.played.copy(alpha = 0.85f), tones.remaining.copy(alpha = 0.95f), Color(0xFF0A0A0D)),
                                center = Offset(size.width * 0.25f, size.height * 0.25f),
                                radius = size.maxDimension * 1.15f,
                            ),
                        )
                    },
            )
        },
        modifier = modifier.styleSongGestures(
            enabled = !previewMode,
            interactive = { !menuOpen && !previewMode },
        ),
    ) { landscape ->
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val pillsWidth = 59.dp
        val liked = track != null && MusicPlayerState.isFavorite(track.id)
        val playing = MusicPlayerState.isPlaying

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val w = maxWidth
            val h = maxHeight
            val tablet = w >= 600.dp

            if (!landscape) {
                val posterW = if (tablet) minOf(w, h * 0.48f) else w
                CirclePosterCover(
                    url = artworkUrl,
                    center = Offset(0.13f, 0.06f),
                    radius = 1.14f,
                    unit = posterW,
                    modifier = Modifier.fillMaxWidth().height(posterW * 1.22f),
                )
                val bottomPad = navBottom + 28.dp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = (posterW * 1.24f).coerceAtMost(h * 0.58f) + (if (visualizer) VisualizerRoom else 0.dp),
                            start = 28.dp,
                            end = 22.dp + pillsWidth + 16.dp,
                            bottom = bottomPad,
                        ),
                ) {
                    Column(Modifier.fillMaxSize()) {
                        PosterTextBlock(
                            lines = lines,
                            position = rememberLyricsPosition(position),
                            title = title,
                            artist = artist,
                            tones = tones,
                            r = r,
                            baseSize = r.sp(0.115f, 32f, 52f),
                            gap = 12.dp,
                            replaceOriginal = settingsState.lyricsReplaceOriginal,
                            push = { Offset(0f, ring.expand.value * with(density) { RingPush.toPx() }) },
                        )
                    }
                }
                val wPx = with(density) { posterW.toPx() }
                CoverRing(
                    state = ring,
                    circle = RingCircle(Offset(0.13f * wPx, 0.06f * wPx), 1.14f * wPx),
                    visualizer = visualizer,
                    live = !previewMode,
                    position = position,
                    durationMs = durationMs,
                    modifier = Modifier.fillMaxSize(),
                )
                PosterPillStack(
                    liked = liked,
                    playing = playing,
                    horizontal = false,
                    onToggleLike = { track?.let { MusicPlayerState.toggleFavorite(it) } },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 22.dp, bottom = bottomPad),
                )
                if (!previewMode) {
                    StyleMenu(
                        open = menuOpen,
                        onOpenChange = { menuOpen = it },
                        tones = tones,
                        actions = actions,
                        atBottom = false,
                        end = 22.dp,
                        edge = statusTop + 14.dp,
                        buttonSize = PosterChevron,
                        pill = true,
                        extras = listOf(
                            StyleMenuExtra(
                                label = "Visualizer",
                                icon = Icons.Rounded.Equalizer,
                                active = visualizer,
                                keepsOpen = true,
                            ) {
                                visualizer = !visualizer
                                SettingsStore.setBoolean(context, SettingsStore.KEY_POSTER_VISUALIZER, visualizer)
                            },
                        ),
                    )
                }
            } else {
                val posterH = if (tablet) minOf(h, w * 0.45f) else h
                CirclePosterCover(
                    url = artworkUrl,
                    center = Offset(0.04f, 0.30f),
                    radius = 0.953f,
                    unit = posterH,
                    modifier = Modifier.fillMaxHeight().width(posterH),
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(
                            start = maxOf(posterH * 1.08f, w * 0.50f) + (if (visualizer) VisualizerRoomSideways else 0.dp),
                            end = 24.dp,
                            top = statusTop + 16.dp + PosterChevron + 16.dp,
                            bottom = navBottom + 20.dp,
                        ),
                ) {
                    Column(Modifier.fillMaxHeight()) {
                        PosterTextBlock(
                            lines = lines,
                            position = rememberLyricsPosition(position),
                            title = title,
                            artist = artist,
                            tones = tones,
                            r = r,
                            baseSize = r.sp(0.092f, 26f, 44f),
                            gap = 8.dp,
                            replaceOriginal = settingsState.lyricsReplaceOriginal,
                            push = { Offset(ring.expand.value * with(density) { RingPush.toPx() }, 0f) },
                        )
                    }
                }
                val hPx = with(density) { posterH.toPx() }
                CoverRing(
                    state = ring,
                    circle = RingCircle(Offset(0.04f * hPx, 0.30f * hPx), 0.953f * hPx),
                    visualizer = visualizer,
                    live = !previewMode,
                    position = position,
                    durationMs = durationMs,
                    side = RingSide.Right,
                    modifier = Modifier.fillMaxSize(),
                )
                PosterPillStack(
                    liked = liked,
                    playing = playing,
                    horizontal = true,
                    onToggleLike = { track?.let { MusicPlayerState.toggleFavorite(it) } },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = statusTop + 14.dp, end = 22.dp + PosterChevron + 10.dp),
                )
                if (!previewMode) {
                    StyleMenu(
                        open = menuOpen,
                        onOpenChange = { menuOpen = it },
                        tones = tones,
                        actions = actions,
                        atBottom = false,
                        end = 22.dp,
                        edge = statusTop + 14.dp,
                        buttonSize = PosterChevron,
                        pill = true,
                        extras = listOf(
                            StyleMenuExtra(
                                label = "Visualizer",
                                icon = Icons.Rounded.Equalizer,
                                active = visualizer,
                                keepsOpen = true,
                            ) {
                                visualizer = !visualizer
                                SettingsStore.setBoolean(context, SettingsStore.KEY_POSTER_VISUALIZER, visualizer)
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun PosterPillStack(
    liked: Boolean,
    playing: Boolean,
    horizontal: Boolean,
    onToggleLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content: @Composable () -> Unit = {
        PosterPill {
            PressScaleIconButton(
                icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                tint = if (liked) Color(0xFFFF375F) else Color.White.copy(alpha = 0.88f),
                onClick = onToggleLike,
                iconSize = 20.dp,
            )
        }
        PosterPill {
            PressScaleIconButton(
                icon = Icons.Rounded.SkipPrevious,
                tint = Color.White,
                onClick = { MusicPlayerState.skipPrevious() },
                iconSize = 24.dp,
            )
        }
        PosterPill {
            PressScaleIconButton(
                icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                tint = Color.White,
                onClick = { MusicPlayerState.togglePlayPause() },
                iconSize = 26.dp,
            )
        }
        PosterPill {
            PressScaleIconButton(
                icon = Icons.Rounded.SkipNext,
                tint = Color.White,
                onClick = { MusicPlayerState.skipNext() },
                iconSize = 24.dp,
            )
        }
    }
    if (horizontal) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) { content() }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) { content() }
    }
}

@Composable
private fun PosterPill(content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 59.dp, height = 42.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.09f)),
    ) {
        content()
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.PosterTextBlock(
    lines: List<com.darkxvenom.itune.ui.player.AirBeatsLyricsEntry>,
    position: LivePosition,
    title: String,
    artist: String,
    tones: StyleTones,
    r: Responsive,
    baseSize: TextUnit,
    gap: Dp,
    replaceOriginal: Boolean = false,
    push: () -> Offset,
) {
    val hasLyrics = lines.isNotEmpty()
    val found = remember { Animatable(if (hasLyrics) 1f else 0f) }
    LaunchedEffect(hasLyrics) {
        found.animateTo(
            targetValue = if (hasLyrics) 1f else 0f,
            animationSpec = tween(760, easing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)),
        )
    }
    val titleShown by remember { derivedStateOf { found.value < 0.999f } }
    val places = remember { arrayOfNulls<LayoutCoordinates>(3) }
    val smallTitle = r.sp(0.05f, 17f, 22f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .graphicsLayer {
                val o = push()
                translationX = o.x
                translationY = o.y
            }
            .onPlaced { places[0] = it },
    ) {
        if (hasLyrics) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val f = found.value
                        if (f < 0.999f) alpha = ((f - 0.25f) / 0.75f).coerceIn(0f, 1f)
                    },
            ) {
                ExpressiveLyrics(
                    lines = lines,
                    position = position,
                    color = tones.ink,
                    baseSize = baseSize,
                    replaceOriginal = replaceOriginal,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (titleShown) {
            Box(
                modifier = Modifier
                    .onPlaced { places[1] = it }
                    .graphicsLayer {
                        val f = found.value
                        val column = places[0]
                        val from = places[1]
                        val to = places[2]
                        if (f > 0.0005f && column != null && from != null && to != null &&
                            column.isAttached && from.isAttached && to.isAttached
                        ) {
                            val a = column.localPositionOf(from, Offset.Zero)
                            val b = column.localPositionOf(to, Offset.Zero)
                            translationX = (b.x - a.x) * f
                            translationY = (b.y - a.y) * f
                        }
                        val s = 1f + (smallTitle.value / baseSize.value - 1f) * f
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = 1f - ((f - 0.6f) / 0.35f).coerceIn(0f, 1f)
                    },
            ) {
                ExpressiveTitle(text = title, baseSize = baseSize, color = tones.ink)
            }
        }
    }
    Spacer(Modifier.height(gap))
    if (artist.isNotBlank()) {
        Text(
            text = artist,
            color = tones.inkSoft,
            style = posterType(r.sp(0.034f, 12f, 15f), FontWeight.SemiBold),
            maxLines = 1,
            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
        )
    }
    Spacer(Modifier.height(3.dp))
    Text(
        text = title,
        color = tones.inkSoft,
        style = posterType(smallTitle, FontWeight.Bold),
        maxLines = 1,
        modifier = Modifier
            .onPlaced { places[2] = it }
            .graphicsLayer { alpha = ((found.value - 0.6f) / 0.4f).coerceIn(0f, 1f) }
            .basicMarquee(iterations = Int.MAX_VALUE),
    )
}

@Composable
private fun CirclePosterCover(
    url: String?,
    center: Offset,
    radius: Float,
    unit: Dp,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val unitPx = with(density) { unit.toPx() }
    val c = Offset(center.x * unitPx, center.y * unitPx)
    val r = radius * unitPx
    val shape = remember(c, r) {
        GenericShape { _, _ -> addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r)) }
    }
    Box(
        modifier = modifier.drawBehind {
            drawCircle(
                brush = Brush.radialGradient(
                    0.9f to Color.Black.copy(alpha = 0.22f),
                    1f to Color.Transparent,
                    center = c + Offset(0f, 10.dp.toPx()),
                    radius = r * 1.06f,
                ),
                radius = r * 1.06f,
                center = c + Offset(0f, 10.dp.toPx()),
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(Color.White.copy(alpha = 0.06f))
                .drawWithContent {
                    drawContent()
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.82f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.28f),
                            center = c,
                            radius = r,
                        ),
                        radius = r,
                        center = c,
                    )
                },
        ) {
            if (!url.isNullOrBlank()) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

// ---- Timeline & Lyrics Stage ---------------------------------------------------------------

@Composable
fun TimelinePlayerStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val track = MusicPlayerState.currentTrack
    val artworkUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val title = track?.title?.ifBlank { "No Track Playing" } ?: "Not Playing"
    val artist = track?.artists?.ifBlank { track.album.orEmpty() }.orEmpty()
    val tones = rememberStyleTones(artworkUrl, dynamicColoring = true)
    val position = rememberLivePosition(animated = !previewMode, active = !previewMode)
    val r = rememberResponsive()
    val icon = r.dp(0.15f, 48.dp, 68.dp)
    val durationMs = rememberDurationMs()
    var menuOpen by remember { mutableStateOf(false) }

    StyleStage(
        tones = tones,
        modifier = modifier.styleSongGestures(
            enabled = !previewMode,
            interactive = { !menuOpen && !previewMode },
        ),
    ) { landscape ->
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        RidingTimes(
            tones = tones,
            position = position,
            duration = durationMs,
            landscape = landscape,
            topInset = statusTop,
            bottomInset = navBottom,
            topReserve = if (landscape) 0.dp else 20.dp + icon + 14.dp,
        ) {
            Row(
                modifier = Modifier
                    .padding(start = 22.dp, top = statusTop + 20.dp, end = 72.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (landscape) icon * 0.86f else icon)
                        .clip(RoundedCornerShape(icon * 0.24f))
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    if (!artworkUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = artworkUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = tones.ink,
                        fontFamily = SFProDisplay,
                        fontSize = r.sp(0.042f, 14f, 18f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (artist.isNotBlank()) {
                        Text(
                            text = artist,
                            color = tones.inkSoft,
                            fontFamily = SFProDisplay,
                            fontSize = r.sp(0.035f, 12f, 16f),
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            SplitStyleControls(
                tones = tones,
                landscape = landscape,
                topInset = statusTop,
                bottomInset = navBottom,
                menuOpen = menuOpen,
                setMenuOpen = { menuOpen = it },
                actions = actions,
                previewMode = previewMode,
                menuTop = statusTop + 20.dp + (icon - r.dp(0.078f, 28.dp, 40.dp)) / 2f,
            )
        }
    }
}

@Composable
fun LyricsStagePlayerStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val track = MusicPlayerState.currentTrack
    val artworkUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val title = track?.title?.ifBlank { "No Track Playing" } ?: "Not Playing"
    val tones = rememberStyleTones(artworkUrl, dynamicColoring = true)
    val position = rememberLivePosition(animated = !previewMode, active = !previewMode)
    val lyricsPosition = rememberLyricsPosition(position)
    val r = rememberResponsive()
    val durationMs = rememberDurationMs()
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val lines = rememberStyleLyricsEntries()
    var menuOpen by remember { mutableStateOf(false) }

    StyleStage(
        tones = tones,
        modifier = modifier.styleSongGestures(
            enabled = !previewMode,
            interactive = { !menuOpen && !previewMode },
        ),
    ) { landscape ->
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val lyricHeight = if (landscape) maxHeight * 0.54f else maxHeight * 0.34f
            RidingTimes(
                tones = tones,
                position = position,
                duration = durationMs,
                landscape = landscape,
                topInset = statusTop,
                bottomInset = navBottom,
                topReserve = if (landscape) 0.dp else 18.dp + lyricHeight + 8.dp,
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 24.dp, top = statusTop + 18.dp, end = 64.dp)
                        .fillMaxWidth()
                        .height(lyricHeight),
                ) {
                    if (lines.isEmpty()) {
                        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                            ExpressiveTitle(
                                text = title,
                                baseSize = r.sp(0.112f, 32f, 54f),
                                color = tones.ink.copy(alpha = 0.65f),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "No synced lyrics",
                                color = tones.inkSoft,
                                fontFamily = SFProDisplay,
                                fontSize = r.sp(0.034f, 12f, 15f),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    } else {
                        ExpressiveLyrics(
                            lines = lines,
                            position = lyricsPosition,
                            color = tones.ink,
                            baseSize = if (landscape) r.sp(0.092f, 26f, 44f) else r.sp(0.114f, 32f, 52f),
                            replaceOriginal = settingsState.lyricsReplaceOriginal,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                SplitStyleControls(
                    tones = tones,
                    landscape = landscape,
                    topInset = statusTop,
                    bottomInset = navBottom,
                    menuOpen = menuOpen,
                    setMenuOpen = { menuOpen = it },
                    actions = actions,
                    previewMode = previewMode,
                    menuTop = statusTop + 20.dp,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.SplitStyleControls(
    tones: StyleTones,
    landscape: Boolean,
    topInset: Dp,
    bottomInset: Dp,
    menuOpen: Boolean,
    setMenuOpen: (Boolean) -> Unit,
    actions: StyleActions,
    previewMode: Boolean,
    menuTop: Dp,
) {
    val circle = rememberResponsive().dp(0.078f, 28.dp, 40.dp)
    if (landscape) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = bottomInset + 20.dp),
        ) {
            TransportCircles(tones = tones, vertical = true, size = circle)
        }
    } else {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomInset + 28.dp),
        ) {
            TransportCircles(tones = tones, size = circle)
        }
    }
    if (!previewMode) {
        StyleMenu(
            open = menuOpen,
            onOpenChange = setMenuOpen,
            tones = tones,
            actions = actions,
            atBottom = false,
            end = 22.dp,
            edge = if (landscape) topInset + 18.dp else menuTop,
            buttonSize = circle,
        )
    }
}

@Composable
private fun RidingTimes(
    tones: StyleTones,
    position: LivePosition,
    duration: Long,
    landscape: Boolean,
    topInset: Dp,
    bottomInset: Dp,
    topReserve: Dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val total = makeStyleTimeString(duration)
    val circle = rememberResponsive().dp(0.078f, 28.dp, 40.dp)
    val timeStyle = posterType(rememberResponsive().sp(0.185f, 54f, 92f), FontWeight.Bold)
    val timeWidthPx = remember(total, timeStyle) { measurer.measure(total, timeStyle).size.width.toFloat() }
    val timeHeightPx = remember(timeStyle) { measurer.measure("0:00", timeStyle).size.height.toFloat() }
    val fraction = { (position.positionMs().toFloat() / duration).coerceIn(0f, 1f) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val (lo, hi) = with(density) {
            if (!landscape) {
                val top = (topInset + topReserve).toPx() + timeHeightPx
                val bottom = hPx - (bottomInset + 28.dp + circle + 18.dp).toPx() - timeHeightPx
                top to bottom.coerceAtLeast(top)
            } else {
                val left = 22.dp.toPx() + timeWidthPx + 10.dp.toPx()
                val right = wPx - (22.dp + circle + 22.dp).toPx() - timeWidthPx - 10.dp.toPx()
                left to right.coerceAtLeast(left)
            }
        }
        val linePx = { lo + (hi - lo) * fraction() }
        ReportSplit(landscape) { linePx() / (if (landscape) wPx else hPx) }
        Box(modifier = Modifier.fillMaxSize()) {
            val gapPx = with(density) { 6.dp.toPx() }
            val startPx = with(density) { 24.dp.toPx() }
            val bottomPx = with(density) { (bottomInset + 16.dp).toPx() }
            PlayedTimeText(
                position = position,
                color = tones.ink,
                style = timeStyle,
                modifier = Modifier.layout { measurable, constraints ->
                    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        if (!landscape) {
                            p.place(startPx.toInt(), (linePx() - p.height - gapPx * 0.3f).toInt())
                        } else {
                            p.place((linePx() - p.width - gapPx * 1.6f).toInt(), (hPx - bottomPx - p.height).toInt())
                        }
                    }
                },
            )
            Text(
                text = total,
                color = tones.ink.copy(alpha = 0.78f),
                style = timeStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.layout { measurable, constraints ->
                    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        if (!landscape) {
                            p.place(startPx.toInt(), (linePx() + gapPx * 0.6f).toInt())
                        } else {
                            p.place((linePx() + gapPx * 1.6f).toInt(), (hPx - bottomPx - p.height).toInt())
                        }
                    }
                },
            )
            content()
        }
    }
}

@Composable
internal fun PlayedTimeText(
    position: LivePosition,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val seconds = rememberPlayedSeconds(position)
    Text(
        text = makeStyleTimeString(seconds * 1_000L),
        color = color,
        style = style,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}
