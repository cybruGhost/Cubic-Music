@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.media3.common.util.UnstableApi::class,
)
package app.it.fast4x.rimusic.ui.screens.player

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.LocalPlayerServiceBinder
import app.it.fast4x.rimusic.cleanPrefix
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.BackgroundProgress
import app.it.fast4x.rimusic.enums.MiniPlayerType
import app.it.fast4x.rimusic.enums.NavRoutes
import app.it.fast4x.rimusic.enums.ThumbnailRoundness
import app.it.fast4x.rimusic.radio.OnlineRadioController
import app.it.fast4x.rimusic.radio.RADIO_MEDIA_ID_PREFIX
import app.it.fast4x.rimusic.service.modern.CrossfadePhase
import app.it.fast4x.rimusic.service.modern.CrossfadeState
import app.it.fast4x.rimusic.service.modern.PlayerServiceModern
import app.it.fast4x.rimusic.thumbnailShape
import app.it.fast4x.rimusic.typography
import app.it.fast4x.rimusic.ui.components.themed.NowPlayingSongIndicator
import app.it.fast4x.rimusic.ui.styling.Dimensions
import app.it.fast4x.rimusic.ui.styling.favoritesIcon
import app.it.fast4x.rimusic.utils.DisposableListener
import app.it.fast4x.rimusic.utils.backgroundProgressKey
import app.it.fast4x.rimusic.utils.conditional
import app.it.fast4x.rimusic.utils.disableClosingPlayerSwipingDownKey
import app.it.fast4x.rimusic.utils.disableScrollingTextKey
import app.it.fast4x.rimusic.utils.effectRotationKey
import app.it.fast4x.rimusic.utils.getLikedIcon
import app.it.fast4x.rimusic.utils.getUnlikedIcon
import app.it.fast4x.rimusic.utils.intent
import app.it.fast4x.rimusic.utils.isExplicit
import app.it.fast4x.rimusic.utils.miniPlayerTypeKey
import app.it.fast4x.rimusic.utils.nowPlayingProgressRingKey
import app.it.fast4x.rimusic.utils.playNext
import app.it.fast4x.rimusic.utils.playPrevious
import app.it.fast4x.rimusic.utils.rememberPreference
import app.it.fast4x.rimusic.utils.semiBold
import app.it.fast4x.rimusic.utils.bold
import app.it.fast4x.rimusic.utils.thumbnailRoundnessKey
import app.kreate.android.R
import app.kreate.android.me.knighthat.coil.ImageCacheFactory
import app.kreate.android.me.knighthat.sync.YouTubeSync
import app.kreate.android.me.knighthat.utils.Toaster
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

// ─── Liquid crossfade palette (mirrors GetSeekBar.kt) ────────────────────────
private val crossfadeLiquidColors = listOf(
    Color(0xFF123B31),
    Color(0xFF2EE59D),
    Color(0xFF5B2FD9),
    Color(0xFFF472B6),
    Color(0xFFFB7185),
    Color(0xFF381A33),
)

/**
 * Draws a shifting, pulsing rainbow outline — the same liquid gradient logic
 * used in [animatedCrossfadeTimelineModifier] in GetSeekBar.kt — but applied
 * as a border around the MiniPlayer card.
 *
 * Two layers:
 *  1. A wide, soft outer halo (alpha ≈ 0.28 * pulse) for the glow bloom.
 *  2. A tight inner edge (alpha ≈ 0.92 * pulse) for the crisp rainbow border.
 */
