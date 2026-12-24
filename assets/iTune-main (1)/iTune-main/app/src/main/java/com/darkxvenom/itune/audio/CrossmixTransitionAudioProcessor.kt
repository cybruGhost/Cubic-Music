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

package com.darkxvenom.itune.audio

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.crossmix.CrossmixRole
import com.darkxvenom.itune.crossmix.CrossmixStyle
import com.darkxvenom.itune.crossmix.FxParams
import com.darkxvenom.itune.crossmix.TransportEffect
import com.darkxvenom.itune.crossmix.evaluate
import com.darkxvenom.itune.crossmix.headroom
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Sample-accurate C++-accelerated Transition, Crossfade, AutoMix & Transport Effect processor.
 * Reads sample-exact timestamps from [CrossmixClockSink], evaluates curve parameters every block,
 * and delegates all heavy SVF/bass-cut/reverb/echo/deck/beat-lock DSP to native C++.
 */
@UnstableApi
@Suppress("DEPRECATION")
class CrossmixTransitionAudioProcessor : AudioProcessor {

    data class Script(
        val role: CrossmixRole,
        val style: CrossmixStyle,
        val variation: Int,
        val lengthBeats: Float,
        val anchorMs: Double,
        val mediaPerBeatMs: Double,
        val musicalBeatMs: Double,
        val endBeat: Float,
        val calibrationMs: Double,
        val calibrationNanos: Long,
        val yieldAmount: Float = 0f,
        val swapBeat: Float = lengthBeats,
        val isPlainFade: Boolean = false,
        val transport: TransportEffect? = null,
        val transportLengthMs: Float = 0f,
    )

    private class ArmedScript(
        val script: Script,
        val generation: Int,
        val preserveDelayAndHistory: Boolean,
    )

    @Volatile private var armedScript: ArmedScript? = null
    private var nextArmGeneration = 0
    private var renderedGeneration = 0
    private val script: Script? get() = armedScript?.script
    @Volatile private var pendingTimestampUs = Long.MIN_VALUE
    @Volatile private var streamOffsetUs = 0L
    @Volatile private var targetDelayMs = 0.0
    @Volatile private var finishing = false
    @Volatile private var fadingOut = false
    @Volatile private var silenced = false

    @Volatile var currentBeat = Float.NaN
        private set
    @Volatile var currentDelayMs = 0.0
        private set
    @Volatile var idle = true
        private set

    private var sampleRate = 0
    private var channels = 0
    private var encoding = C.ENCODING_PCM_16BIT
    private var outputBuffer = EmptyBuffer
    private var buffer = EmptyBuffer
    private var directCopy = EmptyBuffer
    private var inputEnded = false

    private var mediaFrame = 0.0
    private var transportElapsedFrames = 0L
    private var clockValid = false
    private var scriptHeard = false
    private var calibrated = false
    private var clockCorrectionMs = 0.0

    private var nativeHandle = 0L
    private var finishMix = 0f
    private var outFade = 1f
    private var lastDeckMode = FxParams.Deck.Live
    private var lastLoopMark = Float.NaN

    private val params = FxParams()
    private val otherParams = FxParams()
    private val nativeParams = FloatArray(TransitionNativeBridge.P_COUNT)
    private val dspLock = Any()

    fun arm(script: Script, preserveDelayAndHistory: Boolean = false) {
        finishing = false
        fadingOut = false
        silenced = false
        currentBeat = Float.NaN
        scriptHeard = false
        calibrated = false
        clockCorrectionMs = 0.0
        targetDelayMs = 0.0
        finishMix = 0f
        outFade = 1f
        val gen = ++nextArmGeneration
        armedScript = ArmedScript(script, gen, preserveDelayAndHistory)
        idle = false
    }

    fun setBeatLockDelay(delayMs: Double) {
        targetDelayMs = delayMs.coerceIn(0.0, 440.0)
    }

    fun finish() {
        finishing = true
        targetDelayMs = 0.0
    }

    fun fadeOutNow() {
        fadingOut = true
    }

    fun clear() {
        armedScript?.script?.let { JointLevel.release(it.role) }
        armedScript = null
        finishing = false
        fadingOut = false
        silenced = false
        targetDelayMs = 0.0
        currentBeat = Float.NaN
        currentDelayMs = 0.0
        idle = true
    }

    fun release() {
        clear()
        synchronized(dspLock) {
            if (nativeHandle != 0L) {
                TransitionNativeBridge.nativeDestroy(nativeHandle)
                nativeHandle = 0L
            }
        }
    }

