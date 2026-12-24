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

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.ui.components.AnimatedEqualizer
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private val QueueRowHeight = 60.dp
private val RowArtSize = 44.dp
private val RowArtShape = RoundedCornerShape(8.dp)
private val HandleSize = 44.dp
private val QueueHorizontalMargin = FlagshipHeaderArtX
private val RowEndPadding = FlagshipHorizontalPadding + 17.dp - HandleSize / 2
private val SwipeActionThreshold = 84.dp
private val ListTopFade = 18.dp
private val ListBottomFade = 96.dp
private const val ImmersiveScrollPx = 24f
private const val QueueImmersiveDelayMs = 3_500L

/**
 * Flagship Player's dedicated Queue Screen:
 * - Flying 60.dp artwork header hit target + top-right Header Heart button
 * - History (with Clear action), Now Playing (with animated equalizer bars), and Playing Next sections
 * - Horizontal swipe Play Next (right) & Remove (left)
 * - Long-press drag reorder via MusicPlayerState.moveUpcomingTrack
 * - Controls hiding driven by NestedScrollConnection (24px threshold) & tap toggle with smooth inset expansion
 */
@Composable
internal fun FlagshipQueueScreen(
    currentTrack: MusicTrack,
    isPlaying: Boolean,
    isFavorite: Boolean,
    contentBottomInset: Dp,
    isActivePage: Boolean = true,
    onClose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onImmersiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val queue = MusicPlayerState.queue.toList()
    val currentIndex = MusicPlayerState.queueIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
    val endlessEnabled = MusicPlayerState.endlessQueueEnabled

    val historyTracks = remember(queue, currentIndex) {
        if (currentIndex > 0 && queue.isNotEmpty()) queue.subList(0, currentIndex) else emptyList()
    }
    val upcomingTracks = remember(queue, currentIndex) {
        if (currentIndex in 0 until queue.size - 1) queue.subList(currentIndex + 1, queue.size) else emptyList()
    }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (historyTracks.isNotEmpty()) historyTracks.size + 1 else 0,
    )
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var immersive by remember { mutableStateOf(false) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage) immersive = false
    }

    LaunchedEffect(isActivePage, immersive, isDragged, listState.isScrollInProgress, queue.isEmpty()) {
        if (!isActivePage || immersive || isDragged || listState.isScrollInProgress || queue.isEmpty()) {
            return@LaunchedEffect
        }
        delay(QueueImmersiveDelayMs)
        immersive = true
    }

    LaunchedEffect(immersive) {
        onImmersiveChange(immersive)
    }

    val immersion by animateFloatAsState(
        targetValue = if (immersive) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
        label = "queueImmersion",
    )

    val immersiveScrollConnection = remember {
        var acc = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput) {
                    val dy = consumed.y
                    if (dy != 0f) {
                        acc = if ((dy < 0f && acc > 0f) || (dy > 0f && acc < 0f)) dy else acc + dy
                        if (acc < -ImmersiveScrollPx) {
                            immersive = true
                            acc = 0f
                        } else if (acc > ImmersiveScrollPx) {
                            immersive = false
                            acc = 0f
                        }
                    }
                }
                return Offset.Zero
            }
        }
    }

    var draggingUpcomingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(density) { QueueRowHeight.toPx() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { immersive = !immersive })
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header overlay band aligned with MorphingCover & MorphingSongInfo
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = statusTop + FlagshipHeaderArtTopFromStatus,
                        start = QueueHorizontalMargin,
                        end = QueueHorizontalMargin,
                        bottom = 10.dp,
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .size(FlagshipHeaderArtSize)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onClose() },
                )
                Spacer(Modifier.weight(1f))
                // Top-right Header Favorite Heart (replaces old X close button)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            onToggleFavorite()
                        },
                ) {
                    FlagshipHeartBurstEffect(active = isFavorite)
                    Icon(
                        painter = painterResource(
                            if (isFavorite) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                        ),
                        contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                        tint = if (isFavorite) Color(0xFFFF375F) else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            val topFadePx = with(density) { ListTopFade.toPx() }
            val bottomFadePx = with(density) { ListBottomFade.toPx() }
            val navBottomPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().roundToPx() }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(immersiveScrollConnection)
                    .layout { measurable, constraints ->
                        val insetPx = maxOf(navBottomPx, (contentBottomInset * (1f - immersion)).roundToPx().coerceAtLeast(0))
                        val h = (constraints.maxHeight - insetPx).coerceAtLeast(0)
                        val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                        layout(placeable.width, constraints.maxHeight) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val h = size.height
                        if (h > 4f) {
                            val topFrac = (topFadePx / h).coerceIn(0.01f, 0.20f)
                            val bottomEndPx = bottomFadePx * (1f - immersion * 0.55f)
                            val bottomFrac = (1f - bottomEndPx / h).coerceIn(topFrac + 0.05f, 0.98f)
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    topFrac to Color.Black,
                                    bottomFrac to Color.Black,
                                    1f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    },
            ) {
                if (historyTracks.isNotEmpty()) {
                    item(key = "hdr_history") {
                        FlagshipQueueSectionHeader(
                            title = "History",
                            actionLabel = "Clear",
                            onAction = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                for (i in historyTracks.lastIndex downTo 0) {
                                    MusicPlayerState.removeFromQueue(i)
                                }
                            },
                        )
                    }
                    itemsIndexed(
                        items = historyTracks,
                        key = { idx, t -> "hist_${idx}_${t.id}" },
                    ) { _, item ->
                        FlagshipQueueTrackRow(
                            track = item,
                            dimmed = true,
                            nowPlaying = false,
                            isPlaying = false,
                            isDragging = false,
                            translationY = 0f,
                            showDragHandle = false,
                            swipeEnabled = false,
                            onTap = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                MusicPlayerState.play(item, null)
                            },
                            onSwipePlayNext = {},
                            onSwipeRemove = {},
                            onDragStart = {},
                            onDrag = {},
                            onDragEnd = {},
                        )
                    }
                    item(key = "sep_history") { Spacer(Modifier.height(10.dp)) }
                }

                item(key = "hdr_now") {
                    FlagshipQueueSectionHeader(title = "Now Playing")
                }
                item(key = "now_${currentTrack.id}") {
                    FlagshipQueueTrackRow(
                        track = currentTrack,
                        dimmed = false,
                        nowPlaying = true,
                        isPlaying = isPlaying,
                        isDragging = false,
                        translationY = 0f,
                        showDragHandle = false,
                        swipeEnabled = false,
                        onTap = onClose,
                        onSwipePlayNext = {},
                        onSwipeRemove = {},
                        onDragStart = {},
                        onDrag = {},
                        onDragEnd = {},
                    )
                }

                item(key = "hdr_next") {
                    Spacer(Modifier.height(10.dp))
                    FlagshipQueueSectionHeader(
                        title = "Playing Next",
                        subtitle = if (endlessEnabled) "Autoplay" else "${upcomingTracks.size} songs",
                    )
                }

                if (upcomingTracks.isEmpty()) {
                    item(key = "next_empty") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp, horizontal = QueueHorizontalMargin),
                        ) {
                            Text(
                                text = if (endlessEnabled) {
                                    "Autoplay will add similar tracks shortly"
                                } else {
                                    "End of queue — add songs from library or search"
                                },
                                color = Color.White.copy(alpha = 0.56f),
                                fontFamily = SFProDisplay,
                                fontSize = 14.sp,
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = upcomingTracks,
                        key = { idx, t -> "up_${idx}_${t.id}" },
                    ) { upIdx, item ->
                        val isDraggingThis = draggingUpcomingIndex == upIdx
                        val queueIdx = currentIndex + 1 + upIdx
                        FlagshipQueueTrackRow(
                            track = item,
                            dimmed = false,
                            nowPlaying = false,
                            isPlaying = false,
                            isDragging = isDraggingThis,
                            translationY = if (isDraggingThis) dragOffsetPx else 0f,
                            showDragHandle = true,
                            swipeEnabled = !isDraggingThis,
                            onTap = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                MusicPlayerState.play(item, null)
                            },
                            onSwipePlayNext = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                MusicPlayerState.moveUpcomingTrack(upIdx, 0)
                            },
                            onSwipeRemove = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                MusicPlayerState.removeFromQueue(queueIdx)
                            },
                            onDragStart = {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                draggingUpcomingIndex = upIdx
                                dragOffsetPx = 0f
                            },
                            onDrag = { deltaY ->
                                dragOffsetPx += deltaY
                                val step = (dragOffsetPx / rowHeightPx).roundToInt()
                                if (step != 0) {
                                    val targetUp = (draggingUpcomingIndex + step).coerceIn(0, upcomingTracks.lastIndex)
                                    if (targetUp != draggingUpcomingIndex) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        MusicPlayerState.moveUpcomingTrack(draggingUpcomingIndex, targetUp)
                                        dragOffsetPx -= (targetUp - draggingUpcomingIndex) * rowHeightPx
                                        draggingUpcomingIndex = targetUp
                                    }
                                }
                            },
                            onDragEnd = {
                                draggingUpcomingIndex = -1
                                dragOffsetPx = 0f
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlagshipQueueSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = QueueHorizontalMargin, vertical = 6.dp),
    ) {
        Text(
            text = title,
            color = Color.White,
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
        )
        when {
            actionLabel != null && onAction != null -> {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onAction)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = actionLabel,
                        color = Color.White.copy(alpha = 0.90f),
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    )
                }
            }
            !subtitle.isNullOrBlank() -> {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.56f),
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun FlagshipQueueTrackRow(
    track: MusicTrack,
    dimmed: Boolean,
    nowPlaying: Boolean,
    isPlaying: Boolean,
    isDragging: Boolean,
    translationY: Float,
    showDragHandle: Boolean,
    swipeEnabled: Boolean,
    onTap: () -> Unit,
    onSwipePlayNext: () -> Unit,
    onSwipeRemove: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val thresholdPx = with(density) { SwipeActionThreshold.toPx() }
    var swipeOffsetX by remember { mutableFloatStateOf(0f) }

    val rowElevationScale by animateFloatAsState(
        targetValue = if (isDragging) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "queueDragScale",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(QueueRowHeight)
            .zIndex(if (isDragging) 10f else 0f),
    ) {
        // Swipe background action indicator when dragging horizontally
        if (abs(swipeOffsetX) > 6f) {
            val isPlayNext = swipeOffsetX > 0f
            val ready = abs(swipeOffsetX) >= thresholdPx
            val bgColor = if (isPlayNext) {
                Color(0xFF0A84FF).copy(alpha = if (ready) 0.42f else 0.20f)
            } else {
                Color(0xFFFF453A).copy(alpha = if (ready) 0.42f else 0.20f)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isPlayNext) Arrangement.Start else Arrangement.End,
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = QueueHorizontalMargin),
            ) {
                Icon(
                    painter = painterResource(
                        if (isPlayNext) R.drawable.flagship_playlist_play else R.drawable.flagship_remove,
                    ),
                    contentDescription = if (isPlayNext) "Play Next" else "Remove",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(swipeOffsetX.roundToInt(), translationY.roundToInt()) }
                .graphicsLayer {
                    scaleX = rowElevationScale
                    scaleY = rowElevationScale
                    alpha = when {
                        isDragging -> 0.96f
                        dimmed -> 0.62f
                        else -> 1f
                    }
                }
                .background(
                    when {
                        isDragging -> Color.White.copy(alpha = 0.14f)
                        nowPlaying -> Color.White.copy(alpha = 0.08f)
                        else -> Color.Transparent
                    },
                )
                .then(
                    if (swipeEnabled) {
                        Modifier.pointerInput(track.id) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    when {
                                        swipeOffsetX >= thresholdPx -> onSwipePlayNext()
                                        swipeOffsetX <= -thresholdPx -> onSwipeRemove()
                                    }
                                    swipeOffsetX = 0f
                                },
                                onDragCancel = { swipeOffsetX = 0f },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    swipeOffsetX = (swipeOffsetX + dragAmount).coerceIn(-thresholdPx * 1.45f, thresholdPx * 1.45f)
                                },
                            )
                        }
                    } else {
                        Modifier
                    },
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTap,
                )
                .padding(
                    start = QueueHorizontalMargin,
                    end = if (showDragHandle) RowEndPadding else QueueHorizontalMargin,
                ),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(RowArtSize)
                    .clip(RowArtShape)
                    .background(Color.White.copy(alpha = 0.08f)),
            ) {
                val url = track.thumbnailUrl?.highQualityThumbnail() ?: track.thumbnailUrl
                if (!url.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(url)
                            .size(CoilSize(160, 160))
                            .crossfade(true)
                            .build(),
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (nowPlaying) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f)),
                    ) {
                        AnimatedEqualizer(
                            isPlaying = isPlaying,
                            color = Color.White,
                            size = 18.dp,
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title.ifBlank { "Unknown Track" },
                    color = Color.White,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (track.artists.isNotBlank()) {
                    Text(
                        text = track.artists,
                        color = Color.White.copy(alpha = 0.65f),
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (showDragHandle) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = HandleSize, height = QueueRowHeight)
                        .pointerInput(track.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { onDragStart() },
                                onDragEnd = { onDragEnd() },
                                onDragCancel = { onDragEnd() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onDrag(dragAmount.y)
                                },
                            )
                        },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.flagship_drag_handle),
                        contentDescription = "Reorder",
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