private fun Modifier.crossfadeGlowBorder(
    isActive : Boolean,
    shift    : Float,   // -1f → 1f (horizontal sweep, from infiniteTransition)
    pulse    : Float,   // 0.78f ↔ 1f (breathe, from infiniteTransition)
    cornerPx : Float,
    strokePx : Float,
): Modifier {
    if (!isActive) return this
    return drawWithContent {
        drawContent()

        val gradStart = Offset(x = size.width * shift - size.width, y = 0f)
        val gradEnd   = Offset(x = gradStart.x + size.width * 2f,  y = size.height)

        // Layer 1 — wide soft halo
        drawRoundRect(
            brush        = Brush.linearGradient(
                colors = crossfadeLiquidColors,
                start  = gradStart,
                end    = gradEnd
            ),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style        = Stroke(width = strokePx * 5f),
            alpha        = 0.28f * pulse
        )
        // Layer 2 — crisp rainbow edge (reversed palette, complementary sweep)
        drawRoundRect(
            brush        = Brush.linearGradient(
                colors = crossfadeLiquidColors.reversed(),
                start  = Offset(x = size.width - gradEnd.x, y = 0f),
                end    = Offset(x = size.width - gradStart.x, y = size.height)
            ),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style        = Stroke(width = strokePx),
            alpha        = 0.94f * pulse
        )
    }
}

