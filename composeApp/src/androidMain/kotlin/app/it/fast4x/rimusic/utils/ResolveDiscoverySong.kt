package app.it.fast4x.rimusic.utils

import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.service.modern.isLocal
import app.kreate.android.service.findReplacementVideoId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/** Resolve imported rows without a usable YouTube id before playback or downloads. */
internal suspend fun Song.resolveDiscoverySong(searchVideos: Boolean = false): Song? = withContext(Dispatchers.IO) {
    if (asMediaItem.isLocal) return@withContext this@resolveDiscoverySong
    asMediaItem.playbackVideoIdOrNull()?.let { return@withContext copy(id = it) }
    // CSV imports can contain either Cubic's `search:` placeholder or a stale ID
    // from another service. Both still carry enough title/artist metadata to find
    // a safe YouTube Music match, so do not reject them before trying the lookup.
    Timber.i("Resolving imported song source id=%s title=%s", id, title)
    try {
        withTimeoutOrNull(15_000L) {
            val resolvedId = findReplacementVideoId(
                videoId = id,
                titleHint = title,
                artistHint = artistsText,
                durationHint = durationText,
                searchVideos = searchVideos,
            ) ?: run {
                Timber.w("No exact discovery match for %s", id)
                return@withTimeoutOrNull null
            }
            copy(id = resolvedId)
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Timber.w("Could not match discovery song: %s", error.javaClass.simpleName)
        null
    }
}
