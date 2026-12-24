package com.darkxvenom.itune.ui.player.styles

import android.util.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.data.library.SettingsStore
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.text.TextDirectionHeuristicsCompat
import com.darkxvenom.itune.ui.player.AirBeatsLyricsEntry
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.synthesizeWordTimestamps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

internal fun posterType(size: TextUnit, weight: FontWeight = FontWeight.Bold): TextStyle = TextStyle(
    fontFamily = SFProDisplay,
    fontSize = size,
    lineHeight = size * 0.96f,
    fontWeight = weight,
    letterSpacing = (-0.035).em,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
    textMotion = TextMotion.Animated,
)

internal fun isRtlText(text: CharSequence): Boolean =
    TextDirectionHeuristicsCompat.FIRSTSTRONG_LTR.isRtl(text, 0, text.length)

internal fun posterWordScales(words: List<String>): FloatArray {
    val emphasised = words.withIndex()
        .filter { it.value.length >= 3 }
        .minByOrNull { it.value.length }?.index ?: -1
    return FloatArray(words.size) { i ->
        val length = words[i].length
        when {
            i == emphasised && words.size > 1 -> 1.48f
            length >= 11 -> 0.74f
            length >= 9 -> 0.86f
            else -> 1f
        }
    }
}

private const val TitleSpacing = 0.24f

private data class TitleFitKey(
    val text: String,
    val baseSize: TextUnit,
    val maxWidth: Int,
    val maxHeight: Int,
    val density: Float,
    val fontScale: Float,
)

private val TitleFits = LruCache<TitleFitKey, TextUnit>(48)

private fun titleWordStyle(size: TextUnit, scale: Float): TextStyle =
    posterType(size * scale, if (scale > 1f) FontWeight.Black else FontWeight.Bold)

private fun fitTitle(
    measurer: TextMeasurer,
    words: List<String>,
    scales: FloatArray,
    length: Int,
    baseSize: TextUnit,
    maxWidth: Int,
    maxHeight: Int,
    density: Density,
): TextUnit {
    if (maxWidth <= 0 || maxHeight <= 0 || words.isEmpty()) return baseSize
    val startSize = when {
        length <= 16 -> baseSize
        length <= 32 -> baseSize * 0.85f
        length <= 52 -> baseSize * 0.70f
        else -> baseSize * 0.56f
    }
    var size = startSize
    repeat(9) {
        if (titleFits(measurer, words, scales, size, maxWidth, maxHeight, density)) return size
        val next = size * 0.86f
        if (next.value < 14f) return size
        size = next
    }
    return size
}

