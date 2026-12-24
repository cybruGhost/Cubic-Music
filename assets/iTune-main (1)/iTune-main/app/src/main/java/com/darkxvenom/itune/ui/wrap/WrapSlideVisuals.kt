/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.ui.wrap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.timetravel.TopSongStat
import com.darkxvenom.itune.data.wrap.WrapSlideId
import com.darkxvenom.itune.data.wrap.WrapThemePreset
import com.darkxvenom.itune.data.wrap.YearWrapData
import com.darkxvenom.itune.ui.artist.theme.SFProDisplay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun WrapSlideBody(
    slide: WrapSlideId,
    data: YearWrapData,
    displayName: String,
    isActive: Boolean,
    subIndex: Int,
    selectedTheme: WrapThemePreset,
    onSelectTheme: (WrapThemePreset) -> Unit,
    onPlaySong: (TopSongStat) -> Unit,
    onSharePoster: () -> Unit,
    onReplayFromStart: () -> Unit,
) {
    val theme = sceneThemeFor(slide)
    val enterAnim = remember(slide) { Animatable(0f) }

    LaunchedEffect(isActive, slide) {
        if (isActive) {
            enterAnim.snapTo(0f)
            enterAnim.animateTo(
                1f,
                spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
            )
        }
    }

    val p = enterAnim.value.coerceIn(0f, 1f)
    val standardModifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(top = 62.dp, bottom = 14.dp)

    when (slide) {
        WrapSlideId.INTRO_GATE -> Box(standardModifier) { Slide01IntroGate(data, displayName, theme, p) }
        WrapSlideId.SOUND_PULSE_INTRO -> Box(standardModifier) { Slide02LifeMovesFast(data, theme, p) }
        WrapSlideId.TOTAL_MINUTES -> Box(standardModifier) { Slide03TotalMinutes(data, theme, p) }
        WrapSlideId.PLAYS_AND_PACE -> Box(standardModifier) { Slide04PlaysAndPace(data, theme, p) }
        WrapSlideId.LISTENING_AGE_TEASER -> Box(standardModifier) { SlideListeningAgeTeaser(data, theme, p) }
        WrapSlideId.LISTENING_AGE_REVEAL -> ListeningAgeNestedChapter(data, theme, if (isActive) subIndex else 0, p, isActive, onPlaySong)
        WrapSlideId.PEAK_MONTH_TEASER -> Box(standardModifier) { Slide05PeakMonthTeaser(data, theme, p) }
        WrapSlideId.PEAK_MONTH_REVEAL -> Box(standardModifier) { Slide06PeakMonthReveal(data, theme, p) }
        WrapSlideId.PEAK_DAY_MARATHON -> Box(standardModifier) { Slide07PeakDayRingTowers(data, theme, p) }
        WrapSlideId.CIRCADIAN_HOUR -> Box(standardModifier) { Slide08CircadianHour(data, theme, p) }
        WrapSlideId.WEEKLY_RHYTHM -> Box(standardModifier) { Slide09WeeklyRhythm(data, theme, p) }
        WrapSlideId.MONTH_BY_MONTH -> Box(standardModifier) { Slide10MonthEvolution(data, theme, p) }
        WrapSlideId.TOP_SONG_TEASER -> Box(standardModifier) { Slide11TopSongTeaser(data, theme, p) }
        WrapSlideId.TOP_SONG_REVEAL -> TopSongNestedChapter(data, theme, if (isActive) subIndex else 0, p, isActive, onPlaySong)
        WrapSlideId.TOP_5_SONGS -> Box(standardModifier) { Slide13Top5Songs(data, theme, p, onPlaySong) }
        WrapSlideId.DEEP_CUTS_LADDER -> Box(standardModifier) { Slide14DeepCutsStack(data, theme, p, onPlaySong) }
        WrapSlideId.TOP_ARTIST_TEASER -> Box(standardModifier) { Slide15TopArtistTeaser(data, theme, p) }
        WrapSlideId.TOP_ARTIST_REVEAL -> TopArtistNestedChapter(data, theme, if (isActive) subIndex else 0, p, isActive, onPlaySong)
        WrapSlideId.TOP_5_ARTISTS -> Box(standardModifier) { Slide17Top5Artists(data, theme, p) }
        WrapSlideId.TOP_ALBUM_REVEAL -> Box(standardModifier) { Slide18TopAlbumReveal(data, theme, p) }
        WrapSlideId.TOP_5_ALBUMS -> Box(standardModifier) { Slide19Top5Albums(data, theme, p) }
        WrapSlideId.BREADTH_DISCOVERY -> Box(standardModifier) { Slide20BreadthDiscovery(data, theme, p) }
        WrapSlideId.LISTENING_CLUB -> ListeningClubNestedChapter(data, theme, if (isActive) subIndex else 0, p, isActive)
        WrapSlideId.LISTENING_AURA -> Box(standardModifier) { Slide21ListeningAura(data, theme, p) }
        WrapSlideId.MEMBERSHIP_PASS -> Box(standardModifier) { Slide22IdentityPoster(data, displayName, theme, p) }
        WrapSlideId.FINAL_POSTER -> Box(standardModifier) {
            Slide23FinalPosterCarousel(
                data = data,
                displayName = displayName,
                selectedTheme = selectedTheme,
                onSelectTheme = onSelectTheme,
                onSharePoster = onSharePoster,
                onReplayFromStart = onReplayFromStart,
                anim = p,
            )
        }
    }
}

