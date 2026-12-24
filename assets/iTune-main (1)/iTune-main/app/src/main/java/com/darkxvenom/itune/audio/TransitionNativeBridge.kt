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

import java.nio.ByteBuffer

/**
 * JNI bridge to native C++ transition DSP and Radix-2 FFT kernels compiled into `libitune_audio.so`.
 */
internal object TransitionNativeBridge {

    val loaded: Boolean by lazy {
        runCatching { System.loadLibrary("itune_audio") }.isSuccess
    }

    const val P_GAIN = 0
    const val P_LOW_CUT_HZ = 1
    const val P_HIGH_CUT_HZ = 2
    const val P_RESONANCE = 3
    const val P_LOW_BAND = 4
    const val P_MID_BAND = 5
    const val P_HIGH_BAND = 6
    const val P_VOCAL_CENTER_CUT = 7
    const val P_SIDE_CUT = 8
    const val P_BASS_CUT = 9
    const val P_ECHO_SEND = 10
    const val P_ECHO_BEATS = 11
    const val P_ECHO_FEEDBACK = 12
    const val P_ECHO_TONE = 13
    const val P_ECHO_PINGPONG = 14
    const val P_REVERB_SEND = 15
    const val P_REVERB_SIZE = 16
    const val P_REVERB_FREEZE = 17
    const val P_GATE_DEPTH = 18
    const val P_GATE_DIVISION = 19
    const val P_GATE_DUTY = 20
    const val P_FLANGER_MIX = 21
    const val P_FLANGER_RATE = 22
    const val P_CRUSH = 23
    const val P_PAN = 24
    const val P_WIDTH = 25
    const val P_NOISE_LEVEL = 26
    const val P_NOISE_HZ = 27
    const val P_DECK_MODE = 28
    const val P_DECK_AMOUNT = 29
    const val P_DECK_MARK_CHANGE = 30
    const val P_BEAT_LOCK_DELAY_MS = 31
    const val P_MUSICAL_BEAT_MS = 32
    const val P_BEAT_POS = 33
    const val P_BEATS_PER_FRAME = 34
    const val P_HEADROOM = 35
    const val P_COUNT = 36

    external fun nativeCreate(sampleRate: Int): Long
    external fun nativeDestroy(handle: Long)
    external fun nativeReset(handle: Long, keepHistory: Boolean)
    external fun nativeEnsureRate(handle: Long, sampleRate: Int)
    external fun nativeGetDelayFrames(handle: Long): Double
    external fun nativeProcessPcm16(
        handle: Long,
        inputBuf: ByteBuffer,
        inOffsetBytes: Int,
        outputBuf: ByteBuffer,
        outOffsetBytes: Int,
        frames: Int,
        channels: Int,
        paramsArr: FloatArray,
    ): Float

    external fun nativeProcessPcmFloat(
        handle: Long,
        inputBuf: ByteBuffer,
        inOffsetBytes: Int,
        outputBuf: ByteBuffer,
        outOffsetBytes: Int,
        frames: Int,
        channels: Int,
        paramsArr: FloatArray,
    ): Float

    external fun nativeMagnitudesFft(
        reArr: FloatArray,
        imArr: FloatArray,
        n: Int,
        magOut: FloatArray,
    )
}
