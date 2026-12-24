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

import android.content.Context
import android.media.AudioDeviceInfo
import android.os.Build
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.darkxvenom.itune.audio.CrossmixTransitionAudioProcessor
import com.darkxvenom.itune.audio.LevelProbeProcessor
import com.darkxvenom.itune.crossmix.CrossmixAnalysisRepository
import com.darkxvenom.itune.crossmix.CrossmixLength
import com.darkxvenom.itune.crossmix.CrossmixMode
import com.darkxvenom.itune.crossmix.CrossmixPlan
import com.darkxvenom.itune.crossmix.CrossmixPlanner
import com.darkxvenom.itune.crossmix.CrossmixRole
import com.darkxvenom.itune.crossmix.CrossmixSettings
import com.darkxvenom.itune.crossmix.CrossmixStyle
import com.darkxvenom.itune.crossmix.CrossmixTempoMatch
import com.darkxvenom.itune.crossmix.CrossmixTrackInput
import com.darkxvenom.itune.crossmix.TrackAnalysis
import com.darkxvenom.itune.crossmix.TransportEffect
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.library.SettingsUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Sample-accurate dual-deck transition director for iTune.
 * Drives C++-accelerated Auto Crossfade, Manual Crossfade (1..20s), Smart AutoMix (27 DJ styles
 * with BPM/beat-grid/key/energy/vocal alignment), gapless album protection, and live "Test" jumps.
 */
@UnstableApi
object TransitionEngine {

    private const val TAG = "TransitionEngine"
    private const val MIN_TRACK_MS = 6_000L
    private const val MIN_AUTOMIX_MS = 38_000L
    private const val ARM_LEAD_MS = 9_500.0
    private const val MIN_ARM_LEAD_MS = 1_200.0
    private const val GO_MARGIN_MS = 1_000.0
    private const val ARM_OUT_BEFORE_PLAY_MS = 220.0
    private const val BASE_DELAY_MS = 60.0
    private const val DEFAULT_START_LATENCY_MS = 70.0
    private const val FAST_LOCK_INTERVAL_MS = 50L
    private const val LOCK_INTERVAL_MS = 100L
    private const val SPEED_STEP = 0.004f
    private const val RAMP_STEP = 0.005f
    private const val SPEED_REFUSED_TOL = 0.0025f
    private const val SEAMLESS_MS = 400L
    private const val TEST_RUNUP_MS = 4_000.0
    private const val MAX_SETUP_ATTEMPTS = 3
    private const val RETRY_DELAY_MS = 1_200L

    val probe = LevelProbeProcessor()

    @Volatile
    var active: Boolean = false
        private set

    private val _mixing = MutableStateFlow(false)
    val mixing: StateFlow<Boolean> = _mixing.asStateFlow()

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var appContext: Context? = null
    private var analyses: CrossmixAnalysisRepository? = null
    private var preferredDevice: AudioDeviceInfo? = null

    private var watchJob: Job? = null
    private var planningJob: Job? = null
    private var planningKey: String? = null
    private var armedDeck: ExoPlayer? = null
    private var running: Running? = null
    private val retiringJobs = HashSet<Job>()
    private val retiringPlayers = HashSet<ExoPlayer>()

    private var userBaseParameters: PlaybackParameters? = null
    private var startLatencyMs = DEFAULT_START_LATENCY_MS
    private var trackSpeedRefused = false
    private var testJump = false

    // Silent-failure recovery: a transition that could not be armed is retried a few times while
    // there is still time, instead of quietly degrading into "stop, then load the next song".
    private var retryWanted = false
    private var attemptKey: String? = null
    private var attemptCount = 0
    private var lastPlannedKey: String? = null
    @Volatile private var endHandoffGaveUp = false

    // Transport effect (Echo / Tape stop / Filter…) used when the mix is the end-of-song hand-off.
    private var mixTransport: TransportEffect? = null
    private var mixTransportMs = 0f
    private var mixOutBeatMs = 500.0
    private var mixInBeatMs = 500.0
    private var selfSeeking = false
    private var lastReportedStatus = ""
    private val wakeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private var speedRamp: SpeedRamp? = null

    private class SpeedRamp(val player: ExoPlayer, val base: PlaybackParameters) {
        var lastSet = base.speed
    }

    private class Running(
        val plan: CrossmixPlan,
        val outgoing: ExoPlayer,
        val incoming: ExoPlayer,
        val outProcessor: CrossmixTransitionAudioProcessor,
        val inProcessor: CrossmixTransitionAudioProcessor,
        val base: PlaybackParameters,
    ) {
        val jobs = ArrayList<Job>()
        var released = false
        var tempoSettled = false
        var lastSetSpeed = 0f
    }