@Composable
private fun SlideListeningAgeTeaser(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        InkLabelBlock("ERA PULSE ${data.year}", theme.accent, Color(0xFF0A0B0F), 13)
        Spacer(Modifier.height(18.dp))
        Text(
            text = "What musical era\nreally raised you?",
            color = Color.White,
            fontSize = 35.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            fontFamily = SFProDisplay,
            modifier = Modifier.graphicsLayer {
                alpha = anim
                translationY = (1f - anim) * 26f
            },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "We analyzed every track's release era.",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

/** High-level choreographed `ic_itune_waves` 3D scaling & rotating reveal (no circle borders). */
@Composable
private fun HeroAnimatedWavesEmblem(
    tint: Color,
    sizeDp: Int = 88,
    anim: Float,
) {
    val inf = rememberInfiniteTransition(label = "wavesHero")
    val pulse by inf.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wavesScale",
    )
    Image(
        painter = painterResource(R.drawable.ic_itune_waves),
        contentDescription = "iTune",
        colorFilter = ColorFilter.tint(tint),
        modifier = Modifier
            .size(sizeDp.dp)
            .scale(pulse * (0.65f + 0.35f * anim))
            .graphicsLayer {
                rotationY = (1f - anim) * 38f
                cameraDistance = 12f * density
            },
    )
}

/** Bold editorial ink strip label block (matches Image 2 & Image 3 & Image 4 cleanly with zero borders). */
@Composable
private fun InkLabelBlock(
    text: String,
    bgColor: Color,
    textColor: Color,
    fontSize: Int = 22,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(bgColor)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            letterSpacing = (-0.5).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Slide01IntroGate(data: YearWrapData, displayName: String, theme: WrapSceneTheme, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        HeroAnimatedWavesEmblem(tint = Color.White, sizeDp = 88, anim = anim)
        Spacer(Modifier.height(26.dp))
        Text(
            text = "Hi ${displayName.ifBlank { "there" }},",
            color = theme.primaryInk,
            fontSize = 36.sp,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer {
                alpha = anim
                translationY = (1f - anim) * 28f
            },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "It's that time of year again.\nYour ${data.year} iTune Wrap is ready.",
            color = theme.secondaryInk,
            fontSize = 17.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { alpha = anim },
        )
    }
}

@Composable
private fun Slide02LifeMovesFast(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "${data.year} moved fast",
            color = theme.primaryInk,
            fontSize = 34.sp,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer {
                alpha = anim
                scaleX = 0.88f + 0.12f * anim
                scaleY = 0.88f + 0.12f * anim
            },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Luckily we took notes across ${data.activeDaysCount.coerceAtLeast(1)} days.",
            color = theme.secondaryInk,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

/** Matches Image 1: Extruded 3D Offset Numerals + Crisp Editorial Subcopy over Optical Arcs. */
@Composable
private fun Slide03TotalMinutes(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    val shownMins = (data.totalMinutes * anim).roundToInt()
    val eqDays = (data.totalListeningSec / 86400f).let { if (it < 1f) "<1" else "${it.roundToInt()}" }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "You listened.\nWe counted.",
            color = theme.primaryInk,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { alpha = anim },
        )
        Spacer(Modifier.height(20.dp))
        WrapExtrudedDisplayText(
            text = "%,d".format(shownMins),
            faceColor = theme.accent,
            extrudeColor = Color(0xFF0E0E10),
            fontSize = 68.sp,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "You listened for %,d minutes in ${data.year}.\nThat's $eqDays days non-stop.".format(shownMins),
            color = theme.secondaryInk,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

/** Matches Image 2: Cream background, 3D Pucks, bold solid black blocks with crisp white copy. */
@Composable
private fun Slide04PlaysAndPace(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Taste like yours\ncan't be slowed down.",
            color = theme.primaryInk,
            fontSize = 28.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
        )
        Spacer(Modifier.height(22.dp))
        InkLabelBlock("${data.totalPlays} total plays", Color(0xFF131315), Color(0xFFF3F0EA), 28)
        Spacer(Modifier.height(8.dp))
        InkLabelBlock("${data.longestStreakDays} day listening streak", Color(0xFF131315), Color(0xFFF3F0EA), 22)
        Spacer(Modifier.height(8.dp))
        InkLabelBlock("${data.activeDaysCount} active days", Color(0xFFFF3B24), Color.White, 22)
        Spacer(Modifier.height(8.dp))
        val avgMin = data.averageTrackSec / 60
        val avgSec = data.averageTrackSec % 60
        InkLabelBlock("${avgMin}m ${avgSec}s avg session", Color(0xFF131315), Color(0xFFF3F0EA), 20)
    }
}

@Composable
private fun Slide05PeakMonthTeaser(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        InkLabelBlock("ONE MONTH IN ${data.year}", theme.accent, Color(0xFF131315), 14)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Stood far louder\nthan all the rest.",
            color = theme.primaryInk,
            fontSize = 33.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            fontFamily = SFProDisplay,
            modifier = Modifier.graphicsLayer { alpha = anim },
        )
    }
}

