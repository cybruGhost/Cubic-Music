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

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.PixelCopy
import android.view.Window
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import com.darkxvenom.itune.ui.player.studio.FlagshipStudioMenuAction
import com.darkxvenom.itune.ui.player.studio.SeekBarStyle
import com.darkxvenom.itune.ui.player.studio.SeekBarTrack
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.AudioDownloader
import com.darkxvenom.itune.backend.LyricsLine
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.backend.lyrics.LyricsTranslationHelper
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.artist.components.ExplicitBadge
import com.darkxvenom.itune.ui.player.AirBeatsWordTimestamp
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.styles.AppleKaraokeSweepText
import com.darkxvenom.itune.ui.player.styles.makeStyleTimeString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

internal val FlagshipHorizontalPadding = 32.dp
internal val FlagshipControlsDrawShift = 64.dp
internal val FlagshipHeaderArtSize = 60.dp
internal val FlagshipHeaderArtX = 36.dp
internal val FlagshipHeaderArtTopFromStatus = 28.dp

private val SeekBarExpandSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 520f)
private val SeekStretchMax = 26.dp
private val SeekStretchBack = spring<Float>(dampingRatio = 0.45f, stiffness = 420f)
private val TimeDrop = 4.dp
private const val TimeGrow = 0.10f
private const val TimeRestAlpha = 0.65f
private const val SeekLandedMs = 1_500L
private const val SeekGiveUpMs = 1_500L

private val VolumeRestHeight = 6.5.dp
private val VolumeHeldHeight = 12.dp
private val VolumeStretchMax = 26.dp

private val SeekRestHeight = 7.dp
private val SeekHeldHeight = 14.dp

internal fun flagshipRubberBand(over: Float, reach: Float): Float {
    if (over == 0f || reach <= 0f) return 0f
    return (0.55f * over * reach) / (reach + 0.55f * abs(over))
}

@Composable
private fun rememberPressScale(
    source: MutableInteractionSource,
    pressedScale: Float = 0.88f,
): State<Float> {
    val pressed by source.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 540f),
        label = "flagshipPressScale",
    )
}

// ---------------------------------------------------------------------------
// 1. Exact Transport Shapes & Animated Glyphs
// ---------------------------------------------------------------------------

internal class FlagshipTransportShapes(
    val play: Path,
    val playSize: Size,
    val skip: Path,
    val skipSize: Size,
    val pairWidth: Float,
)

private const val PlayLargePath =
    "M501.5 62.3135C515.5 70.3964 515.5 90.6036 501.5 98.6865L424.25 143.287C410.25 151.37 392.75 141.266 392.75 125.1L392.75 35.8997C392.75 19.7339 410.25 9.63025 424.25 17.7132L501.5 62.3135Z"
private const val SkipLargePath =
    "M845.767 68.4406C854.832 74.36 854.832 87.64 845.767 93.5594L779.451 136.864C769.474 143.379 756.25 136.22 756.25 124.304L756.25 37.6958C756.25 25.78 769.474 18.6214 779.451 25.1364L845.767 68.4406Z"

private const val PlaySmallPath =
    "M135.813 83.5862C143.862 88.1954 143.862 99.8046 135.813 104.414L81.2127 135.676C73.2128 140.257 63.25 134.481 63.25 125.263L63.25 62.7373C63.25 53.5188 73.2128 47.7429 81.2127 52.3235L135.813 83.5862Z"
private const val SkipSmallPath =
    "M180.193 85.6294C186.232 89.5762 186.232 98.4238 180.193 102.371L128.971 135.85C122.32 140.197 113.5 135.425 113.5 127.479L113.5 60.521C113.5 52.5752 122.32 47.8032 128.971 52.1504L180.193 85.6294Z"

@Composable
internal fun rememberFlagshipTransportShapes(small: Boolean = false): FlagshipTransportShapes = remember(small) {
    if (!small) {
        val play = PathParser().parsePathString(PlayLargePath).toPath().apply {
            translate(Offset(-392.75f, -14.87f))
        }
        val skip = PathParser().parsePathString(SkipLargePath).toPath().apply {
            translate(Offset(-756.25f, -22.67f))
        }
        FlagshipTransportShapes(
            play = play,
            playSize = Size(119.25f, 131.26f),
            skip = skip,
            skipSize = Size(96.32f, 116.66f),
            pairWidth = 157.32f,
        )
    } else {
        val play = PathParser().parsePathString(PlaySmallPath).toPath().apply {
            translate(Offset(-63.25f, -50.719f))
        }
        val skip = PathParser().parsePathString(SkipSmallPath).toPath().apply {
            translate(Offset(-113.5f, -50.504f))
        }
        FlagshipTransportShapes(
            play = play,
            playSize = Size(78.6f, 86.561f),
            skip = skip,
            skipSize = Size(71.222f, 86.991f),
            pairWidth = 117.5f,
        )
    }
}

@Stable
internal class FlagshipPlayGlyphState(playing: Boolean) {
    val morph = Animatable(if (playing) 1f else 0f)
    val squash = Animatable(1f)
}

@Composable
internal fun rememberFlagshipPlayGlyph(playing: Boolean): FlagshipPlayGlyphState {
    val state = remember { FlagshipPlayGlyphState(playing) }
    LaunchedEffect(playing) {
        launch {
            state.morph.animateTo(
                targetValue = if (playing) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
            )
        }
        launch {
            state.squash.snapTo(0.84f)
            state.squash.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.50f, stiffness = 420f),
            )
        }
    }
    return state
}

internal fun DrawScope.drawFlagshipPlayGlyph(
    shapes: FlagshipTransportShapes,
    state: FlagshipPlayGlyphState,
    unit: Float,
    color: Color,
) {
    val m = state.morph.value.coerceIn(0f, 1f)
    val sq = state.squash.value
    val pw = shapes.playSize.width * unit
    val ph = shapes.playSize.height * unit
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f

    // Play triangle (fades & squashes out during m: 0 -> 0.55)
    val playAlpha = (1f - m / 0.55f).coerceIn(0f, 1f)
    if (playAlpha > 0.01f) {
        val sx = sq * (1f - 0.25f * m)
        val sy = sq * (1f + 0.06f * m)
        // Optical nudge slightly right for centered triangle perception
        val opticalX = pw * 0.04f * (1f - m)
        withTransform({
            translate(cx - pw * 0.5f + opticalX, cy - ph * 0.5f)
            scale(sx, sy, Offset(pw * 0.5f, ph * 0.5f))
            scale(unit, unit, Offset.Zero)
        }) {
            drawPath(shapes.play, color = color, alpha = playAlpha)
        }
    }

    // Two rounded pill Pause bars (morphs/pops in during m: 0.30 -> 1.0)
    val pauseAlpha = ((m - 0.25f) / 0.75f).coerceIn(0f, 1f)
    if (pauseAlpha > 0.01f) {
        val barW = ph * 0.27f
        val barH = ph * 0.90f
        val barGap = ph * 0.20f
        val totalW = barW * 2f + barGap
        val leftX = cx - totalW * 0.5f
        val topY = cy - barH * 0.5f
        val radius = CornerRadius(barW * 0.45f, barW * 0.45f)
        val barScaleX = (0.70f + 0.30f * pauseAlpha) * sq
        val barScaleY = (0.78f + 0.22f * pauseAlpha) * sq
        withTransform({
            scale(barScaleX, barScaleY, Offset(cx, cy))
        }) {
            drawRoundRect(
                color = color.copy(alpha = color.alpha * pauseAlpha),
                topLeft = Offset(leftX, topY),
                size = Size(barW, barH),
                cornerRadius = radius,
            )
            drawRoundRect(
                color = color.copy(alpha = color.alpha * pauseAlpha),
                topLeft = Offset(leftX + barW + barGap, topY),
                size = Size(barW, barH),
                cornerRadius = radius,
            )
        }
    }
}

@Stable
internal class FlagshipSkipCycleState {
    private val anim = Animatable(0f)

    fun phase(): Float = anim.value

    suspend fun trigger() {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
        )
        anim.snapTo(0f)
    }
}

internal fun DrawScope.drawFlagshipSkipGlyph(
    shapes: FlagshipTransportShapes,
    phase: Float,
    unit: Float,
    color: Color,
    backwards: Boolean,
) {
    val pairW = shapes.pairWidth * unit
    val singleW = shapes.skipSize.width * unit
    val singleH = shapes.skipSize.height * unit
    val step = pairW - singleW
    val p = phase.coerceIn(0f, 1f)
    val startX = (size.width - pairW) * 0.5f
    val topY = (size.height - singleH) * 0.5f

    withTransform({
        if (backwards) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(size.width * 0.5f, size.height * 0.5f))
        }
    }) {
        // Incoming trailing triangle (-1 -> 0)
        if (p > 0.01f) {
            val s = p
            val x = startX - step * (1f - p)
            drawScaledTriangle(shapes, x, topY, singleW, singleH, unit, color, s, alpha = p)
        }
        // First triangle -> moves into second position
        drawScaledTriangle(shapes, startX + step * p, topY, singleW, singleH, unit, color, 1f, alpha = 1f)
        // Outgoing second triangle -> shrinks and fades ahead
        val outScale = 1f - 0.65f * p
        val outAlpha = (1f - p).coerceIn(0f, 1f)
        if (outAlpha > 0.01f) {
            drawScaledTriangle(shapes, startX + step + step * p, topY, singleW, singleH, unit, color, outScale, alpha = outAlpha)
        }
    }
}