    fun init(context: Context) {
        if (appContext != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences("itune_transition_prefs", Context.MODE_PRIVATE)
        if (prefs.contains("start_latency_ms")) {
            startLatencyMs = prefs.getFloat("start_latency_ms", DEFAULT_START_LATENCY_MS.toFloat())
                .toDouble().coerceIn(20.0, 250.0)
        }
        analyses = CrossmixAnalysisRepository(ctx) {
            val httpFactory = OkHttpDataSource.Factory(Net.client).setUserAgent(Net.USER_AGENT)
            SmbDataSource.RoutingFactory(DefaultDataSource.Factory(ctx, httpFactory))
        }
        if (watchJob == null) {
            watchJob = scope.launch {
                while (isActive) {
                    delay(400)
                    schedule()
                }
            }
        }
    }

    fun onPreferredDevice(device: AudioDeviceInfo?) {
        preferredDevice = device
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { armedDeck?.setPreferredAudioDevice(device) }
        }
    }

    fun onTrackStarted() {
        wakeSignal.tryEmit(Unit)
        schedule()
    }

    fun onUserSeek() {
        if (selfSeeking) return
        if (running != null) {
            abortRunning("seek")
        } else {
            cancelPending()
            schedule()
        }
    }

    fun onSettingsChanged() {
        cancelPending()
        schedule()
    }

    fun nudge() {
        wakeSignal.tryEmit(Unit)
    }

    fun beatMsFor(mediaId: String?): Double? {
        if (mediaId.isNullOrBlank()) return null
        return analyses?.cached(mediaId)?.beatMs?.toDouble()
    }

    fun testTransition(): Boolean {
        val mode = currentMode(SettingsStore.state.value)
        if (mode == CrossmixMode.OFF) {
            report("Pick Auto, Manual, or AutoMix first to test")
            return false
        }
        if (MusicPlayerState.activeDeckPlayer()?.currentMediaItem == null) {
            report("Play a song first to test the transition")
            return false
        }
        if (MusicPlayerState.peekNext() == null) {
            report("Add another song to the queue to mix into")
            return false
        }
        if (running != null) abortRunning("test")
        lastReportedStatus = ""
        cancelPending()
        testJump = true
        schedule()
        testJump = false
        return true
    }

    fun cancel() {
        cancelPending()
        running?.let { abortRunning("cancelled") }
        active = false
        _mixing.value = false
    }

    fun release() {
        watchJob?.cancel()
        watchJob = null
        cancelPending()
        running?.let { abortRunning("released") }
        retiringJobs.toList().forEach { it.cancel() }
        retiringJobs.clear()
        val leftover = retiringPlayers.toList()
        retiringPlayers.clear()
        leftover.forEach { runCatching { MusicPlayerState.releaseDeckPlayer(it) } }
        analyses?.release()
        analyses = null
        userBaseParameters = null
    }

    fun isTransitionModeActive(): Boolean = currentMode(SettingsStore.state.value) != CrossmixMode.OFF

    private fun currentMode(state: SettingsUiState): CrossmixMode = when {
        state.autoMix -> CrossmixMode.AUTOMIX
        state.transitionAutoCrossfade -> CrossmixMode.AUTO_CROSSFADE
        SettingsStore.parseCrossfadeDurationMs(state.crossfadeDuration) > 0 -> CrossmixMode.MANUAL_CROSSFADE
        state.transportFadeEnabled && TransportEffect.fromLabel(state.transportEffect) != TransportEffect.OFF ->
            CrossmixMode.TRANSPORT_END
        else -> CrossmixMode.OFF
    }

    /**
     * True while the engine owns the end of the song. The old "fade out, then load the next song"
     * path only takes over when the engine has given up on this particular hand-off.
     */
    fun handlesEndOfTrack(): Boolean {
        val mode = currentMode(SettingsStore.state.value)
        if (mode == CrossmixMode.OFF) return false
        if (mode != CrossmixMode.TRANSPORT_END) return true
        return !endHandoffGaveUp
    }

    private fun fadeCapMs(state: SettingsUiState, mode: CrossmixMode): Long =
        if (mode == CrossmixMode.TRANSPORT_END) state.transportFadeMs.toLong().coerceIn(600L, 4_000L) else manualFadeMs(state)

    private fun manualFadeMs(state: SettingsUiState): Long {
        val parsed = SettingsStore.parseCrossfadeDurationMs(state.crossfadeDuration).toLong()
        return if (parsed >= 1_000L) parsed else 5_000L
    }

    private fun crossmixSettings(state: SettingsUiState): CrossmixSettings {
        val len = when (state.transitionMixLength.lowercase(Locale.ROOT)) {
            "short" -> CrossmixLength.SHORT
            "long" -> CrossmixLength.LONG
            else -> CrossmixLength.MEDIUM
        }
        val tempo = when (state.transitionTempoMatch.lowercase(Locale.ROOT)) {
            "off" -> CrossmixTempoMatch.OFF
            "close" -> CrossmixTempoMatch.CLOSE
            else -> CrossmixTempoMatch.FULL
        }
        val pickedStyle = CrossmixStyle.entries.firstOrNull {
            it.label.equals(state.transitionMixStyle, ignoreCase = true) ||
                it.name.equals(state.transitionMixStyle, ignoreCase = true)
        }
        return CrossmixSettings(
            length = len,
            tempoMatch = tempo,
            style = pickedStyle,
            stunts = state.transitionStunts,
            alwaysMix = state.transitionAlwaysMix,
            stretches = !trackSpeedRefused && tempo != CrossmixTempoMatch.OFF,
        )
    }

