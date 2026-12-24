package app.it.fast4x.rimusic.utils


import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import app.cubic.android.core.network.NetworkQualityHelper
import app.cubic.android.core.network.isNetworkAvailable
import app.cubic.android.core.network.isNetworkConnected
import app.cubic.android.core.network.isNetworkAvailableComposable
import android.provider.MediaStore
import android.text.format.DateUtils
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import app.kreate.android.R
import com.zionhuang.innertube.pages.LibraryPage
import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.HttpStatusCode
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.YtMusic.addToPlaylist
import it.fast4x.innertube.YtMusic.likeVideoOrSong
import it.fast4x.innertube.YtMusic.removelikeVideoOrSong
import it.fast4x.innertube.models.bodies.ContinuationBody
import it.fast4x.innertube.requests.playlistPage
import it.fast4x.kugou.KuGou
import it.fast4x.lrclib.LrcLib
import it.fast4x.lrclib.models.hasConservativeSyncedTiming
import it.fast4x.lrclib.models.matchesMetadataFor
import androidx.media3.session.MediaConstants.EXTRAS_KEY_IS_EXPLICIT
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.EXPLICIT_PREFIX
import app.it.fast4x.rimusic.MODIFIED_PREFIX
import app.it.fast4x.rimusic.appContext
import app.it.fast4x.rimusic.cleanPrefix
import app.it.fast4x.rimusic.context
import app.it.fast4x.rimusic.extensions.youtubelogin.YouTubeSessionStore
import app.it.fast4x.rimusic.extensions.youtubelogin.YtmSessionApi
import app.it.fast4x.rimusic.models.Album
import app.it.fast4x.rimusic.models.Lyrics
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.service.MyDownloadHelper
import app.it.fast4x.rimusic.service.modern.LOCAL_KEY_PREFIX
import app.it.fast4x.rimusic.service.modern.isLocal
import app.it.fast4x.rimusic.ui.components.themed.NewVersionDialog
import app.it.fast4x.rimusic.ui.screens.settings.isYouTubeSyncEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import app.kreate.android.me.knighthat.utils.Toaster
import timber.log.Timber
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

const val EXPLICIT_BUNDLE_TAG = "is_explicit"
private const val SIMPMUSIC_LYRICS_API = "https://api-lyrics.simpmusic.org/v1"

data class SimpMusicLyricsResult(
    val syncedLyrics: String?,
    val richSyncLyrics: String? = null,
    val plainLyrics: String?,
    val translatedLyrics: String? = null,
    val translatedLanguage: String? = null,
    val videoId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationSeconds: Long? = null,
)

fun resolveLocalMediaUri(id: String): Uri {
    val localId = id.substringAfter(LOCAL_KEY_PREFIX, missingDelimiterValue = id)
        .trim()
        .toLongOrNull()

    return when {
        localId != null -> ContentUris.withAppendedId(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            localId
        )
        id.startsWith("content://", true) || id.startsWith("file://", true) -> sanitizePlaybackUri(id)
        else -> sanitizePlaybackUri(id.removePrefix(LOCAL_KEY_PREFIX))
    }
}

private fun normalizeSimpMusicSyncedLyrics(raw: String?): String? {
    if (raw.isNullOrBlank()) return null

    val timestampedLineRegex = Regex("""^\[(\d{2}:\d{2}\.\d{2,3})](.*)$""")
    val taggedRichLineRegex = Regex("""^\[([a-zA-Z0-9]+):(.*)$""")
    val inlineTimestampRegex = Regex("""<(\d{2}:\d{2}\.\d{2,3})>""")

    val normalizedLines = raw.lines().mapNotNull { originalLine ->
        val line = originalLine.trim()
        if (line.isBlank()) return@mapNotNull null

        timestampedLineRegex.matchEntire(line)?.let { match ->
            val timestamp = match.groupValues[1]
            val content = match.groupValues[2]
                .replace(Regex("""^[a-zA-Z0-9]+:"""), "")
                .replace(inlineTimestampRegex, "")
                .replace(Regex("""\s+"""), " ")
                .trim()

            return@mapNotNull if (content.isBlank()) null else "[$timestamp]$content"
        }

        taggedRichLineRegex.matchEntire(line)?.let { match ->
            val contentPortion = match.groupValues[2]
            val inlineTime = inlineTimestampRegex.find(contentPortion)?.groupValues?.getOrNull(1)
            val content = contentPortion
                .replace(inlineTimestampRegex, "")
                .replace(Regex("""\s+"""), " ")
                .trim()

            return@mapNotNull when {
                inlineTime != null && content.isNotBlank() -> "[$inlineTime]$content"
                content.isNotBlank() -> content
                else -> null
            }
        }

        line
    }

    return normalizedLines.joinToString("\n").ifBlank { null }
}

