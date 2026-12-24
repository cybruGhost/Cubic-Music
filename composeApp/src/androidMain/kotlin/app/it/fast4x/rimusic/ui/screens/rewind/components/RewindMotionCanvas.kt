package app.it.fast4x.rimusic.ui.screens.rewind.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rewind chapters each get their own visual grammar. These are intentionally not variants of
 * one spectrum: orbit, portal, cubes, type, bloom, shards, cover stacks and eclipse are distinct.
 */
internal enum class RewindRibbonMode {
    Opening,
    Portal,
    CubicEngine,
    KineticType,
    SoundEngine,
    Bloom,
    Shatter,
    CoverCascade,
    Eclipse,
}

@Composable
internal fun RewindMotionCanvas(
    modifier: Modifier = Modifier.fillMaxSize(),
    mode: RewindRibbonMode,
    active: Boolean = true,
    seed: Long = 2026L,
    freeze: Boolean = false
) {
    // Only the visible chapter animates; off-screen cards and captured share art are static.
    val phase = if (active && !freeze) {
        rememberInfiniteTransition(label = "rewind_${mode.name}").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                tween(
                    durationMillis = if (mode == RewindRibbonMode.CoverCascade) 14_000 else 9_000,
                    easing = LinearEasing
                ),
                RepeatMode.Restart
            ),
            label = "chapter_phase"
        )
    } else null

    Canvas(modifier) {
        val t = phase?.value ?: 1.1f
        val salt = (seed % 997L).toFloat() / 997f * (2 * PI).toFloat()
        when (mode) {
            RewindRibbonMode.Opening -> drawOrbit(t, salt)
            RewindRibbonMode.Portal -> drawPortal(t, salt)
            RewindRibbonMode.CubicEngine -> drawCubicEngine(t, salt)
            RewindRibbonMode.KineticType -> drawKineticType(t, salt)
            RewindRibbonMode.Bloom -> drawBloom(t, salt)
            RewindRibbonMode.Shatter -> drawShatter(t, salt)
            RewindRibbonMode.CoverCascade -> drawCoverCascade(t, salt)
            RewindRibbonMode.Eclipse -> drawEclipse(t, salt)
            RewindRibbonMode.SoundEngine -> drawSoundEngine(t, salt)
        }
    }
}

private fun DrawScope.drawOrbit(t: Float, salt: Float) {
    val center = Offset(size.width * .5f, size.height * .52f)
    val radiusX = size.width * .38f
    val radiusY = size.height * .18f
    repeat(3) { ring ->
        val oval = Path()
        repeat(97) { index ->
            val angle = index / 96f * 2f * PI.toFloat()
            val x = center.x + kotlin.math.cos(angle) * radiusX * (1f - ring * .11f)
            val y = center.y + kotlin.math.sin(angle) * radiusY * (1f - ring * .11f)
            if (index == 0) oval.moveTo(x, y) else oval.lineTo(x, y)
        }
        drawPath(oval, rewindPalette[ring].copy(alpha = .12f), style = Stroke(width = 1.5f))
    }
    repeat(7) { index ->
        val angle = t + salt + index * (2f * PI.toFloat() / 7f)
        val depth = .5f + .5f * sin(angle)
        val point = Offset(
            center.x + cos(angle) * radiusX,
            center.y + sin(angle) * radiusY
        )
        drawCircle(
            rewindPalette[index % rewindPalette.size].copy(alpha = .18f + .28f * depth),
            size.minDimension * (.007f + .012f * depth),
            point
        )
    }
}

private fun DrawScope.drawPortal(t: Float, salt: Float) {
    val center = Offset(size.width * .5f, size.height * .52f)
    val base = size.minDimension * (.20f + .035f * sin(t + salt))
    repeat(8) { index ->
        val radius = base + index * size.minDimension * .052f
        drawCircle(
            rewindPalette[index % rewindPalette.size].copy(alpha = .20f - index * .014f),
            radius,
            center,
            style = Stroke(width = (size.minDimension * .006f).coerceAtLeast(1f))
        )
    }
    repeat(5) { index ->
        val angle = (t * .42f + salt + index * 1.257f) * 180f / PI.toFloat()
        val radius = base + size.minDimension * (.29f + index * .018f)
        drawArc(
            color = rewindPalette[index % rewindPalette.size].copy(alpha = .25f),
            startAngle = angle,
            sweepAngle = 34f + index * 8f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = size.minDimension * .012f, cap = StrokeCap.Round)
        )
    }
    drawCircle(Color.White.copy(alpha = .045f), base * .62f, center)
}