    private fun report(msg: String, quietWhileMixing: Boolean = false) {
        Log.i(TAG, msg)
        if (quietWhileMixing && running != null && running?.released == false) return
        if (msg == lastReportedStatus) return
        lastReportedStatus = msg
        _status.value = msg
    }

    private fun formatClock(ms: Double): String {
        val total = (ms / 1_000).toLong().coerceAtLeast(0L)
        return "%d:%02d".format(total / 60, total % 60)
    }

    private fun schedule() {
        val activeRunning = running
        val player = MusicPlayerState.activeDeckPlayer() ?: run {
            if (activeRunning == null) cancelPending()
            return
        }
        val current = MusicPlayerState.currentTrack ?: run {
            if (activeRunning == null) cancelPending()
            return
        }
        val state = SettingsStore.state.value
        val mode = currentMode(state)
        if (mode == CrossmixMode.OFF) {
            if (activeRunning == null) {
                report("")
                cancelPending()
            }
            return
        }
        if (MusicPlayerState.repeatMode == Player.REPEAT_MODE_ONE ||
            MusicPlayerState.sleepTimerEndOfTrack ||
            MusicPlayerState.holdingFast ||
            MusicPlayerState.engineBusy()
        ) {
            if (activeRunning == null) cancelPending()
            return
        }

        val duration = player.duration
        if (duration == C.TIME_UNSET || duration < MIN_TRACK_MS) {
            if (activeRunning == null) cancelPending()
            return
        }
        val next = MusicPlayerState.peekNext() ?: run {
            if (activeRunning == null) {
                report("Nothing queued after this song")
                cancelPending()
            }
            return
        }
        if (next.second.id == current.id) return

        if (activeRunning != null) {
            if (activeRunning.incoming !== player || !activeRunning.released) return
        }

        if (!player.isPlaying && !player.playWhenReady && !testJump && activeRunning == null) return

        val styleSig = "${mode.name}|${state.crossfadeDuration}|${state.transitionMixLength}|${state.transitionMixStyle}|${state.transitionTempoMatch}|${state.transitionStunts}|${state.transportEffect}|${state.transportFadeMs}|${state.transportFadeEnabled}"
        val key = "${current.id}->${next.second.id}@${next.first}#$styleSig"
        if (key == planningKey && !testJump) return

        cancelPending()
        planningKey = key
        if (key != lastPlannedKey) {
            lastPlannedKey = key
            endHandoffGaveUp = false
        }
        val jump = testJump
        testJump = false
        planningJob = scope.launch {
            retryWanted = false
            prepareTransition(player, current, next, duration, mode, state, jump)
            if (retryWanted && planningKey == key && running == null && stillCurrent(player, current.id)) {
                if (attemptKey != key) {
                    attemptKey = key
                    attemptCount = 0
                }
                attemptCount++
                if (attemptCount <= MAX_SETUP_ATTEMPTS) {
                    report("Transition setup retry $attemptCount/$MAX_SETUP_ATTEMPTS…", quietWhileMixing = true)
                    delay(RETRY_DELAY_MS)
                    // Let the watcher plan this pair again on its next tick.
                    if (planningKey == key && running == null) planningKey = null
                } else if (mode == CrossmixMode.TRANSPORT_END) {
                    endHandoffGaveUp = true
                }
            }
        }
    }

    private fun cancelPending(clearCurrentProcessor: Boolean = true) {
        planningJob?.cancel()
        planningJob = null
        planningKey = null
        restoreSpeed()
        armedDeck?.let { incoming ->
            MusicPlayerState.transitionProcessorFor(incoming)?.clear()
            MusicPlayerState.releaseDeckPlayer(incoming)
        }
        armedDeck = null
        if (clearCurrentProcessor && running == null) {
            MusicPlayerState.activeDeckPlayer()?.let {
                MusicPlayerState.transitionProcessorFor(it)?.clear()
            }
        }
        if (running == null) userBaseParameters = null
    }

