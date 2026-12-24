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

package com.darkxvenom.itune.ui.wrap

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.data.model.toMusicTrack
import com.darkxvenom.itune.data.wrap.WrapRepository
import com.darkxvenom.itune.data.wrap.WrapSlideId
import com.darkxvenom.itune.data.wrap.YearWrapData
import com.darkxvenom.itune.ui.artist.theme.SFProDisplay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

private const val WRAP_SLIDE_DURATION_MS = 6_200
private const val WRAP_DEEP_DIVE_DURATION_MS = 7_600

@Composable
fun WrapExperienceDialog(
    data: YearWrapData,
    displayName: String,
    initialSlide: WrapSlideId = WrapSlideId.INTRO_GATE,
    revealOrigin: Offset? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val selectedTheme by WrapRepository.selectedTheme.collectAsStateWithLifecycle()

    LaunchedEffect(data.year) {
        WrapRepository.warmForPresentation(context, data)
    }

    val pages = remember(data) {
        WrapSlideId.ordered.filter { slide ->
            when (slide) {
                WrapSlideId.LISTENING_AGE_TEASER, WrapSlideId.LISTENING_AGE_REVEAL -> data.listeningAge != null
                WrapSlideId.TOP_ALBUM_REVEAL, WrapSlideId.TOP_5_ALBUMS -> data.topAlbums.isNotEmpty()
                else -> true
            }
        }
    }

    val startIdx = pages.indexOf(initialSlide).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = startIdx, pageCount = { pages.size })
    val current by remember(pagerState, pages) {
        derivedStateOf { pagerState.currentPage.coerceIn(0, pages.lastIndex) }
    }
    val currentSlide = pages[current]
    val subCount = currentSlide.subPageCount(data)
    var currentSubIndex by remember { mutableIntStateOf(0) }
    var pendingRewindSub by remember { mutableIntStateOf(0) }
    val sceneTheme = sceneThemeFor(currentSlide)

    val effectiveSub = currentSubIndex.coerceIn(0, (subCount - 1).coerceAtLeast(0))
    val hideTopChrome = subCount > 1 && effectiveSub > 0

    var isAutoPlayPaused by remember { mutableStateOf(false) }
    var isHoldingTouch by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    val progress = remember { Animatable(0f) }

    LaunchedEffect(current) {
        currentSubIndex = if (pendingRewindSub > 0) {
            val target = pendingRewindSub.coerceIn(0, (pages[current].subPageCount(data) - 1).coerceAtLeast(0))
            pendingRewindSub = 0
            target
        } else {
            0
        }
    }

    // Background Soundtrack: auto-play user's #1 most played song in background
    val anthemStat = remember(data) { data.topSongs.firstOrNull() }
    var wrapStartedTrackId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(anthemStat?.songId) {
        val top = anthemStat ?: return@LaunchedEffect
        val curId = MusicPlayerState.currentTrack?.id
        if (curId != top.songId) {
            wrapStartedTrackId = top.songId
            MusicPlayerState.play(
                track = top.toSong().toMusicTrack(),
                expandPlayer = false,
                autoPlay = !isAutoPlayPaused,
            )
        } else if (!MusicPlayerState.isPlaying && !isAutoPlayPaused) {
            wrapStartedTrackId = top.songId
            MusicPlayerState.togglePlayPause()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val startedId = wrapStartedTrackId
            if (startedId != null && MusicPlayerState.currentTrack?.id == startedId && MusicPlayerState.isPlaying) {
                MusicPlayerState.pause()
            }
        }
    }

    fun toggleWrapPause() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        val nextPaused = !isAutoPlayPaused
        isAutoPlayPaused = nextPaused
        if (nextPaused) {
            if (MusicPlayerState.isPlaying) MusicPlayerState.pause()
        } else {
            val top = anthemStat
            if (top != null && MusicPlayerState.currentTrack == null) {
                wrapStartedTrackId = top.songId
                MusicPlayerState.play(top.toSong().toMusicTrack(), expandPlayer = false, autoPlay = true)
            } else if (!MusicPlayerState.isPlaying && MusicPlayerState.currentTrack != null) {
                MusicPlayerState.togglePlayPause()
            }
        }
    }

    fun advanceSlide() {
        val maxSub = (pages[current].subPageCount(data) - 1).coerceAtLeast(0)
        if (currentSubIndex < maxSub) {
            currentSubIndex++
            return
        }
        if (current < pages.lastIndex) {
            scope.launch {
                pagerState.animateScrollToPage(
                    page = current + 1,
                    animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    fun rewindSlide() {
        if (currentSubIndex > 0) {
            currentSubIndex--
            return
        }
        if (current > 0) {
            val prevSlide = pages[current - 1]
            pendingRewindSub = (prevSlide.subPageCount(data) - 1).coerceAtLeast(0)
            scope.launch {
                pagerState.animateScrollToPage(
                    page = current - 1,
                    animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    val effectivePaused = isAutoPlayPaused || isHoldingTouch || showShareSheet || currentSlide == WrapSlideId.FINAL_POSTER

    LaunchedEffect(current, effectiveSub) {
        progress.snapTo(if (currentSlide == WrapSlideId.FINAL_POSTER) 1f else 0f)
    }

    LaunchedEffect(current, effectiveSub, effectivePaused) {
        if (currentSlide == WrapSlideId.FINAL_POSTER) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (effectivePaused) {
            progress.stop()
            return@LaunchedEffect
        }
        val durationMs = if (hideTopChrome) WRAP_DEEP_DIVE_DURATION_MS else WRAP_SLIDE_DURATION_MS
        val remainingFraction = (1f - progress.value).coerceIn(0f, 1f)
        val remainingMs = (remainingFraction * durationMs).toInt().coerceAtLeast(120)
        val result = progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing),
        )
        if (result.endReason == AnimationEndReason.Finished && !effectivePaused) {
            advanceSlide()
        }
    }

    val targetChromeInk = if (sceneTheme.topBarLightInk) Color(0xFF131315) else Color.White
    val chromeInk by animateColorAsState(targetChromeInk, tween(360), label = "wrapChromeInk")
    val stageBg by animateColorAsState(sceneTheme.baseBg, tween(450), label = "wrapStageBg")

    val revealProgress = remember(revealOrigin) { Animatable(if (revealOrigin != null) 0f else 1f) }
    LaunchedEffect(revealOrigin) {
        if (revealOrigin != null) {
            revealProgress.snapTo(0f)
            revealProgress.animateTo(1f, tween(durationMillis = 540, easing = FastOutSlowInEasing))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val revealShape = if (revealOrigin != null && revealProgress.value < 0.999f) {
            GenericShape { size, _ ->
                val cx = revealOrigin.x.coerceIn(0f, size.width)
                val cy = revealOrigin.y.coerceIn(0f, size.height)
                val maxR = hypot(maxOf(cx, size.width - cx), maxOf(cy, size.height - cy)) + 64f
                val r = 44f + (maxR - 44f) * revealProgress.value
                addOval(Rect(cx - r, cy - r, cx + r, cy + r))
            }
        } else null

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (revealShape != null) {
                        Modifier.graphicsLayer {
                            clip = true
                            shape = revealShape
                            val s = 0.90f + 0.10f * revealProgress.value
                            scaleX = s
                            scaleY = s
                            alpha = (0.35f + 0.65f * revealProgress.value).coerceIn(0f, 1f)
                        }
                    } else Modifier,
                )
                .background(stageBg)
                .pointerInput(current, pages.size) {
                    detectTapGestures(
                        onPress = {
                            isHoldingTouch = true
                            tryAwaitRelease()
                            isHoldingTouch = false
                        },
                        onTap = { offset ->
                            if (offset.x < size.width * 0.30f) {
                                rewindSlide()
                            } else if (current < pages.lastIndex) {
                                advanceSlide()
                            }
                        },
                    )
                },
        ) {
            // 3D Perspective Cube/Hinge HorizontalPager across all Editorial Slides.
            // Lock outer swipe on FINAL_POSTER so horizontal gestures only flip the poster cards.
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = currentSlide != WrapSlideId.FINAL_POSTER,
            ) { pageIdx ->
                val slideId = pages[pageIdx]
                val slideTheme = sceneThemeFor(slideId)
                val pageOffset = (pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction
                val absOffset = abs(pageOffset).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            transformOrigin = if (pageOffset < 0f) {
                                TransformOrigin(1f, 0.5f)
                            } else {
                                TransformOrigin(0f, 0.5f)
                            }
                            rotationY = pageOffset * -28f
                            cameraDistance = 14f * density
                            val s = 1f - 0.08f * absOffset
                            scaleX = s
                            scaleY = s
                            alpha = 1f - 0.40f * absOffset
                        },
                ) {
                    WrapSceneBackdrop(theme = slideTheme)

                    WrapSlideBody(
                        slide = slideId,
                        data = data,
                        displayName = displayName,
                        isActive = pageIdx == current,
                        subIndex = if (pageIdx == current) effectiveSub else 0,
                        selectedTheme = selectedTheme,
                        onSelectTheme = { WrapRepository.setThemePreset(context, it) },
                        onPlaySong = { song ->
                            wrapStartedTrackId = song.songId
                            isAutoPlayPaused = false
                            MusicPlayerState.play(song.toSong().toMusicTrack(), expandPlayer = false)
                        },
                        onSharePoster = { showShareSheet = true },
                        onReplayFromStart = {
                            scope.launch {
                                isAutoPlayPaused = false
                                currentSubIndex = 0
                                pagerState.animateScrollToPage(0, animationSpec = tween(550))
                            }
                        },
                    )
                }
            }

            // Minimal Editorial Top Overlay: hides smoothly during nested inside-slide deep-dives,
            // then slides cleanly back down when returning to the main story flow.
            AnimatedVisibility(
                visible = !hideTopChrome,
                enter = slideInVertically(
                    initialOffsetY = { -it },
                    animationSpec = tween(360, easing = FastOutSlowInEasing),
                ) + fadeIn(tween(260)),
                exit = slideOutVertically(
                    targetOffsetY = { -it },
                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                ) + fadeOut(tween(220)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        pages.indices.forEach { index ->
                            val segProgress = when {
                                index < current -> 1f
                                index == current -> progress.value
                                else -> 0f
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.6.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(chromeInk.copy(alpha = 0.22f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(segProgress.coerceIn(0f, 1f))
                                        .background(chromeInk),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.ic_itune_waves),
                                contentDescription = "iTune",
                                colorFilter = ColorFilter.tint(chromeInk),
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${data.year} Wrap",
                                color = chromeInk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = SFProDisplay,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = ::toggleWrapPause,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = if (isAutoPlayPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = if (isAutoPlayPaused) "Play" else "Pause",
                                    tint = chromeInk,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(2.dp))
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = chromeInk,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Minimal discreet progress dots along the bottom ONLY during nested sub-slides
            AnimatedVisibility(
                visible = hideTopChrome,
                enter = fadeIn(tween(260)),
                exit = fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(subCount) { idx ->
                        val activeDot = idx == effectiveSub
                        Box(
                            modifier = Modifier
                                .height(3.5.dp)
                                .width(if (activeDot) 20.dp else 7.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (activeDot) Color.White else Color.White.copy(alpha = 0.36f),
                                ),
                        )
                    }
                }
            }
        }
    }

    if (showShareSheet) {
        WrapShareSheet(
            data = data,
            displayName = displayName,
            initialTheme = selectedTheme,
            focusSlide = currentSlide,
            onDismiss = { showShareSheet = false },
        )
    }
}