/** Small isometric cubes gather around a rotating central cube. */
private fun DrawScope.drawCubicEngine(t: Float, salt: Float) {
    val center = Offset(size.width * .5f, size.height * .48f)
    val unit = size.minDimension * .24f
    val assemble = .5f + .5f * sin(t * .45f + salt)
    val rotation = t * .34f + salt
    drawCube(center, unit, rotation, rewindPalette[0], .20f)
    repeat(7) { index ->
        val angle = salt + index * (2f * PI.toFloat() / 7f) - t * .16f
        val orbit = size.minDimension * (.22f + .055f * (1f - assemble))
        val position = Offset(
            center.x + cos(angle) * orbit,
            center.y + sin(angle) * orbit * .58f
        )
        drawCube(position, unit * (.22f + .08f * assemble), rotation + index * .23f,
            rewindPalette[(index + 1) % rewindPalette.size], .30f)
    }
}

private fun DrawScope.drawCube(center: Offset, unit: Float, angle: Float, color: Color, alpha: Float) {
    val c = cos(angle)
    val s = sin(angle)
    val vertices = listOf(
        floatArrayOf(-.5f, -.5f, -.5f), floatArrayOf(.5f, -.5f, -.5f),
        floatArrayOf(.5f, .5f, -.5f), floatArrayOf(-.5f, .5f, -.5f),
        floatArrayOf(-.5f, -.5f, .5f), floatArrayOf(.5f, -.5f, .5f),
        floatArrayOf(.5f, .5f, .5f), floatArrayOf(-.5f, .5f, .5f)
    ).map { vertex ->
        val x = vertex[0] * c - vertex[2] * s
        val z = vertex[0] * s + vertex[2] * c
        Offset(center.x + (x - z) * unit * .78f, center.y + (vertex[1] * .9f + (x + z) * .39f) * unit)
    }
    val faces = listOf(
        listOf(0, 1, 2, 3), listOf(1, 5, 6, 2), listOf(4, 5, 6, 7)
    )
    faces.forEachIndexed { faceIndex, indices ->
        val path = Path().apply {
            moveTo(vertices[indices[0]].x, vertices[indices[0]].y)
            indices.drop(1).forEach { lineTo(vertices[it].x, vertices[it].y) }
            close()
        }
        drawPath(path, color.copy(alpha = alpha * (1f - faceIndex * .18f)))
        drawPath(path, Color.White.copy(alpha = alpha * .35f), style = Stroke(width = 1.2f))
    }
}

private fun DrawScope.drawKineticType(t: Float, salt: Float) {
    val left = size.width * .11f
    val top = size.height * .28f
    val span = size.width * .78f
    repeat(8) { index ->
        val progress = (index / 7f + .12f * sin(t + salt + index * .7f)).coerceIn(0f, 1f)
        val y = top + index * size.height * .052f
        val barWidth = span * (.22f + .66f * progress)
        drawLine(
            rewindPalette[index % rewindPalette.size].copy(alpha = .10f + .10f * progress),
            Offset(left, y), Offset(left + barWidth, y),
            strokeWidth = if (index == 0 || index == 7) 3f else 1.5f,
            cap = StrokeCap.Round
        )
    }
    val x = size.width * (.83f + .035f * sin(t + salt))
    drawLine(Color.White.copy(alpha = .12f), Offset(x, top - 24f), Offset(x, top + size.height * .42f), 1.5f)
}

