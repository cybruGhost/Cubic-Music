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

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositing
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.LyricsLine
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.lyrics.LyricsTranslationHelper
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.player.AirBeatsWordTimestamp
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.styles.AppleKaraokeSweepText
import com.darkxvenom.itune.ui.player.styles.AppleLyricsStagger
import com.darkxvenom.itune.ui.player.styles.withLetterMotionFeatures
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private const val ActiveLineViewportFraction = 0.055f
private val MinPastLineVisibleHeight = 72.dp
private const val TopFadeFraction = 0.10f
private const val BottomFadeStart = 0.62f
private const val InterludeGapMs = 4_000L
private const val ImmersiveDelayMs = 3_500L
private const val IdleRecenterDelayMs = 3_500L
private const val ScrollDirectionThresholdPx = 6L
private const val RecenterDurationMs = 950
private const val LyricsActiveZoom = 1.06f

private val LyricsFontSize = 32.sp
private val LyricsLineHeight = 40.sp

private val SmoothRecenterEasing = CubicBezierEasing(0.42f, 0f, 0.16f, 1f)
private val BlurStageRadii = floatArrayOf(0f, 5f, 12f)

private val SoftLightWhiteBoost = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 1.45f, 0f,
        ),
    ),
)

private class FlagshipLyricsPadding : PaddingValues {
    var heightPx = 0
    var densityValue = 1f

    private fun listHeightDp(): Dp = (heightPx / densityValue.coerceAtLeast(0.5f)).dp

    override fun calculateTopPadding(): Dp =
        maxOf(listHeightDp() * ActiveLineViewportFraction, MinPastLineVisibleHeight)

    override fun calculateBottomPadding(): Dp = listHeightDp() * 0.55f

    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = 0.dp
    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = 0.dp
}

private enum class DuetSide {
    START,
    END,
}

private sealed interface FlagshipLyricRow {
    val key: String

    data class Line(
        val index: Int,
        val entry: LyricsLine,
        val cleanText: String,
        val duetSide: DuetSide,
        val endMs: Long,
    ) : FlagshipLyricRow {
        override val key: String = "line_$index"
    }

    data class Interlude(
        val afterIndex: Int,
        val startMs: Long,
        val endMs: Long,
    ) : FlagshipLyricRow {
        override val key: String = "gap_$afterIndex"
    }
}

private fun parseDuetLine(raw: String): Pair<String, DuetSide> {
    val trimmed = raw.trim()
    return when {
        trimmed.startsWith("v2:", ignoreCase = true) -> trimmed.drop(3).trim() to DuetSide.END
        trimmed.startsWith("v1:", ignoreCase = true) -> trimmed.drop(3).trim() to DuetSide.START
        trimmed.startsWith("[v2]", ignoreCase = true) -> trimmed.drop(4).trim() to DuetSide.END
        trimmed.startsWith("[v1]", ignoreCase = true) -> trimmed.drop(4).trim() to DuetSide.START
        else -> trimmed to DuetSide.START
    }
}