/** Matches Image 8: Sculpted 3D Silk Ribbon Fan Canvas + Clean High-Impact Peak Month Typography. */
@Composable
private fun Slide06PeakMonthReveal(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    val peak = data.peakMonth
    val maxSec = (data.monthlyStats.maxOfOrNull { it.durationSec } ?: 1L).coerceAtLeast(1L)
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "My Longest Month",
            color = theme.secondaryInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = peak?.monthName ?: "2026",
            color = Color.White,
            fontSize = 44.sp,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (peak != null) {
                "${peak.minutes} minutes across ${peak.playCount} plays\nLed by ${peak.topArtistName ?: "your top rotation"}"
            } else {
                "${data.totalMinutes} minutes across ${data.year}"
            },
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 15.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))

        // Clean borderless 12-month symmetric architectural bars
        Row(
            modifier = Modifier.fillMaxWidth().height(110.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            data.monthlyStats.forEach { m ->
                val isPeak = peak != null && m.monthIndex == peak.monthIndex
                val frac = (m.durationSec.toFloat() / maxSec.toFloat()).coerceIn(0.08f, 1f)
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.74f)
                                .fillMaxHeight((frac * anim).coerceAtLeast(0.08f))
                                .background(if (isPeak) theme.accent else Color.White.copy(alpha = 0.45f)),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = m.shortName.take(1),
                        color = if (isPeak) theme.accent else Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        fontWeight = if (isPeak) FontWeight.Black else FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** Matches Image 9 style: Longest Single Day + Binge Song spotlight over Ring Towers. */
@Composable
private fun Slide07PeakDayRingTowers(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    val day = data.peakDay
    val binge = data.bingeRecord
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Spacer(Modifier.weight(1f))
        val art = day?.topSongArtwork ?: data.topSongs.firstOrNull()?.artworkUrl
        if (!art.isNullOrBlank()) {
            AsyncImage(
                model = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(124.dp)
                    .scale(0.8f + 0.2f * anim)
                    .clip(CircleShape),
            )
        }
        Spacer(Modifier.height(18.dp))
        InkLabelBlock("YOUR LOUDEST DAY", Color(0xFFF4D03F), Color(0xFF131315), 13)
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF131315).copy(alpha = 0.92f))
                .padding(16.dp),
        ) {
            Column {
                Text(
                    text = day?.displayDate ?: "Peak Listening Session",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = SFProDisplay,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${day?.minutes ?: data.busiestDayMinutes} minutes • ${day?.playCount ?: data.totalPlays} streams",
                    color = Color(0xFFF4D03F),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (binge != null && binge.playsInDay >= 2) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Replayed \"${binge.songTitle}\" ${binge.playsInDay} times on ${binge.dayDisplay}",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(34.dp))
    }
}

