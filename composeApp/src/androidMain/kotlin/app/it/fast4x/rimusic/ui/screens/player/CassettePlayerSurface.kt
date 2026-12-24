/*
 * Cassette player, laid out after Blazify's Cassette design (GPL-3.0): a retro tape deck
 * with a cream waveform card, chunky raised transport keys and a shell-brown bottom strip.
 * Playback, queue, lyrics and settings stay Cubic's own.
 */
package app.it.fast4x.rimusic.ui.screens.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.utils.formatAsDuration
import app.kreate.android.R
import app.kreate.android.me.knighthat.coil.ImageCacheFactory
import kotlin.math.abs
import kotlin.math.sin

private val DeckTop = Color(0xFF3A2F26)
private val DeckBottom = Color(0xFF14100C)
private val ShellEdge = Color(0xFF6B5B49)
private val LikeRed = Color(0xFFC62828)

private val CassettePadding = 20.dp

@Composable
internal fun CassettePlayerSurface(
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
    // The label stripe and play key take the artwork's colour; the shell stays retro brown.
    val accent = tones.glow
    val artworkPainter = if (track.artworkUrl.isNotBlank()) ImageCacheFactory.Painter(track.artworkUrl) else null
    val scrub = rememberScrubState()
    val liveProgress = progressOf(positionMs, durationMs)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    if (isCanvasVisible) {
                        listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.85f))
                    } else {
                        listOf(DeckTop, DeckBottom)
                    }
                )
            )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Vertical + WindowInsetsSides.Horizontal))
                .padding(vertical = 8.dp),
        ) {
            CassetteHeader(
                source = track.album.ifBlank { track.artist },
                onDismiss = onDismiss,
                onMore = onMore,
            )

            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = CassettePadding),
            ) {
                val tapeWidth = minOf(maxWidth, maxHeight * 1.5f)
                if (playbackErrorMessage != null) {
                    PlayerSurfacePlaybackError(
                        message = playbackErrorMessage,
                        actionLabel = errorActionLabel,
                        onAction = onErrorAction,
                        foreground = CassetteCream,
                        accent = accent,
                        modifier = Modifier.width(tapeWidth),
                    )
                } else {
                    CassetteTape(
                        isPlaying = isPlaying,
                        progress = scrub.displayed(liveProgress),
                        accent = accent,
                        artworkPainter = artworkPainter,
                        crossfadeEnabled = crossfadeEnabled,
                        modifier = Modifier
                            .width(tapeWidth)
                            .clickable(onClick = onPlayPause),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            CassetteTitleRow(
                title = track.title,
                artist = track.artist,
                isLiked = isLiked,
                onLike = onLike,
                onAppearance = onAppearance,
            )

            Spacer(Modifier.height(16.dp))

            RetroWaveformCard(
                positionMs = positionMs,
                durationMs = durationMs,
                accent = accent,
                scrub = scrub,
                onSeek = onSeek,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CassettePadding),
            )

            Spacer(Modifier.height(24.dp))

            RetroTransportRow(
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                canSkipPrevious = canSkipPrevious,
                canSkipNext = canSkipNext,
                shuffleEnabled = shuffleEnabled,
                repeatIconRes = repeatIconRes,
                repeatEnabled = repeatEnabled,
                accent = accent,
                onShuffle = onShuffle,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onRepeat = onRepeat,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CassettePadding),
            )

            Spacer(Modifier.height(24.dp))

            RetroBottomRow(
                accent = accent,
                onQueue = onQueue,
                onSleepTimer = onSleepTimer,
                onLyrics = onLyrics,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CassettePadding),
            )

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CassetteHeader(
    source: String,
    onDismiss: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CassettePadding),
    ) {
        RetroIconKey(iconRes = R.drawable.chevron_down, onClick = onDismiss)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.player_deck_now_playing).uppercase(),
                color = CassetteCream.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                maxLines = 1,
            )
            if (source.isNotBlank()) {
                Text(
                    text = source,
                    color = CassetteCream,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
            }
        }
        RetroIconKey(iconRes = R.drawable.ellipsis_horizontal, onClick = onMore)
    }
}

@Composable
private fun CassetteTitleRow(
    title: String,
    artist: String,
    isLiked: Boolean,
    onLike: () -> Unit,
    onAppearance: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CassettePadding),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(
                text = title,
                color = CassetteCream,
                fontSize = 22.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                text = artist,
                color = CassetteCream.copy(alpha = 0.68f),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RetroIconKey(
            iconRes = if (isLiked) R.drawable.heart else R.drawable.heart_outline,
            tint = if (isLiked) LikeRed else CassetteInk,
            onClick = onLike,
        )
        Spacer(Modifier.width(8.dp))
        RetroIconKey(iconRes = R.drawable.color_palette, onClick = onAppearance)
    }
}

