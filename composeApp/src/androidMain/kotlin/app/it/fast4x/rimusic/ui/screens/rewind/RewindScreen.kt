package app.it.fast4x.rimusic.ui.screens.rewind

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.coroutines.coroutineContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.NavController
import androidx.core.content.FileProvider
import app.it.fast4x.rimusic.ui.screens.rewind.components.RewindMotionCanvas
import app.it.fast4x.rimusic.ui.screens.rewind.components.RewindRibbonMode
import app.it.fast4x.rimusic.ui.screens.rewind.slides.LocalRewindMotionContext
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindMotionContext
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindVinylScene
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindAlbumsCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindDeepCutsCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindDiscoveryCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindFinaleCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindHypeCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindHypeMoment
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindHolidayCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindIntroCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindListenerAlignmentCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindListenerBadgeCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindListeningDaysCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindMonthlyCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindPeakTimeCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindTopAlbumCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindTopArtistsCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindTopArtistSpotlightCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindTopSongCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindTopSongStoryCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindTopTenInterludeCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindTopSongsCard
import app.it.fast4x.rimusic.ui.screens.rewind.slides.RewindTotalTimeCard
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.utils.DataStoreUtils
import app.it.fast4x.rimusic.utils.BlockedArtists
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random

private const val OpeningRevealMotionMs = 1_200L

private enum class RewindSlide {
    Intro, OpeningHype, Holiday, ListenerBadge, ListenerAlignment, TotalTime, NumberOneHype, TopSong, TopSongStory,
    TopArtists, ArtistSpotlight, ArtistHype, TopSongs, DeepCuts, TopTenInterlude, PeakTime,
    ListeningDays, Discovery, TopAlbum, Albums, Monthly, FinaleHype, Finale,
}

private fun RewindSlide.motionMode(): RewindRibbonMode? = when (this) {
    RewindSlide.Intro, RewindSlide.Holiday, RewindSlide.PeakTime, RewindSlide.Finale -> null
    RewindSlide.OpeningHype -> RewindRibbonMode.Portal
    RewindSlide.ListenerBadge, RewindSlide.ListenerAlignment, RewindSlide.ArtistHype -> RewindRibbonMode.CubicEngine
    RewindSlide.TotalTime, RewindSlide.ListeningDays -> RewindRibbonMode.SoundEngine
    RewindSlide.NumberOneHype, RewindSlide.TopSong, RewindSlide.TopAlbum, RewindSlide.Monthly -> RewindRibbonMode.KineticType
    RewindSlide.TopSongStory, RewindSlide.FinaleHype -> RewindRibbonMode.Bloom
    RewindSlide.TopArtists, RewindSlide.TopSongs, RewindSlide.Discovery, RewindSlide.Albums -> RewindRibbonMode.CoverCascade
    RewindSlide.ArtistSpotlight -> RewindRibbonMode.Shatter
    RewindSlide.DeepCuts -> RewindRibbonMode.Opening
    RewindSlide.TopTenInterlude -> RewindRibbonMode.Eclipse
}

private fun buildRewindSlides(includeHoliday: Boolean): List<RewindSlide> = buildList {
    add(RewindSlide.Intro)
    add(RewindSlide.OpeningHype)
    if (includeHoliday) add(RewindSlide.Holiday)
    addAll(listOf(
        RewindSlide.ListenerBadge,
        RewindSlide.ListenerAlignment,
        RewindSlide.TotalTime,
        RewindSlide.NumberOneHype,
        RewindSlide.TopSong,
        RewindSlide.TopSongStory,
        RewindSlide.TopArtists,
        RewindSlide.ArtistSpotlight,
        RewindSlide.ArtistHype,
        RewindSlide.TopSongs,
        RewindSlide.TopTenInterlude,
        RewindSlide.DeepCuts,
        RewindSlide.PeakTime,
        RewindSlide.ListeningDays,
        RewindSlide.Discovery,
        RewindSlide.TopAlbum,
        RewindSlide.Albums,
        RewindSlide.Monthly,
        RewindSlide.FinaleHype,
        RewindSlide.Finale,
    ))
}

