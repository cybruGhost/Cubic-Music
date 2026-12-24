package app.it.fast4x.rimusic.ui.screens.rewind

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioAttributes as PlatformAudioAttributes
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import app.it.fast4x.rimusic.LocalPlayerServiceBinder
import app.it.fast4x.rimusic.enums.AudioQualityFormat
import app.it.fast4x.rimusic.models.Song
import app.it.fast4x.rimusic.utils.asMediaItem
import app.it.fast4x.rimusic.utils.durationTextToMillis
import app.it.fast4x.rimusic.utils.isConnectionMetered
import app.it.fast4x.rimusic.utils.isYouTubeVideoId
import app.kreate.android.service.BoundedDownloadDataSource
import app.kreate.android.service.CubicPlaybackResolver
import app.kreate.android.service.createCubicPlaybackResolvingDataSourceFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val PreviewResolveTimeoutMs = 20_000L
private const val PreviewReadyTimeoutMs = 10_000L
private const val FadeSteps = 15
private const val FadeOutStepMs = 40L
private const val PreviewRetryBackoffMs = 2_000L

/** Editorial pacing by story chapter, not a claim to know a song's chorus or genre. */
internal enum class RewindAudioCue(
    val dwellMs: Long,
    val startFraction: Float,
    val crossfadeMs: Long,
) {
    Opening(24_000L, 0f, 1_200L),
    Favorite(24_000L, .16f, 1_200L),
    NumberOne(30_000L, 0f, 1_300L),
    Artist(30_000L, .20f, 1_200L),
    Countdown(16_000L, .30f, 850L),
    DeepCuts(17_000L, .38f, 950L),
    Reflection(28_000L, .22f, 1_400L),
    Discovery(20_000L, .32f, 1_050L),
    Album(26_000L, .16f, 1_250L),
    Finale(30_000L, .40f, 1_500L),
}

private fun previewStartMs(durationMs: Long, cue: RewindAudioCue): Long {
    if (durationMs < 75_000L || cue.startFraction <= 0f) return 0L
    // Never seek into the outro or leave less than one complete chapter excerpt.
    val latestSafeStart = durationMs - cue.dwellMs - cue.crossfadeMs - 2_000L
    if (latestSafeStart <= 0L) return 0L
    return minOf((durationMs * cue.startFraction).toLong(), latestSafeStart, 90_000L)
        .coerceAtLeast(0L)
}