private fun DrawScope.drawScaledTriangle(
    shapes: FlagshipTransportShapes,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    unit: Float,
    color: Color,
    scaleFactor: Float,
    alpha: Float,
) {
    withTransform({
        scale(scaleFactor, scaleFactor, Offset(x + w * 0.5f, y + h * 0.5f))
        translate(x, y)
        scale(unit, unit, Offset.Zero)
    }) {
        drawPath(shapes.skip, color = color, alpha = alpha)
    }
}

@Composable
internal fun FlagshipPlayGlyph(
    playing: Boolean,
    color: Color,
    height: Dp,
    small: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shapes = rememberFlagshipTransportShapes(small = small)
    val glyph = rememberFlagshipPlayGlyph(playing)
    Spacer(
        modifier = modifier
            .size(height)
            .drawBehind {
                drawFlagshipPlayGlyph(shapes, glyph, size.height / shapes.playSize.height, color)
            },
    )
}

@Composable
internal fun FlagshipSkipGlyph(
    cycle: FlagshipSkipCycleState,
    backwards: Boolean,
    color: Color,
    width: Dp,
    small: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shapes = rememberFlagshipTransportShapes(small = small)
    Spacer(
        modifier = modifier
            .size(width, width * (shapes.skipSize.height / shapes.pairWidth))
            .drawBehind {
                drawFlagshipSkipGlyph(shapes, cycle.phase(), size.width / shapes.pairWidth, color, backwards)
            },
    )
}

// ---------------------------------------------------------------------------
// 2. Exact Flagship Transport Row (THREE / TEN_SECONDS / QUEUE_REPEAT)
// ---------------------------------------------------------------------------

@Composable
internal fun FlagshipTransportRow(
    layoutMode: String,
    isPlaying: Boolean,
    isLoading: Boolean,
    playbackState: Int,
    repeatMode: Int,
    queueOpen: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekByMs: (Long) -> Unit,
    onToggleQueue: () -> Unit,
    onToggleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val fiveButtons = layoutMode != SettingsStore.FLAGSHIP_TRANSPORT_THREE
    val prevCycle = remember { FlagshipSkipCycleState() }
    val nextCycle = remember { FlagshipSkipCycleState() }

    if (!fiveButtons) {
        // THREE layout: large Prev | large Play/Pause | large Next
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = FlagshipHorizontalPadding),
        ) {
            FlagshipSkipButton(
                cycle = prevCycle,
                backwards = true,
                width = 52.dp,
                small = false,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    scope.launch { prevCycle.trigger() }
                    onPrevious()
                },
                onFastHoldStart = { MusicPlayerState.startFastHold() },
                onFastHoldEnd = { MusicPlayerState.endFastHold() },
            )

            FlagshipCenterPlayButton(
                isPlaying = isPlaying,
                isLoading = isLoading,
                playbackState = playbackState,
                smallCircle = false,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    onPlayPause()
                },
            )

            FlagshipSkipButton(
                cycle = nextCycle,
                backwards = false,
                width = 52.dp,
                small = false,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    scope.launch { nextCycle.trigger() }
                    onNext()
                },
                onFastHoldStart = { MusicPlayerState.startFastHold() },
                onFastHoldEnd = { MusicPlayerState.endFastHold() },
            )
        }
    } else {
        // 5-button layout (TEN_SECONDS or QUEUE_REPEAT):
        // SideLeft | SmallPrev | White Circle Play/Pause | SmallNext | SideRight
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = FlagshipHorizontalPadding - 4.dp),
        ) {
            if (layoutMode == SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC) {
                FlagshipTenSecondsButton(
                    backwards = true,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSeekByMs(-10_000L)
                    },
                )
            } else {
                FlagshipQueueToggleButton(
                    active = queueOpen,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onToggleQueue()
                    },
                )
            }

            FlagshipSkipButton(
                cycle = prevCycle,
                backwards = true,
                width = 38.dp,
                small = true,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    scope.launch { prevCycle.trigger() }
                    onPrevious()
                },
                onFastHoldStart = { MusicPlayerState.startFastHold() },
                onFastHoldEnd = { MusicPlayerState.endFastHold() },
            )

            FlagshipCenterPlayButton(
                isPlaying = isPlaying,
                isLoading = isLoading,
                playbackState = playbackState,
                smallCircle = true,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    onPlayPause()
                },
            )

            FlagshipSkipButton(
                cycle = nextCycle,
                backwards = false,
                width = 38.dp,
                small = true,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    scope.launch { nextCycle.trigger() }
                    onNext()
                },
                onFastHoldStart = { MusicPlayerState.startFastHold() },
                onFastHoldEnd = { MusicPlayerState.endFastHold() },
            )

            if (layoutMode == SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC) {
                FlagshipTenSecondsButton(
                    backwards = false,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSeekByMs(10_000L)
                    },
                )
            } else {
                FlagshipRepeatToggleButton(
                    repeatMode = repeatMode,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onToggleRepeat()
                    },
                )
            }
        }
    }
}

@Composable
private fun FlagshipCenterPlayButton(
    isPlaying: Boolean,
    isLoading: Boolean,
    playbackState: Int,
    smallCircle: Boolean,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(source, pressedScale = 0.86f)
    val buttonSize = if (smallCircle) 66.dp else 74.dp
    val glyphHeight = if (smallCircle) 29.dp else 48.dp
    val glyphTint = if (smallCircle) Color.Black else Color.White

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(buttonSize)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(
                if (smallCircle) {
                    Modifier.clip(CircleShape).background(Color.White)
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick,
            )
            .semantics {
                contentDescription = if (isPlaying) "Pause" else "Play"
                role = Role.Button
            },
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator(
                    color = glyphTint,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(if (smallCircle) 24.dp else 32.dp),
                )
            }
            playbackState == Player.STATE_ENDED && !isPlaying -> {
                Image(
                    painter = painterResource(R.drawable.flagship_replay),
                    contentDescription = "Replay",
                    colorFilter = ColorFilter.tint(glyphTint),
                    modifier = Modifier.size(if (smallCircle) 30.dp else 44.dp),
                )
            }
            else -> {
                FlagshipPlayGlyph(
                    playing = isPlaying,
                    color = glyphTint,
                    height = glyphHeight,
                    small = smallCircle,
                )
            }
        }
    }
}

@Composable
private fun FlagshipSkipButton(
    cycle: FlagshipSkipCycleState,
    backwards: Boolean,
    width: Dp,
    small: Boolean,
    onClick: () -> Unit,
    onFastHoldStart: () -> Unit,
    onFastHoldEnd: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(source, pressedScale = 0.85f)
    val tapHandler by rememberUpdatedState(onClick)
    val holdStart by rememberUpdatedState(onFastHoldStart)
    val holdEnd by rememberUpdatedState(onFastHoldEnd)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = if (small) 52.dp else 68.dp, height = 56.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tapHandler() },
                    onLongPress = {
                        if (!backwards) holdStart()
                    },
                    onPress = {
                        val released = tryAwaitRelease()
                        if (!backwards && released) holdEnd()
                    },
                )
            }
            .semantics {
                contentDescription = if (backwards) "Previous" else "Next"
                role = Role.Button
            },
    ) {
        FlagshipSkipGlyph(
            cycle = cycle,
            backwards = backwards,
            color = Color.White,
            width = width,
            small = small,
        )
    }
}

@Composable
private fun FlagshipTenSecondsButton(
    backwards: Boolean,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(source, pressedScale = 0.84f)
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                rotationZ = spin.value * (if (backwards) -32f else 32f)
            }
            .clickable(interactionSource = source, indication = null) {
                onClick()
                scope.launch {
                    spin.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
                    spin.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 280f))
                }
            },
    ) {
        Image(
            painter = painterResource(R.drawable.flagship_ten_seconds),
            contentDescription = if (backwards) "Rewind 10 seconds" else "Forward 10 seconds",
            colorFilter = ColorFilter.tint(Color.White),
            modifier = Modifier
                .size(28.dp)
                .graphicsLayer {
                    if (backwards) scaleX = -1f
                },
        )
    }
}

@Composable
private fun FlagshipQueueToggleButton(
    active: Boolean,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(source, pressedScale = 0.84f)
    val lit by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(200),
        label = "flagshipQueueLit",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(interactionSource = source, indication = null, onClick = onClick),
    ) {
        Image(
            painter = painterResource(R.drawable.flagship_queue),
            contentDescription = "Queue",
            colorFilter = ColorFilter.tint(Color.White),
            modifier = Modifier.size(22.dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = (-4).dp)
                .size(4.dp)
                .graphicsLayer {
                    alpha = lit
                    scaleX = lit
                    scaleY = lit
                }
                .background(Color.White, CircleShape),
        )
    }
}

@Composable
private fun FlagshipRepeatToggleButton(
    repeatMode: Int,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressScale by rememberPressScale(source, pressedScale = 0.84f)
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val active = repeatMode != Player.REPEAT_MODE_OFF
    val lit by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(200),
        label = "flagshipRepeatLit",
    )
    val isOne by animateFloatAsState(
        targetValue = if (repeatMode == Player.REPEAT_MODE_ONE) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 520f),
        label = "flagshipRepeatOne",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(interactionSource = source, indication = null) {
                onClick()
                scope.launch {
                    spin.animateTo(1f, tween(120, easing = FastOutSlowInEasing))
                    spin.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 260f))
                }
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.flagship_repeat),
                contentDescription = "Repeat",
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = spin.value * 28f },
            )
            if (isOne > 0.01f) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 4.dp)
                        .size(13.dp)
                        .graphicsLayer {
                            val s = isOne.coerceIn(0f, 1.2f)
                            alpha = s.coerceIn(0f, 1f)
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(Color.White),
                ) {
                    Text(
                        text = "1",
                        color = Color.Black,
                        fontSize = 8.sp,
                        lineHeight = 8.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = (-4).dp)
                .size(4.dp)
                .graphicsLayer {
                    alpha = lit
                    scaleX = lit
                    scaleY = lit
                }
                .background(Color.White, CircleShape),
        )
    }
}

