package app.it.fast4x.rimusic.ui.screens.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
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
import app.it.fast4x.rimusic.service.modern.CrossfadeState
import app.it.fast4x.rimusic.utils.formatAsDuration
import app.kreate.android.R
import app.kreate.android.me.knighthat.coil.ImageCacheFactory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Kept for callers; the Liquid surface has a single layout. */
internal enum class PlayerLayoutStyle {
    Arc,
    Ring,
}

private val GlassFill = Color.White.copy(alpha = 0.09f)
private val GlassEdge = Color.White.copy(alpha = 0.16f)
private val LiquidPadding = 22.dp

@Composable
internal fun LiquidPlayerSurface(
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
    crossfadeState: CrossfadeState,
    layoutStyle: PlayerLayoutStyle = PlayerLayoutStyle.Arc,
    playbackErrorMessage: String? = null,
    errorActionLabel: String? = null,
    onErrorAction: (() -> Unit)? = null,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onQueue: () -> Unit,
    onMore: () -> Unit,
    onDismiss: () -> Unit,
    onAppearance: () -> Unit,
    onSleepTimer: () -> Unit,
    onLyrics: () -> Unit,
    onLike: () -> Unit,
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = mediaItem.toSurfaceTrack()
    val tones = rememberArtworkTones(track.artworkUrl, colorPalette().accent)
    val artworkPainter = if (track.artworkUrl.isNotBlank()) ImageCacheFactory.Painter(track.artworkUrl) else null
    val scrub = rememberScrubState()

    Box(modifier = modifier.fillMaxSize().background(tones.deep)) {
        if (!isCanvasVisible) {
            LiquidBackdrop(artworkPainter = artworkPainter, tones = tones, isPlaying = isPlaying)
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Vertical + WindowInsetsSides.Horizontal))
                .padding(vertical = 8.dp),
        ) {
            LiquidHeader(source = track.album.ifBlank { track.artist }, onDismiss = onDismiss, onMore = onMore)

            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = LiquidPadding, vertical = 12.dp),
            ) {
                val side = minOf(maxWidth, maxHeight)
                if (playbackErrorMessage != null) {
                    PlayerSurfacePlaybackError(
                        message = playbackErrorMessage,
                        actionLabel = errorActionLabel,
                        onAction = onErrorAction,
                        foreground = Color.White,
                        accent = tones.glow,
                        modifier = Modifier.width(side),
                    )
                } else if (!isCanvasVisible) {
                    LiquidArtwork(
                        artworkPainter = artworkPainter,
                        isPlaying = isPlaying,
                        glow = tones.glow,
                        showCrossfade = crossfadeEnabled && crossfadeState.isActive,
                        onClick = onPlayPause,
                        modifier = Modifier.size(side),
                    )
                }
            }

            GlassPanel(modifier = Modifier.padding(horizontal = LiquidPadding)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = track.title,
                            color = Color.White,
                            fontSize = 21.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(),
                        )
                        Text(
                            text = track.artist,
                            color = Color.White.copy(alpha = 0.66f),
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    GlassIconButton(
                        iconRes = if (isLiked) R.drawable.heart else R.drawable.heart_outline,
                        tint = if (isLiked) tones.glow else Color.White,
                        onClick = onLike,
                    )
                }

                Spacer(Modifier.height(14.dp))

                LiquidWaveSeekBar(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                    glow = tones.glow,
                    scrub = scrub,
                    onSeek = onSeek,
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LiquidToggle(R.drawable.shuffle, shuffleEnabled, tones.glow, onShuffle)
                    GlassIconButton(R.drawable.play_skip_back, enabled = canSkipPrevious, size = 52, onClick = onPrevious)
                    LiquidPlayButton(isPlaying = isPlaying, isBuffering = isBuffering, glow = tones.glow, onClick = onPlayPause)
                    GlassIconButton(R.drawable.play_skip_forward, enabled = canSkipNext, size = 52, onClick = onNext)
                    LiquidToggle(repeatIconRes, repeatEnabled, tones.glow, onRepeat)
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .padding(horizontal = LiquidPadding)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(GlassFill)
                    .border(1.dp, GlassEdge, RoundedCornerShape(50)),
            ) {
                LiquidPillButton(R.drawable.song_lyrics, stringResource(R.string.player_deck_lyrics), onLyrics)
                LiquidPillButton(R.drawable.playlist, stringResource(R.string.player_deck_queue), onQueue)
                LiquidPillButton(R.drawable.sleep, stringResource(R.string.player_deck_sleep), onSleepTimer)
                LiquidPillButton(R.drawable.color_palette, stringResource(R.string.player_deck_theme), onAppearance)
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Blurred artwork with slowly drifting colour blobs and a dark scrim for legibility. */
@Composable
private fun LiquidBackdrop(
    artworkPainter: androidx.compose.ui.graphics.painter.Painter?,
    tones: ArtworkTones,
    isPlaying: Boolean,
) {
    val transition = rememberInfiniteTransition(label = "liquid_backdrop")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing)),
        label = "liquid_phase",
    )
    val drift = if (isPlaying) phase else 0f

    Box(Modifier.fillMaxSize()) {
        artworkPainter?.let {
            Image(
                painter = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.35f)
                    .blur(70.dp)
                    .alpha(0.55f),
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val blobs = listOf(
                Triple(tones.glow, Offset(0.22f, 0.25f), 0.55f),
                Triple(tones.muted, Offset(0.82f, 0.45f), 0.65f),
                Triple(tones.glow.copy(alpha = 0.7f), Offset(0.4f, 0.85f), 0.6f),
            )
            blobs.forEachIndexed { index, (color, anchor, radius) ->
                val angle = drift + index * 2.1f
                val center = Offset(
                    size.width * (anchor.x + 0.08f * cos(angle)),
                    size.height * (anchor.y + 0.05f * sin(angle * 1.3f)),
                )
                val r = size.width * radius
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(color.copy(alpha = color.alpha * 0.45f), Color.Transparent),
                        center = center,
                        radius = r,
                    ),
                    radius = r,
                    center = center,
                )
            }
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.7f))
                )
            )
        }
    }
}

