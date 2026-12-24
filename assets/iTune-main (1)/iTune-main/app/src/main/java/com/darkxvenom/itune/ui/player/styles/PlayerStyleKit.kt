package com.darkxvenom.itune.ui.player.styles

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.lyrics.LyricsTranslationHelper
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.artist.theme.rememberArtworkPalette
import com.darkxvenom.itune.ui.player.AirBeatsLyricsEntry
import com.darkxvenom.itune.ui.player.AirBeatsWordTimestamp
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.synthesizeWordTimestamps
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

val LocalStyleInteractive = compositionLocalOf<() -> Boolean> { { true } }

internal suspend fun PointerInputScope.whileStyleInteractive(
    interactive: () -> Boolean,
    detect: suspend PointerInputScope.() -> Unit,
) = coroutineScope {
    var listening: Job? = null
    snapshotFlow { interactive() }.collect { on ->
        listening?.cancelAndJoin()
        listening = if (on) {
            launch(start = CoroutineStart.UNDISPATCHED) { this@whileStyleInteractive.detect() }
        } else {
            null
        }
    }
}

@Immutable
data class StyleTones(
    val played: Color,
    val remaining: Color,
    val ink: Color,
    val inkSoft: Color,
    val chip: Color,
)

@Composable
fun rememberStyleTones(artworkUrl: String?, dynamicColoring: Boolean = true): StyleTones {
    val palette = rememberArtworkPalette(
        imageUrl = artworkUrl,
        dark = true,
        fallbackAccent = Color(0xFF4B6688),
    )
    val seed = if (dynamicColoring) palette.accent else Color(0xFF425266)
    return remember(seed) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seed.toArgb(), hsl)
        val saturation = (hsl[1] * 0.42f).coerceIn(0.08f, 0.28f)
        fun tone(lightness: Float) = Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], saturation, lightness)))
        StyleTones(
            played = tone(0.45f),
            remaining = tone(0.28f),
            ink = Color(0xFFF1ECEC),
            inkSoft = Color(0xFFF1ECEC).copy(alpha = 0.62f),
            chip = Color.White.copy(alpha = 0.22f),
        )
    }
}

fun Modifier.shadedTone(color: Color, light: Offset = Offset(0.15f, 0.05f)): Modifier = drawBehind {
    drawRect(color)
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(size.width * light.x, size.height * light.y),
            radius = size.maxDimension * 0.9f,
        ),
    )
    drawRect(
        Brush.verticalGradient(
            0.55f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.16f),
        ),
    )
}

@Stable
class LivePosition(private val read: () -> Long, private val tick: () -> Long) {
    private var readAt = Long.MIN_VALUE
    private var cached = 0L

    fun positionMs(): Long {
        val now = tick()
        if (now != readAt) {
            readAt = now
            cached = read()
        }
        return cached
    }

    fun shifted(shiftMs: () -> Long): LivePosition =
        LivePosition(read = { (read() + shiftMs()).coerceAtLeast(0L) }, tick = tick)
}

@Composable
fun rememberLivePosition(animated: Boolean = true, active: Boolean = true): LivePosition {
    val tick = remember { mutableLongStateOf(0L) }
    val playing = MusicPlayerState.isPlaying
    val rawPos = MusicPlayerState.positionMs

    LaunchedEffect(playing, animated, active, rawPos) {
        tick.longValue++
        if (!active || !animated || !playing) return@LaunchedEffect
        while (true) {
            withFrameMillis { tick.longValue = it }
        }
    }

    return remember {
        LivePosition(
            read = {
                val playerPos = MusicPlayerState.enginePlayer()?.currentPosition
                (playerPos ?: MusicPlayerState.positionMs).coerceAtLeast(0L)
            },
            tick = { tick.longValue },
        )
    }
}

@Composable
fun rememberLyricsPosition(base: LivePosition): LivePosition =
    remember(base) { base.shifted { MusicPlayerState.lyricsOffsetMs } }

@Composable
fun rememberDurationMs(): Long {
    val track = MusicPlayerState.currentTrack
    val raw = MusicPlayerState.durationMs
    val trackSec = track?.durationSec ?: 0L
    return (if (raw > 0L) raw else trackSec * 1000L).coerceAtLeast(1L)
}

@Composable
fun rememberPlayedSeconds(position: LivePosition): Long {
    val seconds by remember(position) { derivedStateOf { position.positionMs() / 1_000L } }
    return seconds
}