private fun findFlagshipActiveLyricIndex(lines: List<LyricsLine>, positionMs: Long): Int {
    if (lines.isEmpty()) return -1
    var lo = 0
    var hi = lines.lastIndex
    var best = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (lines[mid].timeMs <= positionMs) {
            best = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return best
}

private fun buildFlagshipWordTimings(entry: LyricsLine, cleanText: String, endMs: Long): List<AirBeatsWordTimestamp> {
    if (entry.words.isNotEmpty()) {
        return entry.words.map { w ->
            AirBeatsWordTimestamp(
                text = w.text,
                startTime = w.startMs / 1000.0,
                endTime = (w.endMs.coerceAtLeast(w.startMs + 80L)) / 1000.0,
            )
        }
    }
    val rawWords = cleanText.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (rawWords.isEmpty()) return emptyList()
    val startMs = entry.timeMs.coerceAtLeast(0L)
    val duration = (endMs - startMs).coerceIn(600L, 6500L)
    val totalChars = rawWords.sumOf { it.length }.coerceAtLeast(1)
    var cursorMs = startMs.toDouble()
    return rawWords.mapIndexed { idx, word ->
        val slice = duration.toDouble() * word.length / totalChars
        val wStart = cursorMs / 1000.0
        val wEnd = (cursorMs + slice.coerceAtLeast(90.0)) / 1000.0
        cursorMs += slice
        val suffix = if (idx < rawWords.lastIndex) "$word " else word
        AirBeatsWordTimestamp(text = suffix, startTime = wStart, endTime = wEnd)
    }
}

private fun buildFlagshipLyricRows(lines: List<LyricsLine>): List<FlagshipLyricRow> {
    if (lines.isEmpty()) return emptyList()
    val rows = ArrayList<FlagshipLyricRow>(lines.size + 6)
    if (lines.first().timeMs > InterludeGapMs) {
        rows += FlagshipLyricRow.Interlude(-1, 0L, lines.first().timeMs)
    }
    lines.forEachIndexed { idx, line ->
        val nextStart = lines.getOrNull(idx + 1)?.timeMs ?: (line.timeMs + 5_000L)
        val (cleanText, side) = parseDuetLine(line.text)
        rows += FlagshipLyricRow.Line(
            index = idx,
            entry = line,
            cleanText = cleanText,
            duetSide = side,
            endMs = nextStart.coerceAtLeast(line.timeMs + 500L),
        )
        if (idx < lines.lastIndex) {
            val gapStart = line.timeMs + 3_200L
            if (nextStart - gapStart >= InterludeGapMs) {
                rows += FlagshipLyricRow.Interlude(idx, gapStart, nextStart)
            }
        }
    }
    return rows
}

/**
 * Flagship Player's dedicated Lyrics Screen:
 * - Soft-light translucent resting lines blending smoothly onto the live ambient/cover backdrop
 * - 32.sp/40.sp Bold typography aligned with the 60.dp flying header cover
 * - Top-anchored active line viewport (0.055f / MinPastLineVisibleHeight 72.dp) leaving 1 past line above
 * - 950ms cubic-bezier recenter scroll + 4s glowing interlude breather dots
 * - Depth blur ramp (0 / 5 / 12 dp) that sharpens when browsing
 * - Bottom-right circular Heart & Chevron buttons above SeekBar, auto-hiding after 3.5s downward scroll
 */
@Composable
internal fun FlagshipLyricsScreen(
    track: MusicTrack,
    isPlaying: Boolean,
    contentBottomInset: Dp,
    softLightOnBackdrop: Boolean,
    isActivePage: Boolean = true,
    onClose: () -> Unit,
    onImmersiveChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val motionSpec = remember(settingsState.lyricsAnimationStyle) {
        SettingsStore.lyricsMotionSpec(settingsState.lyricsAnimationStyle)
    }
    val lines = MusicPlayerState.lyrics.toList()
    val isLoading = MusicPlayerState.lyricsLoading
    val offsetMs = MusicPlayerState.lyricsOffsetMs

    val translationMap by LyricsTranslationHelper.currentSongTranslations.collectAsStateWithLifecycle()
    val targetLang = settingsState.lyricsTranslateLanguage
    LaunchedEffect(track.id, targetLang) {
        if (track.id.isNotBlank() && !translationMap.containsKey(track.id)) {
            LyricsTranslationHelper.getTranslationsForSong(view.context, track.id, targetLang)
        }
    }
    val translatedLines = translationMap[track.id]
    val alignedTranslations = remember(lines, translatedLines) {
        LyricsTranslationHelper.alignTranslationsToLines(lines, translatedLines)
    }

    val isUnsynced = remember(lines) {
        lines.size > 2 && lines.count { it.timeMs > 0L } <= 1
    }

    // 60fps interpolated clock for crisp karaoke sweep & interlude breather timing
    val clockMs = remember { mutableLongStateOf(MusicPlayerState.positionMs) }
    LaunchedEffect(isPlaying, track.id) {
        clockMs.longValue = MusicPlayerState.positionMs
        if (!isPlaying) return@LaunchedEffect
        var lastFrame = withFrameMillis { it }
        var basePos = MusicPlayerState.positionMs
        while (isActive) {
            withFrameMillis { now ->
                val dt = (now - lastFrame).coerceIn(0L, 120L)
                lastFrame = now
                basePos += dt
                val playerPos = MusicPlayerState.positionMs
                if (abs(playerPos - basePos) > 450L) basePos = playerPos
                clockMs.longValue = basePos
            }
        }
    }

    val effectivePos by remember(offsetMs) {
        derivedStateOf { (clockMs.longValue + offsetMs).coerceAtLeast(0L) }
    }

    val activeIndex by remember(lines, isUnsynced) {
        derivedStateOf {
            if (isUnsynced || lines.isEmpty()) -1 else findFlagshipActiveLyricIndex(lines, effectivePos)
        }
    }

    val rows = remember(lines) { buildFlagshipLyricRows(lines) }
    val rowOfLine = remember(rows, lines) {
        IntArray(lines.size).also { map ->
            rows.forEachIndexed { rowIdx, row -> if (row is FlagshipLyricRow.Line) map[row.index] = rowIdx }
        }
    }

    val activeInterlude by remember(rows, isUnsynced) {
        derivedStateOf {
            if (isUnsynced) Int.MIN_VALUE
            else rows.firstOrNull {
                it is FlagshipLyricRow.Interlude && effectivePos in it.startMs..it.endMs
            }?.let { (it as FlagshipLyricRow.Interlude).afterIndex } ?: Int.MIN_VALUE
        }
    }

    val initialRow = remember(track.id) {
        if (activeIndex in rowOfLine.indices) rowOfLine[activeIndex] else 0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialRow)
    var followPlayback by remember { mutableStateOf(true) }
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    val userScrolling by remember { derivedStateOf { isDragged || (listState.isScrollInProgress && !followPlayback) } }

    var immersive by remember { mutableStateOf(false) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage) immersive = false
    }

    LaunchedEffect(isActivePage, immersive, isDragged, listState.isScrollInProgress, lines.isEmpty()) {
        if (!isActivePage || immersive || isDragged || listState.isScrollInProgress || lines.isEmpty()) {
            return@LaunchedEffect
        }
        delay(ImmersiveDelayMs)
        immersive = true
    }

    LaunchedEffect(isDragged) {
        if (isDragged) {
            followPlayback = false
        }
    }

    LaunchedEffect(immersive) {
        onImmersiveChange(immersive)
    }

    val immersion by animateFloatAsState(
        targetValue = if (immersive) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
        label = "lyricsImmersion",
    )

    // Downward scroll hides controls quickly; upward scroll reveals them immediately
    LaunchedEffect(listState) {
        var prevOffset = listState.firstVisibleItemScrollOffset
        var prevIndex = listState.firstVisibleItemIndex
        var acc = 0L
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collectLatest { (idx, off) ->
                val dy = when {
                    idx == prevIndex -> (off - prevOffset).toLong()
                    idx > prevIndex -> ScrollDirectionThresholdPx + 1L
                    else -> -(ScrollDirectionThresholdPx + 1L)
                }
                prevIndex = idx
                prevOffset = off
                if (isDragged || !followPlayback) {
                    acc = if ((dy > 0 && acc < 0) || (dy < 0 && acc > 0)) dy else acc + dy
                    if (acc > ScrollDirectionThresholdPx) {
                        immersive = true
                        acc = 0L
                    } else if (acc < -ScrollDirectionThresholdPx) {
                        immersive = false
                        acc = 0L
                    }
                } else {
                    acc = 0L
                }
            }
    }

    LaunchedEffect(followPlayback, isDragged, listState.isScrollInProgress) {
        if (followPlayback) return@LaunchedEffect
        snapshotFlow { isDragged || listState.isScrollInProgress }.collectLatest { busy ->
            if (!busy) {
                delay(IdleRecenterDelayMs)
                followPlayback = true
            }
        }
    }

    val listPadding = remember { FlagshipLyricsPadding() }
    val stagger = remember(rows) { AppleLyricsStagger(rows.size + 1) }
    LaunchedEffect(stagger, motionSpec.risesWords) {
        if (motionSpec.risesWords) stagger.run()
    }

    // Smooth 950ms inertial recenter placing active line right near the top viewport band
    LaunchedEffect(activeIndex, activeInterlude, followPlayback, rows.size, motionSpec.risesWords) {
        if (!followPlayback || rows.isEmpty()) return@LaunchedEffect
        val targetRow = when {
            activeInterlude != Int.MIN_VALUE ->
                rows.indexOfFirst { it is FlagshipLyricRow.Interlude && it.afterIndex == activeInterlude }
            activeIndex in rowOfLine.indices -> rowOfLine[activeIndex]
            else -> -1
        }
        if (targetRow !in rows.indices) return@LaunchedEffect

        val layoutInfo = listState.layoutInfo
        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetRow }
        val topPadPx = with(density) { listPadding.calculateTopPadding().toPx() }
        if (visibleItem != null) {
            val delta = visibleItem.offset - topPadPx
            if (abs(delta) > 6f) {
                if (motionSpec.risesWords) {
                    stagger.anchorRow = targetRow
                    listState.scroll {
                        var prev = 0f
                        animate(
                            initialValue = 0f,
                            targetValue = delta,
                            animationSpec = tween(durationMillis = RecenterDurationMs, easing = SmoothRecenterEasing),
                        ) { value, _ ->
                            val consumed = scrollBy(value - prev)
                            prev += consumed
                            if (consumed != 0f) {
                                for (item in listState.layoutInfo.visibleItemsInfo) {
                                    if (item.index > targetRow) {
                                        stagger.holdBack(item.index, consumed * 0.35f)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    listState.animateScrollBy(
                        value = delta,
                        animationSpec = tween(durationMillis = RecenterDurationMs, easing = SmoothRecenterEasing),
                    )
                }
            }
        } else {
            listState.animateScrollToItem(index = targetRow, scrollOffset = (-topPadPx).roundToInt())
        }
    }

    val listCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val softLightEnabled = softLightOnBackdrop && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { immersive = !immersive },
                )
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header Zone matching MorphingCover (60.dp at 36.dp) & MorphingSongInfo (no X close button)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = statusTop + FlagshipHeaderArtTopFromStatus,
                        start = FlagshipHeaderArtX,
                        end = FlagshipHeaderArtX,
                        bottom = 10.dp,
                    ),
            ) {
                // Clickable hit target aligned directly over the flying 60.dp cover art to collapse Lyrics
                Box(
                    modifier = Modifier
                        .size(FlagshipHeaderArtSize)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onClose() },
                )
            }

            // Main Lyrics body: shrinks above controls when shown, expands full height when hidden (respecting nav bar)
            val navBottomPx = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().roundToPx() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val insetPx = maxOf(navBottomPx, (contentBottomInset * (1f - immersion)).roundToPx().coerceAtLeast(0))
                        val h = (constraints.maxHeight - insetPx).coerceAtLeast(0)
                        val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                        layout(placeable.width, constraints.maxHeight) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .onGloballyPositioned { coords ->
                        val insetPx = maxOf(navBottomPx, with(density) { (contentBottomInset * (1f - immersion)).roundToPx() }.coerceAtLeast(0))
                        listPadding.heightPx = (coords.size.height - insetPx).coerceAtLeast(0)
                        listPadding.densityValue = density.density
                        listCoords[0] = coords
                    },
            ) {
                when {
                    isLoading && lines.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                        }
                    }

                    lines.isEmpty() -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 40.dp, vertical = 24.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.flagship_lyrics),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(44.dp),
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Lyrics Unavailable",
                                color = Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Tap below to search lyrics again for this track.",
                                color = Color.White.copy(alpha = 0.65f),
                                fontFamily = SFProDisplay,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(18.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        MusicPlayerState.refreshLyrics()
                                    }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "Retry Lyrics",
                                    color = Color.White,
                                    fontFamily = SFProDisplay,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }

                    else -> {
                        val bottomFadeStart by animateFloatAsState(
                            targetValue = if (immersive) 0.90f else BottomFadeStart,
                            animationSpec = tween(240),
                            label = "lyricsBottomFade",
                        )
                        LazyColumn(
                            state = listState,
                            contentPadding = listPadding,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (!softLightEnabled) {
                                        Modifier.flagshipVerticalListFade(
                                            topFadeFraction = TopFadeFraction,
                                            bottomFadeStart = bottomFadeStart,
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            itemsIndexed(
                                items = rows,
                                key = { _, row -> row.key },
                            ) { rowIndex, row ->
                                when (row) {
                                    is FlagshipLyricRow.Interlude -> {
                                        val active = activeInterlude == row.afterIndex
                                        FlagshipInterludeDots(
                                            active = active,
                                            startMs = row.startMs,
                                            endMs = row.endMs,
                                            positionProvider = { effectivePos },
                                            modifier = Modifier.padding(
                                                horizontal = FlagshipHeaderArtX,
                                                vertical = 12.dp,
                                            ),
                                        )
                                    }

                                    is FlagshipLyricRow.Line -> {
                                        val isCurrent = row.index == activeIndex
                                        val isPast = activeIndex >= 0 && row.index < activeIndex
                                        val isUpcoming = activeIndex >= 0 && row.index > activeIndex
                                        val dist = if (activeIndex < 0) 0 else abs(row.index - activeIndex)
                                        val blurRadiusPx = if (isUnsynced || userScrolling || dist == 0) {
                                            0f
                                        } else {
                                            BlurStageRadii[dist.coerceIn(0, BlurStageRadii.lastIndex)]
                                        }
                                        val lineAlpha by animateFloatAsState(
                                            targetValue = when {
                                                isUnsynced || isCurrent -> 1f
                                                userScrolling -> 0.80f
                                                isUpcoming -> 0.50f
                                                isPast -> 0.24f
                                                else -> 0.38f
                                            },
                                            animationSpec = tween(durationMillis = 360),
                                            label = "flagshipLineAlpha",
                                        )
                                        val lineScale by animateFloatAsState(
                                            targetValue = when {
                                                isUnsynced -> 1f
                                                isCurrent -> LyricsActiveZoom
                                                isUpcoming -> 0.98f
                                                isPast -> 0.93f
                                                else -> 0.95f
                                            },
                                            animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f),
                                            label = "flagshipLineScale",
                                        )
                                        val blurEffect = FlagshipBlurCache.get(blurRadiusPx, TileMode.Decal)
                                        val transText = alignedTranslations[row.index]

                                        FlagshipLyricLineItem(
                                            entry = row.entry,
                                            cleanText = row.cleanText,
                                            duetSide = row.duetSide,
                                            endMs = row.endMs,
                                            translation = transText,
                                            replaceOriginal = settingsState.lyricsReplaceOriginal && !transText.isNullOrBlank(),
                                            isCurrent = isCurrent,
                                            isUnsynced = isUnsynced,
                                            motionSpec = motionSpec,
                                            staggerLagProvider = { if (motionSpec.risesWords) stagger.lagOf(rowIndex) else 0f },
                                            positionProvider = { effectivePos },
                                            softLight = softLightEnabled,
                                            bottomFadeStart = bottomFadeStart,
                                            listCoords = listCoords,
                                            alpha = lineAlpha,
                                            scale = lineScale,
                                            blurEffect = blurEffect,
                                            onClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                followPlayback = true
                                                immersive = false
                                                MusicPlayerState.seekTo((row.entry.timeMs - offsetMs).coerceAtLeast(0L))
                                            },
                                        )
                                    }
                                }
                            }

                            item(key = "lyrics_source_footer") {
                                FlagshipLyricsSourceFooter(
                                    onRefresh = {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        MusicPlayerState.refreshLyrics()
                                    },
                                    modifier = Modifier.padding(
                                        start = FlagshipHeaderArtX,
                                        end = FlagshipHeaderArtX,
                                        top = 24.dp,
                                        bottom = 16.dp,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlagshipLyricLineItem(
    entry: LyricsLine,
    cleanText: String,
    duetSide: DuetSide,
    endMs: Long,
    translation: String?,
    replaceOriginal: Boolean,
    isCurrent: Boolean,
    isUnsynced: Boolean,
    motionSpec: SettingsStore.LyricsMotionSpec,
    staggerLagProvider: () -> Float,
    positionProvider: () -> Long,
    softLight: Boolean,
    bottomFadeStart: Float,
    listCoords: Array<LayoutCoordinates?>,
    alpha: Float,
    scale: Float,
    blurEffect: androidx.compose.ui.graphics.RenderEffect?,
    onClick: () -> Unit,
) {
    val textAlign = if (duetSide == DuetSide.END) TextAlign.End else TextAlign.Start
    val originX = if (duetSide == DuetSide.END) 1f else 0f

    val lineStyle = TextStyle(
        fontFamily = SFProDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = LyricsFontSize,
        lineHeight = LyricsLineHeight,
        letterSpacing = (-0.5).sp,
        textAlign = textAlign,
    ).withLetterMotionFeatures(motionSpec.risesWords)

    val rowCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val softLayer = if (softLight) rememberGraphicsLayer() else null
    val litLayer = if (softLight) rememberGraphicsLayer() else null

    val lineModifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = FlagshipHeaderArtX, vertical = 10.dp)
        .then(if (softLight) Modifier.onPlaced { rowCoords[0] = it } else Modifier)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = staggerLagProvider()
            transformOrigin = TransformOrigin(originX, 0.5f)
            if (!softLight) {
                this.alpha = alpha
                if (blurEffect != null) renderEffect = blurEffect
            } else {
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
        }
        .then(
            if (softLight && softLayer != null && litLayer != null) {
                Modifier.drawWithContent {
                    if (size.width < 1f || size.height < 1f) return@drawWithContent
                    val mask = computeEdgeFadeMask(this, listCoords[0], rowCoords[0], bottomFadeStart)
                    if (isCurrent) {
                        litLayer.alpha = 1f
                        litLayer.blendMode = BlendMode.SrcOver
                        litLayer.renderEffect = blurEffect
                        litLayer.compositingStrategy = if (mask != null) LayerCompositing.Offscreen else LayerCompositing.Auto
                        litLayer.record {
                            this@drawWithContent.drawContent()
                            if (mask != null) drawRect(brush = mask, blendMode = BlendMode.DstIn)
                        }
                        drawLayer(litLayer)
                    } else {
                        softLayer.alpha = (0.60f * alpha).coerceIn(0f, 0.95f)
                        softLayer.blendMode = BlendMode.Softlight
                        softLayer.renderEffect = blurEffect
                        softLayer.colorFilter = SoftLightWhiteBoost
                        softLayer.compositingStrategy = if (mask != null) LayerCompositing.Offscreen else LayerCompositing.Auto
                        softLayer.record {
                            this@drawWithContent.drawContent()
                            if (mask != null) drawRect(brush = mask, blendMode = BlendMode.DstIn)
                        }
                        drawLayer(softLayer)
                    }
                }
            } else {
                Modifier
            },
        )
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 4.dp)

    val displayText = if (replaceOriginal && !translation.isNullOrBlank()) translation else cleanText
    Column(
        horizontalAlignment = if (duetSide == DuetSide.END) Alignment.End else Alignment.Start,
        modifier = lineModifier,
    ) {
        if (isCurrent && !isUnsynced && motionSpec.isKaraokeSweep) {
            val words = remember(entry, displayText, endMs, replaceOriginal) {
                val baseEntry = if (replaceOriginal) entry.copy(words = emptyList()) else entry
                buildFlagshipWordTimings(baseEntry, displayText, endMs)
            }
            val activeAmplitude = remember { { 1f } }
            val mutedBase = remember { ColorProducer { Color.White.copy(alpha = 0.42f) } }
            AppleKaraokeSweepText(
                text = displayText,
                words = words,
                positionProvider = positionProvider,
                waveAmplitudeProvider = activeAmplitude,
                baseColor = mutedBase,
                highlightColor = Color.White,
                fontSize = LyricsFontSize,
                lineHeight = LyricsLineHeight,
                fontFamily = SFProDisplay,
                highBloom = motionSpec.shaded,
                textAlign = textAlign,
                fontWeight = FontWeight.Bold,
                wordMotion = motionSpec.risesWords,
                waveShader = motionSpec.usesWaveShader,
                glowEnabled = motionSpec.shaded,
            )
        } else {
            Text(
                text = displayText,
                style = lineStyle,
                color = if (isCurrent || isUnsynced) Color.White else Color.White.copy(alpha = 0.92f),
            )
        }

        if (!replaceOriginal && !translation.isNullOrBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = translation,
                color = if (isCurrent) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.62f),
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                textAlign = textAlign,
            )
        }
    }
}

private fun computeEdgeFadeMask(
    scope: DrawScope,
    listCoords: LayoutCoordinates?,
    rowCoords: LayoutCoordinates?,
    bottomFadeFraction: Float = BottomFadeStart,
): Brush? {
    val lc = listCoords ?: return null
    val rc = rowCoords ?: return null
    if (!lc.isAttached || !rc.isAttached) return null
    val listH = lc.size.height.toFloat()
    val rowH = scope.size.height
    if (listH <= 1f || rowH <= 1f) return null

    val rowTopInList = lc.localPositionOf(rc, Offset.Zero).y
    val rowBottomInList = rowTopInList + rowH
    val topEnd = listH * TopFadeFraction
    val bottomStart = listH * bottomFadeFraction

    if (rowTopInList >= topEnd && rowBottomInList <= bottomStart) return null

    val alphaAtTop = when {
        rowTopInList <= 0f -> 0f
        rowTopInList < topEnd -> (rowTopInList / topEnd).coerceIn(0f, 1f)
        else -> 1f
    }
    val alphaAtBottom = when {
        rowBottomInList >= listH -> 0f
        rowBottomInList > bottomStart -> (1f - (rowBottomInList - bottomStart) / (listH - bottomStart)).coerceIn(0f, 1f)
        else -> 1f
    }

    val stops = buildList {
        add(0f to Color.Black.copy(alpha = alphaAtTop))
        val topStopPos = ((topEnd - rowTopInList) / rowH).coerceIn(0.01f, 0.98f)
        if (rowTopInList < topEnd && rowBottomInList > topEnd) {
            add(topStopPos to Color.Black)
        }
        val bottomStopPos = ((bottomStart - rowTopInList) / rowH).coerceIn(0.02f, 0.99f)
        if (rowBottomInList > bottomStart && rowTopInList < bottomStart) {
            add(bottomStopPos to Color.Black)
        }
        add(1f to Color.Black.copy(alpha = alphaAtBottom))
    }.sortedBy { it.first }

    if (stops.size < 2) return null
    return Brush.verticalGradient(colorStops = stops.toTypedArray())
}

@Composable
private fun FlagshipInterludeDots(
    active: Boolean,
    startMs: Long,
    endMs: Long,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier,
) {
    val visibleAlpha by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = RecenterDurationMs, easing = FastOutSlowInEasing),
        label = "flagshipInterludeAlpha",
    )
    if (visibleAlpha <= 0.01f) return

    val infinite = rememberInfiniteTransition(label = "interludeBreather")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "interludePulse",
    )

    val span = (endMs - startMs).coerceAtLeast(1L)
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.graphicsLayer {
            alpha = visibleAlpha
            val breathScale = 0.92f + 0.14f * pulse
            scaleX = breathScale
            scaleY = breathScale
            transformOrigin = TransformOrigin(0f, 0.5f)
        },
    ) {
        val elapsedFrac = ((positionProvider() - startMs).toFloat() / span).coerceIn(0f, 1f)
        repeat(3) { idx ->
            val dotStart = idx / 3f
            val dotEnd = (idx + 1) / 3f
            val dotFill = ((elapsedFrac - dotStart) / (dotEnd - dotStart)).coerceIn(0f, 1f)
            val wave = 0.5f + 0.5f * sin(pulse * PI.toFloat() + idx * 0.9f)
            val sizeDp = (10f + 4f * wave + 2f * dotFill).dp
            Box(
                modifier = Modifier
                    .size(sizeDp)
                    .clip(CircleShape)
                    .background(
                        Color.White.copy(alpha = (0.36f + 0.64f * maxOf(dotFill, wave * 0.45f))),
                    ),
            )
        }
    }
}

@Composable
private fun FlagshipLyricsSourceFooter(
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Synced Lyrics",
                color = Color.White.copy(alpha = 0.90f),
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
            Text(
                text = "Tap any line to jump to that moment",
                color = Color.White.copy(alpha = 0.55f),
                fontFamily = SFProDisplay,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onRefresh)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            Text(
                text = "Refresh",
                color = Color.White,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
            )
        }
    }
}