private fun parseSimpMusicLyricsJson(
    raw: String,
    expectedVideoId: String,
    expectedTitle: String,
    expectedArtist: String,
    expectedAlbum: String?,
    expectedDurationSeconds: Long,
): SimpMusicLyricsResult? {
    val root = runCatching { org.json.JSONObject(raw) }.getOrNull() ?: return null

    fun org.json.JSONObject.toLyricsResult(): SimpMusicLyricsResult? {
        fun textValue(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
            optString(key).trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        }

        fun artistValue(): String? {
            textValue("artistName", "artist", "artistsText")?.let { return it }
            val artists = optJSONArray("artists") ?: return null
            return (0 until artists.length()).mapNotNull { index ->
                artists.optJSONObject(index)?.let { artist ->
                    artist.optString("name").takeIf(String::isNotBlank)
                } ?: artists.optString(index).takeIf(String::isNotBlank)
            }.joinToString(", ").takeIf(String::isNotBlank)
        }

        fun durationValueSeconds(): Long? {
            listOf("durationSeconds", "durationSec").forEach { key ->
                if (has(key)) return optDouble(key, Double.NaN).takeIf(Double::isFinite)?.toLong()
            }
            listOf("durationMs", "durationMilliseconds").forEach { key ->
                if (has(key)) {
                    return optDouble(key, Double.NaN)
                        .takeIf(Double::isFinite)
                        ?.div(1_000.0)
                        ?.toLong()
                }
            }
            return optDouble("duration", Double.NaN)
                .takeIf(Double::isFinite)
                ?.let { value -> if (value > 10_000.0) value / 1_000.0 else value }
                ?.toLong()
        }

        val candidateVideoId = textValue("videoId", "youtubeId", "youtubeVideoId")
        val candidateTitle = textValue("songTitle", "title", "trackName", "name")
        val candidateArtist = artistValue()
        val candidateAlbum = textValue("albumName", "album", "albumTitle")
        val candidateDurationSeconds = durationValueSeconds()

        if (!lyricsMetadataMatches(
                expectedTitle = expectedTitle,
                expectedArtist = expectedArtist,
                expectedAlbum = expectedAlbum,
                expectedDurationSeconds = expectedDurationSeconds,
                candidateTitle = candidateTitle,
                candidateArtist = candidateArtist,
                candidateAlbum = candidateAlbum,
                candidateDurationSeconds = candidateDurationSeconds,
                expectedVideoId = expectedVideoId,
                candidateVideoId = candidateVideoId,
            )
        ) return null

        val syncedLyrics = normalizeSimpMusicSyncedLyrics(
            optString("syncedLyrics").takeIf { it.isNotBlank() }
        )?.takeIf { timedLyricsFitDuration(it, expectedDurationSeconds) }
        val richSyncLyrics = normalizeSimpMusicSyncedLyrics(
            optString("richSyncLyrics").takeIf { it.isNotBlank() }
        )?.takeIf { timedLyricsFitDuration(it, expectedDurationSeconds) }
        val plainLyrics = optString("plainLyrics").takeIf { it.isNotBlank() }
            ?: optString("plainLyric").takeIf { it.isNotBlank() }
        val translatedLyrics = normalizeSimpMusicSyncedLyrics(
            optString("translatedLyrics").takeIf { it.isNotBlank() }
                ?: optString("translatedLyric").takeIf { it.isNotBlank() }
        )?.takeIf { timedLyricsFitDuration(it, expectedDurationSeconds) }
        val translatedLanguage = optString("language").takeIf { it.isNotBlank() }

        if (syncedLyrics == null && richSyncLyrics == null && plainLyrics == null && translatedLyrics == null) return null

        return SimpMusicLyricsResult(
            syncedLyrics = syncedLyrics ?: richSyncLyrics,
            richSyncLyrics = richSyncLyrics,
            plainLyrics = plainLyrics,
            translatedLyrics = translatedLyrics,
            translatedLanguage = translatedLanguage,
            videoId = candidateVideoId,
            title = candidateTitle,
            artist = candidateArtist,
            album = candidateAlbum,
            durationSeconds = candidateDurationSeconds,
        )
    }

    val candidateObjects = buildList {
        root.optJSONObject("data")?.let { data ->
            val wrapped = data.optJSONArray("data")
            if (wrapped != null) {
                (0 until wrapped.length()).mapNotNullTo(this) { wrapped.optJSONObject(it) }
            } else {
                add(data)
            }
        }
        listOf(root.optJSONArray("data"), root.optJSONArray("result")).forEach { candidates ->
            if (candidates != null) {
                (0 until candidates.length()).mapNotNullTo(this) { candidates.optJSONObject(it) }
            }
        }
        if (isEmpty()) add(root)
    }

    return candidateObjects
        .mapNotNull { it.toLyricsResult() }
        .maxByOrNull { candidate ->
            when {
                !candidate.translatedLyrics.isNullOrBlank() -> 4
                !candidate.syncedLyrics.isNullOrBlank() -> 3
                !candidate.richSyncLyrics.isNullOrBlank() -> 2
                !candidate.plainLyrics.isNullOrBlank() -> 1
                else -> 0
            }
        }
}

