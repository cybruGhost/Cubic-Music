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
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.darkxvenom.itune.R
import com.darkxvenom.itune.audio.AudioOutputManager
import com.darkxvenom.itune.backend.AudioDownloader
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.backend.lyrics.LyricsTranslationHelper
import com.darkxvenom.itune.data.artist.CanvasSource
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.artist.canvas.CanvasArtworkPlayer
import com.darkxvenom.itune.ui.artist.canvas.CanvasContentMode
import com.darkxvenom.itune.ui.player.CanvasKineticLyricsOverlay
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.rememberTrackCanvasArtwork
import com.darkxvenom.itune.ui.player.studio.FlagshipStudioMenuAction
import com.darkxvenom.itune.ui.player.studio.SeekBarStyle
import com.darkxvenom.itune.ui.player.studio.SeekBarTrack
import com.darkxvenom.itune.ui.player.studio.rememberFlagshipLayoutTweaks
import com.darkxvenom.itune.ui.player.studio.rememberFlagshipMenuLayout
import com.darkxvenom.itune.ui.player.styles.makeStyleTimeString
import com.darkxvenom.itune.ui.player.toggleCanvasControlsOnTap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private const val EdgeCoverFraction = 0.63f
private const val FrostedEdgeFadeFraction = 0.22f
private const val CoverSideFadeFraction = 0.20f
private const val BackdropSolidAt = 0.18f

private fun smoothstep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpF(start: Float, stop: Float, t: Float): Float = start + (stop - start) * t

private class MutableCornerShape : Shape {
    var cornerPx = 0f

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = cornerPx.coerceAtLeast(0f)
        return if (c <= 0.5f) {
            Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        } else {
            Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(c, c)))
        }
    }
}

private class MutableWindowClipShape : Shape {
    var left = 0f
    var top = 0f
    var width = 1f
    var height = 1f
    var cornerPx = 0f

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = cornerPx.coerceAtLeast(0f)
        val rect = Rect(left, top, left + width.coerceAtLeast(1f), top + height.coerceAtLeast(1f))
        return if (c <= 0.5f) {
            Outline.Rectangle(rect)
        } else {
            Outline.Rounded(RoundRect(rect, CornerRadius(c, c)))
        }
    }
}

/**
 * Full-fidelity Flagship Player orchestrating:
 * - Zero-recomposition SheetPillGlass -> SheetBackdrop morph (0..1 sheetProgress)
 * - Exact Layer Stack: SheetBackdrop + CoverReflection(steady=true) + CoverVeil + CoverBox(Blurred + Crisp 22% quintic fade + SongCarousel swipe) -> 40dp Progressive CoverFrost + Glare-aware ControlsShade
 * - Exact Flagship widgets: TransportIcons (Three / 10s / Queue), Rubber-Band SeekBar, SongInfoRow, VolumeRow / CardDeck
 * - Exact Segmented Pill-Morphing Lyrics & Queue screens sharing a 60.dp flying artwork header & MorphingSongInfo
 */
