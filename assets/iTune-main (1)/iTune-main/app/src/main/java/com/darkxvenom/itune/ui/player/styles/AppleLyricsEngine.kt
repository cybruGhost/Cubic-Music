package com.darkxvenom.itune.ui.player.styles

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.ui.player.AirBeatsWordTimestamp
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.text.BreakIterator
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

enum class AppleLyricsLineState { ACTIVE, UPCOMING, PAST, DEFAULT }
enum class AppleLyricsAlignment { START, CENTER, END }

private const val StaggerLagPerRowMs = 55f
private const val StaggerMaxRows = 9

@Stable
class AppleLyricsStagger(rowCount: Int) {
    private val lags = FloatArray(rowCount.coerceAtLeast(1))
    private val velocities = FloatArray(rowCount.coerceAtLeast(1))
    private val version = mutableIntStateOf(0)
    private val moving = mutableStateOf(false)

    var anchorRow: Int = -1

    fun lagOf(row: Int): Float {
        version.intValue
        return if (row in lags.indices) lags[row] else 0f
    }

    fun holdBack(row: Int, px: Float) {
        if (row !in lags.indices || abs(px) < 0.5f) return
        lags[row] += px
        version.intValue++
        moving.value = true
    }

    suspend fun run() {
        while (true) {
            snapshotFlow { moving.value }.first { it }
            var lastNanos = 0L
            var still: Boolean
            do {
                still = withFrameNanos { now ->
                    val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.064f)
                    lastNanos = now
                    step(dt).also { version.intValue++ }
                }
            } while (still || anyLag())
            moving.value = false
        }
    }

    private fun step(dt: Float): Boolean {
        var any = false
        for (row in lags.indices) {
            val lag = lags[row]
            val v = velocities[row]
            if (lag == 0f && v == 0f) continue
            val k = (row - anchorRow).coerceIn(1, StaggerMaxRows)
            val omega = 1000f / (StaggerLagPerRowMs * k)
            val e = exp(-omega * dt)
            val tmp = (v + omega * lag) * dt
            val nextLag = (lag + tmp) * e
            val nextV = (v - omega * tmp) * e
            if (abs(nextLag) < 0.3f && abs(nextV) < 4f) {
                lags[row] = 0f
                velocities[row] = 0f
            } else {
                lags[row] = nextLag
                velocities[row] = nextV
                any = true
            }
        }
        return any
    }

    private fun anyLag(): Boolean = lags.any { it != 0f }
}

private val BlurStageRadii = floatArrayOf(0f, 5f, 12f)
private const val BlurQuantStepPx = 0.5f
private val BlurEffectCache: Array<RenderEffect?> =
    arrayOfNulls((BlurStageRadii.max() / BlurQuantStepPx).toInt() + 2)

internal fun appleLyricsBlurForRadius(radius: Float): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || radius <= 0.05f) return null
    val step = (radius / BlurQuantStepPx).roundToInt().coerceIn(1, BlurEffectCache.lastIndex)
    BlurEffectCache[step]?.let { return it }
    val quantised = step * BlurQuantStepPx
    return Api31BlurHelper.createDecalBlur(quantised).also { BlurEffectCache[step] = it }
}

@RequiresApi(Build.VERSION_CODES.S)
private object Api31BlurHelper {
    fun createDecalBlur(radius: Float): RenderEffect =
        PlatformRenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL).asComposeRenderEffect()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33ShaderHelper {
    fun create(source: String): RuntimeShader = RuntimeShader(source)
    fun setUniform(shader: RuntimeShader, name: String, v: Float) = shader.setFloatUniform(name, v)
    fun setUniform2(shader: RuntimeShader, name: String, a: Float, b: Float) = shader.setFloatUniform(name, a, b)
    fun toEffect(shader: RuntimeShader, inputName: String): RenderEffect =
        PlatformRenderEffect.createRuntimeShaderEffect(shader, inputName).asComposeRenderEffect()
}

private val AppleLyricsTapShape = RoundedCornerShape(12.dp)
private val AppleLyricsWaitingDrop = 3.dp
private val AppleLyricsFontSize = 30.sp
private val AppleLyricsLineHeight = 38.sp
private val BackingVocalFontSize = 20.sp
private val BackingVocalLineHeight = 25.sp
private const val UpcomingAlpha = 0.50f
private const val PastAlpha = 0.24f
private const val DefaultAlpha = 0.38f
private const val ActiveUnsungAlpha = 0.56f
private val LyricsRestingWeight = FontWeight.Bold
private val LyricsSungWeight = FontWeight.ExtraBold
private const val NoLigatures = "liga 0, clig 0"

private const val EdgeSoftChars = 1
private const val EdgeSoftPx = 26f
private const val LatinLetterEm = 0.55f
private const val EdgeLeadPx = 6f
internal val AppleMotionBleed = 10.dp
internal val AppleWordWaitDrop = 3.dp
private val HeldLift = 2.5.dp
private const val HeldZoom = 0.075f
private const val RiseFollowSec = 0.08f
private const val SwellFollowSec = 0.20f
private const val RiseCompleteAt = 0.85f
private const val LetterRiseShare = 0.55f
private const val LetterRiseLeadChars = 0.5f
private const val LetterRiseSpanChars = 2.5f
private const val LetterSwellLeadChars = 0.35f
private const val LetterSwellSpanChars = 1.4f
private const val SwellAttackFraction = 0.20f
private const val SwellReleaseFraction = 0.12f
private const val MergeEpsilonPx = 0.1f
private const val SpaceTimeWeight = 0.4f
private const val BloomCutoff = 0.01f
private const val FakeGlowAlpha = 0.18f
private const val BloomRadiusPx = 2.6f
private const val BloomStrength = 1.6f
private const val BloomLagChars = 1.6f
private const val BloomSpanChars = 3.5f
private const val NoGapSec = 0.03
private const val FastSecPerChar = 0.1f
private const val SlowSecPerChar = 0.34f
private const val SyllableGlyphWeight = 3
private const val GlowAttackFraction = 0.35f
private const val GlowReleaseFraction = 0.30f
private const val BackingLeadInSec = 0.35
private const val BackingTailSec = 0.60
private const val WaveCutoff = 0.02f
private const val WaveHeadStepPx = 0.5f
private const val WaveAmpStep = 0.02f
private const val WaveCharsBehind = 4f
private const val WaveCharsAhead = 3f
private const val LegacyWaveLiftPx = 4.5f
private const val LegacyWaveZoom = 0.09f
private const val WordBoxPadPx = 3f
private val WhitespaceRun = Regex("\\s{2,}")

private const val LegacyWaveAgsl = """
uniform shader content;
uniform float headX;
uniform float spanBehind;
uniform float spanAhead;
uniform float liftPx;
uniform float zoomAmt;
uniform float baseY;
uniform float lineTop;
uniform float lineBottom;
uniform float bloom;
uniform float bloomR;
uniform float bloomLag;
uniform float bloomSpan;
uniform float highQuality;
uniform float prevTop;
uniform float prevBottom;
uniform float prevEnd;
uniform float prevBaseY;
uniform float hasPrev;
uniform float lineStart;
uniform float flowDir;
uniform float2 layerSize;

half4 sampleIn(float2 p) {
    if (p.x < 0.0 || p.y < 0.0 || p.x > layerSize.x || p.y > layerSize.y) return half4(0.0);
    return content.eval(p);
}

half4 main(float2 coord) {
    float onCur  = (coord.y < lineTop || coord.y > lineBottom) ? 0.0 : 1.0;
    float onPrev = (hasPrev < 0.5 || coord.y < prevTop || coord.y > prevBottom) ? 0.0 : 1.0;
    float onLine = max(onCur, onPrev);

    float dxCur  = (coord.x - headX) * flowDir;
    float dxPrev = -((prevEnd - coord.x) + (headX - lineStart)) * flowDir;
    float dx = onPrev > 0.5 ? dxPrev : dxCur;
    float bY = onPrev > 0.5 ? prevBaseY : baseY;

    float span = dx < 0.0 ? spanBehind : spanAhead;
    float a = min(1.0, abs(dx) / max(span, 1.0));
    float w = 1.0 - a;
    float bell = w * w * (3.0 - 2.0 * w) * onLine;

    float2 p = coord;
    p.y += liftPx * bell;
    p.y = bY + (p.y - bY) / (1.0 + zoomAmt * bell);

    half4 c = sampleIn(p);

    if (bloom > 0.0 && onLine > 0.0) {
        float bdx = dx + bloomLag;
        float ba = min(1.0, abs(bdx) / max(bloomSpan, 1.0));
        float bw = 1.0 - ba;
        float bbell = bw * bw * (3.0 - 2.0 * bw) * onLine;

        half4 b = sampleIn(p + float2(bloomR, bloomR))
                + sampleIn(p + float2(bloomR, -bloomR))
                + sampleIn(p + float2(-bloomR, bloomR))
                + sampleIn(p + float2(-bloomR, -bloomR));
        half weight = 0.25;
        if (highQuality > 0.5) {
            b += sampleIn(p + float2(bloomR, 0.0))
               + sampleIn(p - float2(bloomR, 0.0))
               + sampleIn(p + float2(0.0, bloomR))
               + sampleIn(p - float2(0.0, bloomR));
            weight = 0.125;
        }
        c += b * (bloom * bbell * weight);
    }
    return c;
}
"""