    fun onInputTimestamp(presentationTimeUs: Long) {
        pendingTimestampUs = presentationTimeUs
    }

    fun onStreamOffset(offsetUs: Long) {
        if (offsetUs != streamOffsetUs) clockCorrectionMs = 0.0
        streamOffsetUs = offsetUs
    }

    @Volatile private var supported = true
    @Volatile private var pendingSupported = true
    private var pendingRate = 0
    private var pendingChannels = 0
    private var pendingEncoding = C.ENCODING_PCM_16BIT

    @Volatile var format = "not set up yet"
        private set

    val configured: Boolean get() = sampleRate > 0 || !supported
    val unsupported: Boolean get() = !supported
    val canRender: Boolean get() = supported && sampleRate > 0

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val takes = (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) &&
            inputAudioFormat.channelCount in 1..2
        format = "${inputAudioFormat.sampleRate} Hz, ${inputAudioFormat.channelCount} ch, enc ${inputAudioFormat.encoding}"
        pendingSupported = takes
        pendingRate = if (takes) inputAudioFormat.sampleRate else 0
        pendingChannels = if (takes) inputAudioFormat.channelCount else 0
        pendingEncoding = if (takes) inputAudioFormat.encoding else C.ENCODING_PCM_16BIT
        return if (takes) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET
    }

    override fun isActive(): Boolean = pendingSupported

    fun canBypass(): Boolean = armedScript == null || sampleRate <= 0

    fun advanceIdleClock(bytes: Int) {
        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        if (bytes <= 0 || channels <= 0 || sampleRate <= 0) return
        val timestamp = pendingTimestampUs
        if (timestamp != Long.MIN_VALUE) {
            pendingTimestampUs = Long.MIN_VALUE
            mediaFrame = (timestamp - streamOffsetUs) * sampleRate / 1_000_000.0
            clockValid = mediaFrame > -sampleRate
        }
        mediaFrame += bytes / (channels * bytesPerSample)
        if (armedScript == null) idle = true
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frames = size / (channels * bytesPerSample).coerceAtLeast(1)

        val timestamp = pendingTimestampUs
        if (timestamp != Long.MIN_VALUE) {
            pendingTimestampUs = Long.MIN_VALUE
            mediaFrame = (timestamp - streamOffsetUs) * sampleRate / 1_000_000.0
            clockValid = mediaFrame > -sampleRate
        }

        val armed = armedScript
        if (armed == null || sampleRate <= 0 || channels <= 0) {
            val out = replaceOutputBuffer(size)
            out.put(inputBuffer)
            out.flip()
            mediaFrame += frames
            if (armed == null) idle = true
            return
        }

        synchronized(dspLock) {
            if (!TransitionNativeBridge.loaded) {
                val out = replaceOutputBuffer(size)
                out.put(inputBuffer)
                out.flip()
                mediaFrame += frames
                return
            }
            if (nativeHandle == 0L) {
                nativeHandle = TransitionNativeBridge.nativeCreate(sampleRate)
            } else {
                TransitionNativeBridge.nativeEnsureRate(nativeHandle, sampleRate)
            }
            if (armed.generation != renderedGeneration) {
                renderedGeneration = armed.generation
                TransitionNativeBridge.nativeReset(nativeHandle, armed.preserveDelayAndHistory)
                transportElapsedFrames = 0L
                lastDeckMode = FxParams.Deck.Live
                lastLoopMark = Float.NaN
                finishMix = 0f
                outFade = 1f
            }

            val active = armed.script
            val out = replaceOutputBuffer(size)

            if (silenced) {
                JointLevel.release(active.role)
                if (encoding == C.ENCODING_PCM_FLOAT) {
                    for (i in 0 until frames * channels) out.putFloat(0f)
                } else {
                    for (i in 0 until frames * channels) out.putShort(0)
                }
                inputBuffer.position(inputBuffer.limit())
                out.flip()
                mediaFrame += frames
                return
            }

            val mediaMs = if (clockValid) (mediaFrame * 1000.0 / sampleRate) else {
                calibrateClock(active)
                active.calibrationMs
            }
            if (!calibrated && active.calibrationNanos > 0L) {
                calibrated = true
                val expectedNow = active.calibrationMs + (System.nanoTime() - active.calibrationNanos) / 1_000_000.0
                val err = mediaMs - expectedNow
                if (kotlin.math.abs(err) > 1_200.0) {
                    clockCorrectionMs = expectedNow - mediaMs
                }
            }
            val correctedMs = mediaMs + clockCorrectionMs
            val transportMode = active.transport != null && active.transportLengthMs > 0f
            // A transport effect is locked to MEDIA time: the outgoing deck's effect only starts once
            // the sample at its anchor reaches the processor, so it lines up with the next song
            // starting on the other deck no matter how much audio is already buffered ahead.
            val transportLive = !transportMode ||
                active.role == CrossmixRole.Incoming ||
                correctedMs >= active.anchorMs - TRANSPORT_START_SLACK_MS
            val beatAtStart = if (transportMode) {
                if (transportLive) {
                    // Transport scripts express endBeat in SECONDS (see TransportTransitions and
                    // TransitionEngine.scriptFor); musicalBeatMs only feeds beat-synced DSP.
                    (transportElapsedFrames.toDouble() / sampleRate).toFloat()
                } else {
                    -1f
                }
            } else {
                ((correctedMs - active.anchorMs) / active.mediaPerBeatMs).toFloat()
            }
            currentBeat = beatAtStart
            if (beatAtStart >= 0f && !scriptHeard) scriptHeard = true

            evaluateBlockParams(active, beatAtStart, frames)

            val source = if (inputBuffer.isDirect) inputBuffer else {
                if (directCopy.capacity() < size) directCopy = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
                directCopy.clear()
                directCopy.put(inputBuffer.duplicate())
                directCopy.flip()
                directCopy
            }

            val peak = if (encoding == C.ENCODING_PCM_FLOAT) {
                TransitionNativeBridge.nativeProcessPcmFloat(
                    nativeHandle,
                    source,
                    source.position(),
                    out,
                    0,
                    frames,
                    channels,
                    nativeParams,
                )
            } else {
                TransitionNativeBridge.nativeProcessPcm16(
                    nativeHandle,
                    source,
                    source.position(),
                    out,
                    0,
                    frames,
                    channels,
                    nativeParams,
                )
            }
            JointLevel.report(active.role, peak)
            currentDelayMs = TransitionNativeBridge.nativeGetDelayFrames(nativeHandle) * 1000.0 / sampleRate
            out.position(0)
            out.limit(size)
            inputBuffer.position(inputBuffer.limit())
            mediaFrame += frames
            if (active.transport != null && transportLive) {
                transportElapsedFrames += frames
            }

            if (active.role == CrossmixRole.Outgoing && !currentBeat.isNaN() && currentBeat > active.endBeat &&
                armedScript?.generation == armed.generation
            ) {
                silenced = true
            }
            val settled = (finishing && finishMix >= 0.995f && currentDelayMs < 0.2) ||
                (active.role == CrossmixRole.Incoming && beatAtStart > active.endBeat && currentDelayMs < 0.2)
            if (settled) {
                armedScript = null
                JointLevel.release(active.role)
                idle = true
            }
        }
    }

    private fun calibrateClock(active: Script) {
        if (!clockValid && active.calibrationNanos > 0L) {
            clockValid = true
            mediaFrame = active.calibrationMs * sampleRate / 1000.0
        }
    }

    private fun evaluateBlockParams(active: Script, beat: Float, frames: Int) {
        val otherRole = if (active.role == CrossmixRole.Outgoing) CrossmixRole.Incoming else CrossmixRole.Outgoing
        when {
            active.transport != null -> {
                val p = if (active.transportLengthMs > 0f) {
                    (transportElapsedFrames.toDouble() / max(1.0, sampleRate * active.transportLengthMs * 0.001))
                        .toFloat()
                        .coerceIn(0f, 1f)
                } else 1f
                active.transport.evaluate(active.role, p, active.transportLengthMs, params)
                otherParams.reset()
                otherParams.gain = 0f
            }
            active.isPlainFade -> {
                params.reset()
                otherParams.reset()
                val p = (beat / active.lengthBeats).coerceIn(0f, 1f)
                val eased = p * p * (3f - 2f * p)
                val angle = eased * (PI.toFloat() / 2f)
                if (active.role == CrossmixRole.Outgoing) {
                    params.gain = if (beat <= active.lengthBeats) cos(angle) else 0f
                    otherParams.gain = sin(angle)
                    // Shape Auto & Manual Crossfade through C++ Cytomic SVF low-pass roll-off & bass yield
                    params.highCutHz = if (beat <= 0f) {
                        FxParams.OpenHz
                    } else {
                        (FxParams.OpenHz * (1_600f / FxParams.OpenHz).toDouble().pow(eased.toDouble().pow(0.85))).toFloat()
                    }
                    params.resonance = 0.78f
                    params.bassCut = if (p > 0.35f) ((p - 0.35f) / 0.65f).coerceIn(0f, 1f) * 0.65f else 0f
                } else {
                    params.gain = if (beat < 0f) 0f else sin(angle)
                    otherParams.gain = cos(angle)
                    params.lowCutHz = if (beat <= 0f) 380f else (380f * (1f - eased)).coerceAtLeast(0f)
                    params.resonance = 0.75f
                }
            }
            else -> {
                active.style.evaluate(active.role, beat, active.lengthBeats, active.swapBeat, active.variation, params)
                active.style.evaluate(otherRole, beat, active.lengthBeats, active.swapBeat, active.variation, otherParams)
                if (active.yieldAmount > 0f) {
                    active.style.yieldVocals(active.role, beat, active.lengthBeats, active.swapBeat, active.yieldAmount, params)
                    active.style.yieldVocals(otherRole, beat, active.lengthBeats, active.swapBeat, active.yieldAmount, otherParams)
                }
            }
        }

        if (params.orbit > 0.005f) {
            val orbitPhase = (beat / params.orbitBeats) * (2.0 * PI)
            params.pan = (params.pan + sin(orbitPhase).toFloat() * 0.85f * params.orbit).coerceIn(-1f, 1f)
        }

        if (finishing) {
            val step = frames.toFloat() / max(1f, sampleRate * 0.06f)
            finishMix = min(1f, finishMix + step)
            params.gain += (1f - params.gain) * finishMix
            params.lowCutHz *= (1f - finishMix)
            params.highCutHz += (FxParams.OpenHz - params.highCutHz) * finishMix
            params.bassCut *= (1f - finishMix)
            params.echoSend *= (1f - finishMix)
            params.reverbSend *= (1f - finishMix)
            params.flangerMix *= (1f - finishMix)
            params.crush *= (1f - finishMix)
            params.noiseLevel *= (1f - finishMix)
            params.gateDepth *= (1f - finishMix)
            params.width += (1f - params.width) * finishMix
            params.pan *= (1f - finishMix)
            params.deck = FxParams.Deck.Live
        }
        if (fadingOut) {
            val step = frames.toFloat() / max(1f, sampleRate * 0.07f)
            outFade = max(0f, outFade - step)
            params.gain *= outFade
            params.echoSend *= outFade
            params.reverbSend *= outFade
            params.noiseLevel *= outFade
            if (outFade <= 0.001f) silenced = true
        }

        val hRoom = if (active.transport != null || finishing || fadingOut) 1f
        else headroom(params.gain, otherParams.gain)

        val markChanged = if (params.deck == FxParams.Deck.Loop &&
            (lastDeckMode != FxParams.Deck.Loop || params.deckMark != lastLoopMark)
        ) 1f else 0f
        lastDeckMode = params.deck
        lastLoopMark = params.deckMark

        nativeParams[TransitionNativeBridge.P_GAIN] = params.gain
        nativeParams[TransitionNativeBridge.P_LOW_CUT_HZ] = params.lowCutHz
        nativeParams[TransitionNativeBridge.P_HIGH_CUT_HZ] = params.highCutHz
        nativeParams[TransitionNativeBridge.P_RESONANCE] = params.resonance
        nativeParams[TransitionNativeBridge.P_LOW_BAND] = params.lowBand
        nativeParams[TransitionNativeBridge.P_MID_BAND] = params.midBand
        nativeParams[TransitionNativeBridge.P_HIGH_BAND] = params.highBand
        nativeParams[TransitionNativeBridge.P_VOCAL_CENTER_CUT] = params.vocalCenterCut
        nativeParams[TransitionNativeBridge.P_SIDE_CUT] = params.sideCut
        nativeParams[TransitionNativeBridge.P_BASS_CUT] = params.bassCut
        nativeParams[TransitionNativeBridge.P_ECHO_SEND] = params.echoSend
        nativeParams[TransitionNativeBridge.P_ECHO_BEATS] = params.echoBeats
        nativeParams[TransitionNativeBridge.P_ECHO_FEEDBACK] = params.echoFeedback
        nativeParams[TransitionNativeBridge.P_ECHO_TONE] = params.echoTone
        nativeParams[TransitionNativeBridge.P_ECHO_PINGPONG] = if (params.echoPingPong) 1f else 0f
        nativeParams[TransitionNativeBridge.P_REVERB_SEND] = params.reverbSend
        nativeParams[TransitionNativeBridge.P_REVERB_SIZE] = params.reverbSize
        nativeParams[TransitionNativeBridge.P_REVERB_FREEZE] = params.reverbFreeze
        nativeParams[TransitionNativeBridge.P_GATE_DEPTH] = params.gateDepth
        nativeParams[TransitionNativeBridge.P_GATE_DIVISION] = params.gateDivision
        nativeParams[TransitionNativeBridge.P_GATE_DUTY] = params.gateDuty
        nativeParams[TransitionNativeBridge.P_FLANGER_MIX] = params.flangerMix
        nativeParams[TransitionNativeBridge.P_FLANGER_RATE] = params.flangerRateHz
        nativeParams[TransitionNativeBridge.P_CRUSH] = params.crush
        nativeParams[TransitionNativeBridge.P_PAN] = params.pan
        nativeParams[TransitionNativeBridge.P_WIDTH] = params.width
        nativeParams[TransitionNativeBridge.P_NOISE_LEVEL] = params.noiseLevel
        nativeParams[TransitionNativeBridge.P_NOISE_HZ] = params.noiseHz
        nativeParams[TransitionNativeBridge.P_DECK_MODE] = when (params.deck) {
            FxParams.Deck.Live -> 0f
            FxParams.Deck.Loop -> 1f
            FxParams.Deck.SpinBack -> 2f
            FxParams.Deck.TapeStop -> 3f
        }
        nativeParams[TransitionNativeBridge.P_DECK_AMOUNT] = params.deckAmount
        nativeParams[TransitionNativeBridge.P_DECK_MARK_CHANGE] = markChanged
        nativeParams[TransitionNativeBridge.P_BEAT_LOCK_DELAY_MS] = targetDelayMs.toFloat()
        nativeParams[TransitionNativeBridge.P_MUSICAL_BEAT_MS] = active.musicalBeatMs.toFloat()
        nativeParams[TransitionNativeBridge.P_BEAT_POS] = beat
        nativeParams[TransitionNativeBridge.P_BEATS_PER_FRAME] =
            (1000.0 / (sampleRate * active.mediaPerBeatMs)).toFloat()
        nativeParams[TransitionNativeBridge.P_HEADROOM] = hRoom
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val out = outputBuffer
        outputBuffer = EmptyBuffer
        return out
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === EmptyBuffer

    @Deprecated("Deprecated in Java")
    override fun flush() {
        supported = pendingSupported
        sampleRate = pendingRate
        channels = pendingChannels
        encoding = pendingEncoding
        synchronized(dspLock) {
            if (sampleRate > 0 && TransitionNativeBridge.loaded) {
                if (nativeHandle == 0L) {
                    // Allocate the multi-megabyte DSP state while the sink is being configured, not
                    // inside the first audio block of a live song (that stalls the audio thread and
                    // is audible as a hiccup when a transition or play/pause fade arms).
                    nativeHandle = TransitionNativeBridge.nativeCreate(sampleRate)
                } else {
                    TransitionNativeBridge.nativeEnsureRate(nativeHandle, sampleRate)
                    TransitionNativeBridge.nativeReset(nativeHandle, false)
                }
            }
        }
        outputBuffer = EmptyBuffer
        inputEnded = false
        clockValid = false
        transportElapsedFrames = 0L
        if (scriptHeard) {
            if (script?.role == CrossmixRole.Incoming) clear() else fadingOut = true
        }
    }

    override fun reset() {
        pendingSupported = true
        pendingRate = 0
        pendingChannels = 0
        pendingEncoding = C.ENCODING_PCM_16BIT
        outputBuffer = EmptyBuffer
        inputEnded = false
        release()
        sampleRate = 0
        channels = 0
        encoding = C.ENCODING_PCM_16BIT
        idle = true
    }

    private fun replaceOutputBuffer(size: Int): ByteBuffer {
        if (buffer.capacity() < size) buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        else buffer.clear()
        outputBuffer = buffer
        return buffer
    }

    private object JointLevel {
        @Volatile private var outPeak = 0f
        @Volatile private var inPeak = 0f
        @Volatile private var outAtMs = 0L
        @Volatile private var inAtMs = 0L

        fun report(role: CrossmixRole, level: Float) {
            val now = SystemClock.uptimeMillis()
            if (role == CrossmixRole.Outgoing) { outPeak = level; outAtMs = now }
            else { inPeak = level; inAtMs = now }
        }

        fun release(role: CrossmixRole) {
            if (role == CrossmixRole.Outgoing) outPeak = 0f else inPeak = 0f
        }
    }

    private companion object {
        private const val TRANSPORT_START_SLACK_MS = 5.0
        private val EmptyBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}
