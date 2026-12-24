/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.backend

import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.darkxvenom.itune.audio.CrossmixTransitionAudioProcessor
import com.darkxvenom.itune.crossmix.CrossmixRole
import com.darkxvenom.itune.crossmix.CrossmixStyle
import com.darkxvenom.itune.crossmix.TransportEffect
import com.darkxvenom.itune.data.library.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * Smooth transport fade & layered DSP effects for Play, Pause, Skip Next & Skip Previous.
 * Prevents hard clicks/cuts and supports live "Test on this song" previews.
 */
@UnstableApi
object TransportTransitions {
    private const val FrameMs = 16L
    private const val SkipOutMaxMs = 1_500f
    private const val PlainFadeMaxPauseMs = 550f
    private const val TailFadeFrom = 0.8f
    private const val TailSettleMs = 120L
    private const val DefaultBeatMs = 500.0

    interface Host {
        fun activePlayer(): ExoPlayer?
        fun processorFor(player: ExoPlayer): CrossmixTransitionAudioProcessor?
        fun targetVolume(): Float
        fun canFade(): Boolean
        fun beatMsFor(mediaId: String?): Double?
        fun onSkipNextImmediate()
        fun onSkipPreviousImmediate(forcePrevious: Boolean)
        fun onPausedCleanly()
        fun onResumedCleanly()
    }

    private enum class Phase { Idle, Pausing, Skipping, Resuming }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var host: Host? = null
    private var phase = Phase.Idle
    private var job: Job? = null
    private var armed: CrossmixTransitionAudioProcessor? = null
    private var level = 1f
    private var heard = 1f
    private var pendingIncomingAfterSkip = false

    private val _playIntent = MutableStateFlow<Boolean?>(null)
    val playIntent: StateFlow<Boolean?> = _playIntent.asStateFlow()

    val isFading: Boolean get() = phase != Phase.Idle

    fun attach(host: Host) {
        this.host = host
    }

    fun release() {
        cancel()
        pendingIncomingAfterSkip = false
        host = null
    }

    private fun currentEnabled(): Boolean = SettingsStore.state.value.transportFadeEnabled
    private fun currentLengthMs(): Float = SettingsStore.state.value.transportFadeMs.toFloat().coerceIn(300f, 4_000f)
    private fun currentEffect(): TransportEffect = TransportEffect.fromLabel(SettingsStore.state.value.transportEffect)

    fun togglePlayPause() {
        val h = host ?: return
        val player = h.activePlayer() ?: return
        val playing = if (phase == Phase.Pausing) false else player.playWhenReady && player.playbackState != Player.STATE_ENDED
        if (playing) pause() else play()
    }

    fun pause() {
        val h = host ?: return
        val player = h.activePlayer() ?: return
        if (phase == Phase.Pausing) {
            finishPause(player, rewindTo = null)
            return
        }
        if (!player.playWhenReady) {
            stopFade()
            h.onPausedCleanly()
            return
        }
        if (!shouldFade(player)) {
            stopFade()
            player.pause()
            h.onPausedCleanly()
            return
        }
        val from = currentLevel()
        stopFade(keepVolume = true)
        val songId = player.currentMediaItem?.mediaId
        val effect = currentEffect()
        val lengthMs = if (effect == TransportEffect.OFF) min(currentLengthMs(), PlainFadeMaxPauseMs) else currentLengthMs()
        val processor = armOut(player, lengthMs)
        phase = Phase.Pausing
        _playIntent.value = false
        h.onPausedCleanly()
        job = scope.launch {
            val done = runFade(player, lengthMs) { p ->
                if (player.currentMediaItem?.mediaId != songId) return@runFade false
                heard = from * (1f - smoothstep(p))
                level = if (processor != null) from * tailFade(p) else heard
                true
            }
            if (!done) {
                stopFade()
                return@launch
            }
            settleTails(processor)
            // No rewind-seek here: seeking flushes the decoder/AudioTrack, which is exactly the
            // stutter heard on the next play tap (worst on streamed songs).
            finishPause(player, rewindTo = null)
            h.onPausedCleanly()
        }
    }