private const val BloomAgsl = """
uniform shader content;
uniform float2 layerSize;
uniform float headX;
uniform float lineTop;
uniform float lineBottom;
uniform float lineStart;
uniform float prevTop;
uniform float prevBottom;
uniform float prevEnd;
uniform float hasPrev;
uniform float flowDir;
uniform float bloom;
uniform float bloomR;
uniform float bloomLag;
uniform float bloomSpan;
uniform float highQuality;

half4 sampleIn(float2 p) {
    if (p.x < 0.0 || p.y < 0.0 || p.x > layerSize.x || p.y > layerSize.y) return half4(0.0);
    return content.eval(p);
}

half4 main(float2 coord) {
    half4 c = sampleIn(coord);

    float onCur  = (coord.y < lineTop || coord.y > lineBottom) ? 0.0 : 1.0;
    float onPrev = (hasPrev < 0.5 || coord.y < prevTop || coord.y > prevBottom) ? 0.0 : 1.0;
    float onLine = max(onCur, onPrev);
    if (onLine <= 0.0) return c;

    float dxCur  = (coord.x - headX) * flowDir;
    float dxPrev = -((prevEnd - coord.x) + (headX - lineStart)) * flowDir;
    float dx = onPrev > 0.5 ? dxPrev : dxCur;

    float bdx = dx + bloomLag;
    float ba = min(1.0, abs(bdx) / max(bloomSpan, 1.0));
    float bw = 1.0 - ba;
    float bbell = bw * bw * (3.0 - 2.0 * bw);
    if (bbell <= 0.0) return c;

    half4 b = sampleIn(coord + float2(bloomR, bloomR))
            + sampleIn(coord + float2(bloomR, -bloomR))
            + sampleIn(coord + float2(-bloomR, bloomR))
            + sampleIn(coord + float2(-bloomR, -bloomR));
    half weight = 0.25;
    if (highQuality > 0.5) {
        b += sampleIn(coord + float2(bloomR, 0.0))
           + sampleIn(coord - float2(bloomR, 0.0))
           + sampleIn(coord + float2(0.0, bloomR))
           + sampleIn(coord - float2(0.0, bloomR));
        weight = 0.125;
    }
    return c + b * (bloom * bbell * weight);
}
"""

private fun smoothstep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

internal fun TextStyle.withLetterMotionFeatures(letterMotion: Boolean): TextStyle =
    if (letterMotion) copy(fontFeatureSettings = NoLigatures) else this

internal fun Modifier.appleLayerBleed(bleed: Dp): Modifier =
    layout { measurable, constraints ->
        val px = bleed.roundToPx()
        val placeable = measurable.measure(constraints.offset(px * 2, px * 2))
        layout(
            (placeable.width - px * 2).coerceIn(constraints.minWidth, constraints.maxWidth),
            (placeable.height - px * 2).coerceIn(constraints.minHeight, constraints.maxHeight),
        ) {
            placeable.place(-px, -px)
        }
    }

private fun Density.fontPx(layout: TextLayoutResult): Float =
    layout.layoutInput.style.fontSize.takeIf { it.isSp }?.toPx() ?: AppleLyricsFontSize.toPx()

private fun TextLayoutResult.shownLineFor(offset: Int): Int =
    getLineForOffset(offset).coerceAtMost((lineCount - 1).coerceAtLeast(0))

private fun TextLayoutResult.isRtlLine(line: Int): Boolean =
    getParagraphDirection(getLineStart(line)) == androidx.compose.ui.text.style.ResolvedTextDirection.Rtl

private fun TextLayoutResult.sweepHeadX(
    h: Float,
    headOffset: Int,
    headLine: Int,
    len: Int,
    rtl: Boolean,
): Float {
    if (headOffset >= len) return if (rtl) getLineLeft(headLine) else getLineRight(headLine)
    val x0 = getHorizontalPosition(headOffset, true)
    val x1 = getHorizontalPosition((headOffset + 1).coerceAtMost(len), true)
    val forward = if (rtl) x1 <= x0 else x1 >= x0
    return if (forward) x0 + (x1 - x0) * (h - headOffset) else x0
}

private fun TextLayoutResult.lineStartX(line: Int, rtl: Boolean): Float =
    if (rtl) getLineRight(line) else getLineLeft(line)

private fun TextLayoutResult.lineEndX(line: Int, rtl: Boolean): Float =
    if (rtl) getLineLeft(line) else getLineRight(line)

private var sharedBloomShader: Any? = null
private var sharedLegacyWaveShader: Any? = null

private class BloomEffectCache {
    private var lastHead = Int.MIN_VALUE
    private var lastAmp = Int.MIN_VALUE
    private var lastGlow = Int.MIN_VALUE
    private var lastLine = Int.MIN_VALUE
    private var lastWidth = Int.MIN_VALUE
    private var lastHeight = Int.MIN_VALUE
    private var effect: RenderEffect? = null

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun effectFor(
        shader: RuntimeShader,
        headX: Float,
        amplitude: Float,
        glow: Float,
        headLine: Int,
        width: Float,
        height: Float,
    ): RenderEffect {
        val h = (headX / WaveHeadStepPx).roundToInt()
        val a = (amplitude / WaveAmpStep).roundToInt()
        val g = (glow / WaveAmpStep).roundToInt()
        val w = width.roundToInt()
        val ht = height.roundToInt()
        val cached = effect
        if (cached != null && h == lastHead && a == lastAmp && g == lastGlow && headLine == lastLine &&
            w == lastWidth && ht == lastHeight
        ) {
            return cached
        }
        lastWidth = w
        lastHeight = ht
        lastHead = h
        lastAmp = a
        lastGlow = g
        lastLine = headLine
        return Api33ShaderHelper.toEffect(shader, "content").also { effect = it }
    }
}

private class MotionCells(
    val starts: IntArray,
    val ends: IntArray,
    val word: IntArray,
    val tiled: Boolean,
) {
    companion object {
        val Empty = MotionCells(IntArray(0), IntArray(0), IntArray(0), tiled = false)
    }
}

@Stable
private class KaraokeHead(
    val wordStarts: IntArray = IntArray(0),
    val wordEnds: IntArray = IntArray(0),
    val cells: MotionCells = MotionCells.Empty,
) {
    val offset = mutableFloatStateOf(0f)
    val glow = mutableFloatStateOf(0f)
    val cellCount: Int get() = cells.starts.size
    val rise = FloatArray(cells.starts.size)
    val riseVelocity = FloatArray(cells.starts.size)
    val swell = FloatArray(cells.starts.size)
    val swellVelocity = FloatArray(cells.starts.size)
    val motionTick = mutableIntStateOf(0)
}

private class TimedRange(
    val start: Int,
    val end: Int,
    val startTime: Double,
    val endTime: Double,
    val sungLength: Int,
)

