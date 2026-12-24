package app.it.fast4x.rimusic.ui.screens.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import app.it.fast4x.rimusic.service.modern.PlayerServiceModern
import app.it.fast4x.rimusic.utils.DisposableListener
import app.it.fast4x.rimusic.utils.PlaybackProgressState
import app.it.fast4x.rimusic.utils.playbackProgressState

@Stable
data class PlayerDisplayState(
    val mediaItem: MediaItem?,
    val shouldBePlaying: Boolean,
    val isBuffering: Boolean,
    val position: Long,
    val duration: Long,
    val bufferedPosition: Long,
)

private fun isRecoverableError(error: PlaybackException?): Boolean {
    if (error == null) return true
    val recoverableCodes = listOf(
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
    )
    return error.errorCode in recoverableCodes
}

@Composable
fun rememberDisplayedPlayerState(
    binder: PlayerServiceModern.Binder,
): PlayerDisplayState {
    val casting by binder.service.casting.collectAsState()
    val sessionPlayer = remember(binder, casting, binder.sessionPlayer) { binder.sessionPlayer }
    val playbackProgress by sessionPlayer.playbackProgressState()
    val crossfadeState by binder.service.crossfadeState.collectAsState()
    val publishedMediaItem by binder.service.currentMediaItem.collectAsState()
    var currentMediaItem by remember(sessionPlayer) {
        mutableStateOf(binder.displayedMediaItem ?: sessionPlayer.currentMediaItem ?: binder.player.currentMediaItem)
    }
    var playbackStateValue by remember(sessionPlayer) {
        mutableIntStateOf(sessionPlayer.playbackState)
    }
    var playWhenReadyState by remember(sessionPlayer) {
        mutableStateOf(sessionPlayer.playWhenReady)
    }
    var isPlaying by remember(sessionPlayer) {
        mutableStateOf(sessionPlayer.isPlaying)
    }
    var playerError by remember(sessionPlayer) {
        mutableStateOf<PlaybackException?>(sessionPlayer.playerError)
    }

    sessionPlayer.DisposableListener {
        object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val nextItem = mediaItem ?: binder.displayedMediaItem
                // Media3 can briefly publish a null item while rebuilding a session or
                // switching tracks. Keep the visible player until the queue is truly empty.
                if (nextItem != null || sessionPlayer.mediaItemCount == 0) {
                    currentMediaItem = nextItem
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                playbackStateValue = playbackState
                playerError = sessionPlayer.playerError
                isPlaying = sessionPlayer.isPlaying
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playWhenReadyState = playWhenReady
                isPlaying = sessionPlayer.isPlaying
            }

            override fun onIsPlayingChanged(isPlayingNow: Boolean) {
                isPlaying = isPlayingNow
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = error
            }
        }
    }

    val mediaItem by remember(
        binder,
        sessionPlayer,
        currentMediaItem,
        publishedMediaItem,
        crossfadeState,
    ) {
        derivedStateOf {
            crossfadeState.displayedItem
                ?: publishedMediaItem
                ?: currentMediaItem
                ?: binder.displayedMediaItem
                ?: sessionPlayer.currentMediaItem
        }
    }

    val shouldBePlaying by remember(
        binder,
        sessionPlayer,
        playWhenReadyState,
        isPlaying,
        playerError,
        binder.sessionPlayer.playWhenReady,
        binder.sessionPlayer.isPlaying,
    ) {
        derivedStateOf {
            (binder.sessionPlayer.playWhenReady ||
                binder.sessionPlayer.isPlaying ||
                playWhenReadyState ||
                isPlaying) &&
                (playerError == null || isRecoverableError(playerError))
        }
    }

    val isBuffering by remember(playbackStateValue, crossfadeState) {
        derivedStateOf { playbackStateValue == Player.STATE_BUFFERING && !crossfadeState.incomingHasTakenOver }
    }

    val displayedProgress by remember(playbackProgress, crossfadeState) {
        derivedStateOf {
            fun Long.safeMs(): Long = if (this == C.TIME_UNSET || this < 0L) 0L else this

            if (crossfadeState.isActive && crossfadeState.displayedDurationMs > 0L) {
                val safeDuration = crossfadeState.displayedDurationMs.safeMs().coerceAtLeast(1L)
                val safePosition = crossfadeState.displayedPositionMs.safeMs().coerceIn(0L, safeDuration)
                return@derivedStateOf PlaybackProgressState(
                    position = safePosition,
                    duration = safeDuration,
                    bufferedPosition = safeDuration,
                )
            }

            val rawDuration = playbackProgress.duration.safeMs()
            val safeDuration = rawDuration.coerceAtLeast(1L)
            val safePosition = playbackProgress.position.safeMs().coerceIn(0L, safeDuration)
            val safeBuffered = playbackProgress.bufferedPosition.safeMs().coerceIn(safePosition, safeDuration)
            PlaybackProgressState(
                position = safePosition,
                duration = safeDuration,
                bufferedPosition = safeBuffered,
            )
        }
    }

    return remember(
        mediaItem,
        shouldBePlaying,
        isBuffering,
        displayedProgress,
    ) {
        PlayerDisplayState(
            mediaItem = mediaItem,
            shouldBePlaying = shouldBePlaying,
            isBuffering = isBuffering,
            position = displayedProgress.position,
            duration = displayedProgress.duration,
            bufferedPosition = displayedProgress.bufferedPosition,
        )
    }
}