    fun play() {
        val h = host ?: return
        val player = h.activePlayer() ?: return
        val resumingFrom = if (phase == Phase.Pausing) currentLevel() else 0f
        if (phase != Phase.Pausing && player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
            stopFade()
            return
        }
        if (!shouldFade(player)) {
            stopFade()
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
            player.playWhenReady = true
            player.play()
            h.onResumedCleanly()
            return
        }
        stopFade(keepVolume = true)
        val effect = currentEffect()
        val configuredMs = if (effect == TransportEffect.OFF) min(currentLengthMs(), PlainFadeMaxPauseMs) else currentLengthMs()
        val length = if (resumingFrom > 0f) max(configuredMs * (1f - resumingFrom), 200f) else configuredMs
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
        val inProc = if (resumingFrom == 0f) armIn(player, length) else null
        heard = resumingFrom
        level = if (inProc != null) 1f else resumingFrom
        applyLevel(player)
        _playIntent.value = true
        h.onResumedCleanly()
        player.playWhenReady = true
        player.play()
        fadeIn(player, length, resumingFrom)
    }

    fun onTrackReadyAfterSkip(player: ExoPlayer) {
        if (!pendingIncomingAfterSkip) return
        pendingIncomingAfterSkip = false
        val h = host ?: return
        if (!shouldFade(player) || currentEffect() == TransportEffect.OFF) return
        if (phase != Phase.Idle) return
        val inMs = min(currentLengthMs(), SkipOutMaxMs).coerceAtLeast(350f)
        val inProc = armIn(player, inMs)
        heard = 0f
        level = if (inProc != null) 1f else 0f
        applyLevel(player)
        fadeIn(player, inMs, 0f)
    }

    fun skipNext() {
        val h = host ?: return
        val player = h.activePlayer()
        if (player == null || !player.playWhenReady || !shouldFade(player) || phase == Phase.Skipping) {
            stopFade()
            h.onSkipNextImmediate()
            return
        }
        runSkipFade(player) { h.onSkipNextImmediate() }
    }

    fun skipPrevious(forcePrevious: Boolean = false) {
        val h = host ?: return
        val player = h.activePlayer()
        if (player == null || !player.playWhenReady || !shouldFade(player) || phase == Phase.Skipping) {
            stopFade()
            h.onSkipPreviousImmediate(forcePrevious)
            return
        }
        runSkipFade(player) { h.onSkipPreviousImmediate(forcePrevious) }
    }

    fun testOnCurrentSong() {
        val h = host ?: return
        val player = h.activePlayer() ?: return
        if (!player.playWhenReady || phase != Phase.Idle) return
        val songId = player.currentMediaItem?.mediaId ?: return
        val lengthMs = min(currentLengthMs(), 2_200f)
        val outProc = armOut(player, lengthMs)
        phase = Phase.Pausing
        job = scope.launch {
            val done = runFade(player, lengthMs) { p ->
                if (player.currentMediaItem?.mediaId != songId) return@runFade false
                heard = 1f - smoothstep(p)
                level = if (outProc != null) tailFade(p) else heard
                true
            }
            if (!done) {
                stopFade()
                return@launch
            }
            delay(200)
            stopFade(keepVolume = true)
            armIn(player, lengthMs)
            fadeIn(player, lengthMs, 0f)
        }
    }

    fun cancel() {
        if (phase == Phase.Idle && armed == null) return
        stopFade()
    }

    private fun runSkipFade(player: ExoPlayer, performSkip: () -> Unit) {
        val from = currentLevel()
        stopFade(keepVolume = true)
        val songId = player.currentMediaItem?.mediaId
        val outMs = min(currentLengthMs(), SkipOutMaxMs).coerceAtLeast(320f)
        val outProcessor = armOut(player, outMs)
        phase = Phase.Skipping
        job = scope.launch {
            val fadedOut = runFade(player, outMs) { p ->
                if (player.currentMediaItem?.mediaId != songId) return@runFade false
                heard = from * (1f - smoothstep(p))
                level = if (outProcessor != null) from * tailFade(p) else heard
                true
            }
            if (!fadedOut) {
                stopFade()
                return@launch
            }
            settleTails(outProcessor)
            clearArmed()
            pendingIncomingAfterSkip = outProcessor != null
            phase = Phase.Idle
            performSkip()
            val after = host?.activePlayer()
            if (after != null) {
                level = 1f
                heard = 1f
                applyLevel(after)
            }
        }
    }

