package app.it.fast4x.rimusic.ui.screens.rewind.slides

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.it.fast4x.rimusic.cleanPrefix
import app.it.fast4x.rimusic.ui.screens.rewind.RewindData
import app.kreate.android.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun RewindListenerAlignmentCard(
    data: RewindData,
    page: Int,
    pageCount: Int,
    active: Boolean,
    onNext: () -> Unit,
) {
    val badge = calculateListenerBadge(data)
    val plays = data.stats.totalPlays.coerceAtLeast(0)
    val uniqueShare = if (plays > 0) data.totalUniqueSongs.toFloat() / plays else 0f
    val repeatShare = if (plays > 0) data.mostPlayedSongCount.toFloat() / plays else 0f
    val identity = when {
        uniqueShare >= .65f -> "THE CURIOUS COLLECTOR"
        repeatShare >= .08f -> "THE RETURNER"
        data.daysWithMusic >= 200 -> "THE DAILY COMPANION"
        else -> "THE BALANCED LISTENER"
    }
    val topHour = data.stats.mostActiveHour?.hour
    val hourLabel = formatHourLabel(topHour)
    var genreLabels by remember(data.year) { mutableStateOf<List<String>>(emptyList()) }
    var genreLookupFinished by remember(data.year) { mutableStateOf(false) }

    LaunchedEffect(active, data.year, data.topSongs) {
        if (!active || genreLookupFinished) return@LaunchedEffect
        val matches = withTimeoutOrNull(6_000L) {
            withContext(Dispatchers.IO) {
                coroutineScope {
                    data.topSongs.take(5).map { topSong ->
                        async {
                            RewindSongWikiResolver.find(
                                topSong.song.cleanTitle(),
                                topSong.song.cleanArtistsText(),
                            )?.genre
                        }
                    }.mapNotNull { it.await()?.takeIf(String::isNotBlank) }
                }
            }
        }.orEmpty()
        genreLabels = matches.distinctBy { it.lowercase() }.take(3)
        genreLookupFinished = true
    }

    RewindStoryShell(
        page = page,
        pageCount = pageCount,
        background = RewindInk,
        progressColor = RewindCream,
        onNext = onNext,
        backgroundArt = {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(RewindPurple.copy(alpha = .23f), size.width * .31f, Offset(size.width * .94f, size.height * .20f))
                drawCircle(RewindPink.copy(alpha = .13f), size.width * .24f, Offset(size.width * .05f, size.height * .88f))
                rotate(-14f, Offset(size.width * .76f, size.height * .36f)) {
                    drawRoundRect(
                        color = RewindLime.copy(alpha = .09f),
                        topLeft = Offset(size.width * .58f, size.height * .26f),
                        size = Size(size.width * .38f, size.height * .14f),
                        cornerRadius = CornerRadius(28f, 28f),
                    )
                }
                rotate(11f, Offset(size.width * .20f, size.height * .72f)) {
                    drawRoundRect(
                        color = RewindPink.copy(alpha = .08f),
                        topLeft = Offset(size.width * .03f, size.height * .67f),
                        size = Size(size.width * .35f, size.height * .12f),
                        cornerRadius = CornerRadius(24f, 24f),
                    )
                }
            }
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 680.dp
            val titleSize = if (compact) 29.sp else 36.sp
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 13.dp),
            ) {
                RewindKicker("YOUR LISTENING ALIGNMENT • ${data.year}", RewindLime)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "A SOUND\nTHAT FITS YOU.",
                        color = RewindCream,
                        fontSize = titleSize,
                        lineHeight = titleSize * .94f,
                        letterSpacing = (-1.6).sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f),
                    )
                    Image(
                        painter = painterResource(R.drawable.rewind_kiss_lips),
                        contentDescription = null,
                        modifier = Modifier.size(if (compact) 42.dp else 54.dp).graphicsLayer { rotationZ = 10f },
                    )
                }

                Box(
                    Modifier.fillMaxWidth().weight(1f).padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AlignmentPaper(
                        modifier = Modifier.align(Alignment.Center).fillMaxWidth(.90f).height(if (compact) 170.dp else 205.dp)
                            .graphicsLayer { rotationZ = -4f },
                        color = RewindPink.copy(alpha = .85f),
                        title = "YOUR VIBE",
                    )
                    AlignmentPaper(
                        modifier = Modifier.align(Alignment.Center).fillMaxWidth(.91f).height(if (compact) 166.dp else 200.dp)
                            .graphicsLayer { rotationZ = 3f },
                        color = RewindBlue.copy(alpha = .82f),
                        title = "YOUR YEAR",
                    )
                    Column(
                        Modifier.fillMaxWidth().background(Color(0xFF15131C), RoundedCornerShape(20.dp))
                            .border(1.dp, RewindLime.copy(alpha = .62f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 17.dp, vertical = if (compact) 14.dp else 19.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp),
                    ) {
                        Text("YOUR LISTENING ALIGNMENT", color = RewindLime, fontSize = 8.sp,
                            fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text(identity, color = RewindCream, fontSize = if (compact) 20.sp else 25.sp,
                            lineHeight = if (compact) 22.sp else 27.sp, fontWeight = FontWeight.Black,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = when (identity) {
                                "THE CURIOUS COLLECTOR" -> "You covered plenty of ground—new songs kept finding their way into your year."
                                "THE RETURNER" -> "When a song felt right, you came back to it. Your year has a familiar favorite at its center."
                                "THE DAILY COMPANION" -> "Music showed up with you on ${formatRewindNumber(data.daysWithMusic.toLong())} different days."
                                else -> "You made room for both familiar favorites and new finds."
                            },
                            color = RewindCream.copy(alpha = .75f), fontSize = 11.sp, lineHeight = 15.sp,
                        )
                        Text("CUBIC INDEX  ${badge.index}", color = RewindLime, fontSize = 10.sp,
                            fontWeight = FontWeight.Black, letterSpacing = .7.sp)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    AlignmentStat("DAYS WITH MUSIC", formatRewindNumber(data.daysWithMusic.toLong()), Modifier.weight(1f))
                    AlignmentStat("SONGS EXPLORED", formatRewindNumber(data.totalUniqueSongs.toLong()), Modifier.weight(1f))
                    AlignmentStat("PEAK WINDOW", hourLabel, Modifier.weight(1f))
                }

                Column(
                    Modifier.fillMaxWidth().background(Color.White.copy(alpha = .055f), RoundedCornerShape(14.dp))
                        .border(1.dp, RewindCream.copy(alpha = .12f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = if (compact) 9.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("GENRE SIGNALS FROM YOUR TOP TRACKS", color = RewindOrange, fontSize = 8.sp,
                        fontWeight = FontWeight.Black, letterSpacing = .7.sp)
                    if (genreLabels.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            genreLabels.forEach { genre ->
                                Text(cleanPrefix(genre), color = RewindCream, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false).background(RewindPurple.copy(alpha = .35f), RoundedCornerShape(100.dp))
                                        .padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }
                        Text("Matched from published song descriptions; this is a clue from your top tracks, not a full-library genre census.",
                            color = RewindCream.copy(alpha = .55f), fontSize = 8.sp, lineHeight = 11.sp)
                    } else {
                        Text(
                            if (genreLookupFinished) "No reliable genre tags were found for your top tracks—your listening habits below still come from your history."
                            else "Checking reliable song references…",
                            color = RewindCream.copy(alpha = .65f), fontSize = 9.sp, lineHeight = 13.sp,
                        )
                    }
                }

                Text("A personal reading of your local listening history—not a global percentile.",
                    color = RewindCream.copy(alpha = .43f), fontSize = 8.sp, lineHeight = 11.sp)
            }
        }
    }
}

@Composable
private fun AlignmentPaper(modifier: Modifier, color: Color, title: String) {
    Column(
        modifier.background(color, RoundedCornerShape(18.dp)).padding(13.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(title, color = RewindCream.copy(alpha = .45f), fontSize = 7.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        Spacer(Modifier.height(5.dp))
        repeat(3) { index ->
            Box(Modifier.fillMaxWidth(if (index == 1) .54f else .76f).height(3.dp)
                .background(RewindCream.copy(alpha = .16f), RoundedCornerShape(100.dp)))
            if (index < 2) Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun AlignmentStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.background(Color.White.copy(alpha = .055f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(value, color = RewindCream, fontSize = 12.sp, fontWeight = FontWeight.Black,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, color = RewindCream.copy(alpha = .52f), fontSize = 6.sp, lineHeight = 8.sp,
            fontWeight = FontWeight.Black, letterSpacing = .35.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
