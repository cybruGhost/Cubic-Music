package app.it.fast4x.rimusic.utils


import app.cubic.android.core.network.isNetworkAvailable
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.Cache
import androidx.media3.exoplayer.offline.Download
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.LocalDownloadHelper
import app.it.fast4x.rimusic.LocalPlayerServiceBinder
import app.it.fast4x.rimusic.enums.DownloadedStateMedia
import app.it.fast4x.rimusic.service.MyDownloadHelper
import app.it.fast4x.rimusic.service.modern.LOCAL_KEY_PREFIX
import app.it.fast4x.rimusic.service.modern.PlayerServiceModern
import app.it.fast4x.rimusic.service.modern.isLocal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.map
import androidx.compose.ui.unit.dp

const val DOWNLOAD_INDICATOR_SIZE_NORMAL = 18
const val DOWNLOAD_INDICATOR_SIZE_SWIPE = 20
const val DOWNLOAD_INDICATOR_STROKE_WIDTH = 2

private fun Cache?.safeCacheSpaceForDownloadState(): Long =
    this?.let { cache -> runCatching { cache.cacheSpace }.getOrDefault(0L) } ?: 0L

private fun Cache?.safeCachedBytes(key: String): Long =
    this?.let { cache ->
        runCatching {
            cache.getCachedSpans(key).sumOf { span -> span.length.coerceAtLeast(0L) }
        }.getOrDefault(0L)
    } ?: 0L

private fun Cache?.safeIsCached(key: String, length: Long): Boolean =
    this?.let { cache -> runCatching { cache.isCached(key, 0, length) }.getOrDefault(false) } ?: false

private fun normalizedDownloadId(mediaId: String): String =
    mediaId
        .substringAfterLast("/")
        .substringAfter("watch?v=")
        .substringBefore("&")
        .ifBlank { mediaId }

@UnstableApi
@Composable
fun InitDownloader() {
    val context = LocalContext.current
    MyDownloadHelper.getDownloadManager(context)
    MyDownloadHelper.getDownloads()
}


@UnstableApi
@Composable
fun downloadedStateMedia(mediaId: String): DownloadedStateMedia {
    val binder = LocalPlayerServiceBinder.current
    val songId = remember(mediaId) { normalizedDownloadId(mediaId) }

    val streamCacheSpace = binder?.cache.safeCacheSpaceForDownloadState()
    val downloadCacheSpace = binder?.downloadCache.safeCacheSpaceForDownloadState()
    // Song rows are composed on the UI thread. Cache-span walks and the download
    // index lookup must not block a long search or playlist from opening.
    val cachedBytes by produceState(0L, songId, binder, streamCacheSpace) {
        value = withContext(Dispatchers.IO) { binder?.cache.safeCachedBytes(songId) }
    }

    val isDownloaded by remember(songId) {
        MyDownloadHelper.getDownload(songId).map {
            MyDownloadHelper.isSongDownloaded(songId)
        }
    }.collectAsState(initial = false, context = Dispatchers.IO)
    val isDownloadCached by produceState(false, songId, binder, downloadCacheSpace) {
        value = withContext(Dispatchers.IO) { MyDownloadHelper.isDownloadCached(songId) }
    }
    val isCached by remember(songId, cachedBytes) {
        Database.formatTable.findBySongId( songId ).map {
            cachedBytes > 0L || (
                it?.contentLength != null &&
                    it.contentLength > 0L &&
                    cachedBytes >= it.contentLength
                )
        }
    }.collectAsState( false, Dispatchers.IO )

    return when {
        isDownloaded && (isCached || isDownloadCached) -> DownloadedStateMedia.CACHED_AND_DOWNLOADED
        isDownloaded -> DownloadedStateMedia.DOWNLOADED
        isCached || isDownloadCached -> DownloadedStateMedia.CACHED
        else -> DownloadedStateMedia.NOT_CACHED_OR_DOWNLOADED
    }
}

@UnstableApi
@Composable
fun getDownloadStateMedia(
    binder: PlayerServiceModern.Binder,
    songId: String
): DownloadedStateMedia {
    val normalizedSongId = normalizedDownloadId(songId)
    if( normalizedSongId.startsWith( LOCAL_KEY_PREFIX, true ) )
        return DownloadedStateMedia.DOWNLOADED

    val isDownloaded by remember(normalizedSongId) {
        MyDownloadHelper.getDownload(normalizedSongId)
            .map { MyDownloadHelper.isSongDownloaded(normalizedSongId) }
    }.collectAsState(initial = false, context = Dispatchers.IO)
    val isDownloadCached = remember(normalizedSongId, binder.downloadCache.safeCacheSpaceForDownloadState()) {
        MyDownloadHelper.isDownloadCached(normalizedSongId)
    }
    val cachedBytes = remember(normalizedSongId, binder.cache.safeCacheSpaceForDownloadState()) {
        binder.cache.safeCachedBytes(normalizedSongId)
    }
    val isCached by remember(normalizedSongId, cachedBytes) {
        Database.formatTable
            .findBySongId( normalizedSongId )
            .map {
                cachedBytes > 0L || (
                    it?.contentLength != null &&
                        it.contentLength > 0L &&
                        binder.cache.safeIsCached( it.songId, it.contentLength )
                    )
            }
    }.collectAsState( false, Dispatchers.IO )

    return when {
        isDownloaded && (isCached || isDownloadCached) -> DownloadedStateMedia.CACHED_AND_DOWNLOADED
        isDownloaded -> DownloadedStateMedia.DOWNLOADED
        isCached || isDownloadCached -> DownloadedStateMedia.CACHED
        // !isDownloaded && !isCached
        else                      -> DownloadedStateMedia.NOT_CACHED_OR_DOWNLOADED
    }
}

@UnstableApi
fun manageDownload(
    context: android.content.Context,
    mediaItem: MediaItem,
    downloadState: Boolean = false
) {

    if (mediaItem.isLocal) return

    if (downloadState) {
        MyDownloadHelper.removeDownload(context = context, mediaItem = mediaItem)
    }
    else {
        if (context.isNetworkAvailable) {
            MyDownloadHelper.addDownload(context = context, mediaItem = mediaItem)
        }
    }

}


@UnstableApi
@Composable
fun getDownloadState(mediaId: String): Int {
    val downloader = LocalDownloadHelper.current
    val songId = remember(mediaId) { normalizedDownloadId(mediaId) }

    val downloadFlow = remember(songId) { downloader.getDownload(songId) }
    return downloadFlow.collectAsState(initial = null as Download?).value?.state
        ?: Download.STATE_STOPPED
}

@UnstableApi
@Composable
fun getDownloadProgress(mediaId: String): Float {
    val downloader = LocalDownloadHelper.current
    val songId = remember(mediaId) { normalizedDownloadId(mediaId) }
    return downloader.progresses.collectAsState().value[songId] ?: 0f
}

@OptIn(UnstableApi::class)
@Composable
fun isDownloadedSong(mediaId: String): Boolean {
    return when (downloadedStateMedia(mediaId)) {
        DownloadedStateMedia.CACHED_AND_DOWNLOADED,
        DownloadedStateMedia.DOWNLOADED -> true
        else -> false
    }
}
