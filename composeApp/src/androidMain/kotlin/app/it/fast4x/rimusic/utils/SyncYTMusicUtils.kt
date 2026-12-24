package app.it.fast4x.rimusic.utils

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.media3.common.util.UnstableApi
import app.kreate.android.R
import app.it.fast4x.rimusic.appRunningInBackground
import androidx.compose.ui.platform.LocalContext
import app.it.fast4x.rimusic.extensions.youtubelogin.YtmSessionApi
import app.it.fast4x.rimusic.extensions.youtubelogin.YtmSong
import app.it.fast4x.rimusic.extensions.youtubelogin.YouTubeRequestThrottler
import app.it.fast4x.rimusic.extensions.youtubelogin.YouTubeSessionStore
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.YtMusic
import it.fast4x.innertube.utils.completed
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.models.Album
import app.it.fast4x.rimusic.models.Artist
import app.it.fast4x.rimusic.models.Playlist
import app.it.fast4x.rimusic.ui.components.tab.toolbar.Descriptive
import app.it.fast4x.rimusic.ui.components.tab.toolbar.DynamicColor
import app.it.fast4x.rimusic.ui.components.tab.toolbar.MenuIcon
import app.it.fast4x.rimusic.ui.screens.settings.isYouTubeSyncEnabled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.widget.Toast
import app.it.fast4x.rimusic.cleanPrefix
import timber.log.Timber
import java.util.concurrent.atomic.AtomicLong

// ─────────────────────────────────────────────────────────────────────────────
// Module-level cache & timestamp
// ─────────────────────────────────────────────────────────────────────────────

private val ytmAlbumThumbnailCache = mutableMapOf<String, String?>()
private var lastFullAccountSyncAtMs = 0L
private var lastFullAccountSyncKey = ""
private val ytmAccountSyncMutex = Mutex()
private val ytmSyncOperationsLock = Any()
private val ytmSyncOperations = mutableMapOf<String, Deferred<Boolean>>()
private val ytmSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private val ytmSyncGeneration = AtomicLong(0L)
private const val YTM_SYNC_FRESH_MS = 24L * 60L * 60L * 1000L
private val ytmSyncPreferences by lazy {
    app.it.fast4x.rimusic.appContext().getSharedPreferences(
        "ytm_library_sync_v1",
        android.content.Context.MODE_PRIVATE,
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Internal data types
// ─────────────────────────────────────────────────────────────────────────────

private data class SessionLibraryScope(
    val sessionId: String,
    val cookie: String,
    val authUser: String?,
    val pageId: String?
)

private val SessionLibraryScope.isBrandAccount: Boolean
    get() = !pageId.isNullOrBlank()

private val SessionLibraryScope.requiresScopedSessionResults: Boolean
    get() = !pageId.isNullOrBlank()

private data class PlaylistSyncSong(
    val song: app.it.fast4x.rimusic.models.Song,
    val setVideoId: String? = null,
    val artists: List<Artist> = emptyList(),
    val album: Album? = null
)

// ─────────────────────────────────────────────────────────────────────────────
// Utility helpers
// ─────────────────────────────────────────────────────────────────────────────

private fun playlistIdCandidates(vararg ids: String): List<String> =
    ids.asSequence()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .flatMap { id -> sequenceOf(id, id.removePrefix("VL"), "VL${id.removePrefix("VL")}") }
        .distinct()
        .toList()

private fun playlistIdentityKey(playlistId: String, title: String): String =
    playlistId.removePrefix("VL").trim().ifBlank { title.trim().lowercase() }

private fun normalizedPlaylistName(name: String): String =
    cleanPrefix(name).trim().lowercase()

private fun parseRemoteSongCount(songCount: String, subtitle: String): Int =
    songCount.trim().toIntOrNull()
        ?: Regex("(\\d+)").find(subtitle)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: 0

private fun YtmSong.asArtists(): List<Artist> {
    val names = artistsText.ifBlank { artist }
        .split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
    val refs = artists
        .mapNotNull { ref ->
            ref.id.takeIf { it.isNotBlank() }?.let { id ->
                Artist(id = id, name = ref.name.ifBlank { names.firstOrNull() }, isYoutubeArtist = true)
            }
        }
    val idRefs = artistIds
        .mapIndexedNotNull { index, id ->
            id.takeIf { it.isNotBlank() }?.let {
                Artist(id = it, name = names.getOrNull(index) ?: names.firstOrNull(), isYoutubeArtist = true)
            }
        }
    val singleRef = artistId
        .takeIf { it.isNotBlank() }
        ?.let { Artist(id = it, name = names.firstOrNull(), isYoutubeArtist = true) }
        ?.let(::listOf)
        .orEmpty()

    return (refs + idRefs + singleRef).distinctBy { it.id }
}

private fun YtmSong.asAlbum(): Album? {
    val id = albumId.takeIf { it.isNotBlank() } ?: return null
    return Album(
        id = id,
        title = album.takeIf { it.isNotBlank() },
        authorsText = artistsText.takeIf { it.isNotBlank() } ?: artist.takeIf { it.isNotBlank() },
        thumbnailUrl = thumbnailUrl.takeIf { it.isNotBlank() } ?: thumbnail.takeIf { it.isNotBlank() },
        isYoutubeAlbum = true
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Generic safe YTM call wrapper — always off the main thread
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Wraps a suspending YTM/Innertube call with:
 *  - an explicit [Dispatchers.IO] context (fixes "Cannot access database on the main thread")
 *  - a configurable timeout
 *  - automatic retries with back-off
 */
private suspend fun <T> safeYtmCall(
    label: String,
    timeoutMs: Long = 10_000L,
    maxRetries: Int = 1,
    block: suspend () -> Result<T>,
): T? = withContext(Dispatchers.IO) {
    if (!isYouTubeSyncEnabled() || appRunningInBackground) {
        Timber.d("YTM sync call skipped in background label=%s", label)
        return@withContext null
    }
    repeat(maxRetries) { attempt ->
        try {
            return@withContext withTimeout(timeoutMs) {
                if (!isYouTubeSyncEnabled() || appRunningInBackground) {
                    Timber.d("YTM sync call aborted in background label=%s", label)
                    null
                } else {
                    block().getOrNull()
                }
            }
        } catch (error: kotlinx.coroutines.CancellationException) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            return@withContext null
        } catch (error: Exception) {
            Timber.w(error, "YTM sync call failed label=%s attempt=%s/%s", label, attempt + 1, maxRetries)
            if (attempt == maxRetries - 1) return@withContext null
            if (appRunningInBackground) return@withContext null
            delay(750L * (attempt + 1))
        }
    }
    null
}

// ─────────────────────────────────────────────────────────────────────────────
// Session scope helper
// ─────────────────────────────────────────────────────────────────────────────

private fun currentSessionLibraryScope(): SessionLibraryScope? {
    val session = YouTubeSessionStore.applyCurrentSession() ?: return null
    val cookie = session.cookie.takeIf { it.isNotBlank() } ?: return null
    return SessionLibraryScope(
        sessionId = session.sessionId,
        cookie = cookie,
        authUser = session.authUser.trim().takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) },
        pageId = session.pageId.trim().takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) },
    )
}