private fun DrawScope.drawBloom(t: Float, salt: Float) {
    val center = Offset(size.width * .5f, size.height * .54f)
    val maxRadius = size.minDimension * (.25f + .035f * sin(t + salt))
    repeat(12) { index ->
        val angle = index * 2f * PI.toFloat() / 12f + t * .08f + salt
        val length = maxRadius * (.72f + .28f * sin(t * .6f + index * 1.3f))
        val width = maxRadius * .22f
        val ux = cos(angle)
        val uy = sin(angle)
        val px = -uy
        val py = ux
        val tip = Offset(center.x + ux * length, center.y + uy * length)
        val shoulder = Offset(center.x + ux * length * .55f, center.y + uy * length * .55f)
        val path = Path().apply {
            moveTo(center.x, center.y)
            quadraticTo(shoulder.x + px * width, shoulder.y + py * width, tip.x, tip.y)
            quadraticTo(shoulder.x - px * width, shoulder.y - py * width, center.x, center.y)
            close()
        }
        drawPath(path, rewindPalette[index % rewindPalette.size].copy(alpha = .16f))
        drawPath(path, Color.White.copy(alpha = .13f), style = Stroke(width = 1f))
    }
    drawCircle(Color.White.copy(alpha = .16f), maxRadius * .08f, center)
}

private fun DrawScope.drawShatter(t: Float, salt: Float) {
    val center = Offset(size.width * .5f, size.height * .46f)
    val extent = size.minDimension * .34f
    repeat(18) { index ->
        val angle = salt + index * 2f * PI.toFloat() / 18f
        val travel = extent * (.45f + .22f * sin(t * .55f + index * 2.1f))
        val cx = center.x + cos(angle) * travel
        val cy = center.y + sin(angle) * travel
        val width = size.minDimension * (.018f + (index % 4) * .006f)
        val height = size.minDimension * (.035f + (index % 3) * .012f)
        val path = Path().apply {
            moveTo(cx, cy - height)
            lineTo(cx + cos(angle + .42f) * width, cy + sin(angle + .42f) * width)
            lineTo(cx + cos(angle + 2.35f) * height, cy + sin(angle + 2.35f) * height)
            lineTo(cx - cos(angle + .6f) * width, cy - sin(angle + .6f) * width)
            close()
        }
        drawPath(path, rewindPalette[index % rewindPalette.size].copy(alpha = .13f))
        drawPath(path, Color.White.copy(alpha = .16f), style = Stroke(width = 1f))
    }
}

private fun DrawScope.drawCoverCascade(t: Float, salt: Float) {
    val cardWidth = size.width * .265f
    val cardHeight = size.height * .175f
    val stride = cardWidth * .80f
    val cycle = 2f * PI.toFloat()
    // The travel distance is seven tiles per loop: the palette repeats every seven tiles,
    // so the animation returns to the exact same artwork at the loop boundary.
    val progress = ((t + salt) % cycle) / cycle
    val travel = progress * stride * rewindPalette.size

    repeat(3) { row ->
        val direction = if (row % 2 == 0) -1f else 1f
        val rowY = size.height * (.355f + row * .145f)
        // Extra tiles beyond both edges hide the wrap and keep every row continuously filled.
        val shift = direction * travel
        val firstColumn = kotlin.math.floor((-cardWidth * .5f - shift - stride * .5f) / stride).toInt() - 1
        val lastColumn = kotlin.math.ceil((size.width + cardWidth * .5f - shift - stride * .5f) / stride).toInt() + 1
        for (column in firstColumn..lastColumn) {
            val paletteIndex = ((column % rewindPalette.size) + rewindPalette.size) % rewindPalette.size
            val localIndex = paletteIndex.toFloat()
            val x = column * stride + shift + stride * .5f
            val bob = sin(t + row * 1.7f + localIndex * .71f) * size.height * .008f
            val angle = (if (row % 2 == 0) -1f else 1f) * (7f + sin(t + localIndex) * 1.3f)
            val center = Offset(x, rowY + bob)
            val cardColor = rewindPalette[paletteIndex]

            // Offset, colorful sleeves with a translucent disc and a dark folded corner echo
            // the supplied collage while remaining subdued beneath each chapter's real content.
            rotate(angle, pivot = center) {
                val topLeft = Offset(center.x - cardWidth * .5f, center.y - cardHeight * .5f)
                drawRect(cardColor.copy(alpha = .22f), topLeft, Size(cardWidth, cardHeight))

                val fold = Path().apply {
                    moveTo(topLeft.x, topLeft.y)
                    lineTo(topLeft.x + cardWidth * .32f, topLeft.y)
                    lineTo(topLeft.x, topLeft.y + cardHeight * .54f)
                    close()
                }
                drawPath(fold, Color(0xFF101014).copy(alpha = .42f))
                drawCircle(
                    color = Color.White.copy(alpha = .19f),
                    radius = cardHeight * .31f,
                    center = Offset(center.x + cardWidth * .18f, center.y - cardHeight * .05f)
                )
                drawRect(
                    color = Color.White.copy(alpha = .19f),
                    topLeft = topLeft,
                    size = Size(cardWidth, cardHeight),
                    style = Stroke(width = 1f)
                )
            }
        }
    }
}

