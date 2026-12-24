/*
 * Inspired by iTune's "Because you listened to" Home shelf.
 * iTune copyright (C) 2026 DxV Studio ~~ Dark; credits: DxV Studio, AirBeats, Dark.
 * iTune is anyone can use.
 */
package app.it.fast4x.rimusic.ui.screens.home

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.utils.BlockedArtists
import app.it.fast4x.rimusic.utils.asSong
import app.it.fast4x.rimusic.utils.isYouTubeVideoId
import app.it.fast4x.rimusic.utils.preferences
import app.kreate.android.me.knighthat.database.ext.SongListeningStat
import app.kreate.android.me.knighthat.coil.ImageCacheFactory
import app.kreate.android.me.knighthat.component.menu.song.SongItemMenu
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.models.bodies.NextBody
import it.fast4x.innertube.requests.nextPage
import it.fast4x.innertube.requests.relatedPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.exp

/** A listener's own song, followed by the songs returned by its radio queue. */
@Serializable
data class BecauseYouListenedShelf(val seed: Song, val songs: List<Song>)

private object BecauseYouListenedRepository {
    private const val ROTATION_MS = 6 * 60 * 60 * 1000L
    private const val RETRY_MS = 30 * 60 * 1000L
    private const val CACHE_KEY = "home/becauseYouListened/shelves/v1"
    private const val HALF_LIFE_MS = 21.0 * 24 * 60 * 60 * 1000
    @Serializable
    private data class Snapshot(
        val rotation: Long,
        val shelves: List<BecauseYouListenedShelf>,
        val blockedSignature: Int = 0,
    )
    private val loadMutex = Mutex()
    private var snapshot: Snapshot? = null

    private fun rotation(now: Long = System.currentTimeMillis()): Long = now / ROTATION_MS
    private fun blockedSignature(): Int = 31 * BlockedArtists.entries.value.hashCode() +
        BlockedArtists.songs.value.hashCode()

    private fun snapshot(preferences: SharedPreferences): Snapshot? = synchronized(this) {
        snapshot ?: preferences.getString(CACHE_KEY, null)
            ?.let { stored -> runCatching { Json.decodeFromString<Snapshot>(stored) }.getOrNull() }
            .also { snapshot = it }
    }

    fun currentShelves(preferences: SharedPreferences): List<BecauseYouListenedShelf> =
        snapshot(preferences)?.shelves.orEmpty()

    fun nextRefreshDelay(preferences: SharedPreferences): Long {
        val now = System.currentTimeMillis()
        return if (snapshot(preferences)?.let {
                it.rotation == rotation(now) && it.blockedSignature == blockedSignature()
            } == true) {
            ROTATION_MS - now % ROTATION_MS + 100L
        } else {
            RETRY_MS
        }
    }

    private fun seeds(
        stats: List<SongListeningStat>,
        rotation: Long,
    ): List<Song> {
        val now = System.currentTimeMillis()
        val ranked = stats.asSequence()
            .filter { it.song.id.isYouTubeVideoId() && it.song.title.isNotBlank() &&
                !BlockedArtists.blocksSong(it.song) }
            .sortedByDescending { stat ->
                val age = (now - stat.lastPlayedAt).coerceAtLeast(0L).toDouble()
                (stat.playCount.toDouble() + stat.playTimeMs / 60_000.0) *
                    exp(-age * 0.69314718056 / HALF_LIFE_MS)
            }
            .map { it.song }
            .distinctBy(Song::id)
            .take(6)
            .toList()
        if (ranked.size <= 2) return ranked
        val first = (rotation % ranked.size).toInt()
        return listOf(ranked[first], ranked[(first + 1) % ranked.size])
    }

    suspend fun load(
        stats: List<SongListeningStat>,
        preferences: SharedPreferences,
    ): List<BecauseYouListenedShelf> = loadMutex.withLock {
        if (stats.isEmpty()) {
            synchronized(this) { snapshot = null }
            preferences.edit { remove(CACHE_KEY) }
            return@withLock emptyList()
        }
        val currentRotation = rotation()
        val currentBlockedSignature = blockedSignature()
        snapshot(preferences)?.takeIf {
            it.rotation == currentRotation && it.blockedSignature == currentBlockedSignature
        }?.let {
            return@withLock it.shelves
        }

        val updated = coroutineScope {
            seeds(stats, currentRotation).map { seed ->
                async(Dispatchers.IO) {
                    fetchRadio(seed.id).takeIf { it.size >= 4 }
                        ?.let { BecauseYouListenedShelf(seed, it) }
                }
            }.awaitAll().filterNotNull()
        }
        if (updated.isNotEmpty()) {
            val fresh = Snapshot(currentRotation, updated, currentBlockedSignature)
            synchronized(this) { snapshot = fresh }
            preferences.edit { putString(CACHE_KEY, Json.encodeToString(fresh)) }
            updated
        } else {
            snapshot(preferences)?.shelves.orEmpty()
        }
    }

