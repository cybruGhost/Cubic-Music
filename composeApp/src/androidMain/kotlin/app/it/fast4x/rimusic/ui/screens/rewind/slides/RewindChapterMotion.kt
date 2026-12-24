package app.it.fast4x.rimusic.ui.screens.rewind.slides

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import app.it.fast4x.rimusic.ui.screens.rewind.TopSong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TAU = 6.2831855f

@Composable
internal fun rewindChapterPhase(active: Boolean, period: Int = 9000): State<Float> {
    if (!active) return rememberUpdatedState(0f)
    return rememberInfiniteTransition(label = "chapter_motion").animateFloat(
        initialValue = 0f, targetValue = TAU,
        animationSpec = infiniteRepeatable(tween(period, easing = LinearEasing), RepeatMode.Restart),
        label = "chapter_phase"
    )
}

/** Rotating record and non-ranked cover previews; no extra network/data source. */
@Composable
internal fun RewindVinylScene(songs: List<TopSong>, active: Boolean, modifier: Modifier = Modifier) {
    val phase = rewindChapterPhase(active, 12000)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val diameter = minOf(maxWidth * .53f, maxHeight * .88f)
        val cover = diameter * .52f
        Canvas(Modifier.size(diameter)) {
            val r = size.minDimension / 2f
            val t = phase.value
            drawCircle(RewindInk, r)
            drawCircle(RewindCream.copy(alpha = .35f), r * .99f, style = Stroke(1.5f))
            repeat(15) { i ->
                drawCircle(RewindCream.copy(alpha = .14f), r * (.34f + i * .044f), style = Stroke(1.2f))
            }
            repeat(6) { i ->
                drawArc(RewindCream.copy(alpha = .16f), t / TAU * 360f + i * 60f, 21f, false,
                    topLeft = Offset(r * .13f, r * .13f), size = androidx.compose.ui.geometry.Size(r * 1.74f, r * 1.74f),
                    style = Stroke(r * .12f))
            }
            drawCircle(RewindOrange, r * .29f)
            drawCircle(RewindLime, r * .21f, style = Stroke(r * .055f))
            drawCircle(RewindInk, r * .035f)
        }
        // Avoid revealing the ranked winners before their cards.
        songs.drop(5).take(3).forEachIndexed { i, entry ->
            RewindArtworkWithFallback(entry.song.thumbnailUrl, entry.song.cleanTitle(),
                modifier = Modifier.size(cover).graphicsLayer {
                    val p = phase.value + i * TAU / 3f
                    translationX = cos(p) * diameter.toPx() * .59f
                    translationY = sin(p) * diameter.toPx() * .28f
                    rotationZ = sin(p) * 13f
                    val depth = .84f + .16f * ((sin(p) + 1f) / 2f)
                    scaleX = depth; scaleY = depth
                })
        }
    }
}

/** Stylized rhythmic motion, not a measured audio spectrum. */
@Composable
internal fun RewindSoundHalo(active: Boolean, modifier: Modifier = Modifier) {
    val phase = rewindChapterPhase(active, 6000)
    Canvas(modifier) {
        val r = size.minDimension / 2f
        drawCircle(RewindLime.copy(alpha = .92f), r * .92f)
        repeat(76) { i ->
            val a = i * TAU / 76f
            val wave = .5f + .5f * sin(a * 5f + phase.value) * cos(a * 3f - phase.value)
            val inner = r * .82f
            val outer = r * (.88f + .11f * wave)
            drawLine(RewindInk, center + Offset(cos(a) * inner, sin(a) * inner),
                center + Offset(cos(a) * outer, sin(a) * outer), strokeWidth = r * .016f, cap = StrokeCap.Round)
        }
    }
}

@Composable
internal fun RewindIdentityOrbit(active: Boolean, tier: Int, modifier: Modifier = Modifier) {
    val phase = rewindChapterPhase(active, 10000)
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val lobes = 3 + tier.coerceIn(0, 8) % 4
        repeat(4) { ring ->
            val path = Path()
            repeat(97) { i ->
                val a = i * TAU / 96f
                val radius = r * (.76f + ring * .045f + .07f * sin(lobes * a + phase.value + ring * .8f))
                val pt = center + Offset(cos(a) * radius, sin(a) * radius)
                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            path.close()
            drawPath(path, listOf(RewindLime, RewindOrange, RewindPink, RewindCream)[ring].copy(alpha = .85f),
                style = Stroke(r * .025f))
        }
    }
}

internal fun rewindSkyColor(hour: Int?): Color = when (hour) {
    null -> RewindInk
    in 5..10 -> Color(0xFF4C281D)
    in 11..16 -> Color(0xFF16446A)
    in 17..19 -> Color(0xFF572B38)
    else -> Color(0xFF101E35)
}

@Composable
internal fun RewindDaylightCanvas(hour: Int?, active: Boolean, modifier: Modifier = Modifier) {
    val phase = rewindChapterPhase(active, 15000)
    val sky = rewindSkyColor(hour)
    Canvas(modifier) {
        val t = phase.value
        val isNight = hour != null && (hour < 5 || hour >= 20)
        val hue = when (hour) { null -> RewindCream; in 5..10 -> Color(0xFFFFBC70); in 11..16 -> Color(0xFFFFE49D); in 17..19 -> RewindOrange; else -> Color(0xFFC1D9FF) }
        drawRect(Brush.verticalGradient(listOf(sky, hue.copy(alpha = .16f), sky)))
        if (hour != null) {
            val pos = Offset(size.width * (.77f + .045f * sin(t)), size.height * (.22f + .023f * cos(t)))
            val radius = size.width * .19f
            drawCircle(Brush.radialGradient(listOf(hue.copy(alpha = .4f), Color.Transparent), pos, radius * 1.9f), radius * 1.9f, pos)
            drawCircle(hue.copy(alpha = .38f), radius, pos)
            if (isNight) {
                drawCircle(sky, radius * .93f, pos + Offset(radius * .45f, -radius * .22f))
                repeat(18) { i ->
                    val x = size.width * (((i * 47 + 9) % 97) / 97f)
                    val y = size.height * (((i * 29 + 11) % 71) / 100f)
                    drawCircle(RewindCream.copy(alpha = .24f + .15f * sin(t + i)), 1.5f + i % 3, Offset(x, y))
                }
            }
        }
    }
}