suspend fun fetchSimpMusicLyrics(
    videoId: String,
    title: String,
    artist: String,
    album: String?,
    durationSeconds: Long,
    translatedLanguage: String? = null,
    useTranslatedLyrics: Boolean = false,
): SimpMusicLyricsResult? {
    if (videoId.isBlank() || title.isBlank() || artist.isBlank() || durationSeconds <= 0L) return null

    return withContext(Dispatchers.IO) {
        runCatching {
            fun fetchJson(url: String): String? {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "SimpMusicLyrics/1.0")
                    setRequestProperty("Content-Type", "application/json")
                }

                return if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    connection.inputStream.bufferedReader().use { it.readText() }
                } else {
                    null
                }
            }

            fun parseResponse(raw: String): SimpMusicLyricsResult? =
                parseSimpMusicLyricsJson(
                    raw = raw,
                    expectedVideoId = videoId,
                    expectedTitle = title,
                    expectedArtist = artist,
                    expectedAlbum = album,
                    expectedDurationSeconds = durationSeconds,
                )

            val baseResult = fetchJson("$SIMPMUSIC_LYRICS_API/$videoId?limit=10")
                ?.let(::parseResponse)
                ?: return@runCatching null

            if (!useTranslatedLyrics || translatedLanguage.isNullOrBlank()) {
                return@runCatching baseResult
            }

            val translatedResult = fetchJson("$SIMPMUSIC_LYRICS_API/translated/$videoId/${translatedLanguage.lowercase()}?limit=1")
                ?.let(::parseResponse)

            if (translatedResult?.translatedLyrics.isNullOrBlank()) {
                return@runCatching baseResult
            }

            baseResult.copy(
                syncedLyrics = translatedResult?.translatedLyrics ?: baseResult.syncedLyrics,
                translatedLyrics = translatedResult?.translatedLyrics,
                translatedLanguage = translatedResult?.translatedLanguage ?: translatedLanguage.lowercase()
            )
        }.getOrNull()
    }
}

private fun filteredVideoAuthorNames(authors: List<Innertube.Info<*>>?): List<String> =
    authors
        ?.mapNotNull { author ->
            val name = author.name?.trim().orEmpty()
            when {
                name.isBlank() -> null
                name.equals("null", ignoreCase = true) -> null
                name.matches(Regex("\\s*([,&])\\s*")) -> null
                author.endpoint != null -> name
                name.contains(" views", ignoreCase = true) -> null
                name.contains(" view", ignoreCase = true) -> null
                else -> name
            }
        }
        ?.distinct()
        .orEmpty()

fun sanitizePlaybackUri(raw: String): Uri {
    val trimmed = raw.trim().removeSurrounding("\"").removeSurrounding("'")
    if (
        trimmed.isBlank() ||
        trimmed.equals("null", ignoreCase = true) ||
        trimmed.equals("undefined", ignoreCase = true) ||
        trimmed.equals("about:blank", ignoreCase = true)
    ) {
        return Uri.EMPTY
    }

    val originalUri = runCatching { trimmed.toUri() }.getOrNull()
    if (
        originalUri != null &&
        !originalUri.scheme.isNullOrBlank()
    ) {
        val sanitized = originalUri.buildUpon()
            .clearQuery()
            .fragment(null)
            .build()
        if (
            (sanitized.scheme.equals("file", ignoreCase = true) ||
                sanitized.scheme.equals("content", ignoreCase = true)) &&
            sanitized.path.isNullOrBlank()
        ) {
            return Uri.EMPTY
        }
        return sanitized
    }

    val cleaned = trimmed
        .substringBefore(" ")
        .substringBefore("?")
        .substringBefore("#")
        .trim()

    if (
        cleaned.isBlank() ||
        cleaned.equals("null", ignoreCase = true) ||
        cleaned.equals("undefined", ignoreCase = true)
    ) {
        return Uri.EMPTY
    }

    return runCatching {
        val parsed = cleaned.toUri()
        when {
            parsed == Uri.EMPTY -> Uri.EMPTY
            parsed.scheme.isNullOrBlank() -> {
                if (cleaned.contains('/') || cleaned.contains('\\')) {
                    cleaned.replace('\\', '/').toUri()
                } else if (cleaned.any { it.isLetterOrDigit() }) {
                    cleaned.toUri()
                } else {
                    Uri.EMPTY
                }
            }
            else -> parsed.buildUpon()
                .clearQuery()
                .fragment(null)
                .build()
        }
    }.getOrElse { Uri.EMPTY }
}

val Innertube.AlbumItem.asAlbum: Album
    get() = Album (
        id = key,
        title = info?.name,
        thumbnailUrl = thumbnail?.url,
        year = year,
        authorsText = authors?.joinToString(", ") { it.name ?: "" },
        //shareUrl =
    )