private data class RewindAudioChapter(
    val key: String,
    val songs: List<Song>,
    val fallbackSongs: List<Song>,
    val cue: RewindAudioCue,
    val rotate: Boolean = true,
)

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RewindScreen(
    navController: NavController,
    miniPlayer: @Composable () -> Unit = {},
    rewindYear: Int? = null
) {
    val fallbackYear = LocalDate.now().year
    var activeYear by remember(rewindYear) { mutableStateOf(rewindYear ?: fallbackYear) }
    var rewindData by remember(activeYear) { mutableStateOf<RewindData?>(null) }
    var isLoading by remember(activeYear) { mutableStateOf(true) }
    var username by remember { mutableStateOf("Music Fan") }
    var shareMode by remember { mutableStateOf(false) }
    var currentDate by remember { mutableStateOf(LocalDate.now()) }
    var hasResumed by remember { mutableStateOf(false) }
    var refreshGeneration by remember { mutableStateOf(0) }
    val blockedArtists by BlockedArtists.entries.collectAsState()
    val blockedSongs by BlockedArtists.songs.collectAsState()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, rewindYear) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                currentDate = LocalDate.now()
                if (rewindYear == null) activeYear = currentDate.year
                if (hasResumed) refreshGeneration++ else hasResumed = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(rewindYear) {
        while (true) {
            val zone = ZoneId.systemDefault()
            val nextMidnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant()
            val remainingMs = java.time.Duration.between(Instant.now(), nextMidnight)
                .toMillis().coerceAtLeast(1L)
            delay(remainingMs)
            currentDate = LocalDate.now()
            if (rewindYear == null) activeYear = currentDate.year
        }
    }
    val holidaySeason = activeYear == currentDate.year && currentDate.monthValue == 12
    val dataRefreshDate = currentDate.takeIf { it.year == activeYear }
    val slides = remember(holidaySeason) { buildRewindSlides(holidaySeason) }
    val slideModes = remember(slides) { slides.mapIndexed { index, slide -> index to slide.motionMode() }.toMap() }
    val shareLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { slides.size })

    LaunchedEffect(activeYear, dataRefreshDate, refreshGeneration, blockedArtists, blockedSongs) {
        val startedAt = android.os.SystemClock.elapsedRealtime()
        try {
            isLoading = true
            rewindData = null
            username = withContext(Dispatchers.IO) {
                DataStoreUtils.getStringBlocking(
                    context,
                    DataStoreUtils.KEY_USERNAME,
                    "Music Fan"
                )
            }
            rewindData = withContext(Dispatchers.Default) {
                RewindDataFetcher.getRewindData(activeYear, blockedArtists, blockedSongs)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.e(error, "Failed to build Rewind for %d", activeYear)
            rewindData = createEmptyRewindData(activeYear)
        } finally {
            // Keep only the short opening reveal; never wait on stream resolution here.
            val revealRemaining = OpeningRevealMotionMs -
                (android.os.SystemClock.elapsedRealtime() - startedAt)
            if (revealRemaining > 0L) delay(revealRemaining)
            isLoading = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithContent {
                if (shareMode) {
                    shareLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(shareLayer)
                } else {
                    drawContent()
                }
            }
            .background(Color.Black)
    ) {
        if (isLoading) {
            RewindLoadingScreen(
                year = activeYear,
                username = username,
                data = rewindData
            )
        } else {
            val data = rewindData ?: createEmptyRewindData(activeYear)

            val audioPage = pagerState.currentPage
            val currentSlide = slides.getOrElse(audioPage) { RewindSlide.Finale }
            val journeySongs = remember(data.year, data.topSongs, data.topArtistSongs, data.topArtistSong, data.topAlbumSongs) {
                buildList {
                    addAll(data.topSongs.map(TopSong::song))
                    addAll(data.topArtistSongs)
                    data.topArtistSong?.let(::add)
                    data.topAlbumSongs.values.forEach { addAll(it) }
                }.distinctBy(Song::id)
            }
            val openingJourney = remember(data.year, data.topSongs, journeySongs) {
                val candidates = data.topSongs.drop(5).take(5).map(TopSong::song)
                    .ifEmpty { journeySongs }
                val first = candidates.randomOrNull(Random(data.year * 31 + 0xC0B1C))
                (listOfNotNull(first) + candidates.filterNot { it.id == first?.id })
                    .distinctBy(Song::id)
            }
            val topFiveJourney = remember(data.year, data.topSongs) {
                data.topSongs.drop(1).take(4).map(TopSong::song)
                    .ifEmpty { data.topSongs.map(TopSong::song) }
            }
            val deepCutJourney = remember(data.year, data.topSongs) {
                data.topSongs.drop(5).take(5).map(TopSong::song)
                    .ifEmpty { data.topSongs.drop(1).map(TopSong::song).ifEmpty { data.topSongs.map(TopSong::song) } }
            }
            val artistJourney = remember(data.year, data.topArtistSongs, data.topArtistSong) {
                data.topArtistSongs.ifEmpty { listOfNotNull(data.topArtistSong) }
            }
            val numberOneAlbumJourney = remember(data.year, data.topAlbums, data.topAlbumSongs) {
                data.topAlbums.firstOrNull()?.album?.id
                    ?.let(data.topAlbumSongs::get)
                    .orEmpty()
                    .shuffled(Random(data.year + 73))
            }
            val albumJourney = remember(data.year, data.topAlbums, data.topAlbumSongs) {
                data.topAlbums.take(5)
                    .flatMap { data.topAlbumSongs[it.album.id].orEmpty() }
                    .distinctBy { it.id }
            }
            val albumChapterSongs = remember(numberOneAlbumJourney, journeySongs) {
                numberOneAlbumJourney.ifEmpty { journeySongs }
            }
            val albumsChapterSongs = remember(albumJourney, journeySongs) {
                albumJourney.ifEmpty { journeySongs }
            }
            val finaleJourney = remember(data.year, data.topSongs, artistJourney) {
                buildList {
                    data.topSongs.firstOrNull()?.song?.let(::add)
                    artistJourney.firstOrNull()?.let(::add)
                    data.topSongs.drop(5).randomOrNull(Random(data.year + 83))?.song?.let(::add)
                }.distinctBy { it.id }
            }
            val journeyFallback = journeySongs
            val audioChapter = when (currentSlide) {
                RewindSlide.Intro, RewindSlide.OpeningHype, RewindSlide.Holiday,
                RewindSlide.ListenerBadge, RewindSlide.ListenerAlignment, RewindSlide.TotalTime ->
                    RewindAudioChapter("opening", openingJourney, journeyFallback, RewindAudioCue.Opening)
                RewindSlide.NumberOneHype -> RewindAudioChapter(
                    "favorite-teaser",
                    listOfNotNull(data.favoriteSong?.song ?: data.topSongs.getOrNull(1)?.song),
                    journeyFallback.filterNot { it.id == data.topSongs.firstOrNull()?.song?.id },
                    RewindAudioCue.Favorite,
                    rotate = false,
                )
                RewindSlide.TopSong, RewindSlide.TopSongStory -> RewindAudioChapter(
                    "number-one",
                    listOfNotNull(data.topSongs.firstOrNull()?.song),
                    journeyFallback,
                    RewindAudioCue.NumberOne,
                    rotate = false,
                )
                RewindSlide.TopArtists, RewindSlide.ArtistSpotlight, RewindSlide.ArtistHype ->
                    RewindAudioChapter("top-artist", artistJourney.ifEmpty { journeySongs }, journeyFallback, RewindAudioCue.Artist)
                RewindSlide.TopSongs, RewindSlide.TopTenInterlude -> RewindAudioChapter("top-five", topFiveJourney, journeyFallback, RewindAudioCue.Countdown)
                RewindSlide.DeepCuts ->
                    RewindAudioChapter("deep-listening", deepCutJourney, journeyFallback, RewindAudioCue.DeepCuts)
                RewindSlide.PeakTime, RewindSlide.ListeningDays ->
                    RewindAudioChapter("your-hours", deepCutJourney, journeyFallback, RewindAudioCue.Reflection)
                RewindSlide.Discovery ->
                    RewindAudioChapter("discovery", deepCutJourney, journeyFallback, RewindAudioCue.Discovery)
                RewindSlide.TopAlbum -> RewindAudioChapter("number-one-album", albumChapterSongs, journeyFallback, RewindAudioCue.Album)
                RewindSlide.Albums, RewindSlide.Monthly -> RewindAudioChapter("album-years", albumsChapterSongs, journeyFallback, RewindAudioCue.Album)
                RewindSlide.FinaleHype, RewindSlide.Finale ->
                    RewindAudioChapter("finale", finaleJourney.ifEmpty { journeySongs }, journeyFallback, RewindAudioCue.Finale)
            }
            RewindTopSongAudio(
                songs = audioChapter.songs,
                fallbackSongs = audioChapter.fallbackSongs,
                sessionKey = audioChapter.key,
                cue = audioChapter.cue,
                rotateSongs = audioChapter.rotate,
                // Keep the story soundtrack alive while pages settle. Related pages share the
                // same key, so swiping between them never restarts the current preview.
                active = !shareMode,
            )

            CompositionLocalProvider(
                LocalRewindMotionContext provides RewindMotionContext(
                    activePage = pagerState.currentPage,
                    seed = data.year.toLong(),
                    frozen = shareMode,
                    pageModes = slideModes,
                )
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    key = { it }
                ) { page ->
                    val active = pagerState.currentPage == page && !pagerState.isScrollInProgress
                    val pageOffset = (pagerState.currentPage - page + pagerState.currentPageOffsetFraction)
                        .coerceIn(-1f, 1f)
                    val next: () -> Unit = {
                        scope.launch {
                            if (page < slides.lastIndex) {
                                pagerState.animateScrollToPage(
                                    page + 1,
                                    animationSpec = tween(560, easing = FastOutSlowInEasing)
                                )
                            }
                        }
                    }

                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            val distance = kotlin.math.abs(pageOffset)
                            alpha = 1f - distance * 0.16f
                            scaleX = 1f - distance * 0.035f
                            scaleY = 1f - distance * 0.025f
                            rotationY = pageOffset * 5f
                            cameraDistance = 24f * density
                        }
                    ) {
                        when (slides.getOrElse(page) { RewindSlide.Finale }) {
                            RewindSlide.Intro -> RewindIntroCard(data, username, page, slides.size, active, next)
                            RewindSlide.OpeningHype -> RewindHypeCard(
                                data = data, page = page, pageCount = slides.size, active = active,
                                moment = RewindHypeMoment.Opening, onNext = next,
                            )
                            RewindSlide.Holiday -> RewindHolidayCard(data.year, page, slides.size, active, next)
                            RewindSlide.ListenerBadge -> RewindListenerBadgeCard(data, page, slides.size, active, next)
                            RewindSlide.ListenerAlignment -> RewindListenerAlignmentCard(data, page, slides.size, active, next)
                            RewindSlide.TotalTime -> RewindTotalTimeCard(data, page, slides.size, active, next)
                            RewindSlide.NumberOneHype -> RewindHypeCard(
                                data = data, page = page, pageCount = slides.size, active = active,
                                moment = RewindHypeMoment.NumberOne,
                                topSong = data.favoriteSong ?: data.topSongs.getOrNull(1),
                                featuredFavorite = data.favoriteSong != null,
                                onNext = next,
                            )
                            RewindSlide.TopSong -> RewindTopSongCard(data.topSongs, data.year, page, slides.size, active, next)
                            RewindSlide.TopSongStory -> RewindTopSongStoryCard(
                                topSong = data.topSongs.firstOrNull(),
                                topArtist = data.topArtists.firstOrNull(),
                                year = data.year,
                                page = page,
                                pageCount = slides.size,
                                active = active,
                                onNext = next,
                            )
                            RewindSlide.TopArtists -> RewindTopArtistsCard(data.topArtists, data.year, page, slides.size, active, next)
                            RewindSlide.ArtistSpotlight -> RewindTopArtistSpotlightCard(
                                data.topArtists.firstOrNull(), data.year, page, slides.size, active, next
                            )
                            RewindSlide.ArtistHype -> RewindHypeCard(
                                data = data,
                                page = page,
                                pageCount = slides.size,
                                active = active,
                                moment = RewindHypeMoment.Artist,
                                topArtist = data.topArtists.firstOrNull(),
                                relatedSongs = data.topArtists.firstOrNull()?.artist?.cleanName()?.let { artistName ->
                                    data.topSongs.filter { it.song.cleanArtistsText().contains(artistName, ignoreCase = true) }
                                        .take(3)
                                }.orEmpty(),
                                onNext = next,
                            )
                            RewindSlide.TopSongs -> RewindTopSongsCard(data.topSongs, data.year, page, slides.size, active, next)
                            RewindSlide.DeepCuts -> RewindDeepCutsCard(data.topSongs, data.year, page, slides.size, active, next)
                            RewindSlide.TopTenInterlude -> RewindTopTenInterludeCard(data.topSongs, data.year, page, slides.size, active, next)
                            RewindSlide.PeakTime -> RewindPeakTimeCard(data, page, slides.size, active, next)
                            RewindSlide.ListeningDays -> RewindListeningDaysCard(data, page, slides.size, active, next)
                            RewindSlide.Discovery -> RewindDiscoveryCard(data, page, slides.size, active, next)
                            RewindSlide.TopAlbum -> RewindTopAlbumCard(
                                data.topAlbums.firstOrNull(), data.year, page, slides.size, active, next
                            )
                            RewindSlide.Albums -> RewindAlbumsCard(data.topAlbums, data.year, page, slides.size, active, next)
                            RewindSlide.Monthly -> RewindMonthlyCard(data, page, slides.size, active, next)
                            RewindSlide.FinaleHype -> RewindHypeCard(
                                data = data,
                                page = page,
                                pageCount = slides.size,
                                active = active,
                                moment = RewindHypeMoment.Finale,
                                topArtist = data.topArtists.firstOrNull(),
                                topSong = data.topSongs.firstOrNull(),
                                onNext = next,
                            )
                            RewindSlide.Finale -> RewindFinaleCard(
                                data = data,
                                username = username,
                                page = page,
                                pageCount = slides.size,
                                active = active,
                                shareMode = shareMode,
                                onShare = {
                                    if (!shareMode) {
                                        shareMode = true
                                        scope.launch {
                                            try {
                                                withFrameNanos { }
                                                withFrameNanos { }
                                                val shared = shareRewindScreenshot(context, shareLayer, data.year)
                                                if (!shared) {
                                                    Toast.makeText(
                                                        context,
                                                        "Couldn't create the Rewind image.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            } finally {
                                                shareMode = false
                                            }
                                        }
                                    }
                                },
                                onRestart = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            0,
                                            animationSpec = tween(560, easing = FastOutSlowInEasing)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Deliberately dramatic, non-looping opening sequence.
 * The technical monochrome language is inspired by the reference the user supplied, but the
 * content/branding is Cubic Music and the year always comes from the requested rewind year.
 */
@Composable
private fun RewindLoadingScreen(
    year: Int,
    username: String,
    data: RewindData?
) {
    val timeline = remember(year) { Animatable(0f) }
    LaunchedEffect(year) {
        timeline.animateTo(1f, tween(OpeningRevealMotionMs.toInt(), easing = LinearEasing))
    }
    val ink = Color(0xFF08070C)
    val cream = Color(0xFFFFF6E6)
    val lime = Color(0xFFD9FF31)
    val orange = Color(0xFFFF5A2E)
    Box(Modifier.fillMaxSize().background(ink).statusBarsPadding().navigationBarsPadding()) {
        RewindMotionCanvas(mode = RewindRibbonMode.Opening, seed = year.toLong())
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("CUBIC MUSIC / ANNUAL EDITION", color = cream, fontSize = 10.sp,
                    fontWeight = FontWeight.Black, letterSpacing = 1.1.sp)
                Spacer(Modifier.weight(1f))
                Text("01", color = lime, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
            Spacer(Modifier.weight(0.65f))
            Text("THE YEAR IN SOUND", color = lime, fontSize = 11.sp,
                fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text("REWIND", color = cream, fontSize = 58.sp, lineHeight = 62.sp,
                fontWeight = FontWeight.Black, letterSpacing = (-4).sp,
                maxLines = 1, modifier = Modifier.graphicsLayer {
                    val t = (timeline.value * 5f).coerceIn(0f, 1f)
                    alpha = t; translationY = (1f-t)*28.dp.toPx()
                })
            Text(year.toString(), color = orange, fontSize = 78.sp, lineHeight = 82.sp,
                fontWeight = FontWeight.Black, letterSpacing = (-5).sp,
                modifier = Modifier.graphicsLayer {
                    val t = ((timeline.value-.06f)*5f).coerceIn(0f,1f)
                    alpha = t; translationY = (1f-t)*30.dp.toPx()
                })
            RewindVinylScene(data?.topSongs.orEmpty(), active = true, modifier = Modifier.fillMaxWidth().weight(1.5f))
            Text("EVERY REPEAT. EVERY DISCOVERY.", color = cream, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(10.dp))
            Text(if (data == null) "Preparing your listening story…" else "Your listening story is ready.",
                color = cream.copy(alpha = .70f), fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(3.dp).background(cream.copy(alpha=.14f), RoundedCornerShape(10.dp))) {
                Box(Modifier.fillMaxWidth(timeline.value.coerceIn(0f,1f)).height(3.dp).background(lime, RoundedCornerShape(10.dp)))
            }
        }
    }
}

private suspend fun shareRewindScreenshot(
    context: Context,
    layer: GraphicsLayer,
    year: Int
): Boolean {
    var bitmap: Bitmap? = null
    return try {
        val captured = withContext(Dispatchers.Main.immediate) {
            layer.toImageBitmap().asAndroidBitmap()
        }
        bitmap = captured

        val imageFile = withContext(Dispatchers.IO) {
            val shareDirectory = File(context.cacheDir, "shared_rewind").apply { mkdirs() }
            val staleBefore = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            shareDirectory.listFiles()
                ?.filter { it.lastModified() < staleBefore }
                ?.forEach(File::delete)

            File(
                shareDirectory,
                "Cubic_Music_Rewind_${year}_${System.currentTimeMillis()}.png"
            ).also { outputFile ->
                outputFile.outputStream().buffered().use { output ->
                    check(captured.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                        "PNG compression failed"
                    }
                }
            }
        }
        coroutineContext.ensureActive()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            imageFile
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "My Cubic Music Rewind $year")
            clipData = ClipData.newUri(context.contentResolver, "Cubic Music Rewind", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Share your Rewind").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Timber.e(error, "Failed to share Rewind")
        false
    } finally {
        bitmap?.recycle()
    }
}
private fun createEmptyRewindData(year: Int): RewindData {
    val today = LocalDate.now()
    val daysInPeriod = when {
        year < today.year -> LocalDate.of(year, 12, 31).dayOfYear
        year == today.year -> today.dayOfYear
        else -> 0
    }
    return RewindData(
        topSongs = emptyList(),
        favoriteSong = null,
        topArtists = emptyList(),
        topArtistSong = null,
        topArtistSongs = emptyList(),
        topAlbums = emptyList(),
        topAlbumSongs = emptyMap(),
        topPlaylists = emptyList(),
        stats = ListeningStats(
            totalPlays = 0,
            totalMinutes = 0,
            mostActiveDay = null,
            mostActiveHour = null,
            mostActiveMonth = null,
            averageDailyMinutes = 0.0,
            firstPlayDate = null,
            lastPlayDate = null
        ),
        monthlyStats = emptyList(),
        dailyStats = emptyList(),
        hourlyStats = emptyList(),
        totalUniqueSongs = 0,
        totalUniqueArtists = 0,
        totalUniqueAlbums = 0,
        totalUniquePlaylists = 0,
        year = year,
        daysWithMusic = 0,
        daysInPeriod = daysInPeriod,
        mostPlayedSongCount = 0
    )
}
