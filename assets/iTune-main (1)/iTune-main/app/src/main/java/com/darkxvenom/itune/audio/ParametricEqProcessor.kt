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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

@Serializable
enum class FilterType {
    PK,
    LSC,
    HSC,
    LPQ,
    HPQ,
}

@Immutable
@Serializable
data class ParametricEQBand(
    val frequency: Double,
    val gain: Double,
    val q: Double = 1.41,
    val filterType: FilterType = FilterType.PK,
    val enabled: Boolean = true,
)

@Immutable
@Serializable
data class ParametricEQ(
    val preamp: Double,
    val bands: List<ParametricEQBand>,
    val metadata: Map<String, String> = emptyMap(),
) {
    companion object {
        const val MAX_BANDS = 20
    }
}

@Immutable
@Serializable
data class CustomEqPreset(
    val id: String,
    val name: String,
    val nodes: List<ParametricEQBand>,
    val preamp: Double = 0.0,
)

@Immutable
data class StudioEqPresetSpec(
    val id: String,
    val name: String,
    val nodes: List<ParametricEQBand>,
)

object StudioEqPresets {
    const val FlatId = "flat"
    val StandardFrequencies = listOf(60.0, 230.0, 910.0, 3600.0, 14000.0)
    private val TenBandFrequencies = listOf(31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)

    fun flatNodes(): List<ParametricEQBand> =
        StandardFrequencies.map { f -> ParametricEQBand(frequency = f, gain = 0.0, q = 1.41, filterType = FilterType.PK) }

    fun fromFiveBandMb(levelsMb: List<Int>, freqsHz: List<Int> = StandardFrequencies.map { it.toInt() }): List<ParametricEQBand> =
        StandardFrequencies.indices.map { i ->
            val f = freqsHz.getOrNull(i)?.toDouble() ?: StandardFrequencies[i]
            val db = ((levelsMb.getOrElse(i) { 0 }) / 100.0).coerceIn(-15.0, 15.0)
            ParametricEQBand(frequency = f, gain = (db * 10).roundToInt() / 10.0, q = 1.41, filterType = FilterType.PK)
        }

    private fun fromTenBandGains(id: String, name: String, gains: List<Double>): StudioEqPresetSpec =
        StudioEqPresetSpec(
            id = id,
            name = name,
            nodes = TenBandFrequencies.mapIndexed { idx, f ->
                ParametricEQBand(frequency = f, gain = gains.getOrElse(idx) { 0.0 }, q = 1.41, filterType = FilterType.PK)
            },
        )