    private suspend fun prepareTransition(
        outgoing: ExoPlayer,
        outTrack: MusicTrack,
        next: Pair<Int, MusicTrack>,
        durationMs: Long,
        mode: CrossmixMode,
        state: SettingsUiState,
        jumpToTest: Boolean,
    ) {
        val nextIndex = next.first
        val inTrack = next.second
        val item = outgoing.currentMediaItem ?: return

        val inStreamUrl = resolveStreamUrl(inTrack) ?: run {
            report("Couldn't find stream for next song", quietWhileMixing = true)
            retryWanted = true
            return
        }

        val repo = analyses
        val outAnalysis: TrackAnalysis?
        val inAnalysis: TrackAnalysis?

        if (mode == CrossmixMode.AUTOMIX && durationMs >= MIN_AUTOMIX_MS && repo != null) {
            report("Analysing songs for AutoMix…", quietWhileMixing = true)
            val nextMediaItem = androidx.media3.common.MediaItem.Builder()
                .setMediaId(inTrack.id)
                .setUri(inStreamUrl)
                .build()
            val pair = coroutineScope {
                val outA = async { repo.analyze(item, wholeTrack = true) }
                val inA = async { repo.analyze(nextMediaItem, wholeTrack = false) }
                outA.await() to inA.await()
            }
            outAnalysis = pair.first
            inAnalysis = pair.second

            if (state.transitionGaplessAlbums &&
                !outTrack.album.isNullOrBlank() &&
                outTrack.album == inTrack.album &&
                outAnalysis != null && inAnalysis != null &&
                outAnalysis.complete &&
                outAnalysis.trailingSilenceStartMs >= durationMs - SEAMLESS_MS &&
                inAnalysis.leadingSilenceEndMs <= SEAMLESS_MS
            ) {
                report("Continuous album: playing straight through", quietWhileMixing = true)
                return
            }
        } else {
            outAnalysis = repo?.cached(outTrack.id)
            inAnalysis = repo?.cached(inTrack.id)
        }

        val plan = withContext(Dispatchers.Default) {
            when (mode) {
                CrossmixMode.MANUAL_CROSSFADE -> CrossmixPlanner.planFixedCrossfade(
                    outgoingDurationMs = durationMs,
                    fadeMs = manualFadeMs(state),
                    outAnalysis = outAnalysis,
                    inAnalysis = inAnalysis,
                )
                CrossmixMode.AUTO_CROSSFADE -> CrossmixPlanner.planFixedCrossfade(
                    outgoingDurationMs = durationMs,
                    fadeMs = min(5_000L, durationMs / 3L),
                    outAnalysis = outAnalysis,
                    inAnalysis = inAnalysis,
                )
                CrossmixMode.TRANSPORT_END -> CrossmixPlanner.planFixedCrossfade(
                    outgoingDurationMs = durationMs,
                    fadeMs = fadeCapMs(state, mode),
                    outAnalysis = outAnalysis,
                    inAnalysis = inAnalysis,
                )
                CrossmixMode.AUTOMIX -> {
                    if (durationMs < MIN_AUTOMIX_MS) {
                        CrossmixPlanner.planFixedCrossfade(durationMs, 4_000L, outAnalysis, inAnalysis)
                    } else {
                        CrossmixPlanner.plan(
                            outgoing = CrossmixTrackInput(
                                mediaId = outTrack.id,
                                durationMs = durationMs,
                                analysis = outAnalysis,
                                lyrics = MusicPlayerState.rawLyricsText,
                            ),
                            incoming = CrossmixTrackInput(
                                mediaId = inTrack.id,
                                durationMs = 0L,
                                analysis = inAnalysis,
                                lyrics = null,
                            ),
                            settings = crossmixSettings(state),
                        )
                    }
                }
                CrossmixMode.OFF -> return@withContext null
            }
        } ?: return

        val base = running?.base ?: userBaseParameters ?: outgoing.playbackParameters.also { userBaseParameters = it }
        if (mode == CrossmixMode.TRANSPORT_END) {
            mixTransport = TransportEffect.fromLabel(state.transportEffect)
            mixTransportMs = fadeCapMs(state, mode).toFloat()
            mixOutBeatMs = beatMsFor(outTrack.id) ?: 500.0
            mixInBeatMs = beatMsFor(inTrack.id) ?: 500.0
        } else {
            mixTransport = null
            mixTransportMs = 0f
        }

        var effectivePlan = plan
        var firstMoveMs = effectivePlan.outMediaAt(min(effectivePlan.inStartBeat, 0f))
        var rampMs = if (abs(effectivePlan.outSpeed - 1f) > 0.0005f) ceil(abs(effectivePlan.outSpeed - 1f) / RAMP_STEP) * effectivePlan.outBeatMs else 0.0

        if (jumpToTest) {
            if (!stillCurrent(outgoing, outTrack.id)) return
            val target = (firstMoveMs - ARM_LEAD_MS - rampMs - TEST_RUNUP_MS).toLong().coerceAtLeast(0L)
            selfSeeking = true
            try {
                outgoing.seekTo(target)
            } finally {
                selfSeeking = false
            }
            if (!outgoing.playWhenReady) outgoing.play()
        }

        val currentPos = outgoing.currentPosition
        if (currentPos > firstMoveMs - MIN_ARM_LEAD_MS) {
            val remainingMs = durationMs - currentPos
            if (remainingMs >= 2_400L) {
                val quickFadeMs = (remainingMs - 1_400L).coerceIn(1_200L, fadeCapMs(state, mode).coerceAtLeast(1_200L))
                effectivePlan = CrossmixPlanner.planFixedCrossfade(
                    outgoingDurationMs = durationMs,
                    fadeMs = quickFadeMs,
                    outAnalysis = outAnalysis,
                    inAnalysis = inAnalysis,
                )
                firstMoveMs = effectivePlan.outMediaAt(min(effectivePlan.inStartBeat, 0f))
                rampMs = 0.0
            } else {
                report("Finishing track cleanly into next…", quietWhileMixing = true)
                return
            }
        }

        report(
            "${effectivePlan.displayLabel} at ${formatClock(effectivePlan.outStartMs.toDouble())}" +
                (if (effectivePlan.beatMatched) ", beat-matched" else "") +
                (if (effectivePlan.yieldAmount > 0f) ", voices yielded" else ""),
            quietWhileMixing = true,
        )

        try {
            if (rampMs > 0.0) {
                if (!waitForOutgoing(outgoing, outTrack.id, (firstMoveMs - ARM_LEAD_MS - rampMs).coerceAtLeast(0.0))) return
                val prev = running?.takeIf { it.incoming === outgoing }
                if (prev == null || prev.released) {
                    if (prev != null) {
                        running = null
                        prev.jobs.forEach { it.cancel() }
                    }
                    if (!rampOutgoing(outgoing, outTrack.id, effectivePlan, base, firstMoveMs - ARM_LEAD_MS)) return
                }
            }
            prepareAndStart(outgoing, outTrack, nextIndex, inTrack, inStreamUrl, effectivePlan, base, firstMoveMs)
        } finally {
            if (running?.outgoing !== outgoing) restoreSpeed()
        }
    }

