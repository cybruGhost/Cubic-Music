package app.it.fast4x.rimusic.ui.screens.player

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImage
import app.kreate.android.R
import com.valentinilk.shimmer.shimmer
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.models.bodies.NextBody
import it.fast4x.innertube.requests.lyrics
import it.fast4x.kugou.KuGou
import it.fast4x.lrclib.LrcLib
import it.fast4x.lrclib.models.Track
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.LocalPlayerServiceBinder
import app.it.fast4x.rimusic.cleanPrefix
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.ColorPaletteMode
import app.it.fast4x.rimusic.enums.ColorPaletteName
import app.it.fast4x.rimusic.enums.Languages
import app.it.fast4x.rimusic.enums.LyricsAlignment
import app.it.fast4x.rimusic.enums.LyricsBackground
import app.it.fast4x.rimusic.enums.LyricsColor
import app.it.fast4x.rimusic.enums.LyricsFontSize
import app.it.fast4x.rimusic.enums.LyricsHighlight
import app.it.fast4x.rimusic.enums.LyricsOutline
import app.it.fast4x.rimusic.enums.PlayerBackgroundColors
import app.it.fast4x.rimusic.enums.Romanization
import app.it.fast4x.rimusic.models.Lyrics
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.thumbnailShape
import app.it.fast4x.rimusic.typography
import app.it.fast4x.rimusic.ui.components.LocalMenuState
import app.it.fast4x.rimusic.ui.components.themed.DefaultDialog
import app.it.fast4x.rimusic.ui.components.themed.IconButton
import app.it.fast4x.rimusic.ui.components.themed.InputTextDialog
import app.it.fast4x.rimusic.ui.components.themed.LyricsSizeDialog
import app.it.fast4x.rimusic.ui.components.themed.Menu
import app.it.fast4x.rimusic.ui.components.themed.MenuEntry
import app.it.fast4x.rimusic.ui.components.themed.TextPlaceholder
import app.it.fast4x.rimusic.ui.components.themed.TitleSection
import app.it.fast4x.rimusic.ui.styling.DefaultDarkColorPalette
import app.it.fast4x.rimusic.ui.styling.Dimensions
import app.it.fast4x.rimusic.ui.styling.PureBlackColorPalette
import app.it.fast4x.rimusic.ui.styling.onOverlayShimmer
import app.it.fast4x.rimusic.utils.SynchronizedLyrics
import app.it.fast4x.rimusic.utils.BetterLyricsProvider
import app.it.fast4x.rimusic.utils.center
import app.it.fast4x.rimusic.utils.color
import app.it.fast4x.rimusic.utils.buildLyricsShareLink
import app.it.fast4x.rimusic.utils.buildLyricsShareLines
import app.it.fast4x.rimusic.utils.buildLyricsShareSlice
import app.it.fast4x.rimusic.utils.colorPaletteModeKey
import app.it.fast4x.rimusic.utils.colorPaletteNameKey
import app.it.fast4x.rimusic.utils.conditional
import app.it.fast4x.rimusic.utils.defaultLyricsSourceKey
import app.it.fast4x.rimusic.utils.effectRotationKey
import app.it.fast4x.rimusic.utils.expandedplayerKey
import app.it.fast4x.rimusic.utils.fetchSimpMusicLyrics
import app.cubic.android.core.network.NetworkClientFactory
import app.it.fast4x.rimusic.utils.isShowingSynchronizedLyricsKey
import app.it.fast4x.rimusic.utils.landscapeControlsKey
import app.it.fast4x.rimusic.utils.languageDestination
import app.it.fast4x.rimusic.utils.languageDestinationName
import app.it.fast4x.rimusic.utils.lyricsAlignmentKey
import app.it.fast4x.rimusic.utils.lyricsBackgroundKey
import app.it.fast4x.rimusic.utils.lyricsColorKey
import app.it.fast4x.rimusic.utils.lyricsFontSizeKey
import app.it.fast4x.rimusic.utils.lyricsHighlightKey
import app.it.fast4x.rimusic.utils.lyricsOutlineKey
import app.it.fast4x.rimusic.utils.lyricsKaraokeEnabledKey
import app.it.fast4x.rimusic.utils.lyricsSizeAnimateKey
import app.it.fast4x.rimusic.utils.lyricsSizeKey
import app.it.fast4x.rimusic.utils.lyricsSizeLKey
import app.it.fast4x.rimusic.utils.medium
import app.it.fast4x.rimusic.utils.otherLanguageAppKey
import app.it.fast4x.rimusic.utils.playNext
import app.it.fast4x.rimusic.utils.playPrevious
import app.it.fast4x.rimusic.utils.pickBestLrcLibTrack
import app.it.fast4x.rimusic.utils.plainLyricsFromTimedText
import app.it.fast4x.rimusic.utils.playerBackgroundColorsKey
import app.it.fast4x.rimusic.utils.playerEnableLyricsPopupMessageKey
import app.it.fast4x.rimusic.utils.rememberPreference
import app.it.fast4x.rimusic.utils.romanizationKey
import app.it.fast4x.rimusic.utils.semiBold
import app.it.fast4x.rimusic.utils.shareLyricsCard
import app.it.fast4x.rimusic.utils.showBackgroundLyricsKey
import app.it.fast4x.rimusic.utils.showSecondLineKey
import app.it.fast4x.rimusic.utils.showLyricsSourceSwitcherKey
import app.it.fast4x.rimusic.utils.showlyricsthumbnailKey
import app.it.fast4x.rimusic.utils.simpMusicTranslationEnabledKey
import app.it.fast4x.rimusic.utils.textCopyToClipboard
import app.it.fast4x.rimusic.utils.verticalFadingEdge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.bush.translator.Language
import me.bush.translator.Translator
import app.kreate.android.me.knighthat.utils.Toaster
import timber.log.Timber
import kotlin.Float.Companion.POSITIVE_INFINITY
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

val textFieldColors: TextFieldColors
    @Composable
    get() = TextFieldDefaults.colors(
        unfocusedTextColor =  colorPalette().text,
        focusedTextColor = colorPalette().text,
        unfocusedIndicatorColor = colorPalette().text,
        focusedIndicatorColor = colorPalette().text
    )

/** Small bridge so alternate player surfaces can use Cubic's existing lyric providers. */
data class AppleLyricsSourceRequest(
    val mediaId: String,
    val source: String,
    val requestId: Long,
)

object AppleLyricsSourceBridge {
    var selectedMediaId by mutableStateOf<String?>(null)
        private set
    var selectedSource by mutableStateOf("lrclib")
        private set
    var loadingMediaId by mutableStateOf<String?>(null)
        private set
    var sourceRequest by mutableStateOf<AppleLyricsSourceRequest?>(null)
        private set

    private var nextRequestId = 0L
    private var activeFetchCount = 0

    fun publishSelection(mediaId: String, source: String) {
        selectedMediaId = mediaId
        selectedSource = source
    }

    fun requestSource(mediaId: String, source: String) {
        sourceRequest = AppleLyricsSourceRequest(mediaId, source, ++nextRequestId)
    }

    fun consumeSourceRequest(requestId: Long) {
        if (sourceRequest?.requestId == requestId) sourceRequest = null
    }

    fun beginFetch(mediaId: String) {
        if (loadingMediaId != mediaId) activeFetchCount = 0
        loadingMediaId = mediaId
        activeFetchCount++
    }

    fun endFetch(mediaId: String) {
        if (loadingMediaId != mediaId) return
        activeFetchCount = (activeFetchCount - 1).coerceAtLeast(0)
        if (activeFetchCount == 0) loadingMediaId = null
    }
}

private fun karaokeAnnotatedString(
    text: String,
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    glowEnabled: Boolean = false,
): AnnotatedString {
    val activeCount = (text.length * progress.coerceIn(0f, 1f)).toInt().coerceIn(0, text.length)
    return buildAnnotatedString {
        withStyle(SpanStyle(
            color = activeColor,
            shadow = if (glowEnabled) Shadow(activeColor.copy(alpha = 0.5f), Offset.Zero, 12f) else null,
        )) {
            append(text.take(activeCount))
        }
        withStyle(SpanStyle(color = inactiveColor)) {
            append(text.drop(activeCount))
        }
    }
}

private data class KaraokeWordTiming(
    val text: String,
    val startMs: Long,
    val endMs: Long
)

private data class KaraokeLineTiming(
    val lineText: String,
    val words: List<KaraokeWordTiming>
)

private fun stripDelimitedSegments(
    text: String,
    open: Char,
    close: Char
): String {
    val builder = StringBuilder(text.length)
    var index = 0
    while (index < text.length) {
        if (text[index] == open) {
            val end = text.indexOf(close, startIndex = index + 1)
            if (end > index) {
                index = end + 1
                continue
            }
        }
        builder.append(text[index])
        index++
    }
    return builder.toString()
}

private fun cleanKaraokeDisplayText(text: String): String =
    stripDelimitedSegments(
        stripDelimitedSegments(text.trim(), '{', '}'),
        '<',
        '>'
    )
        .split(' ', '\t', '\n', '\r')
        .filter { it.isNotBlank() }
        .joinToString(" ")

private fun parseBetterLyricsWordTimings(syncedLyrics: String): List<KaraokeLineTiming> {
    val result = mutableListOf<KaraokeLineTiming>()
    var lastLineIndex = -1

    syncedLyrics.lineSequence().forEach { rawLine ->
        val line = rawLine.trim()
        when {
            line.startsWith("[") -> {
                val lineText = cleanKaraokeDisplayText(line.replace(Regex("""^\[[^\]]*]"""), ""))
                if (lineText.isNotBlank()) {
                    result += KaraokeLineTiming(lineText = lineText, words = emptyList())
                    lastLineIndex = result.lastIndex
                } else {
                    lastLineIndex = -1
                }
            }
            line.startsWith("<") && line.endsWith(">") && lastLineIndex >= 0 -> {
                val words = line
                    .removePrefix("<")
                    .removeSuffix(">")
                    .split("|")
                    .mapNotNull { part ->
                        val pieces = part.split(":")
                        if (pieces.size < 3) return@mapNotNull null
                        val endMs = (pieces.last().toDoubleOrNull()?.times(1000))?.toLong() ?: return@mapNotNull null
                        val startMs = (pieces[pieces.lastIndex - 1].toDoubleOrNull()?.times(1000))?.toLong() ?: return@mapNotNull null
                        val word = pieces.dropLast(2).joinToString(":").trim()
                        if (word.isBlank()) null else KaraokeWordTiming(word, startMs, endMs.coerceAtLeast(startMs))
                    }
                if (words.isNotEmpty()) {
                    result[lastLineIndex] = result[lastLineIndex].copy(words = words)
                }
            }
        }
    }

    return result
}

private fun normalizeKaraokeLineText(text: String): String {
    return cleanKaraokeDisplayText(text)
        .split(' ', '\t', '\n', '\r')
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .lowercase()
}

private fun wordKaraokeAnnotatedString(
    text: String,
    words: List<KaraokeWordTiming>,
    positionMs: Long,
    fallbackProgress: Float,
    activeColor: Color,
    inactiveColor: Color,
    glowEnabled: Boolean = false,
    slowActiveColor: Color = Color(0xFFFF8A00),
    slowWordThresholdMs: Long = 900L
): AnnotatedString {
    if (words.isEmpty()) {
        return karaokeAnnotatedString(text, fallbackProgress, activeColor, inactiveColor, glowEnabled)
    }

    return buildAnnotatedString {
        var cursor = 0
        words.forEach { word ->
            val matchIndex = text.indexOf(word.text, cursor, ignoreCase = true)
            if (matchIndex < 0) return@forEach
            if (matchIndex > cursor) {
                withStyle(SpanStyle(color = inactiveColor)) {
                    append(text.substring(cursor, matchIndex))
                }
            }

            val wordProgress = when {
                positionMs >= word.endMs -> 1f
                positionMs <= word.startMs -> 0f
                else -> ((positionMs - word.startMs).toFloat() / (word.endMs - word.startMs).coerceAtLeast(1L))
                    .coerceIn(0f, 1f)
            }
            val wordActiveColor =
                if (positionMs in word.startMs until word.endMs && word.endMs - word.startMs >= slowWordThresholdMs) {
                    slowActiveColor
                } else {
                    activeColor
                }
            // Sweep continuously across the timed word or syllable instead of
            // switching one character at a time. The glow only lives on the
            // syllable currently being sung, as in word-timed Apple-style lyrics.
            val wordStyle = when {
                wordProgress <= 0f -> SpanStyle(color = inactiveColor)
                wordProgress >= 1f -> SpanStyle(
                    color = wordActiveColor,
                    shadow = if (glowEnabled) Shadow(wordActiveColor.copy(alpha = 0.5f), Offset.Zero, 12f) else null,
                )
                else -> SpanStyle(
                    brush = Brush.horizontalGradient(
                        0f to wordActiveColor,
                        wordProgress to wordActiveColor,
                        (wordProgress + 0.075f).coerceAtMost(1f) to inactiveColor,
                        1f to inactiveColor,
                    ),
                    shadow = if (glowEnabled) Shadow(
                        color = wordActiveColor.copy(alpha = 0.35f),
                        offset = Offset.Zero,
                        blurRadius = 8f,
                    ) else null,
                )
            }
            withStyle(wordStyle) { append(word.text) }
            cursor = matchIndex + word.text.length
        }

        if (cursor < text.length) {
            withStyle(SpanStyle(color = inactiveColor)) {
                append(text.substring(cursor))
            }
        }
    }
}

private data class TimedDisplayPiece(
    val leading: String,
    val timing: KaraokeWordTiming,
)

/** Groups adjacent timed syllables so a line never wraps in the middle of a word. */
private fun timedWordGroups(text: String, words: List<KaraokeWordTiming>): Pair<List<List<TimedDisplayPiece>>, String> {
    val groups = mutableListOf<List<TimedDisplayPiece>>()
    var current = mutableListOf<TimedDisplayPiece>()
    var cursor = 0
    for (word in words) {
        val at = text.indexOf(word.text, cursor, ignoreCase = true)
        if (at < 0) continue
        val leading = text.substring(cursor, at)
        if (leading.any { it.isWhitespace() } && current.isNotEmpty()) {
            groups += current
            current = mutableListOf()
        }
        current += TimedDisplayPiece(leading, word)
        cursor = at + word.text.length
    }
    if (current.isNotEmpty()) groups += current
    return groups to text.substring(cursor)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppleStyleTimedLine(
    text: String,
    words: List<KaraokeWordTiming>,
    positionMs: Long,
    fontSize: TextUnit,
    alignment: LyricsAlignment,
    activeColor: Color,
    inactiveColor: Color,
    glowEnabled: Boolean,
    onClick: () -> Unit,
) {
    val (groups, tail) = remember(text, words) { timedWordGroups(text, words) }
    val arrangement = when (alignment) {
        LyricsAlignment.Left -> Arrangement.Start
        LyricsAlignment.Center -> Arrangement.Center
        LyricsAlignment.Right -> Arrangement.End
    }
    FlowRow(
        horizontalArrangement = arrangement,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 32.dp)
            .clickable(onClick = onClick),
    ) {
        groups.forEach { group ->
            // Reserve the same jump/glow room as Square's word renderer. Scaling a
            // glyph must not paint over the line above or the next lyric line.
            Row(modifier = Modifier.padding(vertical = 10.dp)) {
                group.forEach { piece ->
                    if (piece.leading.isNotEmpty()) {
                        BasicText(
                            text = piece.leading,
                            style = TextStyle(
                                fontSize = fontSize,
                                fontWeight = FontWeight.Bold,
                                color = if (positionMs >= piece.timing.startMs) activeColor else inactiveColor,
                            ),
                        )
                    }
                    val word = piece.timing
                    val progress = ((positionMs - word.startMs).toFloat() /
                        (word.endMs - word.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                    val singing = positionMs in word.startMs until word.endMs
                    val lift = if (singing) kotlin.math.sin(Math.PI * progress).toFloat() else 0f
                    val color = if (word.endMs - word.startMs >= 900L && singing) Color(0xFFFF8A00) else activeColor
                    val glow = if (glowEnabled && progress > 0f)
                        Shadow(color.copy(alpha = 0.45f), Offset.Zero, 12f + 8f * lift)
                    else null
                    val style = when {
                        progress <= 0f -> SpanStyle(color = inactiveColor)
                        progress >= 1f -> SpanStyle(color = color, shadow = glow)
                        else -> SpanStyle(
                            brush = Brush.horizontalGradient(
                                0f to color,
                                progress to color,
                                (progress + 0.075f).coerceAtMost(1f) to inactiveColor,
                                1f to inactiveColor,
                            ),
                            shadow = glow,
                        )
                    }
                    BasicText(
                        text = buildAnnotatedString { withStyle(style) { append(word.text) } },
                        style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.Bold),
                        modifier = Modifier.graphicsLayer {
                            scaleX = 1f + 0.045f * lift
                            scaleY = 1f + 0.045f * lift
                            translationY = -3.dp.toPx() * lift
                        },
                    )
                }
            }
        }
        if (tail.isNotEmpty()) {
            BasicText(
                text = tail,
                style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.Bold, color = inactiveColor),
            )
        }
    }
}

