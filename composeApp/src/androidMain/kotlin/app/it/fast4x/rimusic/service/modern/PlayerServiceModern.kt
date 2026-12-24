package app.it.fast4x.rimusic.service.modern

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.WallpaperManager
import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioFocusRequest
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.MainThread
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.media3.common.AudioAttributes
import androidx.media3.common.AuxEffectInfo
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioOffloadSupportProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink.DefaultAudioProcessorChain
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSourceFactory
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import app.cubic.android.lastfm.CubicLastFmClient
import app.cubic.android.core.network.NetworkClientFactory
import app.cubic.android.lastfm.CubicLastFmScrobbler
import app.cubic.android.lastfm.isLastFmRuntimeKey
import app.cubic.android.lastfm.isLastFmSetupKey
import app.cubic.android.lastfm.lastFmEnabledKey
import app.cubic.android.lastfm.lastFmSessionKey
import app.kreate.android.BuildConfig
import app.kreate.android.R
import app.kreate.android.service.CubicPlaybackResolver
import app.kreate.android.service.PlaybackSourceMonitor
import app.kreate.android.service.createDataSourceFactory
import app.kreate.android.service.findReplacementVideoId
import app.kreate.android.service.invalidateFormatCache
import app.kreate.android.service.isPlaybackStreamNearExpiry
import app.kreate.android.widget.Widget
import com.google.common.collect.ImmutableList
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.models.NavigationEndpoint
import it.fast4x.innertube.models.bodies.NextBody
import it.fast4x.innertube.requests.nextPage
import app.it.fast4x.rimusic.Database
import app.it.fast4x.rimusic.MainActivity
import app.it.fast4x.rimusic.appContext
import app.it.fast4x.rimusic.cleanPrefix
import app.it.fast4x.rimusic.enums.AudioQualityFormat
import app.it.fast4x.rimusic.enums.DurationInMilliseconds
import app.it.fast4x.rimusic.enums.ExoPlayerCacheLocation
import app.it.fast4x.rimusic.enums.ExoPlayerDiskCacheMaxSize
import app.it.fast4x.rimusic.enums.ExoPlayerMinTimeForEvent
import app.it.fast4x.rimusic.enums.NotificationButtons
import app.it.fast4x.rimusic.enums.NotificationType
import app.it.fast4x.rimusic.enums.NotificationColorMode
import app.it.fast4x.rimusic.enums.PresetsReverb
import app.it.fast4x.rimusic.enums.QueueLoopType
import app.it.fast4x.rimusic.enums.MaxSongs
import app.it.fast4x.rimusic.enums.WallpaperType
import app.it.fast4x.rimusic.extensions.audiovolume.AudioVolumeObserver
import app.it.fast4x.rimusic.extensions.audiovolume.OnAudioVolumeChangedListener
import app.it.fast4x.rimusic.extensions.connectivity.AndroidConnectivityObserverLegacy
import app.it.fast4x.rimusic.extensions.discord.DiscordPresenceManager
import app.it.fast4x.rimusic.isHandleAudioFocusEnabled
import app.it.fast4x.rimusic.models.Event
import app.it.fast4x.rimusic.models.PersistentQueue
import app.it.fast4x.rimusic.models.PersistentSong
import app.it.fast4x.rimusic.models.QueuedMediaItem
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.models.asMediaItem
import app.it.fast4x.rimusic.radio.RADIO_MEDIA_ID_PREFIX
import app.it.fast4x.rimusic.radio.OnlineRadioController
import app.it.fast4x.rimusic.service.BitmapProvider
import app.it.fast4x.rimusic.service.MyDownloadHelper
import app.it.fast4x.rimusic.service.MyDownloadService
import app.it.fast4x.rimusic.service.NoInternetException
import app.it.fast4x.rimusic.service.PlayableFormatNotFoundException
import app.it.fast4x.rimusic.utils.CoilBitmapLoader
import app.it.fast4x.rimusic.utils.BlockedArtists
import app.it.fast4x.rimusic.utils.TimerJob
import app.it.fast4x.rimusic.utils.YouTubeRadio
import app.it.fast4x.rimusic.utils.activityPendingIntent
import app.it.fast4x.rimusic.utils.asMediaItem
import app.it.fast4x.rimusic.utils.asSong
import app.it.fast4x.rimusic.utils.audioQualityFormatKey
import app.it.fast4x.rimusic.utils.audioReverbPresetKey
import app.it.fast4x.rimusic.utils.autoLoadSongsInQueueKey
import app.it.fast4x.rimusic.utils.bassboostEnabledKey
import app.it.fast4x.rimusic.utils.bassboostLevelKey
import app.it.fast4x.rimusic.utils.broadCastPendingIntent
import app.it.fast4x.rimusic.utils.cleaned
import app.it.fast4x.rimusic.utils.closebackgroundPlayerKey
import app.it.fast4x.rimusic.utils.collect
import app.it.fast4x.rimusic.utils.crossfadeDurationSecondsKey
import app.it.fast4x.rimusic.utils.crossfadeEnabledKey
import app.it.fast4x.rimusic.utils.discordPersonalAccessTokenKey
import app.it.fast4x.rimusic.utils.enableWallpaperKey
import app.it.fast4x.rimusic.utils.encryptedPreferences
import app.it.fast4x.rimusic.utils.exoPlayerCacheLocationKey
import app.it.fast4x.rimusic.utils.exoPlayerCustomCacheKey
import app.it.fast4x.rimusic.utils.exoPlayerDiskCacheMaxSizeKey
import app.it.fast4x.rimusic.utils.exoPlayerMinTimeForEventKey
import app.it.fast4x.rimusic.utils.fadeInEffect
import app.it.fast4x.rimusic.utils.fadeOutEffect
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.Player.STATE_READY
import androidx.media3.common.Player.STATE_BUFFERING
import androidx.media3.common.Player.STATE_ENDED
import app.it.fast4x.rimusic.utils.forcePlay
import app.it.fast4x.rimusic.utils.getEnum
import app.it.fast4x.rimusic.utils.getGlobalVolume
import app.it.fast4x.rimusic.utils.intent
import app.it.fast4x.rimusic.utils.jumpPreviousKey
import app.it.fast4x.rimusic.utils.isPlayable
import app.it.fast4x.rimusic.utils.isAtLeastAndroid10
import app.it.fast4x.rimusic.utils.isAtLeastAndroid6
import app.it.fast4x.rimusic.utils.isAtLeastAndroid7
import app.it.fast4x.rimusic.utils.isAtLeastAndroid8
import app.it.fast4x.rimusic.utils.isNetworkConnected
import app.it.fast4x.rimusic.utils.isPauseOnVolumeZeroEnabledKey
import app.it.fast4x.rimusic.utils.loudnessBaseGainKey
import app.it.fast4x.rimusic.utils.maxSongsInQueueKey
import app.it.fast4x.rimusic.utils.manageDownload
import app.it.fast4x.rimusic.utils.mediaItems
import app.it.fast4x.rimusic.utils.minimumSilenceDurationKey
import app.it.fast4x.rimusic.utils.notificationColorModeKey
import app.it.fast4x.rimusic.utils.notificationCustomColorKey
import app.it.fast4x.rimusic.utils.notificationPlayerFirstIconKey
import app.it.fast4x.rimusic.utils.notificationPlayerSecondIconKey
import app.it.fast4x.rimusic.utils.notificationTypeKey
import app.it.fast4x.rimusic.utils.pauseListenHistoryKey
import app.it.fast4x.rimusic.utils.persistentQueueKey
import app.it.fast4x.rimusic.utils.playbackVideoIdOrNull
import app.it.fast4x.rimusic.utils.playNext
import app.it.fast4x.rimusic.utils.playPrevious
import app.it.fast4x.rimusic.utils.playbackFadeAudioDurationKey
import app.it.fast4x.rimusic.utils.playbackPitchKey
import app.it.fast4x.rimusic.utils.playbackSpeedKey
import app.it.fast4x.rimusic.utils.playbackVolumeKey
import app.it.fast4x.rimusic.utils.preferences
import app.it.fast4x.rimusic.utils.putEnum
import app.it.fast4x.rimusic.utils.offlineQueueNetworkRefillKey
import app.it.fast4x.rimusic.utils.queueLoopTypeKey
import app.it.fast4x.rimusic.utils.resumePlaybackOnStartKey
import app.it.fast4x.rimusic.utils.resumePlaybackWhenDeviceConnectedKey
import app.it.fast4x.rimusic.utils.sanitizePlaybackUri
import app.it.fast4x.rimusic.utils.safePrepare
import app.it.fast4x.rimusic.utils.safeRelease
import app.it.fast4x.rimusic.utils.safeSeekTo
import app.it.fast4x.rimusic.utils.setGlobalVolume
import app.it.fast4x.rimusic.utils.showDownloadButtonBackgroundPlayerKey
import app.it.fast4x.rimusic.utils.showLikeButtonBackgroundPlayerKey
import app.it.fast4x.rimusic.utils.skipBrokenMediaItem
import app.it.fast4x.rimusic.utils.skipMediaOnErrorKey
import app.it.fast4x.rimusic.utils.skipSilenceKey
import app.it.fast4x.rimusic.utils.timer
import app.it.fast4x.rimusic.utils.toggleRepeatMode
import app.it.fast4x.rimusic.utils.toggleShuffleMode
import app.it.fast4x.rimusic.utils.volumeNormalizationKey
import app.it.fast4x.rimusic.utils.wallpaperTypeKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.cancellable
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import app.kreate.android.me.knighthat.utils.Toaster
import timber.log.Timber
import java.io.EOFException
import java.io.InterruptedIOException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.io.path.createTempDirectory
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import app.it.fast4x.rimusic.repository.QuickPicksRepository
import android.os.Binder as AndroidBinder
import androidx.compose.ui.util.fastMap
import app.it.fast4x.rimusic.utils.isDiscordPresenceEnabledKey
import android.app.Notification
import android.app.NotificationChannel
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import app.it.fast4x.rimusic.utils.safeSetMediaItems
import app.it.fast4x.rimusic.utils.forcePlayAtIndex

const val LOCAL_KEY_PREFIX = "local:"

val MediaItem.isLocal get() = mediaId.startsWith(LOCAL_KEY_PREFIX) || localConfiguration?.uri?.scheme in setOf("content", "file")
val MediaItem.isOnlineRadio get() = mediaId.startsWith(RADIO_MEDIA_ID_PREFIX)
val Song.isLocal get() = id.startsWith(LOCAL_KEY_PREFIX) || id.startsWith("content://") || id.startsWith("file://")

private fun Throwable.isNetworkUnavailablePlaybackFailure(): Boolean =
    generateSequence(this) { it.cause }.any { cause ->
        cause is NoInternetException ||
            cause is UnknownHostException ||
            cause is ConnectException ||
            cause is NoRouteToHostException ||
            cause is SocketTimeoutException ||
            cause is InterruptedIOException ||
            cause.message?.contains("Unable to resolve host", ignoreCase = true) == true ||
            cause.message?.contains("Failed to connect", ignoreCase = true) == true ||
            cause.message?.contains("timeout", ignoreCase = true) == true ||
            cause.message?.contains("Read timed out", ignoreCase = true) == true ||
            cause.message?.contains("ENETUNREACH", ignoreCase = true) == true ||
            cause.message?.contains("EAI_NODATA", ignoreCase = true) == true ||
            cause.message?.contains("ECONNABORTED", ignoreCase = true) == true
    }

