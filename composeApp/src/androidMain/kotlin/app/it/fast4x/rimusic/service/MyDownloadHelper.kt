package app.it.fast4x.rimusic.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Requirements
import app.kreate.android.R
import app.kreate.android.service.createDataSourceFactory
import app.kreate.android.service.findDownloadReplacementVideoId
import app.kreate.android.service.invalidateDownloadStream
import app.kreate.android.service.rejectDownloadStream
import app.kreate.android.service.resetDownloadStreamRecovery
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.enums.AudioQualityFormat
import app.it.fast4x.rimusic.enums.ExoPlayerCacheLocation
import app.it.fast4x.rimusic.enums.ExoPlayerDiskDownloadCacheMaxSize
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.service.modern.isLocal
import app.it.fast4x.rimusic.utils.asMediaItem
import app.it.fast4x.rimusic.utils.asSong
import app.it.fast4x.rimusic.utils.resolveDiscoverySong
import app.it.fast4x.rimusic.utils.audioQualityFormatKey
import app.it.fast4x.rimusic.utils.autoDownloadSongKey
import app.it.fast4x.rimusic.utils.autoDownloadSongWhenAlbumBookmarkedKey
import app.it.fast4x.rimusic.utils.autoDownloadSongWhenLikedKey
import app.it.fast4x.rimusic.utils.download
import app.it.fast4x.rimusic.utils.downloadSyncedLyrics
import app.it.fast4x.rimusic.utils.exoPlayerCacheLocationKey
import app.it.fast4x.rimusic.utils.exoPlayerDiskDownloadCacheMaxSizeKey
import app.it.fast4x.rimusic.utils.getEnum
import app.it.fast4x.rimusic.utils.isNetworkConnected
import app.it.fast4x.rimusic.utils.isConnectionMetered
import app.it.fast4x.rimusic.utils.MobileDataPolicy
import app.it.fast4x.rimusic.utils.playbackVideoIdOrNull
import app.it.fast4x.rimusic.utils.preferences
import app.it.fast4x.rimusic.utils.removeDownload
import app.it.fast4x.rimusic.utils.sanitizePlaybackUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import app.kreate.android.me.knighthat.coil.ImageCacheFactory
import app.kreate.android.me.knighthat.utils.Toaster
import timber.log.Timber
import app.cubic.android.core.coil.thumbnail
import java.io.File
import androidx.core.net.toUri
import java.util.concurrent.Executors
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.createTempDirectory
import app.it.fast4x.rimusic.utils.ExternalUris

@UnstableApi
object MyDownloadHelper {
    private val executor = Executors.newCachedThreadPool()
    private val coroutineScope = CoroutineScope(
        executor.asCoroutineDispatcher() +
                SupervisorJob() +
                CoroutineName("MyDownloadService-Executor-Scope")
    )

    const val DOWNLOAD_NOTIFICATION_CHANNEL_ID = "download_channel"
    const val CACHE_DIRNAME = "exo_downloads"
    const val ROOT_DOWNLOAD_DIR = "RiMusic/Downloads"
    const val CUSTOM_DOWNLOAD_URI_KEY = "custom_download_uri"
    const val CUSTOM_DOWNLOAD_PATH_KEY = "custom_download_path"

    private lateinit var databaseProvider: DatabaseProvider
    lateinit var downloadCache: Cache

    private lateinit var downloadNotificationHelper: DownloadNotificationHelper
    private lateinit var downloadManager: DownloadManager
    lateinit var audioQualityFormat: AudioQualityFormat

    var downloads = MutableStateFlow<Map<String, Download>>(emptyMap())
    private val mutableProgresses = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progresses = mutableProgresses.asStateFlow()
    private val mutableBulkDownloadIds = MutableStateFlow<Set<String>>(emptySet())
    val bulkDownloadIds = mutableBulkDownloadIds.asStateFlow()
    private var progressLoopStarted = false
    private val mirrorJobs = mutableSetOf<String>()
    private val downloadRecoveryInFlight = ConcurrentHashMap.newKeySet<String>()
    private val attemptedDownloadSources = ConcurrentHashMap<String, MutableSet<String>>()
    private val refreshedDownloadSources = ConcurrentHashMap<String, Int>()
    private val exhaustedDownloadRecovery = ConcurrentHashMap.newKeySet<String>()
    private val resolvingDownloadIds = ConcurrentHashMap.newKeySet<String>()
    private var artworkBackfillCacheScheduled = false
    private var artworkBackfillNetworkScheduled = false
    private var artworkBackfillJob: Job? = null

