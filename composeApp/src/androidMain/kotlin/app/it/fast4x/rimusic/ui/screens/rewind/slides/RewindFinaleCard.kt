package app.it.fast4x.rimusic.ui.screens.rewind.slides

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.it.fast4x.rimusic.ui.screens.rewind.components.RewindMotionCanvas
import app.it.fast4x.rimusic.ui.screens.rewind.components.RewindRibbonMode
import app.it.fast4x.rimusic.ui.screens.rewind.RewindData
import app.it.fast4x.rimusic.ui.screens.rewind.TopArtist
import app.it.fast4x.rimusic.ui.screens.rewind.TopSong

@Composable
fun RewindFinaleCard(
    data: RewindData,
    username: String,
    page: Int,
    pageCount: Int,
    active: Boolean,
    shareMode: Boolean,
    onShare: () -> Unit,
    onRestart: () -> Unit
) {
    val badge = calculateListenerBadge(data)
    val seed = data.stats.totalMinutes + data.stats.totalPlays.toLong()*13L +
        data.totalUniqueSongs.toLong()*29L + data.daysWithMusic.toLong()*47L + data.year
    RewindStoryShell(page = page, pageCount = pageCount, background = RewindInk,
        progressColor = RewindCream, onNext = null, showProgress = !shareMode, showBrand = true,
        backgroundArt = { RewindMotionCanvas(mode = RewindRibbonMode.Eclipse, active = active, seed = seed, freeze = shareMode) }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 700.dp
            val tight = maxHeight < 620.dp
            val gap = when {
                tight -> 4.dp
                compact -> 6.dp
                else -> 9.dp
            }
            Column(Modifier.fillMaxSize()) {
                FinaleReveal(active, shareMode, 30) { RewindKicker("CUBIC MUSIC / ANNUAL EDITION", RewindLime) }
                Spacer(Modifier.height(gap))
                FinaleReveal(active, shareMode, 100) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("MY YEAR\nIN SOUND.", color = RewindCream, fontSize = if (compact) 28.sp else 37.sp,
                            lineHeight = if (compact) 27.sp else 35.sp, letterSpacing = (-1.8).sp, fontWeight = FontWeight.Black)
                        Spacer(Modifier.weight(1f))
                        Text(data.year.toString(), color = RewindLime, fontSize = if (compact) 32.sp else 43.sp,
                            fontWeight = FontWeight.Black, letterSpacing = (-2).sp)
                    }
                }
                Spacer(Modifier.height(gap))
                FinaleReveal(active, shareMode, 200) {
                    Column(Modifier.fillMaxWidth().background(RewindLime, RoundedCornerShape(14.dp)).padding(horizontal = 15.dp, vertical = if (tight) 6.dp else 11.dp)) {
                        Text(formatRewindMinutes(data.stats.totalMinutes), color = RewindInk,
                            fontSize = if (compact) 35.sp else 47.sp, lineHeight = if (compact) 36.sp else 48.sp,
                            fontWeight = FontWeight.Black, letterSpacing = (-2).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("MINUTES IN MUSIC", color = RewindInk, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    }
                }
                Spacer(Modifier.height(gap))
                FinaleReveal(active, shareMode, 310) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PosterMetric("PLAYS", formatRewindNumber(data.stats.totalPlays.toLong()), Modifier.weight(1f))
                        PosterMetric("DAYS", formatRewindNumber(data.daysWithMusic.toLong()), Modifier.weight(1f))
                        PosterMetric("SONGS", formatRewindNumber(data.totalUniqueSongs.toLong()), Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(gap))
                FinaleReveal(active, shareMode, 440) {
                    FinaleSpotlight(data.topArtists.firstOrNull(), data.topSongs.take(5), compact)
                }
                Spacer(Modifier.height(gap))
                FinaleReveal(active, shareMode, 550) {
                    Row(Modifier.fillMaxWidth().border(1.dp, RewindCream.copy(alpha=.22f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = if (tight) 6.dp else 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("YOUR LISTENING IDENTITY", color = RewindOrange, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                            Text(badge.title, color = RewindCream, fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(username.trim().ifBlank { "Music Fan" }, color = RewindCream.copy(alpha=.6f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("INDEX ${badge.index}", color = RewindLime, fontSize = 19.sp, fontWeight = FontWeight.Black)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (!shareMode) {
                    FinaleReveal(active, false, 690) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.weight(1f).height(48.dp)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(RewindLime)
                                    .clickable(onClick = onShare),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "SHARE REWIND  ↗", color = RewindInk,
                                    fontSize = 11.sp, lineHeight = 14.sp,
                                    fontWeight = FontWeight.Black, letterSpacing = .55.sp,
                                    textAlign = TextAlign.Center, maxLines = 1,
                                )
                            }
                            Box(
                                modifier = Modifier.height(48.dp)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(RewindInk.copy(alpha = .58f))
                                    .border(1.dp, RewindCream.copy(alpha = .48f), RoundedCornerShape(100.dp))
                                    .clickable(onClick = onRestart)
                                    .padding(horizontal = 17.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "REPLAY  ↻", color = RewindCream,
                                    fontSize = 10.sp, lineHeight = 13.sp,
                                    fontWeight = FontWeight.Black, letterSpacing = .45.sp,
                                    textAlign = TextAlign.Center, maxLines = 1,
                                )
                            }
                        }
                    }
                } else {
                    Text("A YEAR ONLY YOU COULD MAKE.", color = RewindCream.copy(alpha=.7f), fontSize = 9.sp,
                        fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
            }
        }
    }
}

@Composable
private fun FinaleReveal(active: Boolean, shareMode: Boolean, delayMillis: Int, content: @Composable () -> Unit) {
    if (shareMode) content() else RewindReveal(active, delayMillis, content = content)
}

@Composable
private fun PosterMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.border(1.dp, RewindCream.copy(alpha=.22f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 8.dp)) {
        Text(value, color = RewindCream, fontSize = 18.sp, fontWeight = FontWeight.Black,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, color = RewindCream.copy(alpha=.65f), fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = .6.sp)
    }
}

@Composable
private fun FinaleSpotlight(
    topArtist: TopArtist?,
    topSongs: List<TopSong>,
    compact: Boolean,
) {
    val artistName = topArtist?.artist?.cleanName() ?: "Your top artist"
    val artistArtSize = if (compact) 50.dp else 66.dp
    val songArtSize = if (compact) 25.dp else 30.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RewindInk.copy(alpha = 0.92f), RoundedCornerShape(14.dp))
            .border(1.dp, RewindCream.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(artistArtSize)
                    .background(RewindInk.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                RewindArtistArtwork(
                    artistName = artistName,
                    primaryUrl = topArtist?.artist?.thumbnailUrl,
                    preferWikipedia = true,
                    circular = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "YOUR #1 ARTIST",
                    color = RewindLime,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.9.sp,
                )
                Text(
                    text = artistName,
                    color = RewindCream,
                    fontSize = if (compact) 17.sp else 21.sp,
                    lineHeight = if (compact) 18.sp else 22.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                topArtist?.let {
                    Text(
                        text = compactMetaMinutes(it.minutes),
                        color = RewindCream.copy(alpha = 0.62f),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Text(
            text = "YOUR TOP 5 SONGS",
            color = RewindPink,
            fontSize = 7.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp,
        )
        if (topSongs.isEmpty()) {
            Text("Keep listening—your song list will appear here.", color = RewindCream.copy(alpha = .6f), fontSize = 8.sp)
        } else {
            topSongs.forEachIndexed { index, topSong ->
                val isNumberOne = index == 0
                val songTitle = topSong.song.cleanTitle().ifBlank { "Untitled song" }
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .background(if (isNumberOne) RewindLime.copy(alpha = .14f) else RewindInk.copy(alpha = .30f), RoundedCornerShape(9.dp))
                        .padding(horizontal = if (isNumberOne) 8.dp else 6.dp, vertical = when {
                            isNumberOne && compact -> 6.dp
                            isNumberOne -> 8.dp
                            compact -> 2.dp
                            else -> 3.dp
                        }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isNumberOne) 8.dp else 6.dp),
                ) {
                    Text("${index + 1}", color = if (index == 0) RewindLime else RewindCream.copy(alpha = .55f),
                        fontSize = if (isNumberOne) 13.sp else 8.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.width(if (isNumberOne) 15.dp else 11.dp))
                    RewindArtworkWithFallback(
                        imageUrl = topSong.song.thumbnailUrl,
                        title = songTitle,
                        modifier = Modifier.size(if (isNumberOne) {
                            if (compact) 42.dp else 48.dp
                        } else songArtSize),
                        background = RewindRed,
                        foreground = RewindCream,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(songTitle, color = RewindCream,
                            fontSize = when {
                                isNumberOne && compact -> 11.sp
                                isNumberOne -> 13.sp
                                compact -> 8.sp
                                else -> 9.sp
                            },
                            lineHeight = when {
                                isNumberOne && compact -> 13.sp
                                isNumberOne -> 15.sp
                                compact -> 9.sp
                                else -> 10.sp
                            }, fontWeight = if (isNumberOne) FontWeight.Black else FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(topSong.song.cleanArtistsText().ifBlank { "${formatRewindNumber(topSong.minutes)} min" },
                            color = RewindCream.copy(alpha = .62f),
                            fontSize = if (isNumberOne) 8.sp else 6.sp,
                            lineHeight = if (isNumberOne) 10.sp else 7.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${formatRewindNumber(topSong.minutes)}m", color = RewindCream.copy(alpha = .66f),
                        fontSize = if (isNumberOne) 9.sp else 6.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}