val Innertube.Podcast.EpisodeItem.asMediaItem: MediaItem
    @UnstableApi
    get() = MediaItem.Builder()
        .setMediaId(videoId)
        .setUri(sanitizePlaybackUri(videoId))
        .setCustomCacheKey(videoId)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(author.toString())
                .setAlbumTitle(title)
                .setArtworkUri(thumbnail.firstOrNull()?.url?.toUri())
                .setExtras(
                    bundleOf(
                        //"albumId" to album?.endpoint?.browseId,
                        "durationText" to durationString,
                        "artistNames" to ArrayList(listOfNotNull(author)),
                        EXTRAS_KEY_IS_EXPLICIT to false,
                        //"artistIds" to authors?.mapNotNull { it.endpoint?.browseId },
                    )
                )
                .build()
        )
        .build()

val Innertube.SongItem.asMediaItem: MediaItem
    @UnstableApi
    get() = MediaItem.Builder()
        .setMediaId(key)
        .setUri(sanitizePlaybackUri(key))
        .setCustomCacheKey(key)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(info?.name)
                .setArtist(filteredVideoAuthorNames(authors).joinToString(", ").takeIf { it.isNotBlank() })
                .setAlbumTitle(album?.name)
                .setArtworkUri(thumbnail?.url?.toUri())
                .setExtras(
                    bundleOf(
                        "albumId" to album?.endpoint?.browseId,
                        "durationText" to durationText,
                        "artistNames" to ArrayList(filteredVideoAuthorNames(authors)),
                        "artistIds" to ArrayList(authors?.mapNotNull { it.endpoint?.browseId }.orEmpty()),
                        EXPLICIT_BUNDLE_TAG to explicit,
                        EXTRAS_KEY_IS_EXPLICIT to explicit,
                        "setVideoId" to setVideoId,
                    )
                )
                .build()
        )
        .build()

val Innertube.SongItem.asSong: Song
    get() = Song (
        id = key,
        title = (if( explicit ) EXPLICIT_PREFIX else "").plus( info?.name ?: "" ),
        artistsText = filteredVideoAuthorNames(authors).joinToString(", ").takeIf { it.isNotBlank() },
        durationText = durationText,
        thumbnailUrl = thumbnail?.url
    )

val Innertube.VideoItem.asMediaItem: MediaItem
    @UnstableApi
    get() = MediaItem.Builder()
        .setMediaId(key)
        .setUri(sanitizePlaybackUri(key))
        .setCustomCacheKey(key)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(info?.name)
                .setArtist(filteredVideoAuthorNames(authors).joinToString(", "))
                .setArtworkUri(thumbnail?.url?.toUri())
                .setExtras(
                    bundleOf(
                        "durationText" to durationText,
                        "artistNames" to ArrayList(filteredVideoAuthorNames(authors)),
                        "artistIds" to ArrayList(authors?.mapNotNull { it.endpoint?.browseId }.orEmpty()),
                        "isOfficialMusicVideo" to isOfficialMusicVideo,
                        "isUserGeneratedContent" to isUserGeneratedContent,
                        "isVideo" to true,
                        // "artistNames" to if (isOfficialMusicVideo) authors?.filter { it.endpoint != null }?.mapNotNull { it.name } else null,
                        // "artistIds" to if (isOfficialMusicVideo) authors?.mapNotNull { it.endpoint?.browseId } else null,
                    )
                )
                .build()
        )
        .build()


val Song.asMediaItem: MediaItem
    @UnstableApi
    get() = MediaItem.Builder()
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(cleanPrefix(title))
                .setArtist(artistsText?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) })
                .setArtworkUri(thumbnailUrl?.toUri())
                .setExtras(
                    bundleOf(
                        "durationText" to durationText,
                        EXPLICIT_BUNDLE_TAG to title.startsWith( EXPLICIT_PREFIX, true ),
                        EXTRAS_KEY_IS_EXPLICIT to title.startsWith( EXPLICIT_PREFIX, true )
                    )
                )
                 .setIsPlayable(true)
                .setIsBrowsable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build()
        )
        .setMediaId(id)
        .setUri(
            when {
                id.startsWith(LOCAL_KEY_PREFIX) -> resolveLocalMediaUri(id)
                id.startsWith("content://", true) || id.startsWith("file://", true) -> sanitizePlaybackUri(id)
                else -> sanitizePlaybackUri(id)
            }
        )
        .setCustomCacheKey(id)
        .build()

val Innertube.VideoItem.asSong: Song
    get() = Song (
        id = key,
        title = info?.name ?: "",
        artistsText = filteredVideoAuthorNames(authors).joinToString(", "),
        durationText = durationText,
        thumbnailUrl = thumbnail?.url
    )