    private fun resetDownloadRecovery(downloadId: String) {
        attemptedDownloadSources.remove(downloadId)?.forEach(::resetDownloadStreamRecovery)
        refreshedDownloadSources.keys.removeAll { it.startsWith("$downloadId:") }
        exhaustedDownloadRecovery.remove(downloadId)
        resetDownloadStreamRecovery(downloadId)
    }
    private const val MIN_VALID_DOWNLOAD_BYTES = 64L * 1024L
    private const val MAX_DOWNLOAD_SOURCE_RECOVERY_ATTEMPTS = 2
    fun getDownload(songId: String): Flow<Download?> {
        refreshIndexedDownload(songId)
        return downloads.map { it[songId] }
    }

    fun startBulkDownloadSession(songIds: Collection<String>) {
        mutableBulkDownloadIds.value = songIds
            .map(String::trim)
            .filter(String::isNotBlank)
            .toSet()
    }

    fun clearBulkDownloadSession() {
        mutableBulkDownloadIds.value = emptySet()
    }

    @SuppressLint("LongLogTag")
    @Synchronized
    fun getDownloads() {
        val result = mutableMapOf<String, Download>()
        val cursor = downloadManager.downloadIndex.getDownloads()
        while (cursor.moveToNext()) {
            result[cursor.download.request.id] = cursor.download
        }
        cursor.close()
        downloads.value = result
        scheduleDownloadedArtworkBackfill(result.values, allowNetwork = false)
    }

    /** Backfill existing artwork only when the user opens Downloads on unmetered data. */
    @Synchronized
    fun refreshDownloadedArtwork(context: Context) {
        if (isNetworkConnected(context) && !context.isConnectionMetered()) {
            scheduleDownloadedArtworkBackfill(downloads.value.values, allowNetwork = true)
        }
    }

    private fun scheduleDownloadedArtworkBackfill(
        indexedDownloads: Collection<Download>,
        allowNetwork: Boolean,
    ) {
        if (allowNetwork) {
            if (artworkBackfillNetworkScheduled) return
            artworkBackfillNetworkScheduled = true
        } else {
            if (artworkBackfillCacheScheduled) return
            artworkBackfillCacheScheduled = true
        }
        val completed = indexedDownloads
            .filter { it.state == Download.STATE_COMPLETED }
            .map { it.request.id to it.request.data }
        val previousJob = artworkBackfillJob
        artworkBackfillJob = coroutineScope.launch(Dispatchers.IO) {
            previousJob?.join()
            completed.forEach { (songId, metadata) ->
                pinDownloadArtwork(songId, metadata, allowNetwork)
            }
        }
    }

    private suspend fun pinDownloadArtwork(songId: String, metadata: ByteArray, allowNetwork: Boolean) {
        try {
            val artwork = DownloadedMediaMetadata.decode(songId, metadata).thumbnailUrl
                ?: Database.songTable.findById(songId).first()?.thumbnailUrl
            ImageCacheFactory.pinDownloadedArtwork(artwork, allowNetwork)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.w(error, "Could not retain downloaded artwork for %s", songId)
        }
    }

    @Synchronized
    fun getDownloadNotificationHelper(context: Context?): DownloadNotificationHelper {
        if (!MyDownloadHelper::downloadNotificationHelper.isInitialized) {
            downloadNotificationHelper =
                DownloadNotificationHelper(context!!, DOWNLOAD_NOTIFICATION_CHANNEL_ID)
        }
        return downloadNotificationHelper
    }

    @Synchronized
    fun getDownloadManager(context: Context): DownloadManager {
        ensureDownloadManagerInitialized(context)
        return downloadManager
    }

    @Synchronized
    private fun initDownloadCache(context: Context): SimpleCache {
        val cacheSize = context.preferences.getEnum(exoPlayerDiskDownloadCacheMaxSizeKey, ExoPlayerDiskDownloadCacheMaxSize.`2GB`)

        // Downloads are user-owned offline media, not disposable playback cache. Do not evict
        // completed download spans on cache pressure; that leaves records marked downloaded while
        // the underlying audio is partial/corrupt.
        val cacheEvictor = NoOpCacheEvictor()

        val cacheDir = when(cacheSize) {
            ExoPlayerDiskDownloadCacheMaxSize.Disabled -> createTempDirectory(CACHE_DIRNAME).toFile()
            else -> getDownloadCacheDirectory(context)
        }

        // Ensure this location exists
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }

        return SimpleCache(cacheDir, cacheEvictor, getDatabaseProvider(context))
    }

    fun getDownloadCacheDirectory(context: Context): File {
        return defaultDownloadRootDirectory(context)
    }

    fun getDownloadRootDirectory(context: Context): File {
        return defaultDownloadRootDirectory(context)
    }

    fun hasCustomDownloadStorage(context: Context): Boolean =
        context.preferences.getString(CUSTOM_DOWNLOAD_URI_KEY, "").isNullOrBlank().not()

    fun clearCustomDownloadStorage(context: Context) {
        context.preferences.edit()
            .remove(CUSTOM_DOWNLOAD_URI_KEY)
            .remove(CUSTOM_DOWNLOAD_PATH_KEY)
            .apply()
    }

    fun getCustomDownloadTreeUri(context: Context): Uri? =
        context.preferences.getString(CUSTOM_DOWNLOAD_URI_KEY, null)
            ?.takeIf { it.isNotBlank() }
            ?.toUri()

    fun getCustomDownloadFolderLabel(context: Context): String =
        context.preferences.getString(CUSTOM_DOWNLOAD_PATH_KEY, "").orEmpty()

private fun defaultDownloadRootDirectory(context: Context): File {
    val selectedLocation = context.preferences.getEnum(exoPlayerCacheLocationKey, ExoPlayerCacheLocation.Private)
    val preferredDir = when (selectedLocation) {
        ExoPlayerCacheLocation.System -> context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        ExoPlayerCacheLocation.Private -> context.filesDir
    }

    if (preferredDir.looksLikeExoCacheDirectory()) return preferredDir

    val alternateDir = when (selectedLocation) {
        ExoPlayerCacheLocation.System -> context.filesDir
        ExoPlayerCacheLocation.Private -> context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
    }
    if (alternateDir.looksLikeExoCacheDirectory()) return alternateDir

    val legacyDir = File(Environment.getExternalStorageDirectory(), ROOT_DOWNLOAD_DIR)
    if (legacyDir.looksLikeExoCacheDirectory()) return legacyDir

    return preferredDir
}

