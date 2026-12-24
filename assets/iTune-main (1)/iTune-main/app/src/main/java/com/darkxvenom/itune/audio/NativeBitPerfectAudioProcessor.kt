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
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessorChain
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder

@Immutable
data class BitPerfectDiagnostics(
    val nativeLoaded: Boolean = false,
    val engineName: String = "iTune C++ Bit-Perfect DSP",
    val targetBitDepth: Int = 16,
    val inputBitDepth: Int = 16,
    val sampleRateHz: Int = 48000,
    val channels: Int = 2,
    val processingMode: String = "16-bit Bit-Exact Pass-Through",
    val peakLevel: Float = 0f,
    val framesProcessed: Long = 0L,
)

object NativeBitPerfectBridge {
    private const val TAG = "NativeBitPerfect"

    const val ENC_PCM_16BIT = 2
    const val ENC_PCM_FLOAT = 4
    const val ENC_PCM_24BIT = 21
    const val ENC_PCM_32BIT = 22

    val isNativeLoaded: Boolean = try {
        System.loadLibrary("itune_audio")
        true
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to load libitune_audio.so", t)
        false
    }

    private val _diagnostics = MutableStateFlow(
        BitPerfectDiagnostics(
            nativeLoaded = isNativeLoaded,
            engineName = if (isNativeLoaded) {
                runCatching { nativeGetEngineInfo() }.getOrDefault("iTune C++ Bit-Perfect DSP")
            } else {
                "Kotlin Fallback DSP"
            },
        ),
    )
    val diagnostics: StateFlow<BitPerfectDiagnostics> = _diagnostics.asStateFlow()

    internal fun updateDiagnostics(update: BitPerfectDiagnostics) {
        _diagnostics.value = update
    }

    fun normalizeEncoding(media3Encoding: Int): Int = when (media3Encoding) {
        C.ENCODING_PCM_16BIT -> ENC_PCM_16BIT
        C.ENCODING_PCM_FLOAT -> ENC_PCM_FLOAT
        C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> ENC_PCM_24BIT
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN -> ENC_PCM_32BIT
        else -> media3Encoding
    }

    fun bitDepthOf(normalizedEncoding: Int): Int = when (normalizedEncoding) {
        ENC_PCM_FLOAT, ENC_PCM_32BIT -> 32
        ENC_PCM_24BIT -> 24
        else -> 16
    }

    external fun nativeGetEngineInfo(): String

    external fun nativeProcessToPcm16(
        inBuffer: ByteBuffer,
        inOffset: Int,
        inBytes: Int,
        outBuffer: ByteBuffer,
        sourceEncoding: Int,
        applyDither: Boolean,
    ): Int

    external fun nativeProcessToPcm32Float(
        inBuffer: ByteBuffer,
        inOffset: Int,
        inBytes: Int,
        outBuffer: ByteBuffer,
        sourceEncoding: Int,
    ): Int

    external fun nativeMeasurePeak(
        outBuffer: ByteBuffer,
        outBytes: Int,
        encoding: Int,
    ): Float
}

/**
 * Media3 AudioProcessor backed by C++ (`libitune_audio.so`) for real 16-bit and 32-bit
 * bit-perfect PCM handling:
 * - 16-bit mode: bit-exact pass-through for 16-bit sources, or TPDF dithered quantization from 24/32-bit.
 * - 32-bit mode: bit-exact pass-through for 32-bit float sources, or lossless native promotion from 16/24/32-bit.
 */