@Composable
private fun KaraokeBasicText(
    text: String,
    progress: Float,
    style: TextStyle,
    modifier: Modifier = Modifier,
    activeColor: Color = colorPalette().accent,
    inactiveColor: Color = colorPalette().textSecondary.copy(alpha = 0.48f)
) {
    val activeCount = (text.length * progress.coerceIn(0f, 1f)).toInt().coerceIn(0, text.length)
    val annotated = remember(text, activeCount, activeColor, inactiveColor) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = activeColor)) {
                append(text.take(activeCount))
            }
            withStyle(SpanStyle(color = inactiveColor)) {
                append(text.drop(activeCount))
            }
        }
    }

    BasicText(
        text = annotated,
        style = style.copy(color = Color.Unspecified),
        modifier = modifier
    )
}

@Composable
private fun KaraokeInstrumentalInterval(
    startMs: Long,
    endMs: Long,
    positionMs: Long,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val isActive = positionMs in startMs..endMs
    val alpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.18f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "InstrumentalIntervalAlpha",
    )
    val rawProgress = if (endMs > startMs) {
        ((positionMs - startMs).toFloat() / (endMs - startMs).toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(100, easing = LinearEasing),
        label = "InstrumentalIntervalProgress",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .graphicsLayer { this.alpha = alpha },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BasicText(
            text = stringResource(R.string.lyrics_instrumental),
            style = typography().xxs.semiBold.copy(
                color = color.copy(alpha = 0.88f),
                letterSpacing = 0.sp,
            ),
            maxLines = 1,
        )
        Canvas(
            modifier = Modifier
                .padding(top = 13.dp)
                .fillMaxWidth(0.48f)
                .height(3.dp),
        ) {
            val centerX = size.width / 2f
            val remainingHalf = centerX * (1f - progress)
            drawLine(
                color = color.copy(alpha = 0.18f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = size.height,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(centerX - remainingHalf, size.height / 2f),
                end = Offset(centerX + remainingHalf, size.height / 2f),
                strokeWidth = size.height,
                cap = StrokeCap.Round,
            )
        }
    }
}

@UnstableApi
@Composable
fun Lyrics(
    mediaId: String,
    isDisplayed: Boolean,
    onDismiss: () -> Unit,
    size: Dp,
    mediaMetadataProvider: () -> MediaMetadata,
    durationProvider: () -> Long,
    ensureSongInserted: Database.() -> Unit,
    modifier: Modifier = Modifier,
    clickLyricsText: Boolean,
    trailingContent: (@Composable () -> Unit)? = null,
    isLandscape: Boolean,
) {
    AnimatedVisibility(
        visible = isDisplayed,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val coroutineScope = rememberCoroutineScope()
        val context = LocalContext.current
        val menuState = LocalMenuState.current
        val currentView = LocalView.current
        val binder = LocalPlayerServiceBinder.current

        var showlyricsthumbnail by rememberPreference(showlyricsthumbnailKey, false)
        var preferredSynchronizedLyrics by rememberPreference(isShowingSynchronizedLyricsKey, true)
        var isShowingSynchronizedLyrics by remember(mediaId) {
            mutableStateOf(preferredSynchronizedLyrics)
        }
        // The saved preference is only a startup default. A fixed-only result must not leave the
        // next song stuck in unsynchronized mode, while an explicit choice should still be
        // respected for the song currently on screen.
        var userSelectedLyricsMode by remember(mediaId) { mutableStateOf(false) }
        var invalidLrc by remember(mediaId, isShowingSynchronizedLyrics) { mutableStateOf(false) }
        var isPicking by remember(mediaId, isShowingSynchronizedLyrics) { mutableStateOf(false) }
        var lyricsColor by rememberPreference(
            lyricsColorKey,
            LyricsColor.Thememode
        )
        var lyricsOutline by rememberPreference(
            lyricsOutlineKey,
            LyricsOutline.Glow
        )
        val playerBackgroundColors by rememberPreference(
            playerBackgroundColorsKey,
            PlayerBackgroundColors.BlurredCoverColor
        )
        var lyricsFontSize by rememberPreference(lyricsFontSizeKey, LyricsFontSize.Medium)

        val thumbnailSize = Dimensions.thumbnails.player.song
        val colorPaletteMode by rememberPreference(colorPaletteModeKey, ColorPaletteMode.Dark)

        var isEditing by remember(mediaId, isShowingSynchronizedLyrics) {
            mutableStateOf(false)
        }

        var showPlaceholder by remember(mediaId) {
            mutableStateOf(false)
        }

        var lyrics by remember(mediaId) {
            mutableStateOf<Lyrics?>(null)
        }

        val text = if (isShowingSynchronizedLyrics) lyrics?.synced else lyrics?.fixed

        var isError by remember(mediaId, isShowingSynchronizedLyrics) {
            mutableStateOf(false)
        }
        var isErrorSync by remember(mediaId, isShowingSynchronizedLyrics) {
            mutableStateOf(false)
        }

        var showLanguagesList by remember {
            mutableStateOf(false)
        }
        var changingSimpMusicLanguage by remember {
            mutableStateOf(false)
        }

        var translateEnabled by remember {
            mutableStateOf(false)
        }

        var romanization by rememberPreference(romanizationKey, Romanization.Off)
        var showSecondLine by rememberPreference(showSecondLineKey, false)

        var otherLanguageApp by rememberPreference(otherLanguageAppKey, Languages.English)
        var lyricsBackground by rememberPreference(lyricsBackgroundKey, LyricsBackground.Black)

        if (showLanguagesList) {
            if (!changingSimpMusicLanguage) {
                translateEnabled = false
            }
            menuState.display {
                Menu {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TitleSection(title = stringResource(R.string.languages))
                    }

                    MenuEntry(
                        icon = R.drawable.translate,
                        text = stringResource(R.string.do_not_translate),
                        secondaryText = "",
                        onClick = {
                            menuState.hide()
                            showLanguagesList = false
                            if (changingSimpMusicLanguage) {
                                changingSimpMusicLanguage = false
                            } else {
                                translateEnabled = false
                            }

                        }
                    )
                    MenuEntry(
                        icon = R.drawable.translate,
                        text = stringResource(R.string._default),
                        secondaryText = languageDestinationName(otherLanguageApp),
                        onClick = {
                            menuState.hide()
                            showLanguagesList = false
                            if (changingSimpMusicLanguage) {
                                changingSimpMusicLanguage = false
                            } else {
                                translateEnabled = true
                            }

                        }
                    )

                    Languages.entries.forEach {
                        if (it != Languages.System)
                            MenuEntry(
                                icon = R.drawable.translate,
                                text = languageDestinationName(it),
                                secondaryText = "",
                                onClick = {
                                    menuState.hide()
                                    otherLanguageApp = it
                                    showLanguagesList = false
                                    if (changingSimpMusicLanguage) {
                                        changingSimpMusicLanguage = false
                                    } else {
                                        translateEnabled = true
                                    }

                                }
                            )
                    }
                }
            }
        }

        var languageDestination = languageDestination(otherLanguageApp)

        val translator = Translator(NetworkClientFactory.getTranslatorKtorClient())

        var copyToClipboard by remember {
            mutableStateOf(false)
        }

        LaunchedEffect(copyToClipboard, text) {
            if (copyToClipboard && !text.isNullOrBlank()) {
                textCopyToClipboard(text!!, context)
                copyToClipboard = false
            }
        }

        var fontSize by rememberPreference(lyricsFontSizeKey, LyricsFontSize.Medium)
        val showBackgroundLyrics by rememberPreference(showBackgroundLyricsKey, false)
        val showLyricsSourceSwitcher by rememberPreference(showLyricsSourceSwitcherKey, true)
        val playerEnableLyricsPopupMessage by rememberPreference(
            playerEnableLyricsPopupMessageKey,
            true
        )
        var defaultLyricsSource by rememberPreference(defaultLyricsSourceKey, "lrclib")
        var simpMusicTranslationEnabled by rememberPreference(simpMusicTranslationEnabledKey, false)
        var selectedLyricsSource by rememberSaveable(mediaId) { mutableStateOf(defaultLyricsSource) }
        var userSelectedLyricsSource by rememberSaveable(mediaId) { mutableStateOf(false) }
        var showSimpMusicOptions by rememberSaveable(mediaId) { mutableStateOf(false) }
        var sourceSwitcherExpanded by rememberSaveable(mediaId) { mutableStateOf(false) }
        var showShareCardPreview by rememberSaveable(mediaId) { mutableStateOf(false) }
        var shareSliceStartLine by rememberSaveable(mediaId) { mutableStateOf(0f) }
        var shareLineCount by rememberSaveable(mediaId) { mutableStateOf(6f) }
        var expandedplayer by rememberPreference(expandedplayerKey, false)

        var checkedLyricsLrc by remember(mediaId) {
            mutableStateOf(false)
        }
        var checkedLyricsKugou by remember(mediaId) {
            mutableStateOf(false)
        }
        var checkedLyricsInnertube by remember(mediaId) {
            mutableStateOf(false)
        }
        var checkLyrics by remember(mediaId) {
            mutableStateOf(false)
        }
        var lyricsHighlight by rememberPreference(lyricsHighlightKey, LyricsHighlight.None)
        var lyricsAlignment by rememberPreference(lyricsAlignmentKey, LyricsAlignment.Left)
        var lyricsSizeAnimate by rememberPreference(lyricsSizeAnimateKey, true)
        var lyricsKaraokeEnabled by rememberPreference(lyricsKaraokeEnabledKey, true)
        val mediaMetadata = mediaMetadataProvider()
        var artistName by rememberSaveable(mediaId) { mutableStateOf(cleanPrefix(mediaMetadata.artist?.toString().orEmpty()))}
        var title by rememberSaveable(mediaId) { mutableStateOf(cleanPrefix(mediaMetadata.title?.toString().orEmpty()))}
        val sharePreviewLines = remember(text) { buildLyricsShareLines(text.orEmpty()) }
        val shareMaxStartIndex = (sharePreviewLines.size - 1).coerceAtLeast(0)
        val shareSliceStartIndex = shareSliceStartLine.toInt().coerceIn(0, shareMaxStartIndex)
        val shareSelectedLineCount = shareLineCount.toInt().coerceIn(1, 11)
        val sharePreviewLyrics = remember(text, shareSliceStartIndex, shareSelectedLineCount) {
            buildLyricsShareSlice(
                lines = sharePreviewLines,
                startIndex = shareSliceStartIndex,
                maxLines = shareSelectedLineCount
            )
        }
        val shareDeeplink = remember(mediaId, mediaMetadata.title, mediaMetadata.artist) {
            buildLyricsShareLink(
                mediaId = mediaId,
                title = cleanPrefix(mediaMetadata.title?.toString().orEmpty()),
                artist = cleanPrefix(mediaMetadata.artist?.toString().orEmpty())
            )
        }
        var lyricsSize by rememberPreference(lyricsSizeKey, 20f)
        var lyricsSizeL by rememberPreference(lyricsSizeLKey, 20f)
        var customSize = if (isLandscape) lyricsSizeL else lyricsSize
        var showLyricsSizeDialog by rememberSaveable {
            mutableStateOf(false)
        }
        val lightTheme = colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))
        val effectRotationEnabled by rememberPreference(effectRotationKey, true)
        var landscapeControls by rememberPreference(landscapeControlsKey, true)
        var isRotated by rememberSaveable { mutableStateOf(false) }
        val rotationAngle by animateFloatAsState(
            targetValue = if (isRotated) 360F else 0f,
            animationSpec = tween(durationMillis = 200), label = ""
        )
        val colorPaletteName by rememberPreference(colorPaletteNameKey, ColorPaletteName.Default)

        if (showLyricsSizeDialog) {
            LyricsSizeDialog(
                onDismiss = { showLyricsSizeDialog = false},
                sizeValue = { lyricsSize = it },
                sizeValueL = { lyricsSizeL = it}
            )
        }

        LaunchedEffect(mediaMetadata.title, mediaMetadata.artist) {
            artistName = mediaMetadata.artist?.toString().orEmpty()
            title = cleanPrefix(mediaMetadata.title?.toString().orEmpty())
        }

        LaunchedEffect(mediaId, mediaMetadata.title, mediaMetadata.artist) {
            isShowingSynchronizedLyrics = preferredSynchronizedLyrics
            userSelectedLyricsMode = false
            lyrics = null
            checkedLyricsLrc = false
            checkedLyricsKugou = false
            checkedLyricsInnertube = false
            checkLyrics = false
            invalidLrc = false
            isError = false
            isErrorSync = false
            selectedLyricsSource = defaultLyricsSource
            userSelectedLyricsSource = false
            showSimpMusicOptions = false
            showShareCardPreview = false
            shareSliceStartLine = 0f
            shareLineCount = 6f
        }

        suspend fun fetchLyricsFromSourceInternal(
            source: String,
            allowSimpFallback: Boolean = true,
            preferBetterLyrics: Boolean = false
        ): Boolean {
            if (source != "appleword") selectedLyricsSource = source
            isError = false
            showPlaceholder = true

            val existingLyrics = withContext(Dispatchers.IO) {
                Database.lyricsTable.findBySongId(mediaId).first()
            }
            val metadataArtist = mediaMetadata.artist?.toString().orEmpty()
            val metadataTitle = cleanPrefix(mediaMetadata.title?.toString().orEmpty())
            var appliedLyrics = false

            suspend fun awaitPlaybackDurationMs(): Long {
                var duration = withContext(Dispatchers.Main) { durationProvider() }
                var checks = 0
                while (duration == C.TIME_UNSET && checks++ < 20) {
                    delay(100)
                    duration = withContext(Dispatchers.Main) { durationProvider() }
                }
                return duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
            }

            fun applyLyrics(updatedLyrics: Lyrics) {
                appliedLyrics = true
                lyrics = updatedLyrics
                if (source == "appleword" &&
                    parseBetterLyricsWordTimings(updatedLyrics.synced.orEmpty()).any { it.words.isNotEmpty() }
                ) selectedLyricsSource = source
                if (!userSelectedLyricsMode && !updatedLyrics.synced.isNullOrBlank()) {
                    isShowingSynchronizedLyrics = true
                } else if (isShowingSynchronizedLyrics && updatedLyrics.synced.isNullOrBlank() && !updatedLyrics.fixed.isNullOrBlank()) {
                    isShowingSynchronizedLyrics = false
                }
                showPlaceholder = false
                isError = false
            }

            fun markFailure() {
                showPlaceholder = false
                isError = true
            }


            suspend fun persistLyricsSafely(updatedLyrics: Lyrics) {
                val existingSong = withContext(Dispatchers.IO) {
                    Database.songTable.findById(mediaId).first()
                }
                Database.asyncTransaction {
                    if (existingSong == null) {
                        songTable.insertIgnore(
                            Song(
                                id = mediaId,
                                title = metadataTitle.ifBlank { mediaId },
                                artistsText = metadataArtist.ifBlank { null },
                                durationText = null,
                                thumbnailUrl = mediaMetadata.artworkUri?.toString()
                            )
                        )
                    }
                    lyricsTable.upsert(updatedLyrics)
                }
            }

            suspend fun fetchFallbackSources(excluded: Set<String>): Boolean {
                val fallbackSources = when {
                    source == "appleword" ->
                        listOf("betterlyrics", "simpmusic", "kugou", "lrclib")

                    preferBetterLyrics || source == "betterlyrics" ->
                        listOf("betterlyrics", "simpmusic", "kugou", "lrclib")

                    source == "lrclib" ->
                        listOf("lrclib", "betterlyrics", "simpmusic", "kugou")

                    source == "simpmusic" ->
                        listOf("simpmusic", "kugou", "betterlyrics", "lrclib")

                    source == "kugou" ->
                        listOf("kugou", "betterlyrics", "simpmusic", "lrclib")

                    else ->
                        listOf("lrclib", "betterlyrics", "simpmusic", "kugou")
                }
                    .map { it.ifBlank { "lrclib" } }
                    .distinct()
                    .filterNot { it in excluded }

                for (fallbackSource in fallbackSources) {
                    if (
                        fetchLyricsFromSourceInternal(
                            fallbackSource,
                            allowSimpFallback = false,
                            preferBetterLyrics = preferBetterLyrics
                        )
                    ) {
                        return true
                    }
                }
                return false
            }

            when (source) {
                "appleword" -> {
                    val duration = awaitPlaybackDurationMs()
                    val wordTimed = AppleStyleWordLyrics.find(
                        title = metadataTitle,
                        artist = metadataArtist,
                        durationMs = duration,
                    )
                    if (!wordTimed.isNullOrBlank()) {
                        val updatedLyrics = Lyrics(
                            songId = mediaId,
                            fixed = plainLyricsFromTimedText(wordTimed),
                            synced = wordTimed,
                        )
                        applyLyrics(updatedLyrics)
                        persistLyricsSafely(updatedLyrics)
                    } else {
                        markFailure()
                    }
                }

                "lrclib" -> {
                    val duration = awaitPlaybackDurationMs()

                    val result = LrcLib.lyrics(
                        artist = artistName,
                        title = title,
                        duration = duration.milliseconds,
                        album = mediaMetadata.albumTitle?.toString()
                    )?.getOrNull()

                    if (result?.text?.isNotBlank() == true) {
                        val updatedLyrics = Lyrics(
                            songId = mediaId,
                            fixed = existingLyrics?.fixed ?: plainLyricsFromTimedText(result.text),
                            synced = result.text
                        )
                        applyLyrics(updatedLyrics)
                        persistLyricsSafely(updatedLyrics)
                        checkedLyricsLrc = true
                    } else {
                        checkedLyricsLrc = true
                        markFailure()
                    }
                }

                "kugou" -> {
                    val duration = awaitPlaybackDurationMs()

                    val result = KuGou.lyrics(
                        artist = metadataArtist,
                        title = metadataTitle,
                        duration = duration / 1000
                    )?.getOrNull()

                    if (result?.value?.isNotBlank() == true) {
                        val updatedLyrics = Lyrics(
                            songId = mediaId,
                            fixed = existingLyrics?.fixed,
                            synced = result.value
                        )
                        applyLyrics(updatedLyrics)
                        persistLyricsSafely(updatedLyrics)
                        checkedLyricsKugou = true
                    } else {
                        checkedLyricsKugou = true
                        markFailure()
                    }
                }

                "simpmusic" -> {
                    val simpLanguageCode = otherLanguageApp.code
                        .substringBefore('-')
                        .substringBefore('_')
                        .ifBlank { "en" }
                        .take(2)

                    val simpLyrics = fetchSimpMusicLyrics(
                        videoId = mediaId,
                        title = metadataTitle,
                        artist = metadataArtist,
                        album = mediaMetadata.albumTitle?.toString(),
                        durationSeconds = awaitPlaybackDurationMs() / 1_000L,
                        translatedLanguage = simpLanguageCode,
                        useTranslatedLyrics = simpMusicTranslationEnabled
                    )

                    val resolvedSyncedLyrics = when {
                        simpMusicTranslationEnabled && !simpLyrics?.translatedLyrics.isNullOrBlank() -> simpLyrics?.translatedLyrics
                        !simpLyrics?.syncedLyrics.isNullOrBlank() -> simpLyrics?.syncedLyrics
                        else -> null
                    }
                    val shouldFallbackToSyncedSources =
                        isShowingSynchronizedLyrics &&
                            resolvedSyncedLyrics.isNullOrBlank() &&
                            allowSimpFallback

                    if (shouldFallbackToSyncedSources) {
                        markFailure()
                    } else if (!resolvedSyncedLyrics.isNullOrBlank() || !simpLyrics?.plainLyrics.isNullOrBlank()) {
                        val updatedLyrics = Lyrics(
                            songId = mediaId,
                            fixed = simpLyrics?.plainLyrics ?: existingLyrics?.fixed,
                            synced = resolvedSyncedLyrics
                        )
                        applyLyrics(updatedLyrics)
                        persistLyricsSafely(updatedLyrics)
                    } else {
                        markFailure()
                    }
                }

                "betterlyrics" -> {
                    val duration = awaitPlaybackDurationMs()
                    val result = BetterLyricsProvider.lyrics(
                        title = metadataTitle,
                        artist = metadataArtist,
                        album = mediaMetadata.albumTitle?.toString(),
                        durationSeconds = (duration / 1000).toInt()
                    )
                    if (
                        result != null &&
                        (
                            if (isShowingSynchronizedLyrics) {
                                !result.syncedLyrics.isNullOrBlank()
                            } else {
                                !result.syncedLyrics.isNullOrBlank() ||
                                    !result.plainLyrics.isNullOrBlank()
                            }
                        )
                    ) {
                        val updatedLyrics = Lyrics(
                            songId = mediaId,
                            fixed = result.plainLyrics
                                ?: result.syncedLyrics?.let(::plainLyricsFromTimedText)
                                ?: existingLyrics?.fixed,
                            synced = result.syncedLyrics
                        )
                        applyLyrics(updatedLyrics)
                        persistLyricsSafely(updatedLyrics)
                        if (playerEnableLyricsPopupMessage) {
                            Toaster.s(
                                R.string.info_lyrics_found_on_s,
                                "BetterLyrics"
                            )
                        }
                    } else {
                        markFailure()
                    }
                }

                else -> markFailure()
            }

            if (allowSimpFallback && !appliedLyrics) {
                appliedLyrics = fetchFallbackSources(setOf(source))
            }
            if (!appliedLyrics) {
                markFailure()
            }
            return appliedLyrics
        }

        suspend fun fetchLyricsFromSource(
            source: String,
            allowSimpFallback: Boolean = true,
            preferBetterLyrics: Boolean = false,
        ): Boolean {
            AppleLyricsSourceBridge.beginFetch(mediaId)
            return try {
                fetchLyricsFromSourceInternal(source, allowSimpFallback, preferBetterLyrics)
            } finally {
                AppleLyricsSourceBridge.endFetch(mediaId)
            }
        }

        LaunchedEffect(mediaId, selectedLyricsSource) {
            AppleLyricsSourceBridge.publishSelection(mediaId, selectedLyricsSource)
        }

        LaunchedEffect(mediaId, AppleLyricsSourceBridge.sourceRequest?.requestId) {
            val request = AppleLyricsSourceBridge.sourceRequest ?: return@LaunchedEffect
            if (request.mediaId != mediaId) return@LaunchedEffect

            userSelectedLyricsSource = true
            showSimpMusicOptions = false
            if (request.source != "appleword") selectedLyricsSource = request.source
            try {
                fetchLyricsFromSource(
                    source = request.source,
                    allowSimpFallback = false,
                    preferBetterLyrics = request.source == "betterlyrics",
                )
            } finally {
                if (AppleLyricsSourceBridge.sourceRequest?.requestId == request.requestId) {
                    AppleLyricsSourceBridge.consumeSourceRequest(request.requestId)
                }
            }
        }

        fun translateLyricsWithRomanization(output: MutableState<String>, textToTranslate: String, isSync: Boolean, destinationLanguage: Language = Language.AUTO) = @Composable{
            LaunchedEffect(showSecondLine, romanization, textToTranslate, destinationLanguage){
                var destLanguage = destinationLanguage
                val result = withContext(Dispatchers.IO) {
                    try {

                        /** used to find the source language of the text and detect CHINESE_TRADITIONAL*/
                        val helperTranslation = translator.translate(
                            textToTranslate,
                            Language.CHINESE_TRADITIONAL,
                            Language.AUTO
                        )
                        if(destinationLanguage == Language.AUTO){
                            destLanguage = if(helperTranslation.translatedText == textToTranslate){
                                Language.CHINESE_TRADITIONAL
                            } else {
                                helperTranslation.sourceLanguage
                            }
                        }
                        val mainTranslation = translator.translate(
                            textToTranslate,
                            destLanguage,
                            Language.AUTO
                        )
                        val outputText = if (textToTranslate == "") {
                            ""
                       }
                        else if (!showSecondLine || (mainTranslation.sourceText == mainTranslation.translatedText)){
                            if (romanization == Romanization.Off) {
                                if (translateEnabled) mainTranslation.translatedText else textToTranslate
                            }
                            else if (romanization == Romanization.Original) if (helperTranslation.sourceText == helperTranslation.translatedText) helperTranslation.sourcePronunciation else mainTranslation.sourcePronunciation ?: mainTranslation.sourceText
                            else if (romanization == Romanization.Translated) mainTranslation.translatedPronunciation ?: mainTranslation.translatedText
                            else if (helperTranslation.sourceText == helperTranslation.translatedText) helperTranslation.sourcePronunciation else mainTranslation.sourcePronunciation ?: mainTranslation.sourceText
                        } else {
                            if (romanization == Romanization.Off) {
                                textToTranslate + "\\n[${mainTranslation.translatedText}]"
                            } else if (romanization == Romanization.Original) {
                                if (helperTranslation.sourceText == helperTranslation.translatedText){
                                    helperTranslation.sourcePronunciation
                                } else {mainTranslation.sourcePronunciation ?: mainTranslation.sourceText} + "\\n[${mainTranslation.translatedText}]"
                            } else if (romanization == Romanization.Translated) {
                                textToTranslate + "\\n[${mainTranslation.translatedPronunciation ?: mainTranslation.translatedText}]"
                            } else
                                if (helperTranslation.sourceText == helperTranslation.translatedText){
                                    helperTranslation.sourcePronunciation
                                } else {mainTranslation.sourcePronunciation ?: mainTranslation.sourceText} + "\\n[${mainTranslation.translatedPronunciation ?: mainTranslation.translatedText}]"
                        }
                        outputText?.replace("\\r","\r")?.replace("\\n","\n")
                    } catch (e: Exception) {
                        if(isSync){
                            Timber.e("Lyrics sync translation ${e.stackTraceToString()}")
                        } else {
                            Timber.e("Lyrics not sync translation ${e.stackTraceToString()}")
                        }
                    }
                }
                val translatedText =
                    if (result.toString() == "kotlin.Unit") "" else result.toString()
                showPlaceholder = false
                output.value = translatedText
            }
        }

        LaunchedEffect(
            lyricsKaraokeEnabled,
            mediaId,
            isShowingSynchronizedLyrics,
            lyrics?.synced,
            userSelectedLyricsSource,
        ) {
            if (!lyricsKaraokeEnabled ||
                !isShowingSynchronizedLyrics ||
                userSelectedLyricsSource
            ) {
                return@LaunchedEffect
            }

            val syncedText = lyrics?.synced.orEmpty()
            // Wait for the selected source's base lyrics first. Starting a Word
            // lookup while Lrc/KuGou/Better are still loading made their results
            // race and visibly replace one another on every song change.
            if (syncedText.isBlank()) return@LaunchedEffect
            val hasWordTimings = parseBetterLyricsWordTimings(syncedText).any { it.words.isNotEmpty() }
            if (hasWordTimings) return@LaunchedEffect

            val duration = durationProvider().takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
            val wordTimed = AppleStyleWordLyrics.find(
                title = cleanPrefix(mediaMetadata.title?.toString().orEmpty()),
                artist = cleanPrefix(mediaMetadata.artist?.toString().orEmpty()),
                durationMs = duration,
            ) ?: return@LaunchedEffect
            if (userSelectedLyricsSource ||
                !parseBetterLyricsWordTimings(wordTimed).any { it.words.isNotEmpty() }
            ) return@LaunchedEffect

            val updatedLyrics = Lyrics(
                songId = mediaId,
                fixed = lyrics?.fixed ?: plainLyricsFromTimedText(wordTimed),
                synced = wordTimed,
            )
            lyrics = updatedLyrics
            selectedLyricsSource = "appleword"
            Database.asyncTransaction {
                ensureSongInserted()
                lyricsTable.upsert(updatedLyrics)
            }
        }


        LaunchedEffect(mediaId, mediaMetadata.title, mediaMetadata.artist, isShowingSynchronizedLyrics, checkLyrics) {
            Database.lyricsTable
                    .findBySongId( mediaId )
                    .collect { currentLyrics ->
                        if (!userSelectedLyricsMode &&
                            !currentLyrics?.synced.isNullOrBlank() &&
                            !isShowingSynchronizedLyrics
                        ) {
                            lyrics = currentLyrics
                            isShowingSynchronizedLyrics = true
                            return@collect
                        }
                        if (!showLyricsSourceSwitcher || !userSelectedLyricsSource) {
                            if (isShowingSynchronizedLyrics && currentLyrics?.synced.isNullOrBlank()) {
                                fetchLyricsFromSource(defaultLyricsSource, allowSimpFallback = true)
                                return@collect
                            }

                            if (!isShowingSynchronizedLyrics && currentLyrics?.fixed.isNullOrBlank()) {
                                fetchLyricsFromSource(defaultLyricsSource, allowSimpFallback = true)
                                return@collect
                            }

                            lyrics = currentLyrics
                            return@collect
                        }

                        if (isShowingSynchronizedLyrics && currentLyrics?.synced == null) {
                            lyrics = null
                            var duration = withContext(Dispatchers.Main) {
                                durationProvider()
                            }

                            while (duration == C.TIME_UNSET) {
                                delay(100)
                                duration = withContext(Dispatchers.Main) {
                                    durationProvider()
                                }
                            }

                            kotlin.runCatching {
                                LrcLib.lyrics(
                                    artist = artistName ?: "",
                                    title = title ?: "",
                                    duration = duration.milliseconds,
                                    album = mediaMetadata.albumTitle?.toString()
                                )?.onSuccess {
                                    if ((it?.text?.isNotEmpty() == true || it?.sentences?.isNotEmpty() == true)
                                        && playerEnableLyricsPopupMessage
                                    )
                                        coroutineScope.launch {
                                            Toaster.s(
                                                R.string.info_lyrics_found_on_s,
                                                "LrcLib.net"
                                            )
                                        }
                                    else
                                        if (playerEnableLyricsPopupMessage)
                                            coroutineScope.launch {

                                                Toaster.e(
                                                    R.string.info_lyrics_not_found_on_s,
                                                    "LrcLib.net",
                                                    duration = Toast.LENGTH_LONG
                                                )
                                            }

                                    isError = false
                                    checkedLyricsLrc = true

                                    Database.asyncTransaction {
                                        ensureSongInserted()
                                        lyricsTable.upsert(
                                            Lyrics(
                                                songId = mediaId,
                                                fixed = currentLyrics?.fixed ?: plainLyricsFromTimedText(it?.text),
                                                synced = it?.text.orEmpty()
                                            )
                                        )
                                    }
                                }?.onFailure {
                                    if (playerEnableLyricsPopupMessage)
                                        coroutineScope.launch {
                                            Toaster.e(
                                                R.string.info_lyrics_not_found_on_s_try_on_s,
                                                "LrcLib.net", "KuGou.com",
                                                duration = Toast.LENGTH_LONG
                                            )
                                        }

                                    checkedLyricsLrc = true

                                    kotlin.runCatching {
                                        KuGou.lyrics(
                                            artist = mediaMetadata.artist?.toString() ?: "",
                                            title = cleanPrefix(mediaMetadata.title?.toString() ?: ""),
                                            duration = duration / 1000
                                        )?.onSuccess {
                                            if ((it?.value?.isNotEmpty() == true || it?.sentences?.isNotEmpty() == true)
                                                && playerEnableLyricsPopupMessage
                                            )
                                                coroutineScope.launch {
                                                    Toaster.s(
                                                        R.string.info_lyrics_found_on_s,
                                                        "KuGou.com"
                                                    )
                                                }
                                            else
                                                if (playerEnableLyricsPopupMessage)
                                                    coroutineScope.launch {
                                                        Toaster.e(
                                                            R.string.info_lyrics_not_found_on_s,
                                                            "KuGou.com",
                                                            duration = Toast.LENGTH_LONG
                                                        )
                                                    }

                                            isError = false
                                            checkedLyricsKugou = true
                                            Database.asyncTransaction {
                                                ensureSongInserted()
                                                lyricsTable.upsert(
                                                    Lyrics(
                                                        songId = mediaId,
                                                        fixed = currentLyrics?.fixed,
                                                        synced = it?.value.orEmpty()
                                                    )
                                                )
                                            }
                                        }?.onFailure {
                                            checkedLyricsKugou = true
                                            val simpLyrics = fetchSimpMusicLyrics(
                                                videoId = mediaId,
                                                title = cleanPrefix(mediaMetadata.title?.toString().orEmpty()),
                                                artist = cleanPrefix(mediaMetadata.artist?.toString().orEmpty()),
                                                album = mediaMetadata.albumTitle?.toString(),
                                                durationSeconds = duration / 1_000L,
                                            )
                                            if (!simpLyrics?.syncedLyrics.isNullOrBlank() || !simpLyrics?.plainLyrics.isNullOrBlank()) {
                                                if (playerEnableLyricsPopupMessage) {
                                                    coroutineScope.launch {
                                                        Toaster.s(
                                                            R.string.info_lyrics_found_on_s,
                                                            "SimpMusic"
                                                        )
                                                    }
                                                }

                                                Database.asyncTransaction {
                                                    ensureSongInserted()
                                                    lyricsTable.upsert(
                                                        Lyrics(
                                                            songId = mediaId,
                                                            fixed = simpLyrics?.plainLyrics ?: currentLyrics?.fixed,
                                                            synced = simpLyrics?.syncedLyrics ?: currentLyrics?.synced
                                                        )
                                                    )
                                                }
                                                isError = false
                                            } else {
                                                if (playerEnableLyricsPopupMessage)
                                                    coroutineScope.launch {
                                                        Toaster.e(
                                                            R.string.info_lyrics_not_found_on_s_try_on_s,
                                                            "KuGou.com",
                                                            "SimpMusic",
                                                            duration = Toast.LENGTH_LONG
                                                        )
                                                    }

                                                isError = true
                                            }
                                        }
                                    }.onFailure {
                                        Timber.e("Lyrics Kugou get error ${it.stackTraceToString()}")
                                    }
                                }
                            }.onFailure {
                                Timber.e("Lyrics get error ${it.stackTraceToString()}")
                            }

                        } else if (!isShowingSynchronizedLyrics && currentLyrics?.fixed == null) {
                            isError = false
                            lyrics = null
                            kotlin.runCatching {
                                Innertube.lyrics(NextBody(videoId = mediaId))
                                    ?.onSuccess { fixedLyrics ->
                                        Database.asyncTransaction {
                                            ensureSongInserted()
                                            lyricsTable.upsert(
                                                Lyrics(
                                                    songId = mediaId,
                                                    fixed = fixedLyrics ?: "",
                                                    synced = currentLyrics?.synced
                                                )
                                            )
                                        }
                                    }?.onFailure {
                                    isError = true
                                }
                            }.onFailure {
                                Timber.e("Lyrics Innertube get error ${it.stackTraceToString()}")
                            }
                            checkedLyricsInnertube = true
                        } else {
                            lyrics = currentLyrics
                        }
                    }
        }


        if (isEditing) {
            InputTextDialog(
                onDismiss = { isEditing = false },
                setValueRequireNotNull = false,
                title = stringResource(R.string.enter_the_lyrics),
                value = text ?: "",
                placeholder = stringResource(R.string.enter_the_lyrics),
                setValue = {
                    Database.asyncTransaction {
                        ensureSongInserted()
                        lyricsTable.upsert(
                            Lyrics(
                                songId = mediaId,
                                fixed = if (isShowingSynchronizedLyrics) lyrics?.fixed else it,
                                synced = if (isShowingSynchronizedLyrics) it else lyrics?.synced,
                            )
                        )
                    }

                }
            )
        }

        if (showShareCardPreview) {
            val configuration = LocalConfiguration.current
            val previewMaxHeight = (configuration.screenHeightDp.dp * if (isLandscape) 0.72f else 0.74f)
            val previewCardScale = if (isLandscape) 0.82f else 0.86f
            DefaultDialog(
                onDismiss = { showShareCardPreview = false },
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.86f else 0.95f)
                    .heightIn(max = previewMaxHeight)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.Start
            ) {
                BasicText(
                    text = "Share lyrics card",
                    style = typography().m.semiBold.color(colorPalette().text)
                )
                BasicText(
                    text = "Preview the card, tap the lyric line you want to start from, then send that exact slice.",
                    style = typography().xs.color(colorPalette().textSecondary),
                    modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
                )

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LyricsSharePreviewCard(
                        title = cleanPrefix(mediaMetadata.title?.toString().orEmpty()),
                        artist = cleanPrefix(mediaMetadata.artist?.toString().orEmpty()),
                        lyricsSnippet = sharePreviewLyrics,
                        artworkUrl = mediaMetadata.artworkUri?.toString(),
                        deeplinkUrl = shareDeeplink,
                        modifier = Modifier
                            .fillMaxWidth(if (isLandscape) 0.92f else 0.97f)
                            .heightIn(max = if (isLandscape) 236.dp else 280.dp)
                            .graphicsLayer {
                                scaleX = previewCardScale
                                scaleY = previewCardScale
                                transformOrigin = TransformOrigin(0.5f, 0f)
                            }
                    )
                }

                BasicText(
                    text = "Tap a lyric line to start the card",
                    style = typography().xs.semiBold.color(colorPalette().text),
                    modifier = Modifier.padding(top = 16.dp)
                )

                BasicText(
                    text = "Selected ${sharePreviewLyrics.lines().size.coerceAtMost(shareSelectedLineCount)} preview lines",
                    style = typography().xxs.color(colorPalette().textSecondary),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 3, 6, 9, 11).forEach { count ->
                        val selected = shareSelectedLineCount == count
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(Dimensions.itemsVerticalPadding))
                                .background(if (selected) colorPalette().accent else colorPalette().background2.copy(alpha = 0.62f))
                                .clickable { shareLineCount = count.toFloat() }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText(
                                text = count.toString(),
                                style = typography().xxs.semiBold.color(
                                    if (selected) colorPalette().onAccent else colorPalette().text
                                )
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(colorPalette().background2.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    itemsIndexed(sharePreviewLines) { index, line ->
                        val isSelected = index == shareSliceStartIndex
                        BasicText(
                            text = line,
                            style = typography().xs.color(
                                if (isSelected) colorPalette().text else colorPalette().textSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) colorPalette().accent.copy(alpha = 0.20f)
                                    else Color.Transparent
                                )
                                .clickable { shareSliceStartLine = index.toFloat() }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colorPalette().background2)
                            .clickable { showShareCardPreview = false }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = stringResource(R.string.cancel),
                            style = typography().xs.semiBold.color(colorPalette().text)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colorPalette().accent)
                            .clickable {
                                coroutineScope.launch {
                                    shareLyricsCard(
                                        context = context,
                                        mediaId = mediaId,
                                        title = cleanPrefix(mediaMetadata.title?.toString().orEmpty()),
                                        artist = cleanPrefix(mediaMetadata.artist?.toString().orEmpty()),
                                        lyricsText = sharePreviewLyrics,
                                        artworkUrl = mediaMetadata.artworkUri?.toString(),
                                        deeplinkUrl = shareDeeplink,
                                        maxLines = shareSelectedLineCount
                                    ).onSuccess {
                                        showShareCardPreview = false
                                    }.onFailure {
                                        Toaster.e("Failed to share lyrics card")
                                    }
                                }
                            }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = "Share now",
                            style = typography().xs.semiBold.color(colorPalette().onAccent),
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }

@Composable
fun SelectLyricFromTrack(
    tracks: List<Track>,
    mediaId: String,
    currentLyrics: Lyrics?
) {
    menuState.display {
        Menu {
            MenuEntry(
                icon = R.drawable.chevron_back,
                text = stringResource(R.string.cancel),
                onClick = { menuState.hide() }
            )
            MenuEntry(
                icon = R.drawable.text,
                text = stringResource(R.string.fetch_lyrics_from_simpmusic),
                onClick = {
                    menuState.hide()
                    coroutineScope.launch {
                        val durationMs = durationProvider().takeIf { it != C.TIME_UNSET } ?: 0L
                        val simpLyrics = fetchSimpMusicLyrics(
                            videoId = mediaId,
                            title = title,
                            artist = artistName,
                            album = mediaMetadata.albumTitle?.toString(),
                            durationSeconds = durationMs / 1_000L,
                        )
                        if (!simpLyrics?.syncedLyrics.isNullOrBlank() || !simpLyrics?.plainLyrics.isNullOrBlank()) {
                            val updatedLyrics = Lyrics(
                                songId = mediaId,
                                fixed = simpLyrics?.plainLyrics ?: currentLyrics?.fixed,
                                synced = simpLyrics?.syncedLyrics ?: currentLyrics?.synced
                            )
                            Database.asyncTransaction {
                                ensureSongInserted()
                                lyricsTable.upsert(updatedLyrics)
                            }
                            lyrics = updatedLyrics
                            if (!updatedLyrics.synced.isNullOrBlank()) {
                                isShowingSynchronizedLyrics = true
                            } else if (!updatedLyrics.fixed.isNullOrBlank()) {
                                isShowingSynchronizedLyrics = false
                            }
                            showPlaceholder = false
                            isError = false
                            if (playerEnableLyricsPopupMessage) {
                                Toaster.s(
                                    R.string.info_lyrics_found_on_s,
                                    context.getString(R.string.lyrics_source_simpmusic)
                                )
                            }
                        } else if (playerEnableLyricsPopupMessage) {
                            Toaster.e(
                                R.string.info_lyrics_not_found_on_s,
                                context.getString(R.string.lyrics_source_simpmusic),
                                duration = Toast.LENGTH_LONG
                            )
                        }
                    }
                }
            )
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ){
                TextField(
                    value = title,
                    onValueChange = {
                        title = it
                    },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        unfocusedTextColor = Color(0xFF008080), // Teal
                        focusedTextColor = Color(0xFF008080), // Teal
                        unfocusedIndicatorColor = colorPalette().text,
                        focusedIndicatorColor = colorPalette().text,
                        unfocusedContainerColor = colorPalette().background2,
                        focusedContainerColor = colorPalette().background2,
                        cursorColor = Color(0xFF008080)
                    ),
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .weight(1f)
                )
                TextField(
                    value = artistName,
                    onValueChange = {
                        artistName = it
                    },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        unfocusedTextColor = Color(0xFF008080), // Teal
                        focusedTextColor = Color(0xFF008080), // Teal
                        unfocusedIndicatorColor = colorPalette().text,
                        focusedIndicatorColor = colorPalette().text,
                        unfocusedContainerColor = colorPalette().background2,
                        focusedContainerColor = colorPalette().background2,
                        cursorColor = Color(0xFF008080)
                    ),
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .weight(1f)
                )
                IconButton(
                    icon = R.drawable.search,
                    color = Color.White,
                    onClick = {
                        isPicking = false
                        menuState.hide()
                        isPicking = true
                    },
                    modifier = Modifier
                        .background(shape = RoundedCornerShape(4.dp), color = Color(0xFF008080))
                        .padding(all = 4.dp)
                        .size(28.dp)
                        .align(Alignment.CenterVertically)
                )
            }
            tracks.forEach {
                MenuEntry(
                    icon = R.drawable.text,
                    text = "${it.artistName} - ${it.trackName}",
                    secondaryText = "(${stringResource(R.string.sort_duration)} ${
                        it.duration.seconds.toComponents { minutes, seconds, _ ->
                            "$minutes:${seconds.toString().padStart(2, '0')}"
                        }
                    } ${stringResource(R.string.id)} ${it.id}) ",
                    onClick = {
                        menuState.hide()
                        val syncedLyrics = it.syncedLyrics?.takeIf(String::isNotBlank)
                        val fixedLyrics = it.plainLyrics?.takeIf(String::isNotBlank)
                            ?: plainLyricsFromTimedText(syncedLyrics)
                        val updatedLyrics = Lyrics(
                            songId = mediaId,
                            fixed = fixedLyrics ?: currentLyrics?.fixed,
                            synced = syncedLyrics ?: currentLyrics?.synced
                        )
                        Database.asyncTransaction {
                            ensureSongInserted()
                            lyricsTable.upsert(updatedLyrics)
                        }
                        lyrics = updatedLyrics
                        if (!updatedLyrics.synced.isNullOrBlank()) {
                            isShowingSynchronizedLyrics = true
                        } else if (!updatedLyrics.fixed.isNullOrBlank()) {
                            isShowingSynchronizedLyrics = false
                        }
                        showPlaceholder = false
                        isError = false
                    }
                )
            }
            MenuEntry(
                icon = R.drawable.chevron_back,
                text = stringResource(R.string.cancel),
                onClick = { menuState.hide() }
            )
        }
    }
    isPicking = false
}

     if (isPicking && isShowingSynchronizedLyrics) {
    var loading by remember { mutableStateOf(true) }
    val tracks = remember { mutableStateListOf<Track>() }
    var error by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        kotlin.runCatching {
            LrcLib.lyrics(
                artist = artistName,
                title = title
            )?.onSuccess {
                if (it.isNotEmpty() && playerEnableLyricsPopupMessage)
                    coroutineScope.launch {
                        Toaster.e(
                            R.string.info_lyrics_tracks_found_on_s,
                            "LrcLib.net",
                            duration = Toast.LENGTH_LONG
                        )
                    }
                else
                    if (playerEnableLyricsPopupMessage)
                        coroutineScope.launch {
                            Toaster.e(
                                R.string.info_lyrics_not_found_on_s,
                                "LrcLib.net",
                                duration = Toast.LENGTH_LONG
                            )
                        }
                if (it.isEmpty()){
                    menuState.display {
                        Menu {
                            MenuEntry(
                                icon = R.drawable.chevron_back,
                                text = stringResource(R.string.cancel),
                                onClick = { menuState.hide() }
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextField(
                                    value = title,
                                    onValueChange = { it ->
                                        title = it
                                    },
                                    singleLine = true,
                                    colors = TextFieldDefaults.colors(
                                        unfocusedTextColor = Color(0xFF008080), // Teal
                                        focusedTextColor = Color(0xFF008080), // Teal
                                        unfocusedIndicatorColor = colorPalette().text,
                                        focusedIndicatorColor = colorPalette().text,
                                        unfocusedContainerColor = colorPalette().background2,
                                        focusedContainerColor = colorPalette().background2,
                                        cursorColor = Color(0xFF008080)
                                    ),
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .weight(1f)
                                )
                                TextField(
                                    value = artistName,
                                    onValueChange = { it ->
                                        artistName = it
                                    },
                                    singleLine = true,
                                    colors = TextFieldDefaults.colors(
                                        unfocusedTextColor = Color(0xFF008080), // Teal
                                        focusedTextColor = Color(0xFF008080), // Teal
                                        unfocusedIndicatorColor = colorPalette().text,
                                        focusedIndicatorColor = colorPalette().text,
                                        unfocusedContainerColor = colorPalette().background2,
                                        focusedContainerColor = colorPalette().background2,
                                        cursorColor = Color(0xFF008080)
                                    ),
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .weight(1f)
                                )
                                IconButton(
                                    icon = R.drawable.search,
                                    color = Color.White,
                                    onClick = {
                                        isPicking = false
                                        menuState.hide()
                                        isPicking = true
                                    },
                                    modifier = Modifier
                                        .background(
                                            shape = RoundedCornerShape(4.dp),
                                            color = Color(0xFF008080)
                                        )
                                        .padding(all = 4.dp)
                                        .size(28.dp)
                                        .align(Alignment.CenterVertically)
                                )
                            }
                        }
                    }
                    isPicking = false
                }

                        tracks.clear()
                        val durationMs = durationProvider().takeIf { value -> value != C.TIME_UNSET } ?: 0L
                        val bestTrack = pickBestLrcLibTrack(
                            tracks = it,
                            title = title,
                            artist = artistName,
                            durationMs = durationMs,
                            album = mediaMetadata.albumTitle?.toString(),
                        )
                        bestTrack?.let { match -> tracks.add(match) }
                        tracks.addAll(it.filterNot { track -> track.id == bestTrack?.id })
                        loading = false
                        error = false
                    }?.onFailure {
                        if (playerEnableLyricsPopupMessage)
                            coroutineScope.launch {
                                Toaster.e(
                                    R.string.an_error_has_occurred_while_fetching_the_lyrics,
                                    "KuGou.com",
                                    duration = Toast.LENGTH_LONG
                                )
                            }

                        loading = false
                        error = true
                    } ?: run { loading = false }
                }.onFailure {
                    Timber.e("Lyrics get error 1 ${it.stackTraceToString()}")
                }
            }

            if (loading)
                DefaultDialog(
                    onDismiss = {
                        isPicking = false
                    }
                ) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                }

            if (tracks.isNotEmpty()) {
                SelectLyricFromTrack(tracks = tracks,mediaId = mediaId,currentLyrics = lyrics)
            }
        }




        if (isShowingSynchronizedLyrics) {
            DisposableEffect(Unit) {
                currentView.keepScreenOn = true
                onDispose {
                    currentView.keepScreenOn = false
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onDismiss() }
                    )
                }
                .fillMaxSize()
                .background(if (!showlyricsthumbnail) Color.Transparent else Color.Black.copy(0.8f))
                .clip(thumbnailShape())

        ) {
            AnimatedVisibility(
                visible = (isError && text == null) || (invalidLrc && isShowingSynchronizedLyrics),
                enter = slideInVertically { -it },
                exit = slideOutVertically { -it },
                modifier = Modifier
                    .align(Alignment.TopCenter)
            ) {
                BasicText(
                    text = stringResource(R.string.an_error_has_occurred_while_fetching_the_lyrics),
                    style = typography().xs.center.medium.color(PureBlackColorPalette.text),
                    modifier = Modifier
                        .background(
                            if (!showlyricsthumbnail) Color.Transparent else Color.Black.copy(
                                0.4f
                            )
                        )
                        .padding(all = 8.dp)
                        .fillMaxWidth()
                )
            }

            if (showLyricsSourceSwitcher) {
                val sourceSwitcherDensity = LocalDensity.current
                val statusBarTop = with(sourceSwitcherDensity) { WindowInsets.statusBars.getTop(this).toDp() }
                val sourceSwitcherTopPadding = when {
                    statusBarTop > 36.dp -> 20.dp
                    statusBarTop > 24.dp -> 16.dp
                    else -> 12.dp
                }
                val selectedLyricsSourceLabel = when (selectedLyricsSource) {
                    "appleword" -> "Word"
                    "kugou" -> "Kg"
                    "simpmusic" -> "Simp"
                    "betterlyrics" -> "Better"
                    else -> "Lrc"
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .zIndex(10f)
                        .padding(top = sourceSwitcherTopPadding, end = 14.dp)
                ) {
                    val sourceSwitcherMaxWidth = (LocalConfiguration.current.screenWidthDp.dp - 28.dp)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .widthIn(max = sourceSwitcherMaxWidth)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = 0.36f))
                            .clickable {
                                sourceSwitcherExpanded = !sourceSwitcherExpanded
                                if (!sourceSwitcherExpanded) showSimpMusicOptions = false
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        BasicText(
                            text = if (sourceSwitcherExpanded) "Close" else selectedLyricsSourceLabel,
                            style = typography().xxs.semiBold.copy(
                                color = if (sourceSwitcherExpanded) Color.White.copy(alpha = 0.86f) else colorPalette().accent
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(colorPalette().background2.copy(alpha = 0.82f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )

                        AnimatedVisibility(
                            visible = sourceSwitcherExpanded,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                if (isShowingSynchronizedLyrics) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colorPalette().background2.copy(alpha = 0.9f))
                                            .clickable {
                                                showSimpMusicOptions = false
                                                userSelectedLyricsSource = true
                                                isPicking = true
                                            }
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(R.drawable.search),
                                            contentDescription = "Search LrcLib",
                                            colorFilter = ColorFilter.tint(colorPalette().accent),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        BasicText(
                                            text = "Lrc",
                                            style = typography().xxs.semiBold.copy(color = colorPalette().accent)
                                        )
                                    }
                                }

                                listOf(
                                    "lrclib" to "Lrc",
                                    "appleword" to "Word",
                                    "kugou" to "Kg",
                                    "betterlyrics" to "Better",
                                    "simpmusic" to "Simp"
                                ).forEach { (sourceKey, label) ->
                                    BasicText(
                                        text = label,
                                        style = typography().xxs.semiBold.copy(
                                            color = if (selectedLyricsSource == sourceKey) colorPalette().accent else Color.White.copy(alpha = 0.82f)
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (selectedLyricsSource == sourceKey) colorPalette().background2.copy(alpha = 0.9f)
                                                else Color.Transparent
                                            )
                                            .clickable {
                                                userSelectedLyricsSource = true
                                                if (sourceKey == "simpmusic") {
                                                    selectedLyricsSource = sourceKey
                                                    showSimpMusicOptions = !showSimpMusicOptions
                                                } else {
                                                    showSimpMusicOptions = false
                                                    // Word timing is optional; do not label plain lyrics
                                                    // as word-by-word until a timed result exists.
                                                    if (sourceKey != "appleword") selectedLyricsSource = sourceKey
                                                    coroutineScope.launch {
                                                        fetchLyricsFromSource(
                                                            source = sourceKey,
                                                            allowSimpFallback = false,
                                                            preferBetterLyrics = sourceKey == "betterlyrics"
                                                        )
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = sourceSwitcherExpanded) {
                        Column(
                            horizontalAlignment = Alignment.End
                        ) {
                            if (showSimpMusicOptions) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.Black.copy(alpha = 0.42f))
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        BasicText(
                                            text = if (simpMusicTranslationEnabled) "Translated" else "Original",
                                            style = typography().xxs.semiBold.copy(color = Color.White),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colorPalette().background2.copy(alpha = 0.9f))
                                                .clickable { simpMusicTranslationEnabled = !simpMusicTranslationEnabled }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                        BasicText(
                                            text = languageDestinationName(otherLanguageApp),
                                            style = typography().xxs.semiBold.copy(color = Color.White),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colorPalette().background2.copy(alpha = 0.9f))
                                                .clickable {
                                                    changingSimpMusicLanguage = true
                                                    showLanguagesList = true
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        BasicText(
                                            text = if (defaultLyricsSource == "simpmusic") "Default: Simp" else "Make Default",
                                            style = typography().xxs.semiBold.copy(
                                                color = if (defaultLyricsSource == "simpmusic") colorPalette().accent else Color.White
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colorPalette().background2.copy(alpha = 0.9f))
                                                .clickable {
                                                    defaultLyricsSource =
                                                        if (defaultLyricsSource == "simpmusic") "lrclib" else "simpmusic"
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                        BasicText(
                                            text = "Fetch",
                                            style = typography().xxs.semiBold.copy(color = colorPalette().accent),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colorPalette().background2.copy(alpha = 0.9f))
                                                .clickable {
                                                    coroutineScope.launch {
                                                        fetchLyricsFromSource(
                                                            source = "simpmusic",
                                                            allowSimpFallback = false
                                                        )
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            BasicText(
                                text = if (lyricsKaraokeEnabled) "Live lyrics · On" else "Live lyrics · Off",
                                style = typography().xxs.semiBold.copy(
                                    color = if (lyricsKaraokeEnabled) colorPalette().accent else Color.White.copy(alpha = 0.86f)
                                ),
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black.copy(alpha = 0.36f))
                                    .clickable { lyricsKaraokeEnabled = !lyricsKaraokeEnabled }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )

                            BasicText(
                                text = "Share Card",
                                style = typography().xxs.semiBold.copy(
                                    color = if (text.isNullOrBlank()) Color.White.copy(alpha = 0.45f) else colorPalette().accent
                                ),
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black.copy(alpha = 0.36f))
                                    .clickable(enabled = !text.isNullOrBlank()) {
                                        shareSliceStartLine = 0f
                                        showShareCardPreview = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (text?.isNotEmpty() == true) {
                if (isShowingSynchronizedLyrics) {
                    val player = LocalPlayerServiceBinder.current?.player
                        ?: return@AnimatedVisibility
                    fun liveLyricsPositionMs(): Long =
                        binder?.displayedPositionAndDuration?.first
                            ?: player.currentPosition.coerceAtLeast(0L)

                    val synchronizedLyrics = remember(text) {
                        val sentences = LrcLib.Lyrics(text).sentences
                        invalidLrc = sentences.size <= 1
                        SynchronizedLyrics(sentences) {
                            liveLyricsPositionMs() + 100L
                        }
                    }
                    val karaokeWordTimings = remember(text) { parseBetterLyricsWordTimings(text) }
                    val karaokeLineIndexes = remember(synchronizedLyrics.sentences) {
                        var lineIndex = -1
                        synchronizedLyrics.sentences.map { sentence ->
                            if (cleanKaraokeDisplayText(sentence.second).isBlank()) -1 else ++lineIndex
                        }
                    }

                    val lazyListState = rememberLazyListState()
                    var karaokePosition by remember(mediaId, text) { mutableLongStateOf(liveLyricsPositionMs()) }

                    LaunchedEffect(mediaId, text) {
                        lazyListState.scrollToItem(0)
                    }

                    // Keep word fill tied to the live player clock. Scrolling runs in a
                    // separate effect so a long list animation cannot freeze karaoke timing.
                    LaunchedEffect(synchronizedLyrics, player) {
                        while (isActive) {
                            karaokePosition = liveLyricsPositionMs() + 100L
                            synchronizedLyrics.update()
                            // The line still follows playback closely, without waking the UI
                            // forty times a second when lyrics are paused.
                            delay(if (player.isPlaying) 50L else 250L)
                        }
                    }

                    LaunchedEffect(synchronizedLyrics.index, lyricsKaraokeEnabled) {
                        val targetIndex = synchronizedLyrics.index + 1
                        if (targetIndex !in 0 until synchronizedLyrics.sentences.size + 1) {
                            return@LaunchedEffect
                        }

                        try {
                            val viewportHeight = lazyListState.layoutInfo.viewportSize.height
                            val targetOffset = -(viewportHeight * 0.35f).toInt()
                            val distance = kotlin.math.abs(
                                targetIndex - lazyListState.firstVisibleItemIndex
                            )
                            if (distance > 15) {
                                lazyListState.scrollToItem(
                                    (targetIndex - 2).coerceAtLeast(0)
                                )
                            }
                            lazyListState.animateScrollToItem(
                                index = targetIndex,
                                scrollOffset = targetOffset
                            )
                        } catch (e: CancellationException) {
                            if (!isActive) throw e
                        }
                    }

                    var modifierBG = Modifier.verticalFadingEdge()
                    if (showBackgroundLyrics && showlyricsthumbnail) modifierBG =
                        modifierBG.background(colorPalette().accent)

                    LazyColumn(
                        state = lazyListState,
                        userScrollEnabled = true,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = modifierBG
                            .background(
                                if (isDisplayed && !showlyricsthumbnail) if (lyricsBackground == LyricsBackground.Black) Color.Black.copy(0.6f)
                                else if (lyricsBackground == LyricsBackground.White) Color.White.copy(0.4f)
                                else Color.Transparent else Color.Transparent
                            )
                    ) {

                        item(key = "header", contentType = 0) {
                            Spacer(modifier = Modifier.height(thumbnailSize))
                        }
                        itemsIndexed(
                            items = synchronizedLyrics.sentences,
                            key = { index, sentence -> "${sentence.first}:$index" },
                        ) { index, sentence ->
                            val trimmedSentence = cleanKaraokeDisplayText(sentence.second)
                            val translatedText = if (showSecondLine || translateEnabled || romanization != Romanization.Off) {
                                val mutState = remember { mutableStateOf("") }
                                translateLyricsWithRomanization(mutState, trimmedSentence, true, languageDestination)()
                                mutState.value.takeIf { it.isNotBlank() } ?: trimmedSentence
                            } else {
                                trimmedSentence
                            }
                            val karaokeWords = karaokeLineIndexes
                                .getOrNull(index)
                                ?.takeIf { it >= 0 }
                                ?.let(karaokeWordTimings::getOrNull)
                                ?.takeIf { timing ->
                                    timing.words.isNotEmpty() &&
                                        normalizeKaraokeLineText(timing.lineText) == normalizeKaraokeLineText(trimmedSentence)
                                }
                                ?.words
                            val timedKaraokeWords = karaokeWords?.takeIf { translatedText == trimmedSentence }
                            val karaokeLineRelation = when {
                                !lyricsKaraokeEnabled -> 0
                                index < synchronizedLyrics.index -> -1
                                index == synchronizedLyrics.index -> 1
                                else -> 2
                            }
                            val karaokeLineTransition = updateTransition(
                                targetState = karaokeLineRelation,
                                label = "KaraokeLineChange"
                            )
                            val karaokeLineShiftPx = with(LocalDensity.current) { 8.dp.toPx() }
                            val karaokeLineAlpha by karaokeLineTransition.animateFloat(
                                transitionSpec = { tween(360, easing = FastOutSlowInEasing) },
                                label = "KaraokeLineAlpha"
                            ) { relation ->
                                when (relation) {
                                    0, 1 -> 1f
                                    -1 -> 0.40f
                                    else -> 0.58f
                                }
                            }
                            val karaokeLineScale by karaokeLineTransition.animateFloat(
                                transitionSpec = { tween(360, easing = FastOutSlowInEasing) },
                                label = "KaraokeLineScale"
                            ) { relation ->
                                when (relation) {
                                    0 -> 1f
                                    1 -> 1.025f
                                    else -> 0.98f
                                }
                            }
                            val karaokeLineTranslation by karaokeLineTransition.animateFloat(
                                transitionSpec = { tween(360, easing = FastOutSlowInEasing) },
                                label = "KaraokeLineTranslation"
                            ) { relation ->
                                when (relation) {
                                    -1 -> -karaokeLineShiftPx
                                    2 -> karaokeLineShiftPx
                                    else -> 0f
                                }
                            }

                            //Rainbow Shimmer
                            val offset = if (lyricsKaraokeEnabled) {
                                0f
                            } else {
                                val infiniteTransition = rememberInfiniteTransition()
                                val animatedOffset by infiniteTransition.animateFloat(
                                    initialValue = 0f,
                                    targetValue = 1f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(
                                            durationMillis = 10000,
                                            easing = LinearEasing
                                        ),
                                        repeatMode = RepeatMode.Reverse
                                    ), label = ""
                                )
                                animatedOffset
                            }

                            val RainbowColors = listOf(
                                Color.Red,
                                Color.Magenta,
                                Color.Blue,
                                Color.Cyan,
                                Color.Green,
                                Color.Yellow,
                                Color.Red
                            )
                            val RainbowColorsdark = listOf(
                                Color.Black.copy(0.35f).compositeOver(Color.Red),
                                Color.Black.copy(0.35f).compositeOver(Color.Magenta),
                                Color.Black.copy(0.35f).compositeOver(Color.Blue),
                                Color.Black.copy(0.35f).compositeOver(Color.Cyan),
                                Color.Black.copy(0.35f).compositeOver(Color.Green),
                                Color.Black.copy(0.35f).compositeOver(Color.Yellow),
                                Color.Black.copy(0.35f).compositeOver(Color.Red)
                            )
                            val RainbowColors2 = listOf(
                                Color.Red.copy(0.3f),
                                Color.Magenta.copy(0.3f),
                                Color.Blue.copy(0.3f),
                                Color.Cyan.copy(0.3f),
                                Color.Green.copy(0.3f),
                                Color.Yellow.copy(0.3f),
                                Color.Red.copy(0.3f)
                            )
                            val Themegradient =
                                listOf(colorPalette().background2, colorPalette().accent)
                            val Themegradient2 = listOf(
                                colorPalette().background2.copy(0.5f),
                                colorPalette().accent.copy(0.5f)
                            )
                            val oldlyrics =
                                listOf(PureBlackColorPalette.text, PureBlackColorPalette.text)
                            val oldlyrics2 = listOf(
                                PureBlackColorPalette.textDisabled,
                                PureBlackColorPalette.textDisabled
                            )

                            val brushrainbow = remember(offset, synchronizedLyrics.index, showlyricsthumbnail) {
                                object : ShaderBrush() {
                                    override fun createShader(size: Size): Shader {
                                        val widthOffset = size.width * offset
                                        val heightOffset = size.height * offset
                                        return LinearGradientShader(
                                            colors = if (index == synchronizedLyrics.index)
                                                if (showlyricsthumbnail) oldlyrics else RainbowColors
                                            else if (showlyricsthumbnail) oldlyrics2 else RainbowColors2,
                                            from = Offset(widthOffset, heightOffset),
                                            to = Offset(
                                                widthOffset + size.width,
                                                heightOffset + size.height
                                            ),
                                            tileMode = TileMode.Mirror
                                        )
                                    }
                                }
                            }
                            val brushrainbowdark = remember(offset, synchronizedLyrics.index, showlyricsthumbnail) {
                                object : ShaderBrush() {
                                    override fun createShader(size: Size): Shader {
                                        val widthOffset = size.width * offset
                                        val heightOffset = size.height * offset
                                        return LinearGradientShader(
                                            colors = if (index == synchronizedLyrics.index) RainbowColorsdark else RainbowColors2,
                                            from = Offset(widthOffset, heightOffset),
                                            to = Offset(
                                                widthOffset + size.width,
                                                heightOffset + size.height
                                            ),
                                            tileMode = TileMode.Mirror
                                        )
                                    }
                                }
                            }
                            val brushtheme = remember(offset, synchronizedLyrics.index, showlyricsthumbnail) {
                                object : ShaderBrush() {
                                    override fun createShader(size: Size): Shader {
                                        val widthOffset = size.width * offset
                                        val heightOffset = size.height * offset
                                        return LinearGradientShader(
                                            colors = if (index == synchronizedLyrics.index)
                                                if (showlyricsthumbnail) oldlyrics else Themegradient
                                            else if (showlyricsthumbnail) oldlyrics2 else Themegradient2,
                                            from = Offset(widthOffset, heightOffset),
                                            to = Offset(
                                                widthOffset + size.width,
                                                heightOffset + size.height
                                            ),
                                            tileMode = TileMode.Mirror
                                        )
                                    }
                                }
                            }
                            val animateSizeText by animateFloatAsState(
                                targetValue = when {
                                    lyricsKaraokeEnabled -> 1f
                                    index == synchronizedLyrics.index -> 1.05f
                                    else -> 0.85f
                                },
                                animationSpec = tween(
                                    durationMillis = if (lyricsKaraokeEnabled) 0 else 500,
                                    easing = LinearOutSlowInEasing
                                ),
                                label = ""
                            )
                            val animateOpacity by animateFloatAsState(
                                targetValue = when {
                                    lyricsKaraokeEnabled -> 1f
                                    index == synchronizedLyrics.index -> 1f
                                    else -> 0.6f
                                },
                                animationSpec = tween(
                                    durationMillis = if (lyricsKaraokeEnabled) 0 else 500,
                                    easing = LinearOutSlowInEasing
                                ),
                                label = ""
                            )
                            val nextSentenceStart = synchronizedLyrics.sentences
                                .getOrNull(index + 1)
                                ?.first
                                ?: (sentence.first + 4_000L)
                            val timedLineDuration = (nextSentenceStart - sentence.first).coerceAtLeast(600L)
                            val readableLineDuration = (trimmedSentence.length * 85L)
                                .coerceIn(900L, 4_500L)
                            val karaokeLineDuration = timedLineDuration.coerceAtMost(readableLineDuration)
                            val karaokeProgress = if (lyricsKaraokeEnabled && index == synchronizedLyrics.index) {
                                ((karaokePosition - sentence.first).toFloat() / karaokeLineDuration)
                                    .coerceIn(0f, 1f)
                            } else 0f
                            val instrumentalStartMs = when {
                                timedKaraokeWords?.isNotEmpty() == true -> timedKaraokeWords.last().endMs
                                trimmedSentence.isBlank() -> sentence.first
                                else -> null
                            }
                            val instrumentalEndMs = nextSentenceStart - 650L
                            val instrumentalIntervalStart = instrumentalStartMs?.takeIf { startMs ->
                                instrumentalEndMs - startMs > 4_000L
                            }
                            val karaokeBrush = Brush.horizontalGradient(
                                0f to colorPalette().accent,
                                karaokeProgress to colorPalette().accent,
                                (karaokeProgress + 0.015f).coerceAtMost(1f) to colorPalette().textSecondary.copy(alpha = 0.45f),
                                1f to colorPalette().textSecondary.copy(alpha = 0.45f)
                            )
                            // Animate line ownership once per timestamp change. Word fill
                            // continues independently from the live karaoke clock.
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            alpha = karaokeLineAlpha
                                            scaleX = karaokeLineScale
                                            scaleY = karaokeLineScale
                                            translationY = karaokeLineTranslation
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                ////Lyrics Outline Synced
                                if (!showlyricsthumbnail &&
                                    !(lyricsKaraokeEnabled && index == synchronizedLyrics.index && !timedKaraokeWords.isNullOrEmpty())
                                ) {
                                    if (lyricsOutline == LyricsOutline.None) {

                                    } else if ((lyricsOutline == LyricsOutline.White) || (lyricsOutline == LyricsOutline.Black) || (lyricsOutline == LyricsOutline.Thememode))
                                        BasicText(
                                            text = translatedText,
                                            style = TextStyle(
                                                fontWeight = FontWeight.Medium,
                                                color = if (lyricsOutline == LyricsOutline.White) Color.White
                                                else if (lyricsOutline == LyricsOutline.Black) Color.Black
                                                else if (lyricsOutline == LyricsOutline.Thememode)
                                                    if (colorPaletteMode == ColorPaletteMode.Light) Color.White
                                                    else Color.Black
                                                else Color.Transparent,
                                                fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                                else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                                else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                                else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                                else customSize.sp,
                                                textAlign = lyricsAlignment.selected,
                                                drawStyle = Stroke(
                                                    width = if (fontSize == LyricsFontSize.Large)
                                                        if (lyricsOutline == LyricsOutline.White) 6.0f
                                                        else if (lyricsOutline == LyricsOutline.Black) 10.0f
                                                        else if (lyricsOutline == LyricsOutline.Thememode)
                                                            if (colorPaletteMode == ColorPaletteMode.Light) 6.0f
                                                            else 10.0f
                                                        else 0f
                                                    else if (fontSize == LyricsFontSize.Heavy)
                                                        if (lyricsOutline == LyricsOutline.White) 3f
                                                        else if (lyricsOutline == LyricsOutline.Black) 7f
                                                        else if (lyricsOutline == LyricsOutline.Thememode)
                                                            if (colorPaletteMode == ColorPaletteMode.Light) 3f
                                                            else 7f
                                                        else 0f
                                                    else if (fontSize == LyricsFontSize.Medium)
                                                        if (lyricsOutline == LyricsOutline.White) 2f
                                                        else if (lyricsOutline == LyricsOutline.Black) 6f
                                                        else if (lyricsOutline == LyricsOutline.Thememode)
                                                            if (colorPaletteMode == ColorPaletteMode.Light) 2f
                                                            else 6f
                                                        else 0f
                                                    else if (fontSize == LyricsFontSize.Light)
                                                        if (lyricsOutline == LyricsOutline.White) 1.3f
                                                        else if (lyricsOutline == LyricsOutline.Black) 5.3f
                                                        else if (lyricsOutline == LyricsOutline.Thememode)
                                                            if (colorPaletteMode == ColorPaletteMode.Light) 1.3f
                                                            else 5.3f
                                                        else 0f
                                                    else
                                                        if (lyricsOutline == LyricsOutline.White) (customSize/5.6f)
                                                        else if (lyricsOutline == LyricsOutline.Black) (customSize/3.4f)
                                                        else if (lyricsOutline == LyricsOutline.Thememode)
                                                            if (colorPaletteMode == ColorPaletteMode.Light) (customSize/5.6f)
                                                            else (customSize/3.4f)
                                                        else 0f,
                                                    join = StrokeJoin.Round
                                                )
                                            ),
                                            modifier = Modifier
                                                .padding(vertical = 4.dp, horizontal = 32.dp)
                                                .conditional(lyricsSizeAnimate) { padding(vertical = 4.dp) }
                                                .align(if (lyricsAlignment == LyricsAlignment.Left) Alignment.CenterStart else if (lyricsAlignment == LyricsAlignment.Right) Alignment.CenterEnd else Alignment.Center)
                                                .conditional(lyricsSizeAnimate) {
                                                    graphicsLayer {
                                                        transformOrigin =
                                                            if (lyricsAlignment == LyricsAlignment.Center) TransformOrigin(
                                                                0.5f,
                                                                0.5f
                                                            )
                                                            else if (lyricsAlignment == LyricsAlignment.Left) TransformOrigin(
                                                                0f,
                                                                0.5f
                                                            )
                                                            else TransformOrigin(1f, 0.5f)
                                                        scaleY = animateSizeText
                                                        scaleX = animateSizeText
                                                    }
                                                }
                                                .graphicsLayer{
                                                    alpha = animateOpacity
                                                }
                                        )
                                    else if (lyricsOutline == LyricsOutline.Rainbow)
                                        BasicText(
                                            text = translatedText,
                                            style = TextStyle(
                                                textAlign = lyricsAlignment.selected,
                                                brush = if (lightTheme) brushrainbow else brushrainbowdark,
                                                fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                                else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                                else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                                else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                                else customSize.sp,
                                                fontWeight = FontWeight.Medium,
                                                drawStyle = Stroke(
                                                    width = if (fontSize == LyricsFontSize.Large) if (index == synchronizedLyrics.index) 10.0f else 6f
                                                    else if (fontSize == LyricsFontSize.Heavy) if (index == synchronizedLyrics.index) 7f else 5f
                                                    else if (fontSize == LyricsFontSize.Medium) if (index == synchronizedLyrics.index) 6f else 4f
                                                    else if (fontSize == LyricsFontSize.Light) if (index == synchronizedLyrics.index) 5.3f else 3.3f
                                                    else if (index == synchronizedLyrics.index) (customSize/3.4f) else (customSize/5.6f),
                                                    join = StrokeJoin.Round
                                                )
                                            ),
                                            modifier = Modifier
                                                .padding(vertical = 4.dp, horizontal = 32.dp)
                                                .conditional(lyricsSizeAnimate) { padding(vertical = 4.dp) }
                                                .align(if (lyricsAlignment == LyricsAlignment.Left) Alignment.CenterStart else if (lyricsAlignment == LyricsAlignment.Right) Alignment.CenterEnd else Alignment.Center)
                                                .conditional(lyricsSizeAnimate) {
                                                    graphicsLayer {
                                                        transformOrigin =
                                                            if (lyricsAlignment == LyricsAlignment.Center) TransformOrigin(
                                                                0.5f,
                                                                0.5f
                                                            )
                                                            else if (lyricsAlignment == LyricsAlignment.Left) TransformOrigin(
                                                                0f,
                                                                0.5f
                                                            )
                                                            else TransformOrigin(1f, 0.5f)
                                                        scaleY = animateSizeText
                                                        scaleX = animateSizeText
                                                    }
                                                }
                                                .graphicsLayer{
                                                    alpha = animateOpacity
                                                }
                                        )
                                    // Glow is part of the text's own style below. A separate
                                    // white glyph layer flashed before the new line received
                                    // its karaoke color during line changes.
                                }
                                if (lyricsKaraokeEnabled && index == synchronizedLyrics.index && !timedKaraokeWords.isNullOrEmpty()) {
                                    AppleStyleTimedLine(
                                        text = trimmedSentence,
                                        words = timedKaraokeWords.orEmpty(),
                                        positionMs = karaokePosition,
                                        fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                            else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                            else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                            else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                            else customSize.sp,
                                        alignment = lyricsAlignment,
                                        activeColor = colorPalette().accent,
                                        inactiveColor = if (showlyricsthumbnail) PureBlackColorPalette.textDisabled
                                            else colorPalette().textSecondary.copy(alpha = 0.46f),
                                        glowEnabled = lyricsOutline == LyricsOutline.Glow,
                                        onClick = {
                                            if (clickLyricsText) binder?.player?.seekTo(sentence.first)
                                            else onDismiss()
                                        },
                                    )
                                }
                                else if (showlyricsthumbnail) {
                                    BasicText(
                                        text = if (lyricsKaraokeEnabled && index == synchronizedLyrics.index) {
                                            timedKaraokeWords?.let { words ->
                                                wordKaraokeAnnotatedString(
                                                    text = translatedText,
                                                    words = words,
                                                    positionMs = karaokePosition,
                                                    fallbackProgress = karaokeProgress,
                                                    activeColor = colorPalette().accent,
                                                    inactiveColor = PureBlackColorPalette.textDisabled
                                                )
                                            } ?: karaokeAnnotatedString(
                                                text = translatedText,
                                                progress = karaokeProgress,
                                                activeColor = colorPalette().accent,
                                                inactiveColor = PureBlackColorPalette.textDisabled
                                            )
                                        } else {
                                            AnnotatedString(translatedText)
                                        },
                                        style = TextStyle(
                                            fontWeight = if (lyricsKaraokeEnabled && index == synchronizedLyrics.index) FontWeight.Bold else FontWeight.Medium,
                                            color = if (lyricsKaraokeEnabled && index == synchronizedLyrics.index) {
                                                Color.Unspecified
                                            } else if (index == synchronizedLyrics.index) PureBlackColorPalette.text else PureBlackColorPalette.textDisabled,
                                            fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                                       else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                                       else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                                       else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                                       else customSize.sp,
                                            textAlign = lyricsAlignment.selected,
                                        ),
                                        modifier = Modifier
                                            .padding(vertical = 4.dp, horizontal = 32.dp)
                                            .align(if (lyricsAlignment == LyricsAlignment.Left) Alignment.CenterStart else if (lyricsAlignment == LyricsAlignment.Right) Alignment.CenterEnd else Alignment.Center)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = if (clickLyricsText) ripple(true) else null,
                                                onClick = {
                                                    if (clickLyricsText)
                                                        binder?.player?.seekTo(sentence.first)
                                                    else onDismiss()
                                                }
                                            )
                                    )
                                }
                                else if ((lyricsColor == LyricsColor.White) || (lyricsColor == LyricsColor.Black) || (lyricsColor == LyricsColor.Accent) || (lyricsColor == LyricsColor.Thememode)) {
                                    BasicText(
                                        text = if (lyricsKaraokeEnabled && index == synchronizedLyrics.index) {
                                            timedKaraokeWords?.let { words ->
                                                wordKaraokeAnnotatedString(
                                                    text = translatedText,
                                                    words = words,
                                                    positionMs = karaokePosition,
                                                    fallbackProgress = karaokeProgress,
                                                    activeColor = colorPalette().accent,
                                                    inactiveColor = colorPalette().textSecondary.copy(alpha = 0.46f),
                                                    glowEnabled = lyricsOutline == LyricsOutline.Glow,
                                                )
                                            } ?: karaokeAnnotatedString(
                                                text = translatedText,
                                                progress = karaokeProgress,
                                                activeColor = colorPalette().accent,
                                                inactiveColor = colorPalette().textSecondary.copy(alpha = 0.46f),
                                                glowEnabled = lyricsOutline == LyricsOutline.Glow,
                                            )
                                        } else {
                                            AnnotatedString(translatedText)
                                        },
                                        style = TextStyle(
                                            fontWeight = if (lyricsKaraokeEnabled && index == synchronizedLyrics.index) FontWeight.Bold else FontWeight.Medium,
                                            color = if (lyricsKaraokeEnabled && index == synchronizedLyrics.index) Color.Unspecified
                                            else if (lyricsColor == LyricsColor.White) Color.White
                                            else if (lyricsColor == LyricsColor.Black) Color.Black
                                            else if (lyricsColor == LyricsColor.Thememode) colorPalette().text
                                            else colorPalette().accent,
                                            fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                            else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                            else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                            else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                            else customSize.sp,
                                            textAlign = lyricsAlignment.selected,
                                            shadow = if (lyricsOutline == LyricsOutline.Glow &&
                                                !lyricsKaraokeEnabled && index == synchronizedLyrics.index
                                            ) Shadow(
                                                color = when (lyricsColor) {
                                                    LyricsColor.White -> Color.White
                                                    LyricsColor.Black -> Color.Black
                                                    LyricsColor.Thememode -> colorPalette().text
                                                    else -> colorPalette().accent
                                                }.copy(alpha = 0.5f),
                                                offset = Offset.Zero,
                                                blurRadius = 12f,
                                            ) else null,
                                        ),
                                        modifier = Modifier
                                            .padding(vertical = 4.dp, horizontal = 32.dp)
                                            .conditional(lyricsSizeAnimate) { padding(vertical = 4.dp) }
                                            .align(if (lyricsAlignment == LyricsAlignment.Left) Alignment.CenterStart else if (lyricsAlignment == LyricsAlignment.Right) Alignment.CenterEnd else Alignment.Center)
                                            .conditional(lyricsSizeAnimate) {
                                                graphicsLayer {
                                                    transformOrigin =
                                                        if (lyricsAlignment == LyricsAlignment.Center) TransformOrigin(
                                                            0.5f,
                                                            0.5f
                                                        )
                                                        else if (lyricsAlignment == LyricsAlignment.Left) TransformOrigin(
                                                            0f,
                                                            0.5f
                                                        )
                                                        else TransformOrigin(1f, 0.5f)
                                                    scaleY = animateSizeText
                                                    scaleX = animateSizeText
                                                }
                                            }
                                            .graphicsLayer{
                                                alpha = animateOpacity
                                            }
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = if (clickLyricsText) ripple(true) else null,
                                                onClick = {
                                                    if (clickLyricsText)
                                                        binder?.player?.seekTo(sentence.first)
                                                    else onDismiss()
                                                }
                                            )
                                            .background(
                                                if (index == synchronizedLyrics.index) if (lyricsHighlight == LyricsHighlight.White) Color.White.copy(
                                                    0.5f
                                                ) else if (lyricsHighlight == LyricsHighlight.Black) Color.Black.copy(
                                                    0.5f
                                                ) else Color.Transparent else Color.Transparent,
                                                RoundedCornerShape(6.dp)
                                            )
                                            .conditional(lyricsHighlight != LyricsHighlight.None) { fillMaxWidth() }
                                    )
                                }
                                else
                                    BasicText(
                                        text = if (lyricsKaraokeEnabled && index == synchronizedLyrics.index) {
                                            timedKaraokeWords?.let { words ->
                                                wordKaraokeAnnotatedString(
                                                    text = translatedText,
                                                    words = words,
                                                    positionMs = karaokePosition,
                                                    fallbackProgress = karaokeProgress,
                                                    activeColor = colorPalette().accent,
                                                    inactiveColor = colorPalette().textSecondary.copy(alpha = 0.46f)
                                                )
                                            } ?: karaokeAnnotatedString(
                                                text = translatedText,
                                                progress = karaokeProgress,
                                                activeColor = colorPalette().accent,
                                                inactiveColor = colorPalette().textSecondary.copy(alpha = 0.46f)
                                            )
                                        } else {
                                            AnnotatedString(translatedText)
                                        },
                                        style = TextStyle(
                                            brush = if (lyricsKaraokeEnabled && index == synchronizedLyrics.index) {
                                                null
                                            } else if (lightTheme) {
                                                brushrainbow
                                            } else {
                                                brushrainbowdark
                                            },
                                            fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                                       else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                                       else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                                       else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                                       else customSize.sp,
                                            fontWeight = FontWeight.Medium,
                                            textAlign = lyricsAlignment.selected
                                        ),
                                        modifier = Modifier
                                            .padding(vertical = 4.dp, horizontal = 32.dp)
                                            .conditional(lyricsSizeAnimate){padding(vertical = 4.dp)}
                                            .align(if (lyricsAlignment == LyricsAlignment.Left) Alignment.CenterStart else if (lyricsAlignment == LyricsAlignment.Right) Alignment.CenterEnd else Alignment.Center)
                                            .conditional(lyricsSizeAnimate){
                                                graphicsLayer {
                                                    transformOrigin = if (lyricsAlignment == LyricsAlignment.Center) TransformOrigin(0.5f,0.5f)
                                                    else if (lyricsAlignment == LyricsAlignment.Left) TransformOrigin(0f,0.5f)
                                                    else TransformOrigin(1f,0.5f)
                                                    scaleY = if (lyricsKaraokeEnabled) 1f else if (index == synchronizedLyrics.index) 1.1f else 0.9f
                                                    scaleX = if (lyricsKaraokeEnabled) 1f else if (index == synchronizedLyrics.index) 1.1f else 0.9f
                                                }
                                            }
                                            .graphicsLayer{
                                                alpha = animateOpacity
                                            }
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = if (clickLyricsText) ripple(true) else null,
                                                onClick = {
                                                    if (clickLyricsText)
                                                        binder?.player?.seekTo(sentence.first)
                                                    else onDismiss()
                                                }
                                            )
                                    )
                                /*else
                                  BasicText(
                                     text = translatedText,
                                     style = TextStyle(
                                         brush = brushtheme
                                     ).merge(when (fontSize) {
                                         LyricsFontSize.Light ->
                                             typography().m.center.medium.color(
                                                 if (index == synchronizedLyrics.index) PureBlackColorPalette.text
                                                 else colorPalette().text.copy(0.6f)
                                             )
                                         LyricsFontSize.Medium ->
                                             typography().l.center.medium.color(
                                                 if (index == synchronizedLyrics.index) PureBlackColorPalette.text
                                                 else colorPalette().text.copy(0.6f)
                                             )
                                         LyricsFontSize.Heavy ->
                                             typography().xl.center.medium.color(
                                                 if (index == synchronizedLyrics.index) PureBlackColorPalette.text
                                                 else colorPalette().text.copy(0.6f)
                                             )
                                         LyricsFontSize.Large ->
                                             typography().xlxl.center.medium.color(
                                                 if (index == synchronizedLyrics.index) PureBlackColorPalette.text
                                                 else colorPalette().text.copy(0.6f)
                                             )
                                     },
                                     ),
                                     modifier = Modifier
                                         .padding(vertical = 4.dp, horizontal = 32.dp)
                                         .clickable {
                                             if (enableClick)
                                                 binder?.player?.seekTo(sentence.first)
                                         }
                                 )*/

                                }
                                instrumentalIntervalStart?.let { startMs ->
                                    KaraokeInstrumentalInterval(
                                        startMs = startMs,
                                        endMs = instrumentalEndMs,
                                        positionMs = karaokePosition,
                                        color = colorPalette().accent,
                                    )
                                }
                            }
                        }
                        item(key = "footer", contentType = 0) {
                            Spacer(modifier = Modifier.height(thumbnailSize))
                        }
                    }
                } else {
                    var translatedText by remember { mutableStateOf("") }
                    if (showSecondLine || translateEnabled || romanization != Romanization.Off) {
                        val mutState = remember { mutableStateOf("") }
                        translateLyricsWithRomanization(mutState, text, false, languageDestination)()
                        translatedText = mutState.value.takeIf { it.isNotBlank() } ?: text
                    } else {
                        translatedText = text
                    }

                    Column(
                        modifier = Modifier
                            .verticalFadingEdge()
                            .background(
                                if (isDisplayed && !showlyricsthumbnail) if (lyricsBackground == LyricsBackground.Black) Color.Black.copy(
                                    0.4f
                                ) else if (lyricsBackground == LyricsBackground.White) Color.White.copy(
                                    0.4f
                                ) else Color.Transparent else Color.Transparent
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .verticalFadingEdge()
                                .verticalScroll(rememberScrollState())
                                .fillMaxWidth()
                                .padding(vertical = size / 4, horizontal = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            //Rainbow Shimmer
                            val infiniteTransition = rememberInfiniteTransition()

                            val offset by infiniteTransition.animateFloat(
                                initialValue = 0f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(
                                        durationMillis = 10000,
                                        easing = LinearEasing
                                    ),
                                    repeatMode = RepeatMode.Reverse
                                ), label = ""
                            )

                            val RainbowColors = listOf(
                                Color.Red,
                                Color.Magenta,
                                Color.Blue,
                                Color.Cyan,
                                Color.Green,
                                Color.Yellow,
                                Color.Red
                            )
                            val RainbowColorsdark = listOf(
                                Color.Black.copy(0.35f).compositeOver(Color.Red),
                                Color.Black.copy(0.35f).compositeOver(Color.Magenta),
                                Color.Black.copy(0.35f).compositeOver(Color.Blue),
                                Color.Black.copy(0.35f).compositeOver(Color.Cyan),
                                Color.Black.copy(0.35f).compositeOver(Color.Green),
                                Color.Black.copy(0.35f).compositeOver(Color.Yellow),
                                Color.Black.copy(0.35f).compositeOver(Color.Red)
                            )

                            val brushrainbow = remember(offset) {
                                object : ShaderBrush() {
                                    override fun createShader(size: Size): Shader {
                                        val widthOffset = size.width * offset
                                        val heightOffset = size.height * offset
                                        return LinearGradientShader(
                                            colors = RainbowColors,
                                            from = Offset(widthOffset, heightOffset),
                                            to = Offset(
                                                widthOffset + size.width,
                                                heightOffset + size.height
                                            ),
                                            tileMode = TileMode.Mirror
                                        )
                                    }
                                }
                            }
                            val brushrainbowdark = remember(offset) {
                                object : ShaderBrush() {
                                    override fun createShader(size: Size): Shader {
                                        val widthOffset = size.width * offset
                                        val heightOffset = size.height * offset
                                        return LinearGradientShader(
                                            colors = RainbowColorsdark,
                                            from = Offset(widthOffset, heightOffset),
                                            to = Offset(
                                                widthOffset + size.width,
                                                heightOffset + size.height
                                            ),
                                            tileMode = TileMode.Mirror
                                        )
                                    }
                                }
                            }

                            if (!showlyricsthumbnail) {
                                if ((lyricsOutline == LyricsOutline.None) || (lyricsOutline == LyricsOutline.Glow)) {

                                } else if (lyricsOutline == LyricsOutline.Thememode || (lyricsOutline == LyricsOutline.White) || (lyricsOutline == LyricsOutline.Black))
                                    BasicText(
                                        text = translatedText,
                                        style = TextStyle(
                                            textAlign = lyricsAlignment.selected,
                                            fontWeight = FontWeight.Medium,
                                            color = if (lyricsOutline == LyricsOutline.White) Color.White
                                            else if (lyricsOutline == LyricsOutline.Black) Color.Black
                                            else if (lyricsOutline == LyricsOutline.Thememode)
                                                if (colorPaletteMode == ColorPaletteMode.Light) Color.White
                                                else Color.Black
                                            else Color.Transparent,
                                            fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                            else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                            else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                            else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                            else customSize.sp,
                                            drawStyle = Stroke(
                                                width = if (fontSize == LyricsFontSize.Large)
                                                    if (lyricsOutline == LyricsOutline.White) 6.0f
                                                    else if (lyricsOutline == LyricsOutline.Black) 10.0f
                                                    else if (lyricsOutline == LyricsOutline.Thememode)
                                                        if (colorPaletteMode == ColorPaletteMode.Light) 6.0f
                                                        else 10.0f
                                                    else 0f
                                                else if (fontSize == LyricsFontSize.Heavy)
                                                    if (lyricsOutline == LyricsOutline.White) 3f
                                                    else if (lyricsOutline == LyricsOutline.Black) 7f
                                                    else if (lyricsOutline == LyricsOutline.Thememode)
                                                        if (colorPaletteMode == ColorPaletteMode.Light) 3f
                                                        else 7f
                                                    else 0f
                                                else if (fontSize == LyricsFontSize.Medium)
                                                    if (lyricsOutline == LyricsOutline.White) 2f
                                                    else if (lyricsOutline == LyricsOutline.Black) 6f
                                                    else if (lyricsOutline == LyricsOutline.Thememode)
                                                        if (colorPaletteMode == ColorPaletteMode.Light) 2f
                                                        else 6f
                                                    else 0f
                                                else if (fontSize == LyricsFontSize.Light)
                                                    if (lyricsOutline == LyricsOutline.White) 1.3f
                                                    else if (lyricsOutline == LyricsOutline.Black) 5.3f
                                                    else if (lyricsOutline == LyricsOutline.Thememode)
                                                        if (colorPaletteMode == ColorPaletteMode.Light) 1.3f
                                                        else 5.3f
                                                    else 0f
                                                else
                                                    if (lyricsOutline == LyricsOutline.White) (customSize/5.6f)
                                                    else if (lyricsOutline == LyricsOutline.Black) (customSize/3.4f)
                                                    else if (lyricsOutline == LyricsOutline.Thememode)
                                                        if (colorPaletteMode == ColorPaletteMode.Light) (customSize/5.6f)
                                                        else (customSize/3.4f)
                                                    else 0f,
                                                join = StrokeJoin.Round
                                            )
                                        ),
                                        modifier = Modifier
                                            .align(if (lyricsAlignment == LyricsAlignment.Left) Alignment.CenterStart else if (lyricsAlignment == LyricsAlignment.Right) Alignment.CenterEnd else Alignment.Center)
                                    )
                                else
                                    BasicText(
                                        text = translatedText,
                                        style = TextStyle(
                                            textAlign = lyricsAlignment.selected,
                                            brush = if (lightTheme) brushrainbow else brushrainbowdark,
                                            fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                            else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                            else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                            else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                            else customSize.sp,
                                            fontWeight = FontWeight.Medium,
                                            drawStyle = Stroke(
                                                width = if (fontSize == LyricsFontSize.Large) 10f
                                                else if (fontSize == LyricsFontSize.Heavy) 7f
                                                else if (fontSize == LyricsFontSize.Medium) 6f
                                                else if (fontSize == LyricsFontSize.Light) 5.3f
                                                else (customSize/3.4f),
                                                join = StrokeJoin.Round
                                            )
                                        ),
                                        modifier = Modifier
                                            .align(if (lyricsAlignment == LyricsAlignment.Left) Alignment.CenterStart else if (lyricsAlignment == LyricsAlignment.Right) Alignment.CenterEnd else Alignment.Center)
                                    )
                            }

                            if (showlyricsthumbnail) {
                                BasicText(
                                    text = translatedText,
                                    style = TextStyle(
                                        fontWeight = FontWeight.Medium,
                                        color = PureBlackColorPalette.text,
                                        fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                        else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                        else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                        else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                        else customSize.sp,
                                        textAlign = lyricsAlignment.selected,
                                    ),
                                    modifier = Modifier
                                        .align(if (lyricsAlignment == LyricsAlignment.Left) Alignment.CenterStart else if (lyricsAlignment == LyricsAlignment.Right) Alignment.CenterEnd else Alignment.Center)
                                )
                            }
                            else if ((lyricsColor == LyricsColor.Thememode) || (lyricsColor == LyricsColor.White) || (lyricsColor == LyricsColor.Black) || (lyricsColor == LyricsColor.Accent))
                                BasicText(
                                    text = translatedText,
                                    style = TextStyle (
                                        fontWeight = FontWeight.Medium,
                                        color = if (lyricsColor == LyricsColor.White) Color.White
                                                else if (lyricsColor == LyricsColor.Black) Color.Black
                                                else if (lyricsColor == LyricsColor.Thememode) colorPalette().text
                                                else colorPalette().accent,
                                        fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                                   else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                                   else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                                   else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                                   else customSize.sp,
                                        textAlign = lyricsAlignment.selected,
                                    ),
                                    modifier = Modifier
                                        .align(if (lyricsAlignment == LyricsAlignment.Left) Alignment.CenterStart else if (lyricsAlignment == LyricsAlignment.Right) Alignment.CenterEnd else Alignment.Center)
                                )
                            else
                                BasicText(
                                    text = translatedText,
                                    style = TextStyle(
                                        brush = if (lightTheme) brushrainbow else brushrainbowdark,
                                        fontSize = if (fontSize == LyricsFontSize.Light) typography().m.fontSize
                                                   else if (fontSize == LyricsFontSize.Medium) typography().l.fontSize
                                                   else if (fontSize == LyricsFontSize.Heavy) typography().xl.fontSize
                                                   else if (fontSize == LyricsFontSize.Large) typography().xlxl.fontSize
                                                   else customSize.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = lyricsAlignment.selected
                                    ),
                                    modifier = Modifier
                                        .align(if (lyricsAlignment == LyricsAlignment.Left) Alignment.CenterStart else if (lyricsAlignment == LyricsAlignment.Right) Alignment.CenterEnd else Alignment.Center)
                                )
                            //Lyrics Outline Non Synced
                        }
                    }
                }
            }

            if (text == null && !isError) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .shimmer()
                ) {
                    repeat(4) {
                        TextPlaceholder(
                            color = colorPalette().onOverlayShimmer,
                            modifier = Modifier
                                .alpha(1f - it * 0.1f)
                        )
                    }
                }
            }

            /**********/
            if (trailingContent != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.4f)
                ) {
                    trailingContent()
                }
            }
            /*********/

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(if (trailingContent == null) 0.30f else 0.22f)
            ) {
                if (isLandscape && !showlyricsthumbnail)
                    IconButton(
                        icon = R.drawable.chevron_back,
                        color = colorPalette().accent,
                        enabled = true,
                        onClick = onDismiss,
                        modifier = Modifier
                            .padding(all = 8.dp)
                            .align(Alignment.BottomStart)
                            .size(30.dp)
                    )

                if (showlyricsthumbnail)
                    IconButton(
                        icon = R.drawable.text,
                        color = DefaultDarkColorPalette.text,
                        enabled = true,
                        onClick = {
                            menuState.display {
                                Menu {
                                    MenuEntry(
                                        icon = R.drawable.text,
                                        text = stringResource(R.string.light),
                                        secondaryText = "",
                                        onClick = {
                                            menuState.hide()
                                            fontSize = LyricsFontSize.Light
                                        }
                                    )
                                    MenuEntry(
                                        icon = R.drawable.text,
                                        text = stringResource(R.string.medium),
                                        secondaryText = "",
                                        onClick = {
                                            menuState.hide()
                                            fontSize = LyricsFontSize.Medium
                                        }
                                    )
                                    MenuEntry(
                                        icon = R.drawable.text,
                                        text = stringResource(R.string.heavy),
                                        secondaryText = "",
                                        onClick = {
                                            menuState.hide()
                                            fontSize = LyricsFontSize.Heavy
                                        }
                                    )
                                    MenuEntry(
                                        icon = R.drawable.text,
                                        text = stringResource(R.string.large),
                                        secondaryText = "",
                                        onClick = {
                                            menuState.hide()
                                            fontSize = LyricsFontSize.Large
                                        }
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .padding(all = 8.dp)
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                    )
            }
            if (!showlyricsthumbnail && isDisplayed && isLandscape && landscapeControls) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent,if (lightTheme) Color.White.copy(0.5f) else Color.Black.copy(0.5f)),
                                startY = 0f,
                                endY = POSITIVE_INFINITY
                            ),
                        )
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ){
                    Image(
                        painter = painterResource(R.drawable.play_skip_back),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colorPalette().text),
                        modifier = Modifier
                            .clickable(
                                indication = ripple(bounded = false),
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = {
                                    binder?.playPreviousOrReplay()
                                    if (effectRotationEnabled) isRotated = !isRotated
                                }
                            )
                            .rotate(rotationAngle)
                            .padding(horizontal = 15.dp)
                            .size(30.dp)

                    )
                    Box {
                        Box(modifier = Modifier
                            .align(Alignment.Center)
                            .size(45.dp)
                            .background(colorPalette().accent, RoundedCornerShape(15.dp))
                        ){}
                        Image(
                            painter = painterResource(if (binder?.player?.isPlaying == true) R.drawable.pause else R.drawable.play),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(if (colorPaletteName == ColorPaletteName.PureBlack) Color.Black else colorPalette().text),
                            modifier = Modifier
                                .clickable(
                                    indication = ripple(bounded = false),
                                    interactionSource = remember { MutableInteractionSource() },
                                    onClick = {
                                        if (binder?.player?.isPlaying == true) {
                                            binder.gracefulPause()
                                        } else {
                                            binder?.player?.play()
                                        }
                                    },
                                )
                                .align(Alignment.Center)
                                .rotate(rotationAngle)
                                .padding(horizontal = 15.dp)
                                .size(36.dp)

                        )
                    }
                    Image(
                        painter = painterResource(R.drawable.play_skip_forward),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colorPalette().text),
                        modifier = Modifier
                            .clickable(
                                indication = ripple(bounded = false),
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = {
                                    binder?.player?.playNext()
                                    if (effectRotationEnabled) isRotated = !isRotated
                                }
                            )
                            .rotate(rotationAngle)
                            .padding(horizontal = 15.dp)
                            .size(30.dp)

                    )
                }

            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxWidth(0.2f)
            ) {


                if (showlyricsthumbnail)
                    IconButton(
                        icon = R.drawable.translate,
                        color = if (translateEnabled == true) colorPalette().text else colorPalette().textDisabled,
                        enabled = true,
                        onClick = {
                            translateEnabled = !translateEnabled
                            if (translateEnabled) showLanguagesList = true
                        },
                        modifier = Modifier
                            //.padding(horizontal = 8.dp)
                            .padding(bottom = 10.dp)
                            .align(Alignment.BottomStart)
                            .size(24.dp)
                    )


                Image(
                    painter = painterResource(R.drawable.ellipsis_vertical),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(DefaultDarkColorPalette.text),
                    modifier = Modifier
                        .padding(all = 4.dp)
                        .clickable(
                            indication = ripple(bounded = false),
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {
                                menuState.display {
                                    Menu {
                                        if (isLandscape && !showlyricsthumbnail){
                                            MenuEntry(
                                                icon = if (landscapeControls) R.drawable.checkmark else R.drawable.play,
                                                text = stringResource(R.string.toggle_controls_landscape),
                                                enabled = true,
                                                onClick = {
                                                    menuState.hide()
                                                    landscapeControls = !landscapeControls
                                                }
                                            )
                                        }
                                        MenuEntry(
                                            icon = R.drawable.text,
                                            enabled = true,
                                            text = stringResource(R.string.lyricsalignment),
                                            onClick = {
                                                menuState.display {
                                                    Menu {
                                                        MenuEntry(
                                                            icon = R.drawable.arrow_left,
                                                            text = stringResource(R.string.direction_left),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                lyricsAlignment = LyricsAlignment.Left
                                                            }
                                                        )
                                                        MenuEntry(
                                                            icon = R.drawable.arrow_down,
                                                            text = stringResource(R.string.center),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                lyricsAlignment = LyricsAlignment.Center
                                                            }
                                                        )
                                                        MenuEntry(
                                                            icon = R.drawable.arrow_right,
                                                            text = stringResource(R.string.direction_right),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                lyricsAlignment = LyricsAlignment.Right
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        )

                                        if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.text,
                                                enabled = true,
                                                text = stringResource(R.string.lyrics_size),
                                                onClick = {
                                                    menuState.display {
                                                        Menu {
                                                            MenuEntry(
                                                                icon = R.drawable.text,
                                                                text = stringResource(R.string.light),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    fontSize = LyricsFontSize.Light
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.text,
                                                                text = stringResource(R.string.medium),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    fontSize = LyricsFontSize.Medium
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.text,
                                                                text = stringResource(R.string.heavy),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    fontSize = LyricsFontSize.Heavy
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.text,
                                                                text = stringResource(R.string.large),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    fontSize = LyricsFontSize.Large
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.text,
                                                                text = stringResource(R.string.custom),
                                                                secondaryText = stringResource(R.string.lyricsSizeSecondary),
                                                                onClick = {
                                                                    menuState.hide()
                                                                    fontSize = LyricsFontSize.Custom
                                                                },
                                                                onLongClick = {showLyricsSizeDialog = !showLyricsSizeDialog},
                                                            )
                                                        }
                                                    }
                                                }
                                            )
                                        if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.droplet,
                                                enabled = true,
                                                text = stringResource(R.string.lyricscolor),
                                                onClick = {
                                                    menuState.display {
                                                        Menu {
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.theme),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsColor =
                                                                        LyricsColor.Thememode
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.white),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsColor =
                                                                        LyricsColor.White
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.black),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsColor =
                                                                        LyricsColor.Black
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.accent),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsColor = LyricsColor.Accent
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.fluidrainbow),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsColor =
                                                                        LyricsColor.FluidRainbow
                                                                }
                                                            )
                                                            /*MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.fluidtheme),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsColor = LyricsColor.FluidTheme
                                                                }
                                                            )*/
                                                        }
                                                    }
                                                }
                                            )
                                        if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.horizontal_bold_line,
                                                enabled = true,
                                                text = stringResource(R.string.lyricsoutline),
                                                onClick = {
                                                    menuState.display {
                                                        Menu {
                                                            MenuEntry(
                                                                icon = R.drawable.close,
                                                                text = stringResource(R.string.none),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsOutline =
                                                                        LyricsOutline.None
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_bold_line,
                                                                text = stringResource(R.string.theme),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsOutline =
                                                                        LyricsOutline.Thememode
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_bold_line,
                                                                text = stringResource(R.string.white),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsOutline =
                                                                        LyricsOutline.White
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_bold_line,
                                                                text = stringResource(R.string.black),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsOutline =
                                                                        LyricsOutline.Black
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.fluidrainbow),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsOutline =
                                                                        LyricsOutline.Rainbow
                                                                }
                                                            )
                                                            if (isShowingSynchronizedLyrics) {
                                                                MenuEntry(
                                                                    icon = R.drawable.droplet,
                                                                    text = stringResource(R.string.glow),
                                                                    secondaryText = "",
                                                                    onClick = {
                                                                        menuState.hide()
                                                                        lyricsOutline =
                                                                            LyricsOutline.Glow
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            )

                                        //if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.translate,
                                                text = stringResource(R.string.translate_to, otherLanguageApp),
                                                enabled = true,
                                                onClick = {
                                                    menuState.hide()
                                                    translateEnabled = true
                                                }
                                            )
                                        MenuEntry(
                                            icon = R.drawable.translate,
                                            text = stringResource(R.string.translate_to_other_language),
                                            enabled = true,
                                            onClick = {
                                                menuState.hide()
                                                showLanguagesList = true
                                            }
                                        )

                                        MenuEntry(
                                            icon = if (romanization == Romanization.Original || romanization == Romanization.Translated || romanization == Romanization.Both) R.drawable.checkmark else R.drawable.text,
                                            enabled = true,
                                            text = stringResource(R.string.toggle_romanization),
                                            onClick = {
                                                menuState.display {
                                                    Menu {
                                                        MenuEntry(
                                                            icon = if (romanization == Romanization.Off) R.drawable.checkmark else R.drawable.text,
                                                            text = stringResource(R.string.turn_off),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                romanization =
                                                                    Romanization.Off
                                                            }
                                                        )
                                                        MenuEntry(
                                                            icon = if (romanization == Romanization.Original || (romanization == Romanization.Both && !showSecondLine)) R.drawable.checkmark else R.drawable.text,
                                                            text = stringResource(R.string.original_lyrics),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                romanization =
                                                                    Romanization.Original
                                                            }
                                                        )
                                                        MenuEntry(
                                                            icon = if (romanization == Romanization.Translated) R.drawable.checkmark else R.drawable.text,
                                                            text = stringResource(R.string.translated_lyrics),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                romanization =
                                                                    Romanization.Translated
                                                            }
                                                        )
                                                        if (showSecondLine) {
                                                            MenuEntry(
                                                                icon = if (romanization == Romanization.Both) R.drawable.checkmark else R.drawable.text,
                                                                text = stringResource(R.string.both),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    romanization =
                                                                        Romanization.Both
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                        MenuEntry(
                                            icon = if (showSecondLine) R.drawable.checkmark else R.drawable.close,
                                            text = stringResource(R.string.showsecondline),
                                            enabled = true,
                                            onClick = {
                                                menuState.hide()
                                                showSecondLine = !showSecondLine
                                            }
                                        )

                                        if (!showlyricsthumbnail && isShowingSynchronizedLyrics) {
                                            MenuEntry(
                                                icon = if (lyricsKaraokeEnabled) R.drawable.checkmark else R.drawable.text,
                                                text = stringResource(R.string.karaoke_animation),
                                                secondaryText = stringResource(R.string.karaoke_animation_description),
                                                enabled = true,
                                                onClick = {
                                                    menuState.hide()
                                                    lyricsKaraokeEnabled = !lyricsKaraokeEnabled
                                                }
                                            )
                                            MenuEntry(
                                                icon = if (lyricsSizeAnimate) R.drawable.checkmark else R.drawable.close,
                                                text = stringResource(R.string.lyricsanimate),
                                                enabled = true,
                                                onClick = {
                                                    menuState.hide()
                                                    lyricsSizeAnimate = !lyricsSizeAnimate
                                                }
                                            )
                                        }

                                        if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.horizontal_bold_line_rounded,
                                                enabled = true,
                                                text = stringResource(R.string.highlight),
                                                onClick = {
                                                    menuState.display {
                                                        Menu {
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_straight_line,
                                                                text = stringResource(R.string.none),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsHighlight =
                                                                        LyricsHighlight.None
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_straight_line,
                                                                text = stringResource(R.string.white),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsHighlight =
                                                                        LyricsHighlight.White
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_straight_line,
                                                                text = stringResource(R.string.black),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsHighlight =
                                                                        LyricsHighlight.Black
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            )

                                        if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.droplet,
                                                enabled = true,
                                                text = stringResource(R.string.lyricsbackground),
                                                onClick = {
                                                    menuState.display {
                                                        Menu {
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.none),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsBackground =
                                                                        LyricsBackground.None
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.white),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsBackground =
                                                                        LyricsBackground.White
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.black),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsBackground =
                                                                        LyricsBackground.Black
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            )

                                        MenuEntry(
                                            icon = R.drawable.time,
                                            text = stringResource(R.string.show) + " ${
                                                if (isShowingSynchronizedLyrics) stringResource(
                                                    R.string.unsynchronized_lyrics
                                                ) else stringResource(R.string.synchronized_lyrics)
                                            }",
                                            secondaryText = if (isShowingSynchronizedLyrics) null else stringResource(
                                                R.string.provided_by
                                            ) + " kugou.com and LrcLib.net",
                                            onClick = {
                                                menuState.hide()
                                                userSelectedLyricsMode = true
                                                isShowingSynchronizedLyrics =
                                                    !isShowingSynchronizedLyrics
                                                preferredSynchronizedLyrics = isShowingSynchronizedLyrics
                                            }
                                        )

                                        MenuEntry(
                                            icon = R.drawable.title_edit,
                                            text = stringResource(R.string.edit_lyrics),
                                            onClick = {
                                                menuState.hide()
                                                isEditing = true
                                            }
                                        )

                                        MenuEntry(
                                            icon = R.drawable.copy,
                                            text = stringResource(R.string.copy_lyrics),
                                            onClick = {
                                                menuState.hide()
                                                copyToClipboard = true
                                            }
                                        )

                                        MenuEntry(
                                            icon = R.drawable.share_social,
                                            text = "Share lyrics card",
                                            enabled = !text.isNullOrBlank(),
                                            onClick = {
                                                menuState.hide()
                                                shareSliceStartLine = 0f
                                                showShareCardPreview = true
                                            }
                                        )

                                        MenuEntry(
                                            icon = R.drawable.search,
                                            text = stringResource(R.string.search_lyrics_online),
                                            onClick = {
                                                menuState.hide()
                                                val mediaMetadata = mediaMetadataProvider()

                                                try {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_WEB_SEARCH).apply {
                                                            putExtra(
                                                                SearchManager.QUERY,
                                                                "${cleanPrefix(mediaMetadata.title.toString())} ${mediaMetadata.artist} lyrics"
                                                            )
                                                        }
                                                    )
                                                } catch (e: ActivityNotFoundException) {
                                                    Toaster.e( R.string.info_not_find_app_browse_internet )
                                                }
                                            }
                                        )

                                        MenuEntry(
                                            icon = R.drawable.sync,
                                            text = stringResource(R.string.fetch_lyrics_again),
                                            enabled = lyrics != null,
                                            onClick = {
                                                menuState.hide()
                                                Database.asyncTransaction {
                                                    ensureSongInserted()
                                                    lyricsTable.upsert(
                                                        Lyrics(
                                                            songId = mediaId,
                                                            fixed = if (isShowingSynchronizedLyrics) lyrics?.fixed else null,
                                                            synced = if (isShowingSynchronizedLyrics) null else lyrics?.synced,
                                                        )
                                                    )
                                                }
                                            }
                                        )

                                        if (isShowingSynchronizedLyrics) {
                                            MenuEntry(
                                                icon = R.drawable.sync,
                                                text = stringResource(R.string.pick_from) + " LrcLib.net",
                                                onClick = {
                                                    menuState.hide()
                                                    isPicking = true
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        )
                        .padding(all = 8.dp)
                        .size(20.dp)
                        .align(Alignment.BottomEnd)
                )
            }
        }
    }
}


