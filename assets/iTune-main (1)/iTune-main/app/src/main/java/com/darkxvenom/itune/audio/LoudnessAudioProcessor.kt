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

import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.serialization.Serializable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tanh

@Immutable
@Serializable
data class LoudnessSettings(
    val enabled: Boolean = false,
    val boostDb: Float = 4f,
    val compression: Float = 0.3f,
)

@Immutable
@Serializable
data class VolumeCurveSettings(
    val enabled: Boolean = false,
    val exponent: Float = 2.0f,
    val limit: Float = 1.0f,
) {
    fun shape(linearVolume: Float): Float {
        val v = linearVolume.coerceIn(0f, 1f)
        if (!enabled) return v
        return (limit.coerceIn(0.2f, 1f) * v.pow(exponent.coerceIn(1f, 4f))).coerceIn(0f, 1f)
    }
}

@Immutable
@Serializable
data class FxPreset(
    val id: String,
    val name: String,
    val dolbyAtmosEnabled: Boolean = false,
    val dolbyWidthWide: Boolean = true,
    val eightDAudioEnabled: Boolean = false,
    val eightDSpeedHz: Float = 0.15f,
    val eightDDepth: Float = 0.85f,
    val eightDReverbLevel: Float = 0.4f,
    val spatialAudioEnabled: Boolean = false,
    val spatialMode: SpatialMode = SpatialMode.CROSSFEED,
    val spatialCutoffHz: Float = 700f,
    val spatialFeedDb: Float = 4.5f,
    val spatialSpeakerAngle: Float = 30f,
    val spatialAmount: Float = 1f,
    val monoEnabled: Boolean = false,
    val reverb: ReverbSettings = ReverbSettings(),
    val loudness: LoudnessSettings = LoudnessSettings(),
    val volumeCurve: VolumeCurveSettings = VolumeCurveSettings(),
    val playbackSpeed: Float = 1f,
    val preservePitch: Boolean = true,
    val pitchSemitones: Float = 0f,
)

/**
 * Stereo-linked dynamic range compressor + makeup boost (0..12 dB) + soft-knee peak limiter
 * under -0.5 dBFS. Reports live gain reduction in [reductionDb] for the Audio FX meter.
 */
@UnstableApi
@Suppress("DEPRECATION")
class LoudnessAudioProcessor : AudioProcessor {

    @Volatile
    var settings: LoudnessSettings = LoudnessSettings()

    @Volatile
    var bypass: Boolean = false

    @Volatile
    var reductionDb: Float = 0f

    private var pendingFormat = AudioProcessor.AudioFormat.NOT_SET
    private var sampleRate = 0
    private var channels = 0

    private var buffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var outputBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var pcm = ShortArray(0)
    private var inputEnded = false