@UnstableApi
class NativeBitPerfectAudioProcessor(
    private val onFormatConfigured: ((sampleRate: Int, channels: Int, targetBitDepth: Int, outputEncoding: Int) -> Unit)? = null,
) : BaseAudioProcessor() {

    @Volatile
    var targetBitDepth: Int = 16
        set(value) {
            field = if (value == 32) 32 else 16
        }

    @Volatile
    var applyDitherFor16Bit: Boolean = true

    private var srcNormalizedEnc = NativeBitPerfectBridge.ENC_PCM_16BIT
    private var dstNormalizedEnc = NativeBitPerfectBridge.ENC_PCM_16BIT
    private var directScratchIn: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    private var processedFrames: Long = 0L
    private var diagTick: Int = 0

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT &&
            enc != C.ENCODING_PCM_FLOAT &&
            enc != C.ENCODING_PCM_24BIT &&
            enc != C.ENCODING_PCM_32BIT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }

        srcNormalizedEnc = NativeBitPerfectBridge.normalizeEncoding(enc)
        val want32 = targetBitDepth == 32
        val outEnc = if (want32) C.ENCODING_PCM_FLOAT else C.ENCODING_PCM_16BIT
        dstNormalizedEnc = if (want32) NativeBitPerfectBridge.ENC_PCM_FLOAT else NativeBitPerfectBridge.ENC_PCM_16BIT

        val inBits = NativeBitPerfectBridge.bitDepthOf(srcNormalizedEnc)
        val modeLabel = when {
            want32 && srcNormalizedEnc == NativeBitPerfectBridge.ENC_PCM_FLOAT -> "32-bit Float Bit-Exact (C++)"
            want32 -> "32-bit Float Lossless Promotion (C++)"
            srcNormalizedEnc == NativeBitPerfectBridge.ENC_PCM_16BIT -> "16-bit Integer Bit-Exact (C++)"
            applyDitherFor16Bit -> "16-bit TPDF Dithered (C++)"
            else -> "16-bit Truncated (C++)"
        }

        val engineName = if (NativeBitPerfectBridge.isNativeLoaded) {
            runCatching { NativeBitPerfectBridge.nativeGetEngineInfo() }
                .getOrDefault("iTune C++ Bit-Perfect DSP")
        } else {
            "Kotlin Fallback DSP"
        }

        NativeBitPerfectBridge.updateDiagnostics(
            BitPerfectDiagnostics(
                nativeLoaded = NativeBitPerfectBridge.isNativeLoaded,
                engineName = engineName,
                targetBitDepth = if (want32) 32 else 16,
                inputBitDepth = inBits,
                sampleRateHz = inputAudioFormat.sampleRate,
                channels = inputAudioFormat.channelCount,
                processingMode = modeLabel,
                peakLevel = 0f,
                framesProcessed = processedFrames,
            ),
        )

        runCatching {
            onFormatConfigured?.invoke(
                inputAudioFormat.sampleRate,
                inputAudioFormat.channelCount,
                if (want32) 32 else 16,
                outEnc,
            )
        }

        return AudioProcessor.AudioFormat(
            inputAudioFormat.sampleRate,
            inputAudioFormat.channelCount,
            outEnc,
        )
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val inBytesPerSample = bytesPerSample(srcNormalizedEnc)
        val outBytesPerSample = bytesPerSample(dstNormalizedEnc)
        val sampleCount = remaining / inBytesPerSample
        if (sampleCount <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        val bytesToProcess = sampleCount * inBytesPerSample
        val outBytesNeeded = sampleCount * outBytesPerSample
        val outBuf = replaceOutputBuffer(outBytesNeeded)

        val written: Int
        if (NativeBitPerfectBridge.isNativeLoaded) {
            val directIn: ByteBuffer
            val inOffset: Int
            if (inputBuffer.isDirect) {
                directIn = inputBuffer
                inOffset = inputBuffer.position()
            } else {
                if (directScratchIn.capacity() < bytesToProcess) {
                    directScratchIn = ByteBuffer.allocateDirect(bytesToProcess).order(ByteOrder.nativeOrder())
                }
                directScratchIn.clear()
                val dup = inputBuffer.slice()
                dup.limit(bytesToProcess)
                directScratchIn.put(dup)
                directScratchIn.flip()
                directIn = directScratchIn
                inOffset = 0
            }

            written = if (dstNormalizedEnc == NativeBitPerfectBridge.ENC_PCM_FLOAT) {
                NativeBitPerfectBridge.nativeProcessToPcm32Float(
                    inBuffer = directIn,
                    inOffset = inOffset,
                    inBytes = bytesToProcess,
                    outBuffer = outBuf,
                    sourceEncoding = srcNormalizedEnc,
                )
            } else {
                NativeBitPerfectBridge.nativeProcessToPcm16(
                    inBuffer = directIn,
                    inOffset = inOffset,
                    inBytes = bytesToProcess,
                    outBuffer = outBuf,
                    sourceEncoding = srcNormalizedEnc,
                    applyDither = applyDitherFor16Bit,
                )
            }
            inputBuffer.position(inputBuffer.position() + bytesToProcess)
        } else {
            written = kotlinFallbackProcess(inputBuffer, outBuf, bytesToProcess)
        }

        outBuf.position(0)
        outBuf.limit(written.coerceIn(0, outBuf.capacity()))

        val ch = outputAudioFormat.channelCount.coerceAtLeast(1)
        processedFrames += (sampleCount / ch).toLong()
        diagTick++
        if (diagTick >= 12) {
            diagTick = 0
            val peak = if (NativeBitPerfectBridge.isNativeLoaded && written > 0) {
                NativeBitPerfectBridge.nativeMeasurePeak(outBuf, written, dstNormalizedEnc)
            } else 0f
            val cur = NativeBitPerfectBridge.diagnostics.value
            NativeBitPerfectBridge.updateDiagnostics(
                cur.copy(peakLevel = peak, framesProcessed = processedFrames),
            )
        }
    }

    private fun kotlinFallbackProcess(inBuf: ByteBuffer, outBuf: ByteBuffer, remaining: Int): Int {
        if (srcNormalizedEnc == dstNormalizedEnc) {
            val dup = inBuf.slice()
            outBuf.put(dup)
            inBuf.position(inBuf.limit())
            return remaining
        }
        if (srcNormalizedEnc == NativeBitPerfectBridge.ENC_PCM_16BIT &&
            dstNormalizedEnc == NativeBitPerfectBridge.ENC_PCM_FLOAT
        ) {
            val n = remaining / 2
            while (inBuf.remaining() >= 2) {
                outBuf.putFloat(inBuf.short / 32768.0f)
            }
            return n * 4
        }
        if (srcNormalizedEnc == NativeBitPerfectBridge.ENC_PCM_FLOAT &&
            dstNormalizedEnc == NativeBitPerfectBridge.ENC_PCM_16BIT
        ) {
            val n = remaining / 4
            while (inBuf.remaining() >= 4) {
                val sample = (inBuf.float.coerceIn(-1f, 1f) * 32767.0f).toInt().coerceIn(-32768, 32767)
                outBuf.putShort(sample.toShort())
            }
            return n * 2
        }
        val dup = inBuf.slice()
        dup.limit(remaining)
        outBuf.put(dup)
        inBuf.position(inBuf.position() + remaining)
        return remaining
    }

    private fun bytesPerSample(normEnc: Int): Int = when (normEnc) {
        NativeBitPerfectBridge.ENC_PCM_FLOAT, NativeBitPerfectBridge.ENC_PCM_32BIT -> 4
        NativeBitPerfectBridge.ENC_PCM_24BIT -> 3
        else -> 2
    }

    override fun onReset() {
        processedFrames = 0L
        diagTick = 0
    }
}