/*@Composable
fun SelectLyricFromTrack(
    tracks: List<Track>,
    mediaId: String,
    lyrics: Lyrics?
) {
    val menuState = LocalMenuState.current

    menuState.display {
        Menu {
            MenuEntry(
                icon = R.drawable.chevron_back,
                text = stringResource(R.string.cancel),
                onClick = { menuState.hide() }
            )
            tracks.forEach {
                MenuEntry(
                    icon = R.drawable.text,
                    text = "${it.artistName} - ${it.trackName}",
                    secondaryText = "(${stringResource(R.string.sort_duration)} ${
                        it.duration.seconds.toComponents { minutes, seconds, _ ->
                            "$minutes:${seconds.toString().padStart(2, '0')}"
                        }
                    } ${stringResource(R.string.id)} ${it.id}) ",
                    onClick = {
                        menuState.hide()
                        Database.asyncTransaction {
                            upsert(
                                Lyrics(
                                    songId = mediaId,
                                    fixed = lyrics?.fixed,
                                    synced = it.syncedLyrics.orEmpty()
                                )
                            )
                        }
                    }
                )
            }
            MenuEntry(
                icon = R.drawable.chevron_back,
                text = stringResource(R.string.cancel),
                onClick = { menuState.hide() }
            )
        }
    }
}*/