private fun isSingleGlyphWord(codePoint: Int): Boolean = when (Character.UnicodeScript.of(codePoint)) {
    Character.UnicodeScript.HAN,
    Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA -> true
    else -> false
}

private fun visualWords(text: String): Pair<IntArray, IntArray> {
    val starts = ArrayList<Int>()
    val ends = ArrayList<Int>()
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        val width = Character.charCount(cp)
        when {
            Character.isWhitespace(cp) -> i += width
            isSingleGlyphWord(cp) -> {
                starts += i
                ends += i + width
                i += width
            }
            else -> {
                val start = i
                while (i < text.length) {
                    val c = text.codePointAt(i)
                    if (Character.isWhitespace(c) || isSingleGlyphWord(c)) break
                    i += Character.charCount(c)
                }
                starts += start
                ends += i
            }
        }
    }
    return starts.toIntArray() to ends.toIntArray()
}

private fun splitsIntoLetters(text: String, start: Int, end: Int): Boolean {
    var i = start
    while (i < end) {
        val cp = text.codePointAt(i)
        when (Character.UnicodeScript.of(cp)) {
            Character.UnicodeScript.LATIN,
            Character.UnicodeScript.GREEK,
            Character.UnicodeScript.CYRILLIC,
            Character.UnicodeScript.ARMENIAN,
            Character.UnicodeScript.GEORGIAN,
            Character.UnicodeScript.HANGUL,
            Character.UnicodeScript.COMMON,
            Character.UnicodeScript.INHERITED -> Unit
            else -> return false
        }
        i += Character.charCount(cp)
    }
    return true
}

private fun motionCells(text: String, wordStarts: IntArray, wordEnds: IntArray): MotionCells {
    val ltr = text.none {
        val dir = Character.getDirectionality(it)
        dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
            dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
    }
    val graphemes = if (ltr) {
        BreakIterator.getCharacterInstance().also { it.setText(text) }
    } else {
        null
    }
    val starts = ArrayList<Int>(text.length)
    val ends = ArrayList<Int>(text.length)
    val owner = ArrayList<Int>(text.length)
    for (w in wordStarts.indices) {
        val ws = wordStarts[w]
        val we = wordEnds[w]
        if (graphemes == null || !splitsIntoLetters(text, ws, we)) {
            starts += ws
            ends += we
            owner += w
            continue
        }
        var s = ws
        while (s < we) {
            var e = graphemes.following(s)
            if (e == BreakIterator.DONE || e > we) e = we
            starts += s
            ends += e
            owner += w
            s = e
        }
    }
    return MotionCells(starts.toIntArray(), ends.toIntArray(), owner.toIntArray(), tiled = ltr)
}

private fun isSyllableGlyph(codePoint: Int): Boolean = when (Character.UnicodeScript.of(codePoint)) {
    Character.UnicodeScript.HAN,
    Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.HANGUL -> true
    else -> false
}

private fun sungLength(text: String, start: Int = 0, end: Int = text.length): Int {
    var n = 0
    var i = start
    while (i < end) {
        val cp = text.codePointAt(i)
        if (!Character.isWhitespace(cp)) {
            n += if (isSyllableGlyph(cp)) SyllableGlyphWeight else 1
        }
        i += Character.charCount(cp)
    }
    return n.coerceAtLeast(1)
}

private fun dampedStep(
    values: FloatArray,
    velocities: FloatArray,
    index: Int,
    target: Float,
    followSec: Float,
    dt: Float,
): Boolean {
    val omega = 1f / followSec
    val y = values[index] - target
    val v = velocities[index]
    if (abs(y) < 0.0005f && abs(v) < 0.005f) {
        if (values[index] == target && v == 0f) return false
        values[index] = target
        velocities[index] = 0f
        return true
    }
    val e = exp(-omega * dt)
    val tmp = (v + omega * y) * dt
    values[index] = target + (y + tmp) * e
    velocities[index] = (v - omega * tmp) * e
    return true
}

private fun karaokeTimedRanges(
    text: String,
    words: List<AirBeatsWordTimestamp>,
): List<TimedRange> {
    var searchFrom = 0
    return words.mapNotNull { word ->
        val trimmed = word.text.trim()
        val start = if (trimmed.isEmpty()) -1 else text.indexOf(trimmed, searchFrom)
        if (start < 0) return@mapNotNull null
        searchFrom = start + trimmed.length
        TimedRange(start, searchFrom, word.startTime, word.endTime, sungLength(text, start, searchFrom))
    }
}

private fun karaokeHeadFor(text: String): KaraokeHead {
    val (starts, ends) = visualWords(text)
    return KaraokeHead(starts, ends, motionCells(text, starts, ends))
}

private fun KaraokeHead.advance(
    timed: List<TimedRange>,
    positionSec: Double,
    dt: Float,
    wordMotion: Boolean,
): Boolean {
    var next = 0f
    var nextGlow = 0f
    var nextSwell = 0f
    for (index in timed.indices) {
        val word = timed[index]
        if (positionSec < word.startTime) break

        if (positionSec >= word.endTime) {
            next = word.end.toFloat()

            val following = timed.getOrNull(index + 1) ?: continue
            val gap = following.startTime - word.endTime
            if (gap > 0.0 && positionSec < following.startTime) {
                val through = ((positionSec - word.endTime) / gap).coerceIn(0.0, 1.0)
                next = word.end + (following.start - word.end) * smoothstep(through.toFloat())
            }
            continue
        }

        val span = word.endTime - word.startTime
        if (span <= 0.0) break
        val within = ((positionSec - word.startTime) / span).coerceIn(0.0, 1.0)
        val length = (word.end - word.start).coerceAtLeast(1)

        val following = timed.getOrNull(index + 1)
        val tail = if (
            wordMotion && following != null &&
            following.startTime - word.endTime <= NoGapSec &&
            following.start > word.end
        ) {
            following.start - word.end
        } else {
            0
        }
        next = if (tail > 0) {
            val letters = length.toFloat()
            val letterShare = letters / (letters + tail * SpaceTimeWeight)
            val w = within.toFloat()
            if (w <= letterShare) {
                word.start + letters * (w / letterShare)
            } else {
                word.end + tail * ((w - letterShare) / (1f - letterShare))
            }
        } else {
            word.start + (length * within).toFloat()
        }

        val secPerChar = (span / word.sungLength).toFloat()
        val hold = smoothstep((secPerChar - FastSecPerChar) / (SlowSecPerChar - FastSecPerChar))
        val w = within.toFloat()
        nextGlow = hold * smoothstep(w / GlowAttackFraction) * smoothstep((1f - w) / GlowReleaseFraction)
        nextSwell = hold * smoothstep(w / SwellAttackFraction) * smoothstep((1f - w) / SwellReleaseFraction)
        break
    }

    var moved = false
    if (next != offset.floatValue) {
        offset.floatValue = next
        moved = true
    }

    val glowNow = glow.floatValue
    val glowNext = if (nextGlow >= glowNow) nextGlow else glowNow + (nextGlow - glowNow) * 0.12f
    if (glowNext != glowNow) glow.floatValue = glowNext

    if (wordMotion && cellCount > 0) {
        var changed = false
        for (c in 0 until cellCount) {
            val w = cells.word[c]
            val wordStart = wordStarts[w]
            val wordEnd = wordEnds[w]
            val letterStart = cells.starts[c]

            val through = (next - wordStart) / (wordEnd - wordStart).coerceAtLeast(1)
            val wordRise = smoothstep(through / RiseCompleteAt)
            val letterRise = if (next >= wordEnd) {
                1f
            } else {
                smoothstep((next - letterStart + LetterRiseLeadChars) / LetterRiseSpanChars)
            }
            val riseTarget = wordRise + (letterRise - wordRise) * LetterRiseShare

            val swellTarget = if (next >= wordStart && next <= wordEnd) {
                nextSwell * smoothstep((next - letterStart + LetterSwellLeadChars) / LetterSwellSpanChars)
            } else {
                0f
            }
            changed = dampedStep(rise, riseVelocity, c, riseTarget, RiseFollowSec, dt) or changed
            changed = dampedStep(swell, swellVelocity, c, swellTarget, SwellFollowSec, dt) or changed
        }
        if (changed) {
            motionTick.intValue++
            moved = true
        }
    }
    return moved
}