// ---------------------------------------------------------------------------
// 3. Exact Rubber-Band Seekbar (7.dp -> 14.dp, No Thumb, Clean Timestamps)
// ---------------------------------------------------------------------------

@Composable
internal fun FlagshipProgressSlider(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    seekBarStyle: SeekBarStyle = SeekBarStyle.DEFAULT,
    showEndTimestamp: Boolean = false,
    isPlaying: Boolean = true,
    isLoading: Boolean = false,
    seekBarModifier: Modifier = Modifier,
    endTimeModifier: Modifier = Modifier,
    onSeekBarPlaced: (LayoutCoordinates) -> Unit = {},
    onEndTimePlaced: (LayoutCoordinates) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val safeDuration = durationMs.coerceAtLeast(1L)

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var latchedTargetMs by remember { mutableLongStateOf(-1L) }
    var latchTimeMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(positionMs, latchedTargetMs) {
        if (latchedTargetMs >= 0L) {
            val caughtUp = abs(positionMs - latchedTargetMs) <= SeekLandedMs
            val timedOut = System.currentTimeMillis() - latchTimeMs >= SeekGiveUpMs
            if (caughtUp || timedOut) latchedTargetMs = -1L
        }
    }

    val effectivePosMs = when {
        dragging -> (dragFraction * safeDuration).roundToInt().toLong()
        latchedTargetMs >= 0L -> latchedTargetMs
        else -> positionMs
    }.coerceIn(0L, safeDuration)

    val displayedFraction = (effectivePosMs.toFloat() / safeDuration).coerceIn(0f, 1f)
    val stretch = remember { mutableFloatStateOf(0f) }
    val stretchSettle = remember { arrayOfNulls<Job>(1) }
    val draggedState = remember { derivedStateOf { dragging } }

    val expand by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = SeekBarExpandSpring,
        label = "flagshipSeekExpand",
    )

    val elapsedText = makeStyleTimeString(effectivePosMs)
    val remainingText = if (showEndTimestamp) {
        makeStyleTimeString(safeDuration)
    } else {
        "-${makeStyleTimeString((safeDuration - effectivePosMs).coerceAtLeast(0L))}"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FlagshipHorizontalPadding),
    ) {
        // Seek track with generous vertical touch area
        Box(
            contentAlignment = Alignment.Center,
            modifier = seekBarModifier
                .fillMaxWidth()
                .height(26.dp)
                .onGloballyPositioned(onSeekBarPlaced)
                .seekRubberStretch(stretch, draggedState, stretchSettle, scope)
                .pointerInput(safeDuration) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        stretchSettle[0]?.cancel()
                        dragging = true
                        var prevAtEnd = false
                        fun updateFraction(x: Float) {
                            val f = (x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            dragFraction = f
                            val atEnd = f <= 0.001f || f >= 0.999f
                            if (atEnd && !prevAtEnd) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            prevAtEnd = atEnd
                        }
                        updateFraction(down.position.x)
                        down.consume()

                        var pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            updateFraction(change.position.x)
                            change.consume()
                        }

                        val targetMs = (dragFraction * safeDuration).roundToInt().toLong()
                        latchedTargetMs = targetMs
                        latchTimeMs = System.currentTimeMillis()
                        dragging = false
                        onSeek(targetMs)
                    }
                },
        ) {
            if (seekBarStyle == SeekBarStyle.DEFAULT) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val trackH = SeekRestHeight.toPx() + (SeekHeldHeight.toPx() - SeekRestHeight.toPx()) * expand
                    val top = (size.height - trackH) * 0.5f
                    val corner = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.24f),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, trackH),
                        cornerRadius = corner,
                    )
                    val fillW = (size.width * displayedFraction).coerceIn(0f, size.width)
                    if (fillW > 0.5f) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.72f + 0.28f * expand),
                            topLeft = Offset(0f, top),
                            size = Size(fillW, trackH),
                            cornerRadius = corner,
                        )
                    }
                }
            } else {
                SeekBarTrack(
                    style = seekBarStyle,
                    fractionProvider = { displayedFraction },
                    activeColor = Color.White.copy(alpha = 0.85f + 0.15f * expand),
                    inactiveColor = Color.White.copy(alpha = 0.24f),
                    animateWave = isPlaying,
                    active = dragging,
                    loading = isLoading,
                    expandProvider = { expand },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Clean elapsed / remaining timestamps with NO center badge
        val labelAlpha = TimeRestAlpha + (1f - TimeRestAlpha) * expand
        val labelColor = Color.White.copy(alpha = labelAlpha)
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = elapsedText,
                color = labelColor,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.graphicsLayer {
                    val s = stretch.floatValue
                    if (s < 0f) translationX = s
                    translationY = TimeDrop.toPx() * expand
                    val scale = 1f + TimeGrow * expand
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0.5f)
                },
            )
            Text(
                text = remainingText,
                color = labelColor,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = endTimeModifier
                    .onGloballyPositioned(onEndTimePlaced)
                    .graphicsLayer {
                        val s = stretch.floatValue
                        if (s > 0f) translationX = s
                        translationY = TimeDrop.toPx() * expand
                        val scale = 1f + TimeGrow * expand
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(1f, 0.5f)
                    },
            )
        }
    }
}

private fun Modifier.seekRubberStretch(
    stretch: MutableFloatState,
    dragged: State<Boolean>,
    settle: Array<Job?>,
    scope: CoroutineScope,
): Modifier = this
    .pointerInput(Unit) {
        val reach = SeekStretchMax.toPx()
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            settle[0]?.cancel()
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull() ?: break
                if (!change.pressed) break
                val x = change.position.x
                val over = when {
                    !dragged.value -> 0f
                    x > size.width -> x - size.width
                    x < 0f -> x
                    else -> 0f
                }
                stretch.floatValue = flagshipRubberBand(over, reach)
            }
            val from = stretch.floatValue
            if (from != 0f) {
                settle[0] = scope.launch {
                    animate(from, 0f, animationSpec = SeekStretchBack) { value, _ ->
                        stretch.floatValue = value
                    }
                }
            }
        }
    }
    .graphicsLayer {
        val s = stretch.floatValue
        if (s == 0f || size.width <= 0f) return@graphicsLayer
        val pull = (abs(s) / SeekStretchMax.toPx()).coerceIn(0f, 1f)
        scaleX = (size.width + abs(s)) / size.width
        scaleY = 1f - 0.18f * pull
        transformOrigin = TransformOrigin(if (s > 0f) 0f else 1f, 0.5f)
    }

// ---------------------------------------------------------------------------
// 4. Song Info Row + Like Burst + Staggered Blurred Expand Menu
// ---------------------------------------------------------------------------

@Composable
internal fun FlagshipSongInfoRow(
    track: MusicTrack,
    isFavorite: Boolean,
    menuExpanded: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleMenu: (anchorX: Float, anchorY: Float) -> Unit,
    sideAction: FlagshipStudioMenuAction = FlagshipStudioMenuAction.FAVORITE,
    onSideAction: () -> Unit = onToggleFavorite,
    sideModifier: Modifier = Modifier,
    chevronModifier: Modifier = Modifier,
    onSidePlaced: (LayoutCoordinates) -> Unit = {},
    onChevronPlaced: (LayoutCoordinates) -> Unit = {},
    onTitlePositioned: (Rect) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val favSource = remember { MutableInteractionSource() }
    val favScale by rememberPressScale(favSource, pressedScale = 0.84f)
    val menuSource = remember { MutableInteractionSource() }
    val menuScale by rememberPressScale(menuSource, pressedScale = 0.84f)
    val chevronRot by animateFloatAsState(
        targetValue = if (menuExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "flagshipChevronRot",
    )
    var chevronBounds by remember { mutableStateOf(Rect.Zero) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FlagshipHorizontalPadding),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.onGloballyPositioned { coords ->
                    onTitlePositioned(coords.boundsInRoot())
                },
            ) {
                Text(
                    text = track.title.ifBlank { "Unknown Track" },
                    color = Color.White,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .flagshipTrailingFade(0.08f)
                        .basicMarquee(iterations = Int.MAX_VALUE),
                )
                if (track.isExplicit) {
                    Spacer(Modifier.width(6.dp))
                    ExplicitBadge(color = Color.White.copy(alpha = 0.78f))
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = track.artists.ifBlank { "Unknown Artist" },
                color = Color.White.copy(alpha = 0.72f),
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Normal,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .flagshipTrailingFade(0.08f)
                    .basicMarquee(iterations = Int.MAX_VALUE),
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Configurable side action button beside the chevron (defaults to Favorite)
            val isSideFav = sideAction == FlagshipStudioMenuAction.FAVORITE
            Box(
                contentAlignment = Alignment.Center,
                modifier = sideModifier
                    .size(34.dp)
                    .onGloballyPositioned(onSidePlaced)
                    .graphicsLayer {
                        scaleX = favScale
                        scaleY = favScale
                    }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(interactionSource = favSource, indication = null) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        onSideAction()
                    },
            ) {
                if (isSideFav) FlagshipHeartBurstEffect(active = isFavorite)
                Icon(
                    painter = painterResource(
                        when {
                            isSideFav && isFavorite -> R.drawable.flagship_heart
                            isSideFav -> R.drawable.flagship_heart_outline
                            else -> sideAction.icon
                        },
                    ),
                    contentDescription = sideAction.label,
                    tint = if (isSideFav && isFavorite) Color(0xFFFF375F) else Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(18.dp),
                )
            }

            // Expand Menu Chevron button (exact flagship_expand_less)
            Box(
                contentAlignment = Alignment.Center,
                modifier = chevronModifier
                    .size(34.dp)
                    .onGloballyPositioned { coords ->
                        chevronBounds = coords.boundsInWindow()
                        onChevronPlaced(coords)
                    }
                    .graphicsLayer {
                        scaleX = menuScale
                        scaleY = menuScale
                        alpha = if (menuExpanded) 0f else 1f
                    }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(interactionSource = menuSource, indication = null) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onToggleMenu(chevronBounds.center.x, chevronBounds.top)
                    },
            ) {
                Icon(
                    painter = painterResource(R.drawable.flagship_expand_less),
                    contentDescription = "Track actions",
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = chevronRot },
                )
            }
        }
    }
}