fun makeStyleTimeString(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

fun buildStyleLyricsEntries(translatedLines: List<String>? = null): List<AirBeatsLyricsEntry> {
    val raw = MusicPlayerState.lyrics
    if (raw.isEmpty()) return emptyList()
    val aligned = LyricsTranslationHelper.alignTranslationsToLines(raw, translatedLines)
    return raw.mapIndexed { index, line ->
        val nextTime = if (index < raw.lastIndex) raw[index + 1].timeMs else line.timeMs + 5000L
        val span = (nextTime - line.timeMs).coerceAtLeast(600L)
        val cleanText = line.text
            .replace("&#39;", "'")
            .replace("&#039;", "'")
            .replace("&#x27;", "'")
            .replace("&apos;", "'")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
        val words = if (line.words.isNotEmpty()) {
            line.words.map { w ->
                val cleanWord = w.text
                    .replace("&#39;", "'")
                    .replace("&amp;", "&")
                    .replace("&quot;", "\"")
                AirBeatsWordTimestamp(
                    text = if (cleanWord.endsWith(" ")) cleanWord else "$cleanWord ",
                    startTime = w.startMs / 1000.0,
                    endTime = w.endMs / 1000.0,
                )
            }
        } else {
            synthesizeWordTimestamps(cleanText, line.timeMs, span)
        }
        AirBeatsLyricsEntry(
            time = line.timeMs,
            text = cleanText,
            words = words,
            translatedText = aligned[index],
        )
    }
}

@Composable
fun rememberStyleLyricsEntries(): List<AirBeatsLyricsEntry> {
    val context = LocalContext.current
    val trackId = MusicPlayerState.currentTrack?.id.orEmpty()
    val rawLyrics = MusicPlayerState.lyrics
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val translationMap by LyricsTranslationHelper.currentSongTranslations.collectAsStateWithLifecycle()

    LaunchedEffect(trackId, settingsState.lyricsTranslateLanguage) {
        if (trackId.isNotBlank() && !translationMap.containsKey(trackId)) {
            LyricsTranslationHelper.getTranslationsForSong(
                context,
                trackId,
                settingsState.lyricsTranslateLanguage,
            )
        }
    }

    val songTranslation = translationMap[trackId]
    return remember(rawLyrics, trackId, songTranslation) {
        buildStyleLyricsEntries(songTranslation)
    }
}

fun findActiveStyleLyricIndex(entries: List<AirBeatsLyricsEntry>, positionMs: Long): Int {
    if (entries.isEmpty()) return -1
    var best = -1
    for (i in entries.indices) {
        if (entries[i].time <= positionMs) best = i else break
    }
    return best
}

private const val ChevronMenuDim = 0.72f
private val PillFill = Color.White.copy(alpha = 0.08f)
private val ActiveFill = Color.White.copy(alpha = 0.32f)

@Immutable
class StyleActions(
    val onOtherMenu: () -> Unit,
    val onCustomize: () -> Unit,
    val onLyrics: (() -> Unit)? = null,
    val onQueue: (() -> Unit)? = null,
    val onCollapse: (() -> Unit)? = null,
    val onSwitchStyle: (() -> Unit)? = null,
)

@Immutable
class StyleMenuExtra(
    val label: String,
    val icon: ImageVector? = null,
    @DrawableRes val iconRes: Int = 0,
    val active: Boolean = false,
    val keepsOpen: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun StyleCircle(
    icon: ImageVector? = null,
    tones: StyleTones,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int = 0,
    size: Dp = 32.dp,
    enabled: Boolean = true,
    pill: Boolean = false,
    active: Boolean = false,
    shape: Shape = CircleShape,
    ring: BorderStroke? = null,
) {
    val press = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val interactive = LocalStyleInteractive.current
    val fill = when {
        pill && active -> ActiveFill
        pill -> PillFill
        active -> Color.White.copy(alpha = 0.34f)
        else -> tones.chip
    }
    val tint = if (pill) Color.White else tones.ink

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = press.value
                scaleY = press.value
                alpha = if (enabled) 1f else 0.4f
            }
            .clip(shape)
            .background(fill)
            .then(if (ring != null) Modifier.border(ring, shape) else Modifier)
            .clickable(enabled = enabled && interactive()) {
                scope.launch {
                    press.snapTo(0.86f)
                    press.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 600f))
                }
                onClick()
            },
    ) {
        if (iconRes != 0) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size * 0.56f),
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size * 0.56f),
            )
        }
    }
}