    private suspend fun resolveStreamUrl(track: MusicTrack): String? {
        if (!track.localPlaybackUri.isNullOrBlank()) return track.localPlaybackUri
        MusicCacheManager.getCachedAudioFile(track.id)?.let { file ->
            return android.net.Uri.fromFile(file).toString()
        }
        if (SettingsStore.state.value.offlineMode) return null
        return runCatching {
            MusicBackend.resolveAudioStreamUrl(track.id, title = track.title, artist = track.artists)
        }.getOrNull()
    }

    private suspend fun rampOutgoing(
        outgoing: ExoPlayer,
        outTrackId: String,
        plan: CrossmixPlan,
        base: PlaybackParameters,
        untilMs: Double,
    ): Boolean {
        val ramp = SpeedRamp(outgoing, base).also { speedRamp = it }
        val target = (base.speed * plan.outSpeed).coerceIn(0.5f, 2f)
        val beatsLeft = ((untilMs - outgoing.currentPosition) / plan.outBeatMs).toInt()
        val steps = min(ceil(abs(plan.outSpeed - 1f) / RAMP_STEP).toInt(), beatsLeft).coerceAtLeast(1)
        for (index in 0 until steps) {
            if (!stillCurrent(outgoing, outTrackId)) return false
            val heard = outgoing.playbackParameters.speed
            if (abs(heard - ramp.lastSet) > 0.0005f) {
                speedRamp = null
                if (abs(heard - base.speed) < 0.0005f && !trackSpeedRefused) {
                    trackSpeedRefused = true
                    planningKey = null
                    schedule()
                }
                return false
            }
            val speed = if (index == steps - 1) target else base.speed + (target - base.speed) * (index + 1) / steps
            outgoing.playbackParameters = PlaybackParameters(speed, base.pitch)
            ramp.lastSet = speed
            if (index < steps - 1 && !waitForOutgoing(outgoing, outTrackId, outgoing.currentPosition + plan.outBeatMs)) {
                return false
            }
        }
        return true
    }

    private fun restoreSpeed() {
        val ramp = speedRamp ?: return
        speedRamp = null
        runCatching {
            if (abs(ramp.player.playbackParameters.speed - ramp.lastSet) < 0.0005f) {
                ramp.player.playbackParameters = ramp.base
            }
        }
    }

    private suspend fun prepareAndStart(
        outgoing: ExoPlayer,
        outTrack: MusicTrack,
        nextIndex: Int,
        inTrack: MusicTrack,
        inUrl: String,
        plan: CrossmixPlan,
        base: PlaybackParameters,
        firstMoveMs: Double,
    ) {
        if (!waitForOutgoing(outgoing, outTrack.id, (firstMoveMs - ARM_LEAD_MS).coerceAtLeast(0.0))) return
        if (outgoing.currentPosition > firstMoveMs - MIN_ARM_LEAD_MS) return

        report("Pre-buffering next song for ${plan.displayLabel}…", quietWhileMixing = true)
        val outProcessor = MusicPlayerState.transitionProcessorFor(outgoing) ?: run {
            retryWanted = true
            return
        }
        if (!outProcessor.canRender) {
            report("Format (${outProcessor.format}) can't mix: playing through", quietWhileMixing = true)
            // The format may simply not be configured yet right after a seek or device change.
            retryWanted = !outProcessor.unsupported
            return
        }

        val overlapMediaMs = (plan.effectiveLengthBeats + 8) * plan.outBeatMs
        val inRate = plan.inMediaPerBeat / plan.outBeatMs
        val drift = (inRate - plan.inSpeed / plan.outSpeed) * overlapMediaMs
        val initialDelayMs = (BASE_DELAY_MS + max(0.0, drift)).coerceAtMost(400.0)

        val params = PlaybackParameters((base.speed * plan.inSpeed).coerceIn(0.25f, 4f), base.pitch)
        val incoming = runCatching {
            MusicPlayerState.createIncomingDeckPlayer(
                track = inTrack,
                url = inUrl,
                startPositionMs = plan.inStartMs,
                parameters = params,
                preferredDevice = preferredDevice,
            )
        }.getOrNull() ?: run {
            retryWanted = true
            return
        }

        armedDeck = incoming
        val inProcessor = MusicPlayerState.transitionProcessorFor(incoming) ?: return giveUp(incoming, outgoing, outTrack.id)
        inProcessor.arm(scriptFor(plan, CrossmixRole.Incoming, plan.inStartMs.toDouble(), 0L))
        inProcessor.setBeatLockDelay(initialDelayMs)

        var failed = false
        val errorListener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        }
        incoming.addListener(errorListener)
        incoming.prepare()