private fun titleFits(
    measurer: TextMeasurer,
    words: List<String>,
    scales: FloatArray,
    size: TextUnit,
    maxWidth: Int,
    maxHeight: Int,
    density: Density,
): Boolean {
    val gapPx = with(density) { (size.value * TitleSpacing).dp.roundToPx() }
    var x = 0
    var y = 0
    var rowH = 0
    for (i in words.indices) {
        val result = measurer.measure(words[i], titleWordStyle(size, scales[i]), softWrap = false, maxLines = 1)
        val w = result.size.width
        val h = result.size.height
        if (w > maxWidth) return false
        if (x > 0 && x + gapPx + w > maxWidth) {
            y += rowH + gapPx / 2
            x = 0
            rowH = 0
        }
        x += if (x == 0) w else gapPx + w
        rowH = maxOf(rowH, h)
        if (y + rowH > maxHeight) return false
    }
    return true
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpressiveTitle(
    text: String,
    baseSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val words = remember(text) { text.split(' ').filter { it.isNotBlank() } }
    val scales = remember(words) { posterWordScales(words) }
    val rtl = remember(text) { isRtlText(text) }
    val enter = remember(text) { Animatable(0f) }

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val fontFamilyResolver = LocalFontFamilyResolver.current
        val layoutDirection = LocalLayoutDirection.current
        val maxWidth = constraints.maxWidth
        val maxHeight = constraints.maxHeight
        val fitKey = TitleFitKey(text, baseSize, maxWidth, maxHeight, density.density, density.fontScale)
        val fit = remember(text) { mutableStateOf(TitleFits.get(fitKey)) }

        LaunchedEffect(fitKey) {
            fit.value = TitleFits.get(fitKey) ?: withContext(Dispatchers.Default) {
                fitTitle(
                    TextMeasurer(fontFamilyResolver, density, layoutDirection, 16),
                    words,
                    scales,
                    text.length,
                    baseSize,
                    maxWidth,
                    maxHeight,
                    density,
                )
            }.also { TitleFits.put(fitKey, it) }
        }

        val fitted = fit.value ?: return@BoxWithConstraints
        LaunchedEffect(text) {
            enter.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 180f))
        }
        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy((fitted.value * TitleSpacing).dp),
                itemVerticalAlignment = Alignment.Bottom,
            ) {
                words.forEachIndexed { index, word ->
                    Text(
                        text = word,
                        color = color,
                        style = titleWordStyle(fitted, scales[index]),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.graphicsLayer {
                            val delay = (index * 0.09f).coerceAtMost(0.75f)
                            val p = ((enter.value - delay) / (1f - delay).coerceAtLeast(0.2f)).coerceIn(0f, 1f)
                            translationY = (1f - p) * 28.dp.toPx()
                            alpha = p
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun ExpressiveLyrics(
    lines: List<AirBeatsLyricsEntry>,
    position: LivePosition,
    color: Color,
    baseSize: TextUnit,
    modifier: Modifier = Modifier,
    dimAlpha: Float = 0.36f,
    replaceOriginal: Boolean = false,
) {
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val motionSpec = remember(settingsState.lyricsAnimationStyle) {
        SettingsStore.lyricsMotionSpec(settingsState.lyricsAnimationStyle)
    }
    val activeIdx by remember(lines, position) {
        derivedStateOf {
            val t = position.positionMs()
            var idx = -1
            for (i in lines.indices) {
                if (lines[i].time <= t + 260L) idx = i else break
            }
            idx
        }
    }

    val isInterlude by remember(lines, position, activeIdx) {
        derivedStateOf {
            if (lines.isEmpty()) return@derivedStateOf false
            val t = position.positionMs()
            if (activeIdx < 0) return@derivedStateOf lines.first().time > 2600L && t < lines.first().time - 450L
            val cur = lines[activeIdx]
            val curEnd = cur.words?.lastOrNull()?.endTime?.let { (it * 1000L).toLong() } ?: (cur.time + 2800L)
            val next = lines.getOrNull(activeIdx + 1) ?: return@derivedStateOf false
            (next.time - curEnd) > 3200L && t in (curEnd + 350L)..(next.time - 450L)
        }
    }

    val nextLine = if (activeIdx >= 0) lines.getOrNull(activeIdx + 1) else lines.firstOrNull()
    val activeEntry = lines.getOrNull(activeIdx)
    val activeDisplayLen = activeEntry?.let { entry ->
        if (replaceOriginal && !entry.translatedText.isNullOrBlank()) entry.translatedText.length else entry.text.length
    } ?: 0

    BoxWithConstraints(modifier = modifier) {
        val canShowNextLine = maxHeight > 120.dp
        val fittedBase = when {
            maxWidth.value < 220f -> (baseSize.value * 0.72f).coerceIn(20f, 34f).sp
            activeDisplayLen > 46 -> (baseSize.value * 0.76f).coerceIn(22f, 38f).sp
            activeDisplayLen > 28 -> (baseSize.value * 0.88f).coerceIn(24f, 44f).sp
            else -> baseSize
        }

        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            AnimatedContent(
                targetState = if (isInterlude) -100 else activeIdx,
                transitionSpec = {
                    (fadeIn(tween(340, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) +
                        slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow)) { it / 5 })
                        .togetherWith(
                            fadeOut(tween(240)) +
                                slideOutVertically(tween(260)) { -it / 6 },
                        )
                },
                label = "expressiveLyricSwap",
            ) { stateIdx ->
                if (stateIdx == -100 || stateIdx < 0) {
                    InterludeDotsRow(color = color.copy(alpha = 0.78f))
                } else {
                    val entry = lines.getOrNull(stateIdx)
                    if (entry != null) {
                        val translated = entry.translatedText?.takeIf { it.isNotBlank() }
                        val swapOriginal = replaceOriginal && translated != null
                        val lineText = if (swapOriginal) translated!! else entry.text
                        val words = remember(entry, lineText, swapOriginal) {
                            if (swapOriginal) {
                                val nextT = lines.getOrNull(stateIdx + 1)?.time ?: (entry.time + 4000L)
                                val span = (nextT - entry.time).coerceAtLeast(600L)
                                synthesizeWordTimestamps(lineText, entry.time, span)
                            } else {
                                entry.words
                            }
                        }
                        val lineHeight = (fittedBase.value * 1.06f).sp
                        Column(horizontalAlignment = Alignment.Start) {
                            if (motionSpec.isKaraokeSweep && !words.isNullOrEmpty() && lineText.isNotBlank()) {
                                AppleKaraokeSweepText(
                                    text = lineText,
                                    words = words,
                                    positionProvider = { position.positionMs() },
                                    waveAmplitudeProvider = { 1f },
                                    baseColor = ColorProducer { color.copy(alpha = dimAlpha) },
                                    highlightColor = color,
                                    fontSize = fittedBase,
                                    lineHeight = lineHeight,
                                    fontFamily = SFProDisplay,
                                    highBloom = motionSpec.shaded,
                                    textAlign = TextAlign.Start,
                                    riseAmplitudeProvider = { 1f },
                                    motionScale = 0.9f,
                                    fontWeight = FontWeight.ExtraBold,
                                    wordMotion = motionSpec.risesWords,
                                    waveShader = motionSpec.usesWaveShader,
                                    glowEnabled = motionSpec.shaded,
                                )
                            } else {
                                Text(
                                    text = lineText,
                                    color = color,
                                    style = posterType(fittedBase, FontWeight.ExtraBold).copy(lineHeight = lineHeight),
                                )
                            }
                            if (!swapOriginal && translated != null && entry.text.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = translated,
                                    color = color.copy(alpha = 0.78f),
                                    maxLines = 2,
                                    style = posterType((fittedBase.value * 0.44f).coerceIn(13f, 20f).sp, FontWeight.Medium)
                                        .copy(lineHeight = (fittedBase.value * 0.56f).coerceIn(16f, 25f).sp),
                                )
                            }
                        }
                    }
                }
            }

            if (nextLine != null && nextLine.text.isNotBlank() && canShowNextLine) {
                val nextText = if (replaceOriginal && !nextLine.translatedText.isNullOrBlank()) {
                    nextLine.translatedText
                } else {
                    nextLine.text
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = nextText,
                    color = color.copy(alpha = dimAlpha * 0.72f),
                    maxLines = 2,
                    style = posterType((fittedBase.value * 0.56f).coerceIn(15f, 24f).sp, FontWeight.SemiBold)
                        .copy(lineHeight = (fittedBase.value * 0.68f).coerceIn(18f, 30f).sp),
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun InterludeDotsRow(color: Color) {
    val transition = rememberInfiniteTransition(label = "interludeDots")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { idx ->
            val pulse by transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 750, delayMillis = idx * 180),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dotPulse$idx",
            )
            Canvas(modifier = Modifier.size(11.dp)) {
                drawCircle(color = color.copy(alpha = pulse))
            }
        }
    }
}
