package app.it.fast4x.rimusic.ui.screens.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.utils.formatAsDuration
import app.kreate.android.R
import app.kreate.android.me.knighthat.coil.ImageCacheFactory

private val DeckInk = Color(0xFF0B0B0E)
private val DeckLine = Color.White.copy(alpha = 0.10f)
private val DeckPanel = Color.White.copy(alpha = 0.06f)
private val DeckPadding = 24.dp

/**
 * Cubic's own default player ("Cubic Deck"): a fanned stack of artwork tiles, left-aligned
 * heavy title, a ruler seek bar with a playhead, and a squircle control deck. Everything is
 * drawn on its own artwork-tinted backdrop, so it looks the same whatever the legacy
 * Standard player options are set to.
 */
@Composable
internal fun DeckPlayerSurface(
    mediaItem: MediaItem,
    isCanvasVisible: Boolean = false,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    shuffleEnabled: Boolean,
    repeatIconRes: Int,
    repeatEnabled: Boolean,
    isLiked: Boolean,
    crossfadeEnabled: Boolean,
    playbackErrorMessage: String? = null,
    errorActionLabel: String? = null,
    onErrorAction: (() -> Unit)? = null,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onLike: () -> Unit,
    onLyrics: () -> Unit,
    onQueue: () -> Unit,
    onSleepTimer: () -> Unit,
    onAppearance: () -> Unit,
    onMore: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = mediaItem.toSurfaceTrack()
    val tones = rememberArtworkTones(track.artworkUrl, colorPalette().accent)
    val artworkPainter = if (track.artworkUrl.isNotBlank()) ImageCacheFactory.Painter(track.artworkUrl) else null
    val scrub = rememberScrubState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isCanvasVisible) Color.Transparent else DeckInk)
    ) {
        if (!isCanvasVisible) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.verticalGradient(listOf(tones.deep, DeckInk), endY = size.height * 0.85f))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(tones.glow.copy(alpha = 0.32f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.32f),
                        radius = size.width * 0.85f,
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.5f, size.height * 0.32f),
                )
            }
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, DeckInk.copy(alpha = 0.92f))))
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Vertical + WindowInsetsSides.Horizontal))
                .padding(vertical = 8.dp),
        ) {
            DeckHeader(
                source = track.album.ifBlank { track.artist },
                onDismiss = onDismiss,
                onMore = onMore,
            )

            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = DeckPadding + 8.dp, vertical = 20.dp),
            ) {
                val side = minOf(maxWidth, maxHeight)
                when {
                    playbackErrorMessage != null -> PlayerSurfacePlaybackError(
                        message = playbackErrorMessage,
                        actionLabel = errorActionLabel,
                        onAction = onErrorAction,
                        foreground = Color.White,
                        accent = tones.glow,
                        modifier = Modifier.width(side),
                    )
                    !isCanvasVisible -> DeckArtworkStack(
                        painter = artworkPainter,
                        tones = tones,
                        isPlaying = isPlaying,
                        showCrossfade = crossfadeEnabled,
                        onPlayPause = onPlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        modifier = Modifier.size(side),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DeckPadding),
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = track.title,
                        color = Color.White,
                        fontSize = 26.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = track.artist,
                        color = tones.glow,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DeckSquareButton(
                    iconRes = if (isLiked) R.drawable.heart else R.drawable.heart_outline,
                    tint = if (isLiked) tones.glow else Color.White,
                    onClick = onLike,
                )
            }

            Spacer(Modifier.height(18.dp))

            DeckRulerSeekBar(
                positionMs = positionMs,
                durationMs = durationMs,
                glow = tones.glow,
                scrub = scrub,
                onSeek = onSeek,
                modifier = Modifier.padding(horizontal = DeckPadding),
            )

            Spacer(Modifier.height(16.dp))

            DeckControls(
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                canSkipPrevious = canSkipPrevious,
                canSkipNext = canSkipNext,
                shuffleEnabled = shuffleEnabled,
                repeatIconRes = repeatIconRes,
                repeatEnabled = repeatEnabled,
                glow = tones.glow,
                onShuffle = onShuffle,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onRepeat = onRepeat,
                modifier = Modifier.padding(horizontal = DeckPadding),
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DeckPadding - 8.dp),
            ) {
                DeckUtility(R.drawable.song_lyrics, stringResource(R.string.player_deck_lyrics), onLyrics)
                DeckUtility(R.drawable.playlist, stringResource(R.string.player_deck_queue), onQueue)
                DeckUtility(R.drawable.sleep, stringResource(R.string.player_deck_sleep), onSleepTimer)
                DeckUtility(R.drawable.color_palette, stringResource(R.string.player_deck_theme), onAppearance)
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DeckHeader(source: String, onDismiss: () -> Unit, onMore: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = DeckPadding - 4.dp),
    ) {
        DeckSquareButton(R.drawable.chevron_down, onClick = onDismiss)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
        ) {
            Text(
                text = stringResource(R.string.player_deck_playing_from).uppercase(),
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.5.sp,
                maxLines = 1,
            )
            Text(
                text = source.ifBlank { stringResource(R.string.player_deck_now_playing) },
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
        }
        DeckSquareButton(R.drawable.ellipsis_horizontal, onClick = onMore)
    }
}

/**
 * Artwork on top of two tinted tiles. While playing the tiles fan out behind it; on pause
 * they slide back under and the artwork steps back. Tap plays/pauses, swipe skips.
 */