@Composable
private fun rememberKaraokeHead(
    text: String,
    words: List<AirBeatsWordTimestamp>,
    positionProvider: () -> Long,
    wordMotion: Boolean = true,
): KaraokeHead {
    val timed = remember(text, words) { karaokeTimedRanges(text, words) }
    val head = remember(text, words) { karaokeHeadFor(text) }

    LaunchedEffect(text, timed, positionProvider, wordMotion) {
        val firstStart = timed.firstOrNull()?.startTime
        val lastEnd = timed.lastOrNull()?.endTime
        var lastFrameNanos = -1L
        var lastPosSec = Double.NaN
        while (true) {
            var moved = false
            var posSec = 0.0
            withFrameNanos { frameNanos ->
                val dt = if (lastFrameNanos < 0L) 0.016f else ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.064f)
                posSec = positionProvider() / 1000.0
                moved = head.advance(timed, posSec, dt, wordMotion)
                lastFrameNanos = frameNanos
            }
            val paused = posSec == lastPosSec
            lastPosSec = posSec
            if (!moved && (firstStart == null || lastEnd == null || paused || posSec < firstStart - 0.35 || posSec > lastEnd + 1.5)) {
                val waitMs = if (!paused && firstStart != null && posSec < firstStart - 0.35) {
                    ((firstStart - 0.3 - posSec) * 1000.0).toLong().coerceIn(32L, 180L)
                } else {
                    180L
                }
                lastFrameNanos = -1L
                delay(waitMs)
            }
        }
    }

    return head
}

private class MotionLayout(
    val count: Int,
    val tiled: Boolean,
    val cell: IntArray,
    val word: IntArray,
    val line: IntArray,
    val coreLeft: FloatArray,
    val coreRight: FloatArray,
    val clipLeft: FloatArray,
    val clipTop: FloatArray,
    val clipRight: FloatArray,
    val clipBottom: FloatArray,
    val baseline: FloatArray,
) {
    val dx = FloatArray(count)
    val dy = FloatArray(count)
    val scale = FloatArray(count)
}

private class MotionLayoutCache {
    private var forLayout: TextLayoutResult? = null
    private var cached: MotionLayout? = null

    fun layoutFor(layout: TextLayoutResult, head: KaraokeHead, edgePadPx: Float): MotionLayout {
        val current = cached
        if (current != null && layout === forLayout) return current
        forLayout = layout
        return buildMotionLayout(layout, head, edgePadPx).also { cached = it }
    }
}

private fun buildMotionLayout(
    layout: TextLayoutResult,
    head: KaraokeHead,
    edgePadPx: Float,
): MotionLayout {
    val text = layout.layoutInput.text.text
    val tiled = head.cells.tiled
    val capacity = head.cellCount + layout.lineCount
    val cells = IntArray(capacity)
    val lines = IntArray(capacity)
    val segStarts = IntArray(capacity)
    val segEnds = IntArray(capacity)
    val lefts = FloatArray(capacity)
    val rights = FloatArray(capacity)
    var n = 0
    if (text.isNotEmpty() && layout.lineCount > 0) {
        val boxes = layout.multiParagraph.fillBoundingBoxes(TextRange(0, text.length), FloatArray(text.length * 4), 0)
        for (c in 0 until head.cellCount) {
            val start = head.cells.starts[c].coerceIn(0, text.length)
            val end = head.cells.ends[c].coerceIn(start, text.length)
            if (end <= start) continue
            for (line in layout.shownLineFor(start)..layout.shownLineFor(end - 1)) {
                val segStart = maxOf(start, layout.getLineStart(line))
                val segEnd = minOf(end, layout.getLineEnd(line))
                if (segEnd <= segStart) continue
                var left = Float.POSITIVE_INFINITY
                var right = Float.NEGATIVE_INFINITY
                for (i in segStart until segEnd) {
                    if (text[i].isWhitespace()) continue
                    left = minOf(left, boxes[i * 4])
                    right = maxOf(right, boxes[i * 4 + 2])
                }
                if (left > right || n >= capacity) continue
                cells[n] = c
                lines[n] = line
                segStarts[n] = segStart
                segEnds[n] = segEnd
                lefts[n] = left
                rights[n] = right
                n++
            }
        }
    }

    val lastLine = (layout.lineCount - 1).coerceAtLeast(0)
    val clipLeft = FloatArray(n)
    val clipRight = FloatArray(n)
    val clipTop = FloatArray(n)
    val clipBottom = FloatArray(n)
    val baseline = FloatArray(n)
    for (k in 0 until n) {
        val line = lines[k]
        clipTop[k] = layout.getLineTop(line) - if (line == 0) edgePadPx else 0f
        clipBottom[k] = layout.getLineBottom(line) + if (line == lastLine) edgePadPx else 0f
        baseline[k] = layout.getLineBaseline(line)
    }

    if (tiled) {
        var a = 0
        while (a < n) {
            var b = a
            while (b + 1 < n && lines[b + 1] == lines[a]) b++
            val line = lines[a]
            clipLeft[a] = minOf(lefts[a], layout.getLineLeft(line)) - edgePadPx
            clipRight[b] = maxOf(rights[b], layout.getLineRight(line)) + edgePadPx
            for (k in a until b) {
                val meet = (rights[k] + lefts[k + 1]) / 2f
                clipRight[k] = meet
                clipLeft[k + 1] = meet
            }
            a = b + 1
        }
    } else {
        for (k in 0 until n) {
            val segStart = segStarts[k]
            val segEnd = segEnds[k]
            val padLeft = if (segStart == 0 || text[segStart - 1].isWhitespace()) WordBoxPadPx else 0f
            val padRight = if (segEnd >= text.length || text[segEnd].isWhitespace()) WordBoxPadPx else 0f
            clipLeft[k] = lefts[k] - padLeft
            clipRight[k] = rights[k] + padRight
        }
    }

    return MotionLayout(
        count = n,
        tiled = tiled,
        cell = cells.copyOf(n),
        word = IntArray(n) { head.cells.word[cells[it]] },
        line = lines.copyOf(n),
        coreLeft = lefts.copyOf(n),
        coreRight = rights.copyOf(n),
        clipLeft = clipLeft,
        clipTop = clipTop,
        clipRight = clipRight,
        clipBottom = clipBottom,
        baseline = baseline,
    )
}

private fun settledSwell(swell: Float): Float = if (swell < 0.002f) 0f else swell