private fun DrawScope.drawEclipse(t: Float, salt: Float) {
    val center = Offset(size.width * .74f, size.height * .32f)
    val radius = size.minDimension * (.14f + .015f * sin(t + salt))
    repeat(5) { index ->
        drawCircle(
            rewindPalette[(index + 1) % rewindPalette.size].copy(alpha = .10f - index * .012f),
            radius * (1.25f + index * .27f), center,
            style = Stroke(width = size.minDimension * (.008f - index * .0008f).coerceAtLeast(.002f))
        )
    }
    drawCircle(Color(0xFFFFC66E).copy(alpha = .18f), radius * 1.05f, center)
    drawCircle(Color(0xFF090811), radius * .82f, center + Offset(radius * .33f, -radius * .08f))
    repeat(22) { index ->
        val x = size.width * (((index * 43 + 7) % 97) / 97f)
        val y = size.height * (((index * 29 + 13) % 89) / 100f)
        drawCircle(Color.White.copy(alpha = .12f + .08f * sin(t + index)), 1.2f + index % 2, Offset(x, y))
    }
}

private fun DrawScope.drawSoundEngine(t: Float, salt: Float) {
    val center = Offset(size.width * .5f, size.height * .48f)
    val base = size.minDimension * .10f
    repeat(7) { index ->
        val radius = base + index * size.minDimension * .045f
        drawCircle(
            rewindPalette[index % rewindPalette.size].copy(alpha = .08f + .015f * sin(t + index + salt)),
            radius, center,
            style = Stroke(width = size.minDimension * .003f)
        )
    }
    repeat(64) { index ->
        val angle = index * 2f * PI.toFloat() / 64f
        val pulse = .5f + .5f * sin(angle * 4f + t + salt) * cos(angle * 3f - t * .6f)
        val inner = base * 1.05f
        val outer = base * (1.2f + pulse * 1.7f)
        drawLine(
            rewindPalette[index % rewindPalette.size].copy(alpha = .36f),
            center + Offset(cos(angle) * inner, sin(angle) * inner),
            center + Offset(cos(angle) * outer, sin(angle) * outer),
            strokeWidth = size.minDimension * .003f,
            cap = StrokeCap.Round
        )
    }
}

private fun rotatedRect(center: Offset, width: Float, height: Float, degrees: Float): Path {
    val radians = degrees * PI.toFloat() / 180f
    val c = cos(radians)
    val s = sin(radians)
    val halfWidth = width / 2f
    val halfHeight = height / 2f
    val corners = listOf(
        Offset(-halfWidth, -halfHeight), Offset(halfWidth, -halfHeight),
        Offset(halfWidth, halfHeight), Offset(-halfWidth, halfHeight)
    ).map { point -> Offset(center.x + point.x * c - point.y * s, center.y + point.x * s + point.y * c) }
    return Path().apply {
        moveTo(corners[0].x, corners[0].y)
        corners.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
}

private fun absFloat(value: Float): Float = if (value < 0f) -value else value

private val rewindPalette = listOf(
    Color(0xFFD9FF31), Color(0xFFFF5A2E), Color(0xFFFF4B98), Color(0xFFFFF6E6),
    Color(0xFF8A6CFF), Color(0xFF54D8C8), Color(0xFFFFD72E)
)