@Composable
fun TransportCircles(
    tones: StyleTones,
    size: Dp = 32.dp,
    vertical: Boolean = false,
    spacing: Dp = 10.dp,
) {
    val playing = MusicPlayerState.isPlaying
    val queue = MusicPlayerState.queue
    val content: @Composable () -> Unit = {
        StyleCircle(
            iconRes = R.drawable.skip_previous,
            tones = tones,
            size = size,
            enabled = queue.isNotEmpty(),
            onClick = { MusicPlayerState.skipPrevious() },
        )
        StyleCircle(
            iconRes = if (playing) R.drawable.pause else R.drawable.play,
            tones = tones,
            size = size,
            onClick = { MusicPlayerState.togglePlayPause() },
        )
        StyleCircle(
            iconRes = R.drawable.skip_next,
            tones = tones,
            size = size,
            enabled = queue.size > 1 || MusicPlayerState.queueIndex < queue.lastIndex,
            onClick = { MusicPlayerState.skipNext() },
        )
    }
    if (vertical) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) { content() }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) { content() }
    }
}

private class StyleMenuRow(
    val label: String,
    val icon: ImageVector? = null,
    @DrawableRes val iconRes: Int = 0,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun BoxScope.StyleMenu(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    tones: StyleTones,
    actions: StyleActions,
    atBottom: Boolean,
    end: Dp,
    edge: Dp,
    buttonSize: Dp = 32.dp,
    showButton: Boolean = true,
    pill: Boolean = false,
    extras: List<StyleMenuExtra> = emptyList(),
    queue: Boolean = true,
    atStart: Boolean = false,
) {
    val corner = when {
        atStart && atBottom -> Alignment.BottomStart
        atStart -> Alignment.TopStart
        atBottom -> Alignment.BottomEnd
        else -> Alignment.TopEnd
    }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(open) {
        reveal.animateTo(if (open) 1f else 0f, spring(dampingRatio = 0.72f, stiffness = 420f))
    }
    val menuVisible by remember(reveal) { derivedStateOf { reveal.value > 0.001f } }

    if (menuVisible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black.copy(alpha = ChevronMenuDim * reveal.value.coerceIn(0f, 1f))) }
                .pointerInput(Unit) { detectTapGestures { onOpenChange(false) } },
        )

        val shuffleEnabled = MusicPlayerState.shuffleEnabled
        val repeatMode = MusicPlayerState.repeatMode
        val shuffleIconRes = if (shuffleEnabled) R.drawable.shuffle_on else R.drawable.shuffle
        val repeatIconRes = when (repeatMode) {
            Player.REPEAT_MODE_ONE -> R.drawable.repeat_one_on
            Player.REPEAT_MODE_ALL -> R.drawable.repeat_on
            else -> R.drawable.repeat
        }
        val repeatLabel = if (repeatMode == Player.REPEAT_MODE_ONE) "Repeat One" else "Repeat"

        val rows = buildList {
            actions.onLyrics?.let { openLyrics ->
                add(StyleMenuRow("Lyrics", iconRes = R.drawable.lyrics) { onOpenChange(false); openLyrics() })
            }
            if (queue) {
                actions.onQueue?.let { openQueue ->
                    add(StyleMenuRow("Queue", iconRes = R.drawable.queue_music) { onOpenChange(false); openQueue() })
                }
            }
            add(StyleMenuRow("Shuffle", iconRes = shuffleIconRes, active = shuffleEnabled) { MusicPlayerState.toggleShuffle() })
            add(StyleMenuRow(repeatLabel, iconRes = repeatIconRes, active = repeatMode != Player.REPEAT_MODE_OFF) { MusicPlayerState.toggleRepeat() })
            extras.forEach { extra ->
                add(StyleMenuRow(extra.label, icon = extra.icon, iconRes = extra.iconRes, active = extra.active) {
                    if (!extra.keepsOpen) onOpenChange(false)
                    extra.onClick()
                })
            }
            actions.onSwitchStyle?.let { switchStyle ->
                add(StyleMenuRow("Switch style", icon = Icons.Rounded.Tune) { onOpenChange(false); switchStyle() })
            }
            add(StyleMenuRow("Customize", icon = Icons.Rounded.Tune) { onOpenChange(false); actions.onCustomize() })
            add(StyleMenuRow("More options", iconRes = R.drawable.more_horiz) { onOpenChange(false); actions.onOtherMenu() })
            actions.onCollapse?.let { collapse ->
                add(StyleMenuRow("Minimize", icon = Icons.Rounded.ExpandMore) { onOpenChange(false); collapse() })
            }
        }

        val itemGap = 10.dp
        val roomForRows = LocalConfiguration.current.screenHeightDp.dp - edge - buttonSize - itemGap
        Column(
            modifier = Modifier
                .align(corner)
                .padding(
                    start = if (atStart) (end - 3.dp).coerceAtLeast(0.dp) else 0.dp,
                    end = if (atStart) 0.dp else (end - 3.dp).coerceAtLeast(0.dp),
                    top = if (atBottom) 0.dp else edge + buttonSize + itemGap,
                    bottom = if (atBottom) edge + buttonSize + itemGap else 0.dp,
                )
                .then(
                    if ((buttonSize + 6.dp + itemGap) * rows.size > roomForRows) {
                        Modifier.verticalScroll(rememberScrollState(), reverseScrolling = atBottom)
                    } else {
                        Modifier
                    }
                ),
            horizontalAlignment = if (atStart) Alignment.Start else Alignment.End,
            verticalArrangement = Arrangement.spacedBy(itemGap),
        ) {
            rows.forEachIndexed { index, item ->
                val order = if (atBottom) rows.size - 1 - index else index
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.graphicsLayer {
                        val delay = (order * 0.08f).coerceAtMost(0.6f)
                        val p = ((reveal.value - delay) / (1f - delay)).coerceIn(0f, 1.2f)
                        alpha = p.coerceIn(0f, 1f)
                        val away = if (atBottom) 1f else -1f
                        translationY = (1f - p) * 26.dp.toPx() * away
                        val s = 0.72f + 0.28f * p
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(if (atStart) 0f else 1f, 0.5f)
                    },
                ) {
                    val label = @Composable {
                        Text(
                            text = item.label,
                            style = TextStyle(
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = if (pill) Color.White else tones.ink,
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    if (!atStart) label()
                    StyleCircle(
                        icon = item.icon,
                        iconRes = item.iconRes,
                        tones = tones,
                        size = buttonSize + 6.dp,
                        onClick = item.onClick,
                        pill = pill,
                        active = item.active,
                    )
                    if (atStart) label()
                }
            }
        }
    }

    if (showButton) {
        val turn = remember { Animatable(if (open) 1f else 0f) }
        LaunchedEffect(open) {
            turn.animateTo(if (open) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 380f))
        }
        Box(
            modifier = Modifier
                .align(corner)
                .padding(
                    start = if (atStart) end else 0.dp,
                    end = if (atStart) 0.dp else end,
                    top = if (atBottom) 0.dp else edge,
                    bottom = if (atBottom) edge else 0.dp,
                ),
        ) {
            StyleCircle(
                icon = if (atBottom) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                tones = tones,
                size = buttonSize,
                pill = pill,
                onClick = { onOpenChange(!open) },
                modifier = Modifier.graphicsLayer {
                    rotationZ = turn.value * 180f
                },
            )
        }
    }
}