@Composable
private fun rememberBloomModifier(
    layoutHolder: Array<TextLayoutResult?>,
    head: KaraokeHead,
    textLength: Int,
    amplitudeProvider: () -> Float,
    highBloom: Boolean = true,
    bleed: Dp = AppleMotionBleed,
    pixelScale: Float = 1f,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return Modifier
    val shader = remember {
        (sharedBloomShader as? RuntimeShader) ?: Api33ShaderHelper.create(BloomAgsl).also { sharedBloomShader = it }
    }
    val cache = remember(highBloom, pixelScale) { BloomEffectCache() }

    return Modifier.graphicsLayer {
        val layout = layoutHolder[0]
        val amp = amplitudeProvider().coerceIn(0f, 1f)
        val glow = head.glow.floatValue
        val bloom = BloomStrength * glow * amp
        if (layout == null || textLength == 0 || bloom <= BloomCutoff) {
            renderEffect = null
            return@graphicsLayer
        }

        val h = head.offset.floatValue
        val headOffset = h.toInt().coerceIn(0, textLength)
        val headLine = layout.shownLineFor(headOffset.coerceAtMost(textLength - 1))
        val rtl = layout.isRtlLine(headLine)
        val headX = layout.sweepHeadX(h, headOffset, headLine, textLength, rtl)
        val lineStart = layout.getLineStart(headLine)
        val lineEnd = layout.getLineEnd(headLine, visibleEnd = true)
        val charWidth = if (lineEnd > lineStart) {
            ((layout.getLineRight(headLine) - layout.getLineLeft(headLine)) / (lineEnd - lineStart))
                .coerceAtMost(fontPx(layout) * LatinLetterEm)
        } else {
            AppleLyricsFontSize.toPx() * 0.5f
        }

        val o = bleed.roundToPx().toFloat()
        Api33ShaderHelper.setUniform2(shader, "layerSize", size.width, size.height)
        Api33ShaderHelper.setUniform(shader, "headX", headX + o)
        Api33ShaderHelper.setUniform(shader, "lineTop", layout.getLineTop(headLine) + o)
        Api33ShaderHelper.setUniform(shader, "lineBottom", layout.getLineBottom(headLine) + o)
        Api33ShaderHelper.setUniform(shader, "lineStart", layout.lineStartX(headLine, rtl) + o)
        Api33ShaderHelper.setUniform(shader, "flowDir", if (rtl) -1f else 1f)
        Api33ShaderHelper.setUniform(shader, "bloom", bloom)
        Api33ShaderHelper.setUniform(shader, "bloomR", BloomRadiusPx * pixelScale)
        Api33ShaderHelper.setUniform(shader, "bloomLag", charWidth * BloomLagChars)
        Api33ShaderHelper.setUniform(shader, "bloomSpan", charWidth * BloomSpanChars)
        Api33ShaderHelper.setUniform(shader, "highQuality", if (highBloom) 1f else 0f)
        if (headLine > 0) {
            Api33ShaderHelper.setUniform(shader, "hasPrev", 1f)
            Api33ShaderHelper.setUniform(shader, "prevTop", layout.getLineTop(headLine - 1) + o)
            Api33ShaderHelper.setUniform(shader, "prevBottom", layout.getLineBottom(headLine - 1) + o)
            Api33ShaderHelper.setUniform(shader, "prevEnd", layout.lineEndX(headLine - 1, rtl) + o)
        } else {
            Api33ShaderHelper.setUniform(shader, "hasPrev", 0f)
            Api33ShaderHelper.setUniform(shader, "prevTop", 0f)
            Api33ShaderHelper.setUniform(shader, "prevBottom", 0f)
            Api33ShaderHelper.setUniform(shader, "prevEnd", 0f)
        }

        renderEffect = cache.effectFor(shader, headX, amp, glow, headLine, size.width, size.height)
    }
}

@Composable
private fun rememberLegacyWaveModifier(
    layoutHolder: Array<TextLayoutResult?>,
    head: KaraokeHead,
    textLength: Int,
    amplitudeProvider: () -> Float,
    highBloom: Boolean = true,
    bleed: Dp = AppleMotionBleed,
    pixelScale: Float = 1f,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return Modifier.drawWithContent {
            val layout = layoutHolder[0]
            val h = head.offset.floatValue
            val amp = amplitudeProvider().coerceIn(0f, 1f)
            if (layout != null && textLength > 0 && h > 0f && amp > WaveCutoff) {
                val headOffset = h.toInt().coerceIn(0, textLength)
                val headLine = layout.shownLineFor(headOffset.coerceAtMost(textLength - 1))
                val rtl = layout.isRtlLine(headLine)
                val headX = layout.sweepHeadX(h, headOffset, headLine, textLength, rtl)
                val o = bleed.toPx()
                val top = layout.getLineTop(headLine) + o
                val bottom = layout.getLineBottom(headLine) + o
                val cy = (top + bottom) * 0.5f
                val r = (fontPx(layout) * 1.4f).coerceAtLeast(18f)
                val glowAlpha = (FakeGlowAlpha * (0.65f + 0.55f * head.glow.floatValue) * amp).coerceIn(0f, 0.32f)
                if (glowAlpha > 0.01f) {
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = glowAlpha), Color.Transparent),
                            center = Offset(headX + o, cy),
                            radius = r,
                        ),
                        topLeft = Offset(headX + o - r, cy - r * 0.65f),
                        size = Size(r * 2f, r * 1.3f),
                    )
                }
            }
            drawContent()
        }
    }

    val shader = remember {
        (sharedLegacyWaveShader as? RuntimeShader) ?: Api33ShaderHelper.create(LegacyWaveAgsl).also {
            sharedLegacyWaveShader = it
        }
    }
    val cache = remember(highBloom, pixelScale) { BloomEffectCache() }

    return Modifier.graphicsLayer {
        val layout = layoutHolder[0]
        val h = head.offset.floatValue
        val amp = amplitudeProvider().coerceIn(0f, 1f)
        if (layout == null || textLength == 0 || h <= 0f || amp <= WaveCutoff) {
            renderEffect = null
            return@graphicsLayer
        }

        val headOffset = h.toInt().coerceIn(0, textLength)
        val headLine = layout.shownLineFor(headOffset.coerceAtMost(textLength - 1))
        val rtl = layout.isRtlLine(headLine)
        val headX = layout.sweepHeadX(h, headOffset, headLine, textLength, rtl)
        val lineStart = layout.getLineStart(headLine)
        val lineEnd = layout.getLineEnd(headLine, visibleEnd = true)
        val charWidth = if (lineEnd > lineStart) {
            ((layout.getLineRight(headLine) - layout.getLineLeft(headLine)) / (lineEnd - lineStart))
                .coerceAtMost(fontPx(layout) * LatinLetterEm)
        } else {
            AppleLyricsFontSize.toPx() * 0.5f
        }

        val o = bleed.roundToPx().toFloat()
        Api33ShaderHelper.setUniform2(shader, "layerSize", size.width, size.height)
        Api33ShaderHelper.setUniform(shader, "headX", headX + o)
        Api33ShaderHelper.setUniform(shader, "spanBehind", charWidth * WaveCharsBehind)
        Api33ShaderHelper.setUniform(shader, "spanAhead", charWidth * WaveCharsAhead)
        Api33ShaderHelper.setUniform(shader, "liftPx", LegacyWaveLiftPx * amp * pixelScale)
        Api33ShaderHelper.setUniform(shader, "zoomAmt", LegacyWaveZoom * amp)
        Api33ShaderHelper.setUniform(shader, "baseY", layout.getLineBaseline(headLine) + o)
        Api33ShaderHelper.setUniform(shader, "lineTop", layout.getLineTop(headLine) + o)
        Api33ShaderHelper.setUniform(shader, "lineBottom", layout.getLineBottom(headLine) + o)
        Api33ShaderHelper.setUniform(shader, "bloom", BloomStrength * head.glow.floatValue * amp)
        Api33ShaderHelper.setUniform(shader, "bloomR", BloomRadiusPx * pixelScale)
        Api33ShaderHelper.setUniform(shader, "bloomLag", charWidth * BloomLagChars)
        Api33ShaderHelper.setUniform(shader, "bloomSpan", charWidth * BloomSpanChars)
        Api33ShaderHelper.setUniform(shader, "highQuality", if (highBloom) 1f else 0f)
        Api33ShaderHelper.setUniform(shader, "lineStart", layout.lineStartX(headLine, rtl) + o)
        Api33ShaderHelper.setUniform(shader, "flowDir", if (rtl) -1f else 1f)
        if (headLine > 0) {
            Api33ShaderHelper.setUniform(shader, "hasPrev", 1f)
            Api33ShaderHelper.setUniform(shader, "prevTop", layout.getLineTop(headLine - 1) + o)
            Api33ShaderHelper.setUniform(shader, "prevBottom", layout.getLineBottom(headLine - 1) + o)
            Api33ShaderHelper.setUniform(shader, "prevEnd", layout.lineEndX(headLine - 1, rtl) + o)
            Api33ShaderHelper.setUniform(shader, "prevBaseY", layout.getLineBaseline(headLine - 1) + o)
        } else {
            Api33ShaderHelper.setUniform(shader, "hasPrev", 0f)
            Api33ShaderHelper.setUniform(shader, "prevTop", 0f)
            Api33ShaderHelper.setUniform(shader, "prevBottom", 0f)
            Api33ShaderHelper.setUniform(shader, "prevEnd", 0f)
            Api33ShaderHelper.setUniform(shader, "prevBaseY", 0f)
        }

        renderEffect = cache.effectFor(shader, headX, amp, head.glow.floatValue, headLine, size.width, size.height)
    }
}