/** Matches Image 4 Cream Checker Warp + Clean 24-Hour Radial Clock. */
@Composable
private fun Slide08CircadianHour(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    val peakHr = data.peakHour
    val maxHr = (data.hourlyActivity.values.maxOrNull() ?: 1).coerceAtLeast(1)
    val amPm = if (peakHr < 12) "AM" else "PM"
    val hr12 = when {
        peakHr == 0 -> 12
        peakHr > 12 -> peakHr - 12
        else -> peakHr
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        InkLabelBlock("PEAK LISTENING HOUR", Color(0xFF131315), Color(0xFFF3F0EA), 13)
        Spacer(Modifier.height(14.dp))
        Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size(180.dp).clip(CircleShape).background(Color(0xFFF3F0EA)))
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val innerR = size.minDimension * 0.22f
                val maxBar = size.minDimension * 0.22f
                for (h in 0 until 24) {
                    val count = data.hourlyActivity[h] ?: 0
                    val ratio = (count.toFloat() / maxHr.toFloat()).coerceIn(0.10f, 1f)
                    val angle = ((h * 15f - 90f) * PI / 180.0)
                    val s = Offset(c.x + (cos(angle) * innerR).toFloat(), c.y + (sin(angle) * innerR).toFloat())
                    val e = Offset(
                        c.x + (cos(angle) * (innerR + maxBar * ratio * anim)).toFloat(),
                        c.y + (sin(angle) * (innerR + maxBar * ratio * anim)).toFloat(),
                    )
                    drawLine(
                        color = if (h == peakHr) theme.accent else Color(0xFF18181A).copy(alpha = 0.55f),
                        start = s,
                        end = e,
                        strokeWidth = if (h == peakHr) 7.dp.toPx() else 4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            Text("$hr12 $amPm", color = Color(0xFF131315), fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(16.dp))
        InkLabelBlock(data.personality.title, Color(0xFFFF3B24), Color.White, 20)
        Spacer(Modifier.height(8.dp))
        Text(
            text = data.personality.description,
            color = theme.primaryInk,
            fontSize = 13.5.sp,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.background(Color(0xFFF3F0EA).copy(alpha = 0.92f)).padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun Slide09WeeklyRhythm(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    val labels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val maxDay = (data.dailyActivity.values.maxOrNull() ?: 1).coerceAtLeast(1)

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        InkLabelBlock("${data.busiestDayName.uppercase()}S HIT HARDEST", theme.accent, Color(0xFF131315), 22)
        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(175.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            for (dow in 0..6) {
                val count = data.dailyActivity[dow] ?: 0
                val ratio = (count.toFloat() / maxDay.toFloat()).coerceIn(0.10f, 1f)
                val isTop = data.busiestDayName.startsWith(labels[dow], ignoreCase = true)
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .fillMaxHeight((ratio * anim).coerceAtLeast(0.10f))
                                .background(if (isTop) theme.accent else Color(0xFFF3F0EA)),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = labels[dow],
                        color = if (isTop) theme.accent else Color.White,
                        fontSize = 12.sp,
                        fontWeight = if (isTop) FontWeight.Black else FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** Matches Image 8: Year in Monthly Chapters over Sculpted Fan Ribbons. */
@Composable
private fun Slide10MonthEvolution(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    val active = remember(data) {
        data.monthlyStats.filter { it.playCount > 0 }.sortedByDescending { it.durationSec }.take(5).sortedBy { it.monthIndex }
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("My ${data.year} Music Evolution", color = theme.secondaryInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        if (active.isEmpty()) {
            Text("Keep streaming to unlock monthly chapters.", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
        } else {
            active.forEachIndexed { idx, m ->
                val p = ((anim * 1.4f) - idx * 0.08f).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .padding(vertical = 7.dp)
                        .graphicsLayer { alpha = p; translationX = (1f - p) * 28f },
                ) {
                    InkLabelBlock(
                        text = "${m.monthName.uppercase()} · ${m.minutes}M",
                        bgColor = if (m.monthIndex == data.peakMonth?.monthIndex) Color(0xFF1ED760) else Color(0xFFF3F0EA),
                        textColor = Color(0xFF131315),
                        fontSize = 13,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = m.topSongTitle ?: m.topArtistName ?: "Top Rotation",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun Slide11TopSongTeaser(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        HeroAnimatedWavesEmblem(tint = theme.accent, sizeDp = 96, anim = anim)
        Spacer(Modifier.height(26.dp))
        Text(
            text = "One song defined\nyour ${data.year}.",
            color = Color.White,
            fontSize = 36.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            fontFamily = SFProDisplay,
        )
    }
}

/** Matches Image 3: Top 5 Songs with white rectangular ink strips + square artwork on Charcoal Striped Columns. */
@Composable
private fun Slide13Top5Songs(data: YearWrapData, theme: WrapSceneTheme, anim: Float, onPlaySong: (TopSongStat) -> Unit) {
    val songs = data.topSongs.take(5)
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        InkLabelBlock("Your top songs", Color(0xFFF3F0EA), Color(0xFF131315), 22)
        Spacer(Modifier.height(16.dp))
        songs.forEachIndexed { idx, s ->
            val p = ((anim * 1.45f) - idx * 0.08f).coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .graphicsLayer { alpha = p; translationX = (1f - p) * -28f }
                    .clickable { onPlaySong(s) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${idx + 1}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(28.dp))
                AsyncImage(
                    model = s.artworkUrl,
                    contentDescription = null,
                    modifier = Modifier.size(54.dp).background(Color(0xFF2C2C2E)),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xFFF3F0EA))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text(s.title, color = Color(0xFF131315), fontSize = 14.5.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${s.artist} · ${s.playCount} plays", color = Color(0xFF131315).copy(alpha = 0.7f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Matches Image 7: Stacked colorful layers bento on Deep Violet with Rainbow Wave. */
@Composable
private fun Slide14DeepCutsStack(data: YearWrapData, theme: WrapSceneTheme, anim: Float, onPlaySong: (TopSongStat) -> Unit) {
    val deepCuts = if (data.topSongs.size > 5) data.topSongs.drop(5).take(5) else data.topSongs.take(5)
    val bandColors = listOf(Color(0xFFFF3D9A), Color(0xFF8DFF4F), Color(0xFFB566FF), Color(0xFFFF9F1C), Color(0xFF14C6FF))
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = if (data.topSongs.size > 5) "Songs #6 to #10" else "More Top Spins",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
        )
        Spacer(Modifier.height(16.dp))
        deepCuts.forEachIndexed { idx, s ->
            val rank = if (data.topSongs.size > 5) idx + 6 else idx + 1
            val bg = bandColors[idx % bandColors.size]
            val p = ((anim * 1.4f) - idx * 0.08f).coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .graphicsLayer { alpha = p; translationY = (1f - p) * 24f }
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg)
                    .clickable { onPlaySong(s) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("#$rank", color = Color(0xFF121214), fontWeight = FontWeight.Black, fontSize = 15.sp, modifier = Modifier.width(34.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.title, color = Color(0xFF121214), fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${s.artist} · ${s.playCount} plays", color = Color(0xFF121214).copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.PlayArrow, null, tint = Color(0xFF121214), modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun Slide15TopArtistTeaser(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        WrapExtrudedDisplayText(
            text = "#1",
            faceColor = Color(0xFFFFD60A),
            extrudeColor = Color(0xFF0E0E10),
            fontSize = 86.sp,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Out of ${data.uniqueArtistsCount.coerceAtLeast(1)} artists,\none stood above everyone.",
            color = Color.White,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
    }
}

/** Warm spotlight stage + crisp cream/coral ranked artist ink strips with portraits. */
@Composable
private fun Slide17Top5Artists(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    val artists = data.topArtists.take(5)
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Your top artists", color = theme.primaryInk, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = SFProDisplay)
        Spacer(Modifier.height(16.dp))
        artists.forEachIndexed { idx, a ->
            val p = ((anim * 1.45f) - idx * 0.08f).coerceIn(0f, 1f)
            val heroArt = data.artistMediaAssets[a.artistName.lowercase(java.util.Locale.ROOT)]?.heroArtworkUrl ?: a.artworkUrl
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .graphicsLayer { alpha = p; translationX = (1f - p) * -28f },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${idx + 1}", color = if (idx == 0) theme.accent else Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(26.dp))
                if (!heroArt.isNullOrBlank()) {
                    AsyncImage(
                        model = heroArt,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(if (idx == 0) 44.dp else 36.dp).clip(CircleShape).background(Color(0xFF28282C)),
                    )
                    Spacer(Modifier.width(10.dp))
                }
                InkLabelBlock(
                    text = a.artistName,
                    bgColor = if (idx == 0) theme.accent else Color(0xFFF3F0EA),
                    textColor = Color(0xFF131315),
                    fontSize = if (idx == 0) 22 else 18,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

/** Matches Image 4 Cream Checker Warp framing #1 Album. */
@Composable
private fun Slide18TopAlbumReveal(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    val album = data.topAlbums.firstOrNull()
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(204.dp)
                .scale(0.84f + 0.16f * anim)
                .background(Color(0xFF131315)),
            contentAlignment = Alignment.Center,
        ) {
            if (!album?.artworkUrl.isNullOrBlank()) {
                AsyncImage(model = album?.artworkUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Rounded.Album, null, tint = Color.White, modifier = Modifier.size(64.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        InkLabelBlock("ALBUM OF THE YEAR", Color(0xFFFF3B24), Color.White, 12)
        Spacer(Modifier.height(8.dp))
        InkLabelBlock(album?.albumName ?: "Your Top Album", Color(0xFF131315), Color(0xFFF3F0EA), 22)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${album?.artistName ?: ""} · ${(album?.durationSec ?: 0L) / 60} min · ${album?.playCount ?: 0} plays",
            color = Color(0xFF131315),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.background(Color(0xFFF3F0EA).copy(alpha = 0.92f)).padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** Matches Image 12 Right ("My Top Albums") collage + ranked list. */
@Composable
private fun Slide19Top5Albums(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    val albums = data.topAlbums.take(5)
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("My Top Albums", color = theme.primaryInk, fontSize = 25.sp, fontWeight = FontWeight.Black, fontFamily = SFProDisplay)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp), modifier = Modifier.padding(bottom = 16.dp)) {
            albums.take(3).forEachIndexed { idx, al ->
                AsyncImage(
                    model = al.artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(if (idx == 1) 114.dp else 94.dp)
                        .rotate(if (idx == 0) -6f else if (idx == 2) 6f else 0f)
                        .background(Color(0xFF28282C)),
                )
            }
        }
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            albums.forEachIndexed { idx, al ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF131315).copy(alpha = 0.88f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${idx + 1}", color = Color(0xFF8C86FF), fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.width(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(al.albumName, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${al.artistName} · ${al.durationSec / 60}m · ${al.playCount} plays", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun Slide20BreadthDiscovery(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("How wide\nyou explored.", color = Color(0xFF131315), fontSize = 32.sp, lineHeight = 35.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(20.dp))
        InkLabelBlock("${data.uniqueSongsCount} distinct songs", Color(0xFF131315), Color.White, 22)
        Spacer(Modifier.height(8.dp))
        InkLabelBlock("${data.uniqueArtistsCount} unique artists", Color(0xFFFF3B24), Color.White, 22)
        Spacer(Modifier.height(8.dp))
        InkLabelBlock("${data.uniqueAlbumsCount} real albums", Color(0xFF131315), Color.White, 22)
        Spacer(Modifier.height(8.dp))
        InkLabelBlock("${data.completionRatePercent}% tracks finished", Color(0xFF131315), Color(0xFF1ED760), 20)
    }
}

@Composable
private fun Slide21ListeningAura(data: YearWrapData, theme: WrapSceneTheme, anim: Float) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        InkLabelBlock("YOUR SOUND SIGNATURE", Color(data.aura.primaryHex), Color.White, 13)
        Spacer(Modifier.height(14.dp))
        Text(
            text = data.aura.title,
            color = Color.White,
            fontSize = 32.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = data.aura.subtitle,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 15.5.sp,
            lineHeight = 22.sp,
        )
        Spacer(Modifier.height(20.dp))
        data.aura.traits.take(3).forEach { trait ->
            Spacer(Modifier.height(6.dp))
            InkLabelBlock(trait, Color(0xFFF3F0EA), Color(0xFF131315), 16)
        }
    }
}

@Composable
private fun Slide22IdentityPoster(data: YearWrapData, displayName: String, theme: WrapSceneTheme, anim: Float) {
    val topArtist = data.topArtists.firstOrNull()
    val topSong = data.topSongs.firstOrNull()
    val listenerName = displayName.ifBlank { "iTune Listener" }
    val badgeArt = topArtist?.artworkUrl ?: topSong?.artworkUrl

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .graphicsLayer {
                alpha = anim
                translationY = (1f - anim) * 24f
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Structured Editorial VIP Listener Pass Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF141122).copy(alpha = 0.90f))
                .padding(18.dp),
        ) {
            // Top Pass Masthead Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InkLabelBlock("${data.year} LISTENER PASS", Color(0xFFFFD60A), Color(0xFF131315), 11)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_itune_waves),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "#${data.year} VERIFIED",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Hero Identity Row: Artist Portrait + Oversized Extruded Name + Club/Persona Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF5D2AE8)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!badgeArt.isNullOrBlank()) {
                        AsyncImage(
                            model = badgeArt,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = listenerName.take(1).uppercase(),
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    WrapExtrudedDisplayText(
                        text = listenerName,
                        faceColor = Color.White,
                        extrudeColor = Color(0xFFFF3E4D),
                        fontSize = 34.sp,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.align(Alignment.Start),
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFFF3E4D))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = data.personality.title,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        data.listeningClub?.let { club ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(club.clubColorHex))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = club.clubName,
                                    color = Color(0xFF131315),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 2x2 Vibrant Color-Blocked Bento Pass Grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PassStatTile(
                    value = "%,d m".format(data.totalMinutes),
                    label = "Listened",
                    bg = Color(0xFF5D2AE8),
                    ink = Color.White,
                    modifier = Modifier.weight(1f),
                )
                data.listeningAge?.let { age ->
                    PassStatTile(
                        value = "${age.ageYears}",
                        label = "Audio Age (${age.dominantDecadeLabel})",
                        bg = Color(0xFFFF3E4D),
                        ink = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                } ?: PassStatTile(
                    value = data.peakMonth?.shortName?.uppercase() ?: "ALL",
                    label = "Peak Month",
                    bg = Color(0xFFFF3E4D),
                    ink = Color.White,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PassStatTile(
                    value = "${data.longestStreakDays}d streak",
                    label = "${data.totalPlays} total streams",
                    bg = Color(0xFF1ED760),
                    ink = Color(0xFF131315),
                    modifier = Modifier.weight(1f),
                )
                PassStatTile(
                    value = topArtist?.artistName ?: "Top Artist",
                    label = topSong?.title ?: "${data.uniqueSongsCount} tracks",
                    bg = Color(0xFFF3F0EA),
                    ink = Color(0xFF131315),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(14.dp))

            // Footer Barcode & Stats Signature
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${data.uniqueSongsCount} SONGS • ${data.uniqueArtistsCount} ARTISTS",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = data.peakMonth?.monthName?.uppercase() ?: "${data.year}",
                    color = Color(0xFFFFD60A),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
            }
        }
    }
}

@Composable
private fun PassStatTile(
    value: String,
    label: String,
    bg: Color,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(
            text = value,
            color = ink,
            fontSize = 19.sp,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = ink.copy(alpha = 0.78f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Matches Image 5 + Image 12 + Image 15:
 * Horizontally swipeable 6-Poster Carousel + 6 Dots + Crisp White `Share` Pill + `Replay from beginning`.
 */
@Composable
private fun Slide23FinalPosterCarousel(
    data: YearWrapData,
    displayName: String,
    selectedTheme: WrapThemePreset,
    onSelectTheme: (WrapThemePreset) -> Unit,
    onSharePoster: () -> Unit,
    onReplayFromStart: () -> Unit,
    anim: Float,
) {
    val themes = WrapThemePreset.entries
    val initialIdx = themes.indexOf(selectedTheme).coerceAtLeast(0)
    val cardPagerState = rememberPagerState(initialPage = initialIdx, pageCount = { themes.size })
    val compassMotion = rememberCompassCardMotion()

    LaunchedEffect(cardPagerState.settledPage) {
        onSelectTheme(themes[cardPagerState.settledPage])
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        HorizontalPager(
            state = cardPagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { cardIdx ->
            val preset = themes[cardIdx]
            val pageOff = (cardPagerState.currentPage - cardIdx) + cardPagerState.currentPageOffsetFraction
            val absOff = abs(pageOff).coerceIn(0f, 1f)
            val activeWeight = (1f - absOff).coerceIn(0f, 1f)
            val accentColor = Color(preset.accentHex)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 6.dp)
                    .graphicsLayer {
                        val s = 1f - 0.08f * absOff
                        scaleX = s
                        scaleY = s
                        rotationY = pageOff * -18f + compassMotion.tiltY * activeWeight
                        rotationX = compassMotion.tiltX * activeWeight
                        cameraDistance = 16f * density
                    }
                    .shadow(
                        elevation = (18f * activeWeight + 4f).dp,
                        shape = RoundedCornerShape(18.dp),
                        ambientColor = accentColor.copy(alpha = 0.32f),
                        spotColor = accentColor.copy(alpha = 0.42f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                SpotifyStyleWrapSummaryCard(
                    data = data,
                    displayName = displayName,
                    preset = preset,
                    modifier = Modifier.fillMaxSize(),
                )
                Compass3DShineOverlay(
                    motion = compassMotion,
                    accent = accentColor,
                    activeWeight = activeWeight,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Pagination dots matching Image 15
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            themes.indices.forEach { i ->
                val active = i == cardPagerState.currentPage
                Box(
                    modifier = Modifier
                        .size(if (active) 7.dp else 5.5.dp)
                        .clip(CircleShape)
                        .background(if (active) Color.White else Color.White.copy(alpha = 0.35f)),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Crisp White "Share" Pill (exact match to Image 15) — appears ONLY on this final slide
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .clickable(onClick = onSharePoster)
                .padding(horizontal = 42.dp, vertical = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Share",
                color = Color(0xFF131315),
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = SFProDisplay,
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .clickable(onClick = onReplayFromStart)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Refresh, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Replay from beginning",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

/** Matches Image 5 & Image 12: Vertical `2026` extruded lettering beside square artwork + 2-column Top 5 + clean footer. */
@Composable
private fun SpotifyStyleWrapSummaryCard(
    data: YearWrapData,
    displayName: String,
    preset: WrapThemePreset,
    modifier: Modifier = Modifier,
) {
    val isLightLower = preset == WrapThemePreset.CRIMSON_NOIR || preset == WrapThemePreset.SOLAR_AMBER
    val lowerBg = if (isLightLower) Color(0xFFF3F0EA) else Color(0xFF1D1D1F)
    val lowerInk = if (isLightLower) Color(0xFF131315) else Color(0xFFF3F0EA)
    val accent = Color(preset.accentHex)
    val art = data.topArtists.firstOrNull()?.artworkUrl ?: data.topSongs.firstOrNull()?.artworkUrl

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(lowerBg),
    ) {
        // Upper Artwork Band with Optical Checker/Stripe Header + Vertical "2026" Typography
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.47f)
                .background(Color(0xFF18181A)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cols = 12
                val cw = size.width / cols
                val ch = size.height / 6f
                for (r in 0 until 6) {
                    for (c in 0 until cols) {
                        if ((r + c) % 2 == 0) {
                            drawRect(
                                color = if (c < 4) accent.copy(alpha = 0.85f) else Color(0xFFF3F0EA).copy(alpha = 0.9f),
                                topLeft = Offset(c * cw, r * ch),
                                size = androidx.compose.ui.geometry.Size(cw + 1f, ch + 1f),
                            )
                        }
                    }
                }
            }

            // Vertical Giant Year Label on Left Margin
            Text(
                text = "${data.year}",
                color = accent,
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
                fontFamily = SFProDisplay,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (-14).dp)
                    .rotate(-90f),
            )

            // Square Hero Artwork centered/right
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 18.dp, top = 16.dp, bottom = 14.dp)
                    .fillMaxWidth(0.74f)
                    .fillMaxHeight()
                    .background(Color(0xFF262629)),
            ) {
                if (!art.isNullOrBlank()) {
                    AsyncImage(model = art, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }

        // Lower Editorial Summary Section (zero borders)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.53f)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Top Artists", color = lowerInk.copy(alpha = 0.65f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    data.topArtists.take(5).forEachIndexed { idx, a ->
                        Text("${idx + 1}  ${a.artistName}", color = lowerInk, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Top Songs", color = lowerInk.copy(alpha = 0.65f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    data.topSongs.take(5).forEachIndexed { idx, s ->
                        Text("${idx + 1}  ${s.title}", color = lowerInk, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Minutes Listened", color = lowerInk.copy(alpha = 0.65f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("%,d".format(data.totalMinutes), color = lowerInk, fontSize = 24.sp, fontWeight = FontWeight.Black, fontFamily = SFProDisplay)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (data.listeningAge != null) "Peak Month · Age" else "Peak Month",
                        color = lowerInk.copy(alpha = 0.65f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = buildString {
                            append(data.peakMonth?.shortName ?: data.personality.title)
                            data.listeningAge?.let { append(" · ${it.ageYears}") }
                        },
                        color = lowerInk,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_itune_waves),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(lowerInk),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(displayName.ifBlank { "iTune" }, color = lowerInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Text("iTUNE WRAP ${data.year}", color = lowerInk, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
            }
        }
    }
}

@Composable
private fun BentoPlainStat(value: String, label: String, ink: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = ink, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = SFProDisplay)
        Text(label, color = ink.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

private data class CompassCardMotion(
    val tiltX: Float,
    val tiltY: Float,
    val compassX: Float,
    val compassY: Float,
    val ambientPhase: Float,
)

@Composable
private fun rememberCompassCardMotion(): CompassCardMotion {
    val sensor = rememberWrapSensorReading()

    val inf = rememberInfiniteTransition(label = "compassIdleShine")
    val ambientPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(11_000, easing = LinearEasing), RepeatMode.Restart),
        label = "compassIdlePhase",
    )

    val rawTiltX = (-sensor.tiltY * 13f).coerceIn(-13f, 13f)
    val rawTiltY = (sensor.tiltX * 13f + sensor.compassX * 5.5f).coerceIn(-15f, 15f)

    val spec = spring<Float>(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
    val smoothTiltX by animateFloatAsState(rawTiltX, spec, label = "cardTiltX")
    val smoothTiltY by animateFloatAsState(rawTiltY, spec, label = "cardTiltY")
    val smoothCompassX by animateFloatAsState(sensor.compassX, spec, label = "cardCompassX")
    val smoothCompassY by animateFloatAsState(sensor.compassY, spec, label = "cardCompassY")

    return CompassCardMotion(
        tiltX = smoothTiltX,
        tiltY = smoothTiltY,
        compassX = smoothCompassX,
        compassY = smoothCompassY,
        ambientPhase = ambientPhase,
    )
}

@Composable
private fun Compass3DShineOverlay(
    motion: CompassCardMotion,
    accent: Color,
    activeWeight: Float,
    modifier: Modifier = Modifier,
) {
    if (activeWeight <= 0.02f) return
    val shape = RoundedCornerShape(18.dp)
    Canvas(
        modifier = modifier
            .clip(shape),
    ) {
        val w = size.width
        val h = size.height
        val ambX = cos(motion.ambientPhase.toDouble()).toFloat() * 0.12f
        val ambY = sin(motion.ambientPhase.toDouble()).toFloat() * 0.12f

        val dirX = (motion.compassX * 0.85f + motion.tiltY / 14f + ambX).coerceIn(-1.3f, 1.3f)
        val dirY = (motion.compassY * 0.85f + motion.tiltX / 14f + ambY).coerceIn(-1.3f, 1.3f)

        // 1. Compass-steered diagonal metallic foil gleam
        val center = Offset(
            x = w * (0.5f + dirX * 0.36f),
            y = h * (0.48f + dirY * 0.32f),
        )
        val span = maxOf(w, h) * 0.65f
        val sweep = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                accent.copy(alpha = 0.12f * activeWeight),
                Color.White.copy(alpha = 0.28f * activeWeight),
                Color(0xFFEAEFFF).copy(alpha = 0.14f * activeWeight),
                Color.Transparent,
            ),
            start = Offset(center.x - span * (0.7f + dirX * 0.25f), center.y - span * (0.7f - dirY * 0.25f)),
            end = Offset(center.x + span * (0.7f + dirX * 0.25f), center.y + span * (0.7f - dirY * 0.25f)),
        )
        drawRect(brush = sweep, blendMode = BlendMode.Screen)

        // 2. Soft radial specular hotspot that tracks phone compass & tilt
        val hotspot = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f * activeWeight),
                accent.copy(alpha = 0.10f * activeWeight),
                Color.Transparent,
            ),
            center = center,
            radius = w * 0.70f,
        )
        drawRect(brush = hotspot, blendMode = BlendMode.Screen)

        // 3. 3D bevel rim-light border angled by compass heading
        val strokeW = 1.6.dp.toPx()
        val radiusPx = 18.dp.toPx()
        val rimBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.56f * activeWeight),
                accent.copy(alpha = 0.36f * activeWeight),
                Color.White.copy(alpha = 0.08f * activeWeight),
                Color.White.copy(alpha = 0.36f * activeWeight),
            ),
            start = Offset(w * (0.5f - dirX * 0.5f), h * (0.5f - dirY * 0.5f)),
            end = Offset(w * (0.5f + dirX * 0.5f), h * (0.5f + dirY * 0.5f)),
        )
        drawRoundRect(
            brush = rimBrush,
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            style = Stroke(width = strokeW),
        )
    }
}