        val goDeadline = firstMoveMs - GO_MARGIN_MS
        while (incoming.playbackState != Player.STATE_READY || !inProcessor.configured) {
            if (failed || !stillCurrent(outgoing, outTrack.id) || outgoing.currentPosition > goDeadline) {
                incoming.removeListener(errorListener)
                return giveUp(incoming, outgoing, outTrack.id)
            }
            delay(35)
        }
        if (inProcessor.unsupported) {
            incoming.removeListener(errorListener)
            return giveUp(incoming)
        }

        val gotSpeed = incoming.playbackParameters.speed
        if (abs(gotSpeed - params.speed) > SPEED_REFUSED_TOL) {
            incoming.removeListener(errorListener)
            giveUp(incoming)
            if (!trackSpeedRefused) {
                trackSpeedRefused = true
                planningKey = null
                schedule()
            }
            return
        }

        val estimatedPlayAt = computePlayAtMs(plan, initialDelayMs, startLatencyMs, base.speed, outProcessor.currentDelayMs)
        if (!waitForOutgoing(outgoing, outTrack.id, estimatedPlayAt - ARM_OUT_BEFORE_PLAY_MS, requirePlaying = true) || failed) {
            incoming.removeListener(errorListener)
            return giveUp(incoming, outgoing, outTrack.id)
        }

        val prevSession = running?.takeIf { it.incoming === outgoing }
        val preserveChainDsp = prevSession != null
        if (prevSession != null) {
            handoffRunningForNext(prevSession, outgoing, plan, base)
        } else if (abs(plan.outSpeed - 1f) > 0.0005f) {
            val targetSpeed = (base.speed * plan.outSpeed).coerceIn(0.5f, 2f)
            if (abs(outgoing.playbackParameters.speed - targetSpeed) > 0.0005f) {
                outgoing.playbackParameters = PlaybackParameters(targetSpeed, base.pitch)
            }
        }

        val calNanos = if (outgoing.isPlaying) System.nanoTime() else 0L
        outProcessor.arm(
            scriptFor(plan, CrossmixRole.Outgoing, outgoing.currentPosition.toDouble(), calNanos),
            preserveDelayAndHistory = preserveChainDsp,
        )

        val playAt = computePlayAtMs(plan, initialDelayMs, startLatencyMs, base.speed, outProcessor.currentDelayMs)
        if (!waitForOutgoing(outgoing, outTrack.id, playAt, precise = true, requirePlaying = true)) {
            incoming.removeListener(errorListener)
            outProcessor.clear()
            return giveUp(incoming, outgoing, outTrack.id)
        }
        if (failed ||
            incoming.playerError != null ||
            incoming.playbackState != Player.STATE_READY ||
            inProcessor.unsupported
        ) {
            incoming.removeListener(errorListener)
            outProcessor.clear()
            return giveUp(incoming, outgoing, outTrack.id)
        }
        incoming.removeListener(errorListener)

        armedDeck = null
        val session = Running(plan, outgoing, incoming, outProcessor, inProcessor, base)
        running = session
        speedRamp = null
        planningJob = null
        planningKey = null

        // Flag the mix BEFORE the hand-off so effects/volume code never tears down the outgoing
        // deck's audio session while it is still audible.
        active = true
        _mixing.value = true
        MusicPlayerState.promoteTransitionDeck(incoming, outgoing, nextIndex, inTrack)
        incoming.playWhenReady = true
        incoming.play()
        report("Mixing · ${plan.displayLabel}")
        session.lastSetSpeed = incoming.playbackParameters.speed