private fun SessionLibraryScope.syncIdentityKey(): String =
    listOf(sessionId, authUser.orEmpty(), pageId.orEmpty()).joinToString("|")

private fun SessionLibraryScope.syncStampKey(label: String): String {
    val account = syncIdentityKey().hashCode().toUInt().toString(16)
    val section = label.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
    return "${account}_$section"
}

private fun SessionLibraryScope.isSyncFresh(label: String): Boolean {
    val savedAt = ytmSyncPreferences.getLong(syncStampKey(label), 0L)
    val age = System.currentTimeMillis() - savedAt
    return savedAt > 0L && age in 0 until YTM_SYNC_FRESH_MS
}

private fun SessionLibraryScope.markSyncFresh(label: String) {
    ytmSyncPreferences.edit().putLong(syncStampKey(label), System.currentTimeMillis()).apply()
}

private fun SessionLibraryScope.ensureCurrent() {
    if (!isYouTubeSyncEnabled()) {
        throw CancellationException("YouTube Music sync was disabled")
    }
    val current = YouTubeSessionStore.getCurrentSession()
    if (current?.sessionId != sessionId || current.cookie != cookie ||
        current.authUser.trim() != authUser.orEmpty() ||
        current.pageId.trim() != pageId.orEmpty()) {
        throw kotlinx.coroutines.CancellationException("YouTube account changed during playlist sync")
    }
}

private fun launchDurableYtmSync(
    label: String,
    onComplete: ((Boolean) -> Unit)?,
    force: Boolean = false,
    cacheResult: Boolean = true,
    block: suspend () -> Boolean,
) {
    if (!isYouTubeSyncEnabled()) {
        onComplete?.let { callback ->
            ytmSyncScope.launch(Dispatchers.Main.immediate) { callback(false) }
        }
        return
    }
    val requestedScope = currentSessionLibraryScope()
    if (!force && cacheResult && requestedScope?.isSyncFresh(label) == true) {
        onComplete?.let { callback ->
            ytmSyncScope.launch(Dispatchers.Main.immediate) { callback(true) }
        }
        return
    }
    val generation = ytmSyncGeneration.get()
    val operationKey = "${requestedScope?.syncIdentityKey().orEmpty()}:$label"
    ytmSyncScope.launch {
        val operation = synchronized(ytmSyncOperationsLock) {
            ytmSyncOperations[operationKey]?.takeIf { it.isActive }
                ?: ytmSyncScope.async {
                    try {
                        if (generation != ytmSyncGeneration.get() || !isYouTubeSyncEnabled()) {
                            return@async false
                        }
                        YouTubeSessionStore.applyCurrentSession()
                            ?.let { YtmSessionApi.ensureScopedSession(it) }
                        val synced = if (generation == ytmSyncGeneration.get() && isYouTubeSyncEnabled()) block()
                        else false
                        if (synced && cacheResult) {
                            requestedScope?.ensureCurrent()
                            requestedScope?.markSyncFresh(label)
                        }
                        synced
                    } catch (error: kotlinx.coroutines.CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Timber.e(error, "Durable YTM sync failed label=%s", label)
                        false
                    }
                }.also { ytmSyncOperations[operationKey] = it }
        }

        val synced = try {
            operation.await()
        } finally {
            synchronized(ytmSyncOperationsLock) {
                if (ytmSyncOperations[operationKey] === operation) {
                    ytmSyncOperations.remove(operationKey)
                }
            }
        }

        onComplete?.let { callback ->
            withContext(Dispatchers.Main.immediate) { callback(synced) }
        }
    }
}