@Composable
private fun rememberWordMotionModifier(
    layoutHolder: Array<TextLayoutResult?>,
    head: KaraokeHead,
    riseAmplitudeProvider: () -> Float,
    fakeGlowProvider: () -> Float,
    motionScale: Float = 1f,
    bleed: Dp = AppleMotionBleed,
): Modifier {
    val cache = remember(head) { MotionLayoutCache() }
    val textLayer = rememberGraphicsLayer()
    return Modifier.drawWithContent {
        @Suppress("UNUSED_VARIABLE")
        val tick = head.motionTick.intValue
        val layout = layoutHolder[0]
        if (layout == null || head.cellCount == 0) {
            drawContent()
            return@drawWithContent
        }
        val m = cache.layoutFor(layout, head, bleed.toPx())
        val n = m.count
        if (n == 0) {
            drawContent()
            return@drawWithContent
        }

        val drop = AppleWordWaitDrop.toPx() * motionScale * riseAmplitudeProvider().coerceIn(0f, 1f)
        val lift = HeldLift.toPx() * motionScale
        val glow = fakeGlowProvider().coerceIn(0f, 1f)

        var uniform = true
        var i = 0
        while (i < n) {
            var j = i
            while (j + 1 < n && m.word[j + 1] == m.word[i] && m.line[j + 1] == m.line[i]) j++

            var swellSum = 0f
            for (k in i..j) swellSum += settledSwell(head.swell[m.cell[k]])
            val meanSwell = swellSum / (j - i + 1)
            val pivot = (m.coreLeft[i] + m.coreRight[j]) / 2f
            for (k in i..j) {
                val swell = settledSwell(head.swell[m.cell[k]])
                val dy = drop * (1f - head.rise[m.cell[k]]) - lift * swell
                m.dy[k] = if (abs(dy) < 0.05f) 0f else dy
                m.dx[k] = ((m.coreLeft[k] + m.coreRight[k]) / 2f - pivot) * HeldZoom * meanSwell
                m.scale[k] = 1f + HeldZoom * swell
                if (m.scale[k] != 1f || abs(m.dy[k] - m.dy[0]) > MergeEpsilonPx) {
                    uniform = false
                }
            }

            if (glow > 0f && meanSwell > 0.01f) {
                val width = m.coreRight[j] - m.coreLeft[i]
                val height = m.clipBottom[i] - m.clipTop[i]
                val centreY = (m.clipTop[i] + m.clipBottom[i]) / 2f + (m.dy[i] + m.dy[j]) / 2f
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = FakeGlowAlpha * meanSwell * glow), Color.Transparent),
                        center = Offset(pivot, centreY),
                        radius = maxOf(width, height).coerceAtLeast(1f) * 0.75f,
                    ),
                    topLeft = Offset(pivot - width * 0.75f, centreY - height * 0.6f),
                    size = Size(width * 1.5f, height * 1.2f),
                )
            }
            i = j + 1
        }

        if (uniform) {
            val dy = m.dy[0]
            if (dy == 0f) {
                drawContent()
            } else {
                withTransform({ translate(0f, dy) }) { this@drawWithContent.drawContent() }
            }
            return@drawWithContent
        }

        textLayer.record {
            this@drawWithContent.drawContent()
        }

        var k = 0
        while (k < n) {
            if (m.tiled && m.scale[k] == 1f && m.dx[k] == 0f) {
                var e = k
                while (e + 1 < n && m.line[e + 1] == m.line[k] && m.scale[e + 1] == 1f &&
                    m.dx[e + 1] == 0f && abs(m.dy[e + 1] - m.dy[k]) <= MergeEpsilonPx
                ) {
                    e++
                }
                withTransform({ translate(0f, m.dy[k]) }) {
                    clipRect(m.clipLeft[k], m.clipTop[k], m.clipRight[e], m.clipBottom[k]) {
                        drawLayer(textLayer)
                    }
                }
                k = e + 1
                continue
            }

            val s = m.scale[k]
            withTransform({
                translate(m.dx[k], m.dy[k])
                if (s != 1f) {
                    scale(s, s, Offset((m.coreLeft[k] + m.coreRight[k]) / 2f, m.baseline[k]))
                }
            }) {
                clipRect(m.clipLeft[k], m.clipTop[k], m.clipRight[k], m.clipBottom[k]) {
                    drawLayer(textLayer)
                }
            }
            k++
        }
    }
}

internal class AppleLineParts(
    val lead: String,
    val backing: String?,
    val leadWords: List<AirBeatsWordTimestamp>?,
    val backingWords: List<AirBeatsWordTimestamp>?,
)

private fun List<AirBeatsWordTimestamp>.withoutBrackets() =
    mapNotNull { word ->
        val bare = word.text.filterNot { it == '(' || it == ')' || it == '[' || it == ']' }
        when {
            bare == word.text -> word
            bare.isBlank() -> null
            else -> word.copy(text = bare)
        }
    }

private fun partitionWords(
    text: String,
    words: List<AirBeatsWordTimestamp>?,
    inBracket: BooleanArray,
): Pair<List<AirBeatsWordTimestamp>, List<AirBeatsWordTimestamp>> {
    if (words.isNullOrEmpty()) return emptyList<AirBeatsWordTimestamp>() to emptyList()
    val lead = ArrayList<AirBeatsWordTimestamp>(words.size)
    val backing = ArrayList<AirBeatsWordTimestamp>()
    var searchFrom = 0
    for (word in words) {
        val trimmed = word.text.trim()
        if (trimmed.isEmpty()) continue
        val start = text.indexOf(trimmed, searchFrom)
        if (start < 0) continue
        searchFrom = start + trimmed.length
        if (inBracket.getOrElse(start) { false }) backing.add(word) else lead.add(word)
    }
    return lead to backing
}

internal fun splitAppleBackingVocal(
    text: String,
    words: List<AirBeatsWordTimestamp>?,
): AppleLineParts {
    val untouched = AppleLineParts(text, null, words, null)
    if (text.indexOf('(') < 0 && text.indexOf('[') < 0) return untouched

    val lead = StringBuilder(text.length)
    val backing = StringBuilder()
    val inBracket = BooleanArray(text.length)
    var depth = 0
    text.forEachIndexed { i, ch ->
        when {
            ch == '(' || ch == '[' -> {
                depth++
                inBracket[i] = true
            }
            (ch == ')' || ch == ']') && depth > 0 -> {
                depth--
                inBracket[i] = true
                if (depth == 0) backing.append(' ')
            }
            depth > 0 -> {
                inBracket[i] = true
                backing.append(ch)
            }
            else -> lead.append(ch)
        }
    }

    if (depth != 0) return untouched
    val leadText = lead.toString().replace(WhitespaceRun, " ").trim()
    val backingText = backing.toString().replace(WhitespaceRun, " ").trim()
    if (backingText.isEmpty()) return untouched

    val (leadWords, backingWords) = partitionWords(text, words, inBracket)
    return AppleLineParts(
        lead = leadText,
        backing = backingText,
        leadWords = leadWords.withoutBrackets().ifEmpty { null },
        backingWords = backingWords.withoutBrackets().ifEmpty { null },
    )
}

