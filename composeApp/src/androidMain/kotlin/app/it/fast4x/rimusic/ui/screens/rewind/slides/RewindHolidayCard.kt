package app.it.fast4x.rimusic.ui.screens.rewind.slides

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** December-only seasonal interlude, drawn natively so it stays crisp and lightweight on phones. */
@Composable
fun RewindHolidayCard(
    year: Int,
    page: Int,
    pageCount: Int,
    active: Boolean,
    onNext: () -> Unit,
) {
    val phase = rewindChapterPhase(active, 7_600)
    val gold = Color(0xFFF3D89B)
    RewindStoryShell(
        page = page,
        pageCount = pageCount,
        background = Color(0xFF101417),
        progressColor = gold,
        onNext = onNext,
        backgroundArt = {
            Canvas(Modifier.fillMaxSize()) {
                val time = phase.value
                val garlandTop = size.height * .055f
                val garland = Path().apply {
                    moveTo(-size.width * .02f, garlandTop)
                    cubicTo(size.width * .20f, garlandTop + 42f, size.width * .78f,
                        garlandTop - 5f, size.width * 1.02f, garlandTop + 28f)
                }
                drawPath(garland, Color(0xFF829C74).copy(alpha = .60f), style = Stroke(width = 1.5f))
                repeat(18) { index ->
                    val fraction = (index + .5f) / 18f
                    val x = size.width * fraction
                    val y = garlandTop + 22f * sin(fraction * PI.toFloat()) + if (index % 2 == 0) 5f else 14f
                    val base = when (index % 3) {
                        0 -> Color(0xFFD9BD77)
                        1 -> Color(0xFFB95C61)
                        else -> Color(0xFF8FAE84)
                    }
                    val glow = .48f + .34f * ((sin(time + index * .65f) + 1f) / 2f)
                    drawCircle(base.copy(alpha = glow * .15f), 13f, Offset(x, y + 3f))
                    drawCircle(base.copy(alpha = glow), 4f, Offset(x, y + 3f))
                }

                // Falling snow is deterministic: no random allocations or recomposition per frame.
                repeat(22) { index ->
                    val seed = holidaySeed(index)
                    val x = seed * size.width
                    val speed = .045f + holidaySeed(index + 41) * .055f
                    val y = ((holidaySeed(index + 19) + time / (2f * PI.toFloat()) * speed) % 1f) * size.height
                    val radius = 1.4f + holidaySeed(index + 82) * 2.2f
                    drawCircle(Color.White.copy(alpha = .24f + holidaySeed(index + 123) * .25f), radius, Offset(x, y))
                }

                // Small rotating, star-built tree; restrained opacity keeps the greeting readable.
                val treeCenter = Offset(size.width * .83f, size.height * .78f)
                val treeHeight = size.minDimension * .34f
                repeat(64) { index ->
                    val progress = index / 63f
                    val arm = if (index % 2 == 0) 0f else PI.toFloat()
                    val angle = arm + time * .12f
                    val radius = treeHeight * .27f * progress + (holidaySeed(index + 201) - .5f) * 12f
                    val y = treeCenter.y - treeHeight * .43f + progress * treeHeight * .78f +
                        sin(angle) * radius * .14f
                    val x = treeCenter.x + cos(angle) * radius
                    val color = when (index % 9) {
                        0 -> Color(0xFFF08C84)
                        in 1..3 -> Color(0xFFF1D28D)
                        else -> Color(0xFFE8F3DF)
                    }
                    drawHolidayStar(Offset(x, y), 2.3f + holidaySeed(index + 307) * 1.8f,
                        color.copy(alpha = .25f + .42f * ((sin(time * 1.2f + index) + 1f) / 2f)))
                }
                drawHolidayStar(Offset(treeCenter.x, treeCenter.y - treeHeight * .49f), 8f,
                    gold.copy(alpha = .82f + .15f * sin(time * 1.6f)))
                drawRoundRect(Color(0xFF795B3B).copy(alpha = .48f),
                    topLeft = Offset(treeCenter.x - 4f, treeCenter.y + treeHeight * .36f),
                    size = Size(8f, 17f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f))
            }
        },
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.Start) {
            RewindKicker("A LITTLE DECEMBER MAGIC", gold)
            Spacer(Modifier.weight(1f))
            Text("HAPPY\nHOLIDAYS", color = Color(0xFFF7EBD1),
                fontSize = 50.sp, lineHeight = 49.sp, letterSpacing = (-2.7).sp,
                fontWeight = FontWeight.Black)
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth(.86f)
                    .background(Color(0xFF18201D).copy(alpha = .78f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Text(
                    "Wishing you warm moments, good music, and a little time to be with the people who feel like home.\n\nThanks for making $year part of your soundtrack.",
                    color = Color(0xFFF3E5C5).copy(alpha = .92f),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.weight(1.2f))
            Text("FROM CUBIC MUSIC, WITH LOVE   →", color = gold, fontSize = 9.sp,
                letterSpacing = 1.1.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        }
    }
}

private fun holidaySeed(index: Int): Float {
    val value = sin((index + 1) * 127.1f + 311.7f) * 43_758.5453f
    return value - kotlin.math.floor(value)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHolidayStar(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val path = Path()
    repeat(10) { point ->
        val angle = -PI.toFloat() / 2f + point * PI.toFloat() / 5f
        val r = if (point % 2 == 0) radius else radius * .42f
        val x = center.x + cos(angle) * r
        val y = center.y + sin(angle) * r
        if (point == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}