private fun File.looksLikeExoCacheDirectory(): Boolean =
    exists() && isDirectory && (listFiles()?.any { file ->
        file.isFile && (
            file.name.endsWith(".exo", ignoreCase = true) ||
            file.name.startsWith("cached_content_index", ignoreCase = true) ||
            file.name.endsWith(".uid", ignoreCase = true)
        )
    } == true)

    private fun Cache.isUsableDownloadCache(): Boolean =
        runCatching {
            cacheSpace
            true
        }.getOrElse {
            Timber.w(it, "Download cache is released or unavailable; reinitializing")
            false
        }

    @Synchronized
    fun getDownloadCache(context: Context): Cache {
        if (!MyDownloadHelper::downloadCache.isInitialized || !downloadCache.isUsableDownloadCache()) {
            downloadCache = initDownloadCache(context)
        }

        return downloadCache
    }

    // FIXED: Removed the problematic cacheDir access
    fun getDownloadedFilePath(context: Context, songId: String): String? {
        return try {
            val cache = getDownloadCache(context)
            val cacheSpans = cache.getCachedSpans(songId)
            
            if (cacheSpans.isNotEmpty()) {
                // Instead of trying to access private cacheDir, reconstruct the path
                getDownloadCacheDirectory(context).absolutePath
            } else {
                null
            }
        } catch (e: Exception) {
            Timber.e("Error getting downloaded file path: ${e.message}")
            null
        }
    }

    // FIXED: Proper URI handling for downloaded content
    fun getDownloadedSongUri(context: Context, songId: String): Uri? {
        return if (isSongDownloaded(songId)) {
            // ExoPlayer handles cached content automatically - return original URI
            Uri.parse("https://music.youtube.com/watch?v=$songId")
        } else {
            null
        }
    }

    @Synchronized
    private fun ensureDownloadManagerInitialized(context: Context) {
        audioQualityFormat =
            context.preferences.getEnum(audioQualityFormatKey, AudioQualityFormat.Auto)

        if (!MyDownloadHelper::downloadManager.isInitialized) {
            downloadManager = createDownloadManager(context)
            getDownloads()
            if (!progressLoopStarted) {
                progressLoopStarted = true
                coroutineScope.launch {
                    while (isActive) {
                        val currentDownloads = downloadManager.currentDownloads
                        if (currentDownloads.isNotEmpty()) {
                            mutableProgresses.update { progresses ->
                                progresses.toMutableMap().apply {
                                    currentDownloads.forEach { download ->
                                        val progress = if (download.contentLength > 0) {
                                            download.bytesDownloaded.toFloat() / download.contentLength
                                        } else {
                                            0f
                                        }
                                        put(download.request.id, progress)
                                    }
                                }
                            }
                        }
                        // Keep progress responsive during an active transfer, but do not wake a
                        // background process every second when the download queue is idle.
                        delay(if (currentDownloads.isEmpty()) 10_000L else 1_000L)
                    }
                }
            }
        }
    }

    @Synchronized
    fun reinitializeDownloadStorage(context: Context) {
        audioQualityFormat =
            context.preferences.getEnum(audioQualityFormatKey, AudioQualityFormat.Auto)
        runCatching {
            if (MyDownloadHelper::downloadManager.isInitialized) {
                downloadManager.pauseDownloads()
            }
        }.onFailure {
            Timber.w(it, "Failed to pause downloads before storage refresh")
        }
        runCatching {
            if (MyDownloadHelper::downloadCache.isInitialized) {
                downloadCache.release()
            }
        }.onFailure {
            Timber.w(it, "Failed to release old download cache during storage refresh")
        }
        downloadCache = initDownloadCache(context)
        downloadManager = createDownloadManager(context)
        getDownloads()
    }

    private fun createDownloadManager(context: Context): DownloadManager =
        DownloadManager(
                context,
                getDatabaseProvider(context),
                getDownloadCache(context),
                createDataSourceFactory(),
                executor
            ).apply {
                maxParallelDownloads = 3
                minRetryCount = 2
                requirements = Requirements(Requirements.NETWORK)

                addListener(
                    object : DownloadManager.Listener {
                        override fun onDownloadChanged(
                            downloadManager: DownloadManager,
                            download: Download,
                            finalException: Exception?
                        ) {
                            syncDownloads(download)
                            if (download.state == Download.STATE_COMPLETED) {
                                resetDownloadRecovery(download.request.id)
                                if (isDownloadCompleteAndPlayable(download.request.id, download)) {
                                    maybeMirrorCompletedDownload(context, download)
                                    coroutineScope.launch(Dispatchers.IO) {
                                        pinDownloadArtwork(download.request.id, download.request.data, allowNetwork = true)
                                    }
                                } else {
                                    Timber.w(
                                        "Completed download %s failed integrity check; leaving it in Corrupt songs",
                                        download.request.id
                                    )
                                }
                            } else if (download.state == Download.STATE_FAILED && finalException != null) {
                                val causes = generateSequence<Throwable>(finalException) { it.cause }.take(8).toList()
                                val httpCode = causes.filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>()
                                    .firstOrNull()?.responseCode
                                Timber.w(
                                    "Download failed id=%s cause=%s http=%s bytes=%d",
                                    download.request.id, causes.lastOrNull()?.javaClass?.simpleName,
                                    httpCode ?: "none", download.bytesDownloaded
                                )
                                attemptFailedDownloadRecovery(context, download, finalException)
                            }
                        }

                        override fun onDownloadRemoved(
                            downloadManager: DownloadManager,
                            download: Download
                        ) = run {
                            syncDownloads(download)
                        }
                    }
                )
            }

    private fun attemptFailedDownloadRecovery(
        context: Context,
        failedDownload: Download,
        failure: Exception,
    ) {
        val downloadId = failedDownload.request.id
        if (!isNetworkConnected(context) || downloadId in exhaustedDownloadRecovery) return
        if (!downloadRecoveryInFlight.add(downloadId)) return

        coroutineScope.launch(Dispatchers.IO) {
            try {
                val attemptedSources = attemptedDownloadSources.getOrPut(downloadId) {
                    ConcurrentHashMap.newKeySet<String>().apply { add(downloadId) }
                }
                val sourceId = failedDownload.request.uri.takeIf { it.isHierarchical }
                    ?.getQueryParameter("v") ?: downloadId
                val httpCode = generateSequence<Throwable>(failure) { it.cause }.take(8)
                    .filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()?.responseCode
                if (httpCode == 403 || httpCode == 410) rejectDownloadStream(sourceId)
                else invalidateDownloadStream(sourceId)
                if (downloads.value[downloadId]?.state != Download.STATE_FAILED) return@launch
                val refreshKey = "$downloadId:$sourceId"
                val refreshCount = refreshedDownloadSources[refreshKey] ?: 0
                if (refreshCount < 2) {
                    refreshedDownloadSources[refreshKey] = refreshCount + 1
                    // A refreshed URL may select a different encoding, so restart this file cleanly.
                    getDownloadCache(context).removeResource(downloadId)
                    mutableProgresses.update { it - downloadId }
                    Timber.w("Refreshing the original download link for %s (source=%s)", downloadId, sourceId)
                    context.download<MyDownloadService>(failedDownload.request).getOrThrow()
                    return@launch
                }
                if (attemptedSources.size - 1 >= MAX_DOWNLOAD_SOURCE_RECOVERY_ATTEMPTS) {
                    exhaustedDownloadRecovery.add(downloadId)
                    Timber.w(
                        failure,
                        "Download source recovery exhausted for %s after %d alternative(s)",
                        downloadId,
                        attemptedSources.size - 1,
                    )
                    return@launch
                }

                val replacementId = findDownloadReplacementVideoId(
                    videoId = downloadId,
                    excludedVideoIds = attemptedSources,
                ) ?: run {
                    exhaustedDownloadRecovery.add(downloadId)
                    Timber.w("No exact alternative download source found for %s", downloadId)
                    return@launch
                }

                if (!attemptedSources.add(replacementId)) return@launch
                if (downloads.value[downloadId]?.state != Download.STATE_FAILED) return@launch

                val recoveredRequest = DownloadRequest.Builder(
                    downloadId,
                    Uri.parse(ExternalUris.youtubeMusic(replacementId)),
                )
                    .setCustomCacheKey(downloadId)
                    .setData(failedDownload.request.data)
                    .build()

                // Never append an alternative encoding to bytes left by the failed source.
                // Re-enqueue the same logical DownloadRequest id after clearing the bytes;
                // removing the record first can race DownloadManager's asynchronous removal.
                getDownloadCache(context).removeResource(downloadId)
                mutableProgresses.update { it - downloadId }

                Timber.w(
                    "Retrying download %s with exact alternative source %s",
                    downloadId,
                    replacementId,
                )
                context.download<MyDownloadService>(recoveredRequest).exceptionOrNull()?.let { error ->
                    if (error is CancellationException) throw error
                    Timber.e(error, "Failed scheduling recovered download %s", downloadId)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w("Download recovery could not finish for %s: %s", downloadId, error.javaClass.simpleName)
            } finally {
                downloadRecoveryInFlight.remove(downloadId)
            }
        }
    }

    private fun maybeMirrorCompletedDownload(context: Context, download: Download) {
        if (!hasCustomDownloadStorage(context)) return
        synchronized(mirrorJobs) {
            if (!mirrorJobs.add(download.request.id)) return
        }
        coroutineScope.launch {
            runCatching {
                mirrorDownloadedSongToCustomStorage(
                    context = context,
                    songId = download.request.id,
                    fallbackName = DownloadedMediaMetadata.displayLabel(
                        download.request.id,
                        download.request.data,
                    )
                )
            }.onFailure {
                Timber.w(it, "Failed mirroring downloaded song %s to custom folder", download.request.id)
            }
            synchronized(mirrorJobs) {
                mirrorJobs.remove(download.request.id)
            }
        }
    }

    suspend fun mirrorDownloadedSongToCustomStorage(
        context: Context,
        songId: String,
        fallbackName: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        val treeUri = getCustomDownloadTreeUri(context) ?: return@withContext false
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext false
        val spans = getDownloadCache(context)
            .getCachedSpans(songId)
            .sortedBy(CacheSpan::position)
            .filter { it.length > 0L && it.file != null }

        if (spans.isEmpty()) return@withContext false
        if (!hasContiguousDownloadSpans(songId, spans)) return@withContext false

        val outputName = buildMirroredDownloadFileName(songId, fallbackName)
        root.findFile(outputName)?.delete()
        val outputFile = root.createFile("audio/mp4", outputName)
            ?: return@withContext false

        context.contentResolver.openOutputStream(outputFile.uri, "w")?.use { outputStream ->
            spans.forEach { span ->
                val cacheFile = span.file ?: return@withContext false
                cacheFile.inputStream().use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
        } ?: return@withContext false

        true
    }

    fun getCustomDownloadFileCount(context: Context): Int {
        val treeUri = getCustomDownloadTreeUri(context) ?: return 0
        return runCatching {
            DocumentFile.fromTreeUri(context, treeUri)
                ?.listFiles()
                ?.count { it.isFile }
                ?: 0
        }.getOrDefault(0)
    }

    private fun buildMirroredDownloadFileName(songId: String, fallbackName: String): String {
        val cleanedName = fallbackName
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { songId }
        return "$cleanedName.m4a"
    }

    @Synchronized
    private fun syncDownloads(download: Download) {
        downloads.update { map ->
            map.toMutableMap().apply {
                set(download.request.id, download)
            }
        }
        trimBulkDownloadSession()
    }

    private fun trimBulkDownloadSession() {
        val currentIds = mutableBulkDownloadIds.value
        if (currentIds.isEmpty()) return

        val activeIds = currentIds.filterTo(mutableSetOf()) { songId ->
            when (downloads.value[songId]?.state) {
                Download.STATE_QUEUED,
                Download.STATE_DOWNLOADING,
                Download.STATE_RESTARTING,
                Download.STATE_STOPPED -> true
                else -> false
            }
        }

        if (activeIds != currentIds) {
            mutableBulkDownloadIds.value = activeIds
        }
    }

    @Synchronized
    private fun getDatabaseProvider(context: Context): DatabaseProvider {
        if (!MyDownloadHelper::databaseProvider.isInitialized) databaseProvider =
            StandaloneDatabaseProvider(context)
        return databaseProvider
    }

    private fun purgeCorruptDownload(context: Context, videoId: String) {
        runCatching { getDownloadManager(context).removeDownload(videoId) }
            .onFailure { Timber.w(it, "Failed removing corrupt download record for %s", videoId) }
        runCatching { getDownloadCache(context).removeResource(videoId) }
            .onFailure { Timber.w(it, "Failed clearing corrupt cached download for %s", videoId) }
        downloads.update { it - videoId }
        mutableProgresses.update { it - videoId }
        mutableBulkDownloadIds.update { it - videoId }
    }

    fun addDownload(context: Context, mediaItem: MediaItem) {
        if (mediaItem.isLocal) return

        if(!isNetworkConnected(context)) {
            Toaster.noInternet()
            return
        }

        val videoId = mediaItem.playbackVideoIdOrNull()
        if (videoId.isNullOrBlank()) {
            if (!resolvingDownloadIds.add(mediaItem.mediaId)) return
            coroutineScope.launch {
                try {
                    val resolved = mediaItem.asSong.resolveDiscoverySong()
                    if (resolved != null) addDownload(context, resolved.asMediaItem)
                    else Toaster.e(R.string.failed_to_fetch_original_property)
                } finally {
                    resolvingDownloadIds.remove(mediaItem.mediaId)
                }
            }
            return
        }
        when (downloads.value[videoId]?.state) {
            Download.STATE_QUEUED, Download.STATE_DOWNLOADING, Download.STATE_RESTARTING,
            Download.STATE_REMOVING -> return
        }
        resetDownloadRecovery(videoId)

        val safeMediaItem = mediaItem.buildUpon()
            .setMediaId(videoId)
            .setUri(sanitizePlaybackUri(videoId))
            .setCustomCacheKey(videoId)
            .build()

        val downloadRequest = DownloadRequest
            .Builder(
                /* id      = */ videoId,
                /* uri     = */ Uri.parse(ExternalUris.youtubeMusic(videoId))
            )
            .setCustomCacheKey(videoId)
            .setData(DownloadedMediaMetadata.encode(safeMediaItem.asSong))
            .build()

       coroutineScope.launch(Dispatchers.IO) {
    Database.upsert(safeMediaItem)
}

         val imageUrl = mediaItem.mediaMetadata.artworkUri?.toString()?.thumbnail(1000)?.toUri()

coroutineScope.launch(Dispatchers.IO) {
    // 1. Enqueue the download (non‑blocking)
    if (isDownloadCorrupt(videoId)) {
        purgeCorruptDownload(context, videoId)
        delay(500)
    }
    context.download<MyDownloadService>(downloadRequest).exceptionOrNull()?.let {
        if (it is CancellationException) throw it
        Timber.e("MyDownloadHelper scheduleDownload exception ${it.stackTraceToString()}")
    }

    // 2. Do the rest in a separate coroutine – they don’t need to finish for the download to start
    launch { downloadSyncedLyrics(safeMediaItem.asSong) }
    launch {
        ImageCacheFactory.pinDownloadedArtwork(safeMediaItem.mediaMetadata.artworkUri?.toString())
    }
}
}

    fun removeDownload(context: Context, mediaItem: MediaItem) {
        if (mediaItem.isLocal) return
        val videoId = mediaItem.playbackVideoIdOrNull() ?: mediaItem.mediaId.takeIf { it.isNotBlank() } ?: return
        resetDownloadRecovery(videoId)

        coroutineScope.launch {
            context.removeDownload<MyDownloadService>(videoId).exceptionOrNull()?.let {
                if (it is CancellationException) throw it
                Timber.e(it.stackTraceToString())
                println("MyDownloadHelper removeDownload exception ${it.stackTraceToString()}")
            }
        }
    }

    fun redownloadSong(context: Context, mediaItem: MediaItem) {
        if (mediaItem.isLocal) return

        if (!isNetworkConnected(context)) {
            Toaster.noInternet()
            return
        }
        val videoId = mediaItem.playbackVideoIdOrNull() ?: mediaItem.mediaId.takeIf { it.isNotBlank() } ?: return

        coroutineScope.launch(Dispatchers.IO) {
            purgeCorruptDownload(context, videoId)

            Database.asyncTransaction {
                formatTable.deleteBySongId(videoId)
            }

            delay(500)
            addDownload(context, mediaItem)
        }
    }

    fun resumeDownloads(context: Context) {
        DownloadService.sendResumeDownloads(
            context,
            MyDownloadService::class.java,
            false
        )
    }

    fun autoDownload(context: Context, mediaItem: MediaItem) {
        if (context.preferences.getBoolean(autoDownloadSongKey, false) &&
            MobileDataPolicy.allowAutomaticDownloads(context)
        ) {
            val videoId = mediaItem.playbackVideoIdOrNull() ?: mediaItem.mediaId.takeIf { it.isNotBlank() } ?: return
            if (!isSongDownloaded(videoId))
                addDownload(context, mediaItem)
        }
    }

    fun autoDownloadWhenLiked(context: Context, mediaItem: MediaItem) {
        if (context.preferences.getBoolean(autoDownloadSongWhenLikedKey, false) &&
            MobileDataPolicy.allowAutomaticDownloads(context)
        ) {
            Database.asyncQuery {
                runBlocking {
                    if(songTable.isLiked(mediaItem.mediaId).first())
                        autoDownload(context, mediaItem)
                    else
                        removeDownload(context, mediaItem)
                }
            }
        }
    }

    fun downloadOnLike(mediaItem: MediaItem, likeState: Boolean?, context: Context) {
        val isSettingEnabled = context.preferences.getBoolean(autoDownloadSongWhenLikedKey, false)
        if (!isSettingEnabled ||
            !isNetworkConnected(context) ||
            !MobileDataPolicy.allowAutomaticDownloads(context)
        )
            return

        if(likeState == true)
            autoDownload(context, mediaItem)
        else
            removeDownload(context, mediaItem)
    }

    fun autoDownloadWhenAlbumBookmarked(context: Context, mediaItems: List<MediaItem>) {
        if (context.preferences.getBoolean(autoDownloadSongWhenAlbumBookmarkedKey, false) &&
            MobileDataPolicy.allowAutomaticDownloads(context)
        ) {
            mediaItems.forEach { mediaItem ->
                autoDownload(context, mediaItem)
            }
        }
    }

    fun handleDownload(context: Context, song: Song, removeIfDownloaded: Boolean = false) {
        if(song.isLocal) return

        val isDownloaded = isSongDownloaded(song.id)

        if(isDownloaded && removeIfDownloaded)
            removeDownload(context, song.asMediaItem)
        else if(!isDownloaded)
            addDownload(context, song.asMediaItem)
    }

    fun isSongDownloaded(songId: String): Boolean {
        val download = downloads.value[songId] ?: refreshIndexedDownload(songId)
        return isDownloadCompleteAndPlayable(songId, download)
    }

    fun isDownloadCached(songId: String): Boolean {
        return isDownloadCompleteAndPlayable(songId, downloads.value[songId] ?: refreshIndexedDownload(songId))
    }

    fun isDownloadCorrupt(songId: String): Boolean {
        val download = downloads.value[songId] ?: refreshIndexedDownload(songId) ?: return false
        return downloadIntegrity(songId, download) == DownloadIntegrity.CORRUPT
    }

    fun getCorruptDownloadedSongIds(): Set<String> =
        downloads.value.keys.filterTo(mutableSetOf()) { isDownloadCorrupt(it) }

    fun getDownloadedBytes(songId: String): Long =
        cachedDownloadBytes(songId).takeIf { it > 0L }
            ?: downloads.value[songId]?.bytesDownloaded
            ?: 0L

    private fun isDownloadCompleteAndPlayable(songId: String, download: Download? = downloads.value[songId]): Boolean {
        return downloadIntegrity(songId, download) == DownloadIntegrity.PLAYABLE
    }

    private enum class DownloadIntegrity {
        UNKNOWN,
        PLAYABLE,
        CORRUPT,
    }

    private fun downloadIntegrity(songId: String, download: Download?): DownloadIntegrity {
        if (download?.state != Download.STATE_COMPLETED) return DownloadIntegrity.UNKNOWN
        if (!MyDownloadHelper::downloadCache.isInitialized || !downloadCache.isUsableDownloadCache()) {
            return DownloadIntegrity.UNKNOWN
        }
        val spans = runCatching { downloadCache.getCachedSpans(songId) }.getOrDefault(emptySet<CacheSpan>())
        if (spans.isEmpty()) {
            return if (download.bytesDownloaded > 0L || download.contentLength > 0L) {
                DownloadIntegrity.CORRUPT
            } else {
                DownloadIntegrity.UNKNOWN
            }
        }

        val expectedBytes = expectedDownloadBytes(songId, download)
        val cachedBytes = cachedDownloadBytes(songId)

        if (expectedBytes != null && expectedBytes > 0L) {
            val spansList = spans.toList().sortedBy { it.position }
            val isComplete =
                hasContiguousDownloadSpans(songId, spansList, expectedBytes) &&
                    cachedBytes >= expectedBytes &&
                    maxOf(download.bytesDownloaded, cachedBytes) >= expectedBytes
            return if (isComplete) DownloadIntegrity.PLAYABLE else DownloadIntegrity.CORRUPT
        }

        return if (maxOf(download.bytesDownloaded, cachedBytes) >= MIN_VALID_DOWNLOAD_BYTES) {
            DownloadIntegrity.PLAYABLE
        } else {
            DownloadIntegrity.CORRUPT
        }
    }

    private fun expectedDownloadBytes(songId: String, download: Download?): Long? {
        download?.contentLength
            ?.takeIf { it > 0L }
            ?.let { return it }

        val storedLength = runCatching {
            runBlocking(Dispatchers.IO) {
                Database.formatTable.findContentLengthOf(songId).first().takeIf { it > 0L }
            }
        }.getOrNull()
        if (storedLength != null) return storedLength
        return null
    }

    private fun cachedDownloadBytes(songId: String): Long {
        if (!MyDownloadHelper::downloadCache.isInitialized) return 0L
        return runCatching {
            downloadCache.getCachedSpans(songId).sumOf { span -> span.length.coerceAtLeast(0L) }
        }.getOrDefault(0L)
    }

    @Synchronized
    private fun refreshIndexedDownload(songId: String): Download? {
        if (!MyDownloadHelper::downloadManager.isInitialized) return null
        return runCatching {
            downloadManager.downloadIndex.getDownload(songId)
        }.getOrNull()?.also { indexedDownload ->
            downloads.update { current ->
                if (current[songId] == indexedDownload) current
                else current.toMutableMap().apply { set(songId, indexedDownload) }
            }
        }
    }

    private fun hasContiguousDownloadSpans(
        songId: String,
        spans: List<CacheSpan>,
        expectedBytesOverride: Long? = expectedDownloadBytes(songId, downloads.value[songId])
    ): Boolean {
        var nextPosition = 0L
        spans.forEach { span ->
            if (span.position > nextPosition) return false
            nextPosition = maxOf(nextPosition, span.position + span.length)
        }

        val expectedBytes = expectedBytesOverride
        return expectedBytes == null || nextPosition >= expectedBytes
    }

    fun getDownloadedSongsCount(): Int {
        return downloads.value.keys.count { isSongDownloaded(it) }
    }

    fun getDownloadedSongIds(): List<String> {
        return downloads.value.keys.filter { isSongDownloaded(it) }
    }
}