@Composable
private fun LiquidHeader(source: String, onDismiss: () -> Unit, onMore: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LiquidPadding),
    ) {
        GlassIconButton(R.drawable.chevron_down, onClick = onDismiss)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.player_deck_playing_from).uppercase(),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                maxLines = 1,
            )
            if (source.isNotBlank()) {
                Text(
                    text = source,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
            }
        }
        GlassIconButton(R.drawable.ellipsis_horizontal, onClick = onMore)
    }
}

/** Artwork that breathes gently while playing and settles back when paused. */
@Composable
private fun LiquidArtwork(
    artworkPainter: androidx.compose.ui.graphics.painter.Painter?,
    isPlaying: Boolean,
    glow: Color,
    showCrossfade: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "liquid_artwork")
    val breath by transition.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.015f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "liquid_breath",
    )
    val settled by animateFloatAsState(if (isPlaying) 1f else 0.9f, label = "liquid_settle")
    val shape = RoundedCornerShape(36.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(settled * if (isPlaying) breath else 1f)
            .aspectRatio(1f)
            .shadow(32.dp, shape, ambientColor = glow, spotColor = glow)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, GlassEdge, shape)
            .clickable(onClick = onClick),
    ) {
        if (artworkPainter != null) {
            Image(
                painter = artworkPainter,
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
        // Glass sheen across the top-left corner.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(900f, 900f),
                    )
                )
        )
        if (showCrossfade) {
            Text(
                text = stringResource(R.string.crossfade_active_badge),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun GlassPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(GlassFill)
            .border(1.dp, GlassEdge, RoundedCornerShape(30.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) { content() }
}

/** Played part is a moving liquid wave; the rest is a flat glass line. */
@Composable
private fun LiquidWaveSeekBar(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    glow: Color,
    scrub: ScrubState,
    onSeek: (Long) -> Unit,
) {
    val duration = validDuration(durationMs)
    val fraction = scrub.displayed(progressOf(positionMs, durationMs))
    val shownPosition = if (scrub.active) (fraction * duration).toLong() else positionMs
    val transition = rememberInfiniteTransition(label = "liquid_wave")
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
        label = "liquid_wave_phase",
    )
    val amplitudeScale by animateFloatAsState(if (isPlaying) 1f else 0f, label = "liquid_wave_amp")

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .scrubToSeek(scrub, durationMs, onSeek),
    ) {
        val midY = size.height / 2f
        val playedX = size.width * fraction
        val stroke = 4.dp.toPx()
        drawLine(
            color = Color.White.copy(alpha = 0.22f),
            start = Offset(playedX, midY),
            end = Offset(size.width, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        val amplitude = 4.dp.toPx() * amplitudeScale
        val wavelength = 26.dp.toPx()
        val path = Path().apply {
            moveTo(0f, midY)
            var x = 0f
            while (x <= playedX) {
                lineTo(x, midY + amplitude * sin(x / wavelength * 2f * PI.toFloat() - wavePhase))
                x += 2f
            }
        }
        clipRect(right = playedX + stroke) {
            drawPath(path, glow, style = Stroke(width = stroke, cap = StrokeCap.Round))
        }
        val thumbRadius = if (scrub.active) 9.dp.toPx() else 7.dp.toPx()
        drawCircle(glow.copy(alpha = 0.35f), radius = thumbRadius * 1.8f, center = Offset(playedX, midY))
        drawCircle(Color.White, radius = thumbRadius, center = Offset(playedX, midY))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            formatAsDuration(shownPosition),
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            if (duration > 0L) "-" + formatAsDuration((duration - shownPosition).coerceAtLeast(0L)) else "--:--",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun GlassIconButton(
    iconRes: Int,
    tint: Color = Color.White,
    enabled: Boolean = true,
    size: Int = 42,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .background(GlassFill)
            .border(1.dp, GlassEdge, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.46f).dp))
    }
}

@Composable
private fun LiquidToggle(iconRes: Int, active: Boolean, glow: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (active) glow.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick),
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            tint = if (active) glow else Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LiquidPlayButton(isPlaying: Boolean, isBuffering: Boolean, glow: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(72.dp)
            .shadow(18.dp, CircleShape, ambientColor = glow, spotColor = glow)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(glow, glow.copy(alpha = 0.75f))))
            .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            .clickable(onClick = onClick),
    ) {
        if (isBuffering) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
        } else {
            Icon(
                painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

@Composable
private fun RowScope.LiquidPillButton(iconRes: Int, label: String, onClick: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clickable(onClick = onClick),
    ) {
        Icon(painterResource(iconRes), contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1)
    }
}
