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

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.highQualityThumbnail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp

@Immutable
internal data class FlagshipCarouselSong(
    val uid: Int,
    val mediaId: String,
    val artworkUrl: String?,
    val step: Int,
)

private const val SettleOmega = 18f
private const val MaxFrameSec = 1f / 40f
private const val RestDistance = 0.0005f
private const val RestSpeed = 0.01f
private const val SkipDistance = 0.004f
private const val SkipSpeed = 0.06f
private const val SkipConfirmMs = 1_200L
private const val SwipeCommit = 0.5f
private const val EdgeGive = 0.3f
private val CoverFlingVelocity = 420.dp

@Stable
internal class FlagshipSongCarousel(
    private val scope: CoroutineScope,
) {
    var position by mutableFloatStateOf(0f)
        private set

    var step by mutableIntStateOf(0)
        private set

    val isTransitioning: Boolean
        get() = abs(position - step) > 0.005f || dragging || job?.isActive == true

    var slots by mutableStateOf<List<FlagshipCarouselSong>>(emptyList())
        private set

    var dragging by mutableStateOf(false)
        private set

    fun offsetOf(slot: FlagshipCarouselSong): Float = slot.step - position

    val playingOffset: Float get() = step - position

    private var playing: FlagshipCarouselSong? = null
    private var previousId: String? = null
    private var nextId: String? = null
    private var queueIndex = -1
    private var outgoing: FlagshipCarouselSong? = null
    private var lastQueue: List<MusicTrack> = emptyList()
    private var lastIndex = -1
    private var lastTrack: MusicTrack? = null

    internal fun onQueue(queue: List<MusicTrack>, index: Int, track: MusicTrack) {
        lastQueue = queue
        lastIndex = index
        lastTrack = track
        val nowTrack = if (index in queue.indices) queue[index] else track
        val nowUid = if (index in queue.indices) "${index}_${nowTrack.id}".hashCode() else track.id.hashCode()
        val now = FlagshipCarouselSong(
            uid = nowUid,
            mediaId = nowTrack.id,
            artworkUrl = (nowTrack.thumbnailUrl?.highQualityThumbnail() ?: nowTrack.thumbnailUrl)
                ?: (track.thumbnailUrl?.highQualityThumbnail() ?: track.thumbnailUrl),
            step = step,
        )
        val last = playing
        if (last != null && last.mediaId != now.mediaId) {
            pendingSkip = null
            expectedStep = null
            confirmJob?.cancel()
            val delta = when (now.mediaId) {
                nextId -> 1
                previousId -> -1
                else -> if (index in 0 until queueIndex) -1 else 1
            }
            outgoing = if (now.mediaId != nextId && now.mediaId != previousId) last else null
            step += delta
        }
        val current = now.copy(step = step)
        playing = current
        queueIndex = index
        previousId = queue.getOrNull(index - 1)?.id
        nextId = queue.getOrNull(index + 1)?.id

        val gone = outgoing
        val row = buildList {
            queue.getOrNull(index - 1)?.let { prev ->
                add(
                    FlagshipCarouselSong(
                        uid = "${index - 1}_${prev.id}".hashCode(),
                        mediaId = prev.id,
                        artworkUrl = prev.thumbnailUrl?.highQualityThumbnail() ?: prev.thumbnailUrl,
                        step = step - 1,
                    ),
                )
            }
            add(current)
            queue.getOrNull(index + 1)?.let { nxt ->
                add(
                    FlagshipCarouselSong(
                        uid = "${index + 1}_${nxt.id}".hashCode(),
                        mediaId = nxt.id,
                        artworkUrl = nxt.thumbnailUrl?.highQualityThumbnail() ?: nxt.thumbnailUrl,
                        step = step + 1,
                    ),
                )
            }
            if (gone != null && none { it.uid == gone.uid }) {
                removeAll { it.step == gone.step }
                add(gone)
            }
        }.sortedBy { it.step }
        if (row != slots) slots = row
    }

    private var job: Job? = null
    private var velocity = 0f
    private var headingTo = Float.NaN
    private var pendingSkip: (() -> Unit)? = null
    private var pendingTarget = 0
    private var expectedStep: Int? = null
    private var confirmJob: Job? = null
    private var dragFrom = 0f

    private fun restingStep(): Int = expectedStep ?: step

    internal fun settle() {
        if (dragging) return
        glideTo(restingStep())
    }

    private fun firePendingSkip() {
        val skip = pendingSkip ?: return
        pendingSkip = null
        expect(pendingTarget)
        skip()
    }

    private fun expect(target: Int) {
        expectedStep = target
        confirmJob?.cancel()
        confirmJob = scope.launch {
            delay(SkipConfirmMs)
            expectedStep = null
            settle()
        }
    }

    fun hold() {
        if (dragging) return
        job?.cancel()
        headingTo = Float.NaN
        velocity = 0f
        firePendingSkip()
    }

    fun letGo() {
        if (dragging) return
        settle()
    }

    fun startDrag() {
        hold()
        dragFrom = position
        dragging = true
    }

    fun dragTo(travelledPx: Float, spacingPx: Float, hasPrevious: Boolean, hasNext: Boolean) {
        if (!dragging || spacingPx <= 0f) return
        val base = restingStep()
        val raw = dragFrom - travelledPx / spacingPx
        val low = minOf(base - (if (hasPrevious) 1f else 0f), dragFrom)
        val high = maxOf(base + (if (hasNext) 1f else 0f), dragFrom)
        position = when {
            raw < low -> low - (low - raw) * EdgeGive
            raw > high -> high + (raw - high) * EdgeGive
            else -> raw
        }
    }

    fun release(
        velocityPx: Float,
        spacingPx: Float,
        flingPx: Float,
        hasPrevious: Boolean,
        hasNext: Boolean,
        onSkipNext: () -> Unit,
        onSkipPrevious: () -> Unit,
    ) {
        if (!dragging) return
        dragging = false
        val spacing = spacingPx.coerceAtLeast(1f)
        val base = restingStep()
        val moved = position - base
        val speed = -velocityPx / spacing
        val fling = flingPx / spacing
        val forward = (moved > SwipeCommit || speed > fling) && speed > -fling && hasNext
        val back = !forward && (moved < -SwipeCommit || speed < -fling) && speed < fling && hasPrevious
        val target = base + when {
            forward -> 1
            back -> -1
            else -> 0
        }
        val skip: (() -> Unit)? = when {
            forward -> onSkipNext
            back -> onSkipPrevious
            else -> null
        }
        pendingTarget = target
        pendingSkip = skip
        velocity = speed
        glideTo(target)
    }

    fun cancelDrag() {
        if (!dragging) return
        dragging = false
        velocity = 0f
        glideTo(restingStep())
    }

    fun skipWithGlide(forward: Boolean, hasTrack: Boolean, action: () -> Unit) {
        if (dragging || !hasTrack || pendingSkip != null || expectedStep != null) {
            firePendingSkip()
            action()
            return
        }
        val target = step + if (forward) 1 else -1
        pendingTarget = target
        pendingSkip = action
        glideTo(target)
    }

    private fun glideTo(target: Int) {
        val to = target.toFloat()
        if (headingTo == to && job?.isActive == true) return
        job?.cancel()
        headingTo = to
        job = scope.launch {
            var lastNanos = 0L
            var resting = false
            while (!resting) {
                resting = withFrameNanos { now ->
                    val dt = if (lastNanos == 0L) 1f / 120f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, MaxFrameSec)
                    lastNanos = now
                    val y = position - to
                    val e = exp(-SettleOmega * dt)
                    val tmp = (velocity + SettleOmega * y) * dt
                    val next = (y + tmp) * e
                    velocity = (velocity - SettleOmega * tmp) * e
                    position = to + next
                    abs(next) < RestDistance && abs(velocity) < RestSpeed
                }
                if (pendingSkip != null && abs(position - to) < SkipDistance && abs(velocity) < SkipSpeed) {
                    firePendingSkip()
                }
            }
            position = to
            velocity = 0f
            headingTo = Float.NaN
            firePendingSkip()
            if (restingStep() != target) {
                glideTo(restingStep())
                return@launch
            }
            if (outgoing != null) {
                outgoing = null
                val track = lastTrack
                if (track != null) onQueue(lastQueue, lastIndex, track)
            }
        }
    }
}