/** Keeps the story's sample separate from the service player and its queue. */
@UnstableApi
private class RewindTopSongAudioSession(private val appContext: Context) {
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val focusHandler = Handler(Looper.getMainLooper())
    private var focusHeld = false
    private var focusSuspended = false
    private var resumeOnFocusGain = false
    private var released = false
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        focusHandler.post {
            if (released) return@post
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    focusSuspended = false
                    if (resumeOnFocusGain && currentSongId != null) {
                        resumeOnFocusGain = false
                        currentSongStartedAtMs = SystemClock.elapsedRealtime()
                        player.play()
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    focusSuspended = true
                    resumeOnFocusGain = player.isPlaying
                    decks.forEach(ExoPlayer::pause)
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    resumeOnFocusGain = false
                    focusHeld = false
                    focusSuspended = false
                    decks.forEach(ExoPlayer::pause)
                }
            }
        }
    }
    private val focusRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                PlatformAudioAttributes.Builder()
                    .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                    .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener, focusHandler)
            .build()
    } else null

    @Suppress("DEPRECATION")
    fun requestFocus(): Boolean {
        if (focusHeld) return !focusSuspended
        val result = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioManager.requestAudioFocus(checkNotNull(focusRequest))
            } else {
                audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        }.getOrElse {
            Timber.w(it, "Rewind could not request audio focus")
            return false
        }
        focusHeld = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (focusHeld) focusSuspended = false
        return focusHeld
    }

    val hasFocus: Boolean get() = focusHeld
    val canPlayAudio: Boolean get() = focusHeld && !focusSuspended

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        if (!focusHeld) return
        focusHeld = false
        focusSuspended = false
        resumeOnFocusGain = false
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioManager.abandonAudioFocusRequest(checkNotNull(focusRequest))
            } else {
                audioManager.abandonAudioFocus(focusListener)
            }
        }.onFailure { Timber.w(it, "Rewind could not abandon audio focus") }
    }

    private val upstreamFactory = createCubicPlaybackResolvingDataSourceFactory(
        context = appContext,
        audioQualityFormat = AudioQualityFormat.Auto,
        maintainSongMetadata = false,
    )
    private fun newPlayer() = ExoPlayer.Builder(appContext)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            false, // One Rewind session owns focus; two independent decks must overlap to fade.
        )
        .build()
        .apply {
            repeatMode = Player.REPEAT_MODE_OFF
            volume = 0f
        }

    private val decks = arrayOf(newPlayer(), newPlayer())
    private var activeDeckIndex = 0
    private var pendingDeckIndex: Int? = null
    private var pendingSongId: String? = null
    val player: ExoPlayer get() = decks[activeDeckIndex]
    fun pendingPlayerOrNull(): ExoPlayer? = pendingDeckIndex?.let(decks::get)

    private var pausedMainPlayer: Player? = null
    private var pausedMainMediaId: String? = null
    private var pausedMainIndex: Int = C.INDEX_UNSET
    var currentSongId: String? = null
        private set
    var currentSongStartedAtMs: Long = 0L
        private set
    val hasPausedMain: Boolean get() = pausedMainPlayer != null
    var currentSessionKey: String? = null
        private set

    fun beginSession(sessionKey: String): Boolean {
        if (currentSessionKey == sessionKey) return false
        currentSessionKey = sessionKey
        return true
    }

    fun markChapterStart() {
        if (currentSongId != null) currentSongStartedAtMs = SystemClock.elapsedRealtime()
    }

    fun clearSession() {
        currentSessionKey = null
    }

    fun prepareSong(songId: String, uri: Uri, online: Boolean): ExoPlayer {
        discardPreparedSong()
        val nextIndex = 1 - activeDeckIndex
        val nextPlayer = decks[nextIndex]
        val dataSourceFactory = if (online) {
            DataSource.Factory {
                BoundedDownloadDataSource(
                    upstream = upstreamFactory.createDataSource(),
                    resolve = { it },
                )
            }
        } else {
            upstreamFactory
        }
        val mediaItem = MediaItem.Builder()
            .setMediaId(songId)
            .setUri(uri)
            .build()
        nextPlayer.volume = 0f
        nextPlayer.setMediaSource(ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem))
        nextPlayer.prepare()
        pendingDeckIndex = nextIndex
        pendingSongId = songId
        return nextPlayer
    }

    suspend fun promotePreparedSong(crossfadeMs: Long) {
        val nextIndex = pendingDeckIndex ?: return
        val incoming = decks[nextIndex]
        val outgoing = player
        val outgoingVolume = outgoing.volume.coerceIn(0f, 1f)
        try {
            repeat(FadeSteps) { step ->
                val progress = (step + 1f) / FadeSteps
                val angle = progress * PI.toFloat() / 2f
                incoming.volume = sin(angle)
                outgoing.volume = if (outgoing.isPlaying) outgoingVolume * cos(angle) else 0f
                delay((crossfadeMs / FadeSteps).coerceAtLeast(25L))
            }
            outgoing.volume = 0f
            outgoing.stop()
            activeDeckIndex = nextIndex
            currentSongId = pendingSongId
            currentSongStartedAtMs = SystemClock.elapsedRealtime()
            pendingDeckIndex = null
            pendingSongId = null
            incoming.volume = 1f
        } catch (cancelled: CancellationException) {
            // The screen may be disposed during a fade. Leave the outgoing deck intact
            // and let the caller discard the prepared deck in its finally block.
            if (!released) {
                incoming.volume = 0f
                outgoing.volume = outgoingVolume
            }
            throw cancelled
        }
    }

    fun discardPreparedSong() {
        val index = pendingDeckIndex ?: return
        if (!released && index != activeDeckIndex) {
            decks[index].volume = 0f
            decks[index].stop()
        }
        pendingDeckIndex = null
        pendingSongId = null
    }

    fun stopPreview() {
        decks.forEach { deck ->
            deck.volume = 0f
            deck.stop()
        }
        abandonFocus()
        currentSongId = null
        currentSongStartedAtMs = 0L
        discardPreparedSong()
    }

    fun pauseMain(mainPlayer: Player?) {
        if (pausedMainPlayer != null) return
        if (mainPlayer?.isPlaying != true) return
        pausedMainPlayer = mainPlayer
        pausedMainMediaId = mainPlayer.currentMediaItem?.mediaId
        pausedMainIndex = mainPlayer.currentMediaItemIndex
        mainPlayer.pause()
    }

    fun forgetMainPause() {
        pausedMainPlayer = null
        pausedMainMediaId = null
        pausedMainIndex = C.INDEX_UNSET
    }

    fun restoreMain() {
        val mainPlayer = pausedMainPlayer
        val mediaId = pausedMainMediaId
        val mediaIndex = pausedMainIndex
        forgetMainPause()
        runCatching {
            if (mainPlayer != null && mediaId != null &&
                mainPlayer.currentMediaItem?.mediaId == mediaId &&
                mainPlayer.currentMediaItemIndex == mediaIndex && !mainPlayer.isPlaying
            ) mainPlayer.play()
        }
    }

    fun release() {
        released = true
        stopPreview()
        decks.forEach(ExoPlayer::release)
        restoreMain()
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun RewindTopSongAudio(
    songs: List<Song>,
    fallbackSongs: List<Song>,
    sessionKey: String,
    cue: RewindAudioCue,
    rotateSongs: Boolean = true,
    active: Boolean,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainPlayer = LocalPlayerServiceBinder.current?.player
    val session = remember(context) { RewindTopSongAudioSession(context.applicationContext) }
    var foreground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> foreground = true
                Lifecycle.Event.ON_STOP -> foreground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(session) {
        onDispose { session.release() }
    }

    val chapterSongs = remember(songs) { songs.distinctBy(Song::id).take(12) }
    val recoverySongs = remember(fallbackSongs, chapterSongs) {
        fallbackSongs.asSequence()
            .filterNot { fallback -> chapterSongs.any { it.id == fallback.id } }
            .distinctBy(Song::id)
            .take(12)
            .toList()
    }
    val chapterIds = remember(chapterSongs) { chapterSongs.map(Song::id) }
    val recoveryIds = remember(recoverySongs) { recoverySongs.map(Song::id) }
    val shouldPlay = active && foreground && (chapterSongs.isNotEmpty() || recoverySongs.isNotEmpty())

    LaunchedEffect(shouldPlay, sessionKey, cue, chapterIds, recoveryIds, rotateSongs, mainPlayer) {
        val currentPreview = session.player
        if (!shouldPlay) {
            val startingVolume = currentPreview.volume
            if (currentPreview.isPlaying && startingVolume > 0f) {
                repeat(FadeSteps) { step ->
                    currentPreview.volume = startingVolume * (1f - (step + 1f) / FadeSteps)
                    delay(FadeOutStepMs)
                }
            }
            session.stopPreview()
            session.clearSession()
            session.restoreMain()
            return@LaunchedEffect
        }

        if (session.beginSession(sessionKey)) session.markChapterStart()
        var pendingDiscardNeeded = true
        try {
            suspend fun resolveKeepingCurrentAudible(song: Song, online: Boolean): Uri? = coroutineScope {
                val pendingUri = async { resolveTopSongUri(context, song, online) }
                var interruptedByMainPlayback = false
                while (!pendingUri.isCompleted) {
                    if (session.hasPausedMain && mainPlayer?.isPlaying == true) {
                        interruptedByMainPlayback = true
                        pendingUri.cancel()
                        break
                    }
                    val outgoing = session.player
                    if (session.canPlayAudio && outgoing.playbackState == Player.STATE_ENDED &&
                        outgoing.currentMediaItem != null) {
                        outgoing.seekTo(0L)
                        outgoing.play()
                    }
                    delay(80L)
                }
                if (interruptedByMainPlayback) null else pendingUri.await()
            }

            suspend fun waitUntilReady(incoming: ExoPlayer): Boolean = withTimeoutOrNull(PreviewReadyTimeoutMs) {
                while (incoming.playbackState != Player.STATE_READY && incoming.playerError == null) {
                    if (session.hasPausedMain && mainPlayer?.isPlaying == true) return@withTimeoutOrNull false
                    val outgoing = session.player
                    if (session.canPlayAudio && outgoing.playbackState == Player.STATE_ENDED &&
                        outgoing.currentMediaItem != null) {
                        outgoing.seekTo(0L)
                        outgoing.play()
                    }
                    delay(100L)
                }
                incoming.playbackState == Player.STATE_READY
            } == true

            suspend fun seekToChapterMoment(incoming: ExoPlayer, song: Song): Boolean {
                if (!incoming.isCurrentMediaItemSeekable) return true
                val knownDuration = incoming.duration.takeIf { it > 0L }
                    ?: durationTextToMillis(song.durationText.orEmpty())
                val offset = previewStartMs(knownDuration, cue)
                if (offset == 0L) return true
                incoming.seekTo(offset)
                return waitUntilReady(incoming)
            }

            suspend fun startFrom(candidates: List<Song>): Song? {
                for (song in candidates) {
                    val activeDeck = session.player
                    if (session.currentSongId == song.id && activeDeck.isPlaying) return song

                    val online = song.id.isYouTubeVideoId()
                    val uri = resolveKeepingCurrentAudible(song, online) ?: continue
                    pendingDiscardNeeded = true
                    val incoming = try {
                        session.prepareSong(song.id, uri, online)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Timber.w(error, "Rewind preview could not be queued for %s", song.id)
                        continue
                    }
                    if (!waitUntilReady(incoming) || !seekToChapterMoment(incoming, song)) {
                        Timber.w(incoming.playerError, "Rewind preview could not prepare %s", song.id)
                        session.discardPreparedSong()
                        continue
                    }

                    // A resumed main player is a deliberate user action. Never steal focus back.
                    if (session.hasPausedMain && mainPlayer?.isPlaying == true) {
                        session.discardPreparedSong()
                        session.stopPreview()
                        session.forgetMainPause()
                        return null
                    }

                    session.pauseMain(mainPlayer)
                    if (!session.requestFocus()) {
                        session.discardPreparedSong()
                        session.restoreMain()
                        return null
                    }
                    incoming.play()
                    val started = withTimeoutOrNull(5_000L) {
                        while (!incoming.isPlaying && incoming.playerError == null) delay(100L)
                        incoming.isPlaying
                    } == true
                    if (!started) {
                        Timber.w(incoming.playerError, "Rewind preview failed to start %s", song.id)
                        session.discardPreparedSong()
                        if (!session.player.isPlaying) {
                            session.stopPreview()
                            session.restoreMain()
                        }
                        continue
                    }

                    session.promotePreparedSong(cue.crossfadeMs)
                    pendingDiscardNeeded = false
                    return song
                }
                return null
            }

            suspend fun prepareNextFrom(pool: List<Song>, startIndex: Int): Pair<Song, Int>? {
                for (offset in 1 until pool.size) {
                    if (session.hasPausedMain && mainPlayer?.isPlaying == true) return null
                    val candidateIndex = (startIndex + offset) % pool.size
                    val candidate = pool[candidateIndex]
                    if (candidate.id == session.currentSongId) continue

                    val online = candidate.id.isYouTubeVideoId()
                    val uri = resolveKeepingCurrentAudible(candidate, online) ?: continue
                    val incoming = try {
                        session.prepareSong(candidate.id, uri, online)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Timber.w(error, "Rewind next preview could not be queued for %s", candidate.id)
                        continue
                    }

                    if (waitUntilReady(incoming) && seekToChapterMoment(incoming, candidate)) return candidate to candidateIndex

                    Timber.w(incoming.playerError, "Rewind next preview could not prepare %s", candidate.id)
                    session.discardPreparedSong()
                }
                return null
            }

            val alreadyPlayingChapterSong = chapterSongs.firstOrNull {
                it.id == session.currentSongId && session.player.isPlaying
            }
            var selectedSong = alreadyPlayingChapterSong ?: startFrom(chapterSongs)
            var rotationPool = chapterSongs
            if (selectedSong == null) {
                selectedSong = startFrom(recoverySongs)
                rotationPool = recoverySongs
            }

            if (selectedSong == null) {
                // Keep the outgoing deck audible if every new URL is temporarily unavailable.
                // It is safer than stopping music during a swipe and reports gracefully.
                Timber.w("Rewind chapter %s had no immediately playable candidate", sessionKey)
                val outgoing = session.player
                while (outgoing.isPlaying && mainPlayer?.isPlaying != true) delay(250L)
                if (mainPlayer?.isPlaying == true) {
                    session.stopPreview()
                    session.forgetMainPause()
                } else {
                    val restoreMain = session.hasFocus
                    session.stopPreview()
                    if (restoreMain) session.restoreMain() else session.forgetMainPause()
                }
                return@LaunchedEffect
            }

            if (!rotateSongs) {
                while (true) {
                    delay(150L)
                    when {
                        !session.hasFocus -> {
                            session.stopPreview()
                            session.forgetMainPause()
                            return@LaunchedEffect
                        }
                        session.hasPausedMain && mainPlayer?.isPlaying == true -> {
                            session.stopPreview()
                            session.forgetMainPause()
                            return@LaunchedEffect
                        }
                        session.player.playerError != null -> {
                            Timber.w(session.player.playerError, "Rewind single-song preview failed")
                            session.stopPreview()
                            session.restoreMain()
                            return@LaunchedEffect
                        }
                        session.player.playbackState == Player.STATE_ENDED -> {
                            session.stopPreview()
                            session.restoreMain()
                            return@LaunchedEffect
                        }
                    }
                }
            }

            // Include the recovery pool after the chapter's intended picks. This keeps the story
            // soundtrack moving if a chapter has only one valid song or one stream expires.
            rotationPool = (rotationPool + recoverySongs).distinctBy(Song::id).take(16)
            var currentIndex = rotationPool.indexOfFirst { it.id == selectedSong.id }.coerceAtLeast(0)
            if (rotationPool.size <= 1) {
                // Never loop a lone preview. Let the selected song finish naturally.
                while (true) {
                    delay(150L)
                    when {
                        !session.hasFocus -> {
                            session.stopPreview()
                            session.forgetMainPause()
                            return@LaunchedEffect
                        }
                        session.hasPausedMain && mainPlayer?.isPlaying == true -> {
                            session.stopPreview()
                            session.forgetMainPause()
                            return@LaunchedEffect
                        }
                        session.player.playerError != null ||
                            session.player.playbackState == Player.STATE_ENDED -> {
                            session.stopPreview()
                            session.restoreMain()
                            return@LaunchedEffect
                        }
                    }
                }
            }

            while (true) {
                // Resolve and buffer on the silent deck before this chapter's handoff point.
                val next = prepareNextFrom(rotationPool, currentIndex)
                if (mainPlayer?.isPlaying == true) {
                    session.discardPreparedSong()
                    session.stopPreview()
                    session.forgetMainPause()
                    return@LaunchedEffect
                }
                if (next == null) {
                    Timber.w("Rewind chapter %s exhausted preview fallbacks; retrying while current preview continues", sessionKey)
                    if (!session.hasFocus) {
                        session.stopPreview()
                        session.forgetMainPause()
                        return@LaunchedEffect
                    }
                    val outgoing = session.player
                    if (outgoing.playerError != null) {
                        session.stopPreview()
                        session.restoreMain()
                        return@LaunchedEffect
                    }
                    if (session.canPlayAudio && outgoing.playbackState == Player.STATE_ENDED &&
                        outgoing.currentMediaItem != null) {
                        outgoing.seekTo(0L)
                        outgoing.play()
                    }
                    delay(PreviewRetryBackoffMs)
                    continue
                }
                pendingDiscardNeeded = true

                val nowMs = SystemClock.elapsedRealtime()
                val remainingTrackMs = session.player.duration.takeIf { it > 0L }
                    ?.minus(session.player.currentPosition)
                    ?.coerceAtLeast(0L)
                val chapterHandoffAtMs = session.currentSongStartedAtMs + cue.dwellMs - cue.crossfadeMs
                val endHandoffAtMs = remainingTrackMs?.let { nowMs + (it - cue.crossfadeMs).coerceAtLeast(0L) }
                    ?: Long.MAX_VALUE
                val handoffAtMs = minOf(chapterHandoffAtMs, endHandoffAtMs)
                while (SystemClock.elapsedRealtime() < handoffAtMs) {
                    delay(80L)
                    when {
                        session.hasPausedMain && mainPlayer?.isPlaying == true -> {
                            session.discardPreparedSong()
                            session.stopPreview()
                            session.forgetMainPause()
                            return@LaunchedEffect
                        }
                        session.player.playerError != null -> break
                        session.player.playbackState == Player.STATE_ENDED -> break
                    }
                }

                // A transient audio-focus loss pauses the story rather than letting its silent
                // deck steal audio from navigation, calls or another app.
                while (session.hasFocus && !session.canPlayAudio && mainPlayer?.isPlaying != true) {
                    delay(100L)
                }
                if (!session.hasFocus || mainPlayer?.isPlaying == true) {
                    session.discardPreparedSong()
                    session.stopPreview()
                    session.forgetMainPause()
                    return@LaunchedEffect
                }

                // promotePreparedSong performs the equal-power fade only after this deck starts.
                val incoming = session.pendingPlayerOrNull()
                if (incoming == null) continue
                incoming.play()
                val started = withTimeoutOrNull(PreviewReadyTimeoutMs) {
                    while (!incoming.isPlaying && incoming.playerError == null) {
                        val outgoing = session.player
                        if (session.canPlayAudio && outgoing.playbackState == Player.STATE_ENDED &&
                            outgoing.currentMediaItem != null) {
                            outgoing.seekTo(0L)
                            outgoing.play()
                        }
                        delay(80L)
                    }
                    incoming.isPlaying
                } == true
                if (!started) {
                    Timber.w(incoming.playerError, "Rewind prepared preview failed to start")
                    session.discardPreparedSong()
                    if (session.player.playbackState == Player.STATE_ENDED) {
                        session.player.seekTo(0L)
                        session.player.play()
                    }
                    continue
                }

                session.promotePreparedSong(cue.crossfadeMs)
                currentIndex = next.second
                pendingDiscardNeeded = false
            }
        } finally {
            if (pendingDiscardNeeded) session.discardPreparedSong()
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private suspend fun resolveTopSongUri(context: Context, song: Song, online: Boolean): Uri? {
    if (!online) return song.asMediaItem.localConfiguration?.uri?.takeIf {
        it.scheme == "content" || it.scheme == "file"
    }
    return withContext(Dispatchers.IO) {
        withTimeoutOrNull(PreviewResolveTimeoutMs) {
            try {
                CubicPlaybackResolver.preload(
                    videoId = song.id,
                    audioQualityFormat = AudioQualityFormat.Auto,
                    connectionMetered = context.isConnectionMetered(),
                )
                Uri.parse("https://music.youtube.com/watch?v=${song.id}")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Timber.w(error, "Rewind top-song stream unavailable for %s", song.id)
                null
            }
        }
    }
}
