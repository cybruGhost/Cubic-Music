package app.it.fast4x.rimusic.ui.screens.rewind.slides

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.it.fast4x.rimusic.ui.screens.rewind.components.RewindMotionCanvas
import app.it.fast4x.rimusic.ui.screens.rewind.components.RewindRibbonMode
import app.it.fast4x.rimusic.ui.screens.rewind.RewindData
import kotlinx.coroutines.delay

@Composable
fun RewindIntroCard(
    data: RewindData,
    username: String,
    page: Int,
    pageCount: Int,
    active: Boolean,
    onNext: () -> Unit
) {
    val displayName = username.trim().ifBlank { "Music Fan" }
    val seed = data.stats.totalMinutes + data.stats.totalPlays.toLong()*13L +
        data.totalUniqueSongs.toLong()*29L + data.daysWithMusic.toLong()*47L + data.year
    RewindStoryShell(
        page = page, pageCount = pageCount,
        background = RewindInk, progressColor = RewindCream,
        onNext = null,
        backgroundArt = { RewindMotionCanvas(mode = RewindRibbonMode.KineticType, active = active, seed = seed) }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 580.dp
            Column(Modifier.fillMaxSize()) {
                RewindReveal(active, 50) { RewindKicker("CUBIC MUSIC / ${data.year}", RewindLime) }
                Spacer(Modifier.weight(.42f))
                RewindReveal(active, 130) {
                    Text("Hey, $displayName.", color = RewindCream, fontSize = if (compact) 19.sp else 23.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(10.dp))
                RewindReveal(active, 270) {
                    Text("THIS IS YOUR", color = RewindCream, fontSize = if (compact) 31.sp else 37.sp,
                        lineHeight = 38.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.4).sp)
                }
                RewindReveal(active, 390, direction = RewindRevealDirection.Left) {
                    Text(data.year.toString(), color = RewindLime, fontSize = if (compact) 72.sp else 92.sp,
                        lineHeight = if (compact) 73.sp else 94.sp, fontWeight = FontWeight.Black, letterSpacing = (-6).sp)
                }
                RewindReveal(active, 520, direction = RewindRevealDirection.Right) {
                    Text("REWIND.", color = RewindCream, fontSize = if (compact) 43.sp else 54.sp,
                        lineHeight = if (compact) 44.sp else 56.sp, fontWeight = FontWeight.Black, letterSpacing = (-3).sp)
                }
                RewindReveal(active, 680) {
                    RewindVinylScene(data.topSongs, active = active,
                        modifier = Modifier.fillMaxWidth().height(if (compact) 85.dp else 137.dp))
                }
                RewindReveal(active, 820) {
                    Text("A year only you could make.", color = RewindCream.copy(alpha = .78f), fontSize = 13.sp,
                        fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.weight(1f))
                RewindReveal(active, 970) {
                    Row(Modifier.fillMaxWidth().background(RewindLime, RoundedCornerShape(100.dp))
                        .clickable(onClick = onNext).padding(horizontal = 22.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("START MY REWIND", color = RewindInk, fontSize = 13.sp,
                            fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                        Text("→", color = RewindInk, fontSize = 21.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