        session.jobs += scope.launch { lockBeat(session) }
        session.jobs += scope.launch { releaseOutgoingWhenDone(session) }
    }

    private fun handoffRunningForNext(
        prev: Running,
        nextOutgoing: ExoPlayer,
        nextPlan: CrossmixPlan,
        base: PlaybackParameters,
    ) {
        running = null
        prev.jobs.forEach { it.cancel() }
        if (!prev.released) {
            prev.released = true
            prev.outProcessor.fadeOutNow()
            retireOutgoing(prev.outgoing)
        }
        val targetSpeed = (base.speed * nextPlan.outSpeed).coerceIn(0.5f, 2f)
        if (abs(nextOutgoing.playbackParameters.speed - targetSpeed) > 0.0005f ||
            abs(nextOutgoing.playbackParameters.pitch - base.pitch) > 0.0005f
        ) {
            nextOutgoing.playbackParameters = PlaybackParameters(targetSpeed, base.pitch)
        }
    }

    private fun retireOutgoing(player: ExoPlayer) {
        retiringPlayers += player
        var jobRef: Job? = null
        val job = scope.launch {
            try {
                delay(90)
            } finally {
                if (retiringPlayers.remove(player)) {
                    runCatching { MusicPlayerState.releaseDeckPlayer(player) }
                }
                jobRef?.let { retiringJobs -= it }
            }
        }
        jobRef = job
        retiringJobs += job
    }

    private fun giveUp(incoming: ExoPlayer, outgoing: ExoPlayer, outTrackId: String) {
        // Only worth retrying when the song we were mixing out of is still the one playing.
        if (stillCurrent(outgoing, outTrackId)) retryWanted = true
        giveUp(incoming)
    }

    private fun giveUp(incoming: ExoPlayer) {
        armedDeck = null
        MusicPlayerState.transitionProcessorFor(incoming)?.clear()
        MusicPlayerState.releaseDeckPlayer(incoming)
    }

    private suspend fun lockBeat(session: Running) {
        val plan = session.plan
        val errors = ArrayList<Double>()
        var firstCorrection = true
        delay(100)
        while (scope.isActive && running === session) {
            val outgoing = session.outgoing
            val incoming = session.incoming
            if (session.released) break
            var fastLock = firstCorrection
            if (outgoing.isPlaying && incoming.isPlaying) {
                val outHeard = outgoing.currentPosition - session.outProcessor.currentDelayMs
                val inPos = incoming.currentPosition
                val beat = ((outHeard - plan.outStartMs) / plan.outBeatMs).toFloat()
                if (beat > plan.effectiveLengthBeats + 2f) break
                fastLock = firstCorrection || beat < 0f
                val expected = plan.inMediaAt(beat)
                val heard = inPos - session.inProcessor.currentDelayMs
                errors += heard - expected
                val window = if (fastLock) 3 else 5
                if (errors.size >= window) {
                    val median = errors.sorted()[errors.size / 2]
                    errors.clear()
                    if (abs(median) < 600.0) {
                        if (firstCorrection) {
                            startLatencyMs = (startLatencyMs - median * 0.5).coerceIn(20.0, 250.0)
                            appContext?.getSharedPreferences("itune_transition_prefs", Context.MODE_PRIVATE)
                                ?.edit()?.putFloat("start_latency_ms", startLatencyMs.toFloat())?.apply()
                            firstCorrection = false
                        }
                        if (abs(median) > 2.0) {
                            session.inProcessor.setBeatLockDelay(session.inProcessor.currentDelayMs + median)
                        }
                    }
                }
            } else {
                errors.clear()
            }
            delay(if (fastLock) FAST_LOCK_INTERVAL_MS else LOCK_INTERVAL_MS)
        }
        session.inProcessor.setBeatLockDelay(0.0)
        relaxTempo(session)
    }

    private suspend fun relaxTempo(session: Running) {
        val incoming = session.incoming
        val base = session.base
        val deadline = System.currentTimeMillis() + 60_000L
        while (scope.isActive && !session.inProcessor.idle) {
            if (incoming.currentMediaItemIndex == C.INDEX_UNSET) return
            if (System.currentTimeMillis() > deadline) {
                session.inProcessor.finish()
                delay(400)
                break
            }
            delay(300)
        }
        while (scope.isActive) {
            val current = incoming.playbackParameters
            if (abs(current.speed - session.lastSetSpeed) > 0.0005f) break
            val gap = base.speed - current.speed
            if (abs(gap) < 0.0005f) {
                if (current.speed != base.speed || current.pitch != base.pitch) {
                    incoming.playbackParameters = base
                }
                break
            }
            val step = gap.coerceIn(-SPEED_STEP, SPEED_STEP)
            val nextSpeed = current.speed + step
            incoming.playbackParameters = PlaybackParameters(nextSpeed, base.pitch)
            session.lastSetSpeed = nextSpeed
            delay((8 * session.plan.inMediaPerBeat / max(0.25f, nextSpeed)).toLong().coerceIn(800L, 6_000L))
        }
        session.tempoSettled = true
        finishSession(session)
    }

    private suspend fun releaseOutgoingWhenDone(session: Running) {
        val plan = session.plan
        val outgoing = session.outgoing
        val startedAtMs = android.os.SystemClock.uptimeMillis()
        while (scope.isActive && running === session && !session.released) {
            val elapsedMs = android.os.SystemClock.uptimeMillis() - startedAtMs
            val pausedUnexpectedly = elapsedMs > 450L &&
                !outgoing.playWhenReady &&
                outgoing.playbackState != Player.STATE_BUFFERING
            val ended = outgoing.playbackState == Player.STATE_ENDED ||
                outgoing.playbackState == Player.STATE_IDLE ||
                pausedUnexpectedly
            if (ended || outgoing.currentPosition >= plan.outReleaseMs) break
            delay(150)
        }
        if (session.released) return
        session.outProcessor.fadeOutNow()
        delay(90)
        if (session.released) return
        session.released = true
        MusicPlayerState.releaseDeckPlayer(outgoing)
        if (running === session) {
            active = false
            _mixing.value = false
            letIncomingThrough(session)
            report("Mixed with ${plan.displayLabel}")
            finishSession(session)
            if (running === session) schedule()
        }
    }

    private fun letIncomingThrough(session: Running) {
        val processor = session.inProcessor
        val beat = processor.currentBeat
        if (processor.idle || (!beat.isNaN() && beat >= session.plan.effectiveSwapBeat)) return
        processor.finish()
    }

    private fun finishSession(session: Running) {
        if (running !== session) return
        if (!session.released || !session.tempoSettled) return
        running = null
        active = false
        _mixing.value = false
        if (planningJob == null) userBaseParameters = null
        schedule()
    }

    private fun abortRunning(reason: String) {
        val session = running ?: return
        report("Mix ended ($reason)")
        running = null
        active = false
        _mixing.value = false
        cancelPending(clearCurrentProcessor = false)
        session.jobs.forEach { it.cancel() }
        session.inProcessor.finish()
        if (!session.released) {
            session.outProcessor.fadeOutNow()
            session.released = true
            retireOutgoing(session.outgoing)
        }
        val current = session.incoming.playbackParameters
        if (current.speed != session.base.speed) session.incoming.playbackParameters = session.base
        userBaseParameters = null
    }

    private fun scriptFor(
        plan: CrossmixPlan,
        role: CrossmixRole,
        calibrationMs: Double,
        calibrationNanos: Long,
    ) = CrossmixTransitionAudioProcessor.Script(
        role = role,
        style = plan.style,
        variation = plan.variation,
        lengthBeats = plan.effectiveLengthBeats,
        anchorMs = if (role == CrossmixRole.Outgoing) plan.outStartMs.toDouble() else plan.inMediaAt(0f),
        mediaPerBeatMs = if (role == CrossmixRole.Outgoing) plan.outBeatMs else plan.inMediaPerBeat,
        // Transport scripts count time in seconds, so endBeat below is a duration in seconds.
        musicalBeatMs = when {
            mixTransport != null && role == CrossmixRole.Outgoing -> mixOutBeatMs
            mixTransport != null -> mixInBeatMs
            role == CrossmixRole.Outgoing -> plan.outBeatMs
            else -> plan.inMediaPerBeat
        },
        endBeat = when {
            mixTransport != null && role == CrossmixRole.Outgoing -> plan.effectiveLengthBeats * plan.outBeatMs.toFloat() / 1_000f + 1f
            mixTransport != null -> plan.effectiveLengthBeats * plan.outBeatMs.toFloat() / 1_000f + 0.5f
            role == CrossmixRole.Outgoing -> plan.effectiveLengthBeats + plan.effectiveTailBeats + 2f
            else -> plan.inSettledBeat
        },
        calibrationMs = calibrationMs,
        calibrationNanos = calibrationNanos,
        yieldAmount = plan.yieldAmount,
        swapBeat = plan.effectiveSwapBeat,
        isPlainFade = plan.isPlainFade,
        transport = mixTransport,
        transportLengthMs = if (mixTransport != null) (plan.effectiveLengthBeats * plan.outBeatMs).toFloat() else 0f,
    )

    private fun stillCurrent(player: ExoPlayer, trackId: String): Boolean =
        MusicPlayerState.activeDeckPlayer() === player &&
            player.currentMediaItem?.mediaId == trackId &&
            MusicPlayerState.currentTrack?.id == trackId

    private suspend fun waitForOutgoing(
        player: ExoPlayer,
        trackId: String,
        targetMs: Double,
        precise: Boolean = false,
        requirePlaying: Boolean = false,
    ): Boolean {
        while (scope.isActive) {
            if (!stillCurrent(player, trackId)) return false
            val remaining = targetMs - player.currentPosition
            if (remaining <= 0 && (!requirePlaying || player.isPlaying)) return true
            if (!player.isPlaying) {
                wakeSignal.first()
                continue
            }
            val speed = player.playbackParameters.speed.coerceAtLeast(0.25f)
            val wall = remaining / speed
            if (wall > 3_000) {
                withTimeoutOrNull((wall - 2_000).toLong().coerceAtMost(30_000L)) { wakeSignal.first() }
            } else {
                delay(
                    when {
                        wall > 120 -> (wall / 3).toLong().coerceAtLeast(10L)
                        precise -> 2L
                        else -> wall.toLong().coerceAtLeast(1L)
                    },
                )
            }
        }
        return false
    }

    private fun computePlayAtMs(
        plan: CrossmixPlan,
        initialDelayMs: Double,
        startLatencyMs: Double,
        baseSpeed: Float,
        outDelayCompensationMs: Double,
    ): Double = plan.outMediaAt(plan.inStartBeat) + outDelayCompensationMs -
        initialDelayMs * plan.outSpeed / plan.inSpeed -
        startLatencyMs * baseSpeed * plan.outSpeed
}