fun cancelPendingYtmSync() {
    ytmSyncGeneration.incrementAndGet()
    val operations = synchronized(ytmSyncOperationsLock) {
        ytmSyncOperations.values.toList().also { ytmSyncOperations.clear() }
    }
    operations.forEach { it.cancel(CancellationException("YouTube Music sync disabled")) }
    lastFullAccountSyncAtMs = 0L
    lastFullAccountSyncKey = ""
}

private suspend fun commitPlaylistSync(scope: SessionLibraryScope?, block: Database.() -> Unit) =
    withContext(Dispatchers.IO) {
        scope?.ensureCurrent()
        app.it.fast4x.rimusic.DatabaseInitializer.Instance.runInTransaction {
            scope?.ensureCurrent()
            Database.block()
            scope?.ensureCurrent()
        }
    }

// ─────────────────────────────────────────────────────────────────────────────
// Song normalisatio
// ─────────────────────────────────────────────────────────────────────────────

/**
 * All DB reads here happen inside [safeYtmCall] which runs on [Dispatchers.IO],
 * so there is no risk of a "DB on main thread" error.
 */
private suspend fun Innertube.SongItem.asNormalizedSong(): app.it.fast4x.rimusic.models.Song {
    val cleanedFallbackThumbnail = asSong.thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }
    val albumId = album?.endpoint?.browseId?.trim().orEmpty()

    val albumThumbnail = if (albumId.isBlank()) {
        null
    } else {
        // All three lines below are IO-bound; caller is already on Dispatchers.IO via safeYtmCall.
        val resolvedThumbnail = ytmAlbumThumbnailCache[albumId]
            ?: withContext(Dispatchers.IO) {
                Database.albumTable.findById(albumId).first()?.thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }
            }
            ?: safeYtmCall(label = "ytmAlbumThumbnail:$albumId", timeoutMs = 12_000L, maxRetries = 1) {
                YtMusic.getAlbum(albumId, withSongs = false)
            }?.album?.thumbnail?.url?.trim()?.takeIf { it.isNotBlank() }?.also { thumbnail ->
                withContext(Dispatchers.IO) {
                    Database.albumTable.upsert(
                        Album(id = albumId, title = album?.name, thumbnailUrl = thumbnail, isYoutubeAlbum = true)
                    )
                }
            }
        ytmAlbumThumbnailCache[albumId] = resolvedThumbnail
        resolvedThumbnail
    }

    return asSong.copy(
        id = key.trim(),
        title = cleanPrefix(asSong.title).trim(),
        artistsText = asSong.artistsText?.trim(),
        thumbnailUrl = albumThumbnail ?: cleanedFallbackThumbnail,
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Duplicate playlist cleanup
// ─────────────────────────────────────────────────────────────────────────────

private suspend fun cleanupDuplicateYtmPlaylists() = withContext(Dispatchers.IO) {
    Database.playlistTable
        .allAsPreview()
        .first()
        .filter { it.playlist.isYoutubePlaylist }
        .groupBy { preview ->
            preview.playlist.browseId?.takeIf { it.isNotBlank() }
                ?: normalizedPlaylistName(preview.playlist.name)
        }
        .values
        .forEach { duplicates ->
            duplicates
                .sortedWith(
                    compareByDescending<app.it.fast4x.rimusic.models.PlaylistPreview> { it.songCount > 0 }
                        .thenByDescending { it.playlist.browseId?.isNotBlank() == true }
                        .thenBy { it.playlist.id }
                )
                .drop(1)
                .forEach { duplicate ->
                    Database.songPlaylistMapTable.clear(duplicate.playlist.id)
                    Database.playlistTable.delete(duplicate.playlist)
                }
        }
}

// ─────────────────────────────────────────────────────────────────────────────
// Find existing playlist — must be on IO
// ─────────────────────────────────────────────────────────────────────────────

private suspend fun findExistingYtmPlaylist(browseId: String, title: String): Playlist? =
    withContext(Dispatchers.IO) {
        val allPlaylists = Database.playlistTable.allAsPreview().first().map { it.playlist }
        val candidates = playlistIdCandidates(browseId)
        allPlaylists.firstOrNull { it.isYoutubePlaylist && !it.browseId.isNullOrBlank() && candidates.contains(it.browseId.trim()) }

    }

// ─────────────────────────────────────────────────────────────────────────────
// Fetch remote playlist songs
// ─────────────────────────────────────────────────────────────────────────────

private suspend fun fetchRemotePlaylistSongs(
    sessionScope: SessionLibraryScope?,
    playlistId: String,
    browseId: String,
    timeoutMs: Long = 90_000L,
): List<PlaylistSyncSong>? = withContext(Dispatchers.IO) {
    val isLikedMusicPlaylist = playlistId.equals("LM", ignoreCase = true) || browseId.equals("LM", ignoreCase = true)

    val sessionSongs = sessionScope?.let { scope ->
        val directSongs = if (isLikedMusicPlaylist) {
            safeYtmCall(label = "sessionLikedSongs:LM", timeoutMs = timeoutMs) {
                YtmSessionApi.fetchLikedSongs(scope.cookie, scope.authUser, scope.pageId)
            }?.takeIf { it.isNotEmpty() }
        } else {
            safeYtmCall(label = "sessionPlaylistSongs:$playlistId", timeoutMs = timeoutMs) {
                YtmSessionApi.fetchPlaylistSongs(scope.cookie, playlistId.removePrefix("VL"), scope.authUser, scope.pageId)
            }
        }
        directSongs?.map { remoteSong ->
            PlaylistSyncSong(
                song = app.it.fast4x.rimusic.models.Song(
                    id = remoteSong.id.ifBlank { remoteSong.videoId },
                    title = cleanPrefix(remoteSong.title),
                    artistsText = remoteSong.artistsText.ifBlank { remoteSong.artist.ifBlank { null } },
                    durationText = remoteSong.durationText.ifBlank { remoteSong.duration.ifBlank { null } },
                    thumbnailUrl = remoteSong.thumbnailUrl.ifBlank { remoteSong.thumbnail.ifBlank { null } },
                    totalPlayTimeMs = 1L,
                ),
                setVideoId = remoteSong.setVideoId.ifBlank { null },
                artists = remoteSong.asArtists(),
                album = remoteSong.asAlbum()
            )
        }
    }

    if (sessionSongs != null) {
        return@withContext sessionSongs
            .filter { it.song.id.isNotBlank() && it.song.title.isNotBlank() }
            .distinctBy { it.song.id }
    }

    if (sessionScope != null && !isLikedMusicPlaylist) {
        Timber.w(
            "Skipping unscoped playlist fallback for scoped session authUser=%s pageId=%s playlistId=%s browseId=%s",
            sessionScope.authUser,
            sessionScope.pageId,
            playlistId,
            browseId
        )
        return@withContext null
    }

    // Fallback: use YtMusic API
    safeYtmCall(label = "ytmPlaylistSongs:$browseId", timeoutMs = timeoutMs) {
        YtMusic.getPlaylist(playlistId = browseId).completed()
    }?.songs
        ?.map { PlaylistSyncSong(song = it.asNormalizedSong()) }
        ?.filter { it.song.id.isNotBlank() && it.song.title.isNotBlank() }
        ?.distinctBy { it.song.id }
        ?.takeIf { it.isNotEmpty() }
        ?: playlistIdCandidates(browseId).firstNotNullOfOrNull { candidateBrowseId ->
            safeYtmCall(label = "ytmPlaylistSongsCandidate:$candidateBrowseId", timeoutMs = timeoutMs, maxRetries = 1) {
                YtMusic.getPlaylist(playlistId = candidateBrowseId).completed()
            }?.songs
                ?.map { PlaylistSyncSong(song = it.asNormalizedSong()) }
                ?.filter { it.song.id.isNotBlank() && it.song.title.isNotBlank() }
                ?.distinctBy { it.song.id }
                ?.takeIf { it.isNotEmpty() }
        }
        .orEmpty()
}

// ─────────────────────────────────────────────────────────────────────────────
// Session playlist sync
// ─────────────────────────────────────────────────────────────────────────────

private suspend fun syncSessionPlaylists(scope: SessionLibraryScope): Boolean =
    withContext(Dispatchers.IO) {
        withTimeoutOrNull(600_000L) {
            val remotePlaylists = safeYtmCall("sessionPlaylists", timeoutMs = 60_000L) {
                YtmSessionApi.fetchPlaylists(scope.cookie, scope.authUser, scope.pageId)
            }?.distinctBy { playlistIdentityKey(it.playlistId, it.title) } ?: return@withTimeoutOrNull false

            if (remotePlaylists.isEmpty()) return@withTimeoutOrNull false

            scope.ensureCurrent()
            var allSucceeded = true
            remotePlaylists.forEachIndexed { index, remotePlaylist ->
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                scope.ensureCurrent()
                if (remotePlaylist.playlistId.isBlank() || remotePlaylist.title.isBlank()) return@forEachIndexed

                val remoteBrowseId = remotePlaylist.playlistId.trim()
                val localPlaylist = findExistingYtmPlaylist(browseId = remoteBrowseId, title = remotePlaylist.title)
                scope.ensureCurrent()

                val playlist = (localPlaylist ?: Playlist(
                    name = remotePlaylist.title, browseId = remoteBrowseId, isYoutubePlaylist = true
                )).copy(name = remotePlaylist.title, browseId = remoteBrowseId, isYoutubePlaylist = true)

                // A matching count does not mean a matching playlist: tracks can be replaced or
                // reordered without changing the count. Always refresh the actual remote entries.
                if (index > 0) delay(650L)
                val remoteSongs = fetchRemotePlaylistSongs(
                    sessionScope = scope,
                    playlistId = remotePlaylist.playlistId,
                    browseId = remoteBrowseId,
                )

                if (remoteSongs == null) {
                    allSucceeded = false
                    Timber.w(
                        "Skipping YTM playlist update title=%s browseId=%s because no songs were returned",
                        remotePlaylist.title,
                        remoteBrowseId
                    )
                    return@forEachIndexed
                }

                val reportedSongCount = parseRemoteSongCount(
                    remotePlaylist.songCount,
                    remotePlaylist.subtitle,
                )
                val existingSongCount = localPlaylist?.let { existing ->
                    Database.songPlaylistMapTable.allSongsOf(existing.id).first().size
                } ?: 0
                if (remoteSongs.isEmpty() && (reportedSongCount > 0 || existingSongCount > 0)) {
                    allSucceeded = false
                    Timber.w(
                        "Preserving YTM playlist title=%s browseId=%s: remote=%d local=%d but fetch returned empty",
                        remotePlaylist.title,
                        remoteBrowseId,
                        reportedSongCount,
                        existingSongCount,
                    )
                    return@forEachIndexed
                }

                commitPlaylistSync(scope) {
                    val playlistId = if (playlist.id > 0) { playlistTable.update(playlist); playlist.id } else playlistTable.insert(playlist)
                    run {
                        remoteSongs.forEach { remoteSong ->
                            songTable.insertIgnore(remoteSong.song)
                            remoteSong.artists.forEach { artist ->
                                artistTable.upsert(artist)
                                songArtistMapTable.insertIgnore(
                                    app.it.fast4x.rimusic.models.SongArtistMap(remoteSong.song.id, artist.id)
                                )
                            }
                            remoteSong.album?.let { album ->
                                albumTable.insertIgnore(album)
                                songAlbumMapTable.map(remoteSong.song.id, album.id)
                            }
                        }
                        songPlaylistMapTable.clear(playlistId)
                        val mappings = remoteSongs.mapIndexed { i, remoteSong ->
                            app.it.fast4x.rimusic.models.SongPlaylistMap(
                                songId = remoteSong.song.id,
                                playlistId = playlistId,
                                position = i,
                                setVideoId = remoteSong.setVideoId
                            )
                        }
                        songPlaylistMapTable.upsert(mappings)
                        check(songPlaylistMapTable.countSongsOf(playlistId) == mappings.size) {
                            "YTM playlist mapping failed for ${remotePlaylist.playlistId}"
                        }
                    }
                }
            }

            // Another signed-in account may own playlists missing from this library.
            // Without an ownership column, absence is not evidence of remote deletion.
            scope.ensureCurrent()
            allSucceeded
        } ?: false
    }

// ─────────────────────────────────────────────────────────────────────────────
// Public API
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Sync a single private YTM playlist. All DB access is on [Dispatchers.IO].
 */
@OptIn(UnstableApi::class)
suspend fun ytmPrivatePlaylistSync(playlist: Playlist, playlistId: Long): Boolean =
    withContext(Dispatchers.IO) {
        if (!isYouTubeSyncEnabled()) return@withContext false
        if (!playlist.isYoutubePlaylist || playlist.browseId.isNullOrBlank()) return@withContext false
        runCatching {
            val browseId = playlist.browseId ?: return@withContext false
            val scope = currentSessionLibraryScope() ?: return@withContext false
            val normalizedSongs = fetchRemotePlaylistSongs(
                sessionScope = scope,
                playlistId = browseId,
                browseId = browseId,
                timeoutMs = 90_000L,
            )
            if (normalizedSongs == null) return@withContext false
            if (normalizedSongs.isEmpty() &&
                Database.songPlaylistMapTable.allSongsOf(playlistId).first().isNotEmpty()
            ) {
                Timber.w(
                    "Preserving local YTM playlist id=%s browseId=%s after an unconfirmed empty response",
                    playlistId,
                    browseId,
                )
                return@withContext false
            }

            commitPlaylistSync(scope) {
                val currentPlaylist = playlist.copy(id = playlistId)
                playlistTable.insertIgnore(currentPlaylist)
                playlistTable.update(currentPlaylist)
                normalizedSongs.forEach { remoteSong ->
                    songTable.insertIgnore(remoteSong.song)
                    remoteSong.artists.forEach { artist ->
                        artistTable.upsert(artist)
                        songArtistMapTable.insertIgnore(
                            app.it.fast4x.rimusic.models.SongArtistMap(remoteSong.song.id, artist.id)
                        )
                    }
                    remoteSong.album?.let { album ->
                        albumTable.insertIgnore(album)
                        songAlbumMapTable.map(remoteSong.song.id, album.id)
                    }
                }
                songPlaylistMapTable.clear(currentPlaylist.id)
                val mappings = normalizedSongs.mapIndexed { index, remoteSong ->
                    app.it.fast4x.rimusic.models.SongPlaylistMap(
                        songId = remoteSong.song.id,
                        playlistId = currentPlaylist.id,
                        position = index,
                        setVideoId = remoteSong.setVideoId,
                    )
                }
                songPlaylistMapTable.upsert(mappings)
                check(songPlaylistMapTable.countSongsOf(currentPlaylist.id) == mappings.size) {
                    "YTM playlist mapping failed for $browseId"
                }
            }
            true
        }.onFailure {
            if (it is kotlinx.coroutines.CancellationException) throw it
            Timber.e(it, "ytmPrivatePlaylistSync failed playlistId=%s browseId=%s", playlistId, playlist.browseId)
        }.getOrDefault(false)
    }

/**
 * Import subscribed YTM artists. Guaranteed to run on [Dispatchers.IO].
 */
suspend fun importYTMSubscribedChannels(): Boolean = withContext(Dispatchers.IO) {
    if (!isYouTubeSyncEnabled()) return@withContext false

    val sessionScope = currentSessionLibraryScope() ?: return@withContext false
    val sessionArtists = sessionScope.let { scope ->
        safeYtmCall("sessionArtists") {
            YtmSessionApi.fetchArtists(scope.cookie, scope.authUser, scope.pageId)
        }
    }

    runCatching {
        val ytmArtists = sessionArtists.orEmpty()
            .filter { it.browseId.isNotBlank() && it.name.isNotBlank() }

        if (sessionArtists == null) return@withContext false
        if (ytmArtists.isEmpty()) return@withContext true

        ytmArtists.forEach { remoteArtist ->
            val localArtist = Database.artistTable.findById(remoteArtist.browseId).first()
            if (localArtist == null) {
                Database.artistTable.upsert(
                    Artist(
                        id = remoteArtist.browseId,
                        name = remoteArtist.name,
                        thumbnailUrl = remoteArtist.thumbnail,
                        bookmarkedAt = System.currentTimeMillis(),
                        isYoutubeArtist = true
                    )
                )
            } else {
                Database.artistTable.update(
                    localArtist.copy(
                        name = remoteArtist.name,
                        thumbnailUrl = remoteArtist.thumbnail,
                        bookmarkedAt = localArtist.bookmarkedAt ?: System.currentTimeMillis(),
                        isYoutubeArtist = true
                    )
                )
            }
        }
        Database.artistTable.allFollowing().first()
            .filter { it.isYoutubeArtist && it.id !in ytmArtists.map { a -> a.browseId } }
            .map { it.copy(isYoutubeArtist = false, bookmarkedAt = null) }
            .forEach(Database.artistTable::update)
    }.onFailure {
        if (it is kotlinx.coroutines.CancellationException) throw it
        Timber.e(it, "importYTMSubscribedChannels failed")
        return@withContext false
    }
    true
}

/**
 * Import liked YTM albums. Guaranteed to run on [Dispatchers.IO].
 */
suspend fun importYTMLikedAlbums(): Boolean = withContext(Dispatchers.IO) {
    if (!isYouTubeSyncEnabled()) return@withContext false

    val sessionScope = currentSessionLibraryScope() ?: return@withContext false
    val sessionAlbums = sessionScope.let { scope ->
        safeYtmCall("sessionAlbums") { YtmSessionApi.fetchAlbums(scope.cookie, scope.authUser, scope.pageId) }
    }

    runCatching {
        val ytmAlbums = sessionAlbums.orEmpty()
            .filter { it.browseId.isNotBlank() && it.title.isNotBlank() }

        if (sessionAlbums == null) return@withContext false
        if (ytmAlbums.isEmpty()) return@withContext true

        ytmAlbums.forEach { remoteAlbum ->
            val localAlbum = Database.albumTable.findById(remoteAlbum.browseId).first()
            val album = (localAlbum ?: Album(
                id = remoteAlbum.browseId,
                title = remoteAlbum.title,
                authorsText = remoteAlbum.artist,
                thumbnailUrl = remoteAlbum.thumbnail,
                year = remoteAlbum.year,
                bookmarkedAt = System.currentTimeMillis(),
                isYoutubeAlbum = true,
            )).copy(
                title = remoteAlbum.title,
                authorsText = remoteAlbum.artist,
                thumbnailUrl = remoteAlbum.thumbnail,
                year = remoteAlbum.year,
                bookmarkedAt = localAlbum?.bookmarkedAt ?: System.currentTimeMillis(),
                isYoutubeAlbum = true,
            )
            if (localAlbum == null) Database.albumTable.upsert(album) else Database.albumTable.updateReplace(album)
        }
        Database.albumTable.all().first()
            .filter { it.isYoutubeAlbum && it.id !in ytmAlbums.map { a -> a.browseId } }
            .map { it.copy(isYoutubeAlbum = false, bookmarkedAt = null) }
            .also(Database.albumTable::updateReplace)
    }.onFailure {
        if (it is kotlinx.coroutines.CancellationException) throw it
        Timber.e(it, "importYTMLikedAlbums failed")
        return@withContext false
    }
    true
}

/**
 * Import liked YTM playlists. Guaranteed to run on [Dispatchers.IO].
 */
suspend fun importYTMLikedPlaylists(): Boolean = refreshYtmPlaylists(manual = false)

suspend fun refreshYtmPlaylists(manual: Boolean = true): Boolean = withContext(Dispatchers.IO) {
    if (!isYouTubeSyncEnabled()) return@withContext false
    val sessionScope = currentSessionLibraryScope() ?: return@withContext false
    syncSessionPlaylists(sessionScope)
}

/**
 * Import liked YTM songs. Guaranteed to run on [Dispatchers.IO].
 */
suspend fun importYTMLikedSongs(): Boolean = withContext(Dispatchers.IO) {
    if (!isYouTubeSyncEnabled()) return@withContext false

    val sessionScope = currentSessionLibraryScope() ?: return@withContext false
    val sessionSongs = safeYtmCall("sessionLikedSongs") {
        YtmSessionApi.fetchLikedSongs(sessionScope.cookie, sessionScope.authUser, sessionScope.pageId)
    }
    val fallbackSongs = if (sessionSongs.isNullOrEmpty() && !sessionScope.requiresScopedSessionResults) {
        fetchRemotePlaylistSongs(sessionScope = sessionScope, playlistId = "LM", browseId = "LM").orEmpty()
    } else emptyList()

    if (sessionSongs.isNullOrEmpty() && fallbackSongs.isEmpty()) return@withContext false

    runCatching {
        if (!sessionSongs.isNullOrEmpty()) {
            sessionSongs.forEach { remoteSong ->
                if (remoteSong.videoId.isBlank() || remoteSong.title.isBlank()) return@forEach
                val localSong = Database.songTable.findById(remoteSong.videoId).first()
                val normalizedSong = (localSong ?: app.it.fast4x.rimusic.models.Song(
                    id = remoteSong.videoId, title = cleanPrefix(remoteSong.title),
                    artistsText = remoteSong.artistsText.ifBlank { remoteSong.artist.ifBlank { null } },
                    durationText = remoteSong.durationText.ifBlank { remoteSong.duration.ifBlank { null } },
                    thumbnailUrl = remoteSong.thumbnailUrl.ifBlank { remoteSong.thumbnail.ifBlank { null } },
                )).copy(
                    title = cleanPrefix(remoteSong.title),
                    artistsText = remoteSong.artistsText.ifBlank { remoteSong.artist.ifBlank { localSong?.artistsText } },
                    durationText = remoteSong.durationText.ifBlank { remoteSong.duration.ifBlank { localSong?.durationText } },
                    thumbnailUrl = remoteSong.thumbnailUrl.ifBlank { remoteSong.thumbnail.ifBlank { localSong?.thumbnailUrl } },
                    likedAt = localSong?.likedAt?.takeIf { it > 0 } ?: System.currentTimeMillis(),
                )
                Database.songTable.upsert(normalizedSong)
                remoteSong.asArtists().forEach { artist ->
                    Database.artistTable.upsert(artist)
                    Database.songArtistMapTable.insertIgnore(
                        app.it.fast4x.rimusic.models.SongArtistMap(normalizedSong.id, artist.id)
                    )
                }
                remoteSong.asAlbum()?.let { album ->
                    Database.albumTable.insertIgnore(album)
                    Database.songAlbumMapTable.map(normalizedSong.id, album.id)
                }
            }
        } else {
            fallbackSongs.forEach { remoteSong ->
                val song = remoteSong.song
                val localSong = Database.songTable.findById(song.id).first()
                Database.songTable.upsert(
                    (localSong ?: song).copy(
                        title = cleanPrefix((localSong ?: song).title),
                        likedAt = localSong?.likedAt?.takeIf { it > 0 } ?: System.currentTimeMillis(),
                    )
                )
            }
        }
    }.onFailure {
        if (it is kotlinx.coroutines.CancellationException) throw it
        Timber.e(it, "importYTMLikedSongs failed")
        return@withContext false
    }
    true
}

/**
 * Full account sync. Guaranteed to run on [Dispatchers.IO].
 * Rate-limited to once per minute.
 */
suspend fun syncSelectedYtmAccountData(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
    if (!isYouTubeSyncEnabled()) return@withContext false
    if (appRunningInBackground) return@withContext false
    val sessionScope = currentSessionLibraryScope() ?: return@withContext false
    ytmAccountSyncMutex.withLock {
        if (appRunningInBackground) return@withLock false

        val now = System.currentTimeMillis()
        val syncKey = sessionScope.syncIdentityKey()
        if (!force && syncKey == lastFullAccountSyncKey && now - lastFullAccountSyncAtMs < 60_000L) {
            return@withLock true
        }

        val syncSteps = listOf(
            "liked songs" to ::importYTMLikedSongs,
            "artists" to ::importYTMSubscribedChannels,
            "albums" to ::importYTMLikedAlbums,
            "playlists" to ::importYTMLikedPlaylists,
        )

        var syncedAny = false
        syncSteps.forEach { (label, syncStep) ->
            if (appRunningInBackground) return@withLock syncedAny
            if (!force && sessionScope.isSyncFresh(label)) {
                syncedAny = true
                return@forEach
            }
            runCatching { syncStep() }
                .onSuccess { synced ->
                    if (synced) {
                        sessionScope.ensureCurrent()
                        sessionScope.markSyncFresh(label)
                        syncedAny = true
                    }
                }
                .onFailure {
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    Timber.e(it, "syncSelectedYtmAccountData failed while syncing %s", label)
                }
        }

        if (syncedAny) {
            lastFullAccountSyncAtMs = now
            lastFullAccountSyncKey = syncKey
        }
        syncedAny
    }
}

fun requestYtmAccountSync(
    force: Boolean = false,
    onComplete: ((Boolean) -> Unit)? = null,
) = launchDurableYtmSync("account", onComplete, force = force, cacheResult = false) {
    syncSelectedYtmAccountData(force = force)
}

fun requestYtmPlaylistLibrarySync(
    force: Boolean = false,
    onComplete: ((Boolean) -> Unit)? = null,
) = launchDurableYtmSync("playlists", onComplete, force = force) {
    refreshYtmPlaylists(manual = true)
}

fun requestYtmPrivatePlaylistSync(
    playlist: Playlist,
    playlistId: Long,
    onComplete: ((Boolean) -> Unit)? = null,
) = launchDurableYtmSync("playlist:${playlist.browseId}", onComplete, cacheResult = false) {
    ytmPrivatePlaylistSync(playlist, playlistId)
}

fun requestYtmLikedSongsSync(
    force: Boolean = false,
    onComplete: ((Boolean) -> Unit)? = null,
) = launchDurableYtmSync("liked songs", onComplete, force = force, block = ::importYTMLikedSongs)

fun requestYtmArtistsSync(
    force: Boolean = false,
    onComplete: ((Boolean) -> Unit)? = null,
) = launchDurableYtmSync("artists", onComplete, force = force, block = ::importYTMSubscribedChannels)

fun requestYtmAlbumsSync(
    force: Boolean = false,
    onComplete: ((Boolean) -> Unit)? = null,
) = launchDurableYtmSync("albums", onComplete, force = force, block = ::importYTMLikedAlbums)

/**
 * Remove a song from a YTM playlist. Guaranteed to run on [Dispatchers.IO].
 */
suspend fun removeYTSongFromPlaylist(songId: String, playlistBrowseId: String, playlistId: Long): Boolean =
    withContext(Dispatchers.IO) {
        if (!isYouTubeSyncEnabled()) return@withContext false
        val setVideoId = Database.songPlaylistMapTable.findById(songId, playlistId).first()?.setVideoId
            ?: return@withContext false
        YtMusic.removeFromPlaylist(playlistBrowseId, songId, setVideoId)
        true
    }

// ─────────────────────────────────────────────────────────────────────────────
// Toolbar button composable
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun autoSyncToolbutton(
    messageId: Int,
    onSyncNow: (() -> Unit)? = null
): MenuIcon {

    val context = LocalContext.current  // ✅ get it here

    return object : MenuIcon, DynamicColor, Descriptive {
        override var isFirstColor: Boolean by rememberPreference(autosyncKey, false)
        override val iconId: Int = R.drawable.sync
        override val messageId: Int = messageId
        override val menuIconTitle: String
            @Composable get() = stringResource(messageId)

        override fun onShortClick() {
            if (onSyncNow != null) onSyncNow() else isFirstColor = !isFirstColor
        }

        override fun onLongClick() {
            isFirstColor = !isFirstColor

            Toast.makeText(
                context,
                context.getString(messageId),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