@Composable
internal fun FlagshipHeartBurstEffect(active: Boolean) {
    var wasActive by remember { mutableStateOf(active) }
    val burst = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active && !wasActive) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
            burst.snapTo(0f)
        }
        wasActive = active
    }
    if (burst.value > 0.01f) {
        val p = burst.value
        Canvas(modifier = Modifier.size(44.dp)) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val radius = (size.minDimension * 0.25f) + (size.minDimension * 0.30f * p)
            val dotAlpha = (1f - p).coerceIn(0f, 1f)
            for (i in 0 until 6) {
                val angle = (i * 60f - 90f) * (PI / 180.0)
                val px = center.x + (cos(angle) * radius).toFloat()
                val py = center.y + (sin(angle) * radius).toFloat()
                drawCircle(
                    color = Color(0xFFFF375F).copy(alpha = dotAlpha),
                    radius = (3f * (1f - p * 0.5f)).coerceAtLeast(1f),
                    center = Offset(px, py),
                )
            }
        }
    }
}

private data class FlagshipMenuAction(
    val label: String,
    @param:DrawableRes val iconRes: Int,
    val tint: Color = Color.White,
    val badgeText: String? = null,
    val onClick: () -> Unit,
)

private const val ChevronMenuDim = 0.48f
private val ExpandMenuEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
internal fun FlagshipExpandMenuOverlay(
    visible: Boolean,
    chevronRect: Rect? = null,
    isFavorite: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    menuSlotsCsv: String = SettingsStore.DEFAULT_FLAGSHIP_MENU_SLOTS,
    isPageOpen: Boolean = false,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenOutput: () -> Unit = {},
    onOpenEngine: () -> Unit = {},
    onToggleTranslation: () -> Unit = {},
    onOpenCustomize: () -> Unit = {},
    onOpenMoreOptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentTrack = MusicPlayerState.currentTrack
    val dlRev by AudioDownloader.downloadRevision.collectAsStateWithLifecycle()
    val isDownloaded by produceState(initialValue = false, currentTrack?.id, dlRev) {
        val tr = currentTrack
        value = if (tr == null) false else withContext(Dispatchers.IO) { AudioDownloader.isTrackDownloaded(context, tr) }
    }
    val isDownloadingNow = currentTrack?.let { AudioDownloader.isTrackDownloading(it.id) } == true
    val slotIds = remember(menuSlotsCsv) {
        menuSlotsCsv.split(',')
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() && it != "MORE" }
            .distinct()
            .take(4)
    }
    val slotActionMap = mapOf(
        "OTHER_MENU" to FlagshipMenuAction(
            label = "More options",
            iconRes = R.drawable.more_horiz,
            tint = Color.White.copy(alpha = 0.88f),
            onClick = { onDismiss(); onOpenMoreOptions() },
        ),
        "FAVORITE" to FlagshipMenuAction(
            label = if (isFavorite) "Remove favorite" else "Favorite",
            iconRes = if (isFavorite) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
            tint = if (isFavorite) Color(0xFFFF375F) else Color.White.copy(alpha = 0.88f),
            onClick = { onToggleFavorite(); onDismiss() },
        ),
        "SHUFFLE" to FlagshipMenuAction(
            label = if (shuffleEnabled) "Shuffle on" else "Shuffle",
            iconRes = R.drawable.flagship_shuffle,
            tint = if (shuffleEnabled) Color.White else Color.White.copy(alpha = 0.85f),
            onClick = { onToggleShuffle(); onDismiss() },
        ),
        "REPEAT" to FlagshipMenuAction(
            label = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> "Repeat one"
                Player.REPEAT_MODE_ALL -> "Repeat all"
                else -> "Repeat"
            },
            iconRes = if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.flagship_repeat_one else R.drawable.flagship_repeat,
            tint = if (repeatMode != Player.REPEAT_MODE_OFF) Color.White else Color.White.copy(alpha = 0.85f),
            onClick = { onToggleRepeat(); onDismiss() },
        ),
        "LYRICS" to FlagshipMenuAction(
            label = "Lyrics",
            iconRes = R.drawable.flagship_lyrics,
            tint = Color.White.copy(alpha = 0.85f),
            onClick = { onDismiss(); onOpenLyrics() },
        ),
        "QUEUE" to FlagshipMenuAction(
            label = "Queue",
            iconRes = R.drawable.flagship_queue,
            tint = Color.White.copy(alpha = 0.85f),
            onClick = { onDismiss(); onOpenQueue() },
        ),
        "OUTPUT" to FlagshipMenuAction(
            label = "Audio output",
            iconRes = R.drawable.ic_airbuds,
            tint = Color.White.copy(alpha = 0.85f),
            onClick = { onDismiss(); onOpenOutput() },
        ),
        "EQUALIZER" to FlagshipMenuAction(
            label = "Audio Engine",
            iconRes = R.drawable.ic_settings_equalizer,
            tint = Color.White.copy(alpha = 0.85f),
            onClick = { onDismiss(); onOpenEngine() },
        ),
        "SLEEP_TIMER" to FlagshipMenuAction(
            label = "Sleep timer",
            iconRes = R.drawable.ic_menu_sleep_timer,
            tint = Color.White.copy(alpha = 0.85f),
            onClick = { onDismiss(); onOpenMoreOptions() },
        ),
        "DOWNLOAD" to FlagshipMenuAction(
            label = when {
                isDownloadingNow -> "Downloading"
                isDownloaded -> "Downloaded"
                else -> "Download"
            },
            iconRes = R.drawable.ic_menu_download,
            tint = if (isDownloaded) Color(0xFF30D158) else Color.White.copy(alpha = 0.85f),
            onClick = {
                onDismiss()
                val tr = MusicPlayerState.currentTrack ?: return@FlagshipMenuAction
                if (isDownloaded) {
                    android.widget.Toast.makeText(context, "Already downloaded", android.widget.Toast.LENGTH_SHORT).show()
                } else if (!AudioDownloader.isTrackDownloading(tr.id)) {
                    AudioDownloader.download(context, tr)
                }
            },
        ),
        "TRANSLATE_LYRICS" to FlagshipMenuAction(
            label = "Translate lyrics",
            iconRes = R.drawable.ic_sparkles,
            tint = Color.White.copy(alpha = 0.85f),
            onClick = { onDismiss(); onToggleTranslation() },
        ),
        "CUSTOMIZE" to FlagshipMenuAction(
            label = "Customize",
            iconRes = R.drawable.ic_itune_waves,
            tint = Color.White.copy(alpha = 0.85f),
            onClick = { onDismiss(); onOpenCustomize() },
        ),
    )
    // 4 staggered floating circular actions configured in Edit menus (plus More options fallback if absent)
    val actions = remember(slotIds, isFavorite, shuffleEnabled, repeatMode, isDownloaded, isDownloadingNow) {
        buildList {
            if ("OTHER_MENU" !in slotIds) {
                slotActionMap["OTHER_MENU"]?.let { add(it) }
            }
            slotIds.forEach { id ->
                slotActionMap[id]?.let { add(it) }
            }
        }
    }

    val itemProgress = remember(actions.size) { List(actions.size) { Animatable(0f) } }
    val bgAlpha = remember { Animatable(0f) }
    var rendered by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            rendered = true
            launch { bgAlpha.animateTo(ChevronMenuDim, tween(350, easing = ExpandMenuEasing)) }
            itemProgress.forEachIndexed { index, anim ->
                launch {
                    delay((actions.size - 1 - index) * 40L)
                    anim.animateTo(1f, spring(dampingRatio = 0.54f, stiffness = 320f))
                }
            }
        } else if (rendered) {
            val bgJob = launch { bgAlpha.animateTo(0f, tween(260, easing = ExpandMenuEasing)) }
            val itemsJob = launch {
                val exitJobs = itemProgress.mapIndexed { index, anim ->
                    launch {
                        delay(index * 25L)
                        anim.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
                    }
                }
                exitJobs.forEach { it.join() }
            }
            bgJob.join()
            itemsJob.join()
            rendered = false
        }
    }

    if (!rendered) return

    val density = LocalDensity.current
    val view = LocalView.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = bgAlpha.value) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val hasRect = chevronRect != null && chevronRect.width > 1f && chevronRect.height > 1f
        val chevronBottomDp = if (hasRect) {
            with(density) { (screenHeightPx - chevronRect!!.bottom).coerceAtLeast(0f).toDp() }
        } else {
            if (isPageOpen) 168.dp else 248.dp
        }
        val menuBottomDp = if (hasRect) {
            with(density) { ((screenHeightPx - chevronRect!!.top).coerceAtLeast(0f) + 14.dp.toPx()).toDp() }
        } else {
            chevronBottomDp + 48.dp
        }
        val chevronEndDp = if (hasRect) {
            with(density) { (screenWidthPx - chevronRect!!.right).coerceAtLeast(0f).toDp() }
        } else {
            FlagshipHorizontalPadding
        }
        val chevronSizeDp = if (hasRect) {
            with(density) { chevronRect!!.width.toDp().coerceIn(32.dp, 46.dp) }
        } else {
            34.dp
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = chevronEndDp, bottom = menuBottomDp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.End,
        ) {
            actions.forEachIndexed { index, item ->
                val anim = itemProgress.getOrNull(index) ?: return@forEachIndexed
                val rowSource = remember(index) { MutableInteractionSource() }
                val rowScale by rememberPressScale(rowSource, pressedScale = 0.92f)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .graphicsLayer {
                            val p = anim.value.coerceIn(0f, 1.25f)
                            alpha = p.coerceIn(0f, 1f)
                            translationY = (1f - p) * 55f
                            val s = ((0.7f + 0.3f * p) * rowScale).coerceAtLeast(0.01f)
                            scaleX = s
                            scaleY = s
                        }
                        .clickable(
                            interactionSource = rowSource,
                            indication = null,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                item.onClick()
                            },
                        ),
                ) {
                    Text(
                        text = item.label,
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = (-0.1).sp,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f)),
                    ) {
                        Icon(
                            painter = painterResource(item.iconRes),
                            contentDescription = item.label,
                            tint = item.tint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Pinned rotating chevron anchored directly over the player's chevron position
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = chevronEndDp, bottom = chevronBottomDp)
                .size(chevronSizeDp)
                .graphicsLayer {
                    val p = (bgAlpha.value / ChevronMenuDim).coerceIn(0f, 1f)
                    rotationZ = 180f * p
                    val s = 1f - 0.14f * p
                    scaleX = s
                    scaleY = s
                }
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.32f))
                .clickable {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onDismiss()
                },
        ) {
            Icon(
                painter = painterResource(R.drawable.flagship_expand_less),
                contentDescription = "Close menu",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 5. Speaker Vector Icons + Apple Volume Slider + OutputPill + PagesPill
// ---------------------------------------------------------------------------

@Composable
internal fun FlagshipSpeakerIcon(
    volumeFraction: Float,
    muted: Boolean,
    wavesActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val activeWaves = when {
        muted || volumeFraction <= 0.01f -> 0
        volumeFraction < 0.34f -> 1
        volumeFraction < 0.67f -> 2
        else -> 3
    }
    val w1 by animateFloatAsState(if (wavesActive && activeWaves >= 1) 1f else 0f, tween(180), label = "spW1")
    val w2 by animateFloatAsState(if (wavesActive && activeWaves >= 2) 1f else 0f, tween(200), label = "spW2")
    val w3 by animateFloatAsState(if (wavesActive && activeWaves >= 3) 1f else 0f, tween(220), label = "spW3")
    val tintColor = Color.White.copy(alpha = if (muted) 0.50f else 0.72f)

    Canvas(modifier = modifier.size(18.dp, 16.dp)) {
        val w = size.width
        val h = size.height
        val cy = h * 0.5f

        // Compact speaker cone body
        val conePath = Path().apply {
            moveTo(w * 0.06f, cy - h * 0.16f)
            lineTo(w * 0.24f, cy - h * 0.16f)
            lineTo(w * 0.44f, cy - h * 0.36f)
            lineTo(w * 0.44f, cy + h * 0.36f)
            lineTo(w * 0.24f, cy + h * 0.16f)
            lineTo(w * 0.06f, cy + h * 0.16f)
            close()
        }
        drawPath(conePath, color = tintColor)

        if (!wavesActive && muted) {
            // Diagonal mute slash on low speaker icon
            drawLine(
                color = tintColor,
                start = Offset(w * 0.56f, cy - h * 0.18f),
                end = Offset(w * 0.88f, cy + h * 0.18f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tintColor,
                start = Offset(w * 0.88f, cy - h * 0.18f),
                end = Offset(w * 0.56f, cy + h * 0.18f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
        } else if (wavesActive) {
            val strokePx = 1.5.dp.toPx()
            listOf(0.14f to w1, 0.27f to w2, 0.40f to w3).forEach { (rFrac, alpha) ->
                if (alpha > 0.02f) {
                    val r = w * rFrac
                    drawArc(
                        color = tintColor.copy(alpha = tintColor.alpha * alpha),
                        startAngle = -42f,
                        sweepAngle = 84f,
                        useCenter = false,
                        topLeft = Offset(w * 0.44f - r * 0.2f, cy - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}

@Composable
internal fun FlagshipBottomBar(
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    pageProgress: Float,
    hideVolumeBar: Boolean,
    showOutputPill: Boolean = true,
    outputDeviceName: String = "This Phone",
    @DrawableRes outputIconRes: Int = R.drawable.ic_airbuds,
    onOpenOutput: (anchorX: Float, anchorY: Float) -> Unit = { _, _ -> },
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onLyricsPillBounds: (Rect) -> Unit,
    onQueuePillBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    var outputBounds by remember { mutableStateOf(Rect.Zero) }
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FlagshipHorizontalPadding),
    ) {
        if (!hideVolumeBar) {
            FlagshipVolumeRow()
        }

        if (showOutputPill) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 10.dp)
                        .onGloballyPositioned { outputBounds = it.boundsInWindow() }
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onOpenOutput(outputBounds.center.x, outputBounds.top)
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        painter = painterResource(outputIconRes),
                        contentDescription = outputDeviceName,
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = outputDeviceName,
                        color = Color.White.copy(alpha = 0.88f),
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FlagshipPagesPill(
                    lyricsOpen = lyricsOpen,
                    queueOpen = queueOpen,
                    pageProgress = pageProgress,
                    onToggleLyrics = onToggleLyrics,
                    onToggleQueue = onToggleQueue,
                    onLyricsPillBounds = onLyricsPillBounds,
                    onQueuePillBounds = onQueuePillBounds,
                )
            }
        } else {
            FlagshipPagesPill(
                lyricsOpen = lyricsOpen,
                queueOpen = queueOpen,
                pageProgress = pageProgress,
                onToggleLyrics = onToggleLyrics,
                onToggleQueue = onToggleQueue,
                onLyricsPillBounds = onLyricsPillBounds,
                onQueuePillBounds = onQueuePillBounds,
            )
        }
    }
}

@Composable
internal fun FlagshipVolumeRow(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var systemVolume by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }
    var dragging by remember { mutableStateOf(false) }

    DisposableEffect(context, audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (!dragging) {
                    systemVolume = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
                        .coerceIn(0f, 1f)
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val stretch = remember { mutableFloatStateOf(0f) }
    val stretchSettle = remember { arrayOfNulls<Job>(1) }
    val draggedState = remember { derivedStateOf { dragging } }
    val scope = rememberCoroutineScope()
    val expand by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = SeekBarExpandSpring,
        label = "flagshipVolExpand",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        FlagshipSpeakerIcon(
            volumeFraction = systemVolume,
            muted = true,
            wavesActive = false,
            modifier = Modifier.padding(end = 10.dp),
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
                .volumeRubberStretch(stretch, draggedState, stretchSettle, scope)
                .pointerInput(maxVolume) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        stretchSettle[0]?.cancel()
                        val horiz = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                            change.consume()
                        }
                        if (horiz != null) {
                            dragging = true
                            var lastStep = -1
                            fun applyVolumeAt(x: Float) {
                                val f = (x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                systemVolume = f
                                val step = (f * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                if (step != lastStep) {
                                    lastStep = step
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
                                    if (step == 0 || step == maxVolume) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    }
                                }
                            }
                            applyVolumeAt(horiz.position.x)
                            horizontalDrag(horiz.id) { change ->
                                applyVolumeAt(change.position.x)
                                change.consume()
                            }
                            dragging = false
                        } else {
                            val f = (down.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            systemVolume = f
                            val step = (f * maxVolume).roundToInt().coerceIn(0, maxVolume)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackH = VolumeRestHeight.toPx() + (VolumeHeldHeight.toPx() - VolumeRestHeight.toPx()) * expand
                val top = (size.height - trackH) * 0.5f
                val corner = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.24f),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, trackH),
                    cornerRadius = corner,
                )
                val fillW = (size.width * systemVolume).coerceIn(0f, size.width)
                if (fillW > 0.5f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.72f + 0.28f * expand),
                        topLeft = Offset(0f, top),
                        size = Size(fillW, trackH),
                        cornerRadius = corner,
                    )
                }
            }
        }

        FlagshipSpeakerIcon(
            volumeFraction = systemVolume,
            muted = false,
            wavesActive = true,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

private fun Modifier.volumeRubberStretch(
    stretch: MutableFloatState,
    dragged: State<Boolean>,
    settle: Array<Job?>,
    scope: CoroutineScope,
): Modifier = this
    .pointerInput(Unit) {
        val reach = VolumeStretchMax.toPx()
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            settle[0]?.cancel()
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull() ?: break
                if (!change.pressed) break
                val x = change.position.x
                val over = when {
                    !dragged.value -> 0f
                    x > size.width -> x - size.width
                    x < 0f -> x
                    else -> 0f
                }
                stretch.floatValue = flagshipRubberBand(over, reach)
            }
            val from = stretch.floatValue
            if (from != 0f) {
                settle[0] = scope.launch {
                    animate(from, 0f, animationSpec = SeekStretchBack) { value, _ ->
                        stretch.floatValue = value
                    }
                }
            }
        }
    }
    .graphicsLayer {
        val s = stretch.floatValue
        if (s == 0f || size.width <= 0f) return@graphicsLayer
        val pull = (abs(s) / VolumeStretchMax.toPx()).coerceIn(0f, 1f)
        scaleX = (size.width + abs(s)) / size.width
        scaleY = 1f - 0.16f * pull
        transformOrigin = TransformOrigin(if (s > 0f) 0f else 1f, 0.5f)
    }

@Composable
internal fun FlagshipPagesPill(
    lyricsOpen: Boolean,
    queueOpen: Boolean,
    pageProgress: Float,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onLyricsPillBounds: (Rect) -> Unit,
    onQueuePillBounds: (Rect) -> Unit,
) {
    val lyricsSource = remember { MutableInteractionSource() }
    val queueSource = remember { MutableInteractionSource() }
    val lyricsScale by rememberPressScale(lyricsSource, pressedScale = 0.88f)
    val queueScale by rememberPressScale(queueSource, pressedScale = 0.88f)

    // Divider splits / fades apart as either page expands
    val dividerAlpha = (1f - pageProgress * 2.5f).coerceIn(0f, 1f)
    val splitShift = pageProgress * 4f

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .width(99.dp)
            .height(23.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.10f)),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onGloballyPositioned { onLyricsPillBounds(it.boundsInRoot()) }
                .graphicsLayer {
                    scaleX = lyricsScale
                    scaleY = lyricsScale
                    translationX = -splitShift
                }
                .clickable(interactionSource = lyricsSource, indication = null, onClick = onToggleLyrics),
        ) {
            Image(
                painter = painterResource(R.drawable.flagship_lyrics),
                contentDescription = "Lyrics",
                colorFilter = ColorFilter.tint(
                    Color.White.copy(alpha = if (lyricsOpen) 1f else 0.82f),
                ),
                modifier = Modifier.size(13.dp),
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(15.5.dp)
                .graphicsLayer {
                    alpha = dividerAlpha
                    scaleY = (1f - pageProgress * 0.4f).coerceIn(0f, 1f)
                }
                .background(Color.White.copy(alpha = 0.25f)),
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onGloballyPositioned { onQueuePillBounds(it.boundsInRoot()) }
                .graphicsLayer {
                    scaleX = queueScale
                    scaleY = queueScale
                    translationX = splitShift
                }
                .clickable(interactionSource = queueSource, indication = null, onClick = onToggleQueue),
        ) {
            Image(
                painter = painterResource(R.drawable.flagship_queue),
                contentDescription = "Queue",
                colorFilter = ColorFilter.tint(
                    Color.White.copy(alpha = if (queueOpen) 1f else 0.82f),
                ),
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 6. Stacked Cards Bottom Deck (Exact PlayerBottomCardStack + MiniLyricsTicker)
// ---------------------------------------------------------------------------

internal val FlagshipPlayerCardHeight = 46.dp
internal val FlagshipPlayerCardCorner = 24.dp
internal val FlagshipPeekOffset = 7.dp
internal val FlagshipPlayerDeckHeight = FlagshipPlayerCardHeight + FlagshipPeekOffset
private val FlagshipBottomBleed = 100.dp
private val FlagshipDeckArtSize = 28.dp
private val FlagshipDeckArtShape = RoundedCornerShape(FlagshipDeckArtSize * 0.3f)
private val FlagshipPeekInset = 10.dp
private const val FlagshipBackCardScale = 0.94f
private val FlagshipFlipDistance = 70.dp
private val FlagshipLyricContentStart = 18.dp
private val FlagshipQueueContentStart = 14.dp
private val FlagshipTickerFontSize = 17.sp
private val FlagshipTickerLineHeight = 22.sp
private const val FlagshipCardFrontFill = 0.025f
private const val FlagshipCardFrontBorder = 0.08f
private const val FlagshipCardBackFill = 0.012f
private const val FlagshipCardBackBorder = 0.04f
private val FlagshipCardBorderWidth = 1.15.dp

private val NoTouchClipShape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(-2f, -2f, -1f, -1f))
}

internal fun GraphicsLayerScope.letTouchesThroughWhenHidden() {
    if (alpha < 0.01f) {
        shape = NoTouchClipShape
        clip = true
    }
}

internal fun Modifier.flagshipBottomAnchoredSlot(
    height: () -> Dp,
    bottomGap: () -> Dp = { 0.dp },
): Modifier = layout { measurable, constraints ->
    val slot = height().roundToPx().coerceAtLeast(0)
    val gap = bottomGap().roundToPx().coerceAtLeast(0)
    val placeable = measurable.measure(
        constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
    )
    val total = (slot + gap).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(placeable.width, total) {
        placeable.place(0, slot - placeable.height)
    }
}

@Composable
internal fun FlagshipPressScaleButton(
    @DrawableRes iconRes: Int,
    tint: Color,
    containerColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    rotationZ: Float = 0f,
) {
    val source = remember { MutableInteractionSource() }
    val scale by rememberPressScale(source, pressedScale = 0.86f)
    Box(
        modifier = modifier
            .size(size)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(containerColor),
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                colorFilter = ColorFilter.tint(tint),
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { this.rotationZ = rotationZ },
            )
        }
    }
}

@Stable
internal class FlagshipDeckState {
    val flip = Animatable(0f)
    var frontIndex by mutableIntStateOf(0) // 0 = Lyrics, 1 = Queue
}

@Composable
internal fun rememberFlagshipDeckState(): FlagshipDeckState = remember { FlagshipDeckState() }

@Composable
internal fun FlagshipPlayerCardDeck(
    deck: FlagshipDeckState,
    lyricsLines: List<LyricsLine>,
    positionProvider: () -> Long,
    nextTrack: MusicTrack?,
    lyricsProgress: Float,
    queueProgress: Float,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onCardRect: (Rect) -> Unit,
    translatedLines: List<String>? = null,
    replaceOriginal: Boolean = false,
    expandedCard: Boolean = false,
    extraHeightDp: Dp = 0.dp,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val flipDistancePx = with(density) { FlagshipFlipDistance.toPx() }
    val targetCardHeight = (if (expandedCard) FlagshipPlayerCardHeight + 18.dp else FlagshipPlayerCardHeight) + extraHeightDp
    val cardHeight by animateDpAsState(targetCardHeight, spring(0.84f, 360f), label = "deckCardH")
    val deckHeight = cardHeight + 10.dp

    val currentLyricsProgress by rememberUpdatedState(lyricsProgress)
    val currentQueueProgress by rememberUpdatedState(queueProgress)
    val currentOnOpenLyrics by rememberUpdatedState(onOpenLyrics)
    val currentOnOpenQueue by rememberUpdatedState(onOpenQueue)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    fun queueFrontness(): Float {
        val lp = currentLyricsProgress.coerceIn(0f, 1f)
        val qp = currentQueueProgress.coerceIn(0f, 1f)
        val flip = deck.flip.value
        return (flip + (1f - flip) * lp) * (1f - qp)
    }

    val queueOnTop by remember { derivedStateOf { queueFrontness() >= 0.5f } }
    val order = if (queueOnTop) listOf(0, 1) else listOf(1, 0) // 0 = Lyrics, 1 = Queue

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(deckHeight)
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInRoot()
                val cardTop = bounds.bottom - with(density) { cardHeight.toPx() }
                onCardRect(Rect(bounds.left, cardTop, bounds.right, bounds.bottom + with(density) { FlagshipBottomBleed.toPx() }))
            }
            .pointerInput(deck) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var claimed = false
                    var travelled = 0f
                    var dragAccum = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dy = change.positionChange().y
                        travelled += dy
                        if (!claimed) {
                            if (travelled < -slop) {
                                claimed = true
                                dragAccum = 0f
                            } else if (travelled > slop) {
                                break
                            }
                        }
                        if (claimed) {
                            change.consume()
                            dragAccum += -dy
                            val frac = (abs(dragAccum) / flipDistancePx).coerceIn(0f, 1f)
                            val target = if (deck.frontIndex == 0) frac else 1f - frac
                            scope.launch { deck.flip.snapTo(target) }
                        }
                    }
                    if (claimed) {
                        if (abs(dragAccum) >= flipDistancePx * 0.4f) {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            deck.frontIndex = 1 - deck.frontIndex
                        }
                        scope.launch {
                            deck.flip.animateTo(
                                targetValue = deck.frontIndex.toFloat(),
                                animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f),
                            )
                        }
                    }
                }
            }
            .pointerInput(deck) {
                detectTapGestures(
                    onTap = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (queueFrontness() >= 0.5f) currentOnOpenQueue() else currentOnOpenLyrics()
                    },
                    onLongPress = {
                        currentOnLongPress?.let { cb ->
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            cb()
                        }
                    },
                )
            },
    ) {
        for (page in order) {
            key(page) {
                DeckStackCard(
                    cardHeight = cardHeight,
                    frontnessProvider = {
                        val q = queueFrontness()
                        if (page == 1) q else 1f - q
                    },
                ) {
                    if (page == 0) {
                        FlagshipMiniLyricsTicker(
                            lines = lyricsLines,
                            translatedLines = translatedLines,
                            replaceOriginal = replaceOriginal,
                            positionProvider = positionProvider,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = FlagshipLyricContentStart),
                        )
                    } else {
                        FlagshipNextSongCardRow(
                            nextTrack = nextTrack,
                            context = context,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.DeckStackCard(
    cardHeight: Dp = FlagshipPlayerCardHeight,
    frontnessProvider: () -> Float,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .align(Alignment.BottomCenter)
            .graphicsLayer {
                val f = frontnessProvider().coerceIn(0f, 1f)
                val scale = FlagshipBackCardScale + (1f - FlagshipBackCardScale) * f
                scaleX = scale
                scaleY = scale
                translationY = -FlagshipPeekOffset.toPx() * (1f - f)
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .drawBehind {
                val f = frontnessProvider().coerceIn(0f, 1f)
                val inset = FlagshipPeekInset.toPx() * (1f - f)
                val corner = FlagshipPlayerCardCorner.toPx()
                val scale = FlagshipBackCardScale + (1f - FlagshipBackCardScale) * f
                val otherF = 1f - f
                val otherScale = FlagshipBackCardScale + (1f - FlagshipBackCardScale) * otherF
                val baseH = cardHeight.toPx()
                val thisTop = baseH * scale + FlagshipPeekOffset.toPx() * (1f - f)
                val otherTop = baseH * otherScale + FlagshipPeekOffset.toPx() * (1f - otherF)
                val exposed = (thisTop - otherTop) / scale
                val bottom = size.height + FlagshipBottomBleed.toPx()
                val visibleBottom = if (exposed > 0f) minOf(exposed, bottom) else bottom
                if (visibleBottom <= 0f) return@drawBehind

                clipRect(bottom = visibleBottom) {
                    val topLeft = Offset(inset, 0f)
                    val cardSize = Size(size.width - inset * 2f, bottom)
                    val cr = CornerRadius(corner, corner)
                    val fillAlpha = FlagshipCardBackFill + (FlagshipCardFrontFill - FlagshipCardBackFill) * f
                    val borderAlpha = FlagshipCardBackBorder + (FlagshipCardFrontBorder - FlagshipCardBackBorder) * f
                    drawRoundRect(
                        color = Color.White.copy(alpha = fillAlpha),
                        topLeft = topLeft,
                        size = cardSize,
                        cornerRadius = cr,
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = borderAlpha),
                        topLeft = topLeft,
                        size = cardSize,
                        cornerRadius = cr,
                        style = Stroke(width = FlagshipCardBorderWidth.toPx()),
                    )
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val f = frontnessProvider().coerceIn(0f, 1f)
                    alpha = f * f * (3f - 2f * f)
                },
        ) {
            content()
        }
    }
}

@Composable
private fun FlagshipMiniLyricsTicker(
    lines: List<LyricsLine>,
    translatedLines: List<String>? = null,
    replaceOriginal: Boolean = false,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier,
) {
    val pos = positionProvider()
    val aligned = remember(lines, translatedLines) {
        LyricsTranslationHelper.alignTranslationsToLines(lines, translatedLines)
    }
    val shownIdx = remember(lines, pos) {
        if (lines.isEmpty()) -1
        else {
            var active = -1
            for (i in lines.indices) {
                if (lines[i].timeMs <= pos) active = i else break
            }
            if (active >= 0) active else 0
        }
    }
    val entry = lines.getOrNull(shownIdx)
    val translated = aligned[shownIdx]?.takeIf { it.isNotBlank() }
    val displayText = if (replaceOriginal && translated != null) {
        translated
    } else {
        entry?.text?.takeIf { it.isNotBlank() } ?: "Lyrics"
    }
    val showSubTranslation = !replaceOriginal && translated != null && !entry?.text.isNullOrBlank()

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier.clip(RoundedCornerShape(10.dp)),
    ) {
        AnimatedContent(
            targetState = displayText to translated,
            transitionSpec = {
                (slideInVertically(spring(dampingRatio = 0.86f, stiffness = 180f)) { it } + fadeIn(tween(220)))
                    .togetherWith(slideOutVertically(spring(dampingRatio = 0.86f, stiffness = 180f)) { -it } + fadeOut(tween(160)))
            },
            label = "flagshipMiniLyricsTicker",
        ) { (text, subTrans) ->
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val settingsState by com.darkxvenom.itune.data.library.SettingsStore.state.collectAsStateWithLifecycle()
                val motionSpec = remember(settingsState.lyricsAnimationStyle) {
                    com.darkxvenom.itune.data.library.SettingsStore.lyricsMotionSpec(settingsState.lyricsAnimationStyle)
                }
                val words = remember(entry, text) {
                    if (entry != null && entry.words.isNotEmpty() && text == entry.text) {
                        entry.words.map { w ->
                            AirBeatsWordTimestamp(
                                text = w.text,
                                startTime = w.startMs / 1000.0,
                                endTime = (w.endMs.coerceAtLeast(w.startMs + 80L)) / 1000.0,
                            )
                        }
                    } else null
                }
                if (motionSpec.isKaraokeSweep && words != null && words.isNotEmpty()) {
                    val activeAmp = remember { { 1f } }
                    val baseColor = remember { ColorProducer { Color.White.copy(alpha = 0.45f) } }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .flagshipTrailingFade(0.14f),
                    ) {
                        AppleKaraokeSweepText(
                            text = text,
                            words = words,
                            positionProvider = positionProvider,
                            waveAmplitudeProvider = activeAmp,
                            baseColor = baseColor,
                            highlightColor = Color.White,
                            fontSize = if (showSubTranslation) 13.5.sp else FlagshipTickerFontSize,
                            lineHeight = if (showSubTranslation) 16.sp else FlagshipTickerLineHeight,
                            fontFamily = SFProDisplay,
                            highBloom = motionSpec.shaded,
                            singleLine = true,
                            textAlign = TextAlign.Start,
                            fontWeight = FontWeight.Bold,
                            wordMotion = motionSpec.risesWords,
                            waveShader = motionSpec.usesWaveShader,
                            glowEnabled = motionSpec.shaded,
                        )
                    }
                } else {
                    Text(
                        text = text,
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (showSubTranslation) 13.5.sp else FlagshipTickerFontSize,
                        lineHeight = if (showSubTranslation) 16.sp else FlagshipTickerLineHeight,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .fillMaxWidth()
                            .flagshipTrailingFade(0.14f)
                            .basicMarquee(iterations = 1, initialDelayMillis = 1500, velocity = 30.dp),
                    )
                }
                if (showSubTranslation && !subTrans.isNullOrBlank()) {
                    Text(
                        text = subTrans,
                        color = Color.White.copy(alpha = 0.72f),
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().flagshipTrailingFade(0.14f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FlagshipNextSongCardRow(
    nextTrack: MusicTrack?,
    context: Context,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .padding(horizontal = FlagshipQueueContentStart),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(FlagshipDeckArtSize)
                .clip(FlagshipDeckArtShape)
                .background(Color.White.copy(alpha = 0.10f)),
        ) {
            val nextArt = nextTrack?.thumbnailUrl?.highQualityThumbnail() ?: nextTrack?.thumbnailUrl
            if (!nextArt.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(nextArt)
                        .size(CoilSize(128, 128))
                        .crossfade(true)
                        .build(),
                    contentDescription = nextTrack?.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.flagship_queue),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.72f)),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f).flagshipTrailingFade(0.14f)) {
            Text(
                text = "Next Song",
                color = Color.White.copy(alpha = 0.50f),
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 11.sp,
                maxLines = 1,
            )
            Text(
                text = if (nextTrack != null) {
                    if (nextTrack.artists.isNotBlank()) "${nextTrack.title} - ${nextTrack.artists}"
                    else nextTrack.title
                } else {
                    "End of Queue"
                },
                color = if (nextTrack != null) Color.White else Color.White.copy(alpha = 0.55f),
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun FlagshipExpandingCardSurface(
    sourceRect: Rect,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val active = progress > 0.0005f && progress < 0.9995f
    if (!active) return
    val t = progress.coerceIn(0f, 1f)
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val dim = 0.22f * sin(PI.toFloat() * t)
                if (dim > 0.002f) drawRect(Color.Black.copy(alpha = dim))

                val card = if (sourceRect.width > 4f && sourceRect.height > 4f) {
                    sourceRect
                } else {
                    val m = 26.dp.toPx()
                    Rect(m, size.height - FlagshipPlayerCardHeight.toPx(), size.width - m, size.height + 100.dp.toPx())
                }
                val l = card.left * (1f - t)
                val tp = card.top * (1f - t)
                val r = card.right + (size.width - card.right) * t
                val b = card.bottom + (size.height - card.bottom) * t
                val rad = FlagshipPlayerCardCorner.toPx() * (1f - t)
                val corner = CornerRadius(rad, rad)

                val fillAlpha = FlagshipCardFrontFill * (1f - ((t - 0.3f) / 0.65f).coerceIn(0f, 1f))
                if (fillAlpha > 0.002f) {
                    drawRoundRect(Color.White.copy(alpha = fillAlpha), Offset(l, tp), Size(r - l, b - tp), corner)
                }
                val borderAlpha = FlagshipCardFrontBorder * (1f - (t / 0.55f).coerceIn(0f, 1f))
                if (borderAlpha > 0.002f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = borderAlpha),
                        topLeft = Offset(l, tp),
                        size = Size(r - l, b - tp),
                        cornerRadius = corner,
                        style = Stroke(width = FlagshipCardBorderWidth.toPx()),
                    )
                }
            },
    )
}

// ---------------------------------------------------------------------------
// 7. Page Transition Morph Surface + Morphing Song Info + Bending Handle
// ---------------------------------------------------------------------------

@Composable
internal fun FlagshipPillMorphSurface(
    sourceRect: Rect,
    containerWidthPx: Float,
    containerHeightPx: Float,
    progress: Float,
    tintColor: Color,
    isCardMode: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable (enterProgress: Float) -> Unit,
) {
    val density = LocalDensity.current
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.002f) return

    val validSource = sourceRect.width > 4f && sourceRect.height > 4f
    val startRect = if (validSource) {
        sourceRect
    } else {
        Rect(
            left = with(density) { 26.dp.toPx() },
            top = containerHeightPx - with(density) { FlagshipPlayerCardHeight.toPx() },
            right = containerWidthPx - with(density) { 26.dp.toPx() },
            bottom = containerHeightPx + with(density) { 100.dp.toPx() },
        )
    }

    val eased = p * p * (3f - 2f * p)
    val left = startRect.left * (1f - eased)
    val top = startRect.top * (1f - eased)
    val right = startRect.right + (containerWidthPx - startRect.right) * eased
    val bottom = startRect.bottom + (containerHeightPx - startRect.bottom) * eased
    val corner = lerp(if (isCardMode) FlagshipPlayerCardCorner else 12.dp, 0.dp, eased)
    val widthDp = with(density) { (right - left).coerceAtLeast(1f).toDp() }
    val heightDp = with(density) { (bottom - top).coerceAtLeast(1f).toDp() }

    val bgAlpha = if (isCardMode) 0f else ((1f - p) * 0.24f).coerceIn(0f, 0.24f)

    Box(
        modifier = modifier
            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
            .size(widthDp, heightDp)
            .clip(RoundedCornerShape(corner))
            .then(
                if (bgAlpha > 0.002f) Modifier.background(tintColor.copy(alpha = bgAlpha))
                else Modifier,
            ),
    ) {
        Box(
            modifier = Modifier
                .requiredWidth(with(density) { containerWidthPx.toDp() })
                .requiredHeight(with(density) { containerHeightPx.toDp() })
                .offset { IntOffset((-left).roundToInt(), (-top).roundToInt()) }
                .graphicsLayer {
                    alpha = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
                },
        ) {
            content(p)
        }
    }
}

@Composable
internal fun FlagshipMorphingSongInfo(
    title: String,
    artist: String,
    sourceTitleRect: Rect,
    statusTopPx: Float,
    pageProgress: Float,
    endRoom: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val p = pageProgress.coerceIn(0f, 1f)
    if (p <= 0.01f) return
    val density = LocalDensity.current

    val destX = with(density) { (FlagshipHeaderArtX + FlagshipHeaderArtSize + 18.dp).toPx() }
    val destY = statusTopPx + with(density) { (FlagshipHeaderArtTopFromStatus + 10.dp).toPx() }

    val startX = if (sourceTitleRect.width > 1f) sourceTitleRect.left else with(density) { FlagshipHorizontalPadding.toPx() }
    val startY = if (sourceTitleRect.height > 1f) sourceTitleRect.top else destY + with(density) { 420.dp.toPx() }

    val curX = startX + (destX - startX) * p
    val curY = startY + (destY - startY) * p
    val scaleFactor = 1f - 0.22f * p // 22.sp -> ~17.sp seamlessly without re-layout jitter
    val rowAlpha = ((p - 0.08f) / 0.72f).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(curX.roundToInt(), curY.roundToInt()) }
            .padding(end = 36.dp + endRoom)
            .graphicsLayer {
                alpha = rowAlpha
                scaleX = scaleFactor
                scaleY = scaleFactor
                transformOrigin = TransformOrigin(0f, 0f)
            },
    ) {
        Text(
            text = title.ifBlank { "Unknown Track" },
            color = Color.White,
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier
                .flagshipTrailingFade(0.10f)
                .basicMarquee(iterations = Int.MAX_VALUE),
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = artist.ifBlank { "Unknown Artist" },
            color = Color.White.copy(alpha = 0.72f),
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.Normal,
            fontSize = 17.sp,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier
                .flagshipTrailingFade(0.10f)
                .basicMarquee(iterations = Int.MAX_VALUE),
        )
    }
}

