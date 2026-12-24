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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Lock-free audio ring buffer fed from [LevelProbeProcessor] while Audio Lab screens are visible.
 * Has zero allocation or copy cost when no visualizer screen is actively listening.
 */
object LabAudioTap {
    private const val CAPACITY = 2048
    private val ring = FloatArray(CAPACITY)
    private val listeners = AtomicInteger(0)

    @Volatile
    private var writePos = 0

    @Volatile
    private var sampleRate = 48_000

    @Volatile
    private var lastWriteNs = 0L

    val wanted: Boolean
        get() = listeners.get() > 0

    val isLive: Boolean
        get() = wanted && (System.nanoTime() - lastWriteNs) < 350_000_000L

    val currentSampleRate: Int
        get() = sampleRate

    fun listen() {
        listeners.incrementAndGet()
    }

    fun stopListening() {
        while (true) {
            val cur = listeners.get()
            if (cur <= 0) break
            if (listeners.compareAndSet(cur, cur - 1)) break
        }
    }

    fun write(source: ByteBuffer, encoding: Int, channels: Int, sr: Int) {
        if (listeners.get() <= 0 || channels <= 0) return
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) return
        if (sr > 0) sampleRate = sr

        val data = source.duplicate().order(ByteOrder.nativeOrder())
        val isFloat = encoding == C.ENCODING_PCM_FLOAT
        val frameBytes = (if (isFloat) 4 else 2) * channels
        val frames = data.remaining() / frameBytes
        if (frames <= 0) return

        // Downsample very large buffers smoothly so we keep the latest ~2048 samples without excessive work.
        val stride = if (frames > CAPACITY) frames / CAPACITY else 1
        var pos = writePos
        var f = 0
        while (f < frames) {
            var sum = 0f
            for (c in 0 until channels) {
                sum += if (isFloat) data.getFloat() else data.getShort() / 32768f
            }
            ring[pos] = sum / channels
            pos = (pos + 1) % CAPACITY
            f += stride
            if (stride > 1) {
                val skipBytes = (stride - 1) * frameBytes
                val nextPos = data.position() + skipBytes
                if (nextPos >= data.limit()) break
                data.position(nextPos)
            }
        }
        writePos = pos
        lastWriteNs = System.nanoTime()
    }

    fun snapshot(dest: FloatArray): Int {
        val count = minOf(dest.size, CAPACITY)
        val wp = writePos
        val start = (wp - count + CAPACITY) % CAPACITY
        for (i in 0 until count) {
            dest[i] = ring[(start + i) % CAPACITY]
        }
        return count
    }

    fun level(scratch: FloatArray): Float {
        if (!isLive) return 0f
        val count = snapshot(scratch)
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until count) {
            val s = scratch[i].toDouble()
            sumSq += s * s
        }
        return sqrt(sumSq / count).toFloat().coerceIn(0f, 1f)
    }
}

/**
 * Lightweight Goertzel multi-band spectrum analyzer for Audio Lab live graphs & cards.
 */
class LabSpectrumAnalyzer(private val bandFrequencies: DoubleArray) {
    val levels = FloatArray(bandFrequencies.size) { -90f }
    private val window = FloatArray(1024)
    private val hann = FloatArray(1024) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / 1023.0))).toFloat()
    }

    fun update(): Boolean {
        if (!LabAudioTap.isLive) {
            for (i in levels.indices) {
                levels[i] = (levels[i] - 3.5f).coerceAtLeast(-90f)
            }
            return false
        }
        val n = LabAudioTap.snapshot(window)
        if (n < 64) return false
        val sr = LabAudioTap.currentSampleRate.coerceIn(8_000, 192_000).toDouble()
        for (i in 0 until n) window[i] *= hann[i]

        for (b in bandFrequencies.indices) {
            val freq = bandFrequencies[b].coerceIn(20.0, sr * 0.45)
            val omega = 2.0 * PI * freq / sr
            val coeff = 2.0 * cos(omega)
            var q1 = 0.0
            var q2 = 0.0
            for (i in 0 until n) {
                val q0 = coeff * q1 - q2 + window[i]
                q2 = q1
                q1 = q0
            }
            val power = q1 * q1 + q2 * q2 - q1 * q2 * coeff
            val rms = sqrt(max(power, 1e-18)) / (n * 0.5)
            val db = (20.0 * log10(max(rms, 1e-5))).toFloat().coerceIn(-90f, 0f)
            levels[b] = if (db > levels[b]) {
                levels[b] + (db - levels[b]) * 0.55f
            } else {
                levels[b] + (db - levels[b]) * 0.20f
            }
        }
        return true
    }
}