/**
 * Wraps Media3's [SonicAudioProcessor] so speed/pitch stretching works for 16-bit PCM while
 * cleanly bypassing (`AudioFormat.NOT_SET`) on 24-bit/32-bit/float streams instead of throwing
 * `UnhandledAudioFormatException`.
 */
@UnstableApi
class SafeSonicAudioProcessor : AudioProcessor {
    private val sonic = SonicAudioProcessor()

    @Volatile
    private var configuredFor16Bit = false

    fun setSpeed(speed: Float) = sonic.setSpeed(speed)
    fun setPitch(pitch: Float) = sonic.setPitch(pitch)
    fun getMediaDuration(playoutDuration: Long): Long =
        if (configuredFor16Bit && sonic.isActive()) sonic.getMediaDuration(playoutDuration) else playoutDuration

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            configuredFor16Bit = false
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return runCatching {
            sonic.configure(inputAudioFormat).also { configuredFor16Bit = true }
        }.getOrElse {
            configuredFor16Bit = false
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun isActive(): Boolean = configuredFor16Bit && sonic.isActive()

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (configuredFor16Bit) sonic.queueInput(inputBuffer)
    }

    override fun queueEndOfStream() {
        if (configuredFor16Bit) sonic.queueEndOfStream()
    }

    override fun getOutput(): ByteBuffer =
        if (configuredFor16Bit) sonic.getOutput() else AudioProcessor.EMPTY_BUFFER

    override fun isEnded(): Boolean = !configuredFor16Bit || sonic.isEnded()

    override fun flush() {
        if (configuredFor16Bit) sonic.flush()
    }

    override fun reset() {
        configuredFor16Bit = false
        sonic.reset()
    }
}

/**
 * Custom [AudioProcessorChain] placing [NativeBitPerfectAudioProcessor] AFTER DSP effects and
 * [SafeSonicAudioProcessor]. This prevents Media3's default `SilenceSkippingAudioProcessor` /
 * `SonicAudioProcessor` tail from throwing `UnhandledAudioFormatException` on `ENCODING_PCM_FLOAT`.
 */
@UnstableApi
class BitPerfectAudioProcessorChain(
    upstreamProcessors: Array<AudioProcessor>,
    private val bitPerfectProcessor: NativeBitPerfectAudioProcessor,
    private val postProcessors: Array<AudioProcessor> = emptyArray(),
) : AudioProcessorChain {

    private val sonic = SafeSonicAudioProcessor()
    private val chain: Array<AudioProcessor> = arrayOf(
        *upstreamProcessors,
        sonic,
        bitPerfectProcessor,
        *postProcessors,
    )

    override fun getAudioProcessors(): Array<AudioProcessor> = chain

    override fun applyPlaybackParameters(playbackParameters: PlaybackParameters): PlaybackParameters {
        sonic.setSpeed(playbackParameters.speed)
        sonic.setPitch(playbackParameters.pitch)
        return playbackParameters
    }

    override fun applySkipSilenceEnabled(skipSilenceEnabled: Boolean): Boolean = false

    override fun getMediaDuration(playoutDuration: Long): Long = sonic.getMediaDuration(playoutDuration)

    override fun getSkippedOutputFrameCount(): Long = 0L
}