@Composable
fun FlagshipPlayerScreen(
    track: MusicTrack,
    sheetProgress: Float,
    sheetProgressProvider: () -> Float = { sheetProgress },
    miniPlayerRectPx: Rect?,
    anyPopupOpen: Boolean = false,
    onCollapse: () -> Unit,
    onOpenMoreMenu: (anchorX: Float, anchorY: Float) -> Unit,
    onOpenOutputPopup: (anchorX: Float, anchorY: Float) -> Unit,
    onOpenEnginePopup: (anchorX: Float, anchorY: Float) -> Unit = { _, _ -> },
    onOpenCustomize: () -> Unit = {},
    onOpenStyleSelector: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val audioOutputState by AudioOutputManager.state.collectAsStateWithLifecycle()

    val spOver02 by remember { derivedStateOf { sheetProgressProvider() > 0.02f } }
    val spOver12 by remember { derivedStateOf { sheetProgressProvider() > 0.12f } }
    val spOver20 by remember { derivedStateOf { sheetProgressProvider() > 0.20f } }
    val spOver35 by remember { derivedStateOf { sheetProgressProvider() > 0.35f } }
    val spOver45 by remember { derivedStateOf { sheetProgressProvider() > 0.45f } }
    val spBelow50 by remember { derivedStateOf { sheetProgressProvider() < 0.50f } }
    val spOver72 by remember { derivedStateOf { sheetProgressProvider() > 0.72f } }
    val spOver78 by remember { derivedStateOf { sheetProgressProvider() > 0.78f } }
    val spOver85 by remember { derivedStateOf { sheetProgressProvider() > 0.85f } }
    val spSettled by remember { derivedStateOf { sheetProgressProvider() > 0.92f } }

    val isPlaying = MusicPlayerState.isPlaying
    val isLoading = MusicPlayerState.isLoading
    val playbackState = MusicPlayerState.playbackState
    val positionMs = MusicPlayerState.positionMs
    val durationMs = MusicPlayerState.durationMs
    val shuffleEnabled = MusicPlayerState.shuffleEnabled
    val endlessEnabled = MusicPlayerState.endlessQueueEnabled
    val repeatMode = MusicPlayerState.repeatMode
    val isFavorite = MusicPlayerState.isFavorite(track.id)

    val isLyricsOpen = MusicPlayerState.lyricsOpen
    val isQueueOpen = MusicPlayerState.queueOpen
    val isPageOpen = isLyricsOpen || isQueueOpen
    var activePageKind by remember { mutableIntStateOf(0) } // 1 = Lyrics, 2 = Queue
    if (isLyricsOpen) activePageKind = 1
    else if (isQueueOpen) activePageKind = 2

    val artUrl = track.thumbnailUrl?.highQualityThumbnail() ?: track.thumbnailUrl
    val ambient = rememberFlagshipAmbientColors()
    FollowArtworkAmbient(ambient, artUrl)
    val carousel = rememberFlagshipSongCarousel()

    val edgeToEdge = settingsState.flagshipCoverStyle != SettingsStore.FLAGSHIP_COVER_SQUARED
    val backdropMode = settingsState.flagshipBackdrop
    val transportMode = settingsState.flagshipTransportLayout
    val barMode = settingsState.flagshipBarStyle
    val translationMap by LyricsTranslationHelper.currentSongTranslations.collectAsStateWithLifecycle()
    LaunchedEffect(track.id, settingsState.lyricsTranslateLanguage) {
        if (track.id.isNotBlank() && !translationMap.containsKey(track.id)) {
            LyricsTranslationHelper.getTranslationsForSong(
                context,
                track.id,
                settingsState.lyricsTranslateLanguage,
            )
        }
    }
    val songTranslations = translationMap[track.id]

    val pageProgress by animateFloatAsState(
        targetValue = if (isPageOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 210f),
        label = "flagshipPageProgress",
    )

    var expandMenuOpen by remember { mutableStateOf(false) }
    val menuLayout = rememberFlagshipMenuLayout()
    var lyricsImmersive by remember { mutableStateOf(false) }
    var queueImmersive by remember { mutableStateOf(false) }
    if (!isLyricsOpen) lyricsImmersive = false
    if (!isQueueOpen) queueImmersive = false
    LaunchedEffect(track.id, anyPopupOpen, spSettled) {
        if (!spSettled || anyPopupOpen) expandMenuOpen = false
    }

    // ── Canvas Video State & One-Tap Control Minimize ──
    val canvas = rememberTrackCanvasArtwork(
        track = track,
        animatedArtworkEnabled = settingsState.animatedArtwork,
        canvasOverCellular = settingsState.canvasOverCellular,
        prioritizeSpotifyCanvas = settingsState.prioritizeSpotifyCanvas,
        spotifyToken = settingsState.spotifySpdcToken,
    )
    var canvasAspect by remember(canvas?.url) { mutableFloatStateOf(0f) }
    var canvasRendered by remember(canvas?.url) { mutableStateOf(false) }
    val canvasCover = remember(canvas?.url) { mutableFloatStateOf(0f) }
    var liveCanvasFrame by remember(canvas?.url) { mutableStateOf<ImageBitmap?>(null) }
    var controlsMinimized by remember(track.id) { mutableStateOf(false) }

    val isSpotifyCanvas = canvas?.source == CanvasSource.SPOTIFY
    val isPortraitCanvas = !isSpotifyCanvas && canvas != null && canvasAspect > 0f && canvasAspect < 0.92f
    val hasRenderedCanvas = canvas != null && canvasRendered
    val canvasPresentation = hasRenderedCanvas && !isPageOpen && spOver85
    val canMinimizePlayer = canvasPresentation && !isPageOpen && spOver85 && !anyPopupOpen && !expandMenuOpen

    // Extract live colorful ambient grid from Canvas video frames continuously
    LaunchedEffect(liveCanvasFrame, hasRenderedCanvas) {
        val frame = liveCanvasFrame
        if (!hasRenderedCanvas || frame == null) return@LaunchedEffect
        val tones = extractLiveVideoTones(frame) ?: return@LaunchedEffect
        ambient.live(tones)
    }

    LaunchedEffect(hasRenderedCanvas) {
        if (!hasRenderedCanvas) ambient.endLive()
    }

    // Auto-minimize after 5s of Canvas playback when idle; always restore full controls on page switch/collapse
    LaunchedEffect(
        canvasPresentation,
        controlsMinimized,
        settingsState.spotifyCanvasAutoHide,
        isPlaying,
        isPageOpen,
        anyPopupOpen,
        expandMenuOpen,
    ) {
        if (!canvasPresentation || controlsMinimized ||
            !settingsState.spotifyCanvasAutoHide || !isPlaying ||
            isPageOpen || anyPopupOpen || expandMenuOpen
        ) return@LaunchedEffect
        delay(5_000L)
        controlsMinimized = true
    }

    LaunchedEffect(isPageOpen, !spOver85, canvasPresentation) {
        if (isPageOpen || !spOver85 || !canvasPresentation) {
            controlsMinimized = false
        }
    }

    LaunchedEffect(track.id, canvasPresentation, settingsState.showSyncedLyricsOverCanvas) {
        if (canvasPresentation && settingsState.showSyncedLyricsOverCanvas &&
            MusicPlayerState.lyrics.isEmpty() && !MusicPlayerState.lyricsLoading
        ) {
            MusicPlayerState.refreshLyrics()
        }
    }

    val canvasMinimizeProgress by animateFloatAsState(
        targetValue = if (canMinimizePlayer && controlsMinimized) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "flagshipControlsMinimize",
    )
    val showCanvasKineticLyrics = settingsState.showSyncedLyricsOverCanvas &&
        canvasPresentation &&
        controlsMinimized &&
        !isPageOpen &&
        !anyPopupOpen
    val canvasKineticLyricsAlpha by animateFloatAsState(
        targetValue = if (showCanvasKineticLyrics) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (showCanvasKineticLyrics) 220 else 100,
            easing = FastOutSlowInEasing,
        ),
        label = "flagshipCanvasKineticLyrics",
    )
    val canvasDimAlpha by animateFloatAsState(
        targetValue = if (canvasPresentation && isSpotifyCanvas && !controlsMinimized) 0.44f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "flagshipCanvasDim",
    )

    val activeClock = rememberFlagshipAmbientClock(
        running = spOver02 && (backdropMode == SettingsStore.FLAGSHIP_BACKDROP_AMBIENT || (ambient.isLive && isPageOpen)),
    )
    val glassState = rememberFlagshipGlassState()

    val heartBurstScale = remember { Animatable(0f) }
    val heartBurstAlpha = remember { Animatable(0f) }
    var heartBurstOffset by remember { mutableStateOf(Offset.Zero) }

    var titleSourceRect by remember { mutableStateOf(Rect.Zero) }
    var cardDeckBounds by remember { mutableStateOf(Rect.Zero) }
    var lyricsPillBounds by remember { mutableStateOf(Rect.Zero) }
    var queuePillBounds by remember { mutableStateOf(Rect.Zero) }
    var chevronBounds by remember { mutableStateOf(Rect.Zero) }
    var controlsHeightPx by remember { mutableIntStateOf(0) }
    var lowerDeckHeightPx by remember { mutableFloatStateOf(0f) }
    val deck = rememberFlagshipDeckState()
    val useCardDeck = barMode != SettingsStore.FLAGSHIP_BAR_VOLUME

    val sheetClipShape = remember { MutableWindowClipShape() }
    val coverWindowShape = remember { MutableWindowClipShape() }
    val artClipShape = remember { MutableCornerShape() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullWidthDp = maxWidth
        val fullHeightDp = maxHeight
        val fullWidthPx = with(density) { fullWidthDp.toPx() }
        val fullHeightPx = with(density) { fullHeightDp.toPx() }
        val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val statusTopPx = with(density) { statusTopDp.toPx() }

        val layoutTweaks = rememberFlagshipLayoutTweaks(
            screenHeight = fullHeightDp,
            roomAboveBar = 46.dp,
            controlsMovable = true,
            cardGrowable = useCardDeck,
        )
        val controlsShiftPx = layoutTweaks.controlsOffset()
        val cardGrowthPx = layoutTweaks.cardGrowth()

        // Mini player start geometry (matching FlagshipMiniPlayerBar)
        val miniMarginPx = with(density) { FlagshipMiniHorizontalMargin.toPx() }
        val miniHeightPx = with(density) { FlagshipMiniHeight.toPx() }
        val miniDefaultLeftPx = miniMarginPx
        val miniDefaultWidthPx = (fullWidthPx - miniMarginPx * 2f).coerceAtLeast(1f)
        val miniDefaultTopPx = fullHeightPx - with(density) { (navBottomDp + 76.dp).toPx() } - miniHeightPx

        val miniLeftPx = miniPlayerRectPx?.left ?: miniDefaultLeftPx
        val miniTopPx = miniPlayerRectPx?.top ?: miniDefaultTopPx
        val miniWidthPx = miniPlayerRectPx?.width?.takeIf { it > 1f } ?: miniDefaultWidthPx
        val miniHeightActualPx = miniPlayerRectPx?.height?.takeIf { it > 1f } ?: miniHeightPx

        // Artwork 3-way endpoint geometry: Mini (48.dp) -> Player (EdgeToEdge or Squared) -> Header (60.dp)
        val miniArtSizePx = with(density) { FlagshipMiniArtSize.toPx() }
        val miniArtX = miniLeftPx + with(density) { FlagshipMiniArtInset.toPx() }
        val miniArtY = miniTopPx + (miniHeightActualPx - miniArtSizePx) * 0.5f

        val playerArtLeftBase = if (edgeToEdge) 0f else with(density) { 32.dp.toPx() }
        val playerArtTopBase = if (edgeToEdge) 0f else statusTopPx + with(density) { 68.dp.toPx() }
        val playerArtWBase = if (edgeToEdge) fullWidthPx else (fullWidthPx - with(density) { 64.dp.toPx() }).coerceAtLeast(120f)
        val playerArtH = if (edgeToEdge) {
            (fullHeightPx * EdgeCoverFraction + controlsShiftPx).coerceIn(fullHeightPx * 0.42f, fullHeightPx * 0.74f)
        } else {
            (playerArtWBase + controlsShiftPx * 0.65f).coerceIn(140f, fullHeightPx * 0.56f)
        }
        val playerArtW = if (edgeToEdge) fullWidthPx else playerArtH
        val playerArtLeft = if (edgeToEdge) 0f else (fullWidthPx - playerArtW) * 0.5f
        val playerArtTop = if (edgeToEdge) 0f else (playerArtTopBase + (playerArtWBase - playerArtW) * 0.35f).coerceAtLeast(statusTopPx + 16f)

        val headerArtSizePx = with(density) { FlagshipHeaderArtSize.toPx() }
        val headerArtX = with(density) { FlagshipHeaderArtX.toPx() }
        val headerArtY = statusTopPx + with(density) { FlagshipHeaderArtTopFromStatus.toPx() }

        val pageEased = smoothstep(pageProgress)
        val edgeWeight: () -> Float = {
            if (edgeToEdge) smoothstep(sheetProgressProvider().coerceIn(0f, 1f)) * (1f - pageEased) else 0f
        }
        val midFlightMorph: () -> Float = {
            if (edgeToEdge) {
                val sp = sheetProgressProvider().coerceIn(0f, 1f)
                val spFlight = sin((sp * PI).toFloat()).coerceIn(0f, 1f) * (1f - pageEased)
                val pgFlight = sin((pageEased * PI).toFloat()).coerceIn(0f, 1f) * sp
                maxOf(spFlight, pgFlight)
            } else 0f
        }
        val sideFadeFraction: () -> Float = {
            if (!edgeToEdge) 0f
            else {
                val base = CoverSideFadeFraction * midFlightMorph()
                if (carousel.isTransitioning) maxOf(base, CoverSideFadeFraction * 0.85f) else base
            }
        }
        val bottomFadeFraction: () -> Float = { FrostedEdgeFadeFraction * edgeWeight() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val sp = sheetProgressProvider().coerceIn(0f, 1f)
                    val w = lerpF(miniWidthPx, fullWidthPx, sp).coerceAtLeast(1f)
                    val h = lerpF(miniHeightActualPx, fullHeightPx, sp).coerceAtLeast(1f)
                    val x = lerpF(miniLeftPx, 0f, sp)
                    val y = lerpF(miniTopPx, 0f, sp)
                    val cornerPx = lerp(FlagshipMiniCornerRadius, 0.dp, smoothstep((sp / 0.85f).coerceIn(0f, 1f))).toPx()
                    sheetClipShape.left = x
                    sheetClipShape.top = y
                    sheetClipShape.width = w
                    sheetClipShape.height = h
                    sheetClipShape.cornerPx = cornerPx
                    shape = sheetClipShape
                    clip = sp < 0.999f || cornerPx > 0.5f
                }
                .toggleCanvasControlsOnTap(
                    enabled = canMinimizePlayer,
                    onToggle = { controlsMinimized = !controlsMinimized },
                ),
        ) {
            // ── Layer 1: Mini pill glass shell during sp <= 0.14f handover ──
            if (spBelow50) {
                Box(
                    modifier = Modifier
                        .size(
                            width = with(density) { miniWidthPx.coerceAtLeast(1f).toDp() },
                            height = with(density) { miniHeightActualPx.coerceAtLeast(1f).toDp() },
                        )
                        .graphicsLayer {
                            val sp = sheetProgressProvider().coerceIn(0f, 1f)
                            translationX = lerpF(miniLeftPx, 0f, sp)
                            translationY = lerpF(miniTopPx, 0f, sp)
                            alpha = (1f - sp / 0.16f).coerceIn(0f, 1f)
                        }
                        .flagshipFrostedChromeGlass(
                            shape = RoundedCornerShape(FlagshipMiniCornerRadius),
                            tintColor = Color(0xFF131313),
                            tintAlpha = 0.88f,
                            outlineAlpha = 0.05f,
                            outlineWidthPx = 2f,
                            grainAlpha = 0.45f,
                        ),
                )
            }

            // ── Layer 2: Captured Optical Stack (Backdrop + Reflection + Veil + CoverBox w/ Carousel Swipe) ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val sp = sheetProgressProvider().coerceIn(0f, 1f)
                        alpha = smoothstep((sp / BackdropSolidAt).coerceIn(0f, 1f))
                    }
                    .flagshipGlassBackdropCapture(glassState),
            ) {
                FlagshipSheetBackdrop(
                    backdropMode = backdropMode,
                    url = artUrl,
                    colors = ambient,
                    time = activeClock,
                    modifier = Modifier.fillMaxSize(),
                )

                // When backdrop isn't already Ambient (e.g. Gradient), crossfade live video-driven colorful ambient blur on Lyrics & Queue
                if (ambient.isLive && backdropMode != SettingsStore.FLAGSHIP_BACKDROP_AMBIENT &&
                    backdropMode != SettingsStore.FLAGSHIP_BACKDROP_BLACK && pageEased > 0.002f
                ) {
                    FlagshipAmbientBackdrop(
                        colors = ambient,
                        time = activeClock,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = pageEased },
                    )
                }

                if (edgeToEdge && spOver02 && !artUrl.isNullOrBlank()) {
                    FlagshipCoverReflection(
                        url = artUrl,
                        coverHeight = { playerArtH },
                        magnify = { 1f },
                        alpha = edgeWeight,
                        steady = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, playerArtH.roundToInt()) }
                            .height(with(density) { (fullHeightPx - playerArtH).coerceAtLeast(1f).toDp() }),
                    )
                    FlagshipCoverVeil(
                        colors = ambient,
                        alpha = edgeWeight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, playerArtH.roundToInt()) }
                            .height(with(density) { (fullHeightPx - playerArtH).coerceAtLeast(1f).toDp() }),
                    )
                }

                // CoverBox (GPU transform 3-way morph w/ zero per-frame remeasure + Carousel Swipe)
                val coverSwipeGap = if (edgeToEdge) 0.dp else 12.dp
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(
                            width = with(density) { playerArtW.coerceAtLeast(1f).toDp() },
                            height = with(density) { playerArtH.coerceAtLeast(1f).toDp() },
                        )
                        .graphicsLayer {
                            val sp = sheetProgressProvider().coerceIn(0f, 1f)
                            val openL = lerpF(miniArtX, playerArtLeft, smoothstep(sp))
                            val openT = lerpF(miniArtY, playerArtTop, smoothstep(sp))
                            val openW = lerpF(miniArtSizePx, playerArtW, smoothstep(sp))
                            val openH = lerpF(miniArtSizePx, playerArtH, smoothstep(sp))
                            val aL = lerpF(openL, headerArtX, pageEased)
                            val aT = lerpF(openT, headerArtY, pageEased)
                            val aW = lerpF(openW, headerArtSizePx, pageEased).coerceAtLeast(1f)
                            val aH = lerpF(openH, headerArtSizePx, pageEased).coerceAtLeast(1f)
                            val sx = (aW / playerArtW.coerceAtLeast(1f)).coerceAtLeast(0.01f)
                            scaleX = sx
                            scaleY = sx
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                            translationX = aL
                            translationY = aT
                            val cornerDp = if (sp < 0.99f) {
                                lerp(
                                    FlagshipMiniArtRadius,
                                    if (edgeToEdge) 0.dp else 14.dp,
                                    smoothstep((sp / 0.85f).coerceIn(0f, 1f)),
                                )
                            } else {
                                lerp(if (edgeToEdge) 0.dp else 14.dp, 12.dp, pageEased)
                            }
                            artClipShape.cornerPx = cornerDp.toPx()
                            coverWindowShape.left = 0f
                            coverWindowShape.top = 0f
                            coverWindowShape.width = playerArtW
                            coverWindowShape.height = (aH / sx).coerceIn(1f, playerArtH)
                            coverWindowShape.cornerPx = cornerDp.toPx() / sx
                            shape = coverWindowShape
                            clip = true
                        }
                        .background(Color.White.copy(alpha = 0.06f))
                        .flagshipCoverSwipe(
                            carousel = carousel,
                            enabled = { !isPageOpen && spOver85 && !anyPopupOpen },
                            cardGap = coverSwipeGap,
                            hasPrevious = { MusicPlayerState.hasPreviousTrack() },
                            hasNext = { MusicPlayerState.hasNextTrack() },
                            onSkipNext = { MusicPlayerState.skipNext() },
                            onSkipPrevious = { MusicPlayerState.skipPrevious(forcePrevious = true) },
                        )
                        .pointerInput(track.id, isPageOpen, anyPopupOpen, canMinimizePlayer) {
                            detectTapGestures(
                                onTap = {
                                    if (isPageOpen) {
                                        MusicPlayerState.lyricsOpen = false
                                        MusicPlayerState.queueOpen = false
                                    } else if (canMinimizePlayer) {
                                        controlsMinimized = !controlsMinimized
                                    }
                                },
                                    onDoubleTap = { tapOffset ->
                                        if (sheetProgressProvider() > 0.85f && !isPageOpen) {
                                            heartBurstOffset = tapOffset
                                            if (!isFavorite) MusicPlayerState.toggleFavorite(track)
                                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                            scope.launch {
                                                heartBurstScale.snapTo(0.4f)
                                                heartBurstAlpha.snapTo(1f)
                                                launch { heartBurstScale.animateTo(1.35f, spring(0.55f, 380f)) }
                                                heartBurstAlpha.animateTo(0f, tween(520))
                                            }
                                        }
                                    },
                                    onLongPress = {
                                        if (sheetProgressProvider() > 0.85f && !isPageOpen && !anyPopupOpen && !expandMenuOpen) {
                                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                            onOpenStyleSelector()
                                        }
                                    },
                                )
                        },
                ) {
                    if (!artUrl.isNullOrBlank() || carousel.slots.isNotEmpty()) {
                        if (edgeToEdge && spOver02) {
                            FlagshipCarouselPictures(
                                carousel = carousel,
                                fallbackUrl = artUrl,
                                parallax = 0.16f,
                                modifier = Modifier.fillMaxSize(),
                            ) { slotUrl, picModifier ->
                                FlagshipBlurredCoverPicture(
                                    url = slotUrl,
                                    alpha = edgeWeight,
                                    modifier = picModifier,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .flagshipCoverMorphFade(
                                    bottomShare = bottomFadeFraction,
                                    sideShare = sideFadeFraction,
                                ),
                        ) {
                            FlagshipCarouselPictures(
                                carousel = carousel,
                                fallbackUrl = artUrl,
                                parallax = if (edgeToEdge) 0.16f else 0f,
                                cardShape = if (edgeToEdge) null else artClipShape,
                                cardGap = coverSwipeGap,
                                modifier = Modifier.fillMaxSize(),
                            ) { slotUrl, picModifier ->
                                if (!slotUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(slotUrl)
                                            .size(CoilSize(768, 768))
                                            .crossfade(false)
                                            .build(),
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = picModifier,
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center, modifier = picModifier) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_itune_waves),
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.52f),
                                            modifier = Modifier.size(56.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_itune_waves),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.52f),
                            modifier = Modifier.size(56.dp),
                        )
                    }

                    if (heartBurstAlpha.value > 0.01f) {
                        Icon(
                            painter = painterResource(R.drawable.flagship_heart),
                            contentDescription = null,
                            tint = Color(0xFFFF375F).copy(alpha = heartBurstAlpha.value),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset {
                                    val halfPx = 38.dp.toPx()
                                    IntOffset(
                                        (heartBurstOffset.x - halfPx).roundToInt(),
                                        (heartBurstOffset.y - halfPx).roundToInt(),
                                    )
                                }
                                .size(76.dp)
                                .graphicsLayer {
                                    scaleX = heartBurstScale.value
                                    scaleY = heartBurstScale.value
                                },
                        )
                    }
                }

                // Live Canvas Video Player (keeps playing smoothly behind Lyrics & Queue so captured frames drive colorful ambient blur)
                if (canvas != null && spOver12) {
                    val sheetBoundsInt = IntSize(
                        fullWidthPx.roundToInt().coerceAtLeast(1),
                        fullHeightPx.roundToInt().coerceAtLeast(1),
                    )
                    val fullCanvasLayout = isSpotifyCanvas || isPortraitCanvas
                    val clipBottomPx = remember(isPortraitCanvas, sheetBoundsInt, canvasAspect) {
                        if (isPortraitCanvas && canvasAspect > 0f) {
                            val viewAspect = sheetBoundsInt.width.toFloat() / sheetBoundsInt.height.toFloat()
                            if (canvasAspect >= viewAspect) sheetBoundsInt.width / canvasAspect
                            else sheetBoundsInt.height.toFloat()
                        } else null
                    }
                    CanvasArtworkPlayer(
                        canvas = canvas,
                        isPlaying = isPlaying,
                        contentMode = when {
                            isSpotifyCanvas -> CanvasContentMode.CROP
                            isPortraitCanvas -> CanvasContentMode.FIT_PORTRAIT
                            else -> CanvasContentMode.CROP
                        },
                        alignPortraitTop = isPortraitCanvas,
                        onAspectRatioChanged = { canvasAspect = it },
                        portraitRevealBounds = sheetBoundsInt,
                        presentationAlpha = {
                            ((sheetProgressProvider().coerceIn(0f, 1f) - 0.15f) / 0.85f).coerceIn(0f, 1f) *
                                (1f - pageEased) *
                                (1f - (abs(carousel.playingOffset) * 2f).coerceIn(0f, 1f))
                        },
                        pausedForTransition = !spSettled || (anyPopupOpen && !isSpotifyCanvas && !isPageOpen),
                        resumeDelayMs = if (isSpotifyCanvas) 1_000L else 0L,
                        onRenderedChanged = { canvasRendered = it },
                        onCoverChanged = { canvasCover.floatValue = it },
                        frameCapturePx = 32,
                        refreshFrameEveryMs = if (hasRenderedCanvas && isPlaying && spOver85) 320L else null,
                        onFrameCaptured = { liveCanvasFrame = it },
                        bottomFade = when {
                            isSpotifyCanvas -> 0f
                            isPortraitCanvas -> 0.24f
                            edgeToEdge -> 0.34f
                            else -> 0f
                        },
                        bottomFadeEndPx = clipBottomPx ?: if (!fullCanvasLayout && edgeToEdge) playerArtH else null,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .then(
                                when {
                                    fullCanvasLayout -> Modifier.fillMaxSize()
                                    edgeToEdge -> Modifier
                                        .fillMaxWidth()
                                        .height(with(density) { playerArtH.coerceAtLeast(1f).toDp() })
                                    else -> Modifier
                                        .offset { IntOffset(playerArtLeft.roundToInt(), playerArtTop.roundToInt()) }
                                        .requiredSize(
                                            width = with(density) { playerArtW.coerceAtLeast(1f).toDp() },
                                            height = with(density) { playerArtH.coerceAtLeast(1f).toDp() },
                                        )
                                        .clip(RoundedCornerShape(14.dp))
                                },
                            ),
                    )
                }
            }

            // Full-screen Canvas dim & progressive lower legibility gradient
            if (hasRenderedCanvas && spOver20 && pageEased < 0.99f) {
                val canvasFadeProvider: () -> Float = {
                    val sp = sheetProgressProvider().coerceIn(0f, 1f)
                    ((sp - 0.2f) / 0.8f).coerceIn(0f, 1f) * (1f - pageEased) * canvasCover.floatValue
                }
                if (canvasDimAlpha > 0.002f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = canvasDimAlpha * canvasFadeProvider() }
                            .background(Color.Black),
                    )
                }
                if (isSpotifyCanvas || isPortraitCanvas) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(lerpF(0.56f, 0.36f, canvasMinimizeProgress))
                            .graphicsLayer { alpha = canvasFadeProvider() }
                            .background(
                                Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    0.28f to Color.Black.copy(alpha = lerpF(0.42f, 0.36f, canvasMinimizeProgress)),
                                    1.00f to Color.Black.copy(alpha = lerpF(0.68f, 0.72f, canvasMinimizeProgress)),
                                ),
                            ),
                    )
                }
            }

            // ── Layer 3: Progressive 40dp CoverFrost & Glare-Aware ControlsShade ──
            if (edgeToEdge && spOver20) {
                val fullCanvasSuppressFrost = if (hasRenderedCanvas && (isSpotifyCanvas || isPortraitCanvas)) {
                    (1f - canvasCover.floatValue * 0.85f).coerceIn(0f, 1f)
                } else 1f
                FlagshipCoverFrost(
                    glassState = glassState,
                    url = artUrl,
                    colors = ambient,
                    alpha = {
                        val sp = sheetProgressProvider().coerceIn(0f, 1f)
                        val fa = smoothstep(((sp - 0.42f) / 0.40f).coerceIn(0f, 1f)) * (1f - pageEased)
                        fa * fullCanvasSuppressFrost * (1f - canvasMinimizeProgress * 0.65f)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (edgeToEdge && spOver45 && !(hasRenderedCanvas && (isSpotifyCanvas || isPortraitCanvas))) {
                FlagshipControlsShade(
                    progressProvider = { sheetProgressProvider().coerceIn(0f, 1f) },
                    maxHeight = fullHeightDp,
                    fadeProvider = { (1f - pageEased) * (1f - canvasMinimizeProgress * 0.5f) },
                    glareProvider = ambient::glare,
                )
            }

            // Kinetic Synced Lyrics Over Minimized Canvas (shown above minimized bottom controls)
            if (settingsState.showSyncedLyricsOverCanvas && showCanvasKineticLyrics && spOver20) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = statusTopDp + 24.dp,
                            bottom = navBottomDp + 220.dp,
                        ),
                ) {
                    CanvasKineticLyricsOverlay(
                        lyrics = MusicPlayerState.lyrics,
                        positionMs = positionMs,
                        lyricsOffsetMs = MusicPlayerState.lyricsOffsetMs,
                        durationMs = durationMs.coerceAtLeast(1L),
                        isPlaying = isPlaying,
                        visible = showCanvasKineticLyrics,
                        overlayAlpha = canvasKineticLyricsAlpha *
                            ((canvasMinimizeProgress - 0.35f) / 0.65f).coerceIn(0f, 1f) *
                            (1f - pageEased),
                        translatedLyrics = songTranslations,
                    )
                }
            }

            // ── Layer 4: Mini Chrome Crossfade (0..0.50 sheetProgress) ──
            if (spBelow50) {
                val trailingMargin = with(density) { 12.dp.toPx() }
                val rowWidthPx = (miniWidthPx - (miniArtSizePx + with(density) { 20.dp.toPx() })).coerceAtLeast(40f)
                val infoLeftBase = miniArtX + miniArtSizePx + with(density) { 12.dp.toPx() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .size(
                            width = with(density) { (rowWidthPx - trailingMargin).coerceAtLeast(40f).toDp() },
                            height = with(density) { miniHeightActualPx.coerceAtLeast(1f).toDp() },
                        )
                        .graphicsLayer {
                            val sp = sheetProgressProvider().coerceIn(0f, 1f)
                            translationX = infoLeftBase
                            translationY = miniTopPx
                            alpha = (1f - sp / 0.40f).coerceIn(0f, 1f)
                        },
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .flagshipTrailingFade(0.14f),
                    ) {
                        Text(
                            text = track.title.ifBlank { "No Title" },
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                        if (track.artists.isNotBlank()) {
                            Text(
                                text = track.artists,
                                color = Color.White.copy(alpha = 0.66f),
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.Normal,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp)) {
                            FlagshipPlayGlyph(
                                playing = isPlaying,
                                color = Color.White,
                                height = 18.dp,
                                small = true,
                            )
                        }
                        val dummySkip = remember { FlagshipSkipCycleState() }
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp)) {
                            FlagshipSkipGlyph(
                                cycle = dummySkip,
                                backwards = false,
                                color = Color.White,
                                width = 24.dp,
                                small = true,
                            )
                        }
                    }
                }
            }

            // ── Layer 5: Expanding Card / Morphing Pill Pages (Lyrics & Queue) ──
            val contentBottomInsetDp = with(density) {
                controlsHeightPx.toDp().coerceAtLeast(150.dp)
            }
            val nextQueueTrack = remember(MusicPlayerState.queue.size, MusicPlayerState.queueIndex) {
                MusicPlayerState.queue.getOrNull(MusicPlayerState.queueIndex + 1)
            }
            val activeSourceRect = when {
                useCardDeck -> cardDeckBounds
                activePageKind == 2 -> queuePillBounds
                else -> lyricsPillBounds
            }

            if (useCardDeck && pageProgress > 0.002f && spOver35) {
                FlagshipExpandingCardSurface(
                    sourceRect = activeSourceRect,
                    progress = pageEased,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (pageProgress > 0.002f && spOver35) {
                FlagshipPillMorphSurface(
                    sourceRect = activeSourceRect,
                    containerWidthPx = fullWidthPx,
                    containerHeightPx = fullHeightPx,
                    progress = pageProgress,
                    tintColor = ambient.seam(),
                    isCardMode = useCardDeck,
                    modifier = Modifier.fillMaxSize(),
                ) { _ ->
                    if (activePageKind == 2) {
                        FlagshipQueueScreen(
                            currentTrack = track,
                            isPlaying = isPlaying,
                            isFavorite = isFavorite,
                            contentBottomInset = contentBottomInsetDp,
                            isActivePage = isQueueOpen,
                            onClose = {
                                MusicPlayerState.lyricsOpen = false
                                MusicPlayerState.queueOpen = false
                            },
                            onToggleFavorite = { MusicPlayerState.toggleFavorite(track) },
                            onImmersiveChange = { queueImmersive = it },
                        )
                    } else {
                        FlagshipLyricsScreen(
                            track = track,
                            isPlaying = isPlaying,
                            contentBottomInset = contentBottomInsetDp,
                            softLightOnBackdrop = backdropMode != SettingsStore.FLAGSHIP_BACKDROP_BLACK || hasRenderedCanvas,
                            isActivePage = isLyricsOpen,
                            onClose = {
                                MusicPlayerState.lyricsOpen = false
                                MusicPlayerState.queueOpen = false
                            },
                            onImmersiveChange = { lyricsImmersive = it },
                        )
                    }
                }

                // Cover flown into Top-Left (36.dp, statusTop + 28.dp) on open Lyrics/Queue needs
                // MorphingSongInfo flying next to it; Queue clears extra 48.dp on right for Header Heart
                FlagshipMorphingSongInfo(
                    title = track.title,
                    artist = track.artists,
                    sourceTitleRect = titleSourceRect,
                    statusTopPx = statusTopPx,
                    pageProgress = pageEased,
                    endRoom = if (activePageKind == 2) 48.dp else 0.dp,
                )
            }

            // ── Layer 6: Shared Bottom Player Controls Chrome ──
            // Prev | Play/Pause | Next sits centered vertically between SeekBar & Volume Bar;
            // controls + floating page buttons slide/fade smoothly during immersive scrolling on Lyrics & Queue.
            val pageImmersive = (activePageKind == 1 && isLyricsOpen && lyricsImmersive) ||
                (activePageKind == 2 && isQueueOpen && queueImmersive)
            val controlsHidden by animateFloatAsState(
                targetValue = if (pageImmersive) 1f else 0f,
                animationSpec = tween(durationMillis = 420, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
                label = "flagshipChromeImmersive",
            )
            val playerOnlyAlpha = (1f - pageEased * 2.2f).coerceIn(0f, 1f)
            val pageButtonsAlpha = ((pageEased - 0.15f) / 0.70f).coerceIn(0f, 1f)
            val effectiveCanvasMin = canvasMinimizeProgress * (1f - pageEased)
            val canvasDeckFade = (1f - effectiveCanvasMin * 1.45f).coerceIn(0f, 1f)
            val lowerDeckBottomReservePx = with(density) {
                (navBottomDp + if (useCardDeck) 18.dp else 16.dp).toPx()
            }
            val canvasSlideDownPx = (
                if (lowerDeckHeightPx > lowerDeckBottomReservePx) {
                    lowerDeckHeightPx - lowerDeckBottomReservePx
                } else {
                    0f
                }
            ) * effectiveCanvasMin

            if (spOver35) {
                if (pageEased > 0.004f) {
                    val dockH = contentBottomInsetDp + 56.dp
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(dockH)
                            .graphicsLayer {
                                val sp = sheetProgressProvider().coerceIn(0f, 1f)
                                val base = ((sp - 0.35f) / 0.55f).coerceIn(0f, 1f)
                                alpha = pageEased * base * (1f - controlsHidden)
                                translationY = controlsHidden * with(density) { 48.dp.toPx() }
                            }
                            .background(
                                Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    0.22f to ambient.seam().copy(alpha = 0.56f),
                                    0.55f to ambient.seam().copy(alpha = 0.78f),
                                    1.00f to Color.Black.copy(alpha = 0.48f),
                                ),
                            ),
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val sp = sheetProgressProvider().coerceIn(0f, 1f)
                            val base = ((sp - 0.35f) / 0.55f).coerceIn(0f, 1f)
                            alpha = base * (1f - controlsHidden)
                            translationY = controlsHidden * with(density) { 48.dp.toPx() } + canvasSlideDownPx
                            letTouchesThroughWhenHidden()
                        },
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(0, controlsShiftPx.roundToInt()) }
                                .graphicsLayer {
                                    alpha = playerOnlyAlpha
                                    letTouchesThroughWhenHidden()
                                },
                        ) {
                            FlagshipSongInfoRow(
                                track = track,
                                isFavorite = isFavorite,
                                menuExpanded = expandMenuOpen,
                                sideAction = menuLayout.side,
                                onToggleFavorite = { MusicPlayerState.toggleFavorite(track) },
                                onSideAction = {
                                    when (menuLayout.side) {
                                        FlagshipStudioMenuAction.FAVORITE -> MusicPlayerState.toggleFavorite(track)
                                        FlagshipStudioMenuAction.SHUFFLE -> MusicPlayerState.toggleShuffle()
                                        FlagshipStudioMenuAction.REPEAT -> MusicPlayerState.toggleRepeat()
                                        FlagshipStudioMenuAction.LYRICS -> {
                                            MusicPlayerState.queueOpen = false
                                            MusicPlayerState.lyricsOpen = !isLyricsOpen
                                        }
                                        FlagshipStudioMenuAction.QUEUE -> {
                                            MusicPlayerState.lyricsOpen = false
                                            MusicPlayerState.queueOpen = !isQueueOpen
                                        }
                                        FlagshipStudioMenuAction.OUTPUT -> onOpenOutputPopup(chevronBounds.center.x, chevronBounds.top)
                                        FlagshipStudioMenuAction.EQUALIZER -> onOpenEnginePopup(chevronBounds.center.x, chevronBounds.top)
                                        FlagshipStudioMenuAction.DOWNLOAD -> AudioDownloader.download(context, track)
                                        FlagshipStudioMenuAction.TRANSLATE_LYRICS -> {
                                            SettingsStore.setBoolean(context, SettingsStore.KEY_LYRICS_TRANSLATION_ENABLED, !settingsState.lyricsTranslationEnabled)
                                        }
                                        FlagshipStudioMenuAction.OTHER_MENU, FlagshipStudioMenuAction.SLEEP_TIMER -> {
                                            onOpenMoreMenu(chevronBounds.center.x, chevronBounds.top)
                                        }
                                        FlagshipStudioMenuAction.CUSTOMIZE -> onOpenCustomize()
                                    }
                                },
                                onToggleMenu = { ax, ay ->
                                    chevronBounds = Rect(ax - 18f, ay, ax + 18f, ay + 36f)
                                    expandMenuOpen = !expandMenuOpen
                                },
                                onTitlePositioned = { titleSourceRect = it },
                            )
                        }

                        // Measured from SeekBar downward so Lyrics/Queue viewport & floating buttons sit cleanly above SeekBar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { controlsHeightPx = it.height },
                        ) {
                            Spacer(Modifier.height(6.dp))
                            FlagshipProgressSlider(
                                positionMs = positionMs,
                                durationMs = durationMs,
                                onSeek = { MusicPlayerState.seekTo(it) },
                                seekBarStyle = SeekBarStyle.fromPref(settingsState.flagshipSeekBarStyle),
                                showEndTimestamp = settingsState.flagshipEndTimestamp,
                                isPlaying = isPlaying,
                                isLoading = isLoading,
                                modifier = Modifier
                                    .offset { IntOffset(0, controlsShiftPx.roundToInt()) },
                            )

                            val showVolume = !settingsState.hideVolumeBar
                            Spacer(Modifier.height(if (showVolume) 26.dp else 30.dp))

                            FlagshipTransportRow(
                                layoutMode = transportMode,
                                isPlaying = isPlaying,
                                isLoading = isLoading,
                                playbackState = playbackState,
                                repeatMode = repeatMode,
                                queueOpen = isQueueOpen,
                                onPlayPause = { MusicPlayerState.togglePlayPause() },
                                onPrevious = {
                                    carousel.skipWithGlide(forward = false, hasTrack = MusicPlayerState.hasPreviousTrack()) {
                                        MusicPlayerState.skipPrevious(forcePrevious = false)
                                    }
                                },
                                onNext = {
                                    carousel.skipWithGlide(forward = true, hasTrack = MusicPlayerState.hasNextTrack()) {
                                        MusicPlayerState.skipNext()
                                    }
                                },
                                onSeekByMs = { delta ->
                                    MusicPlayerState.seekTo((positionMs + delta).coerceIn(0L, durationMs.coerceAtLeast(1L)))
                                },
                                onToggleQueue = {
                                    if (isQueueOpen) {
                                        MusicPlayerState.queueOpen = false
                                    } else {
                                        MusicPlayerState.lyricsOpen = false
                                        MusicPlayerState.queueOpen = true
                                    }
                                },
                                onToggleRepeat = { MusicPlayerState.toggleRepeat() },
                                modifier = Modifier
                                    .offset { IntOffset(0, ((controlsShiftPx + cardGrowthPx) * 0.5f).roundToInt()) },
                            )

                            // Lower deck (Volume slider + Bottom Card Deck / Pill Bar): slides down & fades cleanly in minimized Canvas mode
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { lowerDeckHeightPx = it.height.toFloat() }
                                    .graphicsLayer {
                                        alpha = canvasDeckFade
                                        letTouchesThroughWhenHidden()
                                    },
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Spacer(Modifier.height(if (showVolume) 20.dp else 30.dp))

                                    if (!useCardDeck) {
                                        FlagshipBottomBar(
                                            lyricsOpen = isLyricsOpen,
                                            queueOpen = isQueueOpen,
                                            pageProgress = pageProgress,
                                            hideVolumeBar = settingsState.hideVolumeBar,
                                            showOutputPill = settingsState.flagshipShowOutputPill,
                                            outputDeviceName = audioOutputState.activeDevice?.name
                                                ?: audioOutputState.activeSummary,
                                            outputIconRes = audioOutputState.capsuleIconRes,
                                            onOpenOutput = { ax, ay -> onOpenOutputPopup(ax, ay) },
                                            onToggleLyrics = {
                                                if (isLyricsOpen) {
                                                    MusicPlayerState.lyricsOpen = false
                                                } else {
                                                    MusicPlayerState.queueOpen = false
                                                    MusicPlayerState.lyricsOpen = true
                                                }
                                            },
                                            onToggleQueue = {
                                                if (isQueueOpen) {
                                                    MusicPlayerState.queueOpen = false
                                                } else {
                                                    MusicPlayerState.lyricsOpen = false
                                                    MusicPlayerState.queueOpen = true
                                                }
                                            },
                                            onLyricsPillBounds = { lyricsPillBounds = it },
                                            onQueuePillBounds = { queuePillBounds = it },
                                            modifier = Modifier
                                                .padding(bottom = navBottomDp + 16.dp),
                                        )
                                    } else {
                                        FlagshipPlayerCardDeck(
                                            deck = deck,
                                            lyricsLines = MusicPlayerState.lyrics.toList(),
                                            translatedLines = songTranslations,
                                            replaceOriginal = settingsState.lyricsReplaceOriginal,
                                            expandedCard = settingsState.flagshipBarExpanded,
                                            extraHeightDp = with(density) { cardGrowthPx.toDp() },
                                            positionProvider = { MusicPlayerState.positionMs },
                                            nextTrack = nextQueueTrack,
                                            lyricsProgress = if (activePageKind == 1) pageEased else 0f,
                                            queueProgress = if (activePageKind == 2) pageEased else 0f,
                                            onOpenLyrics = {
                                                if (isLyricsOpen) {
                                                    MusicPlayerState.lyricsOpen = false
                                                } else {
                                                    MusicPlayerState.queueOpen = false
                                                    MusicPlayerState.lyricsOpen = true
                                                }
                                            },
                                            onOpenQueue = {
                                                if (isQueueOpen) {
                                                    MusicPlayerState.queueOpen = false
                                                } else {
                                                    MusicPlayerState.lyricsOpen = false
                                                    MusicPlayerState.queueOpen = true
                                                }
                                            },
                                            onCardRect = { cardDeckBounds = it },
                                            onLongPress = onOpenStyleSelector,
                                            modifier = Modifier
                                                .padding(
                                                    start = 26.dp,
                                                    end = 26.dp,
                                                    bottom = (navBottomDp + 18.dp).coerceAtLeast(18.dp),
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Stacked floating circular buttons anchored directly above SeekBar on Lyrics & Queue
                    if (pageButtonsAlpha > 0.005f) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(
                                    end = FlagshipHorizontalPadding,
                                    bottom = contentBottomInsetDp + 10.dp,
                                )
                                .graphicsLayer {
                                    alpha = pageButtonsAlpha
                                    letTouchesThroughWhenHidden()
                                },
                        ) {
                            FlagshipPressScaleButton(
                                iconRes = R.drawable.flagship_expand_less,
                                tint = Color.White,
                                containerColor = if (expandMenuOpen) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
                                contentDescription = "Track actions",
                                modifier = Modifier
                                    .onGloballyPositioned { chevronBounds = it.boundsInWindow() }
                                    .graphicsLayer { alpha = if (expandMenuOpen) 0f else 1f },
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    expandMenuOpen = !expandMenuOpen
                                },
                            )
                            if (activePageKind == 2) {
                                FlagshipPressScaleButton(
                                    iconRes = R.drawable.flagship_shuffle,
                                    tint = if (shuffleEnabled) Color.Black else Color.White,
                                    containerColor = if (shuffleEnabled) Color.White else Color.White.copy(alpha = 0.14f),
                                    contentDescription = "Shuffle",
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        MusicPlayerState.toggleShuffle()
                                    },
                                )
                                FlagshipPressScaleButton(
                                    iconRes = R.drawable.flagship_all_inclusive,
                                    tint = if (endlessEnabled) Color.Black else Color.White,
                                    containerColor = if (endlessEnabled) Color.White else Color.White.copy(alpha = 0.14f),
                                    contentDescription = "Autoplay",
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        MusicPlayerState.toggleEndlessQueue()
                                    },
                                )
                            } else {
                                FlagshipPressScaleButton(
                                    iconRes = if (isFavorite) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                                    tint = if (isFavorite) Color(0xFFFF375F) else Color.White,
                                    containerColor = Color.White.copy(alpha = 0.14f),
                                    contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                        MusicPlayerState.toggleFavorite(track)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // ── Layer 7: Top Bending Pull-Down Handle ──
            if (spOver72) {
                FlagshipPlayerHandle(
                    isSettledExpanded = spSettled,
                    statusTop = statusTopDp,
                    enabled = spOver78,
                    isDarkPageOpen = isPageOpen,
                    onCollapse = {
                        if (isPageOpen) {
                            MusicPlayerState.lyricsOpen = false
                            MusicPlayerState.queueOpen = false
                        } else {
                            onCollapse()
                        }
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }

            // Floating circular chevron action menu
            FlagshipExpandMenuOverlay(
                visible = expandMenuOpen && spSettled,
                chevronRect = chevronBounds,
                isFavorite = isFavorite,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                menuSlotsCsv = settingsState.flagshipMenuSlots,
                isPageOpen = isPageOpen,
                onDismiss = { expandMenuOpen = false },
                onToggleFavorite = { MusicPlayerState.toggleFavorite(track) },
                onToggleShuffle = { MusicPlayerState.toggleShuffle() },
                onToggleRepeat = { MusicPlayerState.toggleRepeat() },
                onOpenLyrics = {
                    if (isLyricsOpen) {
                        MusicPlayerState.lyricsOpen = false
                    } else {
                        MusicPlayerState.queueOpen = false
                        MusicPlayerState.lyricsOpen = true
                    }
                },
                onOpenQueue = {
                    if (isQueueOpen) {
                        MusicPlayerState.queueOpen = false
                    } else {
                        MusicPlayerState.lyricsOpen = false
                        MusicPlayerState.queueOpen = true
                    }
                },
                onOpenOutput = { onOpenOutputPopup(chevronBounds.center.x, chevronBounds.top) },
                onOpenEngine = { onOpenEnginePopup(chevronBounds.center.x, chevronBounds.top) },
                onToggleTranslation = {
                    SettingsStore.setBoolean(context, SettingsStore.KEY_LYRICS_TRANSLATION_ENABLED, !settingsState.lyricsTranslationEnabled)
                },
                onOpenCustomize = {
                    expandMenuOpen = false
                    onOpenCustomize()
                },
                onOpenMoreOptions = { onOpenMoreMenu(chevronBounds.center.x, chevronBounds.top) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Live card preview rendered inside both the hold-anywhere Player Style Selector Carousel
 * and the interactive Flagship Customization studio.
 */
@Composable
fun FlagshipSelectorPreviewCard(
    modifier: Modifier = Modifier,
    highlightedPart: String? = null,
    onSelectPart: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val track = MusicPlayerState.currentTrack
    val artUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val ambient = rememberFlagshipAmbientColors()
    FollowArtworkAmbient(ambient, artUrl)
    val clock = rememberFlagshipAmbientClock(running = true)
    val isPlaying = MusicPlayerState.isPlaying
    val dur = MusicPlayerState.durationMs.coerceAtLeast(1L)
    val pos = MusicPlayerState.positionMs
    val frac = (pos.toFloat() / dur).coerceIn(0f, 1f)
    val glassState = rememberFlagshipGlassState()

    val backdropMode = settingsState.flagshipBackdrop
    val edgeToEdge = settingsState.flagshipCoverStyle != SettingsStore.FLAGSHIP_COVER_SQUARED
    val transportMode = settingsState.flagshipTransportLayout
    val useCardDeck = settingsState.flagshipBarStyle != SettingsStore.FLAGSHIP_BAR_VOLUME
    val expandedCard = settingsState.flagshipBarExpanded
    val showOutputPill = settingsState.flagshipShowOutputPill
    val highlightStroke = Color(0xFFFF375F)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0E)),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val cardHeight = maxHeight
            val coverH = cardHeight * EdgeCoverFraction
            val coverHPx = with(LocalDensity.current) { coverH.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .flagshipGlassBackdropCapture(glassState)
                    .then(
                        if (onSelectPart != null) Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelectPart("cover") } else Modifier,
                    ),
            ) {
                FlagshipSheetBackdrop(
                    backdropMode = backdropMode,
                    url = artUrl,
                    colors = ambient,
                    time = clock,
                    modifier = Modifier.fillMaxSize(),
                )
                if (edgeToEdge && !artUrl.isNullOrBlank()) {
                    FlagshipCoverReflection(
                        url = artUrl,
                        coverHeight = { coverHPx },
                        magnify = { 1f },
                        alpha = { 1f },
                        steady = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight - coverH)
                            .align(Alignment.BottomCenter),
                    )
                    FlagshipCoverVeil(
                        colors = ambient,
                        alpha = { 1f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight - coverH)
                            .align(Alignment.BottomCenter),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(coverH),
                    ) {
                        FlagshipBlurredCoverPicture(
                            url = artUrl,
                            alpha = { 1f },
                            modifier = Modifier.fillMaxSize(),
                        )
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(artUrl)
                                .size(CoilSize(512, 512))
                                .crossfade(false)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .flagshipCoverMorphFade(bottomShare = { FrostedEdgeFadeFraction }),
                        )
                    }
                } else {
                    val boxModifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 26.dp, start = 24.dp, end = 24.dp)
                        .fillMaxWidth()
                        .height((cardHeight * 0.44f).coerceAtLeast(80.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                    if (!artUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(artUrl)
                                .size(CoilSize(512, 512))
                                .crossfade(false)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = boxModifier,
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = boxModifier) {
                            Icon(
                                painter = painterResource(R.drawable.ic_itune_waves),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }
            }

            if (edgeToEdge) {
                FlagshipCoverFrost(
                    glassState = glassState,
                    url = artUrl,
                    colors = ambient,
                    alpha = { 1f },
                    modifier = Modifier.fillMaxSize(),
                )
                FlagshipControlsShade(
                    progressProvider = { 1f },
                    maxHeight = maxHeight,
                    fadeProvider = { 1f },
                    glareProvider = ambient::glare,
                )
            }

            if (highlightedPart == "cover") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(coverH * 0.88f)
                        .padding(8.dp)
                        .border(1.5.dp, highlightStroke, RoundedCornerShape(16.dp)),
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (highlightedPart == "menu") {
                                Modifier
                                    .border(1.3.dp, highlightStroke, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            } else Modifier,
                        )
                        .then(
                            if (onSelectPart != null) Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelectPart("menu") } else Modifier,
                        ),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = track?.title?.ifBlank { "No Title" } ?: "Not Playing",
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track?.artists.orEmpty(),
                            color = Color.White.copy(alpha = 0.72f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val sideAction = remember(settingsState.flagshipSideButton) {
                        FlagshipStudioMenuAction.parseSide(settingsState.flagshipSideButton)
                    }
                    val menuSlots = remember(settingsState.flagshipMenuSlots) {
                        FlagshipStudioMenuAction.parseSlots(settingsState.flagshipMenuSlots)
                    }
                    if (highlightedPart == "menu") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.46f))
                                .border(0.8.dp, highlightStroke.copy(alpha = 0.7f), CircleShape)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        ) {
                            menuSlots.forEach { slotAction ->
                                Icon(
                                    painter = painterResource(slotAction.icon),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(10.dp),
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    if (highlightedPart == "menu") highlightStroke.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f),
                                ),
                        ) {
                            Icon(
                                painter = painterResource(sideAction.icon),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    if (highlightedPart == "menu") highlightStroke else Color.White.copy(alpha = 0.14f),
                                ),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.flagship_expand_less),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                val seekStyle = remember(settingsState.flagshipSeekBarStyle) {
                    SeekBarStyle.fromPref(settingsState.flagshipSeekBarStyle)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (highlightedPart == "controls" || highlightedPart == "seekbar") {
                                Modifier
                                    .border(1.1.dp, highlightStroke.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            } else Modifier,
                        )
                        .then(
                            if (onSelectPart != null) Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelectPart("controls") } else Modifier,
                        ),
                ) {
                    SeekBarTrack(
                        style = seekStyle,
                        fractionProvider = { frac },
                        activeColor = Color.White,
                        inactiveColor = Color.White.copy(alpha = 0.24f),
                        animateWave = isPlaying || highlightedPart == "controls" || highlightedPart == "seekbar",
                        clockRunning = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = makeStyleTimeString(pos),
                        color = Color.White.copy(alpha = 0.65f),
                        fontFamily = SFProDisplay,
                        fontSize = 9.5.sp,
                    )
                    Text(
                        text = if (settingsState.flagshipEndTimestamp) {
                            makeStyleTimeString(dur)
                        } else {
                            "-${makeStyleTimeString((dur - pos).coerceAtLeast(0L))}"
                        },
                        color = Color.White.copy(alpha = 0.65f),
                        fontFamily = SFProDisplay,
                        fontSize = 9.5.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                val skipCycle = remember { FlagshipSkipCycleState() }
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (highlightedPart == "controls") {
                                Modifier
                                    .border(1.3.dp, highlightStroke, RoundedCornerShape(12.dp))
                                    .padding(vertical = 4.dp)
                            } else Modifier,
                        )
                        .then(
                            if (onSelectPart != null) Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelectPart("controls") } else Modifier,
                        ),
                ) {
                    if (transportMode == SettingsStore.FLAGSHIP_TRANSPORT_QUEUE_REPEAT) {
                        Icon(
                            painter = painterResource(R.drawable.flagship_queue),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier.size(16.dp),
                        )
                    } else if (transportMode == SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC) {
                        Icon(
                            painter = painterResource(R.drawable.flagship_ten_seconds),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        FlagshipSkipGlyph(cycle = skipCycle, backwards = true, color = Color.White, width = 26.dp)
                    }

                    FlagshipPlayGlyph(playing = isPlaying, color = Color.White, height = 26.dp)

                    if (transportMode == SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC) {
                        Icon(
                            painter = painterResource(R.drawable.flagship_ten_seconds),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer { scaleX = -1f },
                        )
                    } else if (transportMode == SettingsStore.FLAGSHIP_TRANSPORT_QUEUE_REPEAT) {
                        Icon(
                            painter = painterResource(R.drawable.flagship_repeat),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        FlagshipSkipGlyph(cycle = skipCycle, backwards = false, color = Color.White, width = 26.dp)
                    }
                }
                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (highlightedPart == "bar") {
                                Modifier
                                    .border(1.3.dp, highlightStroke, RoundedCornerShape(14.dp))
                                    .padding(3.dp)
                            } else Modifier,
                        )
                        .then(
                            if (onSelectPart != null) Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelectPart("bar") } else Modifier,
                        ),
                ) {
                    if (useCardDeck) {
                        val previewLines = MusicPlayerState.lyrics
                        val previewTranslationMap by LyricsTranslationHelper.currentSongTranslations.collectAsStateWithLifecycle()
                        val previewAligned = remember(previewLines, previewTranslationMap, track?.id) {
                            LyricsTranslationHelper.alignTranslationsToLines(previewLines, previewTranslationMap[track?.id.orEmpty()])
                        }
                        val previewIdx = remember(previewLines, pos) {
                            previewLines.indexOfLast { it.timeMs <= pos }.takeIf { it >= 0 }
                                ?: if (previewLines.isNotEmpty()) 0 else -1
                        }
                        val previewTrans = if (previewIdx >= 0) previewAligned[previewIdx]?.takeIf { it.isNotBlank() } else null
                        val previewOrig = previewLines.getOrNull(previewIdx)?.text?.takeIf { it.isNotBlank() } ?: "Lyrics"
                        val cardH = if (expandedCard) 42.dp else 32.dp
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth(0.92f)
                                    .height(cardH)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.025f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp)),
                            )
                            Column(
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 5.dp)
                                    .height(cardH)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    text = if (settingsState.lyricsReplaceOriginal && previewTrans != null) previewTrans else previewOrig,
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontFamily = SFProDisplay,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (expandedCard && !settingsState.lyricsReplaceOriginal && previewTrans != null) {
                                    Text(
                                        text = previewTrans,
                                        color = Color.White.copy(alpha = 0.68f),
                                        fontFamily = SFProDisplay,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (!settingsState.hideVolumeBar) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f)),
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(0.58f)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.85f)),
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = if (showOutputPill) Arrangement.SpaceBetween else Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (showOutputPill) {
                                    Box(
                                        modifier = Modifier
                                            .height(18.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Output",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontFamily = SFProDisplay,
                                            fontSize = 9.sp,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(56.dp, 18.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "≡  •  ⫶",
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontSize = 9.sp,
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
