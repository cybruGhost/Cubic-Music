package app.it.fast4x.rimusic.ui.screens.rewind.slides

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.it.fast4x.rimusic.ui.screens.rewind.RewindData
import app.it.fast4x.rimusic.ui.screens.rewind.TopArtist
import app.it.fast4x.rimusic.ui.screens.rewind.TopSong
import kotlin.math.sin

enum class RewindHypeMoment { Opening, NumberOne, Artist, Finale }

/** Distinct, short chapter cards; every variant is grounded in the listener's actual history. */
@Composable
fun RewindHypeCard(
    data: RewindData,
    page: Int,
    pageCount: Int,
    active: Boolean,
    moment: RewindHypeMoment,
    topArtist: TopArtist? = null,
    topSong: TopSong? = null,
    featuredFavorite: Boolean = false,
    relatedSongs: List<TopSong> = emptyList(),
    onNext: () -> Unit,
) {
    val coverMotion = rewindChapterPhase(active, 7_200)
    val accent = when (moment) {
        RewindHypeMoment.Opening -> RewindLime
        RewindHypeMoment.NumberOne -> RewindOrange
        RewindHypeMoment.Artist -> RewindPurple
        RewindHypeMoment.Finale -> RewindPink
    }
    val title = when (moment) {
        RewindHypeMoment.Opening -> "YOUR YEAR\nOPENS UP."
        RewindHypeMoment.NumberOne -> if (featuredFavorite) "ONE YOU LOVED\nALONG THE WAY." else "THE REVEAL\nIS ALMOST HERE."
        RewindHypeMoment.Artist -> "ONE VOICE.\nALL YEAR."
        RewindHypeMoment.Finale -> "ALL THOSE MOMENTS.\nONE SOUND: YOU."
    }
    val subtitle = when (moment) {
        RewindHypeMoment.Opening -> "Step into the sound of ${data.year}. Every chapter is part of your story."
        RewindHypeMoment.NumberOne -> if (featuredFavorite)
            "A song currently in your favorites, liked by the end of ${data.year}. Your most-listened song is next."
        else "Your most-listened song is just ahead."
        RewindHypeMoment.Artist -> "The artist whose music kept finding its way into your year."
        RewindHypeMoment.Finale -> "The songs, artists and discoveries that made ${data.year} yours."
    }
    val featuredArtwork = when (moment) {
        RewindHypeMoment.Artist -> topArtist?.artist?.thumbnailUrl
        else -> topSong?.song?.thumbnailUrl
    }
    val featuredTitle = when (moment) {
        RewindHypeMoment.Artist -> topArtist?.artist?.cleanName() ?: "Your #1 artist"
        RewindHypeMoment.NumberOne -> topSong?.song?.cleanTitle() ?: "Your next chapter"
        else -> topSong?.song?.cleanTitle() ?: "Your #1 song"
    }
    val featuredSubtitle = when (moment) {
        RewindHypeMoment.Artist -> topArtist?.let { "${it.songCount} songs · ${formatRewindMinutes(it.minutes)} together" }
        else -> topSong?.let { "${it.song.cleanArtistsText()} · ${formatRewindNumber(it.playCount.toLong())} plays" }
    }

    RewindStoryShell(
        page = page,
        pageCount = pageCount,
        background = RewindInk,
        progressColor = accent,
        onNext = onNext,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 650.dp
            Column(Modifier.fillMaxSize()) {
                RewindReveal(active, 70, direction = RewindRevealDirection.Left) {
                    RewindKicker(
                        when (moment) {
                            RewindHypeMoment.Opening -> "REWIND / ${data.year}"
                            RewindHypeMoment.NumberOne -> "THE SONG THAT FOUND YOU / ${data.year}"
                            RewindHypeMoment.Artist -> "A YEAR IN THEIR SOUND / ${data.year}"
                            RewindHypeMoment.Finale -> "THE LAST PIECE / ${data.year}"
                        }, accent,
                    )
                }
                Spacer(Modifier.weight(.55f))
                RewindReveal(active, 160, distance = 34.dp, durationMillis = 720) {
                    Text(
                        title,
                        color = RewindCream,
                        fontSize = if (compact) 35.sp else 43.sp,
                        lineHeight = if (compact) 34.sp else 42.sp,
                        letterSpacing = (-2.2).sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(12.dp))
                RewindReveal(active, 300) {
                    Text(
                        subtitle,
                        color = RewindCream.copy(alpha = .72f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.weight(.65f))

                if (moment == RewindHypeMoment.Opening) {
                    RewindReveal(active, 450, scaleFrom = .94f, durationMillis = 780) {
                        Box(
                            Modifier.fillMaxWidth().height(if (compact) 82.dp else 112.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${data.year}  ·  CUBIC MUSIC",
                                color = accent.copy(alpha = .82f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.8.sp,
                            )
                        }
                    }
                } else {
                    RewindReveal(active, 430, scaleFrom = .92f, durationMillis = 760) {
                        when (moment) {
                            RewindHypeMoment.NumberOne -> FeaturedSongArtwork(
                                imageUrl = featuredArtwork,
                                title = featuredTitle,
                                subtitle = featuredSubtitle,
                                label = if (featuredFavorite) "A FAVORITE FROM YOUR LIBRARY" else "THE NEXT CHAPTER",
                                accent = accent,
                                compact = compact,
                                phase = coverMotion.value,
                            )
                            RewindHypeMoment.Artist -> ArtistChapterArtwork(
                                imageUrl = featuredArtwork,
                                title = featuredTitle,
                                subtitle = featuredSubtitle,
                                songs = relatedSongs,
                                compact = compact,
                                phase = coverMotion.value,
                            )
                            RewindHypeMoment.Finale -> Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.weight(1f).graphicsLayer {
                                    rotationZ = -5f + sin(coverMotion.value) * 1.8f
                                    translationY = sin(coverMotion.value) * 7.dp.toPx()
                                }) {
                                    HypeArtwork(topArtist?.artist?.thumbnailUrl,
                                        topArtist?.artist?.cleanName() ?: "Your top artist", RewindPurple, compact)
                                }
                                Box(Modifier.weight(1f).graphicsLayer {
                                    rotationZ = 5f - sin(coverMotion.value + 1.2f) * 1.8f
                                    translationY = sin(coverMotion.value + 1.2f) * 7.dp.toPx()
                                }) {
                                    HypeArtwork(topSong?.song?.thumbnailUrl,
                                        topSong?.song?.cleanTitle() ?: "Your top song", RewindOrange, compact)
                                }
                            }
                            RewindHypeMoment.Opening -> Unit
                        }
                    }
                }

                Spacer(Modifier.weight(.65f))
                RewindReveal(active, 620, direction = RewindRevealDirection.Up) {
                    Text(
                        "TAP TO CONTINUE   →",
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.25.sp,
                        textAlign = TextAlign.Start,
                        modifier = Modifier
                            .background(RewindCream.copy(alpha = .07f), RoundedCornerShape(100.dp))
                            .padding(horizontal = 15.dp, vertical = 11.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedSongArtwork(
    imageUrl: String?, title: String, subtitle: String?, label: String,
    accent: Color, compact: Boolean, phase: Float,
) {
    Row(
        Modifier.fillMaxWidth().background(accent.copy(alpha = .13f), RoundedCornerShape(20.dp)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RewindArtworkWithFallback(
            imageUrl = imageUrl,
            title = title,
            modifier = Modifier.size(if (compact) 96.dp else 132.dp).graphicsLayer {
                rotationZ = sin(phase) * 2f
                translationY = sin(phase + .7f) * 5.dp.toPx()
            },
            background = accent,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(label, color = accent, fontSize = 8.sp,
                fontWeight = FontWeight.Black, letterSpacing = .8.sp)
            Text(title, color = RewindCream, fontSize = if (compact) 17.sp else 20.sp,
                lineHeight = if (compact) 20.sp else 24.sp, fontWeight = FontWeight.Black,
                maxLines = 3, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, color = RewindCream.copy(alpha = .66f), fontSize = 10.sp,
                lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
private fun ArtistChapterArtwork(
    imageUrl: String?, title: String, subtitle: String?, songs: List<TopSong>, compact: Boolean, phase: Float,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RewindArtworkWithFallback(
                imageUrl = imageUrl,
                title = title,
                modifier = Modifier.size(if (compact) 104.dp else 138.dp).graphicsLayer {
                    rotationZ = sin(phase) * 2.5f
                    translationY = sin(phase + 1f) * 6.dp.toPx()
                },
                background = RewindPurple,
            )
            Column(Modifier.weight(1f).background(RewindPurple.copy(alpha = .18f), RoundedCornerShape(16.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("YOUR #1 ARTIST", color = RewindLime, fontSize = 8.sp,
                    fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                Text(title, color = RewindCream, fontSize = if (compact) 16.sp else 19.sp,
                    lineHeight = 22.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                subtitle?.let { Text(it, color = RewindCream.copy(alpha = .65f), fontSize = 9.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
        }
        if (songs.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                songs.take(3).forEach { item ->
                    Row(
                        Modifier.weight(1f).background(RewindCream.copy(alpha = .06f), RoundedCornerShape(9.dp))
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RewindArtworkWithFallback(item.song.thumbnailUrl, item.song.cleanTitle(),
                            Modifier.size(25.dp), background = RewindPurple)
                        Text(item.song.cleanTitle(), color = RewindCream.copy(alpha = .86f),
                            fontSize = 7.sp, lineHeight = 9.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun HypeArtwork(imageUrl: String?, title: String, accent: Color, compact: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().background(accent.copy(alpha = .14f), RoundedCornerShape(16.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        RewindArtworkWithFallback(
            imageUrl = imageUrl,
            title = title,
            modifier = Modifier.fillMaxWidth().height(if (compact) 122.dp else 166.dp),
            background = accent,
        )
        Text(title, color = RewindCream, fontSize = 11.sp, lineHeight = 14.sp,
            fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