private val LyricsShareHeadlineFont = FontFamily(
    Font(R.font.poppins_w600, FontWeight.SemiBold),
    Font(R.font.poppins_w700, FontWeight.Bold)
)

private val LyricsShareBodyFont = FontFamily(
    Font(R.font.poppins_w500, FontWeight.Medium),
    Font(R.font.poppins_w600, FontWeight.SemiBold)
)

@Composable
private fun LyricsSharePreviewCard(
    title: String,
    artist: String,
    lyricsSnippet: String,
    artworkUrl: String?,
    deeplinkUrl: String,
    modifier: Modifier = Modifier
) {
    val previewBackground = Brush.verticalGradient(
        colors = listOf(
            colorPalette().accent.copy(alpha = 0.38f),
            colorPalette().background0.copy(alpha = 0.96f),
            colorPalette().background1
        )
    )

    val displayedLyrics = lyricsSnippet
        .lines()
        .take(11)
        .joinToString("\n")
    val displayedLineCount = displayedLyrics.lines().size.coerceAtLeast(1)
    val lyricFontSize = when {
        displayedLineCount >= 10 -> 16.sp
        displayedLineCount >= 8 -> 18.sp
        else -> 22.sp
    }
    val lyricLineHeight = when {
        displayedLineCount >= 10 -> 20.sp
        displayedLineCount >= 8 -> 23.sp
        else -> 28.sp
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(previewBackground)
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colorPalette().background1.copy(alpha = 0.72f))
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp)
                ) {
                    BasicText(
                        text = title.ifBlank { "Unknown title" },
                        style = TextStyle(
                            color = colorPalette().text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LyricsShareHeadlineFont
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    BasicText(
                        text = artist.ifBlank { "Unknown artist" },
                        style = TextStyle(
                            color = colorPalette().textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = LyricsShareBodyFont
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            BasicText(
                text = displayedLyrics,
                style = TextStyle(
                    color = colorPalette().text,
                    fontSize = lyricFontSize,
                    lineHeight = lyricLineHeight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = LyricsShareHeadlineFont,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.15f),
                        offset = Offset(0f, 2f),
                        blurRadius = 10f
                    )
                ),
                modifier = Modifier.padding(top = 18.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    BasicText(
                        text = "Cubic Music",
                        style = TextStyle(
                            color = colorPalette().text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LyricsShareBodyFont
                        )
                    )
                }
            }
        }
    }
}