@Composable
internal fun rememberFlagshipSongCarousel(): FlagshipSongCarousel {
    val scope = rememberCoroutineScope()
    val carousel = remember(scope) { FlagshipSongCarousel(scope) }
    val track = MusicPlayerState.currentTrack
    val queue = MusicPlayerState.queue.toList()
    val queueIndex = MusicPlayerState.queueIndex
    LaunchedEffect(track?.id, queueIndex, queue.size) {
        if (track != null) {
            carousel.onQueue(queue, queueIndex, track)
            carousel.settle()
        }
    }
    return carousel
}

@Composable
internal fun FlagshipCarouselPictures(
    carousel: FlagshipSongCarousel,
    fallbackUrl: String?,
    modifier: Modifier = Modifier,
    parallax: Float = 0.16f,
    cardShape: Shape? = null,
    cardGap: Dp = 0.dp,
    picture: @Composable BoxScope.(url: String?, modifier: Modifier) -> Unit,
) {
    Box(modifier = if (cardShape == null) modifier.clipToBounds() else modifier) {
        val slots = carousel.slots
        if (slots.isEmpty()) {
            picture(fallbackUrl, Modifier.fillMaxSize())
            return@Box
        }
        for (slot in slots) {
            key(slot.uid) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val o = carousel.offsetOf(slot)
                            val dist = abs(o)
                            alpha = if (dist >= 1f) 0f else 1f
                            translationX = o * (size.width + cardGap.toPx())
                            if (cardShape != null) {
                                shape = cardShape
                                clip = true
                            } else if (dist in 0.004f..0.996f) {
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                        }
                        .drawWithContent {
                            drawContent()
                            if (cardShape == null) {
                                val dist = abs(carousel.offsetOf(slot))
                                if (dist in 0.004f..0.996f) {
                                    val feather = Brush.horizontalGradient(
                                        0f to Color.Black,
                                        0.08f to Color.Transparent,
                                        0.92f to Color.Transparent,
                                        1f to Color.Black,
                                    )
                                    drawRect(brush = feather, blendMode = BlendMode.DstOut)
                                }
                            }
                        },
                ) {
                    picture(
                        slot.artworkUrl,
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val o = carousel.offsetOf(slot)
                                val scaleBoost = 1f + parallax * 0.35f * abs(o).coerceIn(0f, 1f)
                                scaleX = scaleBoost
                                scaleY = scaleBoost
                                translationX = -o * size.width * parallax * 0.65f
                            },
                    )
                }
            }
        }
    }
}