    val BuiltIn: List<StudioEqPresetSpec> = listOf(
        StudioEqPresetSpec(FlatId, "Flat", flatNodes()),
        fromTenBandGains("bass_boost", "Bass+", listOf(6.0, 5.5, 4.5, 2.5, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0)),
        fromTenBandGains("treble_boost", "Treble+", listOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.5, 1.5, 3.0, 4.5, 5.5)),
        fromTenBandGains("acoustic", "Acoustic", listOf(3.0, 2.0, 1.0, 0.5, 1.5, 2.0, 2.5, 3.0, 2.5, 1.5)),
        fromTenBandGains("vocal", "Vocal", listOf(-2.0, -1.5, 0.0, 1.5, 3.0, 4.5, 4.0, 2.5, 1.0, 0.0)),
        fromTenBandGains("rock", "Rock", listOf(4.5, 3.5, 2.0, -1.0, -1.5, 0.5, 2.5, 3.5, 4.0, 4.0)),
        fromTenBandGains("pop", "Pop", listOf(-1.0, 0.5, 2.5, 3.5, 2.5, 0.0, -1.0, -0.5, 1.5, 2.5)),
        fromTenBandGains("dance", "Dance", listOf(5.0, 4.5, 3.0, 0.5, 0.0, -1.0, 1.5, 3.0, 4.0, 3.5)),
        fromTenBandGains("electronic", "Electronic", listOf(4.5, 4.0, 2.0, 0.0, -1.5, 1.0, 2.5, 3.5, 4.5, 5.0)),
        fromTenBandGains("jazz", "Jazz", listOf(2.5, 2.0, 1.0, 1.5, -1.0, 0.5, 1.5, 2.5, 3.0, 2.5)),
        fromTenBandGains("classical", "Classical", listOf(3.0, 2.0, 1.0, 0.0, 0.0, 0.0, 1.0, 2.5, 3.5, 4.0)),
        fromTenBandGains("hiphop", "Hip-Hop", listOf(5.5, 4.5, 3.0, 1.0, -1.0, -0.5, 1.5, 2.5, 3.0, 2.0)),
        fromTenBandGains("deep", "Deep", listOf(5.0, 4.0, 2.5, 1.0, 0.5, 0.0, -1.0, -1.5, -2.0, -2.5)),
        fromTenBandGains("loudness", "Loudness", listOf(4.5, 3.5, 1.0, -0.5, -1.5, -1.0, 0.5, 2.0, 3.5, 4.0)),
        fromTenBandGains("lounge", "Lounge", listOf(-1.5, 0.0, 1.5, 2.5, 1.0, 0.0, 1.5, 2.0, 1.0, 0.0)),
        fromTenBandGains("piano", "Piano", listOf(2.0, 1.5, 0.0, 1.5, 2.5, 1.5, 2.5, 3.0, 2.0, 1.5)),
        fromTenBandGains("rnb", "R&B", listOf(4.5, 3.5, 2.0, -1.0, 0.5, 1.5, 2.0, 2.5, 2.0, 1.5)),
        fromTenBandGains("night", "Night", listOf(-2.5, -1.5, 0.0, 1.5, 2.0, 2.0, 1.5, 1.0, 0.5, 0.0)),
        fromTenBandGains("bass_cut", "Bass Cut", listOf(-6.0, -4.5, -2.5, -1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)),
        fromTenBandGains("treble_cut", "Treble Cut", listOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, -1.5, -3.0, -4.5, -6.0)),
        fromTenBandGains("small_speakers", "Small Speakers", listOf(5.5, 4.5, 3.0, 1.5, 0.0, -1.0, -0.5, 0.5, 1.5, 2.0)),
        fromTenBandGains("spoken", "Spoken", listOf(-3.5, -2.5, -1.0, 1.0, 3.0, 4.0, 3.5, 2.0, 0.0, -1.5)),
    )
}

object ParametricEQParser {
    fun parseText(content: String): ParametricEQ {
        val lines = content.lines()
        var preamp = 0.0
        val bands = mutableListOf<ParametricEQBand>()
        val metadata = mutableMapOf<String, String>()

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            when {
                trimmed.startsWith("Preamp:", ignoreCase = true) -> {
                    val m = Regex("""Preamp:\s*([-+]?\d+\.?\d*)\s*dB""", RegexOption.IGNORE_CASE).find(trimmed)
                    preamp = m?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
                }
                trimmed.startsWith("Filter", ignoreCase = true) -> {
                    if (!trimmed.contains("ON", ignoreCase = true)) continue
                    val type = when {
                        trimmed.contains("LSC", ignoreCase = true) -> FilterType.LSC
                        trimmed.contains("HSC", ignoreCase = true) -> FilterType.HSC
                        trimmed.contains("PK", ignoreCase = true) -> FilterType.PK
                        trimmed.contains("LPQ", ignoreCase = true) -> FilterType.LPQ
                        trimmed.contains("HPQ", ignoreCase = true) -> FilterType.HPQ
                        else -> null
                    } ?: continue
                    val freq = Regex("""Fc\s+([-+]?\d+\.?\d*)\s*Hz""", RegexOption.IGNORE_CASE).find(trimmed)
                        ?.groupValues?.get(1)?.toDoubleOrNull() ?: continue
                    val gain = Regex("""Gain\s+([-+]?\d+\.?\d*)\s*dB""", RegexOption.IGNORE_CASE).find(trimmed)
                        ?.groupValues?.get(1)?.toDoubleOrNull() ?: continue
                    val q = Regex("""Q\s+([-+]?\d+\.?\d*)""", RegexOption.IGNORE_CASE).find(trimmed)
                        ?.groupValues?.get(1)?.toDoubleOrNull() ?: continue
                    bands.add(ParametricEQBand(frequency = freq, gain = gain, q = q, filterType = type))
                }
                else -> {
                    val parts = trimmed.split(":", limit = 2)
                    if (parts.size == 2) metadata[parts[0].trim()] = parts[1].trim()
                }
            }
        }
        return ParametricEQ(preamp = preamp, bands = bands, metadata = metadata)
    }
}