    private fun fadeIn(player: ExoPlayer, length: Float, from: Float) {
        val songId = player.currentMediaItem?.mediaId
        phase = Phase.Resuming
        _playIntent.value = true
        job = scope.launch {
            val ok = runFade(player, length) { p ->
                if (player.currentMediaItem?.mediaId != songId) return@runFade false
                heard = from + (1f - from) * smoothstep(p)
                level = if (armed != null) 1f else heard
                true
            }
            if (!ok) {
                stopFade()
                return@launch
            }
            stopFade()
        }
    }

    private fun finishPause(player: ExoPlayer, rewindTo: Long?) {
        player.playWhenReady = false
        player.pause()
        clearArmed()
        if (rewindTo != null) {
            val safePos = (rewindTo.coerceAtLeast(0L))
            if (safePos <= player.duration.coerceAtLeast(safePos)) {
                player.seekTo(safePos)
            }
        }
        level = 1f
        heard = 1f
        applyLevel(player)
        phase = Phase.Idle
        _playIntent.value = null
    }

    private fun stopFade(keepVolume: Boolean = false) {
        job?.cancel()
        job = null
        clearArmed()
        phase = Phase.Idle
        _playIntent.value = null
        if (!keepVolume) {
            level = 1f
            heard = 1f
            host?.activePlayer()?.let(::applyLevel)
        }
    }

    private fun shouldFade(player: ExoPlayer): Boolean {
        val h = host ?: return false
        return currentEnabled() && h.canFade() && player.currentMediaItem != null
    }

    private fun currentLevel(): Float = if (phase == Phase.Idle) 1f else heard

    private fun applyLevel(player: ExoPlayer) {
        val target = host?.targetVolume() ?: 1f
        player.volume = (target * level).coerceIn(0f, 1f)
    }

    private fun armOut(player: ExoPlayer, lengthMs: Float): CrossmixTransitionAudioProcessor? =
        armTransportEffect(player, CrossmixRole.Outgoing, lengthMs)

    private fun armIn(player: ExoPlayer, lengthMs: Float): CrossmixTransitionAudioProcessor? =
        armTransportEffect(player, CrossmixRole.Incoming, lengthMs)

    private fun armTransportEffect(
        player: ExoPlayer,
        role: CrossmixRole,
        lengthMs: Float,
    ): CrossmixTransitionAudioProcessor? {
        val effect = currentEffect()
        if (effect == TransportEffect.OFF) return null
        val h = host ?: return null
        val processor = h.processorFor(player) ?: return null
        if (!processor.canRender) return null
        val speed = player.playbackParameters.speed.coerceAtLeast(0.25f)
        val musicalBeat = h.beatMsFor(player.currentMediaItem?.mediaId) ?: DefaultBeatMs
        val pos = player.currentPosition.toDouble()
        processor.arm(
            CrossmixTransitionAudioProcessor.Script(
                role = role,
                style = CrossmixStyle.SilkBlend,
                variation = 0,
                lengthBeats = lengthMs / 1_000f,
                anchorMs = pos,
                mediaPerBeatMs = (1_000f * speed).toDouble(),
                musicalBeatMs = musicalBeat,
                endBeat = if (role == CrossmixRole.Outgoing) lengthMs / 1_000f + 1f else lengthMs / 1_000f + 0.5f,
                calibrationMs = pos,
                calibrationNanos = System.nanoTime(),
                transport = effect,
                transportLengthMs = lengthMs,
            ),
        )
        armed = processor
        return processor
    }

    private fun clearArmed() {
        armed?.clear()
        armed = null
    }

    private suspend fun settleTails(processor: CrossmixTransitionAudioProcessor?) {
        if (processor != null) delay(TailSettleMs)
    }

    private suspend fun runFade(player: ExoPlayer, durationMs: Float, onStep: (Float) -> Boolean): Boolean {
        val total = max(1f, durationMs)
        var elapsed = 0f
        var last = System.nanoTime()
        while (scope.isActive) {
            val now = System.nanoTime()
            elapsed += (now - last) / 1_000_000f
            last = now
            val p = (elapsed / total).coerceIn(0f, 1f)
            if (!onStep(p)) return false
            applyLevel(player)
            if (p >= 1f) return true
            delay(FrameMs)
        }
        return false
    }

    private fun smoothstep(p: Float): Float = p * p * (3f - 2f * p)

    private fun tailFade(p: Float): Float {
        if (p <= TailFadeFrom) return 1f
        val x = ((p - TailFadeFrom) / (1f - TailFadeFrom)).coerceIn(0f, 1f)
        return 1f - smoothstep(x)
    }
}