@Stable
class StyleSplits {
    var upright by mutableStateOf<(() -> Float)?>(null)
    var sideways by mutableStateOf<(() -> Float)?>(null)
    operator fun get(landscape: Boolean): (() -> Float)? = if (landscape) sideways else upright
    operator fun set(landscape: Boolean, value: (() -> Float)?) {
        if (landscape) sideways = value else upright = value
    }
}

internal val LocalStyleSplits = compositionLocalOf<StyleSplits?> { null }

@Composable
internal fun ReportSplit(landscape: Boolean, boundary: () -> Float) {
    val splits = LocalStyleSplits.current ?: return
    val current by rememberUpdatedState(boundary)
    DisposableEffect(splits, landscape) {
        val read = { current() }
        splits[landscape] = read
        onDispose { if (splits[landscape] === read) splits[landscape] = null }
    }
}

internal fun DrawScope.drawSplit(
    played: Color,
    remaining: Color,
    vertical: Boolean,
    boundary: Float,
) {
    val clamped = boundary.coerceIn(0f, 1f)
    if (vertical) {
        val y = size.height * clamped
        drawRect(played, size = size.copy(height = y))
        drawRect(remaining, topLeft = Offset(0f, y), size = size.copy(height = (size.height - y).coerceAtLeast(0f)))
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.22f),
                0.28f to Color.Black.copy(alpha = 0.05f),
                1f to Color.Transparent,
                startY = y,
                endY = y + size.height * 0.14f,
            ),
            topLeft = Offset(0f, y),
            size = size.copy(height = size.height * 0.14f),
        )
        drawRect(Color.White.copy(alpha = 0.10f), topLeft = Offset(0f, y - 1f), size = size.copy(height = 1.5f))
    } else {
        val x = size.width * clamped
        drawRect(played, size = size.copy(width = x))
        drawRect(remaining, topLeft = Offset(x, 0f), size = size.copy(width = (size.width - x).coerceAtLeast(0f)))
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = 0.22f),
                0.28f to Color.Black.copy(alpha = 0.05f),
                1f to Color.Transparent,
                startX = x,
                endX = x + size.width * 0.14f,
            ),
            topLeft = Offset(x, 0f),
            size = size.copy(width = size.width * 0.14f),
        )
        drawRect(Color.White.copy(alpha = 0.10f), topLeft = Offset(x - 1f, 0f), size = size.copy(width = 1.5f))
    }
}