@Composable
fun AppleKaraokeSweepText(
    text: String,
    words: List<AirBeatsWordTimestamp>,
    positionProvider: () -> Long,
    waveAmplitudeProvider: () -> Float,
    baseColor: ColorProducer,
    highlightColor: Color,
    fontSize: TextUnit = AppleLyricsFontSize,
    lineHeight: TextUnit = AppleLyricsLineHeight,
    fontFamily: FontFamily = SFProDisplay,
    highBloom: Boolean = true,
    textAlign: TextAlign = TextAlign.Start,
    riseAmplitudeProvider: () -> Float = waveAmplitudeProvider,
    singleLine: Boolean = false,
    motionScale: Float = 1f,
    fontWeight: FontWeight = LyricsSungWeight,
    wordMotion: Boolean = true,
    waveShader: Boolean = false,
    glowEnabled: Boolean = true,
) {
    val head = rememberKaraokeHead(text, words, positionProvider, wordMotion = wordMotion)
    val style = MaterialTheme.typography.headlineSmall.copy(
        fontFamily = fontFamily,
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = (-0.5).sp,
    ).withLetterMotionFeatures(wordMotion)

    val layoutHolder = remember(text) { arrayOfNulls<TextLayoutResult>(1) }
    val sung = remember(text) { Path() }
    val reached by remember(head) { derivedStateOf { head.offset.floatValue > 0f } }

    val effect: Modifier = when {
        waveShader && glowEnabled -> rememberLegacyWaveModifier(
            layoutHolder = layoutHolder,
            head = head,
            textLength = text.length,
            amplitudeProvider = waveAmplitudeProvider,
            highBloom = highBloom,
        )
        wordMotion && glowEnabled -> rememberBloomModifier(
            layoutHolder = layoutHolder,
            head = head,
            textLength = text.length,
            amplitudeProvider = waveAmplitudeProvider,
            highBloom = highBloom,
        )
        else -> Modifier
    }
    val motion: Modifier = if (wordMotion) {
        val fakeGlow = glowEnabled && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        rememberWordMotionModifier(
            layoutHolder = layoutHolder,
            head = head,
            riseAmplitudeProvider = riseAmplitudeProvider,
            fakeGlowProvider = { if (fakeGlow) waveAmplitudeProvider() else 0f },
            motionScale = motionScale,
        )
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .appleLayerBleed(AppleMotionBleed)
            .then(effect)
            .padding(AppleMotionBleed)
            .then(motion),
    ) {
        BasicText(
            text = text,
            style = style.copy(fontWeight = fontWeight, textAlign = textAlign),
            color = baseColor,
            overflow = TextOverflow.Clip,
            softWrap = !singleLine,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            onTextLayout = { layoutHolder[0] = it },
        )

        if (reached) {
            Text(
                text = text,
                style = style,
                color = highlightColor,
                fontWeight = fontWeight,
                textAlign = textAlign,
                overflow = TextOverflow.Clip,
                softWrap = !singleLine,
                maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                modifier = Modifier
                    .appleLayerBleed(AppleMotionBleed)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .padding(AppleMotionBleed)
                    .drawWithContent {
                        val layout = layoutHolder[0] ?: return@drawWithContent
                        val h = head.offset.floatValue
                        if (h <= 0f) return@drawWithContent
                        val len = text.length
                        if (len == 0) return@drawWithContent
                        val reach = AppleMotionBleed.toPx()
                        val lastLine = (layout.lineCount - 1).coerceAtLeast(0)
                        fun topOf(line: Int) = layout.getLineTop(line) - if (line == 0) reach else 0f
                        fun bottomOf(line: Int) = layout.getLineBottom(line) + if (line == lastLine) reach else 0f

                        val headOffset = h.toInt().coerceIn(0, len)
                        val headLine = layout.shownLineFor(headOffset.coerceAtMost(len - 1))
                        val rtl = layout.isRtlLine(headLine)
                        val flow = if (rtl) -1f else 1f
                        val headX = layout.sweepHeadX(h, headOffset, headLine, len, rtl)
                        val lineTop = topOf(headLine)
                        val lineBottom = bottomOf(headLine)

                        val softFrom = layout.getHorizontalPosition(
                            (headOffset - EdgeSoftChars).coerceAtLeast(layout.getLineStart(headLine)),
                            true,
                        )
                        val softMax = fontPx(layout) * LatinLetterEm
                        val fromX = if ((headX - softFrom) * flow > 0f) {
                            headX - flow * minOf((headX - softFrom) * flow, softMax)
                        } else {
                            headX - EdgeSoftPx * flow
                        }
                        val toX = headX + EdgeLeadPx * flow

                        sung.rewind()
                        for (line in 0..headLine) {
                            var left = layout.getLineLeft(line) - reach
                            var right = layout.getLineRight(line) + reach
                            if (line == headLine && headOffset < len) {
                                if (rtl) left = maxOf(toX, left) else right = minOf(toX, right)
                            }
                            if (right > left) {
                                sung.addRect(Rect(left, topOf(line), right, bottomOf(line)))
                            }
                        }

                        clipPath(sung) { this@drawWithContent.drawContent() }

                        if (headOffset < len) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to Color.Black,
                                    1f to Color.Transparent,
                                    startX = fromX,
                                    endX = toX,
                                ),
                                topLeft = Offset(minOf(fromX, toX), lineTop),
                                size = Size(abs(toX - fromX), lineBottom - lineTop),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    },
            )
        }
    }
}

@Composable
private fun rememberBackingExpand(
    words: List<AirBeatsWordTimestamp>?,
    positionProvider: () -> Long,
    lineAmplitudeProvider: () -> Float,
) = remember(words) { mutableFloatStateOf(0f) }.also { state ->
    val firstStart = remember(words) { words?.firstOrNull()?.startTime }
    val lastEnd = remember(words) { words?.lastOrNull()?.endTime }
    LaunchedEffect(words, positionProvider) {
        var lastSec = Double.NaN
        while (true) {
            var sec = 0.0
            var changed = false
            withFrameMillis {
                sec = positionProvider() / 1000.0
                val own = if (firstStart == null || lastEnd == null) {
                    0f
                } else {
                    when {
                        sec >= firstStart && sec <= lastEnd -> 1f
                        sec < firstStart -> smoothstep(((sec - (firstStart - BackingLeadInSec)) / BackingLeadInSec).toFloat())
                        else -> 1f - smoothstep(((sec - lastEnd) / BackingTailSec).toFloat())
                    }
                }
                val next = if (firstStart == null || lastEnd == null) {
                    lineAmplitudeProvider().coerceIn(0f, 1f)
                } else {
                    own
                }
                if (next != state.floatValue) {
                    state.floatValue = next
                    changed = true
                }
            }
            val paused = sec == lastSec
            lastSec = sec
            val offWindow = firstStart != null && lastEnd != null &&
                (sec < firstStart - BackingLeadInSec - 0.25 || sec > lastEnd + BackingTailSec + 0.25)
            if (!changed && (offWindow || (paused && state.floatValue <= 0f))) {
                val waitMs = if (!paused && firstStart != null && sec < firstStart - BackingLeadInSec - 0.25) {
                    ((firstStart - BackingLeadInSec - 0.2 - sec) * 1000.0).toLong().coerceIn(32L, 180L)
                } else {
                    180L
                }
                delay(waitMs)
            }
        }
    }
}