private fun Context.hasValidatedNetwork(): Boolean {
    val connectivityManager =
        getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

@UnstableApi
class PlayerServiceModern : MediaLibraryService(),
    Player.Listener,
    PlaybackStatsListener.Callback,
    SharedPreferences.OnSharedPreferenceChangeListener,
    OnAudioVolumeChangedListener,
    AudioManager.OnAudioFocusChangeListener {

    private val coroutineScope = CoroutineScope(Dispatchers.IO) + Job()
    private var persistentQueueTickerJob: Job? = null
    private var queueSaveJob: Job? = null
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var mediaSession: MediaLibrarySession
    private var mediaLibrarySessionCallback: MediaLibrarySessionCallback =
        MediaLibrarySessionCallback(this, Database, MyDownloadHelper)
    lateinit var player: ExoPlayer
    private lateinit var sessionPlayer: ExoPlayer
    private lateinit var sharedMediaSourceFactory: MediaSourceFactory
    private var castPlayer: app.cubic.android.cast.CastQueuePlayer? = null
    private var castStartJob: Job? = null
    private var failedCastMediaId: String? = null
    private var failedCastUntilMs = 0L
    val castBusy = MutableStateFlow(false)
    val castError = MutableStateFlow<Int?>(null)
    val casting = MutableStateFlow(false)

    fun castPlayerSession(session: com.google.android.gms.cast.framework.CastSession) {
        if (castStartJob?.isActive == true || castPlayer != null) return
        val requestedId = player.currentMediaItem?.mediaId
        if (requestedId == failedCastMediaId && android.os.SystemClock.elapsedRealtime() < failedCastUntilMs) {
            castError.value = R.string.cast_resolve_failed
            return
        }
        castStartJob = coroutineScope.launch(Dispatchers.Main.immediate) {
            castBusy.value = true
            castError.value = null
            var candidate: app.cubic.android.cast.CastQueuePlayer? = null
            var committed = false
            var resumeLocalOnFailure = false
            var handoffLocal: ExoPlayer? = null
            try {
                cancelCrossfade(releasePlayer = true, phase = CrossfadePhase.DISABLED)
                val local = player
                handoffLocal = local
                val originalId = local.currentMediaItem?.mediaId
                resumeLocalOnFailure = local.playWhenReady
                local.pause()
                candidate = app.cubic.android.cast.CastQueuePlayer(
                    local, session,
                    CoroutineScope(kotlinx.coroutines.SupervisorJob(coroutineScope.coroutineContext[Job]) + Dispatchers.Main.immediate),
                    onDisconnected = { endCastPlayerSession() },
                )
                check(candidate.loadInitial()) { "No playable Cast stream" }
                check(player === local && player.currentMediaItem?.mediaId == originalId) { "Queue changed during handoff" }
                local.removeListener(this@PlayerServiceModern)
                local.removeListener(sleepTimer)
                local.pause()
                local.stop()
                castPlayer = candidate
                player = candidate
                sessionPlayer = candidate
                sleepTimer.player = candidate
                candidate.addListener(this@PlayerServiceModern)
                candidate.addListener(sleepTimer)
                mediaSession.setPlayer(createSessionForwardingPlayer(candidate))
                casting.value = true
                candidate.activate()
                committed = true
                currentMediaItem.value = player.currentMediaItem
                requestPlaybackSurfaceRefresh(player.currentMediaItem)
                Timber.i("Cast took over the player session")
            } catch (e: kotlinx.coroutines.CancellationException) {
                if (!kotlinx.coroutines.currentCoroutineContext().isActive) throw e
                castError.value = R.string.cast_stream_failed
            } catch (e: Exception) {
                Timber.w("Cast session handoff failed: %s", e.javaClass.simpleName)
                castError.value = R.string.cast_stream_failed
            } finally {
                if (!committed) {
                    failedCastMediaId = requestedId
                    failedCastUntilMs = android.os.SystemClock.elapsedRealtime() + 15_000L
                    if (castPlayer === candidate && candidate != null) {
                        endCastPlayerSession()
                    }
                    candidate?.detach()
                    // Initial media was prepared paused; do not leave an orphaned receiver load.
                    runCatching { session.remoteMediaClient?.stop() }
                    if (resumeLocalOnFailure && isServiceReady && player === handoffLocal &&
                        player.currentMediaItem?.mediaId == requestedId) {
                        player.prepare()
                        player.play()
                    }
                    updateCrossfadePreferences()
                }
                castBusy.value = false
            }
        }
    }

    fun endCastPlayerSession() {
        val remote = castPlayer ?: return
        val position = remote.currentPosition
        remote.detach()
        val local = remote.local
        castPlayer = null
        player = local
        sessionPlayer = local
        sleepTimer.player = local
        local.seekTo(position)
        local.playWhenReady = false
        local.prepare()
        local.addListener(this@PlayerServiceModern)
        local.addListener(sleepTimer)
        mediaSession.setPlayer(createSessionForwardingPlayer(local))
        casting.value = false
        updateCrossfadePreferences()
        currentMediaItem.value = local.currentMediaItem
        requestPlaybackSurfaceRefresh(local.currentMediaItem)
        Timber.i("Cast ended; phone queue retained and paused")
    }
    private lateinit var sharedRenderersFactory: DefaultRenderersFactory
    private var crossfadePlayer: ExoPlayer? = null
    private var crossfadeMonitorJob: Job? = null
    private var crossfadeJob: Job? = null
    private var crossfadeTargetIndex = C.INDEX_UNSET
    private var crossfadeTargetMediaId: String? = null
    private var crossfadeTargetItem: MediaItem? = null
    private var crossfadeHandoffInProgress = false
    private var crossfadePlaybackRequested = false
    private var isCrossfadeEnabled = false
    private var crossfadeDurationMs = 21_000L
    private val _crossfadeState = MutableStateFlow(CrossfadeState(CrossfadePhase.DISABLED))
    val crossfadeState: StateFlow<CrossfadeState> = _crossfadeState
    lateinit var cache: Cache
    lateinit var downloadCache: Cache
    private lateinit var audioVolumeObserver: AudioVolumeObserver
    private lateinit var bitmapProvider: BitmapProvider
    private var volumeNormalizationJob: Job? = null
    private var isPersistentQueueEnabled: Boolean = false
    private var isclosebackgroundPlayerEnabled = false
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var resumeAfterTransientFocusGain = false
    private var pendingPlayAfterFocusGain = false
    private var audioFocusRetryScheduled = false
    private var audioFocusAbandonGeneration = 0L
    private var isDuckedForAudioFocus = false
    private var volumeBeforeDuck = 1f
    private lateinit var wakeLockManager: WakeLockManager
    private var audioDeviceCallback: AudioDeviceCallback? = null
    private lateinit var downloadListener: DownloadManager.Listener

    // FIX: Use a nullable reference instead of lateinit so we can safely check before first init
    private var connectivityObserverOrNull: AndroidConnectivityObserverLegacy? = null

    // Tracks whether onCreate completed successfully to guard callbacks
    private var isServiceReady = false

    /**
     * Discord presence
     */
    private var discordPresenceManager: DiscordPresenceManager? = null
    private var lastFmScrobbler: CubicLastFmScrobbler? = null
    private lateinit var securePreferences: SharedPreferences
    private var lastReportedNotificationMediaId: String? = null
    private var lastPlaybackSurfaceRefreshMs = 0L
    private var lastPlaybackSurfaceMediaId: String? = null
    private var lastArtworkRefreshKey: String? = null
    private var lastNoInternetToastMs = 0L
    private var lastSmartMessageMs = 0L
    private var lastAutoSourceRecoveryMediaId: String? = null
    private var lastAutoSourceRecoveryMs = 0L
    private var lastExtractorRecoveryMediaId: String? = null
    private var lastExtractorRecoveryMs = 0L
    private var lastEndedRecoveryMediaId: String? = null
    private var lastEndedRecoveryMs = 0L
    private var lastStreamRefreshMediaId: String? = null
    private var lastStreamRefreshMs = 0L
    private var pendingStreamRefreshValidationMediaId: String? = null
    private var refreshValidatedPlayingMediaId: String? = null
    private var streamValidationJob: Job? = null
    private var replacementSearchJob: Job? = null
    private var replacementSearchGeneration = 0L
    private var replacementSearchMediaId: String? = null
    private var replacementQueueIndex = C.INDEX_UNSET
    private var replacementAttemptsForQueueItem = 0
    private var unavailableRecoveryAttempts = 0
    private val replacementTriedMediaIds = linkedSetOf<String>()
    private val maxReplacementCandidates = 3
    private var playbackRecoveryGeneration = 0L
    private val streamRecoveryState = mutableMapOf<String, Pair<Int, Long>>()
    private var currentSongRetryCount = 0
    private var resumeOnNetworkRestore = false
    private var pauseTriggeredByNetworkWait = false
    private var networkRecoveryMediaId: String? = null
    private var lastPlaybackPositionMs = 0L
    private var lastBufferedPositionMs = 0L
    private val playbackRecoveryHelper = PlaybackRecoveryHelper()
    private var consecutiveErrorSkipCount = 0
    private val maxConsecutiveErrorSkips = 5
    private val maxCurrentSongRetries = 2
    private val streamRecoveryValidationMs = 6_000L
    private var lastWidgetUpdateMs = 0L
    private var widgetUpdateJob: Job? = null
    private var cacheCompletionJob: Job? = null
    private var cacheCompletionMediaId: String? = null
    private var lastCacheWarmupFailureMediaId: String? = null
    private var lastCacheWarmupFailureMs = 0L

    // A grant is valid only until a focus callback or an explicit pause abandons it. Every new
    // Play command can therefore recover after Android Auto disconnects and reconnects.
    private var audioFocusGranted = false

    var loudnessEnhancer: LoudnessEnhancer? = null
    private var binder = Binder()
    private var pruningBlockedQueue = false
    private var blockedQueuePruneScheduled = false
    private var bassBoost: BassBoost? = null
    private var reverbPreset: PresetReverb? = null
    private var showLikeButton = true
    private var showDownloadButton = true


    lateinit var audioQualityFormat: AudioQualityFormat
    lateinit var sleepTimer: SleepTimer
    private lateinit var playbackStatsListener: PlaybackStatsListener
    private var timerJob: TimerJob? = null
    private var radio: YouTubeRadio? = null

    val currentMediaItem = MutableStateFlow<MediaItem?>(null)
    private val _playedQueueItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val playedQueueItems: StateFlow<List<MediaItem>> = _playedQueueItems
    // Completed items are removed from the active queue. Keep the exact predecessor
    // of the current automatic transition so Previous cannot jump to an older row.
    private var lastCompletedTransition: Pair<String, MediaItem>? = null
    private data class PlayedHistoryCursor(val index: Int, val mediaId: String)
    private var playedHistoryCursor: PlayedHistoryCursor? = null

    private fun rememberCompletedQueueItem(item: MediaItem) {
        if (item.isOnlineRadio) return
        playedHistoryCursor = null
        _playedQueueItems.value = (_playedQueueItems.value + item).takeLast(100)
    }

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    private val currentSong = currentMediaItem.flatMapLatest { mediaItem ->
        if (mediaItem?.isOnlineRadio == true) return@flatMapLatest kotlinx.coroutines.flow.flowOf<Song?>(null)
        val songId = mediaItem?.mediaId?.split("/")?.lastOrNull() ?: mediaItem?.mediaId ?: ""
        Database.songTable.findById(songId)
    }.stateIn(coroutineScope, SharingStarted.Lazily, null)

    var currentSongStateDownload = MutableStateFlow(Download.STATE_STOPPED)

    // FIX: connectivityObserver is now a property backed by the nullable field
    lateinit var connectivityObserver: AndroidConnectivityObserverLegacy

    private val isNetworkAvailable = MutableStateFlow(true)
    private val waitingForNetwork = MutableStateFlow(false)

    private var notificationManager: NotificationManager? = null

    private lateinit var notificationActionReceiver: NotificationActionReceiver

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Let Media3 handle media-button intents, but do not restart an idle service
        // after the process is killed. Keep active or network-recovering playback sticky.
        val result = super.onStartCommand(intent, flags, startId)
        return if (player.currentMediaItem != null &&
            (shouldKeepServiceAlive() || (waitingForNetwork.value && resumeOnNetworkRestore))) {
            result
        } else {
            START_NOT_STICKY
        }
    }

    @kotlin.OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    override fun onCreate() {
        super.onCreate()

        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (isAtLeastAndroid8) {
            val channel = NotificationChannel(
                NotificationChannelId,
                "Music Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows currently playing music"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager?.createNotificationChannel(channel)

            val sleepChannel = NotificationChannel(
                SleepTimerNotificationChannelId,
                "Sleep Timer",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Sleep timer notifications"
                setShowBadge(false)
            }
            notificationManager?.createNotificationChannel(sleepChannel)
        }

        // FIX: Use the nullable reference to safely unregister before re-creating.
        // The old code called connectivityObserver.unregister() on a lateinit that
        // was never initialized yet, causing an UninitializedPropertyAccessException.
        connectivityObserverOrNull?.runCatching { unregister() }
        connectivityObserver = AndroidConnectivityObserverLegacy(this@PlayerServiceModern)
        connectivityObserverOrNull = connectivityObserver

        coroutineScope.launch {
            connectivityObserver.networkStatus.collect { isAvailable ->
                withContext(Dispatchers.Main.immediate) {
                    isNetworkAvailable.value = isAvailable
                    Timber.d("PlayerServiceModern network status: $isAvailable")
                    if (isAvailable && waitingForNetwork.value) {
                        applyRecoveryDecision(
                            playbackRecoveryHelper.onNetworkRestored(recoverySnapshot())
                        )
                    }
                }
            }
        }

        configureMediaNotificationProvider()

        runCatching {
            bitmapProvider = BitmapProvider(
                scope = coroutineScope,
                // Notification artwork is measured in pixels, not dp. A density-scaled
                // bitmap can be several megabytes and gets reposted at every transition.
                bitmapSize = 512,
                colorProvider = { isSystemInDarkMode ->
                    if (isSystemInDarkMode) Color.BLACK else Color.WHITE
                }
            )
        }.onFailure {
            Timber.e("Failed init bitmap provider in PlayerService ${it.stackTraceToString()}")
        }

        preferences.registerOnSharedPreferenceChangeListener(this)
        securePreferences = encryptedPreferences
        securePreferences.registerOnSharedPreferenceChangeListener(this)

        isPersistentQueueEnabled = preferences.getBoolean(persistentQueueKey, false)
        audioQualityFormat = preferences.getEnum(audioQualityFormatKey, AudioQualityFormat.Auto)
        showLikeButton = preferences.getBoolean(showLikeButtonBackgroundPlayerKey, true)
        showDownloadButton = preferences.getBoolean(showDownloadButtonBackgroundPlayerKey, true)

        val cacheSize =
            preferences.getEnum(exoPlayerDiskCacheMaxSizeKey, ExoPlayerDiskCacheMaxSize.`2GB`)

        val cacheEvictor = when (cacheSize) {
            ExoPlayerDiskCacheMaxSize.Unlimited -> NoOpCacheEvictor()
            ExoPlayerDiskCacheMaxSize.Custom -> {
                val customCacheSize = preferences.getInt(exoPlayerCustomCacheKey, 32) * 1000 * 1000L
                LeastRecentlyUsedCacheEvictor(customCacheSize)
            }
            else -> LeastRecentlyUsedCacheEvictor(cacheSize.bytes)
        }

        val cacheDir = when (cacheSize) {
            ExoPlayerDiskCacheMaxSize.Disabled -> createTempDirectory(CACHE_DIRNAME).toFile()
            else ->
                when (preferences.getEnum(exoPlayerCacheLocationKey, ExoPlayerCacheLocation.Private)) {
                    ExoPlayerCacheLocation.System -> super.getCacheDir()
                    ExoPlayerCacheLocation.Private -> filesDir
                }.resolve(CACHE_DIRNAME)
        }

        cacheDir.mkdirs()
        cache = SimpleCache(cacheDir, cacheEvictor, StandaloneDatabaseProvider(this))
        downloadCache = MyDownloadHelper.getDownloadCache(applicationContext)

        playbackStatsListener = PlaybackStatsListener(false, this@PlayerServiceModern)

        // FIX: ExoPlayer is built WITHOUT internal audio focus management (false).
        // We manage audio focus ourselves below to avoid double-request conflicts.
        // Previously, ExoPlayer was internally requesting focus AND we were requesting it manually,
        // which caused the OS to immediately fire AUDIOFOCUS_LOSS back to the old instance,
        // which then propagated as a spurious loss to us.
        wakeLockManager = WakeLockManager(this, "CubicMusic::Playback")

        sharedMediaSourceFactory = createMediaSourceFactory()
        sharedRenderersFactory = createRendersFactory()

        val playerSet = PlayerInitializer.createPlayers(
            context = this,
            mediaSourceFactory = sharedMediaSourceFactory,
            renderersFactory = sharedRenderersFactory,
        )
        player = playerSet.player
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
            .build()
        sessionPlayer = player
        updateCrossfadePreferences()

        // Build one reusable focus request, but acquire it only immediately before Play.
        // Android Auto can disconnect for hours; a focus grant obtained here would be stale by
        // the time the car reconnects and was the reason subsequent Play commands did nothing.
        audioManager = audioManager ?: (getSystemService(AUDIO_SERVICE) as AudioManager)
        if (isHandleAudioFocusEnabled()) {
            audioFocusGranted = false
            preparePlaybackAudioFocusRequest()
        }

        sleepTimer = SleepTimer(coroutineScope, sessionPlayer)
        sessionPlayer.addListener(sleepTimer)
        player.addListener(this@PlayerServiceModern)
        player.addAnalyticsListener(playbackStatsListener)

        val forwardingPlayer = createSessionForwardingPlayer(sessionPlayer)

        mediaLibrarySessionCallback.apply {
            binder = this@PlayerServiceModern.binder
            toggleLike = ::toggleLike
            toggleDownload = ::toggleDownload
            toggleRepeat = ::toggleRepeat
            toggleShuffle = ::toggleShuffle
            startRadio = ::startRadio
            callPause = binder::gracefulPause
            actionSearch = ::actionSearch
        }

        mediaSession =
            MediaLibrarySession.Builder(this, forwardingPlayer, mediaLibrarySessionCallback)
                .setSessionActivity(
                    PendingIntent.getActivity(
                        this,
                        0,
                        Intent(this, MainActivity::class.java)
                            .putExtra("expandPlayerBottomSheet", true),
                        PendingIntent.FLAG_IMMUTABLE
                    )
                )
                .setBitmapLoader(
                    CoilBitmapLoader(
                        this,
                        coroutineScope,
                        512
                    )
                )
                .build()
        mediaLibrarySessionCallback.observeRepository(mediaSession)
        player.skipSilenceEnabled = preferences.getBoolean(skipSilenceKey, false)
        player.repeatMode = preferences.getEnum(queueLoopTypeKey, QueueLoopType.Default).type

        sessionPlayer.playbackParameters = PlaybackParameters(
            preferences.getFloat(playbackSpeedKey, 1f),
            preferences.getFloat(playbackPitchKey, 1f)
        )
        sessionPlayer.volume = preferences.getFloat(playbackVolumeKey, 1f)
        sessionPlayer.setGlobalVolume(sessionPlayer.volume)

        audioVolumeObserver = AudioVolumeObserver(this)
        audioVolumeObserver.register(AudioManager.STREAM_MUSIC, this)

        downloadListener = object : DownloadManager.Listener {
            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                finalException: Exception?
            ) = run {
                if (download.request.id != currentMediaItem.value?.mediaId) return@run
                Timber.d("PlayerServiceModern onDownloadChanged current song ${currentMediaItem.value?.mediaId} state ${download.state} key ${download.request.id}")
                updateDownloadedState()
            }
        }
        MyDownloadHelper.getDownloadManager(this).addListener(downloadListener)

        notificationActionReceiver = NotificationActionReceiver()
        QuickPicksRepository.refreshIfNeeded()

        val filter = IntentFilter().apply {
            addAction(Action.play.value)
            addAction(Action.pause.value)
            addAction(Action.next.value)
            addAction(Action.previous.value)
            addAction(Action.like.value)
            addAction(Action.download.value)
            addAction(Action.playradio.value)
            addAction(Action.shuffle.value)
            addAction(Action.repeat.value)
            addAction(Action.search.value)
        }

        ContextCompat.registerReceiver(
            this,
            notificationActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        coroutineScope.launch {
            currentSong.debounce(1000).collect { song ->
                updateDownloadedState()
                updateDefaultNotification()
                withContext(Dispatchers.Main) {
                    updateWidgets()
                }
            }
        }

        // Mark service as fully initialized before restoring queue
        isServiceReady = true

        setupLastFmScrobbler()

        maybeRestorePlayerQueue()
        maybeResumePlaybackWhenDeviceConnected()
        maybeBassBoost()
        maybeReverb()

        if (isPersistentQueueEnabled) maybeResumePlaybackOnStart()
        updatePersistentQueueTicker()

        if (preferences.getBoolean(isDiscordPresenceEnabledKey, false)) {
            val token = encryptedPreferences.getString(discordPersonalAccessTokenKey, "")
            if (token?.isNotEmpty() == true) {
                discordPresenceManager = DiscordPresenceManager(
                    context = this,
                    getToken = { encryptedPreferences.getString(discordPersonalAccessTokenKey, "") },
                )
            }
        }
    }

    private fun setupLastFmScrobbler() {
        CubicLastFmClient.initialize(BuildConfig.LASTFM_API_KEY, BuildConfig.LASTFM_API_SECRET)
        val session = if (::securePreferences.isInitialized) {
            securePreferences.getString(lastFmSessionKey, "").orEmpty()
        } else {
            ""
        }
        val enabled = preferences.getBoolean(lastFmEnabledKey, true)
        if (!enabled || session.isBlank() || !CubicLastFmClient.isConfigured()) {
            lastFmScrobbler?.destroy()
            lastFmScrobbler = null
            CubicLastFmClient.sessionKey = null
            return
        }

        CubicLastFmClient.sessionKey = session
        if (lastFmScrobbler == null) {
            lastFmScrobbler = CubicLastFmScrobbler(this).also { scrobbler ->
                if (::player.isInitialized) {
                    scrobbler.onTrackTransition(player.currentMediaItem, player.duration)
                    scrobbler.onPlayingStateChanged(
                        isPlaying = player.isPlaying,
                        mediaItem = player.currentMediaItem,
                        duration = player.duration,
                    )
                }
            }
        }
    }

    override fun onBind(intent: Intent?) = super.onBind(intent) ?: binder

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession =
        mediaSession

 override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
    if (!isServiceReady) return
    try {
        if (playWhenReady && player.currentMediaItem != null) {
            // MainActivity only binds this service. A foreground notification alone does
            // not make a bound-only service survive MainActivity.onStop/unbindService.
            keepPlaybackServiceStarted()
        }
        if (
            playWhenReady &&
            !casting.value &&
            isHandleAudioFocusEnabled() &&
            !audioFocusGranted &&
            !requestPlaybackAudioFocus("player-state")
        ) {
            // Catch direct ExoPlayer play() calls that do not come through the MediaSession or
            // Binder. A delayed focus request is resumed from AUDIOFOCUS_GAIN.
            player.pause()
            return
        }
        maybeSavePlayerQueue()
        if (!playWhenReady) {
            releasePlaybackWakeLock()
            if (waitingForNetwork.value) {
                // Keep restoration armed. Network-recovery pauses also trigger this callback;
                // clearing this guard here makes playback stay paused after the stream returns.
                pauseTriggeredByNetworkWait = true
            }
        }
    } catch (e: Exception) {
        Timber.e(e, "Error in onPlayWhenReadyChanged")
    }
}

    override fun onRepeatModeChanged(repeatMode: Int) {
        if (!isServiceReady) return
        updateDefaultNotification()
        preferences.edit {
            putEnum(queueLoopTypeKey, QueueLoopType.from(repeatMode))
        }
    }

    override fun onPlaybackStatsReady(
        eventTime: AnalyticsListener.EventTime,
        playbackStats: PlaybackStats
    ) {
        if (!isServiceReady) return
        if (preferences.getBoolean(pauseListenHistoryKey, false)) return

        val mediaItem =
            eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem
        if (mediaItem.mediaId.isBlank() || mediaItem.isOnlineRadio) return
        val songId = mediaItem.mediaId.substringAfterLast("/", mediaItem.mediaId).ifBlank { return }

        val totalPlayTimeMs = playbackStats.totalPlayTimeMs

        if (songId.isBlank()) return

        if (totalPlayTimeMs > 5000)
            Database.asyncTransaction {
                songTable.insertIgnore(Song.makePlaceholder(songId))
                songTable.updateTotalPlayTime(songId, totalPlayTimeMs, true)
            }

        val minTimeForEvent =
            preferences.getEnum(exoPlayerMinTimeForEventKey, ExoPlayerMinTimeForEvent.`20s`)

        if (totalPlayTimeMs > minTimeForEvent.asMillis) {
            Database.asyncTransaction {
                runCatching {
                    songTable.insertIgnore(Song.makePlaceholder(songId))
                    eventTable.insertIgnore(
                        Event(
                            songId = songId,
                            timestamp = System.currentTimeMillis(),
                            playTime = totalPlayTimeMs
                        )
                    )
                }.onFailure {
                    Timber.e(
                        it,
                        "PlayerServiceModern failed to insert playback event for mediaId=%s songId=%s",
                        mediaItem.mediaId,
                        songId
                    )
                }
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        isclosebackgroundPlayerEnabled = preferences.getBoolean(closebackgroundPlayerKey, false)
        val foregroundPlayback = isServiceReady && isPlaybackOngoing()
        Timber.d(
            "PlayerServiceModern.onTaskRemoved closebackgroundPlayerEnabled=%s foreground=%s isPlaying=%s playWhenReady=%s playbackState=%s mediaId=%s queueSize=%s",
            isclosebackgroundPlayerEnabled,
            foregroundPlayback,
            if (isServiceReady) player.isPlaying else false,
            if (isServiceReady) player.playWhenReady else false,
            if (isServiceReady) player.playbackState else -1,
            if (isServiceReady) player.currentMediaItem?.mediaId else null,
            if (isServiceReady) player.mediaItemCount else 0
        )
        if (isclosebackgroundPlayerEnabled) {
            // This user setting means closing the task should close playback too.
            // A loaded queue alone must not keep the media notification/service alive.
            if (isServiceReady) player.stop()
            runCatching {
                stopForeground(STOP_FOREGROUND_REMOVE)
            }.onFailure {
                Timber.e(it, "PlayerServiceModern failed to stop foreground from onTaskRemoved")
            }
            stopSelf()
            return
        }
        if (!shouldKeepServiceAlive() && !(waitingForNetwork.value && resumeOnNetworkRestore)) {
            // A paused/stopped queue must not leave a stale media notification
            // after its task is dismissed. Active background playback is retained.
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
            return
        }
        if (isServiceReady && player.playWhenReady &&
            player.currentMediaItem != null &&
            (player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY)) {
            // Media3 may not count a buffering player as ongoing yet. Promote the
            // requested playback before the task goes away, then retain the service.
            if (!foregroundPlayback) ensureForegroundForAudioFocus("task removed")
            Timber.d("PlayerServiceModern.onTaskRemoved retaining foreground playback during recovery")
            return
        }
        if (isServiceReady && player.playWhenReady && !foregroundPlayback) {
            Timber.w("PlayerServiceModern.onTaskRemoved playback requested without a foreground session; Media3 will stop the service")
        }
        super.onTaskRemoved(rootIntent)
    }

@UnstableApi
    override fun onDestroy() {
    val wasPlaying = isServiceReady && ::player.isInitialized && (player.isPlaying || player.playWhenReady)
    val shutdownDetails = "PlayerServiceModern.onDestroy active=%s playbackState=%s mediaId=%s queueSize=%s"
    if (wasPlaying) {
        Timber.w(
            shutdownDetails,
            true,
            player.playbackState,
            player.currentMediaItem?.mediaId,
            player.mediaItemCount,
        )
    } else {
        Timber.d(
            shutdownDetails,
            false,
            if (::player.isInitialized) player.playbackState else -1,
            if (::player.isInitialized) player.currentMediaItem?.mediaId else null,
            if (::player.isInitialized) player.mediaItemCount else 0,
        )
    }
    isServiceReady = false
    castStartJob?.cancel()
    castPlayer?.detach()
    replacementSearchJob?.cancel()
    replacementSearchJob = null
    try {
        releasePlaybackWakeLock()
    } catch (e: Exception) {
        Timber.e(e, "Failed to release wake lock in onDestroy")
    }
    
        runCatching {
            if (preferences.getBoolean(isDiscordPresenceEnabledKey, false)) {
                discordPresenceManager?.onStop()
            }
            queueSaveJob?.cancel()
            persistentQueueTickerJob?.cancel()
            if (isPersistentQueueEnabled) {
                runCatching { persistPlayerQueueSnapshot() }
                    .onFailure { Timber.w(it, "Could not save playback queue during service shutdown") }
            }
            preferences.unregisterOnSharedPreferenceChangeListener(this)
            if (::securePreferences.isInitialized) {
                securePreferences.unregisterOnSharedPreferenceChangeListener(this)
            }
            lastFmScrobbler?.destroy()
            lastFmScrobbler = null
            if (::player.isInitialized) {
                player.removeListener(this)
            }
            cacheCompletionJob?.cancel()
            wallpaperJob?.cancel()
            runCatching { cancelCrossfade(releasePlayer = true, phase = CrossfadePhase.DISABLED) }
                .onFailure { Timber.e(it, "Failed to release crossfade deck in onDestroy") }
            if (::player.isInitialized) {
                runCatching { player.stop() }
                    .onFailure { Timber.e(it, "Failed to stop player during onDestroy") }
                player.safeRelease()
            }
            try {
                unregisterReceiver(notificationActionReceiver)
            } catch (e: Exception) {
                Timber.e("PlayerServiceModern onDestroy unregisterReceiver notificationActionReceiver " + e.stackTraceToString())
            }
            runCatching { mediaLibrarySessionCallback.release() }
            if (::mediaSession.isInitialized) {
                mediaSession.release()
            }
            if (::cache.isInitialized) {
                cache.release()
            }
            if (::downloadListener.isInitialized) {
                MyDownloadHelper.getDownloadManager(this).removeListener(downloadListener)
            }
            loudnessEnhancer?.release()
            abandonPlaybackAudioFocus("service destroyed", clearRequest = true)
            // FIX: unregister using the nullable reference — safe even if never initialized
            connectivityObserverOrNull?.runCatching { unregister() }
            connectivityObserverOrNull = null
            audioVolumeObserver?.unregister()
            timerJob?.cancel()
            timerJob = null
            notificationManager?.cancel(NotificationId)
            notificationManager?.cancelAll()
            notificationManager = null
            coroutineScope.cancel()
        }.onFailure {
            Timber.e("Failed onDestroy in PlayerService " + it.stackTraceToString())
        }
        super.onDestroy()
    }

    private fun preparePlaybackAudioFocusRequest() {
        if (!isAtLeastAndroid8 || audioFocusRequest != null) return
        audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                PlatformAudioAttributes.Builder()
                    .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                    .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(this, handler)
            .setAcceptsDelayedFocusGain(true)
            .setWillPauseWhenDucked(false)
            .build()
    }

    private fun ensureForegroundForAudioFocus(reason: String) {
        if (!::mediaSession.isInitialized || !::player.isInitialized) return
        if (player.currentMediaItem == null && displayedMediaItem() == null) return

        keepPlaybackServiceStarted()
        runCatching {
            val notification = updateCustomNotification(mediaSession)
            startForeground(notification.notificationId, notification.notification)
        }.onFailure {
            // The subsequent focus request is still worth trying. On Android 15+ a failed
            // foreground promotion is visible here instead of becoming a permanent dead player.
            Timber.w(it, "Could not promote playback service before audio-focus request (%s)", reason)
        }
    }

    private fun keepPlaybackServiceStarted() {
        runCatching {
            startService(Intent(this, PlayerServiceModern::class.java))
        }.onFailure {
            Timber.w(it, "Could not keep playback service started")
        }
    }

    @Suppress("DEPRECATION")
    private fun requestPlaybackAudioFocus(reason: String, scheduleRetry: Boolean = true): Boolean {
        if (!isHandleAudioFocusEnabled() || casting.value) return true
        if (!isServiceReady || !::player.isInitialized) return false
        audioFocusAbandonGeneration++
        if (audioFocusGranted) return true

        val manager = audioManager ?: (getSystemService(AUDIO_SERVICE) as AudioManager).also {
            audioManager = it
        }
        ensureForegroundForAudioFocus(reason)
        preparePlaybackAudioFocusRequest()

        val result = if (isAtLeastAndroid8) {
            val request = audioFocusRequest ?: return false
            manager.requestAudioFocus(request)
        } else {
            manager.requestAudioFocus(
                this,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
        }

        when (result) {
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> {
                audioFocusGranted = true
                pendingPlayAfterFocusGain = false
                audioFocusRetryScheduled = false
                Timber.d("Audio focus granted for %s", reason)
                return true
            }

            AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> {
                pendingPlayAfterFocusGain = true
                Timber.d("Audio focus delayed for %s", reason)
            }

            else -> {
                pendingPlayAfterFocusGain = true
                Timber.w("Audio focus request failed for %s", reason)
                if (scheduleRetry) schedulePlaybackAudioFocusRetry(reason)
            }
        }
        return false
    }

    private fun schedulePlaybackAudioFocusRetry(reason: String) {
        if (audioFocusRetryScheduled) return
        audioFocusRetryScheduled = true
        handler.postDelayed({
            audioFocusRetryScheduled = false
            if (!isServiceReady || !pendingPlayAfterFocusGain || casting.value) return@postDelayed
            if (requestPlaybackAudioFocus("$reason retry", scheduleRetry = false)) {
                resumePlaybackAfterAudioFocus("$reason retry")
            }
        }, 400L)
    }

    private fun clearPendingAudioFocusResume(reason: String) {
        if (pendingPlayAfterFocusGain || resumeAfterTransientFocusGain) {
            Timber.d("Clearing pending audio-focus resume: %s", reason)
        }
        pendingPlayAfterFocusGain = false
        resumeAfterTransientFocusGain = false
        audioFocusRetryScheduled = false
    }

    private fun restoreVolumeAfterAudioFocus() {
        val restoredVolume = if (isDuckedForAudioFocus) {
            volumeBeforeDuck
        } else {
            player.getGlobalVolume()
        }.coerceIn(0f, 1f)
        player.volume = restoredVolume
        isDuckedForAudioFocus = false
    }

    private fun pauseImmediatelyForAudioFocus(reason: String) {
        cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
        restoreVolumeAfterAudioFocus()
        if (player.isPlaying || player.playWhenReady || player.playbackState == Player.STATE_BUFFERING) {
            runCatching { player.pause() }
                .onFailure { Timber.e(it, "Could not pause after audio-focus %s", reason) }
        }
    }

    private fun resumePlaybackAfterAudioFocus(reason: String) {
        if (!isServiceReady || casting.value || player.currentMediaItem == null) return
        restoreVolumeAfterAudioFocus()
        runCatching {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
            startCrossfadeMonitor()
        }.onFailure {
            Timber.e(it, "Could not resume after audio-focus %s", reason)
        }
    }

    private fun schedulePlaybackAudioFocusAbandon(reason: String, delayMs: Long = 0L) {
        if (!isHandleAudioFocusEnabled() || casting.value) return
        val generation = ++audioFocusAbandonGeneration
        handler.postDelayed({
            if (generation != audioFocusAbandonGeneration || !isServiceReady) return@postDelayed
            if (!player.isPlaying && !player.playWhenReady) {
                abandonPlaybackAudioFocus(reason)
            }
        }, delayMs.coerceAtLeast(0L))
    }

    @Suppress("DEPRECATION")
    private fun abandonPlaybackAudioFocus(reason: String, clearRequest: Boolean = false) {
        val manager = audioManager
        if (isAtLeastAndroid8) {
            audioFocusRequest?.let { request ->
                runCatching { manager?.abandonAudioFocusRequest(request) }
            }
        } else {
            runCatching { manager?.abandonAudioFocus(this) }
        }
        if (clearRequest) audioFocusRequest = null
        audioFocusGranted = false
        clearPendingAudioFocusResume(reason)
        Timber.d("Audio focus abandoned: %s", reason)
    }

    override fun onAudioFocusChange(focusChange: Int) {
        if (!isServiceReady || casting.value) return
        Timber.d("PlayerServiceModern.onAudioFocusChange=%s", focusChange)

        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                Timber.w("Audio focus lost permanently")
                audioFocusGranted = false
                clearPendingAudioFocusResume("permanent focus loss")
                pauseImmediatelyForAudioFocus("loss")
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                Timber.d("Audio focus lost transiently")
                audioFocusGranted = false
                resumeAfterTransientFocusGain = player.isPlaying || player.playWhenReady
                pauseImmediatelyForAudioFocus("transient loss")
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                Timber.d("Audio focus duck requested")
                cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
                if (!isDuckedForAudioFocus) {
                    volumeBeforeDuck = player.volume.coerceIn(0f, 1f)
                    player.volume = (volumeBeforeDuck * 0.3f).coerceAtLeast(0.05f)
                    isDuckedForAudioFocus = true
                }
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                val shouldResume = resumeAfterTransientFocusGain || pendingPlayAfterFocusGain
                Timber.d("Audio focus regained; resume=%s", shouldResume)
                audioFocusGranted = true
                pendingPlayAfterFocusGain = false
                resumeAfterTransientFocusGain = false
                audioFocusRetryScheduled = false
                restoreVolumeAfterAudioFocus()
                if (shouldResume) resumePlaybackAfterAudioFocus("gain")
            }
        }
    }

private fun acquirePlaybackWakeLock() {
    if (!isServiceReady) return
    wakeLockManager.acquire()
}

private fun releasePlaybackWakeLock() {
    wakeLockManager.release()
}

private fun shouldHoldPlaybackWakeLock(): Boolean {
    if (!isServiceReady) return false
    fun Player.shouldHoldWakeLock(): Boolean =
        isPlaying ||
            (playWhenReady && (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING))

    return player.shouldHoldWakeLock() ||
        crossfadePlayer?.shouldHoldWakeLock() == true
}

private fun syncPlaybackWakeLockState() {
    if (shouldHoldPlaybackWakeLock()) {
        acquirePlaybackWakeLock()
    } else {
        releasePlaybackWakeLock()
    }
}

    private fun updateCrossfadePreferences() {
        applyCrossfadePreferences(
            enabled = preferences.getBoolean(crossfadeEnabledKey, true),
            durationSeconds = preferences.getInt(crossfadeDurationSecondsKey, 21)
        )
    }

    fun applyCrossfadePreferences(enabled: Boolean, durationSeconds: Int) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            handler.post { applyCrossfadePreferences(enabled, durationSeconds) }
            return
        }

        isCrossfadeEnabled = enabled
        crossfadeDurationMs = durationSeconds.coerceIn(5, 27) * 1000L

        if (isCrossfadeEnabled) {
            _crossfadeState.value = CrossfadeState(CrossfadePhase.IDLE)
            startCrossfadeMonitor()
            runCatching { tickCrossfade() }
        } else {
            cancelCrossfade(releasePlayer = true, phase = CrossfadePhase.DISABLED)
        }
    }

    private fun ensureCrossfadePlayer(): ExoPlayer {
        return crossfadePlayer ?: PlayerInitializer.createPlayers(
            context = this,
            mediaSourceFactory = sharedMediaSourceFactory,
            renderersFactory = sharedRenderersFactory,
        ).player.apply {
            volume = 0f
            playWhenReady = false
            repeatMode = Player.REPEAT_MODE_OFF
            skipSilenceEnabled = preferences.getBoolean(skipSilenceKey, false)
            runCatching {
                player.audioSessionId.takeIf { it > 0 }?.let(::setAudioSessionId)
            }.onFailure {
                Timber.w(it, "Crossfade deck could not share the active audio session")
            }
            playbackParameters = PlaybackParameters(
                preferences.getFloat(playbackSpeedKey, 1f),
                preferences.getFloat(playbackPitchKey, 1f)
            )
            setWakeMode(C.WAKE_MODE_NONE)
        }.also {
            crossfadePlayer = it
        }
    }

    private fun createSessionForwardingPlayer(delegate: ExoPlayer): ForwardingPlayer =
        object : ForwardingPlayer(delegate) {
            override fun seekToPrevious() {
                binder.playPreviousOrReplay()
            }

            override fun seekToPreviousMediaItem() {
                binder.playPreviousOrReplay()
            }

            override fun play() {
                if (casting.value || requestPlaybackAudioFocus("media-session")) {
                    super.play()
                }
            }

            override fun pause() {
                clearPendingAudioFocusResume("media-session pause")
                super.pause()
                schedulePlaybackAudioFocusAbandon("media-session pause")
            }

            override fun stop() {
                clearPendingAudioFocusResume("media-session stop")
                super.stop()
                schedulePlaybackAudioFocusAbandon("media-session stop")
            }

            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands()
                    .buildUpon()
                    .addAllCommands()
                    .build()
            }

            override fun getBufferedPercentage(): Int {
                return runCatching { super.getBufferedPercentage().coerceIn(0, 100) }
                    .getOrDefault(0)
            }
        }
    private fun startCrossfadeMonitor() {
        if (crossfadeMonitorJob?.isActive == true) return
        crossfadeMonitorJob = coroutineScope.launch(Dispatchers.Main.immediate) {
            while (isCrossfadeEnabled) {
                if (isServiceReady) {
                    runCatching { tickCrossfade() }
                        .onFailure { Timber.w(it, "Crossfade tick failed") }
                }
                // Crossfade only needs close polling near the transition. Most of a track can
                // sleep for two seconds, and a paused/screen-off player can sleep longer.
                val monitorDelayMs = if (!player.isPlaying || !player.playWhenReady) {
                    5_000L
                } else {
                    val durationMs = player.duration
                    val remainingMs = durationMs - player.currentPosition.coerceAtLeast(0L)
                    val closeToTransition =
                        durationMs > 0L &&
                            durationMs != C.TIME_UNSET &&
                            remainingMs <= crossfadeDurationMs + 5_000L
                    if (closeToTransition) 250L else 2_000L
                }
                delay(monitorDelayMs)
            }
        }
    }

    @MainThread
    private fun tickCrossfade() {
        if (casting.value || castBusy.value || !isCrossfadeEnabled || !isServiceReady || crossfadeJob?.isActive == true) return
        if (!player.isPlaying || !player.playWhenReady) return
        if (player.repeatMode == Player.REPEAT_MODE_ONE) {
            cancelPreparedCrossfade()
            return
        }

        val currentItem = player.currentMediaItem ?: return
        if (!isCrossfadeEligibleItem(currentItem)) {
            cancelPreparedCrossfade()
            return
        }

        val duration = player.duration
        val position = player.currentPosition.coerceAtLeast(0L)
        if (duration <= 0L || duration == C.TIME_UNSET) {
            cancelPreparedCrossfade()
            return
        }
        if (duration < crossfadeDurationMs * 2L + 5_000L) {
            cancelPreparedCrossfade()
            return
        }

        val nextIndex = player.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET || nextIndex !in 0 until player.mediaItemCount) {
            cancelPreparedCrossfade()
            return
        }
        val nextItem = runCatching { player.getMediaItemAt(nextIndex) }.getOrNull()
        if (nextItem == null || !isCrossfadeEligibleItem(nextItem)) {
            cancelPreparedCrossfade()
            return
        }

        val remainingMs = (duration - position).coerceAtLeast(0L)
        // A percentage threshold prepares a second decoder far too early for long tracks.
        // Keep a bounded lead time to warm the next song without holding two decks for minutes.
        if (remainingMs <= crossfadeDurationMs + 20_000L) {
            prepareCrossfadeTarget(nextIndex)
        }

        if (remainingMs <= crossfadeDurationMs + 300L && crossfadeTargetIndex == nextIndex) {
            val incomingPlayer = crossfadePlayer
            val requiredBufferMs = (crossfadeDurationMs + 2_000L).coerceIn(4_000L, 12_000L)
            val incomingReady =
                incomingPlayer != null &&
                    incomingPlayer.currentMediaItem?.mediaId == nextItem.mediaId &&
                    incomingPlayer.playbackState == Player.STATE_READY &&
                    incomingPlayer.totalBufferedDuration.coerceAtLeast(0L) >= requiredBufferMs
            if (incomingReady) {
                startCrossfade(nextIndex)
            }
        }
    }

    private fun isCrossfadeEligibleItem(mediaItem: MediaItem): Boolean {
        if (mediaItem.isOnlineRadio) return false
        if (mediaItem.mediaMetadata.extras?.getBoolean("isVideo") == true) return false
        if (!mediaItem.isPlayable()) return false
        return mediaItem.mediaId.isNotBlank()
    }

    private fun isCrossfadeTargetAvailableOffline(mediaItem: MediaItem): Boolean {
        if (mediaItem.isLocal) return true
        val cacheKey = mediaItem.playbackVideoIdOrNull()
            ?: mediaItem.mediaId.takeIf { it.isNotBlank() }
            ?: return false

        if (MyDownloadHelper.isDownloadCached(cacheKey)) return true

        val hasDownloadSpan = runCatching {
            this::downloadCache.isInitialized && downloadCache.getCachedSpans(cacheKey).isNotEmpty()
        }.getOrDefault(false)
        if (hasDownloadSpan) return true

        return runCatching {
            this::cache.isInitialized && cache.getCachedSpans(cacheKey).isNotEmpty()
        }.getOrDefault(false)
    }

    @MainThread
    private fun prepareCrossfadeTarget(nextIndex: Int) {
        val queueItem = runCatching { player.getMediaItemAt(nextIndex) }.getOrNull() ?: return
        if (!isCrossfadeEligibleItem(queueItem)) {
            cancelPreparedCrossfade()
            return
        }
        val targetId = queueItem.mediaId
        val existingIncomingPlayer = crossfadePlayer
        if (
            crossfadeTargetIndex == nextIndex &&
            crossfadeTargetMediaId == targetId &&
            existingIncomingPlayer != null &&
            existingIncomingPlayer.playbackState != Player.STATE_IDLE
        ) {
            _crossfadeState.value = _crossfadeState.value.copy(
                phase = if (existingIncomingPlayer.playbackState == Player.STATE_READY) {
                    CrossfadePhase.READY
                } else {
                    CrossfadePhase.PREPARING
                },
                outgoingItem = player.currentMediaItem,
                incomingItem = crossfadeTargetItem
            )
            return
        }

        val queueSnapshot = (0 until player.mediaItemCount).map { index ->
            val item = player.getMediaItemAt(index)
            item.cleaned.buildUpon()
                .setUri(
                    sanitizePlaybackUri(
                        item.localConfiguration?.uri?.toString()
                            ?.takeIf { it.isNotBlank() }
                            ?: item.mediaId
                    )
                )
                .apply {
                    val cacheKey = item.playbackVideoIdOrNull()
                        ?: item.mediaId.takeIf { it.isNotBlank() && !item.isLocal }
                    if (!cacheKey.isNullOrBlank()) setCustomCacheKey(cacheKey)
                }
                .build()
        }
        val safeItem = queueSnapshot[nextIndex]

        val networkAvailable = isNetworkConnected(this)
        if (!networkAvailable && !isCrossfadeTargetAvailableOffline(safeItem)) {
            Timber.d("Crossfade standby skipped offline uncached target mediaId=%s", targetId)
            cancelPreparedCrossfade()
            return
        }

        val incomingPlayer = ensureCrossfadePlayer()
        crossfadeTargetIndex = nextIndex
        crossfadeTargetMediaId = targetId
        crossfadeTargetItem = safeItem
        incomingPlayer.stop()
        incomingPlayer.clearMediaItems()
        incomingPlayer.volume = 0f
        incomingPlayer.playWhenReady = false
        incomingPlayer.playbackParameters = player.playbackParameters
        incomingPlayer.repeatMode = player.repeatMode
        incomingPlayer.shuffleModeEnabled = player.shuffleModeEnabled
        incomingPlayer.setWakeMode(
            if (networkAvailable) C.WAKE_MODE_NETWORK else C.WAKE_MODE_LOCAL
        )
        incomingPlayer.setMediaItems(queueSnapshot, nextIndex, 0L)
        incomingPlayer.prepare()
        _crossfadeState.value = CrossfadeState(
            phase = CrossfadePhase.PREPARING,
            outgoingItem = player.currentMediaItem,
            incomingItem = safeItem
        )
    }

    @MainThread
    private fun startCrossfade(nextIndex: Int) {
        val incomingPlayer = ensureCrossfadePlayer()
        val incomingItem = crossfadeTargetItem ?: runCatching { player.getMediaItemAt(nextIndex) }.getOrNull() ?: return
        val outgoingItem = player.currentMediaItem ?: return
        val liveIncomingId = runCatching { player.getMediaItemAt(nextIndex).mediaId }.getOrNull()
        if (
            crossfadeJob?.isActive == true ||
            crossfadeTargetIndex != nextIndex ||
            crossfadeTargetMediaId != incomingItem.mediaId ||
            liveIncomingId != incomingItem.mediaId
        ) return

        crossfadeJob = coroutineScope.launch(Dispatchers.Main.immediate) {
            val masterVolume = preferences
                .getFloat(playbackVolumeKey, player.getGlobalVolume().coerceIn(0f, 1f))
                .coerceIn(0f, 1f)
            val expectedOutgoingId = outgoingItem.mediaId
            val expectedIncomingId = incomingItem.mediaId
            val incomingFloorGain = 0.02f
            val requiredBufferMs = (crossfadeDurationMs + 2_000L).coerceIn(4_000L, 12_000L)

            // Never hold the end of the outgoing song while a resolver is still working.
            // If the standby deck missed its preparation window, normal gapless playback owns
            // the transition. The resolver remains shared and can be reused by that main deck.
            if (
                !isServiceReady ||
                incomingPlayer.currentMediaItem?.mediaId != expectedIncomingId ||
                incomingPlayer.playbackState != Player.STATE_READY ||
                incomingPlayer.totalBufferedDuration.coerceAtLeast(0L) < requiredBufferMs
            ) {
                Timber.d("Crossfade bypassed because incoming deck is not fully buffered: %s", expectedIncomingId)
                return@launch
            }

            runCatching {
                if (!isServiceReady || incomingPlayer.currentMediaItem?.mediaId != expectedIncomingId) {
                    error("Crossfade incoming deck lost target")
                }

                val remainingAtStartMs = (player.duration - player.currentPosition.coerceAtLeast(0L))
                    .takeIf { it > 0L && it != C.TIME_UNSET }
                    ?: crossfadeDurationMs
                val effectiveFadeDurationMs = (remainingAtStartMs - 300L)
                    .coerceAtMost(crossfadeDurationMs)
                    .coerceAtLeast(1_000L)

                crossfadePlaybackRequested = player.playWhenReady || player.isPlaying
                incomingPlayer.volume = masterVolume * incomingFloorGain
                incomingPlayer.playWhenReady = crossfadePlaybackRequested
                incomingPlayer.playbackParameters = player.playbackParameters
                if (crossfadePlaybackRequested) {
                    incomingPlayer.play()
                }

                val startedAt = SystemClock.elapsedRealtime()
                while (isServiceReady && isCrossfadeEnabled) {
                    val activeMediaId = player.currentMediaItem?.mediaId
                    val activeIndex = player.currentMediaItemIndex
                    if (activeMediaId != expectedOutgoingId) {
                        val expectedAutoHandoff =
                            activeMediaId == expectedIncomingId &&
                                activeIndex == nextIndex
                        if (expectedAutoHandoff) {
                            Timber.d(
                                "Crossfade accepting automatic handoff outgoing=%s incoming=%s index=%d",
                                expectedOutgoingId,
                                expectedIncomingId,
                                nextIndex
                            )
                            break
                        }
                        error("Crossfade outgoing item changed")
                    }
                    if (incomingPlayer.currentMediaItem?.mediaId != expectedIncomingId) error("Crossfade incoming item changed")
                    incomingPlayer.playerError?.let {
                        throw IllegalStateException("Crossfade incoming player failed", it)
                    }
                    if (
                        incomingPlayer.playbackState == Player.STATE_IDLE ||
                        incomingPlayer.playbackState == Player.STATE_ENDED
                    ) {
                        error("Crossfade incoming player stopped unexpectedly")
                    }
                    if (crossfadePlaybackRequested && !incomingPlayer.playWhenReady) incomingPlayer.playWhenReady = true

                    val progress = ((SystemClock.elapsedRealtime() - startedAt).toFloat() / effectiveFadeDurationMs)
                        .coerceIn(0f, 1f)
                    val angle = progress.toDouble() * Math.PI / 2.0
                    val outgoingGain = cos(angle).toFloat()
                    val rawIncomingGain = sin(angle).toFloat()
                    val incomingGain = rawIncomingGain.coerceAtLeast(incomingFloorGain)
                    val previousCrossfadeState = _crossfadeState.value
                    val sampledIncomingPositionMs = incomingPlayer.currentPosition.coerceAtLeast(0L)
                    val stableIncomingPositionMs = sampledIncomingPositionMs.takeIf { it > 0L }
                        ?: previousCrossfadeState.incomingPositionMs.takeIf { it > 0L }
                        ?: 0L
                    val stableIncomingDurationMs = incomingPlayer.duration
                        .takeIf { it > 0L && it != C.TIME_UNSET }
                        ?: previousCrossfadeState.incomingDurationMs.takeIf { it > 0L }
                        ?: 0L
                    // The MediaSession still owns the outgoing deck during the overlap.
                    // Keep its metadata as the one visible song until the prepared deck
                    // actually becomes the session player at handoff.
                    val displayOwner = CrossfadeDisplayOwner.OUTGOING

                    player.volume = masterVolume * outgoingGain
                    incomingPlayer.volume = masterVolume * incomingGain
                    _crossfadeState.value = CrossfadeState(
                        phase = CrossfadePhase.FADING,
                        outgoingItem = outgoingItem,
                        incomingItem = incomingItem,
                        outgoingPositionMs = player.currentPosition.coerceAtLeast(0L),
                        outgoingDurationMs = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L,
                        incomingPositionMs = stableIncomingPositionMs,
                        incomingDurationMs = stableIncomingDurationMs,
                        progress = progress,
                        outgoingGain = outgoingGain,
                        incomingGain = incomingGain,
                        displayOwner = displayOwner
                    )
                    if (progress >= 1f) break
                    delay(25L)
                }

                if (!isServiceReady || !isCrossfadeEnabled) error("Crossfade cancelled")
                commitCrossfade(nextIndex, masterVolume)
            }.onFailure {
                if (it !is CancellationException) {
                    Timber.w(it, "Crossfade failed; returning to normal playback")
                    cancelCrossfade(phase = CrossfadePhase.IDLE)
                }
            }
        }
    }

    @MainThread
    private suspend fun commitCrossfade(targetIndex: Int, masterVolume: Float) {
        val outgoingPlayer = player
        val incomingPlayer = crossfadePlayer
        val targetMediaId = crossfadeTargetMediaId
        val incomingItem = crossfadeTargetItem
        if (
            !isServiceReady ||
            incomingPlayer == null ||
            incomingItem == null ||
            targetMediaId == null ||
            targetIndex !in 0 until outgoingPlayer.mediaItemCount ||
            targetIndex !in 0 until incomingPlayer.mediaItemCount ||
            outgoingPlayer.getMediaItemAt(targetIndex).mediaId != targetMediaId ||
            incomingPlayer.currentMediaItemIndex != targetIndex ||
            incomingPlayer.currentMediaItem?.mediaId != targetMediaId ||
            incomingPlayer.playbackState != Player.STATE_READY
        ) {
            cancelCrossfade(
                phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED
            )
            return
        }

        crossfadeHandoffInProgress = true
        val lastCrossfadeState = _crossfadeState.value
        val outgoingDisplayItem = lastCrossfadeState.outgoingItem
        val handoffPositionMs = incomingPlayer.currentPosition.coerceAtLeast(0L)
            .takeIf { it > 0L }
            ?: lastCrossfadeState.incomingPositionMs.takeIf { it > 0L }
            ?: 0L
        val handoffDurationMs = incomingPlayer.duration
            .takeIf { it > 0L && it != C.TIME_UNSET }
            ?: lastCrossfadeState.incomingDurationMs.takeIf { it > 0L }
            ?: 0L
        val shouldContinuePlayback =
            crossfadePlaybackRequested ||
                incomingPlayer.playWhenReady ||
                incomingPlayer.isPlaying ||
                outgoingPlayer.playWhenReady
        val displayStateBeforePromotion = _crossfadeState.value
        var promoted = false

        runCatching {
            incomingPlayer.repeatMode = outgoingPlayer.repeatMode
            incomingPlayer.shuffleModeEnabled = outgoingPlayer.shuffleModeEnabled
            incomingPlayer.skipSilenceEnabled = outgoingPlayer.skipSilenceEnabled
            incomingPlayer.playbackParameters = outgoingPlayer.playbackParameters
            incomingPlayer.setWakeMode(C.WAKE_MODE_NETWORK)
            incomingPlayer.volume = masterVolume
            incomingPlayer.setGlobalVolume(masterVolume)
            incomingPlayer.playWhenReady = shouldContinuePlayback
            if (shouldContinuePlayback && !incomingPlayer.isPlaying) {
                incomingPlayer.play()
            }

            outgoingPlayer.volume = 0f

            // Promote the already-playing deck. Seeking the old deck into this item would
            // decode Song B a second time and causes the audible repeat at the handoff.
            // Media3 can synchronously rebuild its notification during setPlayer(). Its
            // provider must see the incoming item at that instant, not the old deck.
            _crossfadeState.value = CrossfadeState(
                phase = CrossfadePhase.HANDOFF,
                outgoingItem = outgoingDisplayItem,
                incomingItem = incomingItem,
                incomingPositionMs = handoffPositionMs,
                incomingDurationMs = handoffDurationMs,
                progress = 1f,
                outgoingGain = 0f,
                incomingGain = 1f,
                displayOwner = CrossfadeDisplayOwner.INCOMING,
            )
            mediaSession.setPlayer(createSessionForwardingPlayer(incomingPlayer))
            sessionPlayer = incomingPlayer
            player = incomingPlayer
            crossfadePlayer = outgoingPlayer

            outgoingPlayer.removeListener(sleepTimer)
            outgoingPlayer.removeListener(this@PlayerServiceModern)
            outgoingPlayer.removeAnalyticsListener(playbackStatsListener)
            sleepTimer.player = incomingPlayer
            incomingPlayer.addListener(sleepTimer)
            incomingPlayer.addListener(this@PlayerServiceModern)
            incomingPlayer.addAnalyticsListener(playbackStatsListener)

            promoted = true
            Timber.d(
                "Crossfade promoted prepared deck mediaId=%s index=%d positionMs=%d",
                targetMediaId,
                targetIndex,
                incomingPlayer.currentPosition
            )
        }.onFailure {
            Timber.w(it, "Crossfade handoff failed")
        }

        if (!promoted) {
            _crossfadeState.value = displayStateBeforePromotion
            incomingPlayer.volume = 0f
            incomingPlayer.playWhenReady = false
            runCatching { incomingPlayer.pause() }
            outgoingPlayer.volume = masterVolume
            outgoingPlayer.setGlobalVolume(masterVolume)
            if (shouldContinuePlayback) {
                outgoingPlayer.playWhenReady = true
                runCatching { outgoingPlayer.play() }
            }
            crossfadeHandoffInProgress = false
            cancelCrossfade(
                phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED
            )
            return
        }

        lastCompletedTransition = outgoingDisplayItem
            ?.takeUnless { it.isOnlineRadio }
            ?.let { incomingItem.mediaId to it }
        outgoingDisplayItem?.let(::rememberCompletedQueueItem)

        _crossfadeState.value = CrossfadeState(
            phase = CrossfadePhase.HANDOFF,
            outgoingItem = outgoingDisplayItem,
            incomingItem = incomingItem,
            incomingPositionMs = handoffPositionMs,
            incomingDurationMs = handoffDurationMs,
            progress = 1f,
            outgoingGain = 0f,
            incomingGain = 1f,
            displayOwner = CrossfadeDisplayOwner.INCOMING
        )

        runCatching {
            publishCrossfadeDisplayItem(
                incomingPlayer.currentMediaItem ?: incomingItem,
                forceRefresh = true,
            )
            // setPlayer() may request a notification while the crossfade still owns the
            // outgoing metadata. A custom-layout update alone does not invalidate the
            // Android notification title, so publish the promoted item explicitly.
            notificationManager?.notify(
                NotificationId,
                updateCustomNotification(mediaSession).notification,
            )
        }.onFailure {
            Timber.w(it, "Crossfade post-promotion metadata refresh failed")
        }

        outgoingPlayer.runCatching {
            pause()
            stop()
            clearMediaItems()
            volume = 0f
            playWhenReady = false
            setWakeMode(C.WAKE_MODE_NONE)
        }.onFailure {
            Timber.w(it, "Crossfade outgoing deck cleanup failed")
        }

        val committedPositionMs = incomingPlayer.currentPosition.coerceAtLeast(0L)
            .takeIf { it > 0L }
            ?: handoffPositionMs
        val committedDurationMs = incomingPlayer.duration
            .takeIf { it > 0L && it != C.TIME_UNSET }
            ?: handoffDurationMs
        crossfadeHandoffInProgress = false
        crossfadeJob = null
        crossfadeTargetIndex = C.INDEX_UNSET
        crossfadeTargetMediaId = null
        crossfadeTargetItem = null
        crossfadePlaybackRequested = false
        _crossfadeState.value = CrossfadeState(
            phase = CrossfadePhase.HANDOFF,
            outgoingItem = outgoingDisplayItem,
            incomingItem = incomingItem,
            incomingPositionMs = committedPositionMs,
            incomingDurationMs = committedDurationMs,
            progress = 1f,
            outgoingGain = 0f,
            incomingGain = 1f,
            displayOwner = CrossfadeDisplayOwner.INCOMING
        )

        // Crossfade gain is temporary per deck. Once the prepared deck becomes the
        // session player it must always return to the user configured playback volume.
        incomingPlayer.volume = masterVolume
        incomingPlayer.setGlobalVolume(masterVolume)

        // Keep seek bars on the promoted deck until collectors observe its live clock.
        val committedMediaId = incomingItem.mediaId
        coroutineScope.launch(Dispatchers.Main.immediate) {
            delay(250L)
            if (
                player !== incomingPlayer ||
                player.currentMediaItem?.mediaId != committedMediaId
            ) return@launch

            val completedMediaId = outgoingDisplayItem?.mediaId
            val completedIndex = incomingPlayer.previousMediaItemIndex.takeIf { index ->
                completedMediaId != null &&
                    index in 0 until incomingPlayer.mediaItemCount &&
                    index != incomingPlayer.currentMediaItemIndex &&
                    incomingPlayer.getMediaItemAt(index).mediaId == completedMediaId
            }
            if (completedIndex != null) {
                incomingPlayer.removeMediaItem(completedIndex)
                Timber.d("Removed crossfaded completed queue item mediaId=%s", completedMediaId)
            }

            // Timeline/listener work during promotion must not leave the active deck at
            // the last reduced fade gain or make that gain the next fade baseline.
            incomingPlayer.volume = masterVolume
            incomingPlayer.setGlobalVolume(masterVolume)

            val state = _crossfadeState.value
            if (
                state.phase == CrossfadePhase.HANDOFF &&
                state.incomingItem?.mediaId == committedMediaId &&
                player.currentMediaItem?.mediaId == committedMediaId
            ) {
                _crossfadeState.value = CrossfadeState(CrossfadePhase.IDLE)
                tickCrossfade()
            }
        }
    }
    @MainThread
    private fun cancelPreparedCrossfade() {
        if (crossfadeJob?.isActive == true) return
        if (crossfadeTargetIndex == C.INDEX_UNSET && _crossfadeState.value.phase == CrossfadePhase.IDLE) return
        crossfadePlayer?.runCatching {
            stop()
            clearMediaItems()
            volume = 0f
            playWhenReady = false
            setWakeMode(C.WAKE_MODE_NONE)
        }
        crossfadeTargetIndex = C.INDEX_UNSET
        crossfadeTargetMediaId = null
        crossfadeTargetItem = null
        crossfadePlaybackRequested = false
        _crossfadeState.value = CrossfadeState(if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
    }

    @MainThread
    private fun cancelCrossfade(
        releasePlayer: Boolean = false,
        phase: CrossfadePhase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED
    ) {
        crossfadeJob?.cancel()
        crossfadeJob = null
        crossfadeMonitorJob?.takeIf { releasePlayer }?.cancel()
        if (releasePlayer) crossfadeMonitorJob = null

        if (::player.isInitialized && isServiceReady) {
            val masterVolume = preferences
                .getFloat(playbackVolumeKey, player.getGlobalVolume().coerceIn(0f, 1f))
                .coerceIn(0f, 1f)
            player.volume = masterVolume
            player.setGlobalVolume(masterVolume)
        }

        crossfadePlayer?.runCatching {
            stop()
            clearMediaItems()
            volume = 0f
            playWhenReady = false
            setWakeMode(C.WAKE_MODE_NONE)
            if (releasePlayer) release()
        }
        if (releasePlayer) crossfadePlayer = null

        crossfadeTargetIndex = C.INDEX_UNSET
        crossfadeTargetMediaId = null
        crossfadeTargetItem = null
        crossfadeHandoffInProgress = false
        crossfadePlaybackRequested = false
        _crossfadeState.value = CrossfadeState(phase)
    }

    private fun configureMediaNotificationProvider() {
        val notificationType = preferences.getEnum(notificationTypeKey, NotificationType.Default)
        val notificationColorMode = preferences.getEnum(
            notificationColorModeKey,
            NotificationColorMode.Automatic,
        )
        if (notificationType == NotificationType.Default &&
            notificationColorMode == NotificationColorMode.Automatic
        ) {
            setMediaNotificationProvider(
                CustomMediaNotificationProvider(this).apply {
                    setSmallIcon(R.drawable.ic_launcher_monochrome)
                }
            )
        } else {
            setMediaNotificationProvider(object : MediaNotification.Provider {
                override fun createNotification(
                    mediaSession: MediaSession,
                    customLayout: ImmutableList<CommandButton>,
                    actionFactory: MediaNotification.ActionFactory,
                    onNotificationChangedCallback: MediaNotification.Provider.Callback,
                ): MediaNotification = updateCustomNotification(mediaSession)

                override fun handleCustomCommand(
                    session: MediaSession,
                    action: String,
                    extras: Bundle,
                ): Boolean = false
            })
        }
    }

    override fun onSharedPreferenceChanged(
        sharedPreferences: SharedPreferences?,
        key: String?
    ) {
        if (!isServiceReady) return

        if (isLastFmSetupKey(key)) setupLastFmScrobbler()
        if (isLastFmRuntimeKey(key)) lastFmScrobbler?.onConfigurationChanged()

        when (key) {
            persistentQueueKey -> {
                sharedPreferences?.let {
                    isPersistentQueueEnabled =
                        it.getBoolean(key, isPersistentQueueEnabled)
                }
                updatePersistentQueueTicker()
                if (isPersistentQueueEnabled) maybeSavePlayerQueue()
            }

            volumeNormalizationKey, loudnessBaseGainKey -> maybeNormalizeVolume()

            resumePlaybackWhenDeviceConnectedKey ->
                maybeResumePlaybackWhenDeviceConnected()

            skipSilenceKey -> {
                sharedPreferences?.let {
                    val enabled = it.getBoolean(key, false)
                    player.skipSilenceEnabled = enabled
                    crossfadePlayer?.skipSilenceEnabled = enabled
                }
            }

            crossfadeEnabledKey, crossfadeDurationSecondsKey -> updateCrossfadePreferences()

            notificationTypeKey, notificationColorModeKey, notificationCustomColorKey -> {
                configureMediaNotificationProvider()
                updateDefaultNotification()
            }

            notificationPlayerFirstIconKey, notificationPlayerSecondIconKey ->
                updateDefaultNotification()

            enableWallpaperKey, wallpaperTypeKey -> {
                lastWallpaperArtworkKey = null
                if (::bitmapProvider.isInitialized) {
                    val artworkUri = displayedMediaItem()?.mediaMetadata?.artworkUri
                    if (artworkUri == null || bitmapProvider.lastBitmap != null) {
                        updateWallpaper(artworkUri, bitmapProvider.bitmap)
                    }
                }
            }

            queueLoopTypeKey -> {
                player.repeatMode =
                    sharedPreferences?.getEnum(queueLoopTypeKey, QueueLoopType.Default)?.type
                        ?: QueueLoopType.Default.type
            }

            bassboostLevelKey, bassboostEnabledKey -> maybeBassBoost()
            audioReverbPresetKey -> maybeReverb()

            isDiscordPresenceEnabledKey -> {
                val enabled = sharedPreferences?.getBoolean(key, false) == true
                if (!enabled) {
                    discordPresenceManager?.onStop()
                    discordPresenceManager = null
                } else if (discordPresenceManager == null) {
                    val token = encryptedPreferences.getString(discordPersonalAccessTokenKey, "")
                    if (!token.isNullOrEmpty()) {
                        discordPresenceManager = DiscordPresenceManager(
                            context = this,
                            getToken = { encryptedPreferences.getString(discordPersonalAccessTokenKey, "") },
                        )
                    }
                }
            }
        }
    }

    private var pausedByZeroVolume = false
    override fun onAudioVolumeChanged(currentVolume: Int, maxVolume: Int) {
        if (!isServiceReady) return
        if (preferences.getBoolean(isPauseOnVolumeZeroEnabledKey, false)) {
            if (player.isPlaying && currentVolume < 1) {
                binder.gracefulPause()
                pausedByZeroVolume = true
            } else if (pausedByZeroVolume && currentVolume >= 1) {
                binder.gracefulPlay()
                pausedByZeroVolume = false
            }
        }
    }

    override fun onAudioVolumeDirectionChanged(direction: Int) {}

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (!isServiceReady) return
        // Media3's previousMediaItemIndex can be unset after a playlist mutation. The
        // mirrored item is still the outgoing song here, before this callback publishes
        // the newly selected item below, so keep it as the fallback completion source.
        val outgoingItemBeforeTransition = currentMediaItem.value
            ?.takeIf { it.mediaId != mediaItem?.mediaId && !it.isOnlineRadio }
        if (!crossfadeHandoffInProgress) {
            cancelPreparedCrossfade()
        }
        currentSongRetryCount = 0
        cancelReplacementSearchIfStale(mediaItem?.mediaId)
        playbackRecoveryGeneration++
        streamValidationJob?.cancel()
        streamValidationJob = null
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
            consecutiveErrorSkipCount = 0
            // Removing a completed queue row can emit a playlist-changed callback
            // without changing the song. Preserve Previous until the song changes.
            if (lastCompletedTransition?.first != mediaItem?.mediaId) {
                lastCompletedTransition = null
            }
            if (playedHistoryCursor?.mediaId != mediaItem?.mediaId) {
                playedHistoryCursor = null
            }
        }
        val transitionMediaId = mediaItem?.mediaId
        val keepNetworkRecovery = waitingForNetwork.value &&
            !networkRecoveryMediaId.isNullOrBlank() &&
            transitionMediaId == networkRecoveryMediaId
        if (!keepNetworkRecovery) {
            waitingForNetwork.value = false
            resumeOnNetworkRestore = false
            pauseTriggeredByNetworkWait = false
            networkRecoveryMediaId = null
        }
        lastStreamRefreshMediaId = null
        lastStreamRefreshMs = 0L
        capturePlaybackSnapshot()
        lastFmScrobbler?.onTrackTransition(mediaItem, player.duration)
        lastFmScrobbler?.onPlayingStateChanged(
            isPlaying = player.isPlaying,
            mediaItem = mediaItem,
            duration = player.duration,
        )

        val expectedCrossfadeHandoff =
            (crossfadeHandoffInProgress || crossfadeJob?.isActive == true) &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                !transitionMediaId.isNullOrBlank() &&
                transitionMediaId == crossfadeTargetMediaId &&
                transitionMediaId == _crossfadeState.value.incomingItem?.mediaId

        if (expectedCrossfadeHandoff) {
            // The incoming item and artwork were already published at the audio crossover.
            // Do not run ordinary transition work here: it can normalize effects, start radio,
            // warm cache and reload notification artwork while the decks are being committed.
            currentMediaItem.update { mediaItem ?: _crossfadeState.value.incomingItem }
            Timber.d("Crossfade accepted expected MediaSession handoff mediaId=%s", transitionMediaId)
            return
        }

        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && mediaItem?.isOnlineRadio != true && !transitionMediaId.isNullOrBlank()) {
            val previousIndex = player.previousMediaItemIndex
            val completedItem = previousIndex
                .takeIf { it in 0 until player.mediaItemCount && it != player.currentMediaItemIndex }
                ?.let(player::getMediaItemAt)
                ?: outgoingItemBeforeTransition
            if (completedItem != null) {
                lastCompletedTransition = transitionMediaId to completedItem
                rememberCompletedQueueItem(completedItem)
                handler.post {
                    if (!isServiceReady || player.currentMediaItem?.mediaId != transitionMediaId) return@post
                    val livePreviousIndex = previousIndex.takeIf { index ->
                        index in 0 until player.mediaItemCount &&
                            player.getMediaItemAt(index).mediaId == completedItem.mediaId &&
                            index != player.currentMediaItemIndex
                    } ?: (0 until player.mediaItemCount).firstOrNull { index ->
                        index != player.currentMediaItemIndex &&
                            player.getMediaItemAt(index).mediaId == completedItem.mediaId
                    }
                    if (livePreviousIndex != null) {
                        player.removeMediaItem(livePreviousIndex)
                        Timber.d("Removed completed queue item mediaId=%s", completedItem.mediaId)
                    }
                }
            } else {
                lastCompletedTransition = null
            }
        } else if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
            lastCompletedTransition = null
        }

        val displayMediaItem = displayedMediaItem() ?: mediaItem
        currentMediaItem.update { displayMediaItem }
        maybeNormalizeVolume()
        loadFromRadio(reason)
        requestArtworkPlaybackSurfaceRefresh(displayMediaItem, minIntervalMs = 0L)
        warmCurrentSongCache(displayMediaItem)

        val now = System.currentTimeMillis()
        val presenceSnapshot = currentPresenceSnapshot()
        if (preferences.getBoolean(isDiscordPresenceEnabledKey, false)) {
            val token = encryptedPreferences.getString(discordPersonalAccessTokenKey, "")
            if (token?.isNotEmpty() == true) {
                discordPresenceManager?.onPlayingStateChanged(
                    presenceSnapshot.mediaItem ?: mediaItem,
                    presenceSnapshot.isPlaying,
                    presenceSnapshot.position,
                    presenceSnapshot.duration,
                    now
                )
            }
        }
    }

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        if (!isServiceReady) return
        if (pruningBlockedQueue) return
        if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
            // Also cover queues supplied by MediaSession/Android Auto and any direct
            // player insertion that bypasses the regular queue helpers.
            if ((BlockedArtists.entries.value.isNotEmpty() || BlockedArtists.songs.value.isNotEmpty()) &&
                (0 until player.mediaItemCount).any { index ->
                    BlockedArtists.blocksSong(player.getMediaItemAt(index).asSong)
                }) {
                binder.pruneBlockedQueue()
                return
            }
            val targetStillValid =
                crossfadeTargetIndex in 0 until player.mediaItemCount &&
                    player.getMediaItemAt(crossfadeTargetIndex).mediaId == crossfadeTargetMediaId
            if (!targetStillValid) cancelPreparedCrossfade()
            maybeSavePlayerQueue()
            if (player.playWhenReady) {
                loadFromRadio(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
            }
        }
    }

    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        if (!isServiceReady) return
        updateDefaultNotification()
        if (shuffleModeEnabled && !binder.isManuallyShuffled) {
            val shuffledIndices = IntArray(player.mediaItemCount) { it }
            shuffledIndices.shuffle()
            shuffledIndices[shuffledIndices.indexOf(player.currentMediaItemIndex)] = shuffledIndices[0]
            shuffledIndices[0] = player.currentMediaItemIndex
            player.setShuffleOrder(DefaultShuffleOrder(shuffledIndices, System.currentTimeMillis()))
        }
    }

 @UnstableApi