val MediaItem.asSong: Song
    get() = Song (
        id = when {
            mediaId.startsWith(LOCAL_KEY_PREFIX) -> mediaId
            mediaId.startsWith("content://", true) -> mediaId
            mediaId.startsWith("file://", true) -> mediaId
            else -> mediaId.split("/").lastOrNull() ?: mediaId
        },
        title = cleanPrefix(mediaMetadata.title?.toString()?.takeIf { !it.equals("null", ignoreCase = true) }.orEmpty()),
        artistsText = mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) },
        durationText = mediaMetadata.extras?.getString("durationText"),
        thumbnailUrl = mediaMetadata.artworkUri
            ?.toString()
            ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
    )

val MediaItem.cleaned: MediaItem
    get() {
        // Add more if needed
        val isTitleModified = mediaMetadata.title?.startsWith( MODIFIED_PREFIX )
        val isArtistModified = mediaMetadata.artist?.startsWith( MODIFIED_PREFIX )

        if( isTitleModified == false && isArtistModified == false )
            // Return as-is if no property is modified
            // Reduce conversion time significantly when
            // some (if not most) of media items are not modified.
            return this

        val newMetadata: MediaMetadata = mediaMetadata.buildUpon()
                                                      .setTitle( cleanPrefix(mediaMetadata.title.toString()) )
                                                      .setArtist( cleanPrefix(mediaMetadata.artist.toString()) )
                                                      .build()
        return buildUpon().setMediaMetadata( newMetadata ).build()
    }

val MediaItem.isVideo: Boolean
    get() = mediaMetadata.extras?.getBoolean("isVideo") == true

val MediaItem.isExplicit: Boolean
    get() {
        val isTitleContain = mediaMetadata.title?.startsWith( EXPLICIT_PREFIX, true )
        val isBundleContain = mediaMetadata.extras?.getBoolean( EXPLICIT_BUNDLE_TAG )
        val isStandardContain = mediaMetadata.extras?.getBoolean("androidx.media3.session.EXTRAS_KEY_IS_EXPLICIT")

        return isTitleContain == true || isBundleContain == true || isStandardContain == true
    }


fun formatAsDuration(millis: Long) = DateUtils.formatElapsedTime(millis / 1000).removePrefix("0")
fun durationToMillis(duration: String): Long {
    val parts = duration
        .trim()
        .split(":")
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    return when (parts.size) {
        1 -> (parts[0].toLongOrNull() ?: 0L) * 1000L
        2 -> {
            val minutes = parts[0].toLongOrNull() ?: 0L
            val seconds = parts[1].toLongOrNull() ?: 0L
            minutes * 60_000L + seconds * 1000L
        }
        3 -> {
            val hours = parts[0].toLongOrNull() ?: 0L
            val minutes = parts[1].toLongOrNull() ?: 0L
            val seconds = parts[2].toLongOrNull() ?: 0L
            hours * 3_600_000L + minutes * 60_000L + seconds * 1000L
        }
        else -> 0L
    }
}

fun durationTextToMillis(duration: String): Long = durationToMillis(duration)

private fun stripLyricDelimitedSegments(
    text: String,
    open: Char,
    close: Char
): String {
    val builder = StringBuilder(text.length)
    var index = 0
    while (index < text.length) {
        if (text[index] == open) {
            val end = text.indexOf(close, startIndex = index + 1)
            if (end > index) {
                index = end + 1
                continue
            }
        }
        builder.append(text[index])
        index++
    }
    return builder.toString()
}

private fun cleanPlainTimedLyricLine(line: String): String =
    stripLyricDelimitedSegments(
        stripLyricDelimitedSegments(
            line.replace(Regex("""\[[^\]]*]"""), "").trim(),
            '{',
            '}'
        ),
        '<',
        '>'
    ).trim()

fun plainLyricsFromTimedText(timedLyrics: String?): String? =
    timedLyrics
        ?.lineSequence()
        ?.map(::cleanPlainTimedLyricLine)
        ?.filter { it.isNotBlank() }
        ?.joinToString("\n")
        ?.ifBlank { null }

fun matchingLrcLibTracks(
    tracks: List<it.fast4x.lrclib.models.Track>,
    title: String,
    artist: String,
    durationMs: Long,
    album: String? = null,
): List<it.fast4x.lrclib.models.Track> {
    val durationSeconds = (durationMs / 1_000L).coerceAtLeast(0L)
    if (title.isBlank() || artist.isBlank() || durationSeconds <= 0L) return emptyList()

    return tracks
        .asSequence()
        .filter { it.matchesMetadataFor(artist, title, durationSeconds, album) }
        .filter { it.hasConservativeSyncedTiming(durationSeconds) }
        .sortedWith(
            compareBy<it.fast4x.lrclib.models.Track> {
                kotlin.math.abs(it.duration - durationSeconds)
            }.thenBy(it.fast4x.lrclib.models.Track::id)
        )
        .toList()
}

fun pickBestLrcLibTrack(
    tracks: List<it.fast4x.lrclib.models.Track>,
    title: String,
    artist: String,
    durationMs: Long,
    album: String? = null,
): it.fast4x.lrclib.models.Track? =
    matchingLrcLibTracks(tracks, title, artist, durationMs, album).firstOrNull()