@Composable
private fun AppleBackingVocalLine(
    text: String,
    color: ColorProducer,
    slide: Boolean,
    words: List<AirBeatsWordTimestamp>?,
    positionProvider: () -> Long,
    waveAmplitudeProvider: () -> Float,
    sweep: Boolean,
    expandProvider: () -> Float,
    fontFamily: FontFamily = SFProDisplay,
    textAlign: TextAlign = TextAlign.Start,
    wordMotion: Boolean = true,
    waveShader: Boolean = false,
    glowEnabled: Boolean = true,
) {
    val expand = rememberBackingExpand(words, positionProvider, expandProvider)
    val visible by remember(expand) { derivedStateOf { expand.floatValue > 0.01f } }
    val useSweep = !words.isNullOrEmpty() && (sweep || visible)

    Box(
        modifier = Modifier
            .drawWithContent {
                val e = expand.floatValue
                if (e >= 1f) {
                    drawContent()
                } else {
                    val room = size.width + size.height
                    clipRect(
                        left = -room,
                        top = if (slide) 0f else -room,
                        right = size.width + room,
                        bottom = if (slide) size.height + room else size.height,
                    ) { this@drawWithContent.drawContent() }
                }
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val e = expand.floatValue.coerceIn(0f, 1f)
                val height = (placeable.height * e).roundToInt()
                layout(placeable.width, height) {
                    placeable.place(0, if (slide) height - placeable.height else 0)
                }
            }
            .graphicsLayer { alpha = expand.floatValue.coerceIn(0f, 1f) },
    ) {
        if (useSweep) {
            AppleKaraokeSweepText(
                text = text,
                words = words!!,
                positionProvider = positionProvider,
                waveAmplitudeProvider = waveAmplitudeProvider,
                baseColor = { color().copy(alpha = ActiveUnsungAlpha) },
                highlightColor = Color.White,
                fontSize = BackingVocalFontSize,
                lineHeight = BackingVocalLineHeight,
                fontFamily = fontFamily,
                textAlign = textAlign,
                riseAmplitudeProvider = waveAmplitudeProvider,
                wordMotion = wordMotion,
                waveShader = waveShader,
                glowEnabled = glowEnabled,
            )
        } else {
            BasicText(
                text = text,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = fontFamily,
                    fontSize = BackingVocalFontSize,
                    lineHeight = BackingVocalLineHeight,
                    fontWeight = FontWeight.Bold,
                    textAlign = textAlign,
                ).withLetterMotionFeatures(wordMotion),
                color = color,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppleLyricsGlowLine(
    text: String,
    words: List<AirBeatsWordTimestamp>?,
    state: AppleLyricsLineState,
    blurStage: Int,
    browsing: Boolean,
    isSelected: Boolean,
    positionProvider: () -> Long,
    translatedLine: String? = null,
    replaceOriginal: Boolean = false,
    fontSize: TextUnit = AppleLyricsFontSize,
    lineHeight: TextUnit = AppleLyricsLineHeight,
    fontFamily: FontFamily = SFProDisplay,
    textAlign: TextAlign = TextAlign.Start,
    animationStyle: String = com.darkxvenom.itune.data.library.SettingsStore.LYRICS_ANIM_APPLE,
    staggerLagProvider: (() -> Float)? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionSpec = remember(animationStyle) {
        com.darkxvenom.itune.data.library.SettingsStore.lyricsMotionSpec(animationStyle)
    }
    val wordMotion = motionSpec.risesWords
    val animSpec: AnimationSpec<Float> = tween(durationMillis = 520)
    val targetAlpha = when {
        state == AppleLyricsLineState.ACTIVE -> 1f
        browsing -> 0.78f
        state == AppleLyricsLineState.UPCOMING -> UpcomingAlpha
        state == AppleLyricsLineState.PAST -> PastAlpha
        else -> DefaultAlpha
    }
    val targetScale = when (state) {
        AppleLyricsLineState.ACTIVE -> 1.06f
        AppleLyricsLineState.UPCOMING -> 0.98f
        AppleLyricsLineState.PAST -> 0.93f
        AppleLyricsLineState.DEFAULT -> 0.95f
    }

    val alphaState = animateFloatAsState(targetValue = targetAlpha, animationSpec = animSpec, label = "appleLyricAlpha")
    val scaleState = animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
        label = "appleLyricScale",
    )
    val waveAmplitudeState = animateFloatAsState(
        targetValue = if (state == AppleLyricsLineState.ACTIVE) 1f else 0f,
        animationSpec = animSpec,
        label = "appleWaveAmp",
    )

    val parts = remember(text, words) {
        splitAppleBackingVocal(text, words)
    }
    val wholeLineRise = wordMotion && parts.leadWords.isNullOrEmpty()
    val dropState = animateFloatAsState(
        targetValue = if (state == AppleLyricsLineState.ACTIVE || !wholeLineRise) 0f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessVeryLow,
        ),
        label = "appleLineDrop",
    )

    val targetBlur = if (browsing || state == AppleLyricsLineState.ACTIVE || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        0f
    } else {
        BlurStageRadii[blurStage.coerceIn(0, BlurStageRadii.lastIndex)]
    }
    val blurRadiusState = animateFloatAsState(
        targetValue = targetBlur,
        animationSpec = tween(durationMillis = 360),
        label = "appleLineBlur",
    )

    val baseColor = LocalContentColor.current
    val lineColor = animateColorAsState(
        targetValue = if (state == AppleLyricsLineState.ACTIVE) Color.White else baseColor,
        animationSpec = tween(durationMillis = 520),
        label = "appleLineColor",
    )
    val textColorProducer = remember(lineColor) { ColorProducer { lineColor.value } }
    val unsungColorProducer = remember(lineColor) { ColorProducer { lineColor.value.copy(alpha = ActiveUnsungAlpha) } }

    val columnAlign = when (textAlign) {
        TextAlign.Center -> Alignment.CenterHorizontally
        TextAlign.End, TextAlign.Right -> Alignment.End
        else -> Alignment.Start
    }

    val leadText = if (replaceOriginal && !translatedLine.isNullOrBlank()) translatedLine else parts.lead
    val leadWords = if (replaceOriginal && !translatedLine.isNullOrBlank()) null else parts.leadWords
    val waveLingers by remember(waveAmplitudeState) { derivedStateOf { waveAmplitudeState.value > 0.01f } }
    val sweepActive = motionSpec.isKaraokeSweep && !leadWords.isNullOrEmpty() && (state == AppleLyricsLineState.ACTIVE || waveLingers)
    val karaokeActive = sweepActive && leadText.isNotEmpty()

    val leadStyle = MaterialTheme.typography.headlineSmall.copy(
        fontFamily = fontFamily,
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = (-0.5).sp,
        textAlign = textAlign,
    ).withLetterMotionFeatures(wordMotion)

    Column(
        horizontalAlignment = columnAlign,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = alphaState.value
                val s = scaleState.value
                scaleX = s
                scaleY = s
                translationY = dropState.value * AppleLyricsWaitingDrop.toPx() + (staggerLagProvider?.invoke() ?: 0f)
                transformOrigin = TransformOrigin(
                    pivotFractionX = when (textAlign) {
                        TextAlign.Center -> 0.5f
                        TextAlign.End, TextAlign.Right -> 1f
                        else -> 0f
                    },
                    pivotFractionY = 0.5f,
                )
                renderEffect = appleLyricsBlurForRadius(blurRadiusState.value)
            },
    ) {
        Box {
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .clip(AppleLyricsTapShape)
                    .background(
                        if (isSelected) Color(0xFFFA2D48).copy(alpha = 0.35f) else Color.Transparent,
                    )
                    .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            )
            Column(
                horizontalAlignment = columnAlign,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                if (karaokeActive) {
                    AppleKaraokeSweepText(
                        text = leadText,
                        words = leadWords!!,
                        positionProvider = positionProvider,
                        waveAmplitudeProvider = { waveAmplitudeState.value },
                        baseColor = unsungColorProducer,
                        highlightColor = Color.White,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        fontFamily = fontFamily,
                        textAlign = textAlign,
                        riseAmplitudeProvider = { waveAmplitudeState.value },
                        fontWeight = LyricsSungWeight,
                        wordMotion = wordMotion,
                        waveShader = motionSpec.usesWaveShader,
                        glowEnabled = motionSpec.shaded,
                    )
                } else if (leadText.isNotEmpty()) {
                    BasicText(
                        text = leadText,
                        style = leadStyle.copy(
                            fontWeight = if (state == AppleLyricsLineState.ACTIVE) LyricsSungWeight else LyricsRestingWeight,
                        ),
                        color = textColorProducer,
                        overflow = TextOverflow.Clip,
                    )
                }

                if (!replaceOriginal) {
                    parts.backing?.let { backing ->
                        AppleBackingVocalLine(
                            text = backing,
                            color = textColorProducer,
                            slide = leadText.isNotEmpty(),
                            words = parts.backingWords,
                            positionProvider = positionProvider,
                            waveAmplitudeProvider = { waveAmplitudeState.value },
                            sweep = sweepActive,
                            expandProvider = { waveAmplitudeState.value },
                            fontFamily = fontFamily,
                            textAlign = textAlign,
                            wordMotion = wordMotion,
                            waveShader = motionSpec.usesWaveShader,
                            glowEnabled = motionSpec.shaded,
                        )
                    }

                    if (!translatedLine.isNullOrBlank() && text.isNotBlank()) {
                        Text(
                            text = translatedLine,
                            style = TextStyle(
                                fontFamily = fontFamily,
                                fontSize = (fontSize.value * 0.58f).sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.2).sp,
                                lineHeight = (fontSize.value * 0.78f).sp,
                            ),
                            color = lineColor.value.copy(alpha = if (state == AppleLyricsLineState.ACTIVE) 0.85f else 0.58f),
                            textAlign = textAlign,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
