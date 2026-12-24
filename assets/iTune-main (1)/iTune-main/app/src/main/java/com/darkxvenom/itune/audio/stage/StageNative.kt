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
import java.nio.ByteBuffer

/** JNI bridge to native C++ 3D Sims engine (`libitune_stage.so`). Playback thread only for handles. */
internal object StageNative {

    @Volatile
    private var hrtfLoaded = false

    val isHrtfLoaded: Boolean get() = hrtfLoaded

    val loaded: Boolean by lazy {
        runCatching { System.loadLibrary("itune_stage") }.isSuccess
    }

    fun ensureHrtfLoaded(context: Context): Boolean {
        if (!loaded) return false
        if (hrtfLoaded) return true
        synchronized(this) {
            if (hrtfLoaded) return true
            val ok = runCatching {
                context.applicationContext.assets.open("stage_hrtf.bin").use { stream ->
                    loadHrtf(stream.readBytes())
                }
            }.getOrDefault(false)
            if (ok) hrtfLoaded = true
            return hrtfLoaded
        }
    }

    const val Enabled = 0
    const val Mode = 1
    const val RoomWidth = 2
    const val RoomDepth = 3
    const val RoomHeight = 4
    const val Absorption = 5
    const val Damping = 6
    const val RoomAmount = 7
    const val ListenerX = 8
    const val ListenerY = 9
    const val ListenerZ = 10
    const val ListenerYaw = 11
    const val Master = 12
    const val Objects = 13
    const val ObjectStride = 5

    const val Copies = 4
    const val Kinds = 6
    const val ObjectCount = Kinds * Copies
    const val ParamCount = Objects + ObjectCount * ObjectStride

    const val ModeHeadphones = 0f
    const val ModeSpeakers = 1f

    external fun loadHrtf(data: ByteArray): Boolean
    external fun create(sampleRate: Int, channels: Int): Long
    external fun setParams(handle: Long, params: FloatArray)
    external fun process(handle: Long, input: ByteBuffer, inputOffset: Int, output: ByteBuffer, frames: Int): Boolean
    external fun levels(handle: Long, out: FloatArray)
    external fun clear(handle: Long)
    external fun destroy(handle: Long)
}