object Biquad {
    const val Stride = 5
    const val MaxGainDb = 12.0

    fun coefficients(band: ParametricEQBand, sampleRate: Int, out: DoubleArray, offset: Int = 0) =
        coefficients(band.filterType, band.frequency, band.gain, band.q, sampleRate, out, offset)

    fun coefficients(
        type: FilterType,
        frequency: Double,
        gainDb: Double,
        quality: Double,
        sampleRate: Int,
        out: DoubleArray,
        offset: Int = 0,
    ) {
        val nyquistSafe = frequency.coerceIn(10.0, sampleRate * 0.49)
        val omega = 2.0 * PI * nyquistSafe / sampleRate
        val sinW = sin(omega)
        val cosW = cos(omega)
        val q = quality.coerceIn(0.05, 30.0)
        val alpha = sinW / (2.0 * q)
        val a = 10.0.pow(gainDb / 40.0)

        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double
        when (type) {
            FilterType.PK -> {
                b0 = 1.0 + alpha * a
                b1 = -2.0 * cosW
                b2 = 1.0 - alpha * a
                a0 = 1.0 + alpha / a
                a1 = -2.0 * cosW
                a2 = 1.0 - alpha / a
            }
            FilterType.LSC -> {
                val twoSqrtAAlpha = 2.0 * kotlin.math.sqrt(a) * alpha
                b0 = a * ((a + 1) - (a - 1) * cosW + twoSqrtAAlpha)
                b1 = 2.0 * a * ((a - 1) - (a + 1) * cosW)
                b2 = a * ((a + 1) - (a - 1) * cosW - twoSqrtAAlpha)
                a0 = (a + 1) + (a - 1) * cosW + twoSqrtAAlpha
                a1 = -2.0 * ((a - 1) + (a + 1) * cosW)
                a2 = (a + 1) + (a - 1) * cosW - twoSqrtAAlpha
            }
            FilterType.HSC -> {
                val twoSqrtAAlpha = 2.0 * kotlin.math.sqrt(a) * alpha
                b0 = a * ((a + 1) + (a - 1) * cosW + twoSqrtAAlpha)
                b1 = -2.0 * a * ((a - 1) + (a + 1) * cosW)
                b2 = a * ((a + 1) + (a - 1) * cosW - twoSqrtAAlpha)
                a0 = (a + 1) - (a - 1) * cosW + twoSqrtAAlpha
                a1 = 2.0 * ((a - 1) - (a + 1) * cosW)
                a2 = (a + 1) - (a - 1) * cosW - twoSqrtAAlpha
            }
            FilterType.LPQ -> {
                b0 = (1.0 - cosW) / 2.0
                b1 = 1.0 - cosW
                b2 = (1.0 - cosW) / 2.0
                a0 = 1.0 + alpha
                a1 = -2.0 * cosW
                a2 = 1.0 - alpha
            }
            FilterType.HPQ -> {
                b0 = (1.0 + cosW) / 2.0
                b1 = -(1.0 + cosW)
                b2 = (1.0 + cosW) / 2.0
                a0 = 1.0 + alpha
                a1 = -2.0 * cosW
                a2 = 1.0 - alpha
            }
        }
        out[offset] = b0 / a0
        out[offset + 1] = b1 / a0
        out[offset + 2] = b2 / a0
        out[offset + 3] = a1 / a0
        out[offset + 4] = a2 / a0
    }

    fun magnitudeDb(c: DoubleArray, offset: Int, frequency: Double, sampleRate: Int): Double {
        val w = 2.0 * PI * frequency / sampleRate
        return magnitudeDb(c, offset, cos(w), cos(2.0 * w))
    }