// ─── MiniPlayer ───────────────────────────────────────────────────────────────

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MiniPlayer(
    showPlayer  : () -> Unit,
    hidePlayer  : () -> Unit,
    navController: NavController? = null,
) {
    val binder = LocalPlayerServiceBinder.current
    binder?.player ?: return

    val context       = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var lastResumeMs by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                lastResumeMs = SystemClock.elapsedRealtime()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val displayedPlayerState = rememberDisplayedPlayerState(binder)
    val fallbackCrossfadeState = remember { mutableStateOf(CrossfadeState(CrossfadePhase.DISABLED)) }
    val crossfadeState by binder.service.crossfadeState.collectAsState(fallbackCrossfadeState.value)
    val isCrossfading = crossfadeState.isActive

    // ── Error state ───────────────────────────────────────────────────────────
    var playerError by remember(binder.player) { mutableStateOf<PlaybackException?>(binder.player.playerError) }
    binder.player.DisposableListener {
        object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                playerError = binder.player.playerError
            }
            override fun onPlayerError(error: PlaybackException) {
                playerError = error
            }
        }
    }

    val mediaItem       = displayedPlayerState.mediaItem ?: return
    val isOnlineRadio = mediaItem.mediaId.startsWith(RADIO_MEDIA_ID_PREFIX)
    val radioState by OnlineRadioController.state.collectAsState()
    val shouldBePlaying = displayedPlayerState.shouldBePlaying && playerError == null
    val isBuffering     = displayedPlayerState.isBuffering
    playerError?.let { PlayerError(error = it) }

    // ── Like state ────────────────────────────────────────────────────────────
    val isSongLiked by remember(mediaItem.mediaId) {
        if (isOnlineRadio) kotlinx.coroutines.flow.flowOf(false)
        else Database.songTable.isLiked(mediaItem.mediaId).distinctUntilChanged()
    }.collectAsState(false, Dispatchers.IO)
    val isFavorite = if (isOnlineRadio) mediaItem.mediaId.removePrefix(RADIO_MEDIA_ID_PREFIX) in radioState.favoriteIds else isSongLiked

    var miniPlayerType by rememberPreference(miniPlayerTypeKey, MiniPlayerType.Modern)
    val showCastButton by rememberPreference("show_cast_button", true)
    var showCastDialog by remember { mutableStateOf(false) }
    if (showCastDialog) {
        app.cubic.android.cast.CubicCastDialog(
            mediaItem = mediaItem,
            startPositionMs = displayedPlayerState.position,
            onDismiss = { showCastDialog = false },
        )
    }

    fun toggleLike() {
        if (isOnlineRadio) {
            radioState.currentStation?.takeIf { it.uuid == mediaItem.mediaId.removePrefix(RADIO_MEDIA_ID_PREFIX) }
                ?.let(OnlineRadioController::toggleFavorite)
            return
        }
        CoroutineScope(Dispatchers.IO).launch { YouTubeSync.toggleSongLike(context, mediaItem) }
    }

    val positionAndDuration = displayedPlayerState.position to displayedPlayerState.duration
    val progressFraction = remember(positionAndDuration) {
        val position = positionAndDuration.first
        val duration = positionAndDuration.second
        if (position < 0L || duration <= 0L) {
            0f
        } else {
            (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        }
    }

    // ── Swipe-to-dismiss ──────────────────────────────────────────────────────
    @Suppress("DEPRECATION")
    // A drag animation can be interrupted when the screen turns off. Recreate its
    // offset after resume or a track change so the controls cannot stay offscreen.
    val dismissState = key(lastResumeMs, mediaItem.mediaId) { rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.Settled) return@rememberSwipeToDismissBoxState true
            // A screen-unlock gesture can land on the mini-player as the Activity
            // resumes. Ignore that gesture rather than skipping the current song.
            if (SystemClock.elapsedRealtime() - lastResumeMs < 1_000L) return@rememberSwipeToDismissBoxState false
            when (value) {
                SwipeToDismissBoxValue.StartToEnd ->
                    if (miniPlayerType == MiniPlayerType.Essential) toggleLike()
                    else binder.playPreviousOrReplay()
                SwipeToDismissBoxValue.EndToStart -> binder.player.seekToNext()
                else -> Unit
            }
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            false
        }
    ) }

    // ── Preferences ───────────────────────────────────────────────────────────
    val backgroundProgress              by rememberPreference(backgroundProgressKey, BackgroundProgress.MiniPlayer)
    val effectRotationEnabled           by rememberPreference(effectRotationKey, true)
    val disableClosingPlayerSwipingDown by rememberPreference(disableClosingPlayerSwipingDownKey, false)
    val disableScrollingText            by rememberPreference(disableScrollingTextKey, false)
    val nowPlayingProgressRing          by rememberPreference(nowPlayingProgressRingKey, true)
    val thumbnailRoundness              by rememberPreference(thumbnailRoundnessKey, ThumbnailRoundness.Heavy)

    // ── Play/pause pill shape ─────────────────────────────────────────────────
    val shouldBePlayingTransition = updateTransition(shouldBePlaying, label = "shouldBePlaying")
    val playPauseRoundness by shouldBePlayingTransition.animateDp(
        transitionSpec = { tween(100, easing = LinearEasing) },
        label = "playPauseRoundness",
        targetValueByState = { if (it) 14.dp else 22.dp }
    )

    // ── Icon spin ─────────────────────────────────────────────────────────────
    var isRotated by rememberSaveable { mutableStateOf(false) }
    val rotationAngle by animateFloatAsState(
        targetValue    = if (isRotated) 360F else 0f,
        animationSpec  = tween(200),
        label          = "iconRotation"
    )

    // ── Density — hoisted so DrawScope lambdas stay non-Composable ───────────
    val density        = LocalDensity.current
    val strokeWidthPx  = with(density) { 2.dp.toPx()  }
    val cornerRadiusPx = with(density) { 12.dp.toPx() }
    val closeSwipeThresholdPx = with(density) { 96.dp.toPx() }

    // ── Liquid crossfade glow animation ───────────────────────────────────────
    // The glow's infinite animation must not run throughout ordinary playback.
    val glowShift: Float
    val glowPulse: Float
    if (isCrossfading) {
        val glowTransition = rememberInfiniteTransition(label = "miniPlayerCrossfadeGlow")
        glowShift = glowTransition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
            label = "glowShift"
        ).value
        glowPulse = glowTransition.animateFloat(
            initialValue = 0.78f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glowPulse"
        ).value
    } else {
        glowShift = 0f
        glowPulse = 1f
    }

    // ── Shapes & brushes ──────────────────────────────────────────────────────
    val glassShape          = RoundedCornerShape(18.dp)
    val colorPaletteSnap    = colorPalette()
    // Cubic Deck look: a dark card tinted by the artwork, filled from the left as the song plays.
    val miniTones = rememberArtworkTones(
        mediaItem.mediaMetadata.artworkUri?.toString().orEmpty(),
        colorPaletteSnap.accent,
    )
    val miniInk = Color(0xFF111114)

    val glassBrush = Brush.horizontalGradient(
        colors = listOf(
            androidx.compose.ui.graphics.lerp(miniTones.deep, miniInk, 0.25f),
            miniInk,
        )
    )
    val glassHighlightBrush = Brush.verticalGradient(
        colors = listOf(Color.White.copy(alpha = 0.06f), Color.Transparent)
    )

    // ── Root container ────────────────────────────────────────────────────────
    SwipeToDismissBox(
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .shadow(12.dp, glassShape)
            .clip(glassShape),
        state = dismissState,
        backgroundContent = {
            val offset = try { dismissState.requireOffset() } catch (_: Exception) { 0f }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colorPalette().background1)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = when {
                    offset > 0 -> Arrangement.Start
                    offset < 0 -> Arrangement.End
                    else       -> Arrangement.Center
                },
                verticalAlignment = Alignment.CenterVertically
            ) {
                val icon: ImageVector? = when {
                    offset > 0 ->
                        if (miniPlayerType == MiniPlayerType.Modern)
                            ImageVector.vectorResource(R.drawable.play_skip_back)
                        else if (isSongLiked)
                            ImageVector.vectorResource(R.drawable.heart)
                        else
                            ImageVector.vectorResource(R.drawable.heart_outline)
                    offset < 0 -> ImageVector.vectorResource(R.drawable.play_skip_forward)
                    else       -> null
                }
                if (icon != null)
                    Icon(imageVector = icon, contentDescription = null,
                        tint = colorPalette().iconButtonPlayer)
            }
        }
    ) {

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment     = Alignment.Top,
            modifier = Modifier
                .combinedClickable(
                    onLongClick = {
                        navController?.navigate(NavRoutes.queue.name)
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onClick = { showPlayer() }
                )
                .pointerInput(binder, disableClosingPlayerSwipingDown, closeSwipeThresholdPx) {
                    var verticalDistance = 0f
                    detectVerticalDragGestures(
                        onDragStart = { verticalDistance = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            verticalDistance += dragAmount
                            change.consume()
                        },
                        onDragEnd = {
                            if (SystemClock.elapsedRealtime() - lastResumeMs >= 1_000L) {
                                when {
                                    verticalDistance < -closeSwipeThresholdPx -> showPlayer()
                                    verticalDistance > closeSwipeThresholdPx -> {
                                        if (disableClosingPlayerSwipingDown) {
                                            Toaster.i(R.string.player_swiping_down_is_disabled)
                                        } else {
                                            binder.stopRadio()
                                            binder.player.clearMediaItems()
                                            hidePlayer()
                                            runCatching {
                                                context.stopService(context.intent<PlayerServiceModern>())
                                            }
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    }
                                }
                            }
                            verticalDistance = 0f
                        },
                        onDragCancel = { verticalDistance = 0f },
                    )
                }
                // Frosted glass base
                .background(brush = glassBrush, shape = glassShape)
                // Top-edge light shimmer
                .background(brush = glassHighlightBrush, shape = glassShape)
                // Static glass border — always visible
                .border(width = 1.dp, color = Color.White.copy(alpha = 0.08f), shape = glassShape)
                // ✦ Liquid rainbow crossfade glow — only draws during crossfade ✦
                .crossfadeGlowBorder(
                    isActive  = isCrossfading,
                    shift     = glowShift,
                    pulse     = glowPulse,
                    cornerPx  = cornerRadiusPx,
                    strokePx  = strokeWidthPx,
                )
                .fillMaxWidth()
                // Progress fills the card from the left, with a bright leading edge.
                .drawWithContent {
                    if (backgroundProgress == BackgroundProgress.Both ||
                        backgroundProgress == BackgroundProgress.MiniPlayer
                    ) {
                        val filled = progressFraction * size.width
                        drawRect(
                            color = miniTones.glow.copy(alpha = 0.16f),
                            size  = Size(width = filled, height = size.height)
                        )
                        drawRect(
                            color   = miniTones.glow,
                            topLeft = Offset((filled - 2.dp.toPx()).coerceAtLeast(0f), size.height * 0.2f),
                            size    = Size(width = 2.dp.toPx(), height = size.height * 0.6f)
                        )
                    }
                    drawContent()
                }
        ) {

            Spacer(Modifier.width(2.dp))

            // ── Album art ─────────────────────────────────────────────────
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.height(Dimensions.miniPlayerHeight)
            ) {
                val outgoingArtwork = crossfadeState.outgoingItem
                    ?.mediaMetadata
                    ?.artworkUri
                    ?.toString()
                val currentArtwork = if (isCrossfading && !outgoingArtwork.isNullOrBlank()) {
                    outgoingArtwork
                } else {
                    mediaItem.mediaMetadata.artworkUri?.toString()
                }
                val incomingArtwork = crossfadeState.incomingItem
                    ?.mediaMetadata
                    ?.artworkUri
                    ?.toString()
                val crossfadeArtProgress = crossfadeState.progress.coerceIn(0f, 1f)
                val thumbnailShape = thumbnailShape()

                val artworkContent: @Composable BoxScope.() -> Unit = {
                    Box(
                        modifier = Modifier
                            .clip(thumbnailShape)
                            .fillMaxSize()
                    ) {
                        ImageCacheFactory.Thumbnail(
                            thumbnailUrl = currentArtwork,
                            contentScale = ContentScale.FillHeight,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (isCrossfading && !incomingArtwork.isNullOrBlank()) {
                            ImageCacheFactory.Thumbnail(
                                thumbnailUrl = incomingArtwork,
                                contentScale = ContentScale.FillHeight,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawWithContent {
                                        val split = size.width * crossfadeArtProgress
                                        val path = Path().apply {
                                            moveTo(0f, 0f)
                                            lineTo(split, 0f)
                                            lineTo(size.width, size.height)
                                            lineTo(0f, size.height)
                                            close()
                                        }
                                        clipPath(path) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                            )
                        }
                    }
                }
                if (nowPlayingProgressRing) {
                    val progressCornerRadius = when (thumbnailRoundness) {
                        ThumbnailRoundness.None -> 0.dp
                        ThumbnailRoundness.Light -> 8.dp
                        ThumbnailRoundness.Medium -> 12.dp
                        ThumbnailRoundness.Heavy -> 16.dp
                    }
                    NowPlayingProgressOutline(
                        position = positionAndDuration.first,
                        duration = positionAndDuration.second,
                        modifier = Modifier.size(48.dp),
                        strokeWidth = 2.dp,
                        contentPadding = 0.dp,
                        cornerRadius = progressCornerRadius,
                        content = artworkContent
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .clip(thumbnailShape)
                            .size(48.dp),
                        content = artworkContent
                    )
                }
                NowPlayingSongIndicator(mediaItem.mediaId, binder.player)
            }

            // ── Song info ─────────────────────────────────────────────────
            AnimatedContent(
                targetState = Triple(
                    mediaItem.mediaId,
                    cleanPrefix(mediaItem.mediaMetadata.title?.toString()?.takeUnless { it.equals("null", true) }.orEmpty()),
                    cleanPrefix(mediaItem.mediaMetadata.artist?.toString()?.takeUnless { it.equals("null", true) }.orEmpty())
                ),
                transitionSpec = {
                    (slideInVertically(tween(220)) { it / 3 } + fadeIn(tween(220)))
                        .togetherWith(slideOutVertically(tween(160)) { -it / 3 } + fadeOut(tween(160)))
                },
                label = "miniPlayerTrack",
                modifier = Modifier
                    .height(Dimensions.miniPlayerHeight)
                    .weight(1f)
            ) { (_, title, artist) ->
              Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    if (mediaItem.isExplicit)
                        app.it.fast4x.rimusic.ui.components.themed.IconButton(
                            icon = R.drawable.explicit, color = Color.White,
                            enabled = true, onClick = {},
                            modifier = Modifier.size(14.dp)
                        )
                    BasicText(
                        text     = title,
                        style    = typography().xs.bold.copy(color = Color.White),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.conditional(!disableScrollingText) {
                            basicMarquee(iterations = Int.MAX_VALUE)
                        }
                    )
                }
                BasicText(
                    text     = artist,
                    style    = typography().xxs.semiBold.copy(color = miniTones.glow),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.conditional(!disableScrollingText) {
                        basicMarquee(iterations = Int.MAX_VALUE)
                    }
                )
              }
            }

            Spacer(Modifier.width(2.dp))

            // ── Playback controls ─────────────────────────────────────────
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (showCastButton) 8.dp else 12.dp),
                verticalAlignment     = Alignment.CenterVertically,
                modifier = Modifier.height(Dimensions.miniPlayerHeight)
            ) {
                if (showCastButton) {
                    androidx.compose.material3.IconButton(
                        onClick = { showCastDialog = true },
                        modifier = Modifier.size(48.dp),
                    ) {
                        androidx.compose.material3.Icon(
                            painter = painterResource(R.drawable.baseline_cast_24),
                            contentDescription = androidx.compose.ui.res.stringResource(R.string.cast_title),
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                if (miniPlayerType == MiniPlayerType.Essential)
                    app.it.fast4x.rimusic.ui.components.themed.IconButton(
                        icon = R.drawable.play_skip_back,
                        color = Color.White.copy(alpha = 0.85f),
                        onClick = {
                            binder.playPreviousOrReplay()
                            if (effectRotationEnabled) isRotated = !isRotated
                        },
                        modifier = Modifier
                            .rotate(rotationAngle)
                            .padding(horizontal = 2.dp, vertical = 8.dp)
                            .size(24.dp)
                    )

                // Play / pause — frosted glass lens
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(playPauseRoundness))
                        .clickable {
                            if (shouldBePlaying) binder.gracefulPause()
                            else binder.gracefulPlay()
                            if (effectRotationEnabled) isRotated = !isRotated
                        }
                        .background(miniTones.glow)
                        .size(44.dp)
                ) {
                    if (isBuffering && shouldBePlaying) {
                        CircularWavyProgressIndicator(
                            color       = miniInk,
                            trackColor  = miniInk.copy(alpha = 0.3f),
                            modifier    = Modifier
                                .rotate(rotationAngle)
                                .align(Alignment.Center)
                                .size(24.dp),
                            stroke      = Stroke(strokeWidthPx),
                            trackStroke = Stroke(strokeWidthPx)
                        )
                    } else {
                        Image(
                            painter     = painterResource(
                                if (shouldBePlaying) R.drawable.pause else R.drawable.play
                            ),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(miniInk),
                            modifier    = Modifier
                                .rotate(rotationAngle)
                                .align(Alignment.Center)
                                .size(22.dp)
                        )
                    }
                }

                if (miniPlayerType == MiniPlayerType.Essential)
                    app.it.fast4x.rimusic.ui.components.themed.IconButton(
                        icon = R.drawable.play_skip_forward,
                        color = Color.White.copy(alpha = 0.85f),
                        onClick = {
                            binder.player.playNext()
                            if (effectRotationEnabled) isRotated = !isRotated
                        },
                        modifier = Modifier
                            .rotate(rotationAngle)
                            .padding(horizontal = 2.dp, vertical = 8.dp)
                            .size(24.dp)
                    )

                if (miniPlayerType == MiniPlayerType.Modern)
                    app.it.fast4x.rimusic.ui.components.themed.IconButton(
                        icon    = if (isFavorite) getLikedIcon() else getUnlikedIcon(),
                        color   = if (isFavorite) miniTones.glow else Color.White.copy(alpha = 0.85f),
                        onClick = ::toggleLike,
                        modifier = Modifier
                            .rotate(rotationAngle)
                            .padding(horizontal = 2.dp, vertical = 8.dp)
                            .size(24.dp)
                    )
            }

            Spacer(Modifier.width(2.dp))
        }
    }
}