private val HandleLength = 100.dp
private val HandleThickness = 5.dp
private val ChevronLength = 42.dp
private val ChevronDepth = 7.dp
private val HandleBendSpring = spring<Float>(dampingRatio = 0.70f, stiffness = 460f)

@Composable
internal fun FlagshipPlayerHandle(
    isSettledExpanded: Boolean,
    statusTop: Dp,
    enabled: Boolean,
    isDarkPageOpen: Boolean,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pressed by remember { mutableStateOf(false) }
    val bend by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = HandleBendSpring,
        label = "flagshipHandleBend",
    )
    var idleDim by remember { mutableStateOf(false) }
    LaunchedEffect(isSettledExpanded, pressed) {
        if (isSettledExpanded && !pressed) {
            idleDim = false
            delay(2_600L)
            idleDim = true
        } else {
            idleDim = false
        }
    }
    val handleAlpha by animateFloatAsState(
        targetValue = when {
            !enabled -> 0f
            pressed -> 0.85f
            idleDim -> 0.22f
            else -> 0.60f
        },
        animationSpec = tween(durationMillis = 320),
        label = "flagshipHandleAlpha",
    )

    val view = LocalView.current
    val density = LocalDensity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val targetBounds = remember { FloatArray(4) }
    var onLight by remember { mutableStateOf(false) }

    LaunchedEffect(isSettledExpanded, isDarkPageOpen, view) {
        if (!isSettledExpanded || isDarkPageOpen || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            onLight = false
            return@LaunchedEffect
        }
        val window = view.context.findFlagshipActivity()?.window ?: return@LaunchedEffect
        val bitmap = Bitmap.createBitmap(24, 6, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(24 * 6)
        val handler = Handler(Looper.getMainLooper())
        val halfBar = with(density) { HandleLength.toPx() } / 2f
        val below = with(density) { 12.dp.toPx() }
        val height = with(density) { 8.dp.toPx() }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                if (isSettledExpanded && !isDarkPageOpen) {
                    val cx = (targetBounds[0] + targetBounds[2]) / 2f
                    val cy = (targetBounds[1] + targetBounds[3]) / 2f
                    val rect = android.graphics.Rect(
                        (cx - halfBar).toInt(),
                        (cy + below).toInt(),
                        (cx + halfBar).toInt(),
                        (cy + below + height).toInt(),
                    )
                    if (rect.width() > 0 && rect.height() > 0 && copyHandleWindow(window, rect, bitmap, handler)) {
                        bitmap.getPixels(pixels, 0, 24, 0, 0, 24, 6)
                        var sum = 0f
                        for (c in pixels) {
                            sum += 0.299f * ((c shr 16) and 0xFF) + 0.587f * ((c shr 8) and 0xFF) + 0.114f * (c and 0xFF)
                        }
                        val lum = sum / (pixels.size * 255f)
                        onLight = if (onLight) lum > 0.52f else lum > 0.66f
                    }
                }
                delay(750L)
            }
        }
    }

    val barColor by animateColorAsState(
        targetValue = if (onLight && !isDarkPageOpen) Color.Black else Color.White,
        animationSpec = tween(300),
        label = "flagshipHandleColor",
    )

    Box(
        modifier = modifier
            .offset(y = statusTop + 6.dp)
            .size(width = 120.dp, height = 28.dp)
            .onGloballyPositioned {
                val b = it.boundsInWindow()
                targetBounds[0] = b.left
                targetBounds[1] = b.top
                targetBounds[2] = b.right
                targetBounds[3] = b.bottom
            }
            .pointerInput(enabled) {
                awaitEachGesture {
                    awaitFirstDown()
                    if (!enabled) return@awaitEachGesture
                    pressed = true
                    val up = try {
                        var result: androidx.compose.ui.input.pointer.PointerInputChange? = null
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) {
                                result = change
                                break
                            }
                        }
                        result
                    } finally {
                        pressed = false
                    }
                    if (up != null) {
                        up.consume()
                        onCollapse()
                    }
                }
            }
            .graphicsLayer {
                alpha = handleAlpha
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithCache {
                val path = Path()
                val stroke = Stroke(
                    width = HandleThickness.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                val barHalf = (HandleLength - HandleThickness).toPx() * 0.5f
                val chevHalf = (ChevronLength - HandleThickness).toPx() * 0.5f
                val depthPx = ChevronDepth.toPx()
                onDrawBehind {
                    val half = barHalf + (chevHalf - barHalf) * bend
                    val cy = size.height * 0.5f
                    val yEdge = cy - depthPx * 0.35f * bend
                    val yMid = cy + depthPx * 0.65f * bend
                    val cx = size.width * 0.5f
                    path.reset()
                    path.moveTo(cx - half, yEdge)
                    path.lineTo(cx, yMid)
                    path.lineTo(cx + half, yEdge)
                    drawPath(path, color = barColor, style = stroke)
                }
            },
    )
}

private suspend fun copyHandleWindow(
    window: Window,
    rect: android.graphics.Rect,
    bitmap: Bitmap,
    handler: Handler,
): Boolean = suspendCancellableCoroutine { continuation ->
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PixelCopy.request(
                window,
                rect,
                bitmap,
                { result -> if (continuation.isActive) continuation.resume(result == PixelCopy.SUCCESS) },
                handler,
            )
        } else {
            if (continuation.isActive) continuation.resume(false)
        }
    } catch (_: IllegalArgumentException) {
        if (continuation.isActive) continuation.resume(false)
    }
}

private tailrec fun Context.findFlagshipActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findFlagshipActivity()
    else -> null
}