    fun magnitudeDb(c: DoubleArray, offset: Int, cos1: Double, cos2: Double): Double {
        val b0 = c[offset]
        val b1 = c[offset + 1]
        val b2 = c[offset + 2]
        val a1 = c[offset + 3]
        val a2 = c[offset + 4]
        val num = b0 * b0 + b1 * b1 + b2 * b2 + 2.0 * (b0 * b1 + b1 * b2) * cos1 + 2.0 * b0 * b2 * cos2
        val den = 1.0 + a1 * a1 + a2 * a2 + 2.0 * (a1 + a1 * a2) * cos1 + 2.0 * a2 * cos2
        return 10.0 * log10(max(num, 1e-20) / max(den, 1e-20))
    }

    fun isAudible(band: ParametricEQBand): Boolean = band.enabled && when (band.filterType) {
        FilterType.LPQ, FilterType.HPQ -> true
        else -> abs(band.gain) >= 0.05
    }
}

class ResponseCurve(val frequencies: DoubleArray, private val sampleRate: Int = 48_000) {
    private val cos1 = DoubleArray(frequencies.size) { cos(2.0 * PI * frequencies[it] / sampleRate) }
    private val cos2 = DoubleArray(frequencies.size) { cos(4.0 * PI * frequencies[it] / sampleRate) }
    private val scratch = DoubleArray(Biquad.Stride)

    fun accumulate(band: ParametricEQBand, into: DoubleArray) {
        if (!Biquad.isAudible(band)) return
        Biquad.coefficients(band, sampleRate, scratch)
        for (i in frequencies.indices) into[i] += Biquad.magnitudeDb(scratch, 0, cos1[i], cos2[i])
    }

    fun response(bands: List<ParametricEQBand>, into: DoubleArray = DoubleArray(frequencies.size)): DoubleArray {
        into.fill(0.0)
        bands.forEach { accumulate(it, into) }
        return into
    }

    companion object {
        fun logSpaced(count: Int, from: Double = 20.0, to: Double = 20_000.0): DoubleArray {
            val lo = log10(from)
            val hi = log10(to)
            return DoubleArray(count) { 10.0.pow(lo + (hi - lo) * it / (count - 1)) }
        }
    }
}

/**
 * Lookahead brickwall peak limiter preventing clipping during positive EQ boosts.
 */
class PeakLimiter {
    var latencyFrames = 0
        private set

    private var channels = 0
    private var window = 0
    private var holdFrames = 0
    private var releaseStep = 0.0

    private var delay = DoubleArray(0)
    private var delayPos = 0
    private var pcmDelay = ByteArray(0)
    private var inPcm = false

    private var minGain = DoubleArray(0)
    private var minFrame = LongArray(0)
    private var minHead = 0
    private var minSize = 0

    private var held = DoubleArray(0)
    private var heldPos = 0
    private var heldSum = 0.0
    private var heldOnes = 0

    private var envelope = 1.0
    private var holdLeft = 0
    private var frame = 0L

    fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels
        latencyFrames = (sampleRate * LookaheadSeconds).toInt().coerceAtLeast(1)
        window = latencyFrames + 1
        holdFrames = (sampleRate * HoldSeconds).toInt()
        releaseStep = 1.0 - exp(-1.0 / (ReleaseSeconds * sampleRate))
        delay = DoubleArray(latencyFrames * channels)
        pcmDelay = ByteArray(latencyFrames * channels * 2)
        minGain = DoubleArray(window)
        minFrame = LongArray(window)
        held = DoubleArray(window)
        reset()
    }

    fun reset() {
        delay.fill(0.0)
        delayPos = 0
        inPcm = false
        minHead = 0
        minSize = 0
        held.fill(1.0)
        heldPos = 0
        heldSum = window.toDouble()
        heldOnes = window
        envelope = 1.0
        holdLeft = 0
        frame = 0
    }

    val isResting: Boolean get() = envelope == 1.0 && heldOnes == window

    fun process(buffer: DoubleArray, frames: Int) {
        if (channels == 0) return
        if (inPcm) pcmToDoubles()
        if (envelope == 1.0 && heldOnes == window && peak(buffer, frames) <= Ceiling) {
            delayOnly(buffer, frames)
            return
        }
        var i = 0
        for (f in 0 until frames) {
            var peak = 0.0
            for (c in 0 until channels) peak = max(peak, abs(buffer[i + c]))
            val needed = if (peak > Ceiling) Ceiling / peak else 1.0
            if (needed < 1.0) holdLeft = holdFrames else if (holdLeft > 0) holdLeft--
            val recovered = envelope + (1.0 - envelope) * releaseStep
            val resting = when {
                holdLeft > 0 -> envelope
                recovered > 1.0 - Settled -> 1.0
                else -> recovered
            }
            envelope = minOf(needed, resting)
            val gain = smooth(lowestInWindow(envelope))
            for (c in 0 until channels) {
                val d = delayPos + c
                val late = delay[d]
                delay[d] = buffer[i + c]
                buffer[i + c] = late * gain
            }
            delayPos += channels
            if (delayPos == delay.size) delayPos = 0
            i += channels
            frame++
        }
    }

    private fun peak(buffer: DoubleArray, frames: Int): Double {
        var peak = 0.0
        for (i in 0 until frames * channels) peak = max(peak, abs(buffer[i]))
        return peak
    }

    private fun delayOnly(buffer: DoubleArray, frames: Int) {
        var i = 0
        for (f in 0 until frames) {
            for (c in 0 until channels) {
                val d = delayPos + c
                val late = delay[d]
                delay[d] = buffer[i]
                buffer[i] = late
                i++
            }
            delayPos += channels
            if (delayPos == delay.size) delayPos = 0
        }
        frame += frames
        minSize = 0
    }

    fun delayPcm(input: ByteBuffer, out: ByteBuffer) {
        if (!inPcm) doublesToPcm()
        val frameBytes = (2 * channels).coerceAtLeast(2)
        val bytes = (input.remaining() / frameBytes) * frameBytes
        if (bytes <= 0) {
            input.position(input.limit())
            return
        }
        val held = pcmDelay.size
        if (bytes >= held) {
            out.put(pcmDelay)
            val end = input.limit()
            input.limit(input.position() + bytes - held)
            out.put(input)
            input.limit(end)
            input.get(pcmDelay)
        } else {
            out.put(pcmDelay, 0, bytes)
            System.arraycopy(pcmDelay, bytes, pcmDelay, 0, held - bytes)
            input.get(pcmDelay, held - bytes, bytes)
        }
        frame += bytes / (2 * channels)
        minSize = 0
    }

    private fun doublesToPcm() {
        val pcm = ByteBuffer.wrap(pcmDelay).order(ByteOrder.nativeOrder())
        for (k in delay.indices) {
            var d = delayPos + k
            if (d >= delay.size) d -= delay.size
            pcm.putShort(toLimiterPcm(delay[d]))
        }
        inPcm = true
    }

    private fun pcmToDoubles() {
        val pcm = ByteBuffer.wrap(pcmDelay).order(ByteOrder.nativeOrder())
        for (k in delay.indices) delay[k] = pcm.getShort() / 32768.0
        delayPos = 0
        inPcm = false
    }

    private fun lowestInWindow(value: Double): Double {
        while (minSize > 0 && minFrame[minHead] <= frame - window) {
            minHead = if (minHead + 1 == window) 0 else minHead + 1
            minSize--
        }
        while (minSize > 0) {
            var back = minHead + minSize - 1
            if (back >= window) back -= window
            if (minGain[back] < value) break
            minSize--
        }
        var slot = minHead + minSize
        if (slot >= window) slot -= window
        minGain[slot] = value
        minFrame[slot] = frame
        minSize++
        return minGain[minHead]
    }

    private fun smooth(gain: Double): Double {
        val oldest = held[heldPos]
        if (oldest == 1.0) heldOnes--
        if (gain == 1.0) heldOnes++
        heldSum += gain - oldest
        held[heldPos] = gain
        heldPos = if (heldPos + 1 == window) 0 else heldPos + 1
        if (heldOnes == window) {
            heldSum = window.toDouble()
            return 1.0
        }
        return heldSum / window
    }

    companion object {
        private const val LookaheadSeconds = 0.005
        private const val HoldSeconds = 0.025
        private const val ReleaseSeconds = 0.15
        private const val Ceiling = 1.0
        private const val Settled = 1e-6
        private const val BoostRoomDb = 4.0

        fun boostRoomDb(frequency: Double): Double =
            BoostRoomDb + 3.0 * max(0.0, log2(frequency / 1000.0))

        private fun toLimiterPcm(sample: Double): Short =
            Math.round(sample * 32768.0).coerceIn(-32768L, 32767L).toShort()
    }
}