override fun onIsPlayingChanged(isPlaying: Boolean) {
    if (!isServiceReady) return
    if (!isPlaying && !crossfadeHandoffInProgress && crossfadeJob?.isActive != true) {
        cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
    }
    try {
        if (isPlaying) {
            acquirePlaybackWakeLock()
        } else {
            releasePlaybackWakeLock()
        }
    } catch (e: Exception) {
        Timber.e(e, "Error in onIsPlayingChanged")
    }
    
    val presenceSnapshot = currentPresenceSnapshot()
    val item = presenceSnapshot.mediaItem
    val now = System.currentTimeMillis()

    lastFmScrobbler?.onPlayingStateChanged(
        isPlaying = isPlaying,
        mediaItem = item ?: player.currentMediaItem,
        duration = presenceSnapshot.duration.takeIf { it > 0L } ?: player.duration,
    )

    if (preferences.getBoolean(isDiscordPresenceEnabledKey, false)) {
        val token = encryptedPreferences.getString(discordPersonalAccessTokenKey, "")
        if (token?.isNotEmpty() == true) {
            discordPresenceManager?.onPlayingStateChanged(
                item,
                presenceSnapshot.isPlaying,
                presenceSnapshot.position,
                presenceSnapshot.duration,
                now
            )
        }
    }

    requestPlaybackSurfaceRefresh(item)
}
    override fun onPlayerError(error: PlaybackException) {
        if (!isServiceReady) {
            Timber.e(error, "PlayerServiceModern onPlayerError before service ready")
            return
        }
        if (casting.value) {
            Timber.e(
                error,
                "PlayerServiceModern onPlayerError while casting mediaId=%s errorCode=%s",
                player.currentMediaItem?.mediaId,
                error.errorCodeName,
            )
            castError.value = R.string.cast_playback_failed
            requestPlaybackSurfaceRefresh(player.currentMediaItem)
            return
        }
        cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
        super.onPlayerError(error)

        val currentMediaId = player.currentMediaItem?.mediaId.orEmpty()
        if (player.currentMediaItem?.isOnlineRadio == true) {
            currentSongRetryCount = 0
            Timber.w(error, "Online radio stream failed for mediaId=%s; skipping YouTube recovery", currentMediaId)
            requestPlaybackSurfaceRefresh(player.currentMediaItem)
            return
        }
        val errorCauses = generateSequence(error as Throwable?) { it.cause }.toList()
        val deepestCause = errorCauses.lastOrNull()
        val invalidResponses = errorCauses
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
        val invalidResponseCodes = invalidResponses.map { it.responseCode }
        val rejectedUri = invalidResponses.firstOrNull()?.dataSpec?.uri
        val rejectedUrlExpired = invalidResponseCodes.any { it == 410 } ||
            rejectedUri?.isPlaybackStreamNearExpiry() == true
        val isInvalidResponse =
            invalidResponseCodes.isNotEmpty() ||
                errorCauses.any { it.javaClass.simpleName == "InvalidResponseCodeException" }
        val isUnexpectedStreamEnd = error.isUnexpectedStreamEnd()
        val isMalformedContainer = errorCauses.any { cause ->
            cause is ArrayIndexOutOfBoundsException &&
                cause.stackTrace.any { frame -> frame.className.startsWith("androidx.media3.extractor.") }
        } || error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
        val isRefreshableStreamFailure =
            isInvalidResponse ||
                isUnexpectedStreamEnd ||
                isMalformedContainer ||
                shouldRecoverCurrentSong(error, deepestCause) ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
        val shouldRefreshPlaybackResolver =
            invalidResponseCodes.any { it == 403 || it == 410 } || isMalformedContainer
        // An expired signature is a URL failure, not proof that its client is broken.
        val shouldRejectStreamClient = shouldRefreshPlaybackResolver && !rejectedUrlExpired
        val isPlayableFormatMissing = errorCauses.any { it is PlayableFormatNotFoundException }
        val isUnavailableFallback = errorCauses.any { cause ->
            cause.message?.contains("Piped session unavailable", ignoreCase = true) == true
        }
        val isNetworkUnavailable = error.isNetworkUnavailablePlaybackFailure()

        Timber.e(
            error,
            "PlayerServiceModern onPlayerError mediaId=%s retryCount=%d errorCode=%s errorName=%s rootCause=%s",
            currentMediaId,
            currentSongRetryCount,
            error.errorCode,
            error.errorCodeName,
            deepestCause?.javaClass?.simpleName
        )

        if (!isNetworkAvailable.value || !hasValidatedNetwork() || isNetworkUnavailable) {
            applyRecoveryDecision(
                PlaybackRecoveryHelper.Decision.WaitForNetwork(
                    mediaId = currentMediaId.ifBlank { player.currentMediaItem?.mediaId.orEmpty() },
                    positionMs = lastPlaybackPositionMs.takeIf { it > 0L }
                        ?: player.currentPosition.coerceAtLeast(0L),
                    message = "No internet. Will retry when connection returns.",
                    resumeWhenNetworkReturns = player.currentMediaItem != null
                )
            )
            return
        }

        val isDecoderIssue =
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                error.errorCodeName.contains("DECOD", ignoreCase = true) ||
                deepestCause?.javaClass?.simpleName?.contains("Codec", ignoreCase = true) == true

        if (isDecoderIssue) {
            Timber.w("Decoder failure for %s - skipping.", currentMediaId)
            skipOrPause("Codec error - skipping song.")
            return
        }

        // All primary clients have already failed when the final fallback reports no
        // Piped session. Refreshing the same URL cannot create a Piped session; try
        // a metadata-matched replacement instead of spending two more retries on it.
        if (isUnavailableFallback && currentMediaId.isNotBlank()) {
            attemptReplacementOrSkip(
                failedMediaId = currentMediaId,
                fallbackReason = "No playable source for this song."
            )
            return
        }

        if (currentMediaId.isNotBlank() && isRefreshableStreamFailure) {
            val failedSource = PlaybackSourceMonitor.status.value
                .takeIf { it.videoId == currentMediaId }
                ?.source
            // The next resolver may choose a different audio format. Invalidate the URL now;
            // discard a partial playback cache before retrying so two formats are not spliced.
            invalidateFormatCache(
                videoId = currentMediaId,
                markClientFailed = shouldRejectStreamClient,
                rejectedUri = rejectedUri,
            )
            pendingStreamRefreshValidationMediaId = currentMediaId
            Timber.w(
                "Refreshable stream failure for %s from source=%s unexpectedEnd=%s http=%s expiredUrl=%s rejectClient=%s - retrying Cubic playback resolver",
                currentMediaId,
                failedSource?.label,
                isUnexpectedStreamEnd,
                invalidResponseCodes.joinToString(",").ifBlank { "none" },
                rejectedUrlExpired,
                shouldRejectStreamClient,
            )
        }

        if (isRefreshableStreamFailure && currentMediaId.isNotBlank() && currentSongRetryCount < maxCurrentSongRetries) {
            val shouldAutoResume = player.playWhenReady || player.isPlaying || player.playbackState == Player.STATE_BUFFERING
            if (!markAndCheckStreamRecoveryAllowance(currentMediaId)) {
                Timber.w("Stream refresh allowance exhausted for %s", currentMediaId)
                currentSongRetryCount = maxCurrentSongRetries
            } else {
                currentSongRetryCount++
                val resumePositionMs = maxOf(
                    lastPlaybackPositionMs,
                    runCatching { player.currentPosition }.getOrDefault(0L)
                ).coerceAtLeast(0L)
                val now = SystemClock.elapsedRealtime()
                val cooldownMs =
                    if (lastStreamRefreshMediaId == currentMediaId) {
                        (2_500L - (now - lastStreamRefreshMs)).coerceAtLeast(0L)
                    } else {
                        0L
                    }
                lastStreamRefreshMediaId = currentMediaId
                lastStreamRefreshMs = now + cooldownMs
                val delayMs = 650L + cooldownMs
                val recoveryGeneration = ++playbackRecoveryGeneration
                Timber.i(
                    "Refreshing blocked stream URL for %s (attempt %d/%d, delay=%dms)",
                    currentMediaId,
                    currentSongRetryCount,
                    maxCurrentSongRetries,
                    delayMs
                )
                showSmartMessage("Refreshing stream link...")
                pendingStreamRefreshValidationMediaId = currentMediaId
                runCatching { player.pause() }
                coroutineScope.launch {
                    if ((isMalformedContainer || invalidResponseCodes.any { it == 403 || it == 410 || it == 416 }) &&
                        !MyDownloadHelper.isSongDownloaded(currentMediaId)) {
                        runCatching { cache.removeResource(currentMediaId) }
                            .onFailure { Timber.w(it, "Could not clear rejected stream cache for %s", currentMediaId) }
                    }
                    if (shouldRejectStreamClient) {
                        try {
                            if (withTimeoutOrNull(4_000L) {
                                    CubicPlaybackResolver.refreshAfterStreamRejection()
                                } == null) {
                                Timber.w("Cubic playback cipher refresh timed out for %s; retrying anyway", currentMediaId)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (refreshError: Exception) {
                            Timber.w(refreshError, "Cubic playback cipher refresh failed for %s", currentMediaId)
                        }
                    }
                    delay(delayMs)
                    withContext(Dispatchers.Main.immediate) {
                        if (!isServiceReady) return@withContext
                        if (recoveryGeneration != playbackRecoveryGeneration) return@withContext
                        if (player.currentMediaItem?.mediaId != currentMediaId) return@withContext
                        player.safeSeekTo(resumePositionMs)
                        player.playWhenReady = shouldAutoResume
                        if (!player.safePrepare()) {
                            skipOrPause("Source unrecoverable for $currentMediaId.")
                            return@withContext
                        }
                        if (shouldAutoResume) {
                            player.playWhenReady = true
                            runCatching { binder.gracefulPlay() }
                                .onFailure { Timber.e(it, "Failed to resume after blocked stream refresh for %s", currentMediaId) }
                        }
                    }
                }
                return
            }
        }

        if (isRefreshableStreamFailure || isPlayableFormatMissing) {
            attemptReplacementOrSkip(
                failedMediaId = currentMediaId,
                fallbackReason = "Source unavailable for this song."
            )
            return
        }

        if (currentMediaId.isNotBlank() && currentSongRetryCount < maxCurrentSongRetries) {
            val shouldAutoResume = player.playWhenReady || player.isPlaying || player.playbackState == Player.STATE_BUFFERING
            currentSongRetryCount++
            val delayMs = when (currentSongRetryCount) {
                1 -> 800L
                2 -> 1_500L
                3 -> 2_500L
                else -> 3_500L
            }
            val recoveryGeneration = ++playbackRecoveryGeneration


            Timber.i(
                "Retrying %s (attempt %d/%d) in %dms",
                currentMediaId, currentSongRetryCount, maxCurrentSongRetries, delayMs
            )
            showSmartMessage("Retrying... ($currentSongRetryCount/$maxCurrentSongRetries)")

            runCatching { player.pause() }
            coroutineScope.launch {
                delay(delayMs)
                withContext(Dispatchers.Main.immediate) {
                    if (!isServiceReady) return@withContext
                    if (recoveryGeneration != playbackRecoveryGeneration) return@withContext
                    if (player.currentMediaItem?.mediaId != currentMediaId) return@withContext
                    player.safeSeekTo(lastPlaybackPositionMs.coerceAtLeast(0L))
                    player.playWhenReady = shouldAutoResume
                    if (!player.safePrepare()) {
                        skipOrPause("Source unrecoverable for $currentMediaId.")
                        return@withContext
                    }
                    if (shouldAutoResume) {
                        player.playWhenReady = true
                        runCatching { binder.gracefulPlay() }
                            .onFailure { Timber.e(it, "Failed to resume after retry for %s", currentMediaId) }
                    }
                }
            }
            return
        }

        Timber.w("All %d retries exhausted for %s", maxCurrentSongRetries, currentMediaId)
        if (!preferences.getBoolean(skipMediaOnErrorKey, true)) {
            applyRecoveryDecision(
                PlaybackRecoveryHelper.Decision.Pause("Playback stopped. Skip on error is disabled.")
            )
            return
        }

        consecutiveErrorSkipCount++
        if (consecutiveErrorSkipCount >= maxConsecutiveErrorSkips) {
            applyRecoveryDecision(
                PlaybackRecoveryHelper.Decision.Pause(
                    "Several songs failed in a row. Paused to avoid looping through the queue."
                )
            )
            return
        }

        val prev = player.currentMediaItem
        val skipped = player.skipBrokenMediaItem("onPlayerError ${error.errorCodeName}")
        if (skipped && prev != null) {
            showSmartMessage(
                skipMediaOnErrorMessage(prev.mediaMetadata.title)
            )
        } else if (!skipped) {
            applyRecoveryDecision(
                PlaybackRecoveryHelper.Decision.Pause("Playback stopped - no more tracks to try.")
            )
        }
    }

    private fun skipMediaOnErrorMessage(title: CharSequence?): String {
        val safeTitle = title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown song"
        return runCatching {
            getString(R.string.skip_media_on_error_message, safeTitle)
        }.getOrElse { error ->
            Timber.w(error, "Invalid skip_media_on_error_message format for title=%s", safeTitle)
            "An error occurred while playing $safeTitle"
        }
    }

    /**
     * Searches for distinct close matches only after the current stream has exhausted its
     * normal resolver recovery. The replacement remains in the same queue position.
     */
    private fun attemptReplacementOrSkip(
        failedMediaId: String,
        fallbackReason: String,
    ) {
        val currentIndex = player.currentMediaItemIndex
        val failedItem = player.currentMediaItem

        if (
            failedMediaId.isBlank() ||
            failedItem == null ||
            failedItem.isLocal ||
            currentIndex == C.INDEX_UNSET
        ) {
            skipOrPause(fallbackReason)
            return
        }

        if (replacementQueueIndex != currentIndex) {
            replacementQueueIndex = currentIndex
            replacementAttemptsForQueueItem = 0
            unavailableRecoveryAttempts = 0
            replacementTriedMediaIds.clear()
        }

        if (replacementAttemptsForQueueItem >= maxReplacementCandidates) {
            Timber.w(
                "Replacement candidates exhausted for queue index=%s mediaId=%s",
                currentIndex,
                failedMediaId
            )
            skipOrPause(fallbackReason)
            return
        }

        if (replacementSearchJob?.isActive == true) {
            Timber.d("Replacement search already running for %s", replacementSearchMediaId)
            return
        }

        replacementTriedMediaIds += failedMediaId
        replacementAttemptsForQueueItem++
        replacementSearchMediaId = failedMediaId
        val replacementGeneration = ++replacementSearchGeneration
        val recoveryGeneration = ++playbackRecoveryGeneration
        val resumePositionMs = maxOf(
            lastPlaybackPositionMs,
            runCatching { player.currentPosition }.getOrDefault(0L)
        ).coerceAtLeast(0L)
        val shouldAutoResume =
            player.playWhenReady || player.isPlaying || player.playbackState == Player.STATE_BUFFERING

        runCatching {
            player.pause()
            player.playWhenReady = false
        }.onFailure { Timber.w(it, "Unable to pause failed media before replacement search") }
        showSmartMessage("Searching for an alternative version...")

        replacementSearchJob = coroutineScope.launch {
            try {
                val replacementId = withTimeoutOrNull(12_000L) {
                    findReplacementVideoId(
                        videoId = failedMediaId,
                        titleHint = failedItem.mediaMetadata.title?.toString(),
                        artistHint = failedItem.mediaMetadata.artist?.toString(),
                        durationHint = failedItem.mediaMetadata.extras?.getString("durationText"),
                        excludedVideoIds = replacementTriedMediaIds.toSet()
                    )
                }

                withContext(Dispatchers.Main.immediate) {
                    val isStillCurrent =
                        isServiceReady &&
                            replacementGeneration == replacementSearchGeneration &&
                            recoveryGeneration == playbackRecoveryGeneration &&
                            player.currentMediaItem?.mediaId == failedMediaId &&
                            player.currentMediaItemIndex == currentIndex
                    if (!isStillCurrent) {
                        Timber.d("Discarded stale replacement result for %s", failedMediaId)
                        return@withContext
                    }

                    if (replacementId.isNullOrBlank() || replacementId == failedMediaId) {
                        Timber.i("No suitable replacement found for %s", failedMediaId)
                        skipOrPause(fallbackReason)
                        return@withContext
                    }

                    val replacementItem = failedItem.buildUpon()
                        .setMediaId(replacementId)
                        .setUri(sanitizePlaybackUri(replacementId))
                        .setCustomCacheKey(replacementId)
                        .build()

                    // Mark the incoming ID first so its normal transition does not cancel this job.
                    replacementTriedMediaIds += replacementId
                    replacementSearchMediaId = replacementId
                    val replacementApplied = runCatching {
                        player.replaceMediaItem(currentIndex, replacementItem)
                        player.seekTo(currentIndex, resumePositionMs)
                        player.prepare()
                        player.playWhenReady = shouldAutoResume
                    }.onFailure {
                        Timber.w(it, "Failed to apply replacement %s for %s", replacementId, failedMediaId)
                    }.isSuccess

                    if (!replacementApplied) {
                        skipOrPause(fallbackReason)
                        return@withContext
                    }

                    currentSongRetryCount = 0
                    streamRecoveryState.remove(failedMediaId)
                    streamRecoveryState.remove(replacementId)
                    pendingStreamRefreshValidationMediaId = replacementId
                    currentMediaItem.value = replacementItem
                    maybeSavePlayerQueue()
                    requestArtworkPlaybackSurfaceRefresh(replacementItem, minIntervalMs = 0L)
                    if (shouldAutoResume) {
                        binder.gracefulPlay()
                    }
                    showSmartMessage("Found an alternative version. Resuming playback.")
                    Timber.i(
                        "Replaced unavailable source %s with %s at queue index=%s",
                        failedMediaId,
                        replacementId,
                        currentIndex
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Replacement search failed for %s", failedMediaId)
                withContext(Dispatchers.Main.immediate) {
                    val isStillCurrent =
                        isServiceReady &&
                            replacementGeneration == replacementSearchGeneration &&
                            player.currentMediaItem?.mediaId == failedMediaId &&
                            player.currentMediaItemIndex == currentIndex
                    if (isStillCurrent) {
                        skipOrPause(fallbackReason)
                    }
                }
            } finally {
                withContext(Dispatchers.Main.immediate) {
                    if (replacementGeneration == replacementSearchGeneration) {
                        replacementSearchJob = null
                        replacementSearchMediaId = null
                    }
                }
            }
        }
    }

    private fun cancelReplacementSearchIfStale(activeMediaId: String?) {
        if (replacementQueueIndex != player.currentMediaItemIndex) {
            replacementQueueIndex = player.currentMediaItemIndex
            replacementAttemptsForQueueItem = 0
            unavailableRecoveryAttempts = 0
            replacementTriedMediaIds.clear()
        }

        if (replacementSearchJob?.isActive == true && replacementSearchMediaId != activeMediaId) {
            replacementSearchGeneration++
            replacementSearchJob?.cancel()
            replacementSearchJob = null
            replacementSearchMediaId = null
        }
    }

    private fun skipOrPause(reason: String) {
        if (!preferences.getBoolean(skipMediaOnErrorKey, true)) {
            val mediaId = player.currentMediaItem?.mediaId
            val queueIndex = player.currentMediaItemIndex
            if (mediaId.isNullOrBlank() || queueIndex == C.INDEX_UNSET) {
                applyRecoveryDecision(PlaybackRecoveryHelper.Decision.Pause(reason))
                return
            }

            // The normal resolver and the replacement lookup have already had a chance.
            // Keep the selected queue item for two final fresh resolutions before pausing.
            val maximumAttempts = maxCurrentSongRetries + 1
            if (unavailableRecoveryAttempts >= maximumAttempts) {
                applyRecoveryDecision(
                    PlaybackRecoveryHelper.Decision.Pause(
                        "Source is still unavailable. Playback is paused without skipping."
                    )
                )
                return
            }

            unavailableRecoveryAttempts++
            val recoveryAttempt = unavailableRecoveryAttempts
            val recoveryGeneration = ++playbackRecoveryGeneration
            val resumePositionMs = maxOf(
                lastPlaybackPositionMs,
                runCatching { player.currentPosition }.getOrDefault(0L)
            ).coerceAtLeast(0L)
            val shouldResume =
                player.playWhenReady ||
                    player.isPlaying ||
                    player.playbackState == Player.STATE_BUFFERING
            val retryDelayMs = if (recoveryAttempt == 2) 4_000L else 10_000L

            showSmartMessage("Trying to recover this source...")
            handler.postDelayed({
                if (
                    !isServiceReady ||
                    recoveryGeneration != playbackRecoveryGeneration ||
                    player.currentMediaItem?.mediaId != mediaId ||
                    player.currentMediaItemIndex != queueIndex
                ) {
                    return@postDelayed
                }

                invalidateFormatCache(mediaId)
                player.safeSeekTo(resumePositionMs)
                player.prepare()
                player.playWhenReady = shouldResume
                if (shouldResume) binder.gracefulPlay()
                Timber.i(
                    "Retrying unavailable source without skipping mediaId=%s attempt=%s/%s",
                    mediaId,
                    recoveryAttempt,
                    maximumAttempts
                )
            }, retryDelayMs)
        } else if (player.hasNextMediaItem()) {
            val prev = player.currentMediaItem
            val skipped = player.skipBrokenMediaItem(reason)
            if (skipped && prev != null) {
                showSmartMessage(skipMediaOnErrorMessage(prev.mediaMetadata.title))
            }
        } else {
            applyRecoveryDecision(PlaybackRecoveryHelper.Decision.Pause(reason))
        }
    }

    private fun handleNetworkLossDuringPlayback(currentMediaId: String): Boolean {
        if (currentMediaId.isBlank()) return false
        waitingForNetwork.value = true
        networkRecoveryMediaId = currentMediaId
        resumeOnNetworkRestore =
            player.isPlaying || player.playWhenReady || player.playbackState == Player.STATE_BUFFERING
        pauseTriggeredByNetworkWait = resumeOnNetworkRestore

        if (resumeOnNetworkRestore) {
            binder.gracefulPause()
        } else {
            player.pause()
        }

        val now = SystemClock.elapsedRealtime()
        if (now - lastNoInternetToastMs >= 3_000L) {
            lastNoInternetToastMs = now
            showSmartMessage("Connection lost. Check Wi-Fi or mobile data. Cubic will retry automatically.")
        }
        return true
    }

    private fun shouldRecoverCurrentSong(
        error: PlaybackException,
        deepestCause: Throwable?
    ): Boolean {
        val recoverableCodes = setOf(
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            416
        )
        val messageBlob = buildString {
            append(error.message.orEmpty())
            append(' ')
            append(deepestCause?.message.orEmpty())
            append(' ')
            append(deepestCause?.javaClass?.simpleName.orEmpty())
        }

        return error.errorCode in recoverableCodes ||
            messageBlob.contains("EOF", ignoreCase = true) ||
            messageBlob.contains("end of file", ignoreCase = true) ||
            messageBlob.contains("Connection reset", ignoreCase = true) ||
            messageBlob.contains("Broken pipe", ignoreCase = true)
    }

    private fun Throwable.isUnexpectedStreamEnd(): Boolean =
        generateSequence(this) { it.cause }.any { cause ->
            cause is EOFException ||
                cause.javaClass.simpleName.equals("EOFException", ignoreCase = true) ||
                cause.message?.contains("EOF", ignoreCase = true) == true ||
                cause.message?.contains("end of file", ignoreCase = true) == true ||
                cause.message?.contains("unexpected end", ignoreCase = true) == true
        }

    private fun markAndCheckStreamRecoveryAllowance(mediaId: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val (count, lastAt) = streamRecoveryState[mediaId] ?: (0 to 0L)
        val nextCount = if (now - lastAt > 45_000L) 1 else count + 1
        if (nextCount > maxCurrentSongRetries) return false
        streamRecoveryState[mediaId] = nextCount to now
        return true
    }

    private fun clearStreamRefreshGuards(activeMediaId: String? = null) {
        val normalizedActiveMediaId = activeMediaId?.trim()?.takeIf { it.isNotBlank() }
        if (normalizedActiveMediaId == null || refreshValidatedPlayingMediaId != normalizedActiveMediaId) {
            refreshValidatedPlayingMediaId = null
        }
        if (normalizedActiveMediaId == null || pendingStreamRefreshValidationMediaId != normalizedActiveMediaId) {
            pendingStreamRefreshValidationMediaId = null
        }
    }

override fun onPlaybackStateChanged(playbackState: Int) {
    if (!isServiceReady) return
    try {
        capturePlaybackSnapshot()
        val activeMediaId = player.currentMediaItem?.mediaId
        clearStreamRefreshGuards(activeMediaId)
        when (playbackState) {
            Player.STATE_READY -> {
                waitingForNetwork.value = false
                consecutiveErrorSkipCount = 0
                lastFmScrobbler?.onPlayingStateChanged(
                    isPlaying = player.isPlaying,
                    mediaItem = player.currentMediaItem,
                    duration = player.duration,
                )
                if (
                    player.playWhenReady &&
                    activeMediaId != null &&
                    pendingStreamRefreshValidationMediaId == activeMediaId
                ) {
                    streamValidationJob?.cancel()
                    val validationGeneration = playbackRecoveryGeneration
                    val validationStartPosition = player.currentPosition.coerceAtLeast(0L)
                    streamValidationJob = coroutineScope.launch(Dispatchers.Main.immediate) {
                        delay(streamRecoveryValidationMs)
                        if (
                            isServiceReady &&
                            validationGeneration == playbackRecoveryGeneration &&
                            player.currentMediaItem?.mediaId == activeMediaId &&
                            player.playbackState == Player.STATE_READY &&
                            player.isPlaying &&
                            player.currentPosition >= validationStartPosition + 2_000L
                        ) {
                            refreshValidatedPlayingMediaId = activeMediaId
                            pendingStreamRefreshValidationMediaId = null
                            streamRecoveryState.remove(activeMediaId)
                            currentSongRetryCount = 0
                            Timber.i("Stream refresh validated after sustained playback for %s", activeMediaId)
                        }
                    }
                }
                syncPlaybackWakeLockState()
                tickCrossfade()
            }
            Player.STATE_BUFFERING -> {
                syncPlaybackWakeLockState()
                applyRecoveryDecision(
                    playbackRecoveryHelper.onPlaybackStateChanged(
                        playbackState = playbackState,
                        snapshot = recoverySnapshot(),
                    )
                )
            }
            Player.STATE_ENDED -> {
                syncPlaybackWakeLockState()
                // A one-item queue (or the final item in a queue) has no next-item
                // transition to trigger the normal completion history path.
                player.currentMediaItem
                    ?.takeUnless { it.isOnlineRadio }
                    ?.let(::rememberCompletedQueueItem)
                if (crossfadeJob?.isActive != true) {
                    cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
                }
                if (!player.hasNextMediaItem()) {
                    // A radio refill may still be resolving when the final album track ends.
                    // Keep the play request alive until that refill either appends a song or fails.
                    if (!binder.isLoadingRadio) loadFromRadio(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
                    if (!binder.isLoadingRadio) {
                        runCatching {
                            player.playWhenReady = false
                            player.pause()
                        }.onFailure {
                            Timber.e(it, "Failed to keep ended player paused without clearing the queue")
                        }
                    }
                }
            }
            Player.STATE_IDLE -> {
                syncPlaybackWakeLockState()
                // Do not clear the queue here. Media3 can transiently report IDLE during
                // recovery, and clearing items from this callback can make the player UI
                // disappear or the service stop even though playback should simply pause.
            }
        }
    } catch (e: Exception) {
        Timber.e(e, "Error in onPlaybackStateChanged")
    }
}

    override fun onEvents(player: Player, events: Player.Events) {
        if (!isServiceReady) return
        if (events.containsAny(Player.EVENT_PLAYBACK_STATE_CHANGED, Player.EVENT_PLAY_WHEN_READY_CHANGED)) {
            capturePlaybackSnapshot()
            syncPlaybackWakeLockState()
            val isBufferingOrReady = player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY
            if (!casting.value && isBufferingOrReady && player.playWhenReady) {
                sendOpenEqualizerIntent()
            } else {
                sendCloseEqualizerIntent()
                if (!player.playWhenReady && !pauseTriggeredByNetworkWait) {
                    waitingForNetwork.value = false
                }
            }
            if (player.isPlaying && player.playbackState == Player.STATE_READY) {
                tickCrossfade()
            }
        }
    }

    private fun ensureWakeLockHeld() {
        if (!isServiceReady) return
        syncPlaybackWakeLockState()
    }

    private fun loadFromRadio(reason: Int) {
        if (!isServiceReady || pruningBlockedQueue) return
        // Online Radio owns its station queue; do not append YouTube recommendations to it.
        if (player.currentMediaItem?.isOnlineRadio == true) return
        if (!preferences.getBoolean(autoLoadSongsInQueueKey, true) ||
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT ||
            binder.isLoadingRadio ||
            player.mediaItemCount == 0
        ) return

        val remainingQueueItems = (player.mediaItemCount - player.currentMediaItemIndex - 1).coerceAtLeast(0)
        if (remainingQueueItems > 5) return
        val maxQueueSize = preferences.getEnum(maxSongsInQueueKey, MaxSongs.`500`).toInt()
        if (player.mediaItemCount >= maxQueueSize) return

        // Download integrity checks read cache spans and can query SQLite. Calling one for
        // every item on the main thread stalls playback when a large queue changes. The
        // download index has already been published in memory for queue-refill decisions.
        val indexedDownloads = MyDownloadHelper.downloads.value
        val isDownloadedQueue = (0 until player.mediaItemCount).all { index ->
            val item = player.getMediaItemAt(index)
            item.isLocal || indexedDownloads[item.mediaId]?.state == Download.STATE_COMPLETED
        }
        if (isDownloadedQueue && !preferences.getBoolean(offlineQueueNetworkRefillKey, false)) return
        if (!hasValidatedNetwork()) return

        player.currentMediaItem?.let { binder.startRadio(it, true) }
    }

    private fun maybeBassBoost() {
        if (!isServiceReady) return
        if (!preferences.getBoolean(bassboostEnabledKey, false)) {
            runCatching {
                bassBoost?.enabled = false
                bassBoost?.release()
            }
            bassBoost = null
            maybeNormalizeVolume()
            return
        }

        runCatching {
            if (bassBoost == null) bassBoost = BassBoost(0, player.audioSessionId)
            val bassboostLevel =
                (preferences.getFloat(bassboostLevelKey, 0.5f) * 1000f).toInt().toShort()
            Timber.d("PlayerServiceModern maybeBassBoost bassboostLevel $bassboostLevel")
            bassBoost?.enabled = false
            bassBoost?.setStrength(bassboostLevel)
            bassBoost?.enabled = true
        }.onFailure {
            Toaster.e("Can't enable bass boost")
        }
    }

    private fun maybeReverb() {
        if (!isServiceReady) return
        val presetType = preferences.getEnum(audioReverbPresetKey, PresetsReverb.NONE)

        if (presetType == PresetsReverb.NONE) {
            runCatching {
                reverbPreset?.enabled = false
                player.clearAuxEffectInfo()
                reverbPreset?.release()
            }
            reverbPreset = null
            return
        }

        runCatching {
            if (reverbPreset == null) reverbPreset = PresetReverb(1, player.audioSessionId)
            reverbPreset?.enabled = false
            reverbPreset?.preset = presetType.preset
            reverbPreset?.enabled = true
            reverbPreset?.id?.let { player.setAuxEffectInfo(AuxEffectInfo(it, 1f)) }
        }
    }

    @UnstableApi
    private fun maybeNormalizeVolume() {
        if (!isServiceReady || casting.value) return
        if (player.currentMediaItem?.isOnlineRadio == true) {
            volumeNormalizationJob?.cancel()
            loudnessEnhancer?.let { it.enabled = false }
            return
        }
        if (!preferences.getBoolean(volumeNormalizationKey, false)) {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
            loudnessEnhancer = null
            volumeNormalizationJob?.cancel()
            return
        }

        runCatching {
            if (loudnessEnhancer == null) {
                loudnessEnhancer = LoudnessEnhancer(player.audioSessionId)
            }
        }.onFailure {
            Timber.e("PlayerService maybeNormalizeVolume load loudnessEnhancer ${it.stackTraceToString()}")
            return
        }

        val baseGain = preferences.getFloat(loudnessBaseGainKey, 5.00f)
        player.currentMediaItem?.mediaId?.let { songId ->
            volumeNormalizationJob?.cancel()
            volumeNormalizationJob = coroutineScope.launch(Dispatchers.Main) {
                fun Float?.toMb() = ((this ?: 0f) * 100).toInt()

                Database.formatTable
                    .findBySongId(songId)
                    .cancellable()
                    .collectLatest { format ->
                        val loudnessMb = format?.loudnessDb.toMb().let {
                            if (it !in -2000..2000) {
                                Toaster.w("Extreme loudness detected")
                                0
                            } else it
                        }

                        try {
                            loudnessEnhancer?.setTargetGain(baseGain.toMb() - loudnessMb)
                            loudnessEnhancer?.enabled = true
                        } catch (e: Exception) {
                            Timber.e("PlayerService maybeNormalizeVolume apply targetGain ${e.stackTraceToString()}")
                        }
                    }
            }
        }
    }

    @SuppressLint("NewApi")
    private fun maybeResumePlaybackWhenDeviceConnected() {
        if (!isAtLeastAndroid6) return

        if (preferences.getBoolean(resumePlaybackWhenDeviceConnectedKey, false)) {
            if (audioManager == null) {
                audioManager = getSystemService(AUDIO_SERVICE) as AudioManager?
            }

            audioDeviceCallback = object : AudioDeviceCallback() {
                private fun canPlayMusic(audioDeviceInfo: AudioDeviceInfo): Boolean {
                    if (!audioDeviceInfo.isSink) return false
                    return audioDeviceInfo.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        audioDeviceInfo.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        audioDeviceInfo.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        audioDeviceInfo.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }

                override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
                    if (isServiceReady && player.playWhenReady && !player.isPlaying && addedDevices.any(::canPlayMusic)) {
                        runCatching { binder.gracefulPlay() }
                            .onFailure { Timber.e(it, "Failed to resume playback after device connection") }
                    }
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) = Unit
            }

            audioManager?.registerAudioDeviceCallback(audioDeviceCallback, handler)
        } else {
            audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback)
            audioDeviceCallback = null
        }
    }

    private fun createTrackSelector() = DefaultTrackSelector(this).apply {
        setParameters(
            buildUponParameters()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
        )
    }

    private fun createRendersFactory() = object : DefaultRenderersFactory(this) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean
        ): AudioSink {
            val minimumSilenceDuration = preferences.getLong(
                minimumSilenceDurationKey, 2_000_000L
            ).coerceIn(1000L..2_000_000L)

            return DefaultAudioSink.Builder(applicationContext)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioOffloadSupportProvider(
                    DefaultAudioOffloadSupportProvider(applicationContext)
                )
                .setAudioProcessorChain(
                    DefaultAudioProcessorChain(
                        arrayOf(),
                        SilenceSkippingAudioProcessor(
                            2_000_000L,
                            0.01f,
                            2_000_000L,
                            0,
                            256
                        ),
                        SonicAudioProcessor()
                    )
                )
                .build()
                .apply {
                    if (isAtLeastAndroid10) setOffloadMode(AudioSink.OFFLOAD_MODE_DISABLED)
                }
        }
    }.apply {
        setEnableDecoderFallback(true)
    }

    private fun createMediaSourceFactory(): MediaSourceFactory {
        val loadErrorPolicy = object : DefaultLoadErrorHandlingPolicy() {
            override fun isEligibleForFallback(exception: IOException) = true
            override fun getMinimumLoadableRetryCount(dataType: Int): Int = 2
        }
        val music = DefaultMediaSourceFactory(createDataSourceFactory(), DefaultExtractorsFactory())
        val radioHttpClient = NetworkClientFactory.getClientWithTimeout(15, 30)
            .newBuilder()
            .cache(null)
            .build()
        val radioDataSource = DefaultDataSource.Factory(
            applicationContext,
            OkHttpDataSource.Factory(radioHttpClient)
                .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"),
        )
        val radio = DefaultMediaSourceFactory(radioDataSource, DefaultExtractorsFactory())
        return RadioAwareMediaSourceFactory(music, radio)
            .setLoadErrorHandlingPolicy(loadErrorPolicy)
    }

    private fun warmCurrentSongCache(mediaItem: MediaItem?) {
        if (!isServiceReady) return

        // Playback cache is filled by the real resolved MediaSource. Do not run a
        // synthetic CacheWriter against a YouTube watch page; that is not playable
        // audio and it was producing warmup failures during normal playback.
        cacheCompletionJob?.cancel()
        cacheCompletionJob = null
        cacheCompletionMediaId = null
    }

    @Suppress("DEPRECATION")
    private fun buildCustomCommandButtons(): MutableList<CommandButton> {
        val notificationPlayerFirstIcon = preferences.getEnum(notificationPlayerFirstIconKey, NotificationButtons.Download)
        val notificationPlayerSecondIcon = preferences.getEnum(notificationPlayerSecondIconKey, NotificationButtons.Favorites)

        val commandButtonsList = mutableListOf<CommandButton>()
        val firstCommandButton = NotificationButtons.entries.let { buttons ->
            buttons
                .filter { it == notificationPlayerFirstIcon }
                .map {
                    val displayName = appContext().resources.getString(it.textId)
                    CommandButton.Builder()
                        .setDisplayName(displayName)
                        .setIconResId(
                            it.getStateIcon(
                                it,
                                currentSong.value?.likedAt,
                                currentSongStateDownload.value,
                                player.repeatMode,
                                player.shuffleModeEnabled
                            )
                        )
                        .setSessionCommand(it.sessionCommand)
                        .build()
                }
        }

        val secondCommandButton = NotificationButtons.entries.let { buttons ->
            buttons
                .filter { it == notificationPlayerSecondIcon }
                .map {
                    val displayName = appContext().resources.getString(it.textId)
                    CommandButton.Builder()
                        .setDisplayName(displayName)
                        .setIconResId(
                            it.getStateIcon(
                                it,
                                currentSong.value?.likedAt,
                                currentSongStateDownload.value,
                                player.repeatMode,
                                player.shuffleModeEnabled
                            )
                        )
                        .setSessionCommand(it.sessionCommand)
                        .build()
                }
        }

        val otherCommandButtons = NotificationButtons.entries.let { buttons ->
            buttons
                .filterNot { it == notificationPlayerFirstIcon || it == notificationPlayerSecondIcon }
                .map {
                    val displayName = appContext().resources.getString(it.textId)
                    CommandButton.Builder()
                        .setDisplayName(displayName)
                        .setIconResId(
                            it.getStateIcon(
                                it,
                                currentSong.value?.likedAt,
                                currentSongStateDownload.value,
                                player.repeatMode,
                                player.shuffleModeEnabled
                            )
                        )
                        .setSessionCommand(it.sessionCommand)
                        .build()
                }
        }

        commandButtonsList += firstCommandButton + secondCommandButton + otherCommandButtons
        return commandButtonsList
    }

    @Suppress("DEPRECATION")
    private fun updateCustomNotification(session: MediaSession): MediaNotification {
        val playIntent = Action.play.pendingIntent
        val pauseIntent = Action.pause.pendingIntent
        val nextIntent = Action.next.pendingIntent
        val prevIntent = Action.previous.pendingIntent

        val displayMediaItem = displayedMediaItem()
        if (displayMediaItem == null) {
            val fallbackNotification = NotificationCompat.Builder(this, NotificationChannelId)
                .setContentTitle("Cubic Music")
                .setContentText("Loading...")
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setOngoing(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setStyle(MediaStyleNotificationHelper.MediaStyle(session))
                .build()
            return MediaNotification(NotificationId, fallbackNotification)
        }
        val mediaMetadata = displayMediaItem.mediaMetadata

        val customNotify = if (isAtLeastAndroid8) {
            NotificationCompat.Builder(this, NotificationChannelId)
        } else {
            NotificationCompat.Builder(this)
        }
            .setContentTitle(cleanPrefix(cleanPrefix(mediaMetadata.title?.toString() ?: "")))
            .setContentText(
                if (mediaMetadata.albumTitle != null && mediaMetadata.artist != "")
                    "${cleanPrefix(cleanPrefix(mediaMetadata.artist?.toString() ?: ""))} | ${cleanPrefix(cleanPrefix(mediaMetadata.albumTitle?.toString() ?: ""))}"
                else cleanPrefix(cleanPrefix(mediaMetadata.artist?.toString() ?: ""))
            )
            .setSubText(
                if (mediaMetadata.albumTitle != null && mediaMetadata.artist != "")
                    "${cleanPrefix(cleanPrefix(mediaMetadata.artist?.toString() ?: ""))} | ${cleanPrefix(cleanPrefix(mediaMetadata.albumTitle?.toString() ?: ""))}"
                else cleanPrefix(cleanPrefix(mediaMetadata.artist?.toString() ?: ""))
            )
            .setLargeIcon(bitmapProvider.bitmap)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setSmallIcon(
                player.playerError?.let { R.drawable.alert_circle }
                    ?: R.drawable.ic_launcher_monochrome
            )
            .setOngoing(
                sessionPlayer.playWhenReady ||
                    sessionPlayer.isPlaying
            )
            .setContentIntent(
                activityPendingIntent<MainActivity>(flags = PendingIntent.FLAG_UPDATE_CURRENT) {
                    putExtra("expandPlayerBottomSheet", true)
                }
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setStyle(MediaStyleNotificationHelper.MediaStyle(session))
            .addAction(R.drawable.play_skip_back, "Skip back", prevIntent)
            .addAction(
                if (sessionPlayer.isPlaying) R.drawable.pause else R.drawable.play,
                if (sessionPlayer.isPlaying) "Pause" else "Play",
                if (sessionPlayer.isPlaying) pauseIntent else playIntent
            )
            .addAction(R.drawable.play_skip_forward, "Skip forward", nextIntent)

        when (preferences.getEnum(notificationColorModeKey, NotificationColorMode.Automatic)) {
            NotificationColorMode.Automatic -> Unit
            NotificationColorMode.Custom -> customNotify
                .setColor(preferences.getInt(notificationCustomColorKey, Color.WHITE))
                .setColorized(true)
            NotificationColorMode.EInk -> customNotify
                .setColor(Color.WHITE)
                .setColorized(true)
        }

        val notificationPlayerFirstIcon = preferences.getEnum(notificationPlayerFirstIconKey, NotificationButtons.Download)
        val notificationPlayerSecondIcon = preferences.getEnum(notificationPlayerSecondIconKey, NotificationButtons.Favorites)

        NotificationButtons.entries.filter { it == notificationPlayerFirstIcon }.map {
            customNotify.addAction(
                it.getStateIcon(it, currentSong.value?.likedAt, currentSongStateDownload.value, player.repeatMode, player.shuffleModeEnabled),
                appContext().resources.getString(it.textId),
                it.pendingIntent()
            )
        }

        NotificationButtons.entries.filter { it == notificationPlayerSecondIcon }.map {
            customNotify.addAction(
                it.getStateIcon(it, currentSong.value?.likedAt, currentSongStateDownload.value, player.repeatMode, player.shuffleModeEnabled),
                appContext().resources.getString(it.textId),
                it.pendingIntent()
            )
        }

        NotificationButtons.entries.filterNot { it == notificationPlayerFirstIcon || it == notificationPlayerSecondIcon }.map {
            customNotify.addAction(
                it.getStateIcon(it, currentSong.value?.likedAt, currentSongStateDownload.value, player.repeatMode, player.shuffleModeEnabled),
                appContext().resources.getString(it.textId),
                it.pendingIntent()
            )
        }

        return MediaNotification(NotificationId, customNotify.build())
    }

    private var lastWallpaperArtworkKey: String? = null
    private var wallpaperJob: Job? = null

    private fun updateWallpaper(artworkUri: android.net.Uri?, artwork: Bitmap) {
        val wallpaperEnabled = preferences.getBoolean(enableWallpaperKey, false)
        val wallpaperType = preferences.getEnum(wallpaperTypeKey, WallpaperType.Lockscreen)
        if (!isAtLeastAndroid7 || !wallpaperEnabled) return
        val artworkKey = "${artworkUri}|$wallpaperType"
        if (lastWallpaperArtworkKey == artworkKey) return
        lastWallpaperArtworkKey = artworkKey
        wallpaperJob?.cancel()
        wallpaperJob = coroutineScope.launch(Dispatchers.IO) {
            runCatching {
                val wpManager = WallpaperManager.getInstance(this@PlayerServiceModern)
                wpManager.setBitmap(
                    artwork, null, true,
                    when (wallpaperType) {
                        WallpaperType.Both -> (FLAG_LOCK or FLAG_SYSTEM)
                        WallpaperType.Lockscreen -> FLAG_LOCK
                        WallpaperType.Home -> FLAG_SYSTEM
                    }
                )
            }.onFailure {
                handler.post { lastWallpaperArtworkKey = null }
                Timber.w(it, "Could not update playback wallpaper")
            }
        }
    }

    private fun updateDefaultNotification() {
        if (!isServiceReady) return
        coroutineScope.launch(Dispatchers.Main) {
            if (::mediaSession.isInitialized) {
                mediaSession.setCustomLayout(buildCustomCommandButtons())
            }
        }
    }

    private fun requestPlaybackSurfaceRefresh(
        mediaItem: MediaItem? = displayedMediaItem(),
        includeWidgets: Boolean = true,
        minIntervalMs: Long = 250L,
    ) {
        if (!isServiceReady) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlaybackSurfaceRefreshMs < minIntervalMs) return
        lastPlaybackSurfaceRefreshMs = now

        mediaItem?.let {
            if (it.mediaId != lastPlaybackSurfaceMediaId) {
                lastPlaybackSurfaceMediaId = it.mediaId
                currentMediaItem.value = it
            }
        }
        updateDefaultNotification()
        if (includeWidgets) {
            updateWidgets()
        }
    }

    private fun requestArtworkPlaybackSurfaceRefresh(
        mediaItem: MediaItem? = displayedMediaItem(),
        includeWidgets: Boolean = true,
        minIntervalMs: Long = 250L,
    ) {
        if (!isServiceReady) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlaybackSurfaceRefreshMs < minIntervalMs) return
        lastPlaybackSurfaceRefreshMs = now
        mediaItem?.let {
            if (it.mediaId != lastPlaybackSurfaceMediaId) {
                lastPlaybackSurfaceMediaId = it.mediaId
                currentMediaItem.value = it
            }
        }

        val artworkKey = "${mediaItem?.mediaId.orEmpty()}|${mediaItem?.mediaMetadata?.artworkUri}"
        if (::bitmapProvider.isInitialized && artworkKey != lastArtworkRefreshKey) {
            lastArtworkRefreshKey = artworkKey
            bitmapProvider.load(mediaItem?.mediaMetadata?.artworkUri) { artwork ->
                // Artwork is asynchronous. The immediate crossfade notification has
                // the new title but may still carry the default/previous cover.
                // Rebuild it only for the item that still owns the display.
                if (mediaItem?.mediaId != displayedMediaItem()?.mediaId ||
                    mediaItem?.mediaMetadata?.artworkUri != bitmapProvider.lastUri
                ) return@load
                updateWallpaper(mediaItem?.mediaMetadata?.artworkUri, artwork)
                updateDefaultNotification()
                if (::mediaSession.isInitialized) {
                    runCatching {
                        notificationManager?.notify(
                            NotificationId,
                            updateCustomNotification(mediaSession).notification,
                        )
                    }.onFailure { Timber.w(it, "Artwork notification refresh failed") }
                }
                if (includeWidgets) {
                    updateWidgets()
                }
            }
            return
        }

        updateDefaultNotification()
        if (includeWidgets) {
            updateWidgets()
        }
    }

    @MainThread
    private fun publishCrossfadeDisplayItem(item: MediaItem, forceRefresh: Boolean = false) {
        if (!isServiceReady) return

        if (
            !forceRefresh &&
            currentMediaItem.value?.mediaId == item.mediaId &&
            lastPlaybackSurfaceMediaId == item.mediaId
        ) {
            return
        }

        currentMediaItem.value = item
        requestArtworkPlaybackSurfaceRefresh(
            mediaItem = item,
            includeWidgets = true,
            minIntervalMs = 0L
        )

        if (preferences.getBoolean(isDiscordPresenceEnabledKey, false)) {
            val token = encryptedPreferences.getString(discordPersonalAccessTokenKey, "")
            if (!token.isNullOrBlank()) {
                val presenceSnapshot = currentPresenceSnapshot()
                discordPresenceManager?.onPlayingStateChanged(
                    presenceSnapshot.mediaItem ?: item,
                    presenceSnapshot.isPlaying,
                    presenceSnapshot.position,
                    presenceSnapshot.duration,
                    System.currentTimeMillis()
                )
            }
        }

        Timber.d("Crossfade UI switched to incoming metadata mediaId=%s", item.mediaId)
    }

    fun toggleLike() {
        binder.toggleLike()
    }

    fun toggleDownload() {
        binder.toggleDownload()
    }

    fun toggleRepeat() {
        binder.toggleRepeat()
    }

    fun toggleShuffle() {
        binder.toggleShuffle()
    }

    fun startRadio() {
        player.currentMediaItem?.let(binder::startRadio)
    }

    private fun showSmartMessage(message: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastSmartMessageMs < 6_000L) return
        lastSmartMessageMs = now
        Toaster.i(message)
    }

    private fun isExtractorDriftError(
        error: PlaybackException,
        deepestCause: Throwable?
    ): Boolean {
        val errorText = buildString {
            append(error.errorCodeName)
            append(' ')
            append(error.message.orEmpty())
            append(' ')
            append(error.cause?.javaClass?.name.orEmpty())
            append(' ')
            append(error.cause?.message.orEmpty())
            append(' ')
            append(deepestCause?.javaClass?.name.orEmpty())
            append(' ')
            append(deepestCause?.message.orEmpty())
        }

        return error.errorCodeName.contains("PARSING", ignoreCase = true) ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
            errorText.contains("JSON response is too short", ignoreCase = true) ||
            errorText.contains("ParsingException", ignoreCase = true) ||
            errorText.contains("NewPipe", ignoreCase = true) ||
            errorText.contains("extractor", ignoreCase = true) ||
            errorText.contains("Unable to connect to the server", ignoreCase = true)
    }

    @MainThread
    fun updateWidgets() {
        if (!isServiceReady) return
        val now = System.currentTimeMillis()
        if (now - lastWidgetUpdateMs < 750L) return
        lastWidgetUpdateMs = now

        val displayMediaMetadata = displayedMediaItem()?.mediaMetadata ?: binder.player.mediaMetadata
        val status = Triple(
            cleanPrefix(cleanPrefix(displayMediaMetadata.title.toString())),
            cleanPrefix(cleanPrefix(displayMediaMetadata.artist.toString())),
            binder.player.isPlaying
        )

        val actions = Triple(
            if (status.third) binder::gracefulPause else binder::gracefulPlay,
            binder::playPreviousOrReplay,
            binder.player::seekToNext
        )

        widgetUpdateJob?.cancel()
        widgetUpdateJob = coroutineScope.launch {
            val file = File(cacheDir, "widget_thumbnail.png")
            FileOutputStream(file).use { outStream ->
                bitmapProvider.bitmap.compress(Bitmap.CompressFormat.PNG, 50, outStream)
            }

            withContext(Dispatchers.Default) {
                Widget.Vertical.update(applicationContext, actions, status, file)
                Widget.Horizontal.update(applicationContext, actions, status, file)
            }
        }
    }

    @UnstableApi
    private fun sendOpenEqualizerIntent() {
        sendBroadcast(
            Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            }
        )
    }

    @UnstableApi
    private fun sendCloseEqualizerIntent() {
        sendBroadcast(
            Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            }
        )
    }

    private fun actionSearch() {
        binder.actionSearch()
    }

    private fun displayedMediaItem(): MediaItem? {
        val state = _crossfadeState.value
        return when {
            state.phase == CrossfadePhase.HANDOFF ->
                state.incomingItem ?: player.currentMediaItem

            state.phase == CrossfadePhase.FADING &&
                state.displayOwner == CrossfadeDisplayOwner.INCOMING ->
                state.incomingItem ?: player.currentMediaItem

            state.phase == CrossfadePhase.FADING ->
                state.outgoingItem ?: player.currentMediaItem

            else -> player.currentMediaItem
        }
    }

    private data class PresenceSnapshot(
        val mediaItem: MediaItem?,
        val isPlaying: Boolean,
        val position: Long,
        val duration: Long,
    )

    private fun currentPresenceSnapshot(): PresenceSnapshot {
        val state = _crossfadeState.value
        val displayMediaItem = displayedMediaItem()
        val useIncoming =
            state.phase == CrossfadePhase.HANDOFF ||
                (state.phase == CrossfadePhase.FADING &&
                    state.displayOwner == CrossfadeDisplayOwner.INCOMING)

        val duration = when {
            useIncoming -> state.incomingDurationMs
            state.phase == CrossfadePhase.FADING -> state.outgoingDurationMs
            sessionPlayer.duration > 0L -> sessionPlayer.duration
            player.duration > 0L -> player.duration
            else -> 0L
        }
            .takeIf { it > 0L && it != C.TIME_UNSET }
            ?: 0L

        val position = when {
            useIncoming -> state.incomingPositionMs
            state.phase == CrossfadePhase.FADING -> state.outgoingPositionMs
            sessionPlayer.currentPosition >= 0L -> sessionPlayer.currentPosition
            else -> player.currentPosition.coerceAtLeast(0L)
        }.coerceIn(0L, duration.coerceAtLeast(1L))
        val isPlaying = sessionPlayer.isPlaying || player.isPlaying || crossfadePlayer?.isPlaying == true

        return PresenceSnapshot(
            mediaItem = displayMediaItem,
            isPlaying = isPlaying,
            position = position,
            duration = duration
        )
    }

    private fun capturePlaybackSnapshot() {
        if (!isServiceReady) return
        lastPlaybackPositionMs = currentPresenceSnapshot().position.coerceAtLeast(0L)
        lastBufferedPositionMs = runCatching { player.bufferedPosition.coerceAtLeast(0L) }
            .getOrDefault(lastPlaybackPositionMs)
    }

    private fun recoverySnapshot(): PlaybackRecoveryHelper.Snapshot {
        capturePlaybackSnapshot()
        val currentItem = displayedMediaItem() ?: player.currentMediaItem
        return PlaybackRecoveryHelper.Snapshot(
            mediaId = currentItem?.mediaId,
            title = currentItem?.mediaMetadata?.title?.toString(),
            currentPositionMs = runCatching { player.currentPosition.coerceAtLeast(0L) }.getOrDefault(lastPlaybackPositionMs),
            bufferedPositionMs = lastBufferedPositionMs.coerceAtLeast(0L),
            playWhenReady = player.playWhenReady || (waitingForNetwork.value && resumeOnNetworkRestore),
            isNetworkAvailable = isNetworkAvailable.value,
            hasNextMediaItem = player.hasNextMediaItem(),
            skipOnErrorEnabled = preferences.getBoolean(skipMediaOnErrorKey, true),
            lastPlaybackPositionMs = lastPlaybackPositionMs,
            currentRetryCount = currentSongRetryCount,
        )
    }

    private fun applyRecoveryDecision(decision: PlaybackRecoveryHelper.Decision) {
        when (decision) {
            PlaybackRecoveryHelper.Decision.None -> Unit
            is PlaybackRecoveryHelper.Decision.WaitForNetwork -> {
                waitingForNetwork.value = true
                networkRecoveryMediaId = decision.mediaId
                resumeOnNetworkRestore = decision.resumeWhenNetworkReturns
                pauseTriggeredByNetworkWait = decision.resumeWhenNetworkReturns
                lastPlaybackPositionMs = decision.positionMs.coerceAtLeast(0L)
                if (decision.resumeWhenNetworkReturns) {
                    runCatching { binder.gracefulPause() }
                        .onFailure { Timber.e(it, "Failed to pause while waiting for network") }
                } else {
                    runCatching { player.pause() }
                        .onFailure { Timber.e(it, "Failed to pause player while waiting for network") }
                }
                showSmartMessage(decision.message)
            }

            is PlaybackRecoveryHelper.Decision.RetryCurrent -> {
                val isNetworkResume = waitingForNetwork.value && networkRecoveryMediaId == decision.mediaId
                waitingForNetwork.value = false
                networkRecoveryMediaId = null
                resumeOnNetworkRestore = false
                pauseTriggeredByNetworkWait = false
                if (!isNetworkResume) {
                    currentSongRetryCount = (currentSongRetryCount + 1).coerceAtMost(maxCurrentSongRetries)
                }
                lastPlaybackPositionMs = decision.positionMs.coerceAtLeast(0L)
                showSmartMessage(decision.message)
                runCatching { player.pause() }
                    .onFailure { Timber.e(it, "Failed to pause before retrying current song") }
                if (!player.safePrepare()) return
                handler.postDelayed(
                    {
                        if (!isServiceReady) return@postDelayed
                        if (player.currentMediaItem?.mediaId != decision.mediaId) return@postDelayed
                        player.safeSeekTo(lastPlaybackPositionMs)
                        runCatching { binder.gracefulPlay() }
                            .onFailure { Timber.e(it, "Failed to resume current song retry for %s", decision.mediaId) }
                    },
                    decision.delayMs
                )
            }

            is PlaybackRecoveryHelper.Decision.SkipNext -> {
                waitingForNetwork.value = false
                networkRecoveryMediaId = null
                resumeOnNetworkRestore = false
                pauseTriggeredByNetworkWait = false
                currentSongRetryCount = 0
                showSmartMessage(decision.message)
                runCatching { player.playNext() }
                    .onFailure { Timber.e(it, "Failed to skip to next song after recovery failure") }
            }

            is PlaybackRecoveryHelper.Decision.Pause -> {
                waitingForNetwork.value = false
                networkRecoveryMediaId = null
                resumeOnNetworkRestore = false
                pauseTriggeredByNetworkWait = false
                currentSongRetryCount = 0
                showSmartMessage(decision.message)
                runCatching { player.pause() }
                    .onFailure { Timber.e(it, "Failed to pause player after unrecoverable playback issue") }
            }
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
    ) {
        if (!isServiceReady) return
        capturePlaybackSnapshot()
        Timber.d("PlayerServiceModern onPositionDiscontinuity oldPosition ${oldPosition.mediaItemIndex} newPosition ${newPosition.mediaItemIndex} reason $reason")
        if (!crossfadeHandoffInProgress &&
            (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_SKIP)
        ) {
            cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
        }
        if (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_SKIP) {
            if (preferences.getBoolean(isDiscordPresenceEnabledKey, false)) {
                val token = encryptedPreferences.getString(discordPersonalAccessTokenKey, "")
                if (token?.isNotEmpty() == true) {
                    val presenceSnapshot = currentPresenceSnapshot()
                    val now = System.currentTimeMillis()
                    discordPresenceManager?.onPlayingStateChanged(
                        presenceSnapshot.mediaItem,
                        presenceSnapshot.isPlaying,
                        presenceSnapshot.position,
                        presenceSnapshot.duration,
                        now
                    )
                }
            }
        }
        super.onPositionDiscontinuity(oldPosition, newPosition, reason)
    }

    private fun maybeSavePlayerQueue() {
        // SharedPreferences callbacks and the periodic ticker can run on an IO worker.
        // ExoPlayer queue reads must stay on its application (main) thread.
        if (Looper.myLooper() != Looper.getMainLooper()) {
            handler.post { maybeSavePlayerQueue() }
            return
        }
        if (!isPersistentQueueEnabled || !isServiceReady) return
        if (player.currentMediaItem?.isOnlineRadio == true) return
        queueSaveJob?.cancel()
        queueSaveJob = coroutineScope.launch(Dispatchers.Main.immediate) {
            // A single transition can trigger several timeline/play-state callbacks.
            delay(500L)
            if (isPersistentQueueEnabled && isServiceReady) persistPlayerQueueSnapshot()
        }
    }

    private fun updatePersistentQueueTicker() {
        persistentQueueTickerJob?.cancel()
        persistentQueueTickerJob = null
        if (!isPersistentQueueEnabled || !isServiceReady) return
        persistentQueueTickerJob = coroutineScope.launch(Dispatchers.Main.immediate) {
            while (isActive && isServiceReady && isPersistentQueueEnabled) {
                delay(30_000L)
                if (isActive && isServiceReady && isPersistentQueueEnabled) maybeSavePlayerQueue()
            }
        }
    }

    private fun persistPlayerQueueSnapshot() {
        if (!::player.isInitialized || player.mediaItemCount == 0 || player.currentMediaItem?.isOnlineRadio == true) return
        val mediaItemIndex = player.currentMediaItemIndex
        val mediaItemPosition = player.currentPosition
        val queuedMediaItems = ArrayList<QueuedMediaItem>(player.mediaItemCount)
        for (index in 0 until player.mediaItemCount) {
            queuedMediaItems += QueuedMediaItem(
                mediaItem = player.getMediaItemAt(index),
                position = if (index == mediaItemIndex) mediaItemPosition else null
            )
        }
        Database.asyncTransaction {
            queueTable.deleteAll()
            queueTable.insert(queuedMediaItems)
        }
    }

    private fun maybeResumePlaybackOnStart() {
        if (isPersistentQueueEnabled && preferences.getBoolean(resumePlaybackOnStartKey, false)) {
            Timber.d("PlayerServiceModern: resumePlaybackOnStart is disabled for wake/start safety")
        }
    }

    @ExperimentalCoroutinesApi
    @FlowPreview
    @UnstableApi
    private fun maybeRestorePlayerQueue() {
        if (!isPersistentQueueEnabled) return

        Database.asyncQuery {
            val queuedSong = runBlocking {
                queueTable.all().first()
            }

            if (queuedSong.isEmpty()) return@asyncQuery

            val index = queuedSong.indexOfFirst { it.position != null }.coerceAtLeast(0)

            runBlocking(Dispatchers.Main) {
                if (!isServiceReady) return@runBlocking
                if (!player.safeSetMediaItems(
                    queuedSong.map { mediaItem ->
                        mediaItem.mediaItem.buildUpon()
                            .setUri(sanitizePlaybackUri(mediaItem.mediaItem.mediaId))
                            .setCustomCacheKey(mediaItem.mediaItem.mediaId)
                            .build().apply {
                                mediaMetadata.extras?.putBoolean("isFromPersistentQueue", true)
                            }
                    },
                    index,
                    queuedSong[index].position ?: C.TIME_UNSET
                )) return@runBlocking
                player.safePrepare()
            }
        }
    }

    @ExperimentalCoroutinesApi
    @FlowPreview
    @UnstableApi
    private fun maybeRestoreFromDiskPlayerQueue() {
        runCatching {
            filesDir.resolve("persistentQueue.data").inputStream().use { fis ->
                ObjectInputStream(fis).use { oos ->
                    oos.readObject() as PersistentQueue
                }
            }
        }.onSuccess { queue ->
            runBlocking(Dispatchers.Main) {
                if (!isServiceReady) return@runBlocking
                if (!player.safeSetMediaItems(
                    queue.songMediaItems.map { song ->
                        song.asMediaItem.buildUpon()
                            .setUri(sanitizePlaybackUri(song.asMediaItem.mediaId))
                            .setCustomCacheKey(song.asMediaItem.mediaId)
                            .build().apply {
                                mediaMetadata.extras?.putBoolean("isFromPersistentQueue", true)
                            }
                    },
                    queue.mediaItemIndex,
                    queue.position
                )) return@runBlocking
                player.safePrepare()
            }
        }.onFailure {
            Timber.e(it.stackTraceToString())
        }
    }

    private fun maybeSaveToDiskPlayerQueue() {
        val persistentQueue = PersistentQueue(
            title = "title",
            songMediaItems = player.currentTimeline.mediaItems.map {
                PersistentSong(
                    id = it.mediaId,
                    title = it.mediaMetadata.title.toString(),
                    durationText = it.mediaMetadata.extras?.getString("durationText").toString(),
                    thumbnailUrl = it.mediaMetadata.artworkUri.toString()
                )
            },
            mediaItemIndex = player.currentMediaItemIndex,
            position = player.currentPosition
        )

        runCatching {
            filesDir.resolve("persistentQueue.data").outputStream().use { fos ->
                ObjectOutputStream(fos).use { oos ->
                    oos.writeObject(persistentQueue)
                }
            }
        }.onFailure {
            Timber.e(it.stackTraceToString())
        }.onSuccess {
            Log.d("mediaItem", "QueuePersistentEnabled Saved $persistentQueue")
        }
    }

    fun updateDownloadedState() {
        // This is also called from a download/Flow observer on Dispatchers.IO. Media3's
        // player must only be read on its application (main) thread; use the mirrored
        // media-item state instead of querying the player here.
        if (currentMediaItem.value?.isOnlineRadio == true) {
            currentSongStateDownload.value = Download.STATE_STOPPED
            return
        }
        if (currentSong.value == null) return
        val mediaId = currentSong.value!!.id
        val downloads = MyDownloadHelper.downloads.value
        currentSongStateDownload.value = downloads[mediaId]?.state ?: Download.STATE_STOPPED
        updateDefaultNotification()
    }

    fun restartForegroundOrStop() {
        binder.restartForegroundOrStop()
    }

    private fun shouldKeepServiceAlive(): Boolean {
        if (!isServiceReady) return false
        return player.currentMediaItem != null &&
            (player.isPlaying || player.playWhenReady || player.playbackState == Player.STATE_BUFFERING)
    }

    @UnstableApi
    class CustomMediaNotificationProvider(context: Context) : DefaultMediaNotificationProvider(context) {
        override fun getNotificationContentTitle(metadata: MediaMetadata): CharSequence? {
            val customMetadata = MediaMetadata.Builder()
                .setTitle(cleanPrefix(metadata.title?.toString() ?: ""))
                .build()
            return super.getNotificationContentTitle(customMetadata)
        }

        override fun getNotificationContentText(metadata: MediaMetadata): CharSequence? {
            val customMetadata = MediaMetadata.Builder()
                .setArtist(cleanPrefix(metadata.artist?.toString() ?: ""))
                .setAlbumTitle(cleanPrefix(metadata.albumTitle?.toString() ?: ""))
                .build()
            return super.getNotificationContentText(customMetadata)
        }
    }

    class NotificationDismissReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            kotlin.runCatching {
                context.stopService(context.intent<PlayerServiceModern>())
            }.onFailure {
                Timber.e("Failed NotificationDismissReceiver stopService in PlayerServiceModern ${it.stackTraceToString()}")
            }
        }
    }

    inner class NotificationActionReceiver : BroadcastReceiver() {
        @ExperimentalCoroutinesApi
        @FlowPreview
        override fun onReceive(context: Context, intent: Intent) {
            if (!isServiceReady) return
            when (intent.action) {
                Action.pause.value -> binder.gracefulPause()
                Action.play.value -> binder.gracefulPlay()
                Action.next.value -> this@PlayerServiceModern.player.playNext()
                Action.previous.value -> binder.playPreviousOrReplay()
                Action.like.value -> binder.toggleLike()
                Action.download.value -> binder.toggleDownload()
                Action.playradio.value -> startRadio()
                Action.shuffle.value -> binder.toggleShuffle()
                Action.search.value -> binder.actionSearch()
                Action.repeat.value -> binder.toggleRepeat()
            }
        }
    }

    open inner class Binder : AndroidBinder() {
        @MainThread
        fun pruneBlockedQueue() {
            if (!isServiceReady || pruningBlockedQueue || blockedQueuePruneScheduled) return
            // Let the block menu close before touching the Media3 timeline. Multiple
            // simultaneous block/queue callbacks are coalesced into one prune.
            blockedQueuePruneScheduled = true
            handler.postDelayed({
                blockedQueuePruneScheduled = false
                if (!isServiceReady || pruningBlockedQueue) return@postDelayed
                if ((0 until player.mediaItemCount).none { index ->
                        BlockedArtists.blocksSong(player.getMediaItemAt(index).asSong)
                    }) return@postDelayed
                val startedAt = SystemClock.elapsedRealtime()
                pruningBlockedQueue = true
                try {
                    cancelCrossfade()
                    BlockedArtists.removeBlockedFromQueue(player)
                } catch (error: Exception) {
                    Timber.e(error, "Could not prune blocked songs from player queue")
                } finally {
                    pruningBlockedQueue = false
                    maybeSavePlayerQueue()
                    val elapsedMs = SystemClock.elapsedRealtime() - startedAt
                    if (elapsedMs > 250L) {
                        Timber.w("Blocked queue prune took %dms for %d remaining items", elapsedMs, player.mediaItemCount)
                    }
                }
            }, 16L)
        }

        var isManuallyShuffled = false
            internal set

        val service: PlayerServiceModern
            get() = this@PlayerServiceModern

        val bitmap: Bitmap
            get() = bitmapProvider.bitmap

        val player: ExoPlayer
            get() = this@PlayerServiceModern.player

        /** Apply a newly connected account or Last.fm switch without restarting Cubic Music. */
        @MainThread
        fun refreshLastFmIntegration() {
            this@PlayerServiceModern.setupLastFmScrobbler()
            this@PlayerServiceModern.lastFmScrobbler?.onConfigurationChanged()
        }

        val sessionPlayer: ExoPlayer
            get() = this@PlayerServiceModern.sessionPlayer

        val cache: Cache
            get() = this@PlayerServiceModern.cache

        val downloadCache: Cache
            get() = MyDownloadHelper.getDownloadCache(applicationContext).also {
                this@PlayerServiceModern.downloadCache = it
            }

        @MainThread
        fun playFromDownloads(mediaItems: List<MediaItem>, selectedMediaId: String) {
            val selectedIndex = mediaItems.indexOfFirst { it.mediaId == selectedMediaId }
            if (selectedIndex < 0) {
                Timber.w("Download tap lost its selected song mediaId=%s", selectedMediaId)
                return
            }
            stopRadio()
            // A prepared second deck can otherwise finish handing off after this tap
            // and overwrite the newly selected Downloads queue.
            cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
            player.forcePlayAtIndex(mediaItems, selectedIndex)
        }

        @MainThread
        fun replayPlayedSong(item: MediaItem, historyIndex: Int? = null) {
            if (BlockedArtists.blocksSong(item.asSong)) {
                Toaster.w(BlockedArtists.blockedPlaybackMessage(item.asSong))
                return
            }
            runCatching {
                cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
                // Insert before the current item so it remains next, rather than becoming
                // a stale "previous" row that the completed-song cleanup may remove.
                val insertIndex = player.currentMediaItemIndex.coerceIn(0, player.mediaItemCount)
                player.addMediaItem(insertIndex, item)
                val history = _playedQueueItems.value
                val selectedHistoryIndex = historyIndex
                    ?.takeIf { it in history.indices && history[it] == item }
                    ?: history.indexOfLast { it == item }.takeIf { it >= 0 }
                playedHistoryCursor = selectedHistoryIndex?.let { PlayedHistoryCursor(it, item.mediaId) }
                player.seekToDefaultPosition(insertIndex)
                player.prepare()
                player.playWhenReady = true
            }.onFailure {
                playedHistoryCursor = null
                Timber.e(it, "Could not replay completed song %s", item.mediaId)
            }
        }

        @MainThread
        fun playPreviousOrReplay() {
            if (!isServiceReady || player.currentMediaItem == null) return
            val restartAfterMs = (preferences.getString(jumpPreviousKey, "3")
                ?.toLongOrNull()?.coerceIn(0L, 3_600L) ?: 3L) * 1_000L
            if (restartAfterMs > 0L && player.currentPosition > restartAfterMs) {
                cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
                player.seekTo(0L)
                return
            }
            val history = _playedQueueItems.value
            val historyCursor = playedHistoryCursor?.takeIf { cursor ->
                cursor.mediaId == player.currentMediaItem?.mediaId &&
                    cursor.index in history.indices &&
                    history[cursor.index].mediaId == cursor.mediaId
            }
            if (historyCursor != null) {
                if (historyCursor.index > 0) {
                    val previousIndex = historyCursor.index - 1
                    replayPlayedSong(history[previousIndex], previousIndex)
                } else {
                    cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
                    player.seekTo(0L)
                }
                return
            }
            playedHistoryCursor = null
            // Completed-song history is the Previous source of truth. The active queue may
            // still briefly contain a just-completed row while its asynchronous cleanup runs;
            // calling player.playPrevious() here races that cleanup and can jump to the wrong
            // queue entry instead of the song shown in the glowing Played section.
            val latestPlayedItem = history.lastOrNull()
            if (latestPlayedItem != null) {
                replayPlayedSong(latestPlayedItem, history.lastIndex)
                return
            }
            lastCompletedTransition = null
            if (player.hasPreviousMediaItem()) {
                cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
                player.playPrevious()
                return
            }
            cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
            player.seekTo(0L)
        }

        val sleepTimerMillisLeft: StateFlow<Long?>?
            get() = timerJob?.millisLeft

        val displayedMediaItem: MediaItem?
            get() = this@PlayerServiceModern.displayedMediaItem()

        val displayedPositionAndDuration: Pair<Long, Long>
            get() {
                val state = _crossfadeState.value
                val useIncoming =
                    state.phase == CrossfadePhase.HANDOFF ||
                        (
                            state.phase == CrossfadePhase.FADING &&
                                state.displayOwner == CrossfadeDisplayOwner.INCOMING
                        )
                val duration = when {
                    useIncoming -> state.incomingDurationMs
                    state.phase == CrossfadePhase.FADING -> state.outgoingDurationMs
                    else -> player.duration
                }.coerceAtLeast(1L)
                val position = when {
                    useIncoming -> state.incomingPositionMs
                    state.phase == CrossfadePhase.FADING -> state.outgoingPositionMs
                    else -> player.currentPosition
                }.coerceIn(0L, duration)
                return position to duration
            }

        fun startSleepTimer(delayMillis: Long) {
            timerJob?.cancel()
            timerJob = coroutineScope.timer(delayMillis) {
                val notification = NotificationCompat
                    .Builder(this@PlayerServiceModern, SleepTimerNotificationChannelId)
                    .setContentTitle(getString(R.string.sleep_timer_ended))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(true)
                    .setSmallIcon(R.drawable.ic_launcher_monochrome)
                    .build()

                notificationManager?.notify(SleepTimerNotificationId, notification)
                // A sleep timer ends playback; it must not terminate the whole
                // process (which also closes an open UI and loses live diagnostics).
                cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
                stopRadio()
                player.pause()
                player.playWhenReady = false
                timerJob = null
            }
        }

        fun cancelSleepTimer() {
            timerJob?.cancel()
            timerJob = null
        }

        private var radioJob: Job? = null
        private var radioRequestGeneration = 0

        var isLoadingRadio by mutableStateOf(false)
            private set

        fun startRadio(
            mediaItem: MediaItem,
            append: Boolean = false,
            endpoint: NavigationEndpoint.Endpoint.Watch? = null
        ) {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                handler.post { startRadio(mediaItem, append, endpoint) }
                return
            }

            if (BlockedArtists.blocksSong(mediaItem.asSong)) {
                Toaster.w(BlockedArtists.blockedPlaybackMessage(mediaItem.asSong))
                return
            }

            this.stopRadio()
            if (!mediaItem.isPlayable()) {
                Toaster.w("This song source is invalid and cannot be played")
                Timber.w("startRadio skipped invalid media item: %s", mediaItem.mediaId)
                return
            }
            val sanitizedMediaItem = mediaItem.buildUpon()
                .setUri(
                    sanitizePlaybackUri(
                        mediaItem.localConfiguration?.uri?.toString()
                            ?.takeIf { it.isNotBlank() }
                            ?: mediaItem.mediaId
                    )
                )
                .build()
            val sourceVideoId = sanitizedMediaItem.mediaId.substringAfterLast("/")

            if (player.currentMediaItem?.mediaId != sanitizedMediaItem.mediaId)
                player.forcePlay(sanitizedMediaItem)

            val requestGeneration = ++radioRequestGeneration
            isLoadingRadio = true
            Timber.i(
                "Starting song radio seed=%s append=%s endpointPlaylist=%s",
                sanitizedMediaItem.mediaId,
                append,
                endpoint?.playlistId
            )
            radioJob = coroutineScope.launch {
                try {
                    var playlistId = endpoint?.playlistId
                    val directResult = if (playlistId.isNullOrBlank()) {
                        Innertube.nextPage(NextBody(videoId = sourceVideoId))
                    } else null
                    directResult?.onFailure { failure ->
                        Timber.w(failure, "Song radio related request failed for seed=%s", sourceVideoId)
                    }
                    if (playlistId.isNullOrBlank() && directResult == null) {
                        Timber.w("Song radio related request returned no response for seed=%s", sourceVideoId)
                    }
                    val directItems = if (playlistId.isNullOrBlank()) {
                        directResult?.getOrNull()?.itemsPage?.items.orEmpty()
                    } else emptyList()
                    if (playlistId.isNullOrBlank()) {
                        playlistId = directItems.firstOrNull()?.info?.endpoint?.playlistId
                    }
                    val playlistItems = playlistId?.takeIf { it.isNotBlank() }?.let { id ->
                        val playlistResult = Innertube.nextPage(NextBody(videoId = sourceVideoId, playlistId = id))
                        playlistResult?.onFailure { failure ->
                            Timber.w(failure, "Song radio playlist request failed for seed=%s playlist=%s", sourceVideoId, id)
                        }
                        playlistResult?.getOrNull()?.itemsPage?.items.orEmpty()
                    }.orEmpty()
                    val fallbackDirectItems = if (
                        playlistItems.isEmpty() && directItems.isEmpty()
                    ) {
                        val fallbackResult = Innertube.nextPage(NextBody(videoId = sourceVideoId))
                        fallbackResult?.onFailure { failure ->
                            Timber.w(failure, "Song radio fallback request failed for seed=%s", sourceVideoId)
                        }
                        fallbackResult?.getOrNull()?.itemsPage?.items.orEmpty()
                    } else emptyList()
                    (playlistItems.ifEmpty { directItems }.ifEmpty { fallbackDirectItems })
                            .map(Innertube.SongItem::asMediaItem)
                            .filterNot { BlockedArtists.blocksSong(it.asSong) }
                            .distinctBy { it.mediaId }
                            .let { relatedSongs ->
                                Database.asyncTransaction {
                                    relatedSongs.forEach(::insertIgnore)
                                }

                                val currentQueue = withContext(Dispatchers.Main) {
                                    player.mediaItems.fastMap(MediaItem::mediaId)
                                }

                                relatedSongs.filter {
                                    it.mediaId != sanitizedMediaItem.mediaId && (!append || it.mediaId !in currentQueue)
                                }
                            }
                            .takeIf { it.isNotEmpty() }
                            ?.also {
                                withContext(Dispatchers.Main) {
                                    if (!isServiceReady) return@withContext
                                    if (requestGeneration != radioRequestGeneration) {
                                        Timber.d("Discarded stale song radio result for seed=%s", sanitizedMediaItem.mediaId)
                                        return@withContext
                                    }
                                    val currentIndex = player.currentMediaItemIndex
                                    if (!append && currentIndex in 0 until player.mediaItemCount) {
                                        if (currentIndex != 0) player.moveMediaItem(currentIndex, 0)
                                        // Moving the seed to the front changes its index.
                                        // Remove every old queue row after the moved seed,
                                        // not after the stale pre-move index.
                                        if (player.mediaItemCount > 1) {
                                            player.removeMediaItems(1, player.mediaItemCount)
                                        }
                                    }

                                    // The selected queue limit applies to every source of radio
                                    // additions, including automatic refills and Discover.
                                    val queueLimit = preferences
                                        .getEnum(maxSongsInQueueKey, MaxSongs.`500`)
                                        .toInt()
                                    val availableSlots = (queueLimit - player.mediaItemCount).coerceAtLeast(0)
                                    if (availableSlots > 0) {
                                        val queuedIds = player.mediaItems.mapTo(mutableSetOf()) { item -> item.mediaId }
                                        val additions = it
                                            .filterNot { item -> item.mediaId in queuedIds }
                                            .take(availableSlots)
                                        if (additions.isNotEmpty()) player.addMediaItems(additions)
                                        Timber.i(
                                            "Song radio added %d/%d recommendations for seed=%s append=%s queueSize=%d",
                                            additions.size,
                                            it.size,
                                            sanitizedMediaItem.mediaId,
                                            append,
                                            player.mediaItemCount
                                        )
                                    } else {
                                        Timber.w(
                                            "Song radio could not add recommendations: queue limit reached seed=%s limit=%d",
                                            sanitizedMediaItem.mediaId,
                                            queueLimit
                                        )
                                    }
                                }
                            }
                            ?: run {
                                Timber.w("Song radio returned no recommendations for seed=%s", sanitizedMediaItem.mediaId)
                                withContext(Dispatchers.Main.immediate) {
                                    if (requestGeneration == radioRequestGeneration) {
                                        Toaster.w("No related songs were returned. Try another song.")
                                    }
                                }
                            }

                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Timber.w(failure, "Song radio queue request failed for seed=%s", sanitizedMediaItem.mediaId)
                    withContext(Dispatchers.Main.immediate) {
                        if (requestGeneration == radioRequestGeneration) {
                            Toaster.w("Could not load song radio. Check your connection and try again.")
                        }
                    }
                } finally {
                    withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) {
                        if (requestGeneration == radioRequestGeneration) {
                            isLoadingRadio = false
                            if (isServiceReady && player.currentMediaItem?.mediaId == sanitizedMediaItem.mediaId &&
                                player.playbackState == Player.STATE_ENDED && player.playWhenReady
                            ) {
                                if (player.hasNextMediaItem()) {
                                    player.seekToNextMediaItem()
                                    player.prepare()
                                    player.play()
                                } else {
                                    player.pause()
                                }
                            }
                        }
                    }
                }
            }
        }

        fun startRadio(
            song: Song,
            append: Boolean = false,
            endpoint: NavigationEndpoint.Endpoint.Watch? = null
        ) = startRadio(song.asMediaItem, append, endpoint)

        fun stopRadio() {
            radioRequestGeneration++
            isLoadingRadio = false
            radioJob?.cancel()
            radio = null
        }

        @MainThread
        fun gracefulPause() {
            if (casting.value) { player.pause(); return }
            clearPendingAudioFocusResume("binder pause")
            cancelCrossfade(phase = if (isCrossfadeEnabled) CrossfadePhase.IDLE else CrossfadePhase.DISABLED)
            val duration = preferences.getEnum(playbackFadeAudioDurationKey, DurationInMilliseconds.Disabled)
            player.fadeOutEffect(duration.asMillis)
            schedulePlaybackAudioFocusAbandon("binder pause", duration.asMillis + 50L)
        }

        @MainThread
        fun gracefulPlay() {
            if (casting.value) { player.play(); return }
            if (!requestPlaybackAudioFocus("binder")) return
            val duration = preferences.getEnum(playbackFadeAudioDurationKey, DurationInMilliseconds.Disabled)
            player.fadeInEffect(duration.asMillis)
            startCrossfadeMonitor()
        }

        fun restartForegroundOrStop() {
            runCatching {
                updateDefaultNotification()
                if (!shouldKeepServiceAlive()) {
                    Timber.d(
                        "PlayerServiceModern.restartForegroundOrStop stopping service playbackState=%s playWhenReady=%s mediaId=%s queueSize=%s",
                        if (isServiceReady) player.playbackState else -1,
                        if (isServiceReady) player.playWhenReady else false,
                        if (isServiceReady) player.currentMediaItem?.mediaId else null,
                        if (isServiceReady) player.mediaItemCount else 0
                    )
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    Timber.d(
                        "PlayerServiceModern.restartForegroundOrStop keeping service playbackState=%s playWhenReady=%s mediaId=%s queueSize=%s",
                        if (isServiceReady) player.playbackState else -1,
                        if (isServiceReady) player.playWhenReady else false,
                        if (isServiceReady) player.currentMediaItem?.mediaId else null,
                        if (isServiceReady) player.mediaItemCount else 0
                    )
                }
            }.onFailure {
                Timber.e(it, "PlayerServiceModern restartForegroundOrStop failed")
            }
        }

        @kotlin.OptIn(FlowPreview::class)
        fun toggleLike() {
            if (currentMediaItem.value?.isOnlineRadio == true) {
                OnlineRadioController.state.value.currentStation?.let(OnlineRadioController::toggleFavorite)
                updateDefaultNotification()
                return
            }
            coroutineScope.launch(Dispatchers.IO) {
                currentMediaItem.value?.let { mediaItem ->
                    app.kreate.android.me.knighthat.sync.YouTubeSync.toggleSongLike(
                        this@PlayerServiceModern,
                        mediaItem
                    )
                    updateDefaultNotification()
                }
            }
        }

        fun toggleDownload() {
            if (currentMediaItem.value?.isOnlineRadio == true) return
            manageDownload(
                context = this@PlayerServiceModern,
                mediaItem = currentMediaItem.value ?: return,
                downloadState = currentSongStateDownload.value == Download.STATE_COMPLETED
            )
        }

        fun toggleRepeat() {
            player.toggleRepeatMode()
            updateDefaultNotification()
        }

        fun toggleShuffle() {
            player.toggleShuffleMode()
            updateDefaultNotification()
        }

        fun actionSearch() {
            startActivity(
                Intent(applicationContext, MainActivity::class.java)
                    .setAction(MainActivity.action_search)
                    .setFlags(FLAG_ACTIVITY_NEW_TASK + FLAG_ACTIVITY_CLEAR_TASK)
            )
            Timber.d("PlayerServiceModern actionSearch")
        }
    }

    @JvmInline
    value class Action(val value: String) {
        val pendingIntent: PendingIntent
            get() = PendingIntent.getBroadcast(
                appContext(),
                100,
                Intent(value).setPackage(appContext().packageName),
                PendingIntent.FLAG_UPDATE_CURRENT.or(if (isAtLeastAndroid6) PendingIntent.FLAG_IMMUTABLE else 0)
            )

        companion object {
            val pause = Action("it.fast4x.rimusic.pause")
            val play = Action("it.fast4x.rimusic.play")
            val next = Action("it.fast4x.rimusic.next")
            val previous = Action("it.fast4x.rimusic.previous")
            val like = Action("it.fast4x.rimusic.like")
            val download = Action("it.fast4x.rimusic.download")
            val playradio = Action("it.fast4x.rimusic.playradio")
            val shuffle = Action("it.fast4x.rimusic.shuffle")
            val search = Action("it.fast4x.rimusic.search")
            val repeat = Action("it.fast4x.rimusic.repeat")
        }
    }

    companion object {
        const val NotificationId = 1001
        const val NotificationChannelId = "default_channel_id"

        const val SleepTimerNotificationId = 1002
        const val SleepTimerNotificationChannelId = "sleep_timer_channel_id"

        val PlayerErrorsToReload = arrayOf(416, 4003)
        val PlayerErrorsToSkip = arrayOf(2000)

        const val ROOT = "root"
        const val SONG = "song"
        const val ARTIST = "artist"
        const val ALBUM = "album"
        const val PLAYLIST = "playlist"
        const val SEARCHED = "searched"

        const val CACHE_DIRNAME = "exoplayer"
    }
}