fun formatAsTime(millis: Long): String {
    //if (millis == 0L) return ""
    val timePart1 = Duration.ofMillis(millis).toMinutes().minutes
    val timePart2 = Duration.ofMillis(millis).seconds % 60

    return "${timePart1} ${timePart2}s"
}

@JvmName("ResultInnertubeItemsPageCompleted")
suspend fun Result<Innertube.ItemsPage<Innertube.SongItem>?>.completed(
    maxDepth: Int =  Int.MAX_VALUE
): Result<Innertube.ItemsPage<Innertube.SongItem>?> = runCatching {
    val page = getOrThrow()
    val songs = page?.items.orEmpty().toMutableList()
    var continuation = page?.continuation

    var depth = 0
    var continuationsList = arrayOf<String>()
    //continuationsList += continuation.orEmpty()

    println("mediaItem playlist completed() continuation? $continuation")

    while (continuation != null && depth++ < maxDepth) {
        val newSongs = Innertube
            .playlistPage(
                body = ContinuationBody(continuation = continuation)
            )
            ?.getOrNull()
            ?.takeUnless { it.items.isNullOrEmpty() } ?: break

        newSongs.items?.let { songs += it.filter { it !in songs } }
        continuation = newSongs.continuation

        //println("mediaItem loop $depth continuation founded ${continuationsList.contains(continuation)} $continuation")
        if (continuationsList.contains(continuation)) break

        continuationsList += continuation.orEmpty()
        //println("mediaItem loop continuationList size ${continuationsList.size}")
    }

    page?.copy(items = songs, continuation = null)
}.also { it.exceptionOrNull()?.printStackTrace() }

@JvmName("ResultInnertubePlaylistOrAlbumPageCompleted")
suspend fun Result<Innertube.PlaylistOrAlbumPage>.completed(
    maxDepth: Int =  Int.MAX_VALUE
): Result<Innertube.PlaylistOrAlbumPage> = runCatching {
    val page = getOrThrow()
    val songsPage = runCatching {
        page.songsPage
    }.onFailure {
        println("Innertube songsPage PlaylistOrAlbumPage>.completed ${it.stackTraceToString()}")
    }
    val itemsPage = songsPage.completed(maxDepth).getOrThrow()
    page.copy(songsPage = itemsPage)
}.onFailure {
    println("Innertube PlaylistOrAlbumPage>.completed ${it.stackTraceToString()}")
}

//@JvmName("completedPlaylist")
suspend fun Result<LibraryPage?>.completed(): Result<LibraryPage> = runCatching {
    val page = getOrThrow()
    val items = page?.items?.toMutableList()
    var continuation = page?.continuation
    while (continuation != null) {
        val continuationPage = Innertube.libraryContinuation(continuation).getOrNull()
        if (continuationPage != null)
            if (items != null) {
                items += continuationPage.items
            }

        continuation = continuationPage?.continuation
    }
    LibraryPage(
        items = items ?: emptyList(),
        continuation = page?.continuation
    )
}


@Composable
fun CheckAvailableNewVersion(
    onDismiss: () -> Unit,
    updateAvailable: (Boolean) -> Unit
) {
    var updatedProductName = ""
    var updatedVersionName = ""
    var updatedVersionCode = 0
    val file = File(LocalContext.current.filesDir, "RiMusicUpdatedVersionCode.ver")
    if (file.exists()) {
        val dataText = file.readText().substring(0, file.readText().length - 1).split("-")
        updatedVersionCode =
            try {
                dataText.first().toInt()
            } catch (e: Exception) {
                0
            }
        updatedVersionName = if(dataText.size == 3) dataText[1] else ""
        updatedProductName =  if(dataText.size == 3) dataText[2] else ""
    }

    if (updatedVersionCode > getVersionCode()) {
        //if (updatedVersionCode > BuildConfig.VERSION_CODE)
        NewVersionDialog(
            updatedVersionName = updatedVersionName,
            updatedVersionCode = updatedVersionCode,
            updatedProductName = updatedProductName,
            onDismiss = onDismiss
        )
        updateAvailable(true)
    } else {
        updateAvailable(false)
        onDismiss()
    }
}

fun isNetworkConnected(context: Context): Boolean = context.isNetworkConnected

@Composable
fun isNetworkAvailableComposable(): Boolean {
    val context = LocalContext.current
    return context.isNetworkAvailableComposable.value
}


@Composable
fun getVersionName(): String {
    val context = LocalContext.current
    try {
        val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        return pInfo.versionName ?: ""
    } catch (e: PackageManager.NameNotFoundException) {
        e.printStackTrace()
    }
    return ""
}
@RequiresApi(Build.VERSION_CODES.P)
@Composable
fun getLongVersionCode(): Long {
    val context = LocalContext.current
    try {
        val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        return pInfo.longVersionCode
    } catch (e: PackageManager.NameNotFoundException) {
        e.printStackTrace()
    }
    return 0L
}