/** Cream card: elapsed and total times over a row of seekable EQ bars. */
@Composable
private fun RetroWaveformCard(
    positionMs: Long,
    durationMs: Long,
    accent: Color,
    scrub: ScrubState,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val duration = validDuration(durationMs)
    val fraction = scrub.displayed(progressOf(positionMs, durationMs))
    val shownPosition = if (scrub.active) (fraction * duration).toLong() else positionMs
    Column(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(CassetteCream)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = formatAsDuration(shownPosition),
                color = CassetteInk,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (duration > 0L) formatAsDuration(duration) else "--:--",
                color = CassetteInk,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .scrubToSeek(scrub, durationMs, onSeek),
        ) {
            val bars = 36
            val gap = size.width / bars
            val barWidth = gap * 0.55f
            for (i in 0 until bars) {
                val wave = abs(sin(i * 1.7) * 0.5 + sin(i * 0.53 + 1.3) * 0.5).toFloat()
                val barHeight = size.height * (0.30f + 0.65f * wave).coerceIn(0.15f, 1f)
                drawRoundRect(
                    color = if ((i + 0.5f) / bars <= fraction) accent else CassetteInk.copy(alpha = 0.25f),
                    topLeft = Offset(gap * i + (gap - barWidth) / 2f, (size.height - barHeight) / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
    }
}

/** Small raised cream key holding one icon. */
@Composable
private fun RetroIconKey(
    iconRes: Int,
    tint: Color = CassetteInk,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 44.dp, height = 40.dp)
            .shadow(6.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(CassetteCream)
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Raised 3D transport key. */
@Composable
private fun RetroKey(
    width: Dp,
    height: Dp,
    background: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val pressDepth by animateFloatAsState(if (enabled) 1f else 0.45f, label = "retro_key_alpha")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = width, height = height)
            .alpha(pressDepth)
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) { content() }
}

@Composable
private fun RetroToggle(
    iconRes: Int,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(top = 9.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (active) accent else CassetteCream.copy(alpha = 0.8f),
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (active) accent else Color.Transparent)
        )
    }
}

@Composable
private fun RetroTransportRow(
    isPlaying: Boolean,
    isBuffering: Boolean,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    shuffleEnabled: Boolean,
    repeatIconRes: Int,
    repeatEnabled: Boolean,
    accent: Color,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        RetroToggle(R.drawable.shuffle, shuffleEnabled, accent, onShuffle)
        RetroKey(width = 62.dp, height = 50.dp, background = CassetteCream, enabled = canSkipPrevious, onClick = onPrevious) {
            Icon(painterResource(R.drawable.play_skip_back), null, tint = CassetteInk, modifier = Modifier.size(24.dp))
        }
        RetroKey(width = 80.dp, height = 58.dp, background = accent, onClick = onPlayPause) {
            if (isBuffering) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
            } else {
                Icon(
                    painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        RetroKey(width = 62.dp, height = 50.dp, background = CassetteCream, enabled = canSkipNext, onClick = onNext) {
            Icon(painterResource(R.drawable.play_skip_forward), null, tint = CassetteInk, modifier = Modifier.size(24.dp))
        }
        RetroToggle(repeatIconRes, repeatEnabled, accent, onRepeat)
    }
}

/** Shell-brown strip: queue, sleep timer and lyrics, like the deck's own buttons. */
@Composable
private fun RetroBottomRow(
    accent: Color,
    onQueue: () -> Unit,
    onSleepTimer: () -> Unit,
    onLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(CassetteShellTop, CassetteShellBottom)))
            .border(1.dp, ShellEdge, RoundedCornerShape(18.dp)),
    ) {
        RetroStripButton(R.drawable.playlist, stringResource(R.string.player_deck_queue), onQueue)
        RetroStripButton(R.drawable.sleep, stringResource(R.string.player_deck_sleep), onSleepTimer)
        RetroStripButton(R.drawable.song_lyrics, stringResource(R.string.player_deck_lyrics), onLyrics, tint = accent)
    }
}

@Composable
private fun RowScope.RetroStripButton(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    tint: Color = CassetteCream,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .weight(1f)
            .height(60.dp)
            .clickable(onClick = onClick),
    ) {
        Icon(painterResource(iconRes), contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = CassetteCream.copy(alpha = 0.82f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
