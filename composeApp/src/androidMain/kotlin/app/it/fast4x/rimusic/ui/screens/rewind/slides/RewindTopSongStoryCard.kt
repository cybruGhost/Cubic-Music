package app.it.fast4x.rimusic.ui.screens.rewind.slides

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.it.fast4x.rimusic.ui.screens.rewind.TopSong
import app.it.fast4x.rimusic.ui.screens.rewind.TopArtist
import app.it.fast4x.rimusic.ui.screens.player.Comment
import app.it.fast4x.rimusic.ui.screens.player.fetchCommentsPage
import app.it.fast4x.rimusic.utils.isYouTubeVideoId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * A reflective follow-up to the #1 reveal. Local listening statistics are authoritative;
 * outside song and artist context and listener comments are optional.
 */
@Composable
fun RewindTopSongStoryCard(
    topSong: TopSong?,
    topArtist: TopArtist? = null,
    year: Int,
    page: Int,
    pageCount: Int,
    active: Boolean,
    onNext: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val song = topSong?.song
    val title = song?.cleanTitle()?.takeIf(String::isNotBlank) ?: "Your #1 song"
    val artist = song?.cleanArtistsText()?.takeIf(String::isNotBlank) ?: "Unknown artist"
    val primaryArtist = artistLabel(song)
    val matchingTopArtist = topArtist?.takeIf {
        primaryArtist.isNotBlank() && it.artist.cleanName().equals(primaryArtist, ignoreCase = true)
    }
    val artistWiki = if (primaryArtist.isNotBlank()) {
        rememberArtistWikiMetadata(primaryArtist, matchingTopArtist?.artist?.takeIf { it.isYoutubeArtist }?.id)
    } else null
    var wiki by remember(song?.id) { mutableStateOf<RewindSongWikiMetadata?>(null) }
    var hasLookedUp by remember(song?.id) { mutableStateOf(false) }
    var listenerComments by remember(song?.id) { mutableStateOf<List<Comment>>(emptyList()) }
    var commentContinuation by remember(song?.id) { mutableStateOf<String?>(null) }
    var shownCommentCount by remember(song?.id) { mutableIntStateOf(0) }
    var commentsLoading by remember(song?.id) { mutableStateOf(false) }
    var commentsLoaded by remember(song?.id) { mutableStateOf(false) }
    var commentsError by remember(song?.id) { mutableStateOf<String?>(null) }
    var commentRetryKey by remember(song?.id) { mutableIntStateOf(0) }
    val commentScope = rememberCoroutineScope()
    val storyScrollState = rememberScrollState()

    LaunchedEffect(song?.id) {
        storyScrollState.scrollTo(0)
    }

    LaunchedEffect(song?.id) {
        if (song == null || hasLookedUp) return@LaunchedEffect
        wiki = withContext(Dispatchers.IO) {
            RewindSongWikiResolver.find(title, artist)
        }
        hasLookedUp = true
    }
    LaunchedEffect(song?.id, commentRetryKey) {
        if (song == null || !song.id.isYouTubeVideoId() || commentsLoaded) return@LaunchedEffect
        commentsLoading = true
        commentsError = null
        try {
            val response = withTimeoutOrNull(8_000L) { fetchCommentsPage(song.id) }
            if (response == null) {
                commentsError = "Comments took too long to load. Tap to retry."
            } else {
                listenerComments = response.comments
                    .filter { it.content.isSuitableForRewind() }
                    .distinctBy(Comment::id)
                    .sortedByDescending(Comment::likes)
                    .take(16)
                commentContinuation = response.continuation
                commentsError = response.errorMessage
                shownCommentCount = minOf(5, listenerComments.size)
            }
            commentsLoaded = true
        } finally {
            commentsLoading = false
        }
    }

    fun showNextCommentBatch() {
        val videoId = song?.id ?: return
        if (commentsLoading) return
        val targetCount = when {
            shownCommentCount < 5 -> 5
            shownCommentCount < 10 -> 10
            else -> 16
        }
        if (listenerComments.size >= targetCount) {
            shownCommentCount = targetCount
            return
        }
        commentScope.launch {
            commentsLoading = true
            commentsError = null
            var accumulated = listenerComments
            var nextContinuation = commentContinuation
            var requests = 0
            try {
                while (accumulated.size < targetCount && nextContinuation != null && requests < 4) {
                    val requestedContinuation = nextContinuation
                    val response = withTimeoutOrNull(8_000L) {
                        fetchCommentsPage(videoId, requestedContinuation)
                    }
                    if (response == null) {
                        commentsError = "The next comments could not be loaded. Tap to retry."
                        break
                    }
                    val incoming = response.comments.filter { it.content.isSuitableForRewind() }
                    accumulated = (accumulated + incoming.sortedByDescending(Comment::likes))
                        .distinctBy(Comment::id)
                        .take(16)
                    nextContinuation = response.continuation
                    requests++
                    if (response.errorMessage != null) commentsError = response.errorMessage
                    if (nextContinuation == requestedContinuation || incoming.isEmpty()) break
                }
                listenerComments = accumulated
                commentContinuation = nextContinuation
                shownCommentCount = minOf(targetCount, accumulated.size)
                if (shownCommentCount < targetCount && nextContinuation == null && commentsError == null) {
                    commentsError = "That’s all the public comments available for this song."
                }
            } finally {
                commentsLoading = false
            }
        }
    }

    RewindStoryShell(
        page = page,
        pageCount = pageCount,
        background = RewindInk,
        progressColor = RewindLime,
        onNext = onNext,
    ) {
        if (topSong == null) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
            ) {
                RewindEmptyState(
                    title = "NO SONG STORY YET",
                    body = "There isn't enough listening history to tell a story about a #1 song yet.",
                    foreground = RewindCream,
                    accent = RewindLime,
                )
            }
            return@RewindStoryShell
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 650.dp
            Column(
                Modifier.fillMaxSize().verticalScroll(storyScrollState).padding(bottom = 24.dp),
            ) {
                RewindReveal(active, 40, direction = RewindRevealDirection.Left) {
                    RewindKicker("THE STORY BEHIND #1 • $year", RewindLime)
                }
                Spacer(Modifier.height(if (compact) 12.dp else 18.dp))
                RewindReveal(active, 120, scaleFrom = .94f, durationMillis = 700) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(RewindPink, RoundedCornerShape(18.dp))
                            .padding(if (compact) 12.dp else 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        RewindArtworkWithFallback(
                            imageUrl = song?.thumbnailUrl,
                            title = title,
                            background = RewindInk,
                            modifier = Modifier.size(if (compact) 82.dp else 108.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text("YOUR MOST-LISTENED SONG", color = RewindInk.copy(alpha = .65f),
                                fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                            Text(title, color = RewindInk, fontSize = if (compact) 20.sp else 24.sp,
                                lineHeight = if (compact) 22.sp else 27.sp, fontWeight = FontWeight.Black,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(artist, color = RewindInk.copy(alpha = .72f), fontSize = 12.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(if (compact) 10.dp else 16.dp))

                RewindReveal(active, 240) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SongFactChip(formatRewindNumber((topSong?.playCount ?: 0).toLong()), "PLAYS", Modifier.weight(1f))
                        SongFactChip(formatRewindMinutes(topSong?.minutes ?: 0L), "MINUTES", Modifier.weight(1f))
                        SongFactChip(song?.durationText?.takeIf(String::isNotBlank) ?: "—", "TRACK LENGTH", Modifier.weight(1f))
                    }
                }

                Spacer(Modifier.height(if (compact) 12.dp else 18.dp))
                RewindReveal(active, 360, direction = RewindRevealDirection.Up) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(RewindOrange.copy(alpha = .11f), RoundedCornerShape(14.dp))
                            .border(1.dp, RewindOrange.copy(alpha = .24f), RoundedCornerShape(14.dp))
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text("WHY IT STAYED WITH YOU", color = RewindOrange, fontSize = 9.sp,
                            fontWeight = FontWeight.Black, letterSpacing = 1.1.sp)
                        Text(
                            text = when {
                                (topSong?.playCount ?: 0) > 0 -> "You played this track ${formatRewindNumber((topSong?.playCount ?: 0).toLong())} times. It led your recorded listening time in $year."
                                else -> "This is the top-ranked track in your recorded listening for $year."
                            },
                            color = RewindCream,
                            fontSize = if (compact) 20.sp else 24.sp,
                            lineHeight = if (compact) 24.sp else 29.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-.7).sp,
                        )
                        Box(
                            Modifier.fillMaxWidth().height(if (compact) 42.dp else 46.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            val genre = wiki?.genre?.takeIf(String::isNotBlank)
                            if (genre != null) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("THE SOUND  ·  $genre", color = RewindLime, fontSize = 10.sp,
                                        lineHeight = 14.sp, fontWeight = FontWeight.Black,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(genreFeeling(genre),
                                        color = RewindCream.copy(alpha = .75f), fontSize = 11.sp,
                                        lineHeight = 15.sp, fontWeight = FontWeight.Medium,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Text(
                                    if (hasLookedUp) "The track’s genre story wasn’t available." else "Finding the sound behind this track…",
                                    color = RewindCream.copy(alpha = .62f), fontSize = 10.sp,
                                    lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                RewindReveal(active, 470) {
                    Column(
                        Modifier.fillMaxWidth().height(if (compact) 110.dp else 124.dp)
                            .background(Color.White.copy(alpha = .055f), RoundedCornerShape(14.dp))
                            .border(1.dp, RewindCream.copy(alpha = .12f), RoundedCornerShape(14.dp))
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (wiki?.articleUrl != null) "THE SONG'S STORY  ·  WIKIPEDIA ↗" else "THE SONG'S STORY",
                            color = RewindLime,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = .7.sp,
                            modifier = Modifier.clickable(enabled = wiki?.articleUrl != null) {
                                wiki?.articleUrl?.let { url -> runCatching { uriHandler.openUri(url) } }
                            },
                        )
                        val songDescription = wiki?.description?.takeIf(String::isNotBlank)
                            ?: if (hasLookedUp) "No reliable public background was found for this track; your listening history is the story."
                            else "Looking for a little context about this song…"
                        Text(songDescription, color = RewindCream.copy(alpha = .88f),
                            fontSize = 11.sp, lineHeight = 16.sp,
                            maxLines = if (compact) 4 else 5, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(Modifier.height(12.dp))
                RewindReveal(active, 540) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(Color.White.copy(alpha = .055f), RoundedCornerShape(14.dp))
                            .border(1.dp, RewindCream.copy(alpha = .12f), RoundedCornerShape(14.dp))
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Text("THE ARTIST BEHIND IT", color = RewindLime, fontSize = 8.sp,
                            fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                        ) {
                            RewindArtworkWithFallback(
                                imageUrl = artistWiki?.imageUrl ?: matchingTopArtist?.artist?.thumbnailUrl,
                                title = primaryArtist.ifBlank { artist },
                                background = RewindPurple,
                                modifier = Modifier.size(if (compact) 48.dp else 58.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(primaryArtist.ifBlank { artist }, color = RewindCream,
                                    fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Black)
                                Text("Credited on your #1 song this year", color = RewindCream.copy(alpha = .68f),
                                    fontSize = 9.sp, lineHeight = 12.sp)
                            }
                        }
                        Box(
                            Modifier.fillMaxWidth().height(if (compact) 48.dp else 64.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            val bio = artistWiki?.bio?.takeIf(String::isNotBlank)
                            if (bio != null) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(bio, color = RewindCream.copy(alpha = .86f),
                                        fontSize = 11.sp, lineHeight = 16.sp, maxLines = if (compact) 2 else 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable(enabled = artistWiki.wikipediaUrl != null) {
                                            artistWiki.wikipediaUrl?.let { url -> runCatching { uriHandler.openUri(url) } }
                                        })
                                    Text(if (artistWiki.wikipediaUrl != null) "ARTIST CONTEXT  ·  WIKIPEDIA ↗" else "ARTIST CONTEXT  ·  YOUTUBE MUSIC",
                                        color = RewindLime, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                }
                            } else {
                                Text("Artist background is being gathered from public sources…",
                                    color = RewindCream.copy(alpha = .62f), fontSize = 10.sp,
                                    lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        matchingTopArtist?.let { matched ->
                            Text("You also spent ${formatRewindMinutes(matched.minutes)} with this artist across ${formatRewindNumber(matched.songCount.toLong())} songs.",
                                color = RewindCream.copy(alpha = .7f), fontSize = 10.sp, lineHeight = 15.sp)
                        }
                    }
                }
                if (song?.id?.isYouTubeVideoId() == true) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        Modifier.fillMaxWidth()
                            .background(RewindPurple.copy(alpha = .12f), RoundedCornerShape(14.dp))
                            .border(1.dp, RewindCream.copy(alpha = .10f), RoundedCornerShape(14.dp))
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("LISTENERS REMEMBER THIS SONG", color = RewindLime, fontSize = 8.sp,
                            fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                        Text(
                            when {
                                commentsLoading && listenerComments.isEmpty() -> "Finding a few listener thoughts…"
                                listenerComments.isEmpty() && commentsError != null -> commentsError.orEmpty()
                                listenerComments.isEmpty() -> "Public comments can add another voice to this song’s story."
                                else -> "A few words from people who came here for this song too."
                            },
                            color = RewindCream.copy(alpha = .72f), fontSize = 10.sp, lineHeight = 14.sp,
                        )
                        listenerComments.take(shownCommentCount).forEachIndexed { index, comment ->
                            key(comment.id) {
                                RewindReveal(
                                    active = active,
                                    delayMillis = 620 + (index % 5) * 85,
                                    durationMillis = 560,
                                ) {
                                    Column(
                                        Modifier.fillMaxWidth()
                                            .background(RewindInk.copy(alpha = .54f), RoundedCornerShape(10.dp))
                                            .padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(
                                            "“${comment.content.replace(Regex("\\s+"), " ").trim()}”",
                                            color = RewindCream, fontSize = 11.sp, lineHeight = 16.sp,
                                            maxLines = 5, overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                "— ${comment.author.ifBlank { "YouTube listener" }}",
                                                color = RewindCream.copy(alpha = .62f), fontSize = 8.sp,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (comment.likes > 0) {
                                                Text("♥ ${formatRewindNumber(comment.likes.toLong())}",
                                                    color = RewindPink, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (commentsError != null && listenerComments.isNotEmpty()) {
                            Text(commentsError.orEmpty(), color = RewindCream.copy(alpha = .62f),
                                fontSize = 9.sp, lineHeight = 13.sp)
                        }
                        val hasMoreComments = commentContinuation != null
                        val canRevealCached = listenerComments.size > shownCommentCount
                        val canLoadNextBatch = hasMoreComments || canRevealCached
                        val nextBatchLabel = when {
                            shownCommentCount < 5 && canLoadNextBatch -> "LOAD FIRST 5 COMMENTS  ↓"
                            shownCommentCount < 10 && canLoadNextBatch -> "SHOW COMMENTS 6–10  ↓"
                            shownCommentCount < 16 && canLoadNextBatch -> "SHOW COMMENTS 11–16  ↓"
                            listenerComments.isEmpty() && commentsError != null -> "RETRY COMMENTS  ↻"
                            listenerComments.isEmpty() -> "COMMENTS AREN’T AVAILABLE FOR THIS VIDEO"
                            else -> "ALL AVAILABLE COMMENTS SHOWN"
                        }
                        if (commentsLoaded || commentsError != null) {
                            Text(
                                text = if (commentsLoading) "LOADING COMMENTS…" else nextBatchLabel,
                                color = if (commentsLoading || (!canLoadNextBatch && commentsError == null))
                                    RewindCream.copy(alpha = .42f) else RewindLime,
                                fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = .45.sp,
                                modifier = Modifier
                                    .background(RewindLime.copy(alpha = .09f), RoundedCornerShape(100.dp))
                                    .clickable(enabled = !commentsLoading && (canLoadNextBatch || commentsError != null)) {
                                        if (listenerComments.isEmpty() && commentsError != null) {
                                            commentsLoaded = false
                                            commentRetryKey++
                                        } else {
                                            commentsError = null
                                            showNextCommentBatch()
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                RewindReveal(active, 580) {
                    Text("YOUR YEAR, IN ONE SONG.   →", color = RewindLime, fontSize = 10.sp,
                        fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
            }
        }
    }
}

private fun artistLabel(song: app.it.fast4x.rimusic.models.Song?): String {
    val artist = song?.cleanArtistsText().orEmpty().substringBefore(',')
    val featureIndex = artist.indexOf(" feat", ignoreCase = true)
    return (if (featureIndex >= 0) artist.substring(0, featureIndex) else artist).trim()
}

@Composable
private fun SongFactChip(text: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color.White.copy(alpha = .055f), RoundedCornerShape(11.dp))
            .padding(horizontal = 9.dp, vertical = 10.dp),
    ) {
        Text(text, color = RewindCream, fontSize = 11.sp, fontWeight = FontWeight.Black,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, color = RewindCream.copy(alpha = .46f), fontSize = 6.sp,
            fontWeight = FontWeight.Black, letterSpacing = .65.sp)
    }
}

private fun genreFeeling(genre: String): String {
    val normalized = genre.lowercase()
    val feeling = when {
        "soul" in normalized || "r&b" in normalized -> "Warm, close-up and full of feeling."
        "rock" in normalized || "metal" in normalized -> "Big energy, a little edge, and nowhere to hide."
        "jazz" in normalized -> "Loose, expressive, and alive in the details."
        "folk" in normalized || "country" in normalized -> "Story-first, grounded, and easy to carry with you."
        "dance" in normalized || "electronic" in normalized || "house" in normalized -> "A pulse you can step into and let the world blur around."
        "hip hop" in normalized || "rap" in normalized -> "Rhythm and words with a point of view."
        "pop" in normalized -> "Immediate, melodic, and made to stay in your head."
        else -> "A sound with its own character—and a place in your year."
    }
    return feeling
}

private fun String.isSuitableForRewind(): Boolean {
    val text = replace(Regex("\\s+"), " ").trim()
    return text.length in 24..190 &&
        !text.contains("http", ignoreCase = true) &&
        !text.contains("www.", ignoreCase = true) &&
        !text.contains('#')
}

internal data class RewindSongWikiMetadata(
    val description: String?,
    val genre: String?,
    val articleUrl: String?,
)

internal object RewindSongWikiResolver {
    private const val MissTtlMs = 10 * 60 * 1000L
    private val cache = ConcurrentHashMap<String, RewindSongWikiMetadata>()
    private val misses = ConcurrentHashMap<String, Long>()

    fun find(title: String, artist: String): RewindSongWikiMetadata? {
        val key = "$title|$artist".trim().lowercase()
        if (key.isBlank()) return null
        cache[key]?.let { return it }
        val now = System.currentTimeMillis()
        misses[key]?.let { time ->
            if (now - time < MissTtlMs) return null
            misses.remove(key, time)
        }
        val result = runCatching { request(title, artist) }.getOrNull()
        if (result == null) misses[key] = now else cache[key] = result
        return result
    }

    private fun request(title: String, artist: String): RewindSongWikiMetadata? {
        val query = URLEncoder.encode("\"$title\" \"$artist\" song", Charsets.UTF_8.name())
        val endpoint = "https://en.wikipedia.org/w/api.php?action=query&generator=search" +
            "&gsrsearch=$query&gsrnamespace=0&gsrlimit=6" +
            "&prop=description|extracts|info&exintro=1&explaintext=1&exchars=900" +
            "&inprop=url&format=json&formatversion=2&redirects=1"
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 3500
            connection.readTimeout = 4500
            connection.setRequestProperty("User-Agent", "CubicMusic-Rewind/1.0 (song context)")
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode !in 200..299) return null
            val pages = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                .optJSONObject("query")?.optJSONArray("pages") ?: return null
            val normalizedTitle = title.cleanWikiKey()
            val normalizedArtists = artist
                .split(Regex("\\s*(?:,|&|\\bfeat\\.?\\b|\\bft\\.?\\b)\\s*", RegexOption.IGNORE_CASE))
                .map { it.cleanWikiKey() }
                .filter { it.length >= 2 }
            val candidates = buildList {
                for (index in 0 until pages.length()) {
                    val page = pages.optJSONObject(index) ?: continue
                    val pageTitle = page.optString("title").cleanWikiKey()
                    val extract = page.optString("extract").replace(Regex("\\s+"), " ").trim()
                    val articleKind = page.optString("description") + " " + extract.take(180)
                    val isSongArticle = Regex("(?i)\\b(song|single|track)\\b").containsMatchIn(articleKind)
                    val titleMatch = normalizedTitle.isNotBlank() &&
                        (pageTitle == normalizedTitle || pageTitle.startsWith("$normalizedTitle ") || pageTitle.contains(normalizedTitle))
                    val artistMatch = normalizedArtists.any { extract.cleanWikiKey().contains(it) }
                    if (!titleMatch || !artistMatch || !isSongArticle || extract.isBlank()) continue
                    val genre = Regex("(?i)\\bgenres?\\s*(?:include|is|are|:)?\\s*([^.;]{2,90})")
                        .find(extract)?.groupValues?.getOrNull(1)?.trim()
                        ?.takeIf { it.length <= 80 }
                    val score = (if (pageTitle == normalizedTitle) 0 else 10) + (if (genre != null) 0 else 1)
                    add(score to RewindSongWikiMetadata(
                        description = extract.take(650),
                        genre = genre,
                        articleUrl = page.optString("fullurl").takeIf(String::isNotBlank),
                    ))
                }
            }
            candidates.minByOrNull { it.first }?.second
        } finally {
            connection.disconnect()
        }
    }
}

private fun String.cleanWikiKey(): String = lowercase()
    .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
    .trim()