@Composable
fun getVersionCode(): Int {
    val context = LocalContext.current
    try {
        val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        return pInfo.longVersionCode.toInt()
    } catch (e: PackageManager.NameNotFoundException) {
        e.printStackTrace()
    }
    return 0
}


inline val isAtLeastAndroid6
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M

inline val isAtLeastAndroid7
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N

inline val isAtLeastAndroid8
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

inline val isAtLeastAndroid81
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1

inline val isAtLeastAndroid10
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

inline val isAtLeastAndroid11
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

inline val isAtLeastAndroid12
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

inline val isAtLeastAndroid13
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

inline val isAtLeastAndroid14
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

fun Modifier.conditional(condition : Boolean, modifier : Modifier.() -> Modifier) : Modifier {
    return if (condition) {
        then(modifier(Modifier))
    } else {
        this
    }
}

suspend fun downloadSyncedLyrics( song: Song ) {
    val storedLyrics = Database.lyricsTable.findBySongId( song.id ).first()
    if( storedLyrics?.synced != null ) return

    val title = song.cleanTitle()
    val artist = song.cleanArtistsText()
    val durationMs = durationTextToMillis(song.durationText.orEmpty())
    var fetchedLyrics: Lyrics? = null

    LrcLib.lyrics(
        artist = artist,
        title = title,
        duration = durationMs.milliseconds
    )?.getOrNull()?.text?.takeIf(String::isNotBlank)?.let {
        fetchedLyrics = Lyrics(
            songId = song.id,
            fixed = storedLyrics?.fixed ?: plainLyricsFromTimedText(it),
            synced = it
        )
    }

    if (fetchedLyrics?.synced.isNullOrBlank()) {
        BetterLyricsProvider.lyrics(
            title = title,
            artist = artist,
            durationSeconds = (durationMs / 1000).toInt()
        )?.let { betterLyrics ->
            fetchedLyrics = Lyrics(
                songId = song.id,
                fixed = betterLyrics.plainLyrics ?: storedLyrics?.fixed,
                synced = betterLyrics.syncedLyrics ?: storedLyrics?.synced
            )
        }
    }

    if (fetchedLyrics?.synced.isNullOrBlank()) {
        fetchSimpMusicLyrics(
            videoId = song.id,
            title = title,
            artist = artist,
            album = null,
            durationSeconds = durationMs / 1_000L,
        )?.let { simpLyrics ->
            fetchedLyrics = Lyrics(
                songId = song.id,
                fixed = simpLyrics.plainLyrics ?: storedLyrics?.fixed,
                synced = simpLyrics.syncedLyrics ?: storedLyrics?.synced
            )
        }
    }

    if (fetchedLyrics?.synced.isNullOrBlank()) {
        KuGou.lyrics(
            artist = artist,
            title = title,
            duration = durationMs / 1000
        )?.getOrNull()?.value?.takeIf(String::isNotBlank)?.let {
            fetchedLyrics = Lyrics(
                songId = song.id,
                fixed = fetchedLyrics?.fixed ?: storedLyrics?.fixed,
                synced = it
            )
        }
    }

    if( fetchedLyrics != null )
        Database.asyncTransaction {
            songTable.insertIgnore(song)
            lyricsTable.upsert( fetchedLyrics!! )
        }
}

