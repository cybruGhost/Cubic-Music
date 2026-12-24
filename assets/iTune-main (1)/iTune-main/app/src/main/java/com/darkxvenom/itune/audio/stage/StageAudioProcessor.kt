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

package com.darkxvenom.itune.audio.stage

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 3D Sims real-time C++ spatializer + 6-stem room processor.
 * Zero-overhead pass-through while disabled and idle; handles stereo and 3..8-channel surround fold-down.
 */
@UnstableApi
@Suppress("DEPRECATION")
class StageAudioProcessor(
    private val contextProvider: () -> Context?,
    private val paramsProvider: () -> StageParams,
) : AudioProcessor {

    val stageLevels = FloatArray(StageNative.Kinds)

    private var pendingFormat = AudioProcessor.AudioFormat.NOT_SET
    private var sampleRate = 0
    private var channels = 0
    private var handle = 0L

    private var buffer: ByteBuffer = EMPTY_BUFFER
    private var outputBuffer: ByteBuffer = EMPTY_BUFFER
    private var directCopy: ByteBuffer = EMPTY_BUFFER
    private var inputEnded = false

    private var pushed: StageParams? = null
    private var idle = true

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.sampleRate <= 0) return notSet()
        return when (inputAudioFormat.channelCount) {
            2 -> {
                pendingFormat = inputAudioFormat
                inputAudioFormat
            }
            in 3..8 -> if (paramsProvider().enabled && StageNative.loaded) {
                pendingFormat = inputAudioFormat
                AudioProcessor.AudioFormat(inputAudioFormat.sampleRate, 2, C.ENCODING_PCM_16BIT)
            } else {
                notSet()
            }
            else -> notSet()
        }
    }

    private fun notSet(): AudioProcessor.AudioFormat {
        pendingFormat = AudioProcessor.AudioFormat.NOT_SET
        return AudioProcessor.AudioFormat.NOT_SET
    }

    override fun isActive(): Boolean = pendingFormat != AudioProcessor.AudioFormat.NOT_SET

    fun canBypass(): Boolean {
        if (channels != 2) return false
        val enabled = paramsProvider().enabled
        if (idle && !enabled) {
            if (handle != 0L) releaseNative()
            return true
        }
        return enabled && !StageNative.loaded
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        if (channels <= 0 || sampleRate <= 0) {
            val fmt = pendingFormat
            if (fmt == AudioProcessor.AudioFormat.NOT_SET || fmt.channelCount <= 0 || fmt.sampleRate <= 0) {
                val out = replaceOutputBuffer(bytes)
                out.put(inputBuffer)
                out.flip()
                return
            }
            sampleRate = fmt.sampleRate
            channels = fmt.channelCount
        }
        val params = paramsProvider()
        if (channels == 2 && idle && !params.enabled) {
            if (handle != 0L) releaseNative()
            val out = replaceOutputBuffer(bytes)
            out.put(inputBuffer)
            out.flip()
            return
        }
        if (handle == 0L) {
            if (!StageNative.loaded || !StageNative.isHrtfLoaded) {
                val out = replaceOutputBuffer(bytes)
                out.put(inputBuffer)
                out.flip()
                return
            }
            handle = StageNative.create(sampleRate, channels)
            pushed = null
            if (handle == 0L) {
                val out = replaceOutputBuffer(bytes)
                out.put(inputBuffer)
                out.flip()
                return
            }
        }
        if (params !== pushed) {
            StageNative.setParams(handle, params.values)
            pushed = params
        }
        val frames = bytes / (2 * channels)
        val source = if (inputBuffer.isDirect) inputBuffer else copyToDirect(inputBuffer)
        val out = replaceOutputBuffer(frames * 4)
        idle = StageNative.process(handle, source, source.position(), out, frames)
        out.position(0)
        out.limit(frames * 4)
        inputBuffer.position(inputBuffer.limit())
        if (!idle) {
            StageNative.levels(handle, stageLevels)
        } else if (!params.enabled && channels == 2) {
            releaseNative()
            stageLevels.fill(0f)
        }
    }

    private fun copyToDirect(input: ByteBuffer): ByteBuffer {
        val size = input.remaining()
        if (directCopy.capacity() < size) {
            directCopy = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        }
        directCopy.clear()
        directCopy.put(input.duplicate())
        directCopy.flip()
        return directCopy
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
        outputBuffer = EMPTY_BUFFER
        return out
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === EMPTY_BUFFER

    @Deprecated("Deprecated in Java")
    override fun flush() {
        outputBuffer = EMPTY_BUFFER
        inputEnded = false
        val format = pendingFormat
        if (format == AudioProcessor.AudioFormat.NOT_SET) return
        if (format.sampleRate != sampleRate || format.channelCount != channels) {
            releaseNative()
            sampleRate = format.sampleRate
            channels = format.channelCount
        }
        val params = paramsProvider()
        if ((params.enabled || channels > 2) && StageNative.loaded && StageNative.isHrtfLoaded) {
            if (handle == 0L) handle = StageNative.create(sampleRate, channels)
            else StageNative.clear(handle)
        } else if (handle != 0L) {
            releaseNative()
        }
        pushed = null
        idle = !params.enabled && channels == 2
        if (idle) stageLevels.fill(0f)
    }

    override fun reset() {
        outputBuffer = EMPTY_BUFFER
        inputEnded = false
        pendingFormat = AudioProcessor.AudioFormat.NOT_SET
        sampleRate = 0
        channels = 0
        releaseNative()
        pushed = null
        idle = true
        stageLevels.fill(0f)
    }

    private fun releaseNative() {
        if (handle != 0L) {
            StageNative.destroy(handle)
            handle = 0L
        }
    }

    private companion object {
        private val EMPTY_BUFFER: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}
