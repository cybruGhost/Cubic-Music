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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.artist.AppleArtistArtRepository
import com.darkxvenom.itune.data.artist.ArtistSignatureRepository
import com.darkxvenom.itune.data.artist.ArtistStateStore
import com.darkxvenom.itune.data.artist.CanvasArtwork
import com.darkxvenom.itune.data.artist.CanvasSource
import com.darkxvenom.itune.data.artist.SignatureInkTransformation
import com.darkxvenom.itune.data.timetravel.TopSongStat
import com.darkxvenom.itune.data.wrap.WrapArtistMediaAsset
import com.darkxvenom.itune.data.wrap.WrapListeningClub
import com.darkxvenom.itune.data.wrap.WrapSongMediaAsset
import com.darkxvenom.itune.data.wrap.WrapTimedLyric
import com.darkxvenom.itune.data.wrap.YearWrapData
import com.darkxvenom.itune.ui.artist.canvas.CanvasArtworkPlayer
import com.darkxvenom.itune.ui.artist.canvas.CanvasContentMode
import com.darkxvenom.itune.ui.artist.theme.SFProDisplay
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal enum class WrapSubTransition {
    BELOW_TO_UP,
    CORNER_SWEEP,
    CENTER_APERTURE,
}

private fun transitionModeForStep(subIndex: Int): WrapSubTransition = when (subIndex % 3) {
    1 -> WrapSubTransition.BELOW_TO_UP
    2 -> WrapSubTransition.CORNER_SWEEP
    else -> WrapSubTransition.CENTER_APERTURE
}

internal fun nestedSubTransitionSpec(
    targetSub: Int,
    initialSub: Int,
): ContentTransform {
    val forward = targetSub >= initialSub
    val mode = transitionModeForStep(if (forward) targetSub else initialSub)
    val ease = FastOutSlowInEasing

    return when (mode) {
        WrapSubTransition.BELOW_TO_UP -> {
            if (forward) {
                (slideInVertically(tween(460, easing = ease)) { it } +
                    scaleIn(tween(460, easing = ease), initialScale = 0.94f) +
                    fadeIn(tween(340, easing = ease))) togetherWith
                    (slideOutVertically(tween(380, easing = ease)) { -it / 5 } +
                        scaleOut(tween(380, easing = ease), targetScale = 0.93f) +
                        fadeOut(tween(260)))
            } else {
                (slideInVertically(tween(420, easing = ease)) { -it / 4 } +
                    scaleIn(tween(420, easing = ease), initialScale = 0.94f) +
                    fadeIn(tween(320))) togetherWith
                    (slideOutVertically(tween(380, easing = ease)) { it } +
                        fadeOut(tween(280)))
            }
        }
        WrapSubTransition.CORNER_SWEEP -> {
            if (forward) {
                (slideIn(tween(480, easing = ease)) { full ->
                    IntOffset((full.width * 0.48f).toInt(), (full.height * 0.42f).toInt())
                } + scaleIn(tween(480, easing = ease), initialScale = 0.88f, transformOrigin = TransformOrigin(1f, 1f)) +
                    fadeIn(tween(340))) togetherWith
                    (slideOut(tween(380, easing = ease)) { full ->
                        IntOffset(-(full.width * 0.28f).toInt(), -(full.height * 0.20f).toInt())
                    } + fadeOut(tween(260)))
            } else {
                (slideIn(tween(440, easing = ease)) { full ->
                    IntOffset(-(full.width * 0.36f).toInt(), -(full.height * 0.28f).toInt())
                } + fadeIn(tween(320))) togetherWith
                    (slideOut(tween(380, easing = ease)) { full ->
                        IntOffset((full.width * 0.48f).toInt(), (full.height * 0.42f).toInt())
                    } + scaleOut(tween(380, easing = ease), targetScale = 0.88f) +
                        fadeOut(tween(260)))
            }
        }
        WrapSubTransition.CENTER_APERTURE -> {
            if (forward) {
                (scaleIn(tween(460, easing = ease), initialScale = 0.80f, transformOrigin = TransformOrigin.Center) +
                    fadeIn(tween(360, easing = ease))) togetherWith
                    (scaleOut(tween(340, easing = ease), targetScale = 1.07f, transformOrigin = TransformOrigin.Center) +
                        fadeOut(tween(240)))
            } else {
                (scaleIn(tween(420, easing = ease), initialScale = 1.06f, transformOrigin = TransformOrigin.Center) +
                    fadeIn(tween(320))) togetherWith
                    (scaleOut(tween(340, easing = ease), targetScale = 0.82f, transformOrigin = TransformOrigin.Center) +
                        fadeOut(tween(240)))
            }
        }
    }
}