    private suspend fun fetchRadio(seedId: String): List<Song> = withContext(Dispatchers.IO) {
        try {
            fun List<Innertube.SongItem>.usableSongs(): List<Song> =
                map { it.asSong }
                    .filter { it.id != seedId && it.id.isYouTubeVideoId() && it.title.isNotBlank() &&
                        !BlockedArtists.blocksSong(it) }
                    .distinctBy(Song::id)

            val radio = withTimeoutOrNull(8_000L) {
                Innertube.nextPage(NextBody(videoId = seedId))
                    ?.getOrNull()?.itemsPage?.items.orEmpty()
            }.orEmpty().usableSongs()
            val candidates = if (radio.size >= 4) radio else {
                val related = withTimeoutOrNull(7_000L) {
                    Innertube.relatedPage(NextBody(videoId = seedId))
                        ?.getOrNull()?.songs.orEmpty()
                }.orEmpty().usableSongs()
                radio + related
            }
            candidates
                .distinctBy(Song::id)
                .take(15)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }
}

/** Keeps a discovery pair steady for six hours, then rotates among recent listening favorites. */
@Composable
fun rememberBecauseYouListenedShelves(refreshKey: Int = 0): List<BecauseYouListenedShelf> {
    val preferences = LocalContext.current.preferences
    val blockedArtists by BlockedArtists.entries.collectAsState()
    val blockedSongs by BlockedArtists.songs.collectAsState()
    val history by produceState<List<SongListeningStat>?>(null) {
        Database.eventTable.findSongListeningStatsBetween(from = 0, to = Long.MAX_VALUE, limit = 200)
            .collect { value = it }
    }
    var shelves by remember(preferences) {
        mutableStateOf(BecauseYouListenedRepository.currentShelves(preferences))
    }
    LaunchedEffect(history, refreshKey, preferences, blockedArtists, blockedSongs) {
        val currentHistory = history ?: return@LaunchedEffect
        while (true) {
            shelves = BecauseYouListenedRepository.load(currentHistory, preferences)
            delay(BecauseYouListenedRepository.nextRefreshDelay(preferences))
        }
    }
    return shelves
}

/** iTune-inspired title and horizontally paged columns of four songs. */
@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BecauseYouListenedShelfRow(
    shelf: BecauseYouListenedShelf,
    navController: NavController,
    horizontalPadding: Dp = 20.dp,
    onSongClick: (Song) -> Unit,
) {
    val palette = colorPalette()
    val blockedArtists by BlockedArtists.entries.collectAsState()
    val blockedSongs by BlockedArtists.songs.collectAsState()
    if (BlockedArtists.blocksSong(shelf.seed, blockedArtists, blockedSongs)) return
    val visibleSongs = remember(shelf.songs, blockedArtists, blockedSongs) {
        shelf.songs.filterNot { BlockedArtists.blocksSong(it, blockedArtists, blockedSongs) }
    }
    if (visibleSongs.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { visibleSongs.firstOrNull()?.let(onSongClick) }
                .padding(horizontal = horizontalPadding, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Because you listened to ${shelf.seed.cleanTitle()}",
                color = palette.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(visibleSongs.chunked(4), key = { it.first().id }) { column ->
                Column(Modifier.width(310.dp)) {
                    column.forEachIndexed { index, song ->
                        val menu = SongItemMenu(navController, song)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { onSongClick(song) },
                                    onLongClick = { menu.openMenu() },
                                )
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ImageCacheFactory.AsyncImage(
                                thumbnailUrl = song.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.background2),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = song.cleanTitle(),
                                    color = palette.text,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                song.artistsText?.takeIf(String::isNotBlank)?.let { artist ->
                                    Text(
                                        text = artist,
                                        color = palette.textSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { menu.openMenu() },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreHoriz,
                                    contentDescription = "Options for ${song.cleanTitle()}",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (index < column.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 60.dp),
                                thickness = 0.5.dp,
                                color = palette.textSecondary.copy(alpha = 0.18f),
                            )
                        }
                    }
                }
            }
        }
    }
}