suspend fun addToYtPlaylist(
    localPlaylistId: Long,
    position: Int,
    ytplaylistId: String,
    mediaItems: List<MediaItem>
) {
    if (mediaItems.isEmpty()) return

    if (isYouTubeSyncEnabled()) {
        addVideosToYtmPlaylistDirect(ytplaylistId, mediaItems.map { it.mediaId })
            ?.onSuccess { insertedCount ->
                Database.playlistTable
                    .findById(localPlaylistId)
                    .first()
                    ?.let { playlist ->
                        Database.mapIgnore(playlist, *mediaItems.toTypedArray())
                    }
                Toaster.n(
                    insertedCount.toString() + " " +
                        appContext().resources.getString(R.string.songs_added_in_yt)
                )
                return
            }
            ?.onFailure {
                Timber.w(it, "Direct YouTube Music playlist insert failed; falling back to Innertube")
            }
    }

    val confirmedItems = mutableListOf<MediaItem>()
    val mediaItemsChunks = mediaItems.chunked(50)
    mediaItemsChunks.forEachIndexed { index, items ->
        if (mediaItems.size > 50 && index == 0) {
            Toaster.i(
                mediaItems.size.toString() + " " +
                    appContext().resources.getString(R.string.songs_adding_in_yt)
            )
        } else if (index > 0) {
            delay(2_000L)
        }

        addToPlaylist(ytplaylistId, items.map { it.mediaId })
            .onSuccess {
                confirmedItems += items
            }
            .onFailure { error ->
                Timber.w(
                    error,
                    "YtMusic bulk playlist insert failed for chunk size=%s",
                    items.size
                )
                if (
                    error is ClientRequestException &&
                    error.response.status == HttpStatusCode.BadRequest
                ) {
                    Toaster.w(R.string.adding_yt_to_pl_failed)
                    items.forEach { item ->
                        delay(500L)
                        addToPlaylist(ytplaylistId, item.mediaId)
                            .onSuccess {
                                confirmedItems += item
                            }
                            .onFailure { itemError ->
                                Timber.w(
                                    itemError,
                                    "YtMusic single playlist insert failed mediaId=%s",
                                    item.mediaId
                                )
                                Toaster.e(
                                    appContext().resources.getString(
                                        R.string.songs_add_yt_failed
                                    ) + item.mediaMetadata.title + " - " +
                                        item.mediaMetadata.artist
                                )
                            }
                    }
                }
            }
    }

    if (confirmedItems.isNotEmpty()) {
        val uniqueConfirmedItems = confirmedItems.distinctBy { it.mediaId }
        Database.playlistTable
            .findById(localPlaylistId)
            .first()
            ?.let { playlist ->
                Database.mapIgnore(playlist, *uniqueConfirmedItems.toTypedArray())
            }
        Toaster.n(
            uniqueConfirmedItems.size.toString() + " " +
                appContext().resources.getString(R.string.songs_added_in_yt)
        )
    } else {
        Toaster.e(R.string.songs_add_yt_failed)
    }
}
suspend fun addSongToYtPlaylist(localPlaylistId: Long, position: Int, ytplaylistId: String, mediaItem: MediaItem){
    if (isYouTubeSyncEnabled()) {
        addVideosToYtmPlaylistDirect(ytplaylistId, listOf(mediaItem.mediaId))
            ?.onSuccess {
                Database.playlistTable.findById(localPlaylistId).first()?.let {
                    Database.mapIgnore(it, mediaItem)
                }
                Toaster.s(R.string.songs_add_yt_success)
                return
            }
            ?.onFailure {
                Timber.w(it, "Direct YouTube Music playlist insert failed; falling back to Innertube")
            }

        addToPlaylist(ytplaylistId,mediaItem.mediaId)
            .onSuccess {
                Database.playlistTable.findById( localPlaylistId ).first()?.let {
                    Database.mapIgnore( it, mediaItem )
                }
                Toaster.s( R.string.songs_add_yt_success )
            }
            .onFailure {
                Toaster.e( R.string.songs_add_yt_failed )
            }

    }
}

private suspend fun addVideosToYtmPlaylistDirect(
    playlistId: String,
    mediaIds: List<String>
): Result<Int>? {
    val session = YouTubeSessionStore.applyCurrentSession(appContext()) ?: return null
    if (!YouTubeSessionStore.hasAuthCookies(session.cookie)) return null
    return YtmSessionApi.addVideosToPlaylist(
        cookies = session.cookie,
        playlistId = playlistId,
        videoIds = mediaIds,
        authUser = session.authUser.ifBlank { null },
        pageId = session.pageId.ifBlank { null }
    )
}


@OptIn(UnstableApi::class)
suspend fun addToYtLikedSong(mediaItem: MediaItem) {
    if( !isYouTubeSyncEnabled() ) return

    val isSongLiked = withContext(Dispatchers.IO) {
        Database.insertIgnore(mediaItem)
        Database.songTable.isLiked(mediaItem.mediaId).first()
    }

    val isSuccess: Boolean =
        (if( isSongLiked ) likeVideoOrSong( mediaItem.mediaId ) else removelikeVideoOrSong( mediaItem.mediaId )).isSuccess

    val messageId = when {
        isSongLiked && isSuccess -> R.string.songs_liked_yt
        isSongLiked && !isSuccess -> R.string.songs_liked_yt_failed
        !isSongLiked && isSuccess -> R.string.song_unliked_yt
        !isSongLiked && !isSuccess -> R.string.songs_unliked_yt_failed
        else -> throw RuntimeException()
    }

    if( isSuccess ) {
        Database.songTable.toggleLike(mediaItem.mediaId)
        Toaster.s( messageId )
    } else
        Toaster.e( messageId)
}

@OptIn(UnstableApi::class)
suspend fun addToYtLikedSongs(mediaItems: List<MediaItem>){
    if( !isYouTubeSyncEnabled() ) return

    mediaItems.forEachIndexed { index, item ->
        delay(1000)

        likeVideoOrSong( item.mediaId )
            .onSuccess {
                Database.asyncTransaction {
                    insertIgnore( item )
                    songTable.likeState( item.mediaId, true )
                    MyDownloadHelper.autoDownloadWhenLiked(
                        context(),
                        item
                    )

                    Toaster.s(
                        "${index + 1}/${mediaItems.size} " + appContext().resources.getString(R.string.songs_liked_yt)
                    )
                }
            }
            .onFailure {
                Toaster.e( "${index + 1}/${mediaItems.size} " + appContext().resources.getString(R.string.songs_liked_yt_failed) )
            }
    }
}