@Composable
fun StyleStage(
    tones: StyleTones,
    modifier: Modifier = Modifier,
    background: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.(landscape: Boolean) -> Unit,
) {
    val splits = remember { StyleSplits() }
    val played by animateColorAsState(tones.played, tween(700), label = "playedTone")
    val remaining by animateColorAsState(tones.remaining, tween(700), label = "remainingTone")
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (background != null) Modifier else Modifier.drawBehind {
                        val split = splits[landscape]
                        if (split == null) drawRect(played)
                        else drawSplit(played, remaining, vertical = !landscape, boundary = split())
                    },
                ),
        ) {
            if (background != null) {
                Box(modifier = Modifier.fillMaxSize(), content = background)
            }
            CompositionLocalProvider(LocalStyleSplits provides splits) {
                Box(modifier = Modifier.fillMaxSize()) { content(landscape) }
            }
        }
    }
}

fun Modifier.styleSongGestures(
    enabled: Boolean,
    interactive: () -> Boolean,
    onTogglePlayPause: () -> Unit = { MusicPlayerState.togglePlayPause() },
    onSkipNext: () -> Unit = { MusicPlayerState.skipNext() },
    onSkipPrevious: () -> Unit = { MusicPlayerState.skipPrevious() },
    onDragOffset: ((Float) -> Unit)? = null,
): Modifier {
    if (!enabled) return this
    return this
        .pointerInput(enabled, interactive) {
            whileStyleInteractive(interactive) {
                detectTapGestures(onDoubleTap = { onTogglePlayPause() })
            }
        }
        .pointerInput(enabled, interactive) {
            val tracker = VelocityTracker()
            val flingPx = 480.dp.toPx()
            var travelled = 0f
            whileStyleInteractive(interactive) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        travelled = 0f
                        tracker.resetTracking()
                    },
                    onDragEnd = {
                        val vx = tracker.calculateVelocity().x
                        val threshold = size.width * 0.24f
                        when {
                            travelled < -threshold || vx < -flingPx -> onSkipNext()
                            travelled > threshold || vx > flingPx -> onSkipPrevious()
                        }
                        travelled = 0f
                        onDragOffset?.invoke(0f)
                    },
                    onDragCancel = {
                        travelled = 0f
                        onDragOffset?.invoke(0f)
                    },
                    onHorizontalDrag = { change, amount ->
                        tracker.addPointerInputChange(change)
                        travelled += amount
                        onDragOffset?.invoke(travelled)
                    },
                )
            }
        }
}

@Composable
fun PressScaleIconButton(
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 720f),
        label = "pillIconScale",
    )
    val haptics = LocalHapticFeedback.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .clickable(interactionSource = interaction, indication = null, enabled = enabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint.copy(alpha = if (enabled) tint.alpha else 0.38f),
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer { scaleX = scale; scaleY = scale },
        )
    }
}

@Immutable
class Responsive(val shortSideDp: Float) {
    fun dp(fraction: Float, min: Dp, max: Dp): Dp = (shortSideDp * fraction).dp.coerceIn(min, max)
    fun sp(fraction: Float, min: Float, max: Float): TextUnit = (shortSideDp * fraction).coerceIn(min, max).sp
}

@Composable
fun rememberResponsive(): Responsive {
    val configuration = LocalConfiguration.current
    val short = minOf(configuration.screenWidthDp, configuration.screenHeightDp).toFloat()
    return remember(short) { Responsive(short) }
}

fun toneBetween(a: Color, b: Color, t: Float): Color = lerp(a, b, t.coerceIn(0f, 1f))