/**
 * 64-bit floating point parametric biquad equalizer processor with smooth crossfading
 * between curve changes and lookahead peak limiter.
 */
@UnstableApi
@Suppress("DEPRECATION")
class ParametricEqAudioProcessor : AudioProcessor {

    @Volatile
    var bypass: Boolean = false

    private var pendingFormat = AudioProcessor.AudioFormat.NOT_SET
    private var sampleRate = 0
    private var channels = 0

    @Volatile
    private var design: ParametricEQ? = null
    @Volatile
    private var designVersion = 0
    private var builtVersion = -1

    private var bank: FilterBank? = null
    private var fadingFrom: FilterBank? = null
    private var fading = false
    private var fadePos = 0
    private var fadeLength = 0
    private var snapNextDesign = true

    private var work = DoubleArray(0)
    private var fadeWork = DoubleArray(0)
    private var pcm = ShortArray(0)
    private val limiter = PeakLimiter()

    private var buffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var outputBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false
    private var tailPending = false

    fun applyProfile(parametricEQ: ParametricEQ) {
        design = parametricEQ
        designVersion++
    }

    fun disable() {
        design = null
        designVersion++
    }

    fun isEnabled(): Boolean = design != null

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..8) {
            pendingFormat = AudioProcessor.AudioFormat.NOT_SET
            return AudioProcessor.AudioFormat.NOT_SET
        }
        pendingFormat = inputAudioFormat
        return inputAudioFormat
    }

    override fun isActive(): Boolean = pendingFormat != AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) {
            if (tailPending) drainTail()
            return
        }
        if (channels == 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        syncDesign()
        if ((bypass || bank == null) && !fading && limiter.isResting) {
            val out = replaceOutputBuffer(bytes)
            out.put(inputBuffer)
            out.flip()
            return
        }
        val frames = bytes / (2 * channels)
        val count = frames * channels
        ensureWork(count)
        val scale = 1.0 / 32768.0
        inputBuffer.order(ByteOrder.nativeOrder())
        inputBuffer.asShortBuffer().get(pcm, 0, count)
        inputBuffer.position(inputBuffer.position() + count * 2)
        for (i in 0 until count) work[i] = pcm[i] * scale
        render(frames, replaceOutputBuffer(bytes))
    }

    private fun render(frames: Int, out: ByteBuffer) {
        syncDesign()
        val count = frames * channels
        if (!bypass) {
            if (fading) {
                System.arraycopy(work, 0, fadeWork, 0, count)
                fadingFrom?.process(fadeWork, frames)
            }
            bank?.process(work, frames)
            if (fading) mixFade(frames)
        }
        limiter.process(work, frames)

        for (i in 0 until count) pcm[i] = Math.round(work[i] * 32768.0).coerceIn(-32768L, 32767L).toShort()
        out.asShortBuffer().put(pcm, 0, count)
        out.position(out.position() + count * 2)
        out.flip()
    }

    private fun drainTail() {
        tailPending = false
        val frames = limiter.latencyFrames
        val count = frames * channels
        ensureWork(count)
        work.fill(0.0, 0, count)
        render(frames, replaceOutputBuffer(count * 2))
    }

    private fun ensureWork(count: Int) {
        if (work.size >= count) return
        work = DoubleArray(count)
        fadeWork = DoubleArray(count)
        pcm = ShortArray(count)
    }

    private fun mixFade(frames: Int) {
        var i = 0
        val length = fadeLength.toDouble()
        for (f in 0 until frames) {
            val g = if (fadePos >= fadeLength) 1.0 else fadePos / length
            for (c in 0 until channels) {
                work[i] = fadeWork[i] + (work[i] - fadeWork[i]) * g
                i++
            }
            if (fadePos < fadeLength) fadePos++
        }
        if (fadePos >= fadeLength) {
            fading = false
            fadingFrom = null
        }
    }

    private fun syncDesign() {
        val version = designVersion
        if (version == builtVersion) return
        builtVersion = version
        val next = design?.let { FilterBank.build(it, sampleRate, channels) }
        next?.adoptState(bank)
        if (snapNextDesign) {
            snapNextDesign = false
            bank = next
            fading = false
            fadingFrom = null
            return
        }
        if (bank == null && next == null) return
        fadingFrom = bank
        fading = true
        fadePos = 0
        fadeLength = (sampleRate * FadeSeconds).toInt().coerceAtLeast(1)
        bank = next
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
        if (inputEnded) return
        inputEnded = true
        tailPending = channels > 0
    }

    override fun getOutput(): ByteBuffer {
        val b = outputBuffer
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        return b
    }

    override fun isEnded(): Boolean = inputEnded && !tailPending && outputBuffer === AudioProcessor.EMPTY_BUFFER

    @Deprecated("Deprecated in Java")
    override fun flush() {
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
        tailPending = false
        val format = pendingFormat
        if (format != AudioProcessor.AudioFormat.NOT_SET &&
            (format.sampleRate != sampleRate || format.channelCount != channels)
        ) {
            sampleRate = format.sampleRate
            channels = format.channelCount
            bank = null
            builtVersion = -1
            limiter.configure(sampleRate, channels)
        }
        bank?.reset()
        limiter.reset()
        fading = false
        fadingFrom = null
        if (bank == null) snapNextDesign = true
    }

    override fun reset() {
        flush()
        pendingFormat = AudioProcessor.AudioFormat.NOT_SET
        sampleRate = 0
        channels = 0
        bank = null
        builtVersion = -1
        snapNextDesign = true
    }

    private class FilterBank(
        private val count: Int,
        private val channels: Int,
        private val coefficients: DoubleArray,
        private val gain: Double,
    ) {
        private val state = DoubleArray(count * channels * 4)

        fun process(buffer: DoubleArray, frames: Int) {
            for (k in 0 until count) {
                val o = k * Biquad.Stride
                val b0 = coefficients[o]
                val b1 = coefficients[o + 1]
                val b2 = coefficients[o + 2]
                val a1 = coefficients[o + 3]
                val a2 = coefficients[o + 4]
                for (c in 0 until channels) {
                    val s = (k * channels + c) * 4
                    var x1 = state[s]
                    var x2 = state[s + 1]
                    var y1 = state[s + 2]
                    var y2 = state[s + 3]
                    var i = c
                    for (f in 0 until frames) {
                        val x = buffer[i]
                        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
                        x2 = x1
                        x1 = x
                        y2 = y1
                        y1 = y
                        buffer[i] = y
                        i += channels
                    }
                    state[s] = x1
                    state[s + 1] = x2
                    state[s + 2] = y1
                    state[s + 3] = y2
                }
            }
            if (gain != 1.0) {
                for (i in 0 until frames * channels) buffer[i] *= gain
            }
        }

        fun adoptState(previous: FilterBank?) {
            if (previous == null || previous.channels != channels) return
            val shared = minOf(count, previous.count) * channels * 4
            System.arraycopy(previous.state, 0, state, 0, shared)
        }

        fun reset() = state.fill(0.0)

        companion object {
            fun build(eq: ParametricEQ, sampleRate: Int, channels: Int): FilterBank? {
                if (sampleRate <= 0 || channels <= 0) return null
                val bands = eq.bands.filter { Biquad.isAudible(it) && it.frequency < sampleRate / 2.0 }
                val gain = 10.0.pow(eq.preamp / 20.0)
                if (bands.isEmpty() && gain == 1.0) return null
                val coefficients = DoubleArray(bands.size * Biquad.Stride)
                bands.forEachIndexed { index, band ->
                    Biquad.coefficients(band, sampleRate, coefficients, index * Biquad.Stride)
                }
                return FilterBank(bands.size, channels, coefficients, gain)
            }
        }
    }

    companion object {
        private const val FadeSeconds = 0.03
    }
}