@Composable
internal fun Modifier.flagshipCoverSwipe(
    carousel: FlagshipSongCarousel,
    enabled: () -> Boolean,
    cardGap: Dp = 0.dp,
    hasPrevious: () -> Boolean,
    hasNext: () -> Boolean,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
): Modifier {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentHasPrevious by rememberUpdatedState(hasPrevious)
    val currentHasNext by rememberUpdatedState(hasNext)
    val currentOnNext by rememberUpdatedState(onSkipNext)
    val currentOnPrev by rememberUpdatedState(onSkipPrevious)
    val flingPx = with(LocalDensity.current) { CoverFlingVelocity.toPx() }
    val gapPx = with(LocalDensity.current) { cardGap.toPx() }

    return this.pointerInput(carousel, flingPx, gapPx) {
        val slop = viewConfiguration.touchSlop
        val velocityTracker = VelocityTracker()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!currentEnabled()) return@awaitEachGesture
            carousel.hold()
            velocityTracker.resetTracking()
            velocityTracker.addPointerInputChange(down)

            var total = Offset.Zero
            var swiping = false
            var lifted = false
            var travelled = 0f
            var spacing = 1f
            var canPrev = false
            var canNext = false
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes
                        .firstOrNull { it.id == down.id } ?: break
                    if (change.changedToUpIgnoreConsumed()) {
                        if (swiping) velocityTracker.addPointerInputChange(change)
                        lifted = true
                        break
                    }
                    if (!swiping) {
                        if (change.isConsumed) break
                        total += change.positionChange()
                        val distance = total.getDistance()
                        if (distance < slop) continue
                        if (abs(total.x) <= abs(total.y)) break
                        swiping = true
                        spacing = (size.width.toFloat() + gapPx).coerceAtLeast(1f)
                        canPrev = currentHasPrevious()
                        canNext = currentHasNext()
                        carousel.startDrag()
                        travelled = total.x * (1f - slop / distance)
                    } else {
                        travelled += change.positionChange().x
                    }
                    velocityTracker.addPointerInputChange(change)
                    carousel.dragTo(travelled, spacing, canPrev, canNext)
                    change.consume()
                }
            } finally {
                when {
                    swiping && lifted -> carousel.release(
                        velocityPx = velocityTracker.calculateVelocity().x,
                        spacingPx = spacing,
                        flingPx = flingPx,
                        hasPrevious = canPrev,
                        hasNext = canNext,
                        onSkipNext = currentOnNext,
                        onSkipPrevious = currentOnPrev,
                    )
                    swiping -> carousel.cancelDrag()
                    else -> carousel.letGo()
                }
            }
        }
    }
}
