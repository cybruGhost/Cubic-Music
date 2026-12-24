package app.it.fast4x.rimusic.ui.screens.rewind.slides

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.it.fast4x.rimusic.ui.screens.rewind.TopSong
import kotlin.math.sin

/** A visual breath between chart chapters: ten real covers move as one kinetic constellation. */
@Composable
fun RewindTopTenInterludeCard(
    songs: List<TopSong>,
    year: Int,
    page: Int,
    pageCount: Int,
    active: Boolean,
    onNext: () -> Unit,
) {
    val motion = rewindChapterPhase(active, 8_600)
    val topTen = songs.take(10)
    RewindStoryShell(
        page = page,
        pageCount = pageCount,
        background = Color(0xFF11101B),
        progressColor = RewindPink,
        onNext = onNext,
        backgroundArt = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val center = androidx.compose.ui.geometry.Offset(size.width * .5f, size.height * .47f)
                val radius = size.minDimension * (.21f + .012f * sin(motion.value))
                // Warm, layered petal geometry takes its cue from the supplied abstract canvas.
                repeat(10) { index ->
                    val rotation = index * 36f + sin(motion.value * .35f) * 3.5f
                    drawContext.transform.rotate(rotation, center)
                    val petal = androidx.compose.ui.graphics.Path().apply {
                        moveTo(center.x, center.y)
                        cubicTo(center.x - radius * .42f, center.y - radius * .48f,
                            center.x - radius * .34f, center.y - radius * 1.55f,
                            center.x, center.y - radius * 1.92f)
                        cubicTo(center.x + radius * .34f, center.y - radius * 1.55f,
                            center.x + radius * .42f, center.y - radius * .48f,
                            center.x, center.y)
                        close()
                    }
                    val petals = listOf(RewindOrange, RewindPink, RewindCream, RewindPurple)
                    drawPath(petal, petals[index % petals.size].copy(alpha = .075f + (index % 3) * .018f))
                    drawPath(petal, RewindCream.copy(alpha = .09f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
                    drawContext.transform.rotate(-rotation, center)
                }
                repeat(4) { index ->
                    drawCircle(RewindCream.copy(alpha = .07f - index * .012f),
                        radius * (.68f + index * .36f), center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
                }
                drawCircle(RewindOrange.copy(alpha = .16f), radius * .32f,
                    androidx.compose.ui.geometry.Offset(center.x + sin(motion.value) * radius * .12f,
                        center.y + kotlin.math.cos(motion.value) * radius * .16f))
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  repeat(3) { index ->
                      Text(
                          year.toString(),
                          color = if (index == 1) RewindOrange.copy(alpha = .055f) else RewindCream.copy(alpha = .045f),
                          fontSize = 58.sp,
                          lineHeight = 48.sp,
                          letterSpacing = (-3).sp,
                          fontWeight = FontWeight.Black,
                          textAlign = TextAlign.Center,
                          modifier = Modifier.graphicsLayer {
                              rotationZ = (index - 1) * 2.5f + sin(motion.value + index) * 1.5f
                              translationY = ((index - 1) * 30).dp.toPx()
                          },
                      )
                  }
              }
            }
        },
    ) {
        Column(Modifier.fillMaxSize()) {
            RewindKicker("THE SOUND OF $year", RewindPink)
            Spacer(Modifier.height(14.dp))
            Text("TEN TRACKS.\nONE YEAR.", color = RewindCream,
                fontSize = 38.sp, lineHeight = 37.sp, letterSpacing = (-2).sp,
                fontWeight = FontWeight.Black)
            Spacer(Modifier.height(8.dp))
            Text("A whole year, pressed into the songs you kept close.",
                color = RewindCream.copy(alpha = .70f), fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.weight(.5f))

            if (topTen.isEmpty()) {
                RewindEmptyState("A YEAR IN SONGS", "Your track constellation will appear as listening history grows.",
                    RewindCream, RewindPink)
            } else {
                val rows = topTen.chunked(5)
                rows.forEachIndexed { rowIndex, row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEachIndexed { columnIndex, item ->
                            val rank = rowIndex * 5 + columnIndex
                            Column(
                                Modifier.weight(1f).graphicsLayer {
                                    val offset = motion.value + rank * .59f
                                    translationY = sin(offset) * 8.dp.toPx()
                                    rotationZ = sin(offset * .7f) * 4f
                                    scaleX = .92f + (sin(offset + .5f) + 1f) * .04f
                                    scaleY = scaleX
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box {
                                    RewindArtworkWithFallback(
                                        imageUrl = item.song.thumbnailUrl,
                                        title = item.song.cleanTitle(),
                                        modifier = Modifier.size(if (rowIndex == 0) 58.dp else 52.dp),
                                        background = if (rank == 0) RewindOrange else RewindPurple,
                                    )
                                    Text("${rank + 1}", color = RewindCream, fontSize = 8.sp,
                                        lineHeight = 11.sp, fontWeight = FontWeight.Black,
                                        modifier = Modifier.align(Alignment.BottomEnd)
                                            .background(RewindInk.copy(alpha = .82f), RoundedCornerShape(5.dp))
                                            .padding(horizontal = 4.dp, vertical = 2.dp))
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(item.song.cleanTitle(), color = RewindCream.copy(alpha = .84f),
                                    fontSize = 7.sp, lineHeight = 9.sp, fontWeight = FontWeight.Bold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (rowIndex < rows.lastIndex) Spacer(Modifier.height(20.dp))
                }
            }
            Spacer(Modifier.weight(.6f))
            Text("TEN MEMORIES. KEEP GOING  →", color = RewindPink, fontSize = 9.sp,
                letterSpacing = 1.sp, fontWeight = FontWeight.Black)
        }
    }
}