/**
 * Nested 3-screen deep-dive for Spotify-style Listening Age:
 * Sub 0 (Top bar visible): Image 5 crisp cream paper + giant solid/outlined age numeral.
 * Sub 1 (Top bar hidden - Below-to-Up): Era distribution bars + earliest & latest tracks.
 * Sub 2 (Top bar hidden - Center Aperture): Dominant Era Sonic Time Capsule spotlight.
 */
@Composable
internal fun ListeningAgeNestedChapter(
    data: YearWrapData,
    theme: WrapSceneTheme,
    subIndex: Int,
    anim: Float,
    isActive: Boolean,
    onPlaySong: (TopSongStat) -> Unit,
) {
    val age = data.listeningAge
    val topChromeOffset by animateDpAsState(
        targetValue = if (subIndex == 0) 62.dp else 16.dp,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "ageTopPad",
    )

    AnimatedContent(
        targetState = subIndex.coerceIn(0, 2),
        transitionSpec = { nestedSubTransitionSpec(targetState, initialState) },
        modifier = Modifier.fillMaxSize(),
        label = "ageNestedContent",
    ) { page ->
        when (page) {
            0 -> {
                // Image 5 fidelity: Cream ink paper + bold black heading + giant clean orange numeral + era sentence
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = topChromeOffset, bottom = 22.dp, start = 24.dp, end = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "Your listening age",
                        color = Color(0xFF151517),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = SFProDisplay,
                        letterSpacing = (-0.6).sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedAgeNumeral(
                        numberText = "${age?.ageYears ?: 24}",
                        fillColor = Color(0xFFFF3E24),
                        strokeColor = Color(0xFF131315),
                        anim = if (isActive) anim else 1f,
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = if (age != null) {
                            "You were into music from the ${age.dominantDecadeLabel}.\n${age.headlineComment}"
                        } else {
                            "Across ${data.uniqueSongsCount} tracks, your sound spanned fresh eras."
                        },
                        color = Color(0xFF1A1A1D),
                        fontSize = 17.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        fontFamily = SFProDisplay,
                    )
                }
            }
            1 -> {
                // Sub 1 (Below-to-Up, Top Bar Hidden): Solid Dark Archival Decade Breakdown + Oldest/Newest
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF121215))
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "YOUR ERA SPECTRUM",
                            color = Color(0xFFFF3E24),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Average release year: ${age?.averageReleaseYear ?: data.year}",
                            color = Color.White,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = SFProDisplay,
                        )
                        Spacer(Modifier.height(22.dp))

                        val shares = age?.decadeShares.orEmpty()
                        val maxShare = (shares.values.maxOrNull() ?: 100).coerceAtLeast(1)
                        shares.entries.take(5).forEachIndexed { idx, (decade, pct) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = decade.uppercase(),
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.width(56.dp),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White.copy(alpha = 0.08f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth((pct.toFloat() / maxShare).coerceIn(0.08f, 1f))
                                            .background(if (idx == 0) Color(0xFFFF3E24) else Color(0xFFF3F0EA)),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "$pct%",
                                    color = if (idx == 0) Color(0xFFFF3E24) else Color.White.copy(alpha = 0.85f),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(42.dp),
                                    textAlign = TextAlign.End,
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))
                        if (age?.earliestSongTitle != null && age.earliestYear != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF1D1D22))
                                    .padding(16.dp),
                            ) {
                                Column {
                                    Text(
                                        text = "OLDEST THROWBACK (${age.earliestYear})",
                                        color = Color(0xFFF4D03F),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.2.sp,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = age.earliestSongTitle,
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    age.earliestArtistName?.let { aName ->
                                        Text(
                                            text = aName,
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                // Sub 2 (Center Aperture, Top Bar Hidden): Defining Era Time Capsule Track over Canvas
                val anchorTrack = remember(data, age) {
                    val targetYr = age?.averageReleaseYear
                    data.topSongs.minByOrNull { s ->
                        val yr = data.songReleaseYears[s.songId] ?: targetYr ?: data.year
                        abs(yr - (targetYr ?: data.year))
                    } ?: data.topSongs.firstOrNull()
                }
                val asset = anchorTrack?.let { data.songMediaAssets[it.songId] }
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0E0F12))) {
                    WrapCanvasStage(
                        artworkUrl = anchorTrack?.artworkUrl,
                        canvasUrl = asset?.canvasUrl,
                        fallbackUrl = asset?.canvasFallbackUrl,
                        title = anchorTrack?.title,
                        artist = anchorTrack?.artist,
                        isActive = isActive,
                        scrimAlpha = 0.62f,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 26.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFF3F0EA))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "${age?.dominantDecadeLabel?.uppercase() ?: "ERA"} ANCHOR",
                                color = Color(0xFF131315),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.4.sp,
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        if (!anchorTrack?.artworkUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = anchorTrack?.artworkUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(190.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = anchorTrack != null) { anchorTrack?.let(onPlaySong) },
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = anchorTrack?.title ?: "Era Signature",
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            fontFamily = SFProDisplay,
                        )
                        Text(
                            text = anchorTrack?.artist.orEmpty(),
                            color = Color.White.copy(alpha = 0.80f),
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        val trackYr = anchorTrack?.let { data.songReleaseYears[it.songId] }
                        Text(
                            text = if (trackYr != null) "Released in $trackYr • Played ${anchorTrack.playCount}x in ${data.year}" else "${anchorTrack?.playCount ?: 0} plays",
                            color = Color(0xFFFFD60A),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Nested 4-screen deep-dive for #1 Song:
 * Sub 0 (Top bar visible): Hero reveal w/ Starburst + Play trigger.
 * Sub 1 (Top bar hidden - Below-to-Up): Full-bleed preloaded Canvas Video + Highlighted Lyrics.
 * Sub 2 (Top bar hidden - Diagonal Corner Sweep): Song Telemetry + Animated Artist Signature.
 * Sub 3 (Top bar hidden - Center Aperture): Typographic Lyric Quote Poster over Canvas.
 */
@Composable
internal fun TopSongNestedChapter(
    data: YearWrapData,
    theme: WrapSceneTheme,
    subIndex: Int,
    anim: Float,
    isActive: Boolean,
    onPlaySong: (TopSongStat) -> Unit,
) {
    val song = data.topSongs.firstOrNull()
    val songAsset = song?.let { data.songMediaAssets[it.songId] }
    val artistAsset = song?.artist?.let { data.artistMediaAssets[it.lowercase(Locale.ROOT)] }
        ?: data.topArtists.firstOrNull()?.let { data.artistMediaAssets[it.artistName.lowercase(Locale.ROOT)] }

    val topChromeOffset by animateDpAsState(
        targetValue = if (subIndex == 0) 62.dp else 14.dp,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "topSongPad",
    )

    AnimatedContent(
        targetState = subIndex.coerceIn(0, 3),
        transitionSpec = { nestedSubTransitionSpec(targetState, initialState) },
        modifier = Modifier.fillMaxSize(),
        label = "topSongNested",
    ) { page ->
        when (page) {
            0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = topChromeOffset, bottom = 18.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("YOUR #1 SONG", color = theme.primaryInk, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .size(224.dp)
                            .scale(0.84f + 0.16f * anim)
                            .clickable(enabled = song != null) { song?.let(onPlaySong) },
                        contentAlignment = Alignment.Center,
                    ) {
                        WrapStarburstBackdrop(outerColor = Color(0xFF131315), innerColor = Color(0xFFFFE600), modifier = Modifier.fillMaxSize())
                        Box(modifier = Modifier.size(166.dp).background(Color(0xFF18181A))) {
                            if (!song?.artworkUrl.isNullOrBlank()) {
                                AsyncImage(model = song?.artworkUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            } else {
                                Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(64.dp).align(Alignment.Center))
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Box(Modifier.background(Color(0xFF131315)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                        Text(song?.title ?: "Your Top Track", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(song?.artist ?: "Top Artist", color = theme.primaryInk, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${song?.playCount ?: 0} plays • ${(song?.durationSec ?: 0L) / 60} minutes",
                        color = theme.secondaryInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            1 -> {
                // Sub 1 (Below-to-Up, Top Bar Hidden): Full-Bleed Canvas + Live Preloaded Lyrics Overlay
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A0D))) {
                    WrapCanvasStage(
                        artworkUrl = song?.artworkUrl,
                        canvasUrl = songAsset?.canvasUrl,
                        fallbackUrl = songAsset?.canvasFallbackUrl,
                        title = song?.title,
                        artist = song?.artist,
                        isActive = isActive,
                        scrimAlpha = 0.48f,
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "ON HEAVY ROTATION",
                                color = Color(0xFF1ED760),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.6.sp,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = song?.title ?: "",
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = SFProDisplay,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = song?.artist ?: "",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        CanvasLyricsHighlightOverlay(
                            lyrics = songAsset?.lyricsLines.orEmpty(),
                            accent = Color(0xFF1ED760),
                            isActive = isActive,
                            fallbackSubtitle = "Played ${song?.playCount ?: 0} times across ${data.year}",
                        )
                    }
                }
            }
            2 -> {
                // Sub 2 (Corner Sweep, Top Bar Hidden): Obsession Telemetry + Animated Artist Ink Signature
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF16131C))
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "TRACK OBSESSION DOSSIER",
                            color = Color(0xFFFF9F0A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        val mins = (song?.durationSec ?: 0L) / 60L
                        val hoursTxt = if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "${mins}m"
                        Text(
                            text = "$hoursTxt locked into this single record.",
                            color = Color.White,
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = SFProDisplay,
                        )
                        Spacer(Modifier.height(22.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            DeepDiveMetricTile(
                                value = "${song?.playCount ?: 0}x",
                                label = "Total Spins",
                                accent = Color(0xFFFF9F0A),
                                modifier = Modifier.weight(1f),
                            )
                            val yr = song?.let { data.songReleaseYears[it.songId] }
                            DeepDiveMetricTile(
                                value = yr?.toString() ?: "${data.completionRatePercent}%",
                                label = if (yr != null) "Release Year" else "Completion",
                                accent = Color(0xFF1ED760),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        data.bingeRecord?.takeIf { it.songId == song?.songId && it.playsInDay >= 2 }?.let { binge ->
                            Spacer(Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .padding(14.dp),
                            ) {
                                Text(
                                    text = "Peak Binge: Replayed ${binge.playsInDay} times on ${binge.dayDisplay}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Spacer(Modifier.height(26.dp))
                        AnimatedArtistInkSignature(
                            artistName = song?.artist ?: "Artist",
                            asset = artistAsset,
                            inkColor = Color.White,
                            accentColor = Color(0xFFFF9F0A),
                            isActive = isActive,
                        )
                    }
                }
            }
            else -> {
                // Sub 3 (Center Aperture, Top Bar Hidden): Editorial Lyric Quote Poster Card over Motion Art
                val quote = remember(songAsset) {
                    songAsset?.lyricsLines?.filter { it.text.length >= 16 }?.take(3)
                        ?: songAsset?.lyricsLines?.take(3).orEmpty()
                }
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF121015))) {
                    WrapCanvasStage(
                        artworkUrl = song?.artworkUrl,
                        canvasUrl = songAsset?.canvasUrl,
                        fallbackUrl = songAsset?.canvasFallbackUrl,
                        title = song?.title,
                        artist = song?.artist,
                        isActive = isActive,
                        scrimAlpha = 0.66f,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 26.dp, vertical = 32.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFFF3B24))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text("LYRIC MOMENT", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                        }
                        Spacer(Modifier.height(16.dp))
                        if (quote.isNotEmpty()) {
                            quote.forEach { line ->
                                Text(
                                    text = line.text,
                                    color = Color.White,
                                    fontSize = 26.sp,
                                    lineHeight = 32.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = SFProDisplay,
                                    modifier = Modifier.padding(vertical = 3.dp),
                                )
                            }
                        } else {
                            Text(
                                text = "\"${song?.title ?: "Music"} carried your ${data.year}.\"",
                                color = Color.White,
                                fontSize = 28.sp,
                                lineHeight = 34.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = SFProDisplay,
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "— ${song?.title ?: ""} • ${song?.artist ?: ""}",
                            color = Color.White.copy(alpha = 0.82f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Nested 4-screen deep-dive for #1 Artist (explicitly requested by user):
 * Sub 0 (Top bar visible): Starburst #1 Artist Hero Reveal.
 * Sub 1 (Top bar hidden - Below-to-Up): Motion Canvas / Portrait + Real Animated Artist Ink Signature!
 * Sub 2 (Top bar hidden - Corner Sweep): Loops Canvas of Artist's Top Songs + Displays Preloaded Lyrics on Canvas!
 * Sub 3 (Top bar hidden - Center Aperture): Artist Devotion Dossier (all stats + artist's top songs list).
 */
@Composable
internal fun TopArtistNestedChapter(
    data: YearWrapData,
    theme: WrapSceneTheme,
    subIndex: Int,
    anim: Float,
    isActive: Boolean,
    onPlaySong: (TopSongStat) -> Unit,
) {
    val artist = data.topArtists.firstOrNull()
    val artistKey = artist?.artistName?.lowercase(Locale.ROOT).orEmpty()
    val artistAsset = data.artistMediaAssets[artistKey]
    val artistSongs = remember(data, artistKey) {
        data.artistTopTracks[artistKey].orEmpty()
            .ifEmpty {
                data.topSongs.filter { s ->
                    artist != null && s.artist.contains(artist.artistName, ignoreCase = true)
                }
            }
            .ifEmpty { data.topSongs.take(3) }
    }
    val featuredTrack = artistSongs.firstOrNull() ?: data.topSongs.firstOrNull()
    val featuredAsset = featuredTrack?.let { data.songMediaAssets[it.songId] }

    val topChromeOffset by animateDpAsState(
        targetValue = if (subIndex == 0) 62.dp else 14.dp,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "topArtistPad",
    )

    AnimatedContent(
        targetState = subIndex.coerceIn(0, 3),
        transitionSpec = { nestedSubTransitionSpec(targetState, initialState) },
        modifier = Modifier.fillMaxSize(),
        label = "topArtistNested",
    ) { page ->
        when (page) {
            0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = topChromeOffset, bottom = 18.dp, start = 22.dp, end = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier.size(214.dp).scale(0.8f + 0.2f * anim),
                        contentAlignment = Alignment.Center,
                    ) {
                        WrapStarburstBackdrop(outerColor = Color(0xFF131315), innerColor = Color(0xFF7BE875), modifier = Modifier.fillMaxSize())
                        val portrait = artistAsset?.heroArtworkUrl ?: artist?.artworkUrl
                        Box(modifier = Modifier.size(152.dp).background(Color(0xFF131315))) {
                            if (!portrait.isNullOrBlank()) {
                                AsyncImage(model = portrait, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            } else {
                                Icon(Icons.Rounded.Person, null, tint = Color.White, modifier = Modifier.size(64.dp).align(Alignment.Center))
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("TOP ARTIST OF ${data.year}", color = Color(0xFF7BE875), fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                    Text(
                        text = (artist?.artistName ?: "YOUR #1 ARTIST").uppercase(),
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(22.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${artist?.minutes ?: 0}m", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = SFProDisplay)
                            Text("Minutes Listened", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${artist?.playCount ?: 0}", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = SFProDisplay)
                            Text("Total Plays", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${artist?.sharePercent ?: 0}%", color = Color(0xFF7BE875), fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = SFProDisplay)
                            Text("Share of ${data.year}", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${artist?.uniqueSongCount ?: 1}", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = SFProDisplay)
                            Text("Unique Songs", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            1 -> {
                // Sub 1 (Below-to-Up, Top Bar Hidden): Artist Canvas Motion + Signed Autograph Edition!
                val motionUrl = artistAsset?.motionVideoUrl ?: featuredAsset?.canvasUrl
                val fallbackUrl = featuredAsset?.canvasFallbackUrl
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B0E0C))) {
                    WrapCanvasStage(
                        artworkUrl = artistAsset?.heroArtworkUrl ?: artist?.artworkUrl ?: featuredTrack?.artworkUrl,
                        canvasUrl = motionUrl,
                        fallbackUrl = fallbackUrl,
                        title = artist?.artistName,
                        artist = artist?.artistName,
                        isActive = isActive,
                        scrimAlpha = 0.52f,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "YOUR HEADLINER",
                                color = Color(0xFF7BE875),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.6.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = artist?.artistName ?: "Top Artist",
                                color = Color.White,
                                fontSize = 36.sp,
                                lineHeight = 38.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = SFProDisplay,
                            )
                            Text(
                                text = "${artist?.sharePercent ?: 0}% of every stream you played in ${data.year}",
                                color = Color.White.copy(alpha = 0.82f),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black.copy(alpha = 0.54f))
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                        ) {
                            AnimatedArtistInkSignature(
                                artistName = artist?.artistName ?: "Artist",
                                asset = artistAsset,
                                inkColor = Color.White,
                                accentColor = Color(0xFF7BE875),
                                isActive = isActive,
                            )
                        }
                    }
                }
            }
            2 -> {
                // Sub 2 (Corner Sweep, Top Bar Hidden): Cycles Canvas of Artist's Top Songs + Live Preloaded Lyrics!
                val showcaseTracks = remember(artistSongs, data.songMediaAssets) {
                    val withCanvasOrLyrics = artistSongs.filter { s ->
                        val ma = data.songMediaAssets[s.songId]
                        ma?.canvasUrl != null || ma?.lyricsLines?.isNotEmpty() == true
                    }
                    (if (withCanvasOrLyrics.isNotEmpty()) withCanvasOrLyrics else artistSongs).take(3)
                }
                var activeTrackIdx by remember(showcaseTracks) { mutableIntStateOf(0) }
                LaunchedEffect(isActive, showcaseTracks.size) {
                    if (!isActive || showcaseTracks.size <= 1) return@LaunchedEffect
                    while (true) {
                        delay(3400)
                        activeTrackIdx = (activeTrackIdx + 1) % showcaseTracks.size
                    }
                }
                val activeSong = showcaseTracks.getOrElse(activeTrackIdx) { featuredTrack }
                val activeMedia = activeSong?.let { data.songMediaAssets[it.songId] }

                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A0C))) {
                    WrapCanvasStage(
                        artworkUrl = activeSong?.artworkUrl ?: artistAsset?.heroArtworkUrl,
                        canvasUrl = activeMedia?.canvasUrl,
                        fallbackUrl = activeMedia?.canvasFallbackUrl,
                        title = activeSong?.title,
                        artist = activeSong?.artist,
                        isActive = isActive,
                        scrimAlpha = 0.52f,
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 22.dp, vertical = 26.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "SOUNDTRACK BY ${(artist?.artistName ?: "ARTIST").uppercase()}",
                                color = Color(0xFFFFD60A),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.4.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            // Track switcher pills for this artist's songs (Canvas cycles automatically!)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                showcaseTracks.forEachIndexed { idx, s ->
                                    val selected = idx == activeTrackIdx
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) Color(0xFFF3F0EA) else Color.White.copy(alpha = 0.16f))
                                            .clickable {
                                                activeTrackIdx = idx
                                                onPlaySong(s)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = s.title,
                                            color = if (selected) Color(0xFF131315) else Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        CanvasLyricsHighlightOverlay(
                            lyrics = activeMedia?.lyricsLines.orEmpty(),
                            accent = Color(0xFFFFD60A),
                            isActive = isActive,
                            fallbackSubtitle = "${activeSong?.title ?: ""} • ${activeSong?.playCount ?: 0} spins",
                        )
                    }
                }
            }
            else -> {
                // Sub 3 (Center Aperture, Top Bar Hidden): Artist Devotion Dossier + Top Tracks by This Artist
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF141816))
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp, vertical = 26.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "YOUR ${(artist?.artistName ?: "ARTIST").uppercase()} CATALOG",
                            color = Color(0xFF7BE875),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.5.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        val mins = artist?.minutes ?: 0L
                        val durLabel = if (mins >= 60L) "${mins / 60}h ${mins % 60}m together" else "${mins}m together"
                        Text(
                            text = durLabel,
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = SFProDisplay,
                        )
                        Spacer(Modifier.height(18.dp))

                        artistSongs.take(4).forEachIndexed { idx, s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (idx == 0) Color(0xFF202B22) else Color.White.copy(alpha = 0.08f))
                                    .clickable { onPlaySong(s) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = if (idx == 0) Color(0xFF7BE875) else Color.White.copy(alpha = 0.7f),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.width(24.dp),
                                )
                                AsyncImage(
                                    model = s.artworkUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF2C2C2E)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${s.playCount} plays • ${s.durationSec / 60}m", color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
                                }
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(18.dp))
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        AnimatedArtistInkSignature(
                            artistName = artist?.artistName ?: "Artist",
                            asset = artistAsset,
                            inkColor = Color.White.copy(alpha = 0.90f),
                            accentColor = Color(0xFF7BE875),
                            isActive = isActive,
                            compact = true,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Nested 2-screen deep-dive for Listening Club (Image 8 & Image 6 inspirations):
 * Sub 0 (Top bar visible): Matte noir checkerboard club poster.
 * Sub 1 (Top bar hidden - Center Aperture): Brushed 3D faceted medallion charm & club role badge.
 */
@Composable
internal fun ListeningClubNestedChapter(
    data: YearWrapData,
    theme: WrapSceneTheme,
    subIndex: Int,
    anim: Float,
    isActive: Boolean,
) {
    val club = data.listeningClub ?: WrapListeningClub(
        clubName = "Full-Track Purists",
        roleBadge = "Dedicated Listener",
        description = "Your rotation stood out across ${data.uniqueArtistsCount} artists.",
        clubColorHex = 0xFF1ED760L,
    )
    val topChromeOffset by animateDpAsState(
        targetValue = if (subIndex == 0) 62.dp else 14.dp,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "clubPad",
    )

    AnimatedContent(
        targetState = subIndex.coerceIn(0, 1),
        transitionSpec = { nestedSubTransitionSpec(targetState, initialState) },
        modifier = Modifier.fillMaxSize(),
        label = "clubNested",
    ) { page ->
        if (page == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = topChromeOffset, bottom = 22.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "Welcome to your ${data.year} Listening Club",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = club.clubName,
                    color = Color(0xFFF3F0EA),
                    fontSize = 38.sp,
                    lineHeight = 42.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    fontFamily = SFProDisplay,
                    modifier = Modifier.graphicsLayer {
                        val s = 0.90f + 0.10f * anim
                        scaleX = s
                        scaleY = s
                    },
                )
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .background(Color(club.clubColorHex))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = club.roleBadge.uppercase(),
                        color = Color(0xFF131315),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp,
                    )
                }
            }
        } else {
            // Sub 1 (Center Aperture, Top Bar Hidden): Image 6 Sculpted Brushed 3D Disc Charm Spotlight
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF121814))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val badgeCol = Color(club.clubColorHex)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(badgeCol)
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                    ) {
                        Text(club.roleBadge, color = Color(0xFF131315), fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = club.clubName,
                        color = Color.White,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        fontFamily = SFProDisplay,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = club.description,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(28.dp))
                    SculptedFacetedCharmEmblem(accentColor = badgeCol, isActive = isActive)
                }
            }
        }
    }
}

/** Plays preloaded Canvas video cleanly with pre-cached artwork underneath (zero blank/lag frames). */
@Composable
internal fun WrapCanvasStage(
    artworkUrl: String?,
    canvasUrl: String?,
    fallbackUrl: String?,
    title: String?,
    artist: String?,
    isActive: Boolean,
    scrimAlpha: Float = 0.50f,
) {
    val inf = rememberInfiniteTransition(label = "canvasStillZoom")
    val zoom by inf.animateFloat(
        initialValue = 1.02f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(9_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "zoomFrac",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().scale(zoom),
            )
        }
        if (!canvasUrl.isNullOrBlank() && isActive) {
            val canvasArtwork = remember(canvasUrl, fallbackUrl, title, artist) {
                CanvasArtwork(
                    url = canvasUrl,
                    fallbackUrl = fallbackUrl,
                    title = title,
                    artist = artist,
                    source = CanvasSource.SPOTIFY,
                )
            }
            CanvasArtworkPlayer(
                canvas = canvasArtwork,
                isPlaying = isActive,
                contentMode = CanvasContentMode.CROP,
                revealInstantly = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = scrimAlpha),
                            Color.Black.copy(alpha = scrimAlpha * 0.55f),
                            Color.Black.copy(alpha = (scrimAlpha + 0.34f).coerceAtMost(0.92f)),
                        ),
                    ),
                ),
        )
    }
}

/** Displays preloaded lyrics cleanly anchored over the looping Canvas motion backdrop. */
@Composable
private fun CanvasLyricsHighlightOverlay(
    lyrics: List<WrapTimedLyric>,
    accent: Color,
    isActive: Boolean,
    fallbackSubtitle: String,
) {
    var activeIdx by remember(lyrics) { mutableIntStateOf(0) }
    LaunchedEffect(isActive, lyrics.size) {
        if (!isActive || lyrics.size <= 1) return@LaunchedEffect
        while (true) {
            delay(2200)
            activeIdx = (activeIdx + 1) % lyrics.size
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black.copy(alpha = 0.58f))
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        if (lyrics.isEmpty()) {
            Text(
                text = fallbackSubtitle,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                fontFamily = SFProDisplay,
            )
        } else {
            val windowStart = (activeIdx - 1).coerceAtLeast(0).coerceAtMost((lyrics.size - 3).coerceAtLeast(0))
            val slice = lyrics.subList(windowStart, minOf(lyrics.size, windowStart + 3))
            slice.forEachIndexed { offset, line ->
                val isCurrent = (windowStart + offset) == activeIdx
                Text(
                    text = line.text,
                    color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.50f),
                    fontSize = if (isCurrent) 20.sp else 16.5.sp,
                    lineHeight = if (isCurrent) 25.sp else 21.sp,
                    fontWeight = if (isCurrent) FontWeight.Black else FontWeight.SemiBold,
                    fontFamily = SFProDisplay,
                    modifier = Modifier.padding(vertical = 3.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(3.dp)
                    .background(accent),
            )
        }
    }
}

/**
 * Renders the fonted artist name / wordmark / signature shown on the Artist Screen
 * ([ArtistSignatureRepository] SVG/PNG signature or [AppleArtistArtRepository] logoUrl),
 * falling back gracefully to clean editorial typography if no external signature exists.
 */
@Composable
internal fun AnimatedArtistInkSignature(
    artistName: String,
    asset: WrapArtistMediaAsset?,
    inkColor: Color,
    accentColor: Color,
    isActive: Boolean,
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val primaryArtist = remember(artistName) {
        artistName.split(",", "&", "•", "feat.", "Feat.")
            .firstOrNull()?.trim().orEmpty().ifBlank { artistName }
    }

    val cachedSig = remember(primaryArtist, asset) {
        asset?.signatureUrl ?: run {
            val base = ArtistSignatureRepository.effectiveBaseUrl(
                ArtistStateStore.signatureApiEnabled.value,
                ArtistStateStore.signatureApiUrl.value,
            )
            ArtistSignatureRepository.cached(primaryArtist, base)?.imageUrl
        }
    }
    var liveLogoUrl by androidx.compose.runtime.remember(primaryArtist, asset?.appleLogoUrl) {
        androidx.compose.runtime.mutableStateOf(
            asset?.appleLogoUrl
                ?: asset?.artistId?.let { AppleArtistArtRepository.cached(it)?.logoUrl }
                ?: AppleArtistArtRepository.cached("wrap_${primaryArtist.lowercase(Locale.ROOT)}")?.logoUrl,
        )
    }
    var liveLogoAspect by androidx.compose.runtime.remember(primaryArtist, asset?.logoAspect) {
        androidx.compose.runtime.mutableFloatStateOf(asset?.logoAspect ?: 2.4f)
    }

    LaunchedEffect(primaryArtist, liveLogoUrl) {
        if (liveLogoUrl == null && cachedSig == null) {
            val art = runCatching {
                AppleArtistArtRepository.artFor(
                    browseId = asset?.artistId ?: "wrap_${primaryArtist.lowercase(Locale.ROOT)}",
                    artistName = primaryArtist,
                    catalogue = { listOf(primaryArtist) },
                )
            }.getOrNull()
            if (art?.logoUrl != null) {
                liveLogoUrl = art.logoUrl
                liveLogoAspect = art.logoAspect
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        when {
            !cachedSig.isNullOrBlank() -> {
                val isSvg = asset?.signatureIsSvg ?: false
                val aspect = (asset?.signatureAspect ?: 2.4f).coerceIn(0.6f, 6f)
                val req = remember(cachedSig, isSvg) {
                    ImageRequest.Builder(context).data(cachedSig).apply {
                        if (isSvg) decoderFactory(SvgDecoder.Factory())
                        else transformations(SignatureInkTransformation)
                    }.build()
                }
                AsyncImage(
                    model = req,
                    contentDescription = "$artistName Signature",
                    colorFilter = if (isSvg) ColorFilter.tint(inkColor) else null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(if (compact) 48.dp else 68.dp)
                        .aspectRatio(aspect),
                )
            }
            !liveLogoUrl.isNullOrBlank() -> {
                val aspect = liveLogoAspect.coerceIn(0.6f, 6f)
                AsyncImage(
                    model = liveLogoUrl,
                    contentDescription = "$artistName Logo",
                    colorFilter = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(if (compact) 48.dp else 72.dp)
                        .aspectRatio(aspect),
                )
            }
            else -> {
                Text(
                    text = primaryArtist.uppercase(),
                    color = inkColor.copy(alpha = 0.92f),
                    fontSize = if (compact) 20.sp else 26.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = SFProDisplay,
                    letterSpacing = 1.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Outlined + extruded giant numeral matching Image 5 (`67`). */
@Composable
private fun OutlinedAgeNumeral(
    numberText: String,
    fillColor: Color,
    strokeColor: Color,
    anim: Float,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.graphicsLayer {
            val s = 0.84f + 0.16f * anim
            scaleX = s
            scaleY = s
        },
    ) {
        val offsets = listOf(-3 to -3, 3 to -3, -3 to 3, 3 to 3, 5 to 6)
        offsets.forEach { (ox, oy) ->
            Text(
                text = numberText,
                color = strokeColor,
                fontSize = 116.sp,
                fontWeight = FontWeight.Black,
                fontFamily = SFProDisplay,
                letterSpacing = (-4).sp,
                modifier = Modifier.offset(x = ox.dp, y = oy.dp),
            )
        }
        Text(
            text = numberText,
            color = fillColor,
            fontSize = 116.sp,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            letterSpacing = (-4).sp,
        )
    }
}

/** Brushed 3D faceted medallion emblem inspired by Image 6 (solid architectural shading, zero blurry neon). */
@Composable
private fun SculptedFacetedCharmEmblem(
    accentColor: Color,
    isActive: Boolean,
) {
    val inf = rememberInfiniteTransition(label = "charmSway")
    val sway by inf.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(2_800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "charmAngle",
    )

    Canvas(
        modifier = Modifier
            .size(164.dp)
            .graphicsLayer {
                rotationZ = if (isActive) sway else 0f
                transformOrigin = TransformOrigin(0.5f, 0f)
            },
    ) {
        val cx = size.width / 2f
        val ringR = 16.dp.toPx()
        // Metallic hanger ring
        drawCircle(
            color = Color(0xFFB5BFC4),
            radius = ringR,
            center = Offset(cx, ringR + 4.dp.toPx()),
            style = Stroke(width = 4.5.dp.toPx()),
        )
        drawLine(
            color = Color(0xFFDDE3E7),
            start = Offset(cx, ringR * 2f + 4.dp.toPx()),
            end = Offset(cx, size.height * 0.34f),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        val orbR = size.minDimension * 0.32f
        val orbCy = size.height * 0.65f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White, accentColor, Color(0xFF1F2B24)),
                center = Offset(cx - orbR * 0.3f, orbCy - orbR * 0.3f),
                radius = orbR * 1.4f,
            ),
            radius = orbR,
            center = Offset(cx, orbCy),
        )

        // Geometric latitude/longitude facets
        for (i in -2..2) {
            val dy = i * (orbR * 0.34f)
            drawLine(
                color = Color.Black.copy(alpha = 0.38f),
                start = Offset(cx - orbR * 0.92f * cos(i * 0.32f), orbCy + dy),
                end = Offset(cx + orbR * 0.92f * cos(i * 0.32f), orbCy + dy),
                strokeWidth = 1.4.dp.toPx(),
            )
        }
        drawCircle(
            color = Color.White.copy(alpha = 0.45f),
            radius = orbR,
            center = Offset(cx, orbCy),
            style = Stroke(width = 1.5.dp.toPx()),
        )
    }
}

@Composable
private fun DeepDiveMetricTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(14.dp),
    ) {
        Text(value, color = accent, fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = SFProDisplay)
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
