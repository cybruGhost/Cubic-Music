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

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.serialization.Serializable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

@Serializable
enum class SpatialMode {
    CROSSFEED,
    SPEAKERS,
}

/**
 * Spatial Audio & Mono DSP processor:
 * - Crossfeed mode: head-shadow low-pass & interaural feed attenuation (adjustable cutoff Hz & feed dB)
 * - Virtual Speakers mode: adjustable stereo speaker angle (±10°..90°) + Mid/Side soundstage expansion
 * - Mono mixdown option with smooth stereo-to-mono fold
 */
@UnstableApi
class SpatialAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var enabled: Boolean = false

    @Volatile
    var bypass: Boolean = false

    @Volatile
    var widthGain: Float = 2.5f
        set(value) {
            field = value.coerceIn(1.0f, 3.0f)
        }

    @Volatile
    var crossfeedEnabled: Boolean = true

    @Volatile
    var mode: SpatialMode = SpatialMode.CROSSFEED

    @Volatile
    var cutoffHz: Float = 700f
        set(value) {
            field = value.coerceIn(300f, 1500f)
        }

    @Volatile
    var feedDb: Float = 4.5f
        set(value) {
            field = value.coerceIn(1f, 15f)
        }

    @Volatile
    var speakerAngle: Float = 30f
        set(value) {
            field = value.coerceIn(10f, 90f)
        }

    @Volatile
    var amount: Float = 1.0f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    @Volatile
    var mono: Boolean = false

    private val outputGain = 0.82f
    private var sampleRate = 44100

    private var delayLeft = ShortArray(0)
    private var delayRight = ShortArray(0)
    private var delayIndex = 0
    private var lowpassLeft = 0f
    private var lowpassRight = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val delaySamples = (sampleRate * DELAY_MS / 1000f)
            .roundToInt()
            .coerceAtLeast(1)
        delayLeft = ShortArray(delaySamples)
        delayRight = ShortArray(delaySamples)
        delayIndex = 0
        lowpassLeft = 0f
        lowpassRight = 0f
        return inputAudioFormat
    }

    override fun onFlush() {
        resetState()
    }

    fun resetState() {
        delayLeft.fill(0)
        delayRight.fill(0)
        delayIndex = 0
        lowpassLeft = 0f
        lowpassRight = 0f
    }
    // Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        if (bypass || (!enabled && !mono)) {
            val outputBuffer = replaceOutputBuffer(remaining)
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val frameCount = remaining / BYTES_PER_FRAME
        if (frameCount == 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }

        val bytesToProcess = frameCount * BYTES_PER_FRAME
        val outputBuffer = replaceOutputBuffer(bytesToProcess)

        inputBuffer.order(ByteOrder.nativeOrder())
        outputBuffer.order(ByteOrder.nativeOrder())

        val delaySize = delayLeft.size
        val amt = if (enabled) amount else 0f
        val effectiveWidth = 1f + (widthGain - 1f) * amt
        val isSpeakers = mode == SpatialMode.SPEAKERS
        val speakerRatio = ((speakerAngle - 10f) / 80f).coerceIn(0f, 1f)
        val effectiveCrossfeedGain = if (isSpeakers) {
            (0.32f - 0.14f * speakerRatio) * amt
        } else {
            10f.pow(-feedDb / 20f).coerceIn(0.05f, 0.65f) * amt
        }
        val effectiveCutoff = if (isSpeakers) 900f - speakerRatio * 280f else cutoffHz
        val lpCoeff = (1f - exp(-2.0 * PI * effectiveCutoff / sampleRate).toFloat()).coerceIn(0.04f, 0.85f)
        val doCrossfeed = enabled && (crossfeedEnabled || isSpeakers) && delaySize > 0
        val delayOffsetSamples = if (isSpeakers) {
            (sampleRate * (0.00022f + 0.00045f * sin(Math.toRadians(speakerAngle.toDouble())).toFloat()))
                .roundToInt()
                .coerceIn(1, (delaySize - 1).coerceAtLeast(1))
        } else {
            (delaySize - 1).coerceAtLeast(1)
        }
        val isMono = mono

        repeat(frameCount) {
            val left = inputBuffer.short.toInt()
            val right = inputBuffer.short.toInt()

            if (isMono) {
                val m = ((left + right) * 0.5f)
                val s = clampToShort(m)
                outputBuffer.putShort(s)
                outputBuffer.putShort(s)
            } else {
                val mid = (left + right) * 0.5f
                val side = (left - right) * 0.5f * effectiveWidth
                var widenedLeft = mid + side
                var widenedRight = mid - side

                if (doCrossfeed) {
                    val readIdx = (delayIndex - delayOffsetSamples + delaySize) % delaySize
                    val delayedRight = delayRight[readIdx].toFloat()
                    val delayedLeft = delayLeft[readIdx].toFloat()
                    lowpassLeft += lpCoeff * (delayedRight - lowpassLeft)
                    lowpassRight += lpCoeff * (delayedLeft - lowpassRight)
                    widenedLeft += lowpassLeft * effectiveCrossfeedGain
                    widenedRight += lowpassRight * effectiveCrossfeedGain

                    delayLeft[delayIndex] = left.toShort()
                    delayRight[delayIndex] = right.toShort()
                    delayIndex = (delayIndex + 1) % delaySize
                }

                val mixGain = 1f - (1f - outputGain) * amt
                outputBuffer.putShort(clampToShort(widenedLeft * mixGain))
                outputBuffer.putShort(clampToShort(widenedRight * mixGain))
            }
        }

        if (inputBuffer.hasRemaining()) {
            inputBuffer.position(inputBuffer.limit())
        }
        outputBuffer.flip()
    }

    private fun clampToShort(value: Float): Short =
        value.coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat()).toInt().toShort()

    private companion object {
        const val BYTES_PER_FRAME = 4
        const val DELAY_MS = 15
    }
}
