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

import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.tan

/** Warm 2-pole Cytomic SVF Low-Pass AudioProcessor supporting all PCM depths inside ExoPlayer decks. */
@UnstableApi
class LowPassAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var mix: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    @Volatile
    var cutoffHz: Float = 900f
        set(value) {
            field = value.coerceIn(200f, 18000f)
        }

    @Volatile
    var bypass: Boolean = false

    private var channels = 0
    private var encoding = C.ENCODING_INVALID
    private var configuredSampleRate = 48000f
    private var lastCutoffHz = -1f
    private var svfA1 = 0f
    private var svfA2 = 0f
    private var svfA3 = 0f
    private var svfIc1 = FloatArray(0)
    private var svfIc2 = FloatArray(0)
    private var smoothMix = 0f
    private var reusableOutputBuffer: ByteBuffer? = null
    private var inputScratch = ByteArray(0)
    private var loggedActiveFrame = false

    private fun updateSvfCoefficients(cut: Float) {
        val safeFs = configuredSampleRate.coerceAtLeast(8000f)
        val clampedCut = cut.coerceIn(180f, safeFs * 0.44f)
        val g = tan(PI * clampedCut / safeFs).toFloat()
        val k = 1.15f // warm gentle resonance without harsh peaking
        val a1 = 1f / (1f + g * (g + k))
        svfA1 = a1
        svfA2 = g * a1
        svfA3 = g * svfA2
        lastCutoffHz = cut
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val supported = inputAudioFormat.encoding in SUPPORTED_ENCODINGS
        if (!supported) {
            Log.w(TAG, "Unsupported decoded PCM encoding ${inputAudioFormat.encoding}; hardware EQ remains available")
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        encoding = inputAudioFormat.encoding
        svfIc1 = FloatArray(channels)
        svfIc2 = FloatArray(channels)
        smoothMix = 0f
        loggedActiveFrame = false
        configuredSampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1).toFloat()
        updateSvfCoefficients(cutoffHz)
        Log.d(TAG, "Configured ${inputAudioFormat.sampleRate}Hz, $channels-channel PCM (${inputAudioFormat.encoding})")
        return inputAudioFormat
    }

    override fun onFlush() {
        svfIc1.fill(0f)
        svfIc2.fill(0f)
        smoothMix = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val activeCut = cutoffHz.coerceIn(200f, 18000f)
        if (activeCut != lastCutoffHz && configuredSampleRate > 0f) {
            updateSvfCoefficients(activeCut)
        }
        val targetAmount = if (bypass) 0f else mix
        val inputPosition = inputBuffer.position()
        val inputLimit = inputBuffer.limit()
        val inputSize = inputBuffer.remaining()
        val aliasesPreviousOutput = inputBuffer === reusableOutputBuffer

        if (!bypass && targetAmount > 0f && !loggedActiveFrame) {
            loggedActiveFrame = true
            Log.i(TAG, "Cytomic SVF low-pass is processing audio frames")
        }

        // BaseAudioProcessor reuses its output buffer. The pipeline may feed that same
        // buffer back into this processor on a later frame, so preserve the source before
        // replaceOutputBuffer clears it when we need to transform samples.
        val source = if (aliasesPreviousOutput && (targetAmount > 0.001f || smoothMix > 0.001f) && channels > 0) {
            if (inputScratch.size < inputSize) inputScratch = ByteArray(inputSize)
            inputBuffer.get(inputScratch, 0, inputSize)
            ByteBuffer.wrap(inputScratch, 0, inputSize).order(ByteOrder.nativeOrder())
        } else {
            inputBuffer
        }

        if ((targetAmount <= 0.001f && smoothMix <= 0.001f) || channels <= 0) {
            smoothMix = 0f
            val output = replaceOutputBuffer(inputSize)
            reusableOutputBuffer = output
            if (output === inputBuffer) {
                output.limit(inputLimit)
                output.position(inputPosition)
            } else {
                output.put(inputBuffer)
                output.flip()
            }
            return
        }

        source.order(ByteOrder.nativeOrder())
        val output = replaceOutputBuffer(inputSize).order(ByteOrder.nativeOrder())
        reusableOutputBuffer = output
        val bytesPerSample = bytesPerSample(encoding)
        val mixStep = 1f / (configuredSampleRate * 0.015f).coerceAtLeast(1f)
        val a1 = svfA1
        val a2 = svfA2
        val a3 = svfA3
        while (source.remaining() >= bytesPerSample * channels) {
            smoothMix += (targetAmount - smoothMix) * mixStep.coerceAtMost(0.05f)
            val m = smoothMix.coerceIn(0f, 1f)
            for (channel in 0 until channels) {
                val v0 = readSample(source)
                val ic1 = svfIc1[channel]
                val ic2 = svfIc2[channel]
                val v3 = v0 - ic2
                val v1 = a1 * ic1 + a2 * v3
                val v2 = ic2 + a2 * ic1 + a3 * v3
                svfIc1[channel] = 2f * v1 - ic1
                svfIc2[channel] = 2f * v2 - ic2
                val mixed = (v0 + (v2 - v0) * m).coerceIn(-1f, 1f)
                writeSample(output, mixed)
            }
        }
        output.flip()
    }
    // Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

    private fun readSample(buffer: ByteBuffer): Float = when (encoding) {
        C.ENCODING_PCM_8BIT -> ((buffer.get().toInt() and 0xFF) - 128) / 128f
        C.ENCODING_PCM_16BIT -> buffer.short / 32768f
        C.ENCODING_PCM_24BIT -> {
            val b0 = buffer.get().toInt() and 0xFF
            val b1 = buffer.get().toInt() and 0xFF
            val b2 = buffer.get().toInt()
            var value = b0 or (b1 shl 8) or (b2 shl 16)
            if (value and 0x800000 != 0) value = value or -0x1000000
            value / 8_388_608f
        }
        C.ENCODING_PCM_32BIT -> buffer.int / 2_147_483_648f
        C.ENCODING_PCM_FLOAT -> buffer.float
        else -> 0f
    }

    private fun writeSample(buffer: ByteBuffer, sample: Float) {
        when (encoding) {
            C.ENCODING_PCM_8BIT -> buffer.put((sample * 127f + 128f).roundToInt().coerceIn(0, 255).toByte())
            C.ENCODING_PCM_16BIT -> buffer.putShort((sample * Short.MAX_VALUE).roundToInt().toShort())
            C.ENCODING_PCM_24BIT -> {
                val value = (sample * 8_388_607f).roundToInt()
                buffer.put(value.toByte())
                buffer.put((value shr 8).toByte())
                buffer.put((value shr 16).toByte())
            }
            C.ENCODING_PCM_32BIT -> {
                val value = when {
                    sample >= 1f -> Int.MAX_VALUE
                    sample <= -1f -> Int.MIN_VALUE
                    else -> (sample * Int.MAX_VALUE.toDouble()).toLong().toInt()
                }
                buffer.putInt(value)
            }
            C.ENCODING_PCM_FLOAT -> buffer.putFloat(sample)
        }
    }

    private fun bytesPerSample(encoding: Int): Int = when (encoding) {
        C.ENCODING_PCM_8BIT -> 1
        C.ENCODING_PCM_16BIT -> 2
        C.ENCODING_PCM_24BIT -> 3
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
        else -> 0
    }

    private companion object {
        const val TAG = "LowPassDSP"
        val SUPPORTED_ENCODINGS = setOf(
            C.ENCODING_PCM_8BIT,
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT,
        )
    }
}