    private var amount = 0f
    private var envelope = 0f
    private var gain = 1f
    private var limiterGain = 1f
    private var attack = 0f
    private var release = 0f
    private var limiterRelease = 0f

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            pendingFormat = AudioProcessor.AudioFormat.NOT_SET
            return AudioProcessor.AudioFormat.NOT_SET
        }
        pendingFormat = inputAudioFormat
        return inputAudioFormat
    }

    override fun isActive(): Boolean = pendingFormat != AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        if (channels == 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        val params = settings
        val target = if (!bypass && params.enabled) 1f else 0f
        val out = replaceOutputBuffer(bytes)
        if (target == 0f && amount == 0f) {
            reductionDb = 0f
            out.put(inputBuffer)
            out.flip()
            return
        }

        val frames = bytes / (2 * channels)
        val count = frames * channels
        if (pcm.size < count) pcm = ShortArray(count)
        inputBuffer.order(ByteOrder.nativeOrder())
        inputBuffer.asShortBuffer().get(pcm, 0, count)
        inputBuffer.position(inputBuffer.position() + count * 2)
        val scale = 1f / 32768f

        val compression = params.compression.coerceIn(0f, 1f)
        val threshold = -10f - 24f * compression
        val slope = 1f - 1f / (1f + 3f * compression)
        val makeup = -threshold * slope * 0.5f * (if (compression > 0f) 1f else 0f)
        val boost = params.boostDb.coerceIn(0f, 12f)
        val toggleStep = 1f / (sampleRate * ToggleSeconds)

        var deepest = 1f
        var mostReduction = 0f
        var f = 0
        var idx = 0
        while (f < frames) {
            val block = minOf(Block, frames - f)
            val levelDb = 20f * log10(max(envelope, 1e-6f))
            val reduction = if (compression > 0f && levelDb > threshold) (threshold - levelDb) * slope else 0f
            if (reduction < mostReduction) mostReduction = reduction
            val targetGain = 10f.pow((boost + makeup + reduction) / 20f)
            val gainStep = (targetGain - gain) / block
            for (b in 0 until block) {
                val inL = pcm[idx] * scale
                val inR = if (channels == 2) pcm[idx + 1] * scale else inL
                val peakIn = max(abs(inL), abs(inR))
                envelope = if (peakIn > envelope) envelope + (peakIn - envelope) * attack
                else envelope + (peakIn - envelope) * release
                gain += gainStep
                amount = if (target > amount) minOf(target, amount + toggleStep) else maxOf(target, amount - toggleStep)

                var l = inL * gain
                var r = inR * gain
                val peakOut = max(abs(l), abs(r)) * limiterGain
                limiterGain = if (peakOut > Ceiling) limiterGain * Ceiling / peakOut
                else limiterGain + (1f - limiterGain) * limiterRelease
                if (limiterGain < deepest) deepest = limiterGain
                l *= limiterGain
                r *= limiterGain

                pcm[idx] = toPcm(inL + (l - inL) * amount)
                if (channels == 2) {
                    pcm[idx + 1] = toPcm(inR + (r - inR) * amount)
                    idx += 2
                } else {
                    idx++
                }
            }
            f += block
        }
        reductionDb = (mostReduction + 20f * log10(max(deepest, 1e-6f))) * amount
        out.asShortBuffer().put(pcm, 0, count)
        out.position(count * 2)
        out.flip()
    }

    private fun replaceOutputBuffer(size: Int): ByteBuffer {
        if (buffer.capacity() < size) {
            buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            buffer.clear()
        }
        outputBuffer = buffer
        return buffer
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val out = outputBuffer
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        return out
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === AudioProcessor.EMPTY_BUFFER

    @Deprecated("Deprecated in Java")
    override fun flush() {
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
        val format = pendingFormat
        if (format != AudioProcessor.AudioFormat.NOT_SET &&
            (format.sampleRate != sampleRate || format.channelCount != channels)
        ) {
            sampleRate = format.sampleRate
            channels = format.channelCount
            attack = 1f - exp(-1f / (AttackSeconds * sampleRate))
            release = 1f - exp(-1f / (ReleaseSeconds * sampleRate))
            limiterRelease = 1f - exp(-1f / (LimiterReleaseSeconds * sampleRate))
        }
        envelope = 0f
        gain = 1f
        limiterGain = 1f
        amount = if (!bypass && settings.enabled) 1f else 0f
        reductionDb = 0f
    }

    override fun reset() {
        flush()
        pendingFormat = AudioProcessor.AudioFormat.NOT_SET
        sampleRate = 0
        channels = 0
        buffer = AudioProcessor.EMPTY_BUFFER
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        pcm = ShortArray(0)
    }

    private companion object {
        const val Block = 32
        const val AttackSeconds = 0.005f
        const val ReleaseSeconds = 0.18f
        const val LimiterReleaseSeconds = 0.08f
        const val ToggleSeconds = 0.03f
        val Ceiling = 10f.pow(-0.5f / 20f)

        fun toPcm(v: Float): Short {
            val clamped = if (abs(v) > 0.96f) tanh(v.toDouble()).toFloat() else v
            return (clamped * 32767f).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