@Composable
private fun DeckArtworkStack(
    painter: Painter?,
    tones: ArtworkTones,
    isPlaying: Boolean,
    showCrossfade: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fan by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
        label = "deck_fan",
    )
    val corner by animateDpAsState(if (isPlaying) 28.dp else 40.dp, label = "deck_corner")
    var dragX by remember { mutableFloatStateOf(0f) }
    val shape = RoundedCornerShape(corner)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { dragX = 0f },
                onDragEnd = {
                    when {
                        dragX > 120f -> onPrevious()
                        dragX < -120f -> onNext()
                    }
                    dragX = 0f
                },
                onDragCancel = { dragX = 0f },
                onHorizontalDrag = { change, amount ->
                    change.consume()
                    dragX += amount
                },
            )
        },
    ) {
        // Back tile.
        Box(
            Modifier
                .fillMaxSize(0.94f)
                .graphicsLayer {
                    rotationZ = -7f * fan
                    translationX = -14.dp.toPx() * fan
                    translationY = 10.dp.toPx() * fan
                }
                .clip(shape)
                .background(tones.muted)
                .border(1.dp, DeckLine, shape)
        )
        // Middle tile.
        Box(
            Modifier
                .fillMaxSize(0.97f)
                .graphicsLayer {
                    rotationZ = 4f * fan
                    translationX = 12.dp.toPx() * fan
                    translationY = 6.dp.toPx() * fan
                }
                .clip(shape)
                .background(Brush.linearGradient(listOf(tones.glow.copy(alpha = 0.85f), tones.glow.copy(alpha = 0.4f))))
        )
        // Artwork.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 0.9f + 0.1f * fan
                    scaleX = s
                    scaleY = s
                    translationX = dragX * 0.35f
                    rotationZ = dragX * 0.01f
                }
                .shadow(24.dp, shape)
                .clip(shape)
                .background(tones.muted)
                .clickable(onClick = onPlayPause),
        ) {
            if (painter != null) {
                Image(
                    painter = painter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    painterResource(R.drawable.musical_notes),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(64.dp),
                )
            }
            if (showCrossfade) {
                Text(
                    text = stringResource(R.string.crossfade_active_badge),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DeckInk.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** Tape-measure style seek bar: ticks, taller every tenth, with a white playhead. */
@Composable
private fun DeckRulerSeekBar(
    positionMs: Long,
    durationMs: Long,
    glow: Color,
    scrub: ScrubState,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val duration = validDuration(durationMs)
    val fraction = scrub.displayed(progressOf(positionMs, durationMs))
    val shownPosition = if (scrub.active) (fraction * duration).toLong() else positionMs
    Column(modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .scrubToSeek(scrub, durationMs, onSeek),
        ) {
            val spacing = 6.dp.toPx()
            val tickWidth = 2.dp.toPx()
            val count = (size.width / spacing).toInt().coerceAtLeast(1)
            val step = size.width / count
            val playedX = size.width * fraction
            for (i in 0..count) {
                val x = i * step
                val major = i % 10 == 0
                val played = x <= playedX
                val heightFactor = when {
                    played && major -> 1f
                    played -> 0.6f
                    major -> 0.6f
                    else -> 0.32f
                }
                val h = size.height * heightFactor
                drawRoundRect(
                    color = if (played) glow else Color.White.copy(alpha = if (major) 0.4f else 0.22f),
                    topLeft = Offset(x - tickWidth / 2f, size.height - h),
                    size = Size(tickWidth, h),
                    cornerRadius = CornerRadius(tickWidth, tickWidth),
                )
            }
            val headWidth = (if (scrub.active) 5.dp else 4.dp).toPx()
            drawRoundRect(
                color = Color.White,
                topLeft = Offset((playedX - headWidth / 2f).coerceIn(0f, size.width - headWidth), 0f),
                size = Size(headWidth, size.height),
                cornerRadius = CornerRadius(headWidth, headWidth),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = formatAsDuration(shownPosition),
                color = if (scrub.active) glow else Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (duration > 0L) formatAsDuration(duration) else "--:--",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun DeckControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    shuffleEnabled: Boolean,
    repeatIconRes: Int,
    repeatEnabled: Boolean,
    glow: Color,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playCorner by animateDpAsState(if (isPlaying) 22.dp else 34.dp, label = "deck_play_corner")
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(34.dp))
            .background(DeckPanel)
            .border(1.dp, DeckLine, RoundedCornerShape(34.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        DeckToggle(R.drawable.shuffle, shuffleEnabled, glow, onShuffle)
        DeckSquareButton(R.drawable.play_skip_back, enabled = canSkipPrevious, size = 52, onClick = onPrevious)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 80.dp, height = 64.dp)
                .clip(RoundedCornerShape(playCorner))
                .background(glow)
                .clickable(onClick = onPlayPause),
        ) {
            if (isBuffering) {
                CircularProgressIndicator(color = DeckInk, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
            } else {
                Icon(
                    painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                    contentDescription = null,
                    tint = DeckInk,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        DeckSquareButton(R.drawable.play_skip_forward, enabled = canSkipNext, size = 52, onClick = onNext)
        DeckToggle(repeatIconRes, repeatEnabled, glow, onRepeat)
    }
}

@Composable
private fun DeckSquareButton(
    iconRes: Int,
    tint: Color = Color.White,
    enabled: Boolean = true,
    size: Int = 44,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape((size * 0.32f).dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(shape)
            .background(DeckPanel)
            .border(1.dp, DeckLine, shape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.45f).dp))
    }
}

@Composable
private fun DeckToggle(iconRes: Int, active: Boolean, glow: Color, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(top = 10.dp),
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            tint = if (active) glow else Color.White.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .size(width = 12.dp, height = 3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (active) glow else Color.Transparent)
        )
    }
}

@Composable
private fun RowScope.DeckUtility(iconRes: Int, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Icon(painterResource(iconRes), contentDescription = label, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, maxLines = 1)
    }
}
